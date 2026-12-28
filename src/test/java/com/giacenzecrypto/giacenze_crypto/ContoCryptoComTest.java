package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Gruppo;
import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Mese;
import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Quale;
import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Riga;
import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Tipo;
import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Voce;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** I due conti in euro dell'app Crypto.com: saldi, giacenza media, giacenza iniziale, righe non contate, ricariche. Dati inventati, numeri fatti a mano. */
class ContoCryptoComTest {

    @TempDir
    Path cartella;
    private String prima;

    @BeforeEach
    void apri() {
        prima = VarStatiche.getCartellaComune();
        VarStatiche.setWorkingDirectory(cartella + "/");
        VarCondivise.CDC_FiatWallet_MappaTipiMovimenti.clear();
    }

    @AfterEach
    void chiudi() {
        VarStatiche.setWorkingDirectory(prima);
        VarCondivise.CDC_FiatWallet_MappaTipiMovimenti.clear();
    }

    private static String c(String istante, String che, String euro) {
        return istante + "," + che + ",EUR," + euro + ",,,EUR," + euro + "," + euro + ",,";
    }

    private static String f(String istante, String che, String euro, String tipo) {
        return istante + "," + che + ",EUR," + euro + ",EUR," + euro + ",EUR," + euro + "," + euro + "," + tipo + ",";
    }

    private ContoCryptoCom conto(Quale quale, String... righe) throws IOException {
        Files.write(Path.of(quale == Quale.CARTA ? VarStatiche.getFile_CDCCardWallet() : VarStatiche.getFile_CDCFiatWallet()), List.of(righe));
        ContoCryptoCom k = new ContoCryptoCom(quale);
        k.Rileggi();
        return k;
    }

