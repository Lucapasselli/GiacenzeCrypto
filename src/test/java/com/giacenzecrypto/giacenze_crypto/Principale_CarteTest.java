package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * L'elenco unico delle spese delle carte ({@link Principale_Carte}): classifica le righe del CSV Crypto.com per descrizione e poi per
 * segno, non perde righe, abbina le ricariche al Fiat Wallet solo in un verso e riconosce spese e rimborsi delle carte che spendono
 * cripto. Dati inventati.
 */
class Principale_CarteTest {

    @TempDir
    Path cartella;

    private static BigDecimal bd(String s) {
        return new BigDecimal(s);
    }

    private Path scrivi(String nome, String... righe) throws IOException {
        Path p = cartella.resolve(nome);
        Files.write(p, List.of(righe));
        return p;
    }

    // Righe della carta: stessa forma del CSV Crypto.com (la colonna in euro e' la 3)
    private static final String RICARICA_1 = "2024-01-10 09:00:00,EUR Deposit,EUR,500.0,,,EUR,500.0,550.0,,";
    private static final String SPESA_1 = "2024-01-11 10:00:00,Crv*Negozio Uno,EUR,-40.5,,,EUR,-40.5,-44.0,,";
    private static final String SPESA_2 = "2024-01-12 10:00:00,Cardtrader.Com,EUR,-10.0,,,EUR,-10.0,-11.0,,";
    private static final String RIMBORSO = "2024-01-13 10:00:00,Refund: Crv*Negozio Uno,EUR,40.5,,,EUR,40.5,44.0,,";
    private static final String RIMBORSO_ANNULLATO = "2024-01-14 10:00:00,Refund reversal: Crv*Negozio Uno,EUR,-40.5,,,EUR,-40.5,-44.0,,";
    private static final String BANCOMAT = "2024-01-15 10:00:00,ATM,EUR,-250.0,,,EUR,-250.0,-275.0,,";
    private static final String COMMISSIONE = "2024-01-15 10:00:01,ATM Fee,EUR,-2.0,,,EUR,-2.0,-2.2,,";
    private static final String PASSAGGIO = "2024-01-16 10:00:00,DNE Funds Transfer from Card,EUR,100.0,,,EUR,100.0,110.0,,";
    private static final String SOLO_DOLLARI = "2024-01-17 10:00:00,Shop Estero,USD,-5.0,,,USD,-5.0,-5.0,,";

    private Principale_Carte.Esito leggi(String... righe) throws IOException {
        Path f = scrivi("carta.csv", righe);
        return Principale_Carte.DaCartaCryptoCom(CDC_FiatECardWallet.LeggiRigheCarta(f.toString()));
    }

    // =====================================================================================================================
    // Carta Crypto.com
    // =====================================================================================================================

    @Test
    void siClassificaPerDescrizioneEPoiPerSegno() {
        assertEquals(Principale_Carte.Tipo.RIMBORSO, Principale_Carte.ClassificaRigaCryptoCom("Refund: Crv*Negozio", bd("40")));
        // Negativo, ma e' un rimborso annullato e non una spesa: il segno da solo lo sbaglierebbe
        assertEquals(Principale_Carte.Tipo.RIMBORSO, Principale_Carte.ClassificaRigaCryptoCom("Refund reversal: Crv*Negozio", bd("-40")));
        // Negativo, ma e' una commissione e non un prelievo
        assertEquals(Principale_Carte.Tipo.COMMISSIONE, Principale_Carte.ClassificaRigaCryptoCom("ATM Fee", bd("-2")));
        assertEquals(Principale_Carte.Tipo.CONTANTI, Principale_Carte.ClassificaRigaCryptoCom("ATM", bd("-250")));
        assertEquals(Principale_Carte.Tipo.RICARICA, Principale_Carte.ClassificaRigaCryptoCom("EUR Deposit", bd("500")));
        assertEquals(Principale_Carte.Tipo.ALTRO, Principale_Carte.ClassificaRigaCryptoCom("DNE Funds Transfer from Card", bd("100")));
        assertEquals(Principale_Carte.Tipo.SPESA, Principale_Carte.ClassificaRigaCryptoCom("Crv*Negozio Uno", bd("-40")));
        // Un esercente che comincia per «atm» ma non e' il bancomat resta una spesa
        assertEquals(Principale_Carte.Tipo.SPESA, Principale_Carte.ClassificaRigaCryptoCom("Atmosfera Bar", bd("-3")));
        assertEquals(Principale_Carte.Tipo.ALTRO, Principale_Carte.ClassificaRigaCryptoCom("Qualcosa in entrata", bd("1")));
    }

