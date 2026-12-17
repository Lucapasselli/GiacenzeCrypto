package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Il riepilogo per anno della scheda Dashboard ({@link Principale_Dashboard}): somma i campi già calcolati dal motore con le
 * regole dei tre riquadri della tabella movimenti, tiene i derivati a parte e non perde righe. Dati inventati.
 */
class Principale_DashboardTest {

    private static BigDecimal bd(String s) {
        return new BigDecimal(s);
    }

    /** Una riga: data, exchange, wallet, vendita, costo, plusvalenza e flag "con effetto sul riepilogo" ({@code v[33]}). */
    private static String[] riga(String data, String exchange, String wallet, String vendita, String costo, String plus, String flag) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replace("-", "") + "000000_" + exchange + "_" + wallet + "_1_TR";
        v[1] = data;
        v[3] = exchange;
        v[4] = wallet;
        v[15] = vendita;
        v[16] = costo;
        v[19] = plus;
        v[33] = flag;
        return v;
    }

    private static List<String[]> registro() {
        List<String[]> r = new ArrayList<>();
        r.add(riga("2024-03-01 10:00", "Binance", "Principale", "100", "60", "40", "S"));
        r.add(riga("2024-05-01 10:00", "Binance", "Principale", "50", "80", "-30", "S"));
        // Un reddito (reward): ha una plusvalenza ma non entra fra costi e corrispettivi
        r.add(riga("2024-06-01 10:00", "Ledger", "", "7", "0", "5", ""));
        r.add(riga("2025-01-10 10:00", "Binance", "Principale", "200", "150", "50", "S"));
        return r;
    }

    @Test
    void ilRiepilogoDiUnAnnoEQuelloDeiRiquadriDellaTabella() {
        Principale_Dashboard.Riepilogo r = Principale_Dashboard.Calcola(registro(), Map.of());
        Principale_Dashboard.RigaAnno a2024 = r.anno(2024);
        Principale_PlusvalenzeAliquote.Riga riquadri = Principale_PlusvalenzeAliquote.Totali(
                registro().stream().filter(v -> v[1].startsWith("2024")).toList());
        assertEquals(riquadri.costi, a2024.costi());
        assertEquals(riquadri.vendite, a2024.corrispettivi());
        assertEquals(riquadri.plusvalenza, a2024.netto());
        assertEquals(3, a2024.movimenti());
    }

    @Test
    void plusvalenzeEMinusvalenzeSonoLaParteDiOgniRigaNonIlSegnoDelTotale() {
        Principale_Dashboard.RigaAnno a = Principale_Dashboard.Calcola(registro(), Map.of()).anno(2024);
        assertEquals(0, bd("45").compareTo(a.plusvalenze()), "40 + 5");
        assertEquals(0, bd("-30").compareTo(a.minusvalenze()));
        assertEquals(0, bd("15").compareTo(a.netto()));
        // Il reddito senza effetto sul riepilogo non porta costi né corrispettivi
        assertEquals(0, bd("150").compareTo(a.corrispettivi()));
        assertEquals(0, bd("140").compareTo(a.costi()));
    }

    @Test
    void ilTotaleStoricoEIlTotaleDelleRigheAnnuali() {
        Principale_Dashboard.Riepilogo r = Principale_Dashboard.Calcola(registro(), Map.of());
        assertEquals(2, r.anni().size());
        assertEquals(2024, r.anni().get(0).anno(), "dal più vecchio");
        BigDecimal netti = r.anni().stream().map(Principale_Dashboard.RigaAnno::netto).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, netti.compareTo(r.totale().netto()));
        assertEquals(r.anni().stream().mapToInt(Principale_Dashboard.RigaAnno::movimenti).sum(), r.totale().movimenti());
        assertEquals(0, r.totale().anno());
    }

    @Test
    void unaRigaSenzaDataNonEntraInNessunAnnoMaSiConta() {
        List<String[]> r = registro();
        r.add(riga("", "Binance", "Principale", "10", "5", "5", "S"));
        r.add(riga("data guasta", "Binance", "Principale", "10", "5", "5", "S"));
        Principale_Dashboard.Riepilogo ri = Principale_Dashboard.Calcola(r, Map.of());
        assertEquals(2, ri.senzaData());
        assertEquals(registro().size(), ri.totale().movimenti(), "il totale resta la somma degli anni");
    }

    @Test
    void iDerivatiStannoAPartePerAnnoENonEntranoNellaPlusvalenza() {
        List<String[]> r = registro();
        String[] d = riga("2025-02-01 10:00", "OKX", "Derivati", "", "", "", "");
        d[46] = "12.50";
        r.add(d);
        Principale_Dashboard.Riepilogo ri = Principale_Dashboard.Calcola(r, Map.of());
        assertNull(ri.anno(2024).derivati(), "un anno senza derivati non mostra zero");
        assertEquals(0, bd("12.50").compareTo(ri.anno(2025).derivati()));
        assertEquals(0, bd("50").compareTo(ri.anno(2025).netto()), "[46] non è in v[19]");
        assertEquals(0, bd("12.50").compareTo(ri.totale().derivati()));
    }

    @Test
    void walletEDocumentiSonoDistintiPerAnno() {
        List<String[]> r = registro();
        r.get(0)[41] = "3|5,6";
        r.get(1)[41] = "3";
        r.get(3)[41] = "9";
        Principale_Dashboard.Riepilogo ri = Principale_Dashboard.Calcola(r, Map.of());
        assertEquals(2, ri.anno(2024).wallet(), "Binance / Principale e Ledger");
        assertEquals(3, ri.anno(2024).documenti(), "origine 3 più i supporti 5 e 6, il 3 una volta sola");
        assertEquals(1, ri.anno(2025).documenti());
        assertEquals(4, ri.totale().documenti());
    }

    @Test
    void ledichiarazioniDichiaranoLoStatoMigliorePerFamiglia() {
        List<Dichiarazioni.Dichiarazione> elenco = new ArrayList<>();
        elenco.add(dich(Dichiarazioni.Famiglia.RW, "2024", false));
        elenco.add(dich(Dichiarazioni.Famiglia.RW, "2024", true));
        elenco.add(dich(Dichiarazioni.Famiglia.RT, "2024", false));
        elenco.add(dich(Dichiarazioni.Famiglia.RT, "2025", false));
        elenco.add(dich(Dichiarazioni.Famiglia.RT, "", true));
        Map<Integer, String> t = Principale_Dashboard.DichiarazioniPerAnno(elenco);
        assertEquals("RT archiviata · RW definitiva", t.get(2024));
        assertEquals("RT archiviata", t.get(2025));
        assertEquals(2, t.size(), "una dichiarazione senza anno non si attribuisce a nessuno");
        Principale_Dashboard.RigaAnno a = Principale_Dashboard.Calcola(registro(), t).anno(2024);
        assertNotNull(a);
        assertEquals("RT archiviata · RW definitiva", a.dichiarazioni());
    }

    @Test
    void gliImportiSiScrivonoComeNellaScheda() {
        assertEquals("€ 1.234,50", Principale_Dashboard.Euro(bd("1234.5")));
        assertEquals("-€ 1.234,50", Principale_Dashboard.Euro(bd("-1234.5")));
        assertEquals("+€ 40,00", Principale_Dashboard.EuroConSegno(bd("40")));
        assertEquals("-€ 30,00", Principale_Dashboard.EuroConSegno(bd("-30")));
        assertEquals("€ 0,00", Principale_Dashboard.EuroConSegno(BigDecimal.ZERO));
        assertEquals("-", Principale_Dashboard.Euro(null));
    }

    /** Un movimento del tipo dato (DC, PC...) con i campi che contano per gli errori. */
    private static String[] conTipo(String data, String tipo) {
        String[] v = riga(data, "Binance", "Principale", "10", "5", "5", "S");
        v[0] = data.replace("-", "").replace(" ", "").replace(":", "") + "00_Binance_Principale_1_" + tipo;
        v[32] = "SI";
        return v;
    }

    @Test
    void gliErroriDiUnAnnoSonoQuelliCheStannoNelleRighe() {
        List<String[]> r = new ArrayList<>();
        String[] nonClassificato = conTipo("2024-03-01 10:00", "DC");
        nonClassificato[11] = "BTC";
        nonClassificato[13] = "1";
        r.add(nonClassificato);
        String[] classificato = conTipo("2024-03-02 10:00", "PC");
        classificato[8] = "BTC";
        classificato[10] = "-1";
        classificato[18] = "PWN - PRELIEVO";
        r.add(classificato);
        String[] scam = conTipo("2024-03-03 10:00", "DC");
        scam[11] = "FAKE **";
        scam[13] = "1";
        r.add(scam);
        String[] automatico = conTipo("2024-03-04 10:00", "DC");
        automatico[11] = "BTC";
        automatico[13] = "1";
        automatico[22] = "AU";
        r.add(automatico);
        String[] senzaPrezzo = conTipo("2024-04-01 10:00", "TR");
        senzaPrezzo[32] = "NO";
        senzaPrezzo[15] = "0.00";
        r.add(senzaPrezzo);
        String[] lifo = conTipo("2025-01-01 10:00", "VC");
        lifo[38] = "AB";
        r.add(lifo);
        Principale_Dashboard.Riepilogo ri = Principale_Dashboard.Calcola(r, Map.of());
        Principale_Dashboard.ErroriAnno e24 = ri.anno(2024).errori();
        assertEquals(1, e24.nonClassificati(), "solo il deposito senza causale, non SCAM, non automatico");
        assertEquals(1, e24.senzaPrezzo());
        assertEquals(0, e24.lifoMancante());
        assertEquals(1, ri.anno(2025).errori().lifoMancante(), "la lettera A fra le altre");
        assertEquals(0, ri.anno(2025).errori().nonClassificati());
        // La somma degli anni è il totale: con righe tutte datate è anche quello che conta il pulsante
        int somma = ri.anni().stream().mapToInt(a -> a.errori().totale()).sum();
        assertEquals(somma, ri.totale().errori().totale());
        assertEquals(3, somma);
    }

    @Test
    void ilConteggioSenzaPrezzoDiCiOCheDiceLaFunzioneOriginale() {
        // I casi in cui la funzione non cerca niente in rete: il campo 32 pieno, oppure vuoto con un valore
        String[][] casi = {{"SI", "5"}, {"Si", "5"}, {"SI", "0.00"}, {"NO", "5"}, {"NO", "0.00"}, {"", "5"}, {"X", "5"}, {"X", "0.00"}};
        for (String[] c : casi) {
            for (String scam : new String[] {"BTC", "FAKE **"}) {
                String[] v = riga("2024-03-01 10:00", "Binance", "Principale", c[1], "", "", "");
                v[32] = c[0];
                v[11] = scam;
                boolean attesa = !Prezzi.isMovimentoPrezzato(v.clone());
                assertEquals(attesa, Principale_Errori.SenzaPrezzo(v), "campo 32 '" + c[0] + "', valore " + c[1] + ", moneta " + scam);
            }
        }
    }

    @Test
    void ilValoreDellAnnoSommaInizioEFineEContaIPrezziMancanti() {
        Map<String, List<String[]>> righe = new java.util.TreeMap<>();
        List<String[]> g1 = new ArrayList<>();
        g1.add(rigaGiacenza("BTC", "100.50", "250.25", ""));
        g1.add(rigaGiacenza("ETH", null, "10", ""));
        g1.add(rigaGiacenza("DOGE", "0.0000", "0.0000", Calcoli_RW_Giacenze.ERRORE_GIACENZA_NEGATIVA));
        righe.put("Wallet 1", g1);
        righe.put("Wallet 2", List.of(rigaGiacenza("BTC", "1", null, ""), rigaGiacenza("SOL", "2", "3", ""),
                rigaGiacenza("FAKE **", null, null, "")));
        Principale_Dashboard.ValoreAnno v = Principale_Dashboard.ValoreDaRighe(righe, true, "2024-12-31");
        assertEquals(0, bd("103.50").compareTo(v.inizio()), "100.50 + 0 + 0 + 1 + 2, il prezzo mancante non è zero ma non si somma");
        assertEquals(0, bd("263.25").compareTo(v.fine()), "250.25 + 10 + 0 + 3");
        assertEquals(2, v.senzaPrezzo(), "ETH all'inizio e BTC alla fine del secondo gruppo, ognuno una volta, e il token SCAM non conta");
        assertEquals(1, v.negative(), "lo zero con giacenza negativa non è un prezzo mancante");
        Principale_Dashboard.ValoreAnno soloInizio = Principale_Dashboard.ValoreDaRighe(righe, false, null);
        assertNull(soloInizio.fine());
        assertEquals(1, soloInizio.senzaPrezzo(), "solo ETH: la fine non si guarda");
    }

    @Test
    void unWalletApertoNellAnnoNonEntraNelValoreDiInizioAnno() {
        // Il 1° gennaio alle 00:00 quel wallet non c'era: l'inizio dell'anno deve essere la fine dell'anno prima
        String[] apertura = rigaGiacenza("USDT", "10", "15", "");
        apertura[12] = Calcoli_RW_Giacenze.CAUSALE_APERTURA_WALLET + "Fine Anno";
        String[] apertoSenzaPrezzo = rigaGiacenza("SOL", null, "12", "");
        apertoSenzaPrezzo[12] = Calcoli_RW_Giacenze.CAUSALE_APERTURA_WALLET + "Fine Anno";
        Map<String, List<String[]>> righe = new java.util.TreeMap<>();
        righe.put("Wallet 1", List.<String[]>of(rigaGiacenza("BTC", "100", "120", "")));
        righe.put("Wallet 2", List.<String[]>of(apertura, apertoSenzaPrezzo));
        Principale_Dashboard.ValoreAnno v = Principale_Dashboard.ValoreDaRighe(righe, true, "2024-12-31");
        assertEquals(0, bd("100").compareTo(v.inizio()), "solo il wallet già esistente");
        assertEquals(0, bd("147").compareTo(v.fine()), "la fine comprende tutto: 120 + 15 + 12");
        assertEquals(0, v.senzaPrezzo(), "il prezzo iniziale mancante di un rigo di apertura non è un prezzo mancante");
    }

    /** Una riga di giacenza con la quantità di fine ({@code [8]}), per la composizione. */
    private static String[] rigaConQuantita(String moneta, String qtaFine, String valoreFine) {
        String[] r = rigaGiacenza(moneta, "1", valoreFine, "");
        r[8] = qtaFine;
        return r;
    }

    @Test
    void laComposizioneUnisceIGruppiESommaAlValoreDiFine() {
        Map<String, List<String[]>> righe = new java.util.TreeMap<>();
        righe.put("Wallet 1", List.of(rigaConQuantita("BTC", "0.5", "30000"), rigaConQuantita("ETH", "2", "4000"),
                rigaConQuantita("DOGE", "-3", "0.0000")));
        //La stessa moneta in un altro gruppo si somma, una senza prezzo e una SCAM senza prezzo non hanno una posizione
        righe.put("Wallet 2", List.of(rigaConQuantita("BTC", "0.25", "15000"), rigaConQuantita("SOL", "10", null),
                rigaConQuantita("FAKE **", "1000", null), rigaConQuantita("DOGE", "5", "1.50")));
        Principale_Dashboard.ValoreAnno v = Principale_Dashboard.ValoreDaRighe(righe, true, "2024-12-31");
        Principale_Dashboard.Composizione c = v.composizione();
        assertNotNull(c);
        assertEquals(List.of("BTC", "ETH", "DOGE"), c.posizioni().stream().map(Principale_Dashboard.Posizione::moneta).toList(),
                "in ordine di valore, e DOGE ha una posizione solo per il gruppo in cui vale qualcosa");
        assertEquals(0, bd("45000").compareTo(c.posizioni().get(0).valore()), "BTC dei due gruppi");
        assertEquals(0, bd("0.75").compareTo(c.posizioni().get(0).quantita()));
        assertEquals(0, bd("5").compareTo(c.posizioni().get(2).quantita()),
                "la quantità segue il valore: i -3 del gruppo dove vale zero non si sottraggono ai 5 che valgono");
        assertEquals(List.of("SOL"), c.senzaPrezzo(), "la SCAM senza prezzo non si segnala, come per i contatori");
        assertEquals(0, v.fine().compareTo(c.Totale()), "la torta somma al riquadro Valore a fine anno");
        assertNull(Principale_Dashboard.ValoreDaRighe(righe, false, null).composizione(), "senza fine non c'è una composizione");
    }

    @Test
    void laComposizionePerGruppoTieneLeQuantitaDiOgniGruppoESommaAlValoreDiFine() {
        Map<String, List<String[]>> righe = new java.util.TreeMap<>();
        righe.put("Wallet 1", List.<String[]>of(rigaConQuantita("BTC", "0.5", "30000"), rigaConQuantita("ETH", "2", "4000"),
                rigaConQuantita("DOGE", "-3", "0.0000")));
        righe.put("Wallet 2", List.<String[]>of(rigaConQuantita("BTC", "0.25", "15000"), rigaConQuantita("SOL", "10", null),
                rigaConQuantita("DOGE", "5", "1.50")));
        Principale_Dashboard.ValoreAnno v = Principale_Dashboard.ValoreDaRighe(righe, true, "2024-12-31");
        Map<String, Principale_Dashboard.Composizione> g = v.perGruppo();
        assertEquals(java.util.Set.of("Wallet 1", "Wallet 2"), g.keySet());
        assertEquals(0, bd("34000").compareTo(g.get("Wallet 1").Totale()));
        assertEquals(0, bd("15001.50").compareTo(g.get("Wallet 2").Totale()));
        assertEquals(0, v.fine().compareTo(g.values().stream().map(Principale_Dashboard.Composizione::Totale)
                .reduce(BigDecimal.ZERO, BigDecimal::add)), "i gruppi sommano al riquadro Valore a fine anno");
        //La stessa moneta in due gruppi: ognuno ha la sua quantità, il totale delle monete le somma
        assertEquals(0, bd("0.5").compareTo(g.get("Wallet 1").posizioni().get(0).quantita()));
        assertEquals(0, bd("0.25").compareTo(g.get("Wallet 2").posizioni().get(0).quantita()));
        assertEquals(List.of("BTC", "ETH"), g.get("Wallet 1").posizioni().stream().map(Principale_Dashboard.Posizione::moneta).toList(),
                "DOGE vale zero nel gruppo 1: nessuna posizione");
        //Una moneta senza prezzo si segnala solo nel gruppo che la possiede
        assertEquals(List.of(), g.get("Wallet 1").senzaPrezzo());
        assertEquals(List.of("SOL"), g.get("Wallet 2").senzaPrezzo());
        //I prezzi di adesso riscrivono il record: la divisione per gruppo deve restare
        assertEquals(g, v.ConPrezziIstantanei(1234L, 1).perGruppo());
        assertTrue(Principale_Dashboard.ValoreDaRighe(righe, false, null).perGruppo().isEmpty(), "senza fine non c'è niente da dividere");
    }

    @Test
    void leFettePerGruppoUsanoIlNomeConAliasEIlTotaleDelGruppo() {
        Map<String, List<String[]>> righe = new java.util.TreeMap<>();
        righe.put("Wallet 1", List.<String[]>of(rigaConQuantita("BTC", "1", "300")));
        righe.put("Wallet 2", List.<String[]>of(rigaConQuantita("BTC", "1", "100"), rigaConQuantita("ETH", "1", "100")));
        righe.put("Wallet 3", List.<String[]>of(rigaConQuantita("DOGE", "5", "0.0000")));
        Principale_Dashboard.ValoreAnno v = Principale_Dashboard.ValoreDaRighe(righe, true, "2024-12-31");
        Map<String, String[]> alias = Map.of("Wallet 2", new String[] {"Wallet 2", "Binance"}, "Wallet 1", new String[] {"Wallet 1", " "});
        List<Principale_Dashboard.Fetta> fette = Principale_Dashboard.FettePerGruppo(v.perGruppo(), g -> Principale_Dashboard.NomeGruppo(g, alias));
        assertEquals(List.of("Wallet 1", "Wallet 2 ( Binance )"), fette.stream().map(Principale_Dashboard.Fetta::etichetta).toList(),
                "un gruppo senza alias (o con alias vuoto) ha il suo nome, un gruppo senza valore non ha una fetta");
        assertEquals(0, bd("300").compareTo(fette.get(0).valore()));
        assertEquals(0, bd("200").compareTo(fette.get(1).valore()));
        assertEquals(0, v.fine().compareTo(fette.stream().map(Principale_Dashboard.Fetta::valore).reduce(BigDecimal.ZERO, BigDecimal::add)));
        assertEquals("Wallet 9", Principale_Dashboard.NomeGruppo("Wallet 9", null));
    }

    @Test
    void unTokenScamConUnPrezzoFaPartedelValoreEquindiDellaTorta() {
        //Una sola regola: il riquadro Valore a fine anno conta ogni valore numerico, e la torta lo stesso
        Map<String, List<String[]>> righe = Map.of("Wallet 1", List.of(rigaConQuantita("BTC", "1", "100"), rigaConQuantita("TRUFFA **", "9", "7")));
        Principale_Dashboard.ValoreAnno v = Principale_Dashboard.ValoreDaRighe(righe, true, "2024-12-31");
        assertEquals(0, bd("107").compareTo(v.fine()));
        assertEquals(0, v.fine().compareTo(v.composizione().Totale()));
    }

    private static List<Principale_Dashboard.Posizione> posizioni(String... valori) {
        List<Principale_Dashboard.Posizione> l = new ArrayList<>();
        for (int i = 0; i < valori.length; i++) l.add(new Principale_Dashboard.Posizione("T" + i, BigDecimal.ONE, bd(valori[i])));
        return l;
    }

    @Test
    void leFetteDellaTortaRaggruppanoLeMonetePiccoleInAltri() {
        //Dodici monete: le prime otto (tutte sopra il 2%) hanno la loro fetta, le altre quattro vanno insieme
        List<Principale_Dashboard.Posizione> p = posizioni("1000", "900", "800", "700", "600", "500", "400", "300", "200", "100", "50", "50");
        List<Principale_Dashboard.Fetta> fette = Principale_Dashboard.Fette(p);
        assertEquals(9, fette.size());
        assertEquals("T0", fette.get(0).etichetta());
        Principale_Dashboard.Fetta altri = fette.get(8);
        assertTrue(altri.altri());
        assertEquals("Altri (4)", altri.etichetta());
        assertEquals(4, altri.contenute().size());
        assertEquals(0, bd("400").compareTo(altri.valore()));
        BigDecimal somma = BigDecimal.ZERO;
        for (Principale_Dashboard.Fetta f : fette) somma = somma.add(f.valore());
        assertEquals(0, bd("5600").compareTo(somma), "le fette sommano alle posizioni");
    }

    @Test
    void unaMonetaPiccolaDaSolaResta_conIlSuoNomeEUnaSogliaDelDuePerCento() {
        //Otto grandi e una sola piccola: «Altri» di una moneta non avrebbe senso
        List<Principale_Dashboard.Fetta> fette = Principale_Dashboard.Fette(posizioni("100", "100", "100", "100", "100", "100", "100", "100", "10"));
        assertEquals(9, fette.size());
        assertEquals("T8", fette.get(8).etichetta());
        assertTrue(!fette.get(8).altri());
        //Sotto il 2% del totale una moneta non ha la fetta sua, anche se le fette non sono finite
        List<Principale_Dashboard.Fetta> poche = Principale_Dashboard.Fette(posizioni("1000", "500", "10", "5"));
        assertEquals(List.of("T0", "T1", "Altri (2)"), poche.stream().map(Principale_Dashboard.Fetta::etichetta).toList());
        //Una moneta sola è una fetta intera, nessun possedimento nessuna fetta
        assertEquals(1, Principale_Dashboard.Fette(posizioni("5")).size());
        assertTrue(Principale_Dashboard.Fette(List.of()).isEmpty());
    }

    @Test
    void ilTotaleStoricoGuardaLAnnoInCorso() {
        assertEquals(2024, Principale_Dashboard.AnnoValore(2024, LocalDate.of(2026, 12, 12)), "un anno scelto resta quello");
        assertEquals(2026, Principale_Dashboard.AnnoValore(0, LocalDate.of(2026, 12, 12)), "il registro finisce oggi");
        assertEquals(2025, Principale_Dashboard.AnnoValore(0, LocalDate.of(2026, 1, 1)), "il 1° gennaio l'anno in corso non ha ancora un giorno da valutare");
        assertEquals(2026, Principale_Dashboard.AnnoValore(0, LocalDate.of(2026, 1, 2)));
    }

    @Test
    void quotaEQuantitaDellaTorta() {
        assertEquals("25.00", Principale_Dashboard.Quota(bd("1"), bd("4")).toPlainString());
        assertEquals("33.33", Principale_Dashboard.Quota(bd("1"), bd("3")).toPlainString());
        assertEquals("0.00", Principale_Dashboard.Quota(bd("1"), BigDecimal.ZERO).toPlainString(), "totale zero: nessuna divisione");
        assertEquals("0,00000001", Principale_Dashboard.Quantita(bd("1E-8")), "mai la notazione scientifica");
        assertEquals("1500", Principale_Dashboard.Quantita(bd("1.5E3")));
        assertEquals("12,5", Principale_Dashboard.Quantita(bd("12.500")));
        assertEquals("0", Principale_Dashboard.Quantita(bd("0.000")));
    }

    private static String[] rigaGiacenza(String moneta, String inizio, String fine, String errore) {
        String[] r = new String[17];
        Arrays.fill(r, "");
        r[2] = moneta;
        r[7] = moneta;
        r[5] = inizio;
        r[10] = fine;
        r[15] = errore;
        return r;
    }

    @Test
    void ilFineAnnoDellAnnoInCorsoEIeri() {
        LocalDate oggi = LocalDate.of(2026, 11, 27);
        assertEquals("2025-12-31", Principale_Dashboard.FineValutazione(2025, oggi));
        assertEquals("2026-11-26", Principale_Dashboard.FineValutazione(2026, oggi));
        assertNull(Principale_Dashboard.FineValutazione(2027, oggi), "un anno futuro non si valuta");
        assertNull(Principale_Dashboard.FineValutazione(2026, LocalDate.of(2026, 1, 1)), "il 1° gennaio non c'è ancora un ieri dell'anno");
        assertTrue(Principale_Dashboard.FineValutazione(2026, LocalDate.of(2026, 1, 2)).equals("2026-01-01"));
    }

    /** Un movimento del capitale: data, categoria (ultimo segmento dell'ID), campo 5, campo 18 e valore in euro ({@code v[15]}). */
    private static String[] mov(String data, String categoria, String campo5, String campo18, String valore) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replace("-", "") + "000000_Exchange_Principale_1_" + categoria;
        v[1] = data;
        v[3] = "Exchange";
        v[4] = "Principale";
        v[5] = campo5;
        v[8] = "USDC";
        v[10] = "-1";
        v[11] = "USDC";
        v[13] = "1";
        v[15] = valore;
        v[18] = campo18;
        v[33] = "";
        return v;
    }

    private static Principale_Dashboard.Flusso flusso(String categoria, String campo5, String campo18, String valore) {
        return Principale_Dashboard.Flusso(mov("2024-01-01 10:00", categoria, campo5, campo18, valore));
    }

    @Test
    void ilCapitaleContaGliEuroEntratiDallEsternoEQuelliUsciti() {
        assertEquals(0, bd("100").compareTo(flusso("DF", "DEPOSITO FIAT", "", "100").investito()));
        assertEquals(0, bd("80").compareTo(flusso("DC", "ACQUISTO CRYPTO", "DAC - Acquisto Crypto", "80").investito()));
        assertEquals(0, bd("30").compareTo(flusso("PF", "PRELIEVO FIAT", "", "30").cashout()));
        assertEquals(0, bd("20").compareTo(flusso("PF", "SPESA CON CARTA", "", "20").cashout()));
        assertEquals(0, bd("15").compareTo(flusso("PC", "SPESA CON CARTA", "PCO - SPESA CON CARTA", "15").cashout()));
        assertEquals(0, bd("5").compareTo(flusso("PC", "CASHOUT O SIMILARE", "PCO - CASHOUT O SIMILARE", "5").cashout()));
    }

    @Test
    void iRimborsiCartaTolgonoDalCashoutEnonSonoInvestimenti() {
        Principale_Dashboard.Flusso rimborso = flusso("DF", "RIMBORSO SU CARTA", "", "4");
        assertEquals(0, bd("-4").compareTo(rimborso.cashout()));
        assertEquals(0, BigDecimal.ZERO.compareTo(rimborso.investito()));
        Principale_Dashboard.Flusso annullo = flusso("DC", "ANNULLO SPESA CARTA", "DAC - Annullo spesa carta", "1");
        assertEquals(0, bd("-1").compareTo(annullo.cashout()));
        assertEquals(0, BigDecimal.ZERO.compareTo(annullo.investito()));
    }

    @Test
    void leCommissioniNonEntranoNelCapitaleNemmenoSeSonoClassificateComeCashout() {
        assertEquals(Principale_Dashboard.Flusso.NESSUNO, flusso("PC", "COMMISSIONI", "PCO - Cashout, acquisti con crypto", "3"));
        assertEquals(Principale_Dashboard.Flusso.NESSUNO, flusso("PC", "COMMISSIONE", "PCO - Commissione", "3"));
        assertEquals(Principale_Dashboard.Flusso.NESSUNO, flusso("CM", "COMMISSIONI", "", "3"));
    }

    @Test
    void gliGirocontiGliAcquistiGiaPagatiELeVenditeNonSonoFlussiDiCapitale() {
        assertEquals(Principale_Dashboard.Flusso.NESSUNO, flusso("PF", "TRASFERIMENTO TRA WALLET", "PTW - Trasferimento tra Wallet di proprieta", "50"));
        assertEquals(Principale_Dashboard.Flusso.NESSUNO, flusso("DF", "TRASFERIMENTO TRA WALLET", "DTW - Trasferimento tra Wallet di proprieta", "50"));
        assertEquals(Principale_Dashboard.Flusso.NESSUNO, flusso("AC", "ACQUISTO CRYPTO", "", "50"), "pagato con euro già depositato");
        assertEquals(Principale_Dashboard.Flusso.NESSUNO, flusso("VC", "VENDITA CRYPTO", "", "50"), "se l'euro esce c'è il prelievo FIAT");
        assertEquals(Principale_Dashboard.Flusso.NESSUNO, flusso("DC", "DEPOSITO CRYPTO", "", "50"), "costo di provenienza ignoto");
        assertEquals(Principale_Dashboard.Flusso.NESSUNO, flusso("RW", "EARN", "", "50"), "una reward non è capitale investito");
    }

    @Test
    void iFondiDiUnPrestitoELaLiquidazioneDelCollateraleNonSonoFlussiDiCapitale() {
        assertEquals(Principale_Dashboard.Flusso.NESSUNO,
                flusso("DC", "PRESTITO", GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, "500"), "i fondi presi in prestito non sono capitale versato");
        assertEquals(Principale_Dashboard.Flusso.NESSUNO,
                flusso("PC", "LIQUIDAZIONE PRESTITO", GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO, "300"), "nessun euro esce");
        //Un acquisto vero resta investito
        assertEquals(0, bd("80").compareTo(flusso("DC", "ACQUISTO CRYPTO", "DAC - Acquisto Crypto", "80").investito()));
    }

    private static List<String[]> registroCapitale() {
        List<String[]> r = new ArrayList<>();
        r.add(mov("2023-02-01 10:00", "DF", "DEPOSITO FIAT", "", "1000"));
        r.add(mov("2023-03-01 10:00", "PF", "PRELIEVO FIAT", "", "100"));
        r.add(mov("2024-02-01 10:00", "DF", "DEPOSITO FIAT", "", "500"));
        r.add(mov("2024-04-01 10:00", "PC", "SPESA CON CARTA", "PCO - SPESA CON CARTA", "200"));
        r.add(mov("2025-05-01 10:00", "PF", "PRELIEVO FIAT", "", "2000"));
        // Non classificati: né investito né cashout, ma dichiarati
        r.add(mov("2024-06-01 10:00", "PC", "PRELIEVO CRYPTO", "", "300"));
        r.add(mov("2025-06-01 10:00", "DC", "DEPOSITO CRYPTO", "", "40"));
        return r;
    }

    @Test
    void ilCapitaleARischioECumulatoDalPrimoAnnoENonScendeSottoZero() {
        Principale_Dashboard.Riepilogo r = Principale_Dashboard.Calcola(registroCapitale(), Map.of());
        Principale_Dashboard.Capitale c2023 = r.anno(2023).capitale();
        assertEquals(0, bd("1000").compareTo(c2023.investito()));
        assertEquals(0, bd("100").compareTo(c2023.cashout()));
        assertEquals(0, bd("900").compareTo(c2023.aRischio()));
        Principale_Dashboard.Capitale c2024 = r.anno(2024).capitale();
        assertEquals(0, bd("1500").compareTo(c2024.investitoCumulato()));
        assertEquals(0, bd("300").compareTo(c2024.cashoutCumulato()));
        assertEquals(0, bd("1200").compareTo(c2024.aRischio()));
        assertEquals(0, bd("300").compareTo(c2024.nettoAnno()), "500 - 200");
        Principale_Dashboard.Capitale c2025 = r.anno(2025).capitale();
        assertEquals(0, BigDecimal.ZERO.compareTo(c2025.aRischio()), "più cashout che investito: nessun rischio");
        assertEquals(0, bd("800").compareTo(c2025.oltreInvestito()), "2300 usciti contro 1500 entrati");
    }

    @Test
    void ilTotaleStoricoDelCapitaleEQuelloDelleRigheAnnuali() {
        Principale_Dashboard.Riepilogo r = Principale_Dashboard.Calcola(registroCapitale(), Map.of());
        BigDecimal investito = r.anni().stream().map(a -> a.capitale().investito()).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal cashout = r.anni().stream().map(a -> a.capitale().cashout()).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, investito.compareTo(r.totale().capitale().investito()));
        assertEquals(0, cashout.compareTo(r.totale().capitale().cashout()));
        assertEquals(0, r.totale().capitale().investitoCumulato().compareTo(investito));
        assertEquals(0, r.anno(2025).capitale().cashoutCumulato().compareTo(cashout), "l'ultimo anno cumula tutto");
    }

    @Test
    void iNonClassificatiSiDichiaranoEnonEntranoNelConto() {
        Principale_Dashboard.Riepilogo r = Principale_Dashboard.Calcola(registroCapitale(), Map.of());
        Principale_Dashboard.NonInclusi fino2024 = Principale_Dashboard.NonInclusiFinoAnno(r, 2024);
        assertEquals(1, fino2024.prelievi());
        assertEquals(0, bd("300").compareTo(fino2024.valorePrelievi()));
        assertEquals(0, fino2024.depositi(), "il deposito è del 2025");
        Principale_Dashboard.NonInclusi tutti = Principale_Dashboard.NonInclusiFinoAnno(r, 0);
        assertEquals(1, tutti.depositi());
        assertEquals(2, tutti.totale());
        assertNull(Principale_Dashboard.NonInclusiFinoAnno(Principale_Dashboard.Calcola(List.of(), Map.of()), 0).Testo());
        assertTrue(tutti.Testo().contains("1 prelievo") && tutti.Testo().contains("1 deposito"), tutti.Testo());
    }

    /** Il numero che la scheda di una voce mostra per una riga del riepilogo. */
    private static BigDecimal numeroScheda(Principale_Dashboard.Voce voce, Principale_Dashboard.RigaAnno r) {
        return switch (voce) {
            case COSTI -> r.costi();
            case CORRISPETTIVI -> r.corrispettivi();
            case NETTO -> r.netto();
            case PLUSVALENZE -> r.plusvalenze();
            case MINUSVALENZE -> r.minusvalenze();
            case INVESTITO -> r.capitale().investito();
            case CASHOUT -> r.capitale().cashout();
            case CAPITALE_NETTO -> r.capitale().nettoAnno();
            case DERIVATI -> r.derivati() == null ? BigDecimal.ZERO : r.derivati();
        };
    }

    /** Un movimento con il solo risultato dei derivati ({@code [46]}). */
    private static String[] derivato(String data, String risultato) {
        String[] v = riga(data, "OKX", "Derivati", "", "", "", "");
        v[Derivati.CAMPO_RISULTATO] = risultato;
        return v;
    }

    @Test
    void lElencoDeiDerivatiTornaAlCentesimoConLaRegolaDelQuadroRT() {
        Principale_Dashboard.Riepilogo ri = Principale_Dashboard.Calcola(registroCompleto(), Map.of());
        List<Principale_Dashboard.Contributo> d2024 = ri.Righe(Principale_Dashboard.Voce.DERIVATI, 2024);
        assertEquals(3, d2024.size());
        assertEquals(0, bd("0.006").compareTo(Principale_Dashboard.Totale(d2024)), "somma semplice delle righe");
        assertEquals(0, bd("0.01").compareTo(ri.anno(2024).derivati()), "0,01 di positivi meno 0,00 di negativi");
        assertEquals(0, bd("0.01").compareTo(Principale_Dashboard.Totale(Principale_Dashboard.Voce.DERIVATI, d2024)));
        assertEquals(1, ri.Righe(Principale_Dashboard.Voce.DERIVATI, 2025).size(), "la riga a zero non c'è");
        assertTrue(ri.Righe(Principale_Dashboard.Voce.DERIVATI, 2023).isEmpty());
        assertNull(ri.anno(2023).derivati());
        assertEquals(0, ri.totale().derivati().compareTo(
                Principale_Dashboard.Totale(Principale_Dashboard.Voce.DERIVATI, ri.Righe(Principale_Dashboard.Voce.DERIVATI, 0))));
    }

    private static List<String[]> registroCompleto() {
        List<String[]> r = new ArrayList<>(registro());
        r.addAll(registroCapitale());
        r.add(mov("2024-07-01 10:00", "DF", "RIMBORSO SU CARTA", "", "4"));
        r.add(mov("2024-07-02 10:00", "PC", "COMMISSIONI", "PCO - Commissione", "3"));
        //Derivati con più di due decimali: il quadro RT arrotonda positivi e negativi dell'anno separatamente
        r.add(derivato("2024-09-01 10:00", "0.005"));
        r.add(derivato("2024-09-02 10:00", "0.005"));
        r.add(derivato("2024-09-03 10:00", "-0.004"));
        r.add(derivato("2025-02-01 10:00", "-12.345"));
        r.add(derivato("2025-02-02 10:00", "0"));
        String[] senzaData = riga("2024-08-01 10:00", "Binance", "Principale", "10", "5", "5", "S");
        senzaData[1] = "";
        r.add(senzaData);
        return r;
    }

    @Test
    void lElencoDiOgniSchedaSommaAlNumeroDellaScheda() {
        Principale_Dashboard.Riepilogo ri = Principale_Dashboard.Calcola(registroCompleto(), Map.of());
        for (Principale_Dashboard.Voce voce : Principale_Dashboard.Voce.values()) {
            for (Principale_Dashboard.RigaAnno a : ri.anni()) {
                BigDecimal elenco = Principale_Dashboard.Totale(voce, ri.Righe(voce, a.anno()));
                assertEquals(0, numeroScheda(voce, a).compareTo(elenco), voce + " " + a.anno());
            }
            BigDecimal storico = Principale_Dashboard.Totale(voce, ri.Righe(voce, 0));
            assertEquals(0, numeroScheda(voce, ri.totale()).compareTo(storico), voce + " totale storico");
        }
    }

    @Test
    void lElencoContieneSoloLeRigheCheMuovonoLaScheda() {
        Principale_Dashboard.Riepilogo ri = Principale_Dashboard.Calcola(registroCompleto(), Map.of());
        assertEquals(1, ri.Righe(Principale_Dashboard.Voce.PLUSVALENZE, 2024).stream().filter(c -> c.importo().signum() > 0)
                .filter(c -> "Ledger".equals(c.v()[3])).count(), "la reward ha una plusvalenza e sta fra le plusvalenze");
        assertEquals(2, ri.Righe(Principale_Dashboard.Voce.PLUSVALENZE, 2024).size());
        assertEquals(1, ri.Righe(Principale_Dashboard.Voce.MINUSVALENZE, 2024).size());
        assertEquals(3, ri.Righe(Principale_Dashboard.Voce.NETTO, 2024).size(), "le righe a plusvalenza zero non ci sono");
        assertEquals(2, ri.Righe(Principale_Dashboard.Voce.COSTI, 2024).size(), "solo le righe con effetto sul riepilogo");
        List<Principale_Dashboard.Contributo> cashout = ri.Righe(Principale_Dashboard.Voce.CASHOUT, 2024);
        assertEquals(2, cashout.size(), "spesa con carta e rimborso, non la commissione");
        assertTrue(cashout.stream().anyMatch(c -> c.importo().signum() < 0), "il rimborso toglie dal cashout");
        assertTrue(ri.Righe(Principale_Dashboard.Voce.INVESTITO, 2024).stream().noneMatch(c -> "RIMBORSO SU CARTA".equals(c.v()[5])));
        assertEquals(3, ri.Righe(Principale_Dashboard.Voce.COSTI, 0).size(), "la riga senza data non è nel totale storico");
        List<Principale_Dashboard.Contributo> netto = ri.Righe(Principale_Dashboard.Voce.NETTO, 0);
        for (int i = 1; i < netto.size(); i++) {
            assertTrue(netto.get(i - 1).v()[0].compareTo(netto.get(i).v()[0]) <= 0, "in ordine di ID");
        }
    }

    @Test
    void iMesiDiUnAnnoSommanoAlleSchedeDellAnnoENonSaltanoIMesiVuoti() {
        Principale_Dashboard.Riepilogo ri = Principale_Dashboard.Calcola(registroCompleto(), Map.of());
        List<Principale_Dashboard.Mese> mesi = ri.mesi();
        assertEquals(java.time.YearMonth.of(2023, 2), mesi.get(0).mese(), "dal primo movimento datato");
        assertEquals(java.time.YearMonth.of(2025, 6), mesi.get(mesi.size() - 1).mese(), "all'ultimo");
        assertEquals(29, mesi.size(), "da febbraio 2023 a giugno 2025, anche i mesi senza movimenti");
        for (Principale_Dashboard.RigaAnno a : ri.anni()) {
            List<Principale_Dashboard.Mese> anno = Principale_Dashboard.MesiDellAnno(mesi, a.anno());
            assertEquals(12, anno.size());
            assertEquals(0, a.netto().compareTo(anno.stream().map(Principale_Dashboard.Mese::netto).reduce(BigDecimal.ZERO, BigDecimal::add)));
            assertEquals(0, a.capitale().investito().compareTo(
                    anno.stream().map(Principale_Dashboard.Mese::investito).reduce(BigDecimal.ZERO, BigDecimal::add)));
            assertEquals(0, a.capitale().cashout().compareTo(
                    anno.stream().map(Principale_Dashboard.Mese::cashout).reduce(BigDecimal.ZERO, BigDecimal::add)));
        }
    }

    @Test
    void ilCapitaleNelTempoADicembreEQuelloDellaSchedaDellAnno() {
        Principale_Dashboard.Riepilogo ri = Principale_Dashboard.Calcola(registroCompleto(), Map.of());
        List<Principale_Dashboard.PuntoCapitale> punti = Principale_Dashboard.CapitaleNelTempo(ri.mesi());
        for (Principale_Dashboard.RigaAnno a : ri.anni()) {
            //Dicembre, o l'ultimo mese del registro se l'anno finisce prima
            Principale_Dashboard.PuntoCapitale fine = punti.stream().filter(p -> p.mese().getYear() == a.anno())
                    .reduce((x, y) -> y).orElseThrow();
            assertEquals(0, a.capitale().investitoCumulato().compareTo(fine.investito()), "investito " + a.anno());
            assertEquals(0, a.capitale().cashoutCumulato().compareTo(fine.cashout()), "cashout " + a.anno());
            assertEquals(0, a.capitale().aRischio().compareTo(fine.aRischio()), "a rischio " + a.anno());
        }
    }

    @Test
    void lElencoDiUnMeseEQuelloDelGrafico() {
        Principale_Dashboard.Riepilogo ri = Principale_Dashboard.Calcola(registroCompleto(), Map.of());
        for (Principale_Dashboard.Mese m : ri.mesi()) {
            assertEquals(0, m.netto().compareTo(Principale_Dashboard.Totale(ri.Righe(Principale_Dashboard.Voce.NETTO, m.mese()))), m.mese() + "");
            assertEquals(0, m.investito().subtract(m.cashout()).compareTo(
                    Principale_Dashboard.Totale(ri.Righe(Principale_Dashboard.Voce.CAPITALE_NETTO, m.mese()))), m.mese() + "");
        }
        List<Principale_Dashboard.Contributo> luglio = ri.Righe(Principale_Dashboard.Voce.CAPITALE_NETTO, java.time.YearMonth.of(2024, 7));
        assertEquals(1, luglio.size(), "il rimborso su carta, non la commissione");
        assertEquals(0, bd("4").compareTo(luglio.get(0).importo()), "il rimborso toglie dal cashout, quindi conta in più");
        assertNull(Principale_Dashboard.MeseDi(""));
        assertTrue(Principale_Dashboard.Mesi(List.of()).isEmpty());
    }

    private static Dichiarazioni.Dichiarazione dich(Dichiarazioni.Famiglia fam, String anno, boolean definitiva) {
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = fam;
        d.Anno = anno;
        d.Definitiva = definitiva;
        return d;
    }
}