    private static ContoCryptoCom.Periodo anno(ContoCryptoCom k, int y) {
        return k.Del(LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31));
    }

    private static void uguali(String atteso, BigDecimal b) {
        assertEquals(0, new BigDecimal(atteso).compareTo(b), "atteso " + atteso + ", trovato " + b);
    }

    private static final String[] CARTA = {
        c("2024-12-31 10:00:00", "EUR Deposit", "100.00"),
        c("2025-01-11 09:00:00", "EUR Deposit", "300.00"),
        c("2025-01-11 10:00:00", "Bottega Uno", "-50.00"),
        c("2025-01-21 10:00:00", "ATM Withdrawal", "-100.00"),
        c("2025-01-21 10:00:01", "ATM Fee", "-2.00"),
        c("2025-02-01 08:00:00", "Refund: Bottega Uno", "20.00"),
        c("2025-04-02 08:00:00", "Bottega Due", "-18.00")};

    @Test
    void ilContoDelPeriodoETuttaUnaSomma() throws IOException {
        ContoCryptoCom k = conto(Quale.CARTA, CARTA);
        ContoCryptoCom.Periodo p = anno(k, 2025);
        uguali("100", p.inizio());
        uguali("300", p.Somma(Voce.RICARICHE));
        uguali("20", p.Somma(Voce.RIMBORSI));
        uguali("-68", p.Somma(Voce.SPESE));
        uguali("-102", p.Somma(Voce.CONTANTI));
        uguali("250", p.fine());
        assertEquals(6, p.righe().size());
        assertEquals(365, p.giorni());
        assertEquals(List.of("400.00", "350.00", "250.00", "248.00", "268.00", "250.00"), p.righe().stream().map(r -> r.saldo().toPlainString()).toList());
    }

    @Test
    void laGiacenzaMediaPesaIlSaldoDiFineGiornataPerIGiorni() throws IOException {
        ContoCryptoCom k = conto(Quale.CARTA, CARTA);
        //gennaio 2025: 10 giorni a 100, 10 a 350, 11 a 248 = 7228 / 31
        uguali("233.16", k.Del(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 31)).media());
        //con il più alto del giorno: l'11 vale 400 invece di 350, il 21 vale 350 invece di 248
        k.massimoDelGiorno = true;
        uguali("238.06", k.Del(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 31)).media());
        uguali("400", k.SaldiDellaMedia().get(LocalDate.of(2025, 1, 11)));
        uguali("350", k.SaldiDellaMedia().floorEntry(LocalDate.of(2025, 1, 20)).getValue());
        uguali("350", k.SaldiSerali().get(LocalDate.of(2025, 1, 11)));
    }

    @Test
    void ilPiuAltoDelGiornoValeAncheQuandoFinisceLOraLegale() throws IOException {
        //domenica 26 ottobre 2025 ha 25 ore: sommando 24 ore si restava allo stesso giorno, e il valore più alto si perdeva
        ContoCryptoCom k = conto(Quale.CARTA, c("2025-10-26 09:00:00", "EUR Deposit", "310.00"), c("2025-10-26 10:00:00", "Bottega Uno", "-310.00"));
        k.massimoDelGiorno = true;
        uguali("10", k.Del(LocalDate.of(2025, 10, 1), LocalDate.of(2025, 10, 31)).media());
    }

    @Test
    void laGiacenzaInizialeEntraInTuttiISaldi() throws IOException {
        ContoCryptoCom k = conto(Quale.CARTA, CARTA);
        k.ScriviSaldoIniziale(new BigDecimal("1000.50"));
        ContoCryptoCom.Periodo p = anno(k, 2025);
        uguali("1100.50", p.inizio());
        uguali("1250.50", p.fine());
        uguali("1250.50", p.righe().get(5).saldo());
        uguali("1000.50", k.Mesi(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31), r -> true).get(0).saldo().subtract(new BigDecimal("100")));
    }

    @Test
    void seLaPrimaRigaCambiaGiornoLaGiacenzaInizialeTornaAZeroELoDice() throws IOException {
        ContoCryptoCom k = conto(Quale.CARTA, CARTA);
        assertTrue(k.ControllaSaldoIniziale(), "la data della prima riga va salvata");
        assertNull(k.azzerata, "zero che resta zero non è una notizia");
        k.ScriviSaldoIniziale(new BigDecimal("40"));
        assertFalse(k.ControllaSaldoIniziale());
        Path vecchio = cartella.resolve("vecchio.csv");
        Files.write(vecchio, List.of(c("2024-11-05 10:00:00", "EUR Deposit", "10.00")));
        assertEquals(8, k.Carica(List.of(vecchio.toString()))[1]);
        assertTrue(k.ControllaSaldoIniziale());
        uguali("0", k.SaldoIniziale());
        assertTrue(k.azzerata.Testo().contains("40,00 €") && k.azzerata.Testo().contains("31/12/2024") && k.azzerata.Testo().contains("05/11/2024"), k.azzerata.Testo());
        k.ScriviSaldoIniziale(new BigDecimal("5"));
        assertNull(k.azzerata);
    }

    @Test
    void ricaricareLoStessoFileNonDuplicaERileggereButtaLeRigheDiPrima() throws IOException {
        ContoCryptoCom k = conto(Quale.CARTA, CARTA);
        Path f = cartella.resolve("di_nuovo.csv");
        Files.write(f, List.of(CARTA[0], CARTA[1], c("2025-05-01 10:00:00", "Bottega Tre", "-1.00")));
        int[] esito = k.Carica(List.of(f.toString()));
        assertEquals(1, esito[0]);
        assertEquals(8, esito[1]);
        //un ripristino o una pulizia riscrivono il file: in memoria non deve restare niente di prima
        Files.write(Path.of(VarStatiche.getFile_CDCCardWallet()), List.of(CARTA[0]));
        k.Rileggi();
        assertEquals(1, k.righe.size());
        assertEquals(1, k.Righe().size());
    }

    @Test
    void seIlFileNonSiScriveNonStaZitto() throws IOException {
        ContoCryptoCom k = conto(Quale.CARTA, CARTA);
        Path f = cartella.resolve("nuovo.csv");
        Files.write(f, List.of(CARTA[0]));
        Files.delete(Path.of(VarStatiche.getFile_CDCCardWallet()));
        Files.createDirectory(Path.of(VarStatiche.getFile_CDCCardWallet()));
        assertThrows(UncheckedIOException.class, () -> k.Carica(List.of(f.toString())));
    }

    @Test
    void unaRigaSenzaEuroRestaNellElencoENonNelSaldo() throws IOException {
        ContoCryptoCom k = conto(Quale.CARTA, CARTA[0], "2025-01-05 10:00:00,Shop,USD,-12.50,,,USD,-12.50,-12.50,,", CARTA[2]);
        Riga r = k.Righe().get(1);
        assertEquals(Tipo.SENZA_EURO, r.tipo());
        assertNull(r.importo());
        assertEquals("12,50 USD", r.quanto());
        assertEquals("Shop", r.Nome());
        uguali("100", r.saldo());
        uguali("50", anno(k, 2025).fine());
    }

    // ------------------------------------------------------------------------------------------------ Fiat Wallet

    private static final String[] FIAT = {
        f("2025-01-01 09:00:00", "EUR Deposit (via SEPA)", "500", "viban_deposit"),
        f("2025-01-11 08:59:50", "Top Up Card", "300", "viban_card_top_up"),
        f("2025-01-12 10:00:00", "EUR -> BTC", "50", "viban_purchase"),
        f("2025-01-13 10:00:00", "Bonus", "25", "viban_bonus"),
        f("2025-01-14 10:00:00", "Sold CRO", "80", "crypto_viban"),
        f("2025-01-15 10:00:00", "EUR Withdrawal", "30", "viban_withdrawal")};

    @Test
    void unTipoSconosciutoRestaFuoriFinchePerLUtenteNonEntraOEsce() throws IOException {
        ContoCryptoCom k = conto(Quale.FIAT, FIAT);
        uguali("200", anno(k, 2025).fine());
        assertEquals(List.of(Tipo.BONIFICO_RICEVUTO, Tipo.RICARICA_CARTA, Tipo.ACQUISTO, Tipo.SCONOSCIUTO, Tipo.VENDITA, Tipo.BONIFICO_INVIATO), k.Righe().stream().map(Riga::tipo).toList());
        assertEquals("25,00 €", k.Righe().get(3).quanto());
        assertEquals(1, CDC_FiatECardWallet.MovimentiEuro(VarStatiche.getFile_CDCFiatWallet()).scartatiTipoSconosciuto);

        CDC_FiatECardWallet.SalvaTipoMovimento("viban_bonus", true);
        k.DaRileggere();
        uguali("225", anno(k, 2025).fine());
        uguali("25", anno(k, 2025).Somma(Voce.ALTRI_FIAT));
        assertEquals("Altra entrata", k.Righe().get(3).Nome());
        assertTrue(CDC_FiatECardWallet.TipoSceltoDallUtente("viban_bonus"));
        assertFalse(CDC_FiatECardWallet.TipoSceltoDallUtente("viban_deposit"));
        assertEquals(0, CDC_FiatECardWallet.MovimentiEuro(VarStatiche.getFile_CDCFiatWallet()).scartatiTipoSconosciuto, "il W/RW legge la stessa scelta");

        CDC_FiatECardWallet.SalvaTipoMovimento("viban_bonus", false);
        k.DaRileggere();
        uguali("175", anno(k, 2025).fine());
        CDC_FiatECardWallet.SalvaTipoMovimento("viban_bonus", null);
        k.DaRileggere();
        assertEquals(Tipo.SCONOSCIUTO, k.Righe().get(3).tipo());
    }

    @Test
    void laSceltaDiUnTipoNonToccaLeAltreRigheDelFile() throws IOException {
        //fino alla 1.0.67 con la scelta si scrivevano anche i tipi di default
        Path file = Path.of(VarStatiche.getFile_CDCFiatWallet_FileTipiMovimentiPers());
        Files.write(file, List.of("viban_deposit;+;default;Bonifico in Ingresso", "altro_bonus;+;Personalizzato;altro_bonus"));
        CDC_FiatECardWallet.SalvaTipoMovimento("viban_bonus", true);
        CDC_FiatECardWallet.SalvaTipoMovimento("viban_bonus", false);
        assertEquals(List.of("viban_deposit;+;default;Bonifico in Ingresso", "altro_bonus;+;Personalizzato;altro_bonus", "viban_bonus;-;Personalizzato;viban_bonus"), Files.readAllLines(file));
        CDC_FiatECardWallet.SalvaTipoMovimento("viban_bonus", null);
        assertEquals(2, Files.readAllLines(file).size());
    }

    // ------------------------------------------------------------------------------------------------ ricariche e saldo sotto zero

    @Test
    void leRicaricheSiTrovanoNellAltroContoUnaVoltaSolaComeInTutteLeCarte() throws IOException {
        ContoCryptoCom carta = conto(Quale.CARTA, CARTA[1], c("2025-01-11 09:30:00", "EUR Deposit", "300.00"), c("2025-03-01 09:00:00", "EUR Deposit", "80.00")), fiat = conto(Quale.FIAT, FIAT);
        Map<String, String> m = ContoCryptoCom.Ricariche(carta, fiat);
        assertEquals(1, m.size(), "una sola ricarica da 300 nel Fiat Wallet");
        assertEquals(fiat.Righe().get(1).chiave(), m.get(carta.Righe().get(0).chiave()));
        long comeLaScheda = Principale_Carte.AbbinaRicariche(Principale_Carte.DaCartaCryptoCom(carta.righe).voci(), fiat.righe).stream().filter(v -> v.dettaglio().equals(Principale_Carte.DETTAGLIO_RICARICA_ABBINATA)).count();
        assertEquals(comeLaScheda, m.size());
    }

    @Test
    void sottoZeroSiGuardaAFineGiornata() throws IOException {
        //il 10 il pagamento viene prima della ricarica: a fine giornata il saldo è a posto
        ContoCryptoCom k = conto(Quale.CARTA, c("2025-01-10 08:00:00", "Bottega Uno", "-5.00"), c("2025-01-10 09:00:00", "EUR Deposit", "50.00"), c("2025-03-05 09:00:00", "Bottega Uno", "-70.00"),
                c("2025-06-20 09:00:00", "EUR Deposit", "100.00"));
        LocalDate marzo = LocalDate.of(2025, 3, 5);
        assertNull(k.SottoZeroDal(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 3, 4)));
        assertEquals(marzo, k.SottoZeroDal(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31)));
        assertEquals(marzo, k.SottoZeroDal(LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30)), "in aprile non ci sono righe ma il saldo è ancora sotto zero");
        assertEquals(marzo, k.SottoZeroDal(LocalDate.of(2025, 6, 1), LocalDate.of(2025, 6, 30)));
        assertNull(k.SottoZeroDal(LocalDate.of(2025, 6, 20), LocalDate.of(2025, 12, 31)));
        assertNull(k.SottoZeroDal(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)));
    }

    @Test
    void laRicaricaCheMancaSiCercaSoloPocoPrimaDelSaldoSottoZero() throws IOException {
        ContoCryptoCom carta = conto(Quale.CARTA, c("2025-01-10 09:00:00", "EUR Deposit", "50.00"), c("2025-03-05 09:00:00", "Bottega Uno", "-70.00")),
                fiat = conto(Quale.FIAT, f("2024-05-01 09:00:00", "Top Up Card", "900", "viban_card_top_up"), f("2025-01-10 08:59:00", "Top Up Card", "50", "viban_card_top_up"), f("2025-02-20 09:00:00", "Top Up Card", "200", "viban_card_top_up"),
                        f("2025-04-01 09:00:00", "Top Up Card", "60", "viban_card_top_up"));
        Riga r = ContoCryptoCom.RicaricaMancante(carta, fiat, LocalDate.of(2025, 3, 5));
        assertNotNull(r);
        assertEquals("2025-02-20", r.Giorno(), "non quella della carta vecchia, né quella trovata, né una venuta dopo");
        assertNull(ContoCryptoCom.RicaricaMancante(carta, fiat, LocalDate.of(2025, 1, 31)));
    }

    // ------------------------------------------------------------------------------------------------ gruppi e mesi

    @Test
    void unRimborsoStaConLaSpesaDelSuoEsercente() throws IOException {
        List<Gruppo> g = ContoCryptoCom.Gruppi(anno(conto(Quale.CARTA, CARTA), 2025).righe().stream().filter(r -> r.tipo() == Tipo.SPESA || r.tipo() == Tipo.RIMBORSO).toList(), Riga::Esercente, r -> "x");
        assertEquals(List.of("Bottega Uno", "Bottega Due"), g.stream().map(Gruppo::nome).toList(), "dal più caro");
        uguali("-30", g.get(0).totale());
        uguali("-15", g.get(0).Media());
        assertEquals(63, g.get(0).quota());
        assertEquals(38, g.get(1).quota());
    }

    @Test
    void ilNomeDelCircuitoNonFaParteDellEsercente() throws IOException {
        Riga r = conto(Quale.CARTA, c("2025-01-10 08:00:00", "Refund: Crv*Bottega Uno", "5.00")).Righe().get(0);
        assertEquals("Refund: Bottega Uno", r.Nome());
        assertEquals("Bottega Uno", r.Esercente());
        assertEquals("Refund: Crv*Bottega Uno", r.causale());
    }

    @Test
    void iMesiSenzaMovimentiSiVedono() throws IOException {
        List<Mese> m = conto(Quale.CARTA, CARTA).Mesi(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), r -> true);
        assertEquals(List.of("2025-04", "2025-03", "2025-02", "2025-01"), m.stream().map(x -> x.mese().toString()).toList(), "si fermano all'ultima riga caricata");
        assertTrue(m.get(1).righe().isEmpty());
        uguali("268", m.get(1).saldo());
        uguali("300", m.get(3).entrate());
        uguali("-152", m.get(3).uscite());
    }

    // ------------------------------------------------------------------------------------------------ ISEE

    @Test
    void lIseeContaLaGiacenzaInizialeDellaCarta() throws Exception {
        conto(Quale.CARTA, CARTA);
        //il rapporto della carta sta accanto al gruppo dell'app, che si legge dal database
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        try {
            Path dati = Path.of(VarStatiche.getFile_CDCDatiDB());
            LocalDate fine = LocalDate.of(2025, 12, 31);
            uguali("250", Calcoli_ISEE.cartaCryptoCom().saldoAl(fine));
            Files.write(dati, List.of("CDC_CardWallet_SaldoIniziale=1000.50", "CDC_CardWallet_DataSaldoIniziale=2024-12-31", "CDC_FiatWallet_SaldoIniziale=7", "CDC_FiatWallet_DataSaldoIniziale=2024-12-31"));
            uguali("1250.50", Calcoli_ISEE.cartaCryptoCom().saldoAl(fine));
            assertEquals(LocalDate.of(2024, 12, 31), Calcoli_ISEE.cartaCryptoCom().primo());
            //scritta per un'altra prima riga: la pagina la azzera, l'ISEE non la conta
            Files.write(dati, List.of("CDC_CardWallet_SaldoIniziale=1000.50", "CDC_CardWallet_DataSaldoIniziale=2024-06-01"));
            uguali("250", Calcoli_ISEE.cartaCryptoCom().saldoAl(fine));
        } finally {
            DatabaseH2.connection.close();
            DatabaseH2.connectionPersonale.close();
            DatabaseH2.connectionPrezzi.close();
        }
    }

    // ------------------------------------------------------------------------------------------------ file sbagliato, grafico, rapporto

    @Test
    void ilFileSbagliatoSiDiceDoveVa() {
        var carta = CDC_FiatECardWallet.TipoFileCDC.CARD_WALLET;
        assertNull(CaricaCsvCryptoCom.Avviso("a.csv", carta, carta));
        String app = CaricaCsvCryptoCom.Avviso("a.csv", CDC_FiatECardWallet.TipoFileCDC.APP, carta);
        assertTrue(app.contains("Transazioni dell'app") && app.contains("fra quelle della carta"), app);
        assertTrue(CaricaCsvCryptoCom.Avviso("a.csv", CDC_FiatECardWallet.TipoFileCDC.FIAT_WALLET, carta).contains("Fiat Wallet Crypto.com"));
        assertTrue(CaricaCsvCryptoCom.Avviso("a.csv", CDC_FiatECardWallet.TipoFileCDC.SCONOSCIUTO, carta).contains("manca l'intestazione"));
        assertEquals("1.200 righe nuove caricate da 2 file (1.927 in tutto).", CaricaCsvCryptoCom.Righe(new int[] {1200, 1927}, 2));
    }

    @Test
    void leRigheDelGraficoSonoDaDueACinque() {
        for (double a : new double[] {0.4, 1, 7, 15, 40, 99, 100, 380, 412, 950, 1500, 2600, 7999, 40000}) {
            double righe = Math.ceil(a / AndamentoConto.Passo(a));
            assertTrue(righe >= 2 && righe <= 5, a + " -> " + AndamentoConto.Passo(a));
        }
    }

    @Test
    void ilRapportoSiScriveSenzaFinestre() throws IOException {
        ContoCryptoCom k = conto(Quale.CARTA, CARTA);
        k.ScriviSaldoIniziale(new BigDecimal("1000"));
        k.dataSaldoIniziale = "2024-12-31";
        java.io.File f = cartella.resolve("rapporto.pdf").toFile();
        RapportoCryptoCom.Scrivi(k, Principale_Periodo.Anno(2025), Riga::Nome, f);
        try (com.lowagie.text.pdf.PdfReader r = new com.lowagie.text.pdf.PdfReader(Files.readAllBytes(f.toPath()))) {
            StringBuilder t = new StringBuilder();
            for (int i = 1; i <= r.getNumberOfPages(); i++) t.append(new com.lowagie.text.pdf.parser.PdfTextExtractor(r).getTextFromPage(i)).append(' ');
            String x = t.toString().replaceAll("\\s+", " ");
            assertTrue(x.contains("1.250,00") && x.contains("01/01/2025") && x.contains("giacenza iniziale") && x.contains("Bottega Due"), x);
            assertFalse(x.contains("1250.0"));
        }
        assertThrows(IOException.class, () -> RapportoCryptoCom.Scrivi(k, Principale_Periodo.Anno(2025), Riga::Nome, cartella.toFile()));
    }
}