    @Test
    void ognuna_delleRigheFinisceInUnSoloTipoENessunaSiPerde() throws IOException {
        Principale_Carte.Esito e = leggi(RICARICA_1, SPESA_1, SPESA_2, RIMBORSO, RIMBORSO_ANNULLATO, BANCOMAT, COMMISSIONE, PASSAGGIO, SOLO_DOLLARI);
        // Righe lette = righe riconosciute + righe senza importo in euro, dichiarate e mai buttate
        assertEquals(9, e.voci().size() + e.righeSenzaEuro());
        assertEquals(1, e.righeSenzaEuro());

        Principale_Carte.Totali t = Principale_Carte.Somma(e.voci());
        assertEquals(e.voci().size(), t.numeroVoci());
        BigDecimal attesoFlusso = e.voci().stream().map(Principale_Carte.Voce::importo).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, attesoFlusso.compareTo(t.flusso()));
        // La somma dei sei tipi con i loro segni e' il flusso: nessuna riga in due tipi, nessuna in nessuno
        BigDecimal dai_tipi = t.ricariche().add(t.rimborsi()).add(t.altro()).subtract(t.spese()).subtract(t.contanti()).subtract(t.commissioni());
        assertEquals(0, dai_tipi.compareTo(t.flusso()));
        // E' la stessa somma di quello che farebbe il saldo della scheda Crypto.com - Carta: tutte le colonne in euro
        BigDecimal dalFile = BigDecimal.ZERO;
        for (String r : List.of(RICARICA_1, SPESA_1, SPESA_2, RIMBORSO, RIMBORSO_ANNULLATO, BANCOMAT, COMMISSIONE, PASSAGGIO)) {
            dalFile = dalFile.add(new BigDecimal(r.split(",")[3]));
        }
        assertEquals(0, dalFile.compareTo(t.flusso()));
    }

    @Test
    void ITotaliDiOgniTipo() throws IOException {
        Principale_Carte.Esito e = leggi(RICARICA_1, SPESA_1, SPESA_2, RIMBORSO, RIMBORSO_ANNULLATO, BANCOMAT, COMMISSIONE, PASSAGGIO);
        Principale_Carte.Totali t = Principale_Carte.Somma(e.voci());
        assertEquals(0, bd("50.5").compareTo(t.spese()));
        assertEquals(2, t.numeroSpese());
        // Il rimborso e quello annullato si compensano
        assertEquals(0, BigDecimal.ZERO.compareTo(t.rimborsi()));
        assertEquals(0, bd("250").compareTo(t.contanti()));
        assertEquals(0, bd("2").compareTo(t.commissioni()));
        assertEquals(0, bd("500").compareTo(t.ricariche()));
        assertEquals(0, bd("100").compareTo(t.altro()));
        assertEquals(0, bd("302.5").compareTo(t.UscitaNetta()));
    }

    // =====================================================================================================================
    // Ricariche e Fiat Wallet
    // =====================================================================================================================

    private static final String FIAT_TOPUP_500 = "2024-01-10 09:00:05,Top Up Card,EUR,500.0,EUR,500.0,EUR,500.0,550.0,viban_card_top_up,";
    private static final String FIAT_BONIFICO = "2024-01-09 08:00:00,EUR Deposit (via SEPA),EUR,500.0,EUR,500.0,EUR,500.0,550.0,viban_deposit,";

    @Test
    void laRicaricaSiAbbinaAlTopUpDelFiatWalletPerGiornoEImporto() throws IOException {
        Principale_Carte.Esito e = leggi(RICARICA_1);
        Path f = scrivi("fiat.csv", FIAT_TOPUP_500, FIAT_BONIFICO);
        List<Principale_Carte.Voce> v = Principale_Carte.AbbinaRicariche(e.voci(), CDC_FiatECardWallet.LeggiRigheFiatWallet(f.toString()));
        assertEquals(Principale_Carte.DETTAGLIO_RICARICA_ABBINATA, v.get(0).dettaglio());
    }

    @Test
    void ciascunTopUpServeUnaSolaRicarica() throws IOException {
        String seconda = "2024-01-10 18:00:00,EUR Deposit,EUR,500.0,,,EUR,500.0,550.0,,";
        Principale_Carte.Esito e = leggi(RICARICA_1, seconda);
        Path f = scrivi("fiat.csv", FIAT_TOPUP_500);
        List<Principale_Carte.Voce> v = Principale_Carte.AbbinaRicariche(e.voci(), CDC_FiatECardWallet.LeggiRigheFiatWallet(f.toString()));
        assertEquals(Principale_Carte.DETTAGLIO_RICARICA_ABBINATA, v.get(0).dettaglio());
        assertEquals(Principale_Carte.DETTAGLIO_RICARICA_NON_ABBINATA, v.get(1).dettaglio());
    }

    @Test
    void unaRicaricaFuoriDaiGiorniDelFiatWalletNonRisultaMancante() throws IOException {
        //B34: il file comincia il 9 gennaio e finisce il 10. Prima e dopo non si può dire niente, in mezzo sì
        String prima = "2024-01-08 18:00:00,EUR Deposit,EUR,70.0,,,EUR,70.0,77.0,,", dentro = "2024-01-09 18:00:00,EUR Deposit,EUR,80.0,,,EUR,80.0,88.0,,",
                dopo = "2024-01-11 18:00:00,EUR Deposit,EUR,90.0,,,EUR,90.0,99.0,,";
        List<Principale_Carte.Voce> v = Principale_Carte.AbbinaRicariche(leggi(prima, dentro, dopo).voci(), CDC_FiatECardWallet.LeggiRigheFiatWallet(scrivi("fiat.csv", FIAT_TOPUP_500, FIAT_BONIFICO).toString()));
        Map<String, String> m = new java.util.TreeMap<>();
        for (Principale_Carte.Voce x : v) m.put(x.data().substring(0, 10), x.dettaglio());
        assertEquals(Map.of("2024-01-08", Principale_Carte.DETTAGLIO_RICARICA_FUORI_DAL_FILE, "2024-01-09", Principale_Carte.DETTAGLIO_RICARICA_NON_ABBINATA, "2024-01-11", Principale_Carte.DETTAGLIO_RICARICA_FUORI_DAL_FILE), m);
    }

    @Test
    void senzaFiatWalletDiNessunaRicaricaSiDiceCheManca() throws IOException {
        Principale_Carte.Esito e = leggi(RICARICA_1, SPESA_1);
        List<Principale_Carte.Voce> v = Principale_Carte.AbbinaRicariche(e.voci(), Map.of());
        assertEquals(Principale_Carte.DETTAGLIO_RICARICA_FUORI_DAL_FILE, v.get(0).dettaglio());
        // Solo le ricariche portano il dettaglio
        assertEquals("", v.get(1).dettaglio());
    }

    @Test
    void unTopUpSenzaRicaricaNonGeneraNiente() throws IOException {
        // Si abbina solo dalla carta al Fiat Wallet: un Top Up Card in piu' (vecchia carta) non e' una segnalazione
        Principale_Carte.Esito e = leggi(SPESA_1);
        Path f = scrivi("fiat.csv", FIAT_TOPUP_500);
        List<Principale_Carte.Voce> v = Principale_Carte.AbbinaRicariche(e.voci(), CDC_FiatECardWallet.LeggiRigheFiatWallet(f.toString()));
        assertEquals(1, v.size());
        assertEquals("", v.get(0).dettaglio());
    }

    // =====================================================================================================================
    // Carte che spendono cripto
    // =====================================================================================================================

    private static final String WALLET_EVM = "0xAAAA000000000000000000000000000000000001 (OP)";
    private static final String WALLET_ALTRO = "0xBBBB000000000000000000000000000000000002 (CELO)";

    private static String[] mov(String id, String data, String exchange, String campo5, String campo18, String causale, String valore) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = data;
        v[3] = exchange;
        v[4] = "Principale";
        v[5] = campo5;
        v[7] = causale;
        v[15] = valore;
        v[18] = campo18;
        return v;
    }

    private static List<String[]> registro() {
        List<String[]> r = new ArrayList<>();
        // Binance: la spesa e' un PF (prelievo FIAT) senza campo 18
        r.add(mov("20240201100000_Binance_1_1_PF", "2024-02-01 10:00", "Binance", MovimentiCrypto.CAMPO5_SPESA_CON_CARTA, "",
                "Binance Card Spending", "-12.50"));
        r.add(mov("20240202100000_Binance_1_1_DF", "2024-02-02 10:00", "Binance", Principale_Carte.CAMPO5_RIMBORSO_SU_CARTA, "",
                "Binance Card Refund", "3.00"));
        // ether.fi: la causale porta anche il valore in dollari, quindi si riconosce con startsWith
        r.add(mov("20240203100000_X_1_1_PC", "2024-02-03 10:00", WALLET_EVM, MovimentiCrypto.CAMPO5_SPESA_CON_CARTA,
                MovimentiCrypto.CAMPO18_SPESA_CON_CARTA, Trans_EtherFi.CAUSALE_CARTA + " (USD 39.17)", "35.00"));
        // Spesa classificata a mano sullo stesso wallet: tiene la causale originale e la carta si ricava dal wallet
        r.add(mov("20240204100000_X_1_1_PC", "2024-02-04 10:00", WALLET_EVM, MovimentiCrypto.CAMPO5_SPESA_CON_CARTA,
                MovimentiCrypto.CAMPO18_SPESA_CON_CARTA, "Prelievo", "20.00"));
        // Annullo di una spesa (deposito classificato a mano) sullo stesso wallet
        r.add(mov("20240205100000_X_1_1_DC", "2024-02-05 10:00", WALLET_EVM, "ACQUISTO CRYPTO",
                GUI_ClassificazioneMovimento.CAMPO18_ANNULLO_SPESA_CARTA, "Deposito", "5.00"));
        // MiniPay e OKX
        r.add(mov("20240206100000_X_1_1_PC", "2024-02-06 10:00", WALLET_ALTRO, MovimentiCrypto.CAMPO5_SPESA_CON_CARTA,
                MovimentiCrypto.CAMPO18_SPESA_CON_CARTA, Trans_MiniPay.CAUSALE_CARTA, "8.00"));
        r.add(mov("20240207100000_X_1_1_PC", "2024-02-07 10:00", "0xCCCC000000000000000000000000000000000003 (XLAYER)",
                MovimentiCrypto.CAMPO5_SPESA_CON_CARTA, MovimentiCrypto.CAMPO18_SPESA_CON_CARTA, Trans_XLayer.CAUSALE_CARTA, "9.00"));
        // Una spesa a mano su un wallet mai visto con una causale di carta: carta sconosciuta
        r.add(mov("20240208100000_X_1_1_PC", "2024-02-08 10:00", "0xDDDD000000000000000000000000000000000004 (BASE)",
                MovimentiCrypto.CAMPO5_SPESA_CON_CARTA, MovimentiCrypto.CAMPO18_SPESA_CON_CARTA, "Prelievo", "1.00"));
        // Righe che non c'entrano: un cashout normale, uno scambio, una riga corta e una nulla
        r.add(mov("20240209100000_X_1_1_PC", "2024-02-09 10:00", "Binance", "CASHOUT O SIMILARE", "PCO - Cashout", "Cashout", "100.00"));
        r.add(mov("20240210100000_X_1_1_SC", "2024-02-10 10:00", "Binance", "SCAMBIO CRYPTO", "", "Scambio", "50.00"));
        r.add(new String[]{"corta"});
        r.add(null);
        return r;
    }

    @Test
    void leCarteCriptoVengonoDaiMovimentiConLaCartaGiusta() {
        List<Principale_Carte.Voce> v = Principale_Carte.DaMovimenti(registro());
        assertEquals(8, v.size());
        Map<String, Principale_Carte.Totali> perCarta = new java.util.TreeMap<>();
        for (String carta : Principale_Carte.Carte(v)) perCarta.put(carta, Principale_Carte.Somma(Principale_Carte.Filtra(v, carta, 0)));

        assertEquals(java.util.Set.of("Binance", "ether.fi", "MiniPay", "OKX", "Altra carta (BASE)"), perCarta.keySet());
        assertEquals(0, bd("12.50").compareTo(perCarta.get("Binance").spese()));
        assertEquals(0, bd("3.00").compareTo(perCarta.get("Binance").rimborsi()));
        // ether.fi: la spesa riconosciuta dalla causale, quella a mano sullo stesso wallet e l'annullo
        assertEquals(0, bd("55.00").compareTo(perCarta.get("ether.fi").spese()));
        assertEquals(0, bd("5.00").compareTo(perCarta.get("ether.fi").rimborsi()));
        assertEquals(0, bd("50.00").compareTo(perCarta.get("ether.fi").UscitaNetta()));
        assertEquals(0, bd("8.00").compareTo(perCarta.get("MiniPay").spese()));
        assertEquals(0, bd("9.00").compareTo(perCarta.get("OKX").spese()));
        assertEquals(0, bd("1.00").compareTo(perCarta.get("Altra carta (BASE)").spese()));
    }

    @Test
    void leSpeseSonoNegativeEIRimborsiPositiviEMaiConIlTrattinoNelTesto() {
        for (Principale_Carte.Voce v : Principale_Carte.DaMovimenti(registro())) {
            assertEquals(v.tipo() == Principale_Carte.Tipo.SPESA ? -1 : 1, v.importo().signum(), v.descrizione());
            assertTrue(v.idMovimento() != null && !v.idMovimento().isEmpty());
        }
    }

    @Test
    void unaSpesaSenzaPrezzoSiRiconosceEUnoZeroConfermatoNo() {
        //B33: contava zero nei totali senza dirlo
        String[] senza = mov("20240301100000_X_1_1_PC", "2024-03-01 10:00", WALLET_EVM, MovimentiCrypto.CAMPO5_SPESA_CON_CARTA, MovimentiCrypto.CAMPO18_SPESA_CON_CARTA, Trans_EtherFi.CAUSALE_CARTA, "0.00");
        String[] vuoto = senza.clone(), confermato = senza.clone(), conPrezzo = senza.clone();
        vuoto[0] = "20240302033300_X_1_1_PC";
        vuoto[15] = "";
        vuoto[32] = "NO";
        confermato[0] = "20240303100000_X_1_1_PC";
        confermato[32] = "SI";
        conPrezzo[0] = "20240304100000_X_1_1_PC";
        conPrezzo[15] = "4.00";
        List<Principale_Carte.Voce> v = Principale_Carte.DaMovimenti(List.of(senza, vuoto, confermato, conPrezzo));
        assertEquals(List.of(true, true, false, false), v.stream().sorted(java.util.Comparator.comparing(Principale_Carte.Voce::idMovimento)).map(Principale_Carte.Voce::senzaPrezzo).toList());
        assertTrue(v.get(0).ConDettaglio("x").senzaPrezzo() == v.get(0).senzaPrezzo());
    }

    /** Una parte di una spesa OKX abbinata all'estratto: identificativo ed esercente inventati. */
    static String[] parte(String id, String data, String moneta, String quantita, String valore, String plusvalenza, String spesa, String quale) {
        String[] v = mov(id, data, "0xCCCC000000000000000000000000000000000003 (XLAYER)", MovimentiCrypto.CAMPO5_SPESA_CON_CARTA, MovimentiCrypto.CAMPO18_SPESA_CON_CARTA, Trans_XLayer.CAUSALE_CARTA, valore);
        v[8] = moneta;
        v[10] = quantita;
        v[19] = plusvalenza;
        v[21] = "nota mia<br>Carta OKX" + quale + ": PANETTERIA ROSSI, spesa del 05/03/2024, rif. " + spesa + "<br>Carta OKX" + quale + ": valore salvato 1,00 EUR, valore reale 0,99 EUR, spread +0,01 EUR (+1,01%)";
        v[24] = "hash" + id;
        v[32] = "SI";
        return v;
    }

    static final String SPESA_A = "124030410203077700001111", SPESA_B = "124030410203077700002222";

    /** La carta OKX prende prima l'USDG libero e poi l'aXlrUSDG: sono due movimenti, ma la spesa è una. */
    @Test
    void unaSpesaUscitaInPiuVolteEUnaRigaSola() {
        String[] a1 = parte("20240305064000_X_1_1_PC", "2024-03-05 06:40", "USDG", "-2", "1.80", "0.10", SPESA_A, " 1/3");
        String[] a2 = parte("20240305072000_X_1_1_PC", "2024-03-05 07:20", "aXlrUSDG", "-40", "36.20", "-0.30", SPESA_A, " 2/3");
        String[] a3 = parte("20240305072500_X_1_1_PC", "2024-03-05 07:25", "aXlrUSDG", "-0.0004", "0.00", "0.00", SPESA_A, " 3/3");
        String[] b = parte("20240305072500_X_1_2_PC", "2024-03-05 07:25", "aXlrUSDG", "-10", "9.00", "0", SPESA_B, "");
        List<Principale_Carte.Voce> v = Principale_Carte.DaMovimenti(List.of(a2, b, a3, a1));
        assertEquals(List.of("-38.00", "-9.00"), v.stream().map(x -> x.importo().toPlainString()).toList());
        Principale_Carte.Voce a = v.get(0);
        assertEquals(List.of(a1[0], a2[0], a3[0]), a.parti().stream().map(Principale_Carte.Voce::idMovimento).toList());
        assertEquals(List.of(a2[0], "2024-03-05 07:20"), List.of(a.idMovimento(), a.data()), "la parte maggiore");
        assertEquals("PANETTERIA ROSSI", Principale_CarteCategorie.Esercente(a));
        assertEquals(a.dettaglio().indexOf("nota mia"), a.dettaglio().lastIndexOf("nota mia"), "le note uguali una volta sola");
        assertTrue(a.dettaglio().contains("Carta OKX 1/3: P") && a.dettaglio().contains("Carta OKX 3/3: P"), a.dettaglio());
        assertEquals(a.parti(), a.ConDettaglio("x").parti());
        assertTrue(v.get(1).parti().isEmpty());
        Principale_Carte.Totali t = Principale_Carte.Somma(v);
        assertEquals(2, t.numeroSpese());
        assertEquals(0, bd("47.00").compareTo(t.spese()));

        Map<String, String[]> m = Map.of(a1[0], a1, a2[0], a2, a3[0], a3, b[0], b);
        Map<String, String> d = new java.util.HashMap<>();
        for (String[] x : Principale_Carte.DettagliVoce(a, m::get)) d.put(x[0], x[1]);
        assertEquals(List.of("2 USDG", "40 aXlrUSDG", "0.0004 aXlrUSDG"), List.of(d.get("Cripto spesa 1"), d.get("Cripto spesa 2"), d.get("Cripto spesa 3")));
        assertEquals(List.of(a1[0], a3[0]), List.of(d.get("ID del movimento 1"), d.get("ID del movimento 3")));
        assertEquals(java.util.Arrays.asList("0.9", "0.905", null), java.util.Arrays.asList(d.get("Prezzo unitario nel registro (euro) 1"), d.get("Prezzo unitario nel registro (euro) 2"), d.get("Prezzo unitario nel registro (euro) 3")), "il numero è quello della parte anche se una non ha il dato");
        assertEquals("0xCCCC000000000000000000000000000000000003 (XLAYER) - Principale", d.get("Wallet"), "quello che è uguale una volta sola");
        assertEquals("10 aXlrUSDG", Principale_Carte.DettagliVoce(v.get(1), m::get).stream().filter(x -> x[0].equals("Cripto spesa")).findFirst().orElseThrow()[1]);

        assertEquals(List.of("Plusvalenza", "Costo del cambio"), Principale_CarteVista.DatiInCripto(a, m::get).stream().map(x -> x[0]).toList());
        assertEquals(List.of("-0,20 €", "0,03 €"), Principale_CarteVista.DatiInCripto(a, m::get).stream().map(x -> x[1]).toList());
        assertEquals("È uscito", Principale_CarteVista.DatiInCripto(v.get(1), m::get).get(0)[0]);
        assertEquals("06:40, 2 USDG, 1,80 €", Principale_CarteVista.Parte(a.parti().get(0), a1));
        a1[19] = "";
        assertEquals(List.of("Costo del cambio"), Principale_CarteVista.DatiInCripto(a, m::get).stream().map(x -> x[0]).toList(), "una plusvalenza non ancora calcolata non si somma");
    }

    @Test
    void nonSiUnisceQuelloCheNonEUnaSpesaSola() {
        String[] a1 = parte("20240305064000_X_1_1_PC", "2024-03-05 06:40", "USDG", "-2", "1.80", "0", SPESA_A, " 1/2");
        //un movimento che paga due spese, e che non si è potuto dividere
        String[] due = parte("20240305072000_X_1_1_PC", "2024-03-05 07:20", "aXlrUSDG", "-40", "36.20", "0", SPESA_B, "");
        due[21] += "<br>Carta OKX 2/2: PANETTERIA ROSSI, spesa del 05/03/2024, rif. " + SPESA_A;
        //due spese senza estratto, e un rimborso
        String[] c1 = parte("20240306072000_X_1_1_PC", "2024-03-06 07:20", "aXlrUSDG", "-5", "4.50", "0", SPESA_A, ""), c2 = c1.clone();
        c2[0] = "20240306072000_X_1_2_PC";
        c1[21] = c2[21] = "";
        assertEquals(4, Principale_Carte.DaMovimenti(List.of(a1, due, c1, c2)).size());
        //senza il prezzo di una parte il totale della spesa non è intero: resta da dire
        String[] a2 = parte("20240305072000_X_1_1_PC", "2024-03-05 07:20", "aXlrUSDG", "-40", "0", "0", SPESA_A, " 2/2");
        a2[32] = "NO";
        assertEquals(List.of(false, true), Principale_Carte.DaMovimenti(List.of(a1, a2)).stream().map(Principale_Carte.Voce::senzaPrezzo).toList());
    }

    @Test
    void ilWalletSiMostraAbbreviato() {
        assertEquals("OP", Principale_Carte.WalletBreve(WALLET_EVM));
        assertEquals("Binance", Principale_Carte.WalletBreve("Binance"));
        assertEquals("0xAAAA...0001", Principale_Carte.WalletBreve("0xAAAA000000000000000000000000000000000001"));
    }

    @Test
    void leNoteDiventanoUnaRigaSenzaTag() {
        assertEquals("Carta ether.fi: Negozio | spread 0,10 EUR", Principale_Carte.PulisciNote("Carta ether.fi: Negozio<br>spread 0,10 EUR"));
        assertEquals("", Principale_Carte.PulisciNote(null));
    }

    // =====================================================================================================================
    // Filtri e raggruppamenti
    // =====================================================================================================================

    @Test
    void filtriEPeriodi() throws IOException {
        List<Principale_Carte.Voce> tutte = new ArrayList<>(leggi(RICARICA_1, SPESA_1,
                "2025-03-01 10:00:00,Crv*Altro,EUR,-7.0,,,EUR,-7.0,-8.0,,").voci());
        tutte.addAll(Principale_Carte.DaMovimenti(registro()));

        assertEquals(List.of(2025, 2024), Principale_Carte.Anni(tutte));
        assertEquals(Principale_Carte.CARTA_CRYPTOCOM, Principale_Carte.Carte(tutte).get(0));
        assertEquals(3, Principale_Carte.Filtra(tutte, Principale_Carte.CARTA_CRYPTOCOM, 0).size());
        assertEquals(1, Principale_Carte.Filtra(tutte, Principale_Carte.CARTA_CRYPTOCOM, 2025).size());

        List<Principale_Carte.Voce> cripto2024 = Principale_Carte.Filtra(tutte, "Binance", 2024);
        Map<String, Principale_Carte.Totali> perMese = Principale_Carte.Raggruppa(cripto2024, true);
        assertEquals(List.of("2024-02"), new ArrayList<>(perMese.keySet()));
        Map<String, Principale_Carte.Totali> perAnno = Principale_Carte.Raggruppa(tutte, false);
        assertEquals(List.of("2024", "2025"), new ArrayList<>(perAnno.keySet()));
        // La somma dei periodi e' il totale
        int nelleRighe = perAnno.values().stream().mapToInt(Principale_Carte.Totali::numeroVoci).sum();
        assertEquals(tutte.size(), nelleRighe);
    }
}
