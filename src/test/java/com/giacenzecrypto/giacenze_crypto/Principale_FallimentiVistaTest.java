package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.Principale_Fallimenti.Posizione;
import com.giacenzecrypto.giacenze_crypto.Principale_Fallimenti.Ricevuta;
import com.giacenzecrypto.giacenze_crypto.Principale_FallimentiVista.Procedura;
import com.giacenzecrypto.giacenze_crypto.Principale_FallimentiVista.Stato;
import com.giacenzecrypto.giacenze_crypto.Principale_FallimentiVista.Tappa;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Le tappe, il conto e le finestre della pagina <i>Fallimenti piattaforme</i>, e i dati del piano che seguono il Salva dei movimenti. Dati inventati. */
class Principale_FallimentiVistaTest {

    @TempDir
    static Path tempDir;
    private TreeMap<String, String[]> mappa;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
        FallimentiPiattaforme.CambioUSDEUR = (usd, giorno) -> new BigDecimal(usd).multiply(new BigDecimal("0.9")).toPlainString();
    }

    @AfterAll
    static void chiude() throws Exception {
        FallimentiPiattaforme.CambioUSDEUR = Prezzi::CambioUSDEUR;
        FallimentiPiattaforme.ScartaBuffer();
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    private static String[] mov(String data, String wallet, String sotto, String cat, String mu, String qu, String me, String qe, String euro) {
        String[] v = Principale_PulizieVistaTest.mov(data, wallet, cat, mu, qu, me, qe, euro);
        v[4] = sotto;
        if (cat.equals("DF")) v[5] = "DEPOSITO FIAT";
        return v;
    }

    /** Su Demo 0,8 BTC, 10 ETH e 7.000 euro, più 0,2 BTC in custodia. Su Solo 2 ETH. Dopo arrivano quattro depositi su Coinbase e uno SCAM. */
    static void archivio() {
        mov("2021-01-01 10:00", "Demo", "Earn", "DF", "", "", "EUR", "43600", "43600");
        mov("2021-01-02 10:00", "Demo", "Earn", "AC", "EUR", "-21600", "BTC", "0.8", "21600");
        mov("2021-03-01 10:00", "Demo", "Earn", "AC", "EUR", "-15000", "ETH", "10", "15000");
        mov("2020-12-14 10:00", "Demo", "Custody", "DF", "", "", "EUR", "3200", "3200");
        mov("2020-12-15 10:00", "Demo", "Custody", "AC", "EUR", "-3200", "BTC", "0.2", "3200");
        mov("2021-05-01 10:00", "Solo", "Main", "DF", "", "", "EUR", "4600", "4600");
        mov("2021-05-02 10:00", "Solo", "Main", "AC", "EUR", "-4600", "ETH", "2", "4600");
        mov("2023-06-20 10:05", "Coinbase", "Main", "DC", "", "", "ETH", "0.7", "1150");
        mov("2024-01-15 10:05", "Coinbase", "Main", "DC", "", "", "BTC", "0.25", "9750");
        mov("2024-01-15 10:06", "Coinbase", "Main", "DC", "", "", "ETH", "1.9", "4370");
        mov("2024-01-15 11:06", "Coinbase", "Main", "DC", "", "", "PREMIO **", "5", "0.00");
        mov("2025-09-15 10:05", "Coinbase", "Main", "DC", "", "", "BTC", "0.01", "950");
    }

    static Procedura crea(String piattaforma, String dollari, Map<String, String> valori, String atteso) {
        List<Posizione> l = new ArrayList<>(Principale_Fallimenti.PosizioniAllaData(piattaforma, "2022-07-13"));
        l.removeIf(p -> Principale_FallimentiVista.Custodia(p.SottoWallet));
        for (Posizione p : l) p.ValoreEUR = new BigDecimal(valori.get(p.Moneta));
        FallimentiPiattaforme.Procedura p = new FallimentiPiattaforme.Procedura();
        p.Id = p.NomeBreve = Principale_Fallimenti.NomeBreveProposto(piattaforma);
        p.Exchange = piattaforma;
        p.DataDomanda = "2022-07-13";
        p.CreditoUSD = new BigDecimal(dollari);
        p.RecuperoAtteso = new BigDecimal(atteso);
        assertNull(Principale_Fallimenti.CreaProcedura(p, l));
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        FallimentiPiattaforme.Invalida();
        return leggi(p.Id);
    }

    static Procedura demo() {
        return crea("Demo", "33058.85", Map.of("BTC", "15530.40", "ETH", "9536.68", "EUR", "7000"), "60");
    }

    static Procedura leggi(String id) {
        return Principale_FallimentiVista.Leggi().stream().filter(p -> p.Id().equals(id)).findFirst().orElse(null);
    }

    static Ricevuta deposito(String inizio, boolean natura) {
        String[] v = Principale.MappaCryptoWallet.values().stream().filter(x -> x[0].startsWith(inizio + "00_Coinbase")).findFirst().orElseThrow();
        Ricevuta r = new Ricevuta();
        r.Moneta = v[11];
        r.Qta = new BigDecimal(v[13]);
        r.ValoreEUR = new BigDecimal(v[15]);
        r.IDDeposito = v[0];
        r.InNatura = natura;
        return r;
    }

    static void rimborso(Procedura p, String data, String perc, Ricevuta... r) {
        assertNull(Principale_Fallimenti.RegistraTranche(p.piano(), data, perc == null ? null : new BigDecimal(perc), null, perc == null ? null : p.piano().RecuperoAtteso, List.of(r)));
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        FallimentiPiattaforme.Invalida();
    }

    @BeforeEach
    void prepara() {
        Funzioni.ReteDisabilitataPerTest = true;
        mappa = new TreeMap<>(Principale.MappaCryptoWallet);
        Principale.MappaCryptoWallet.clear();
        MovimentiStorico.AzzeraBuffer();
        DatabaseH2.Pers_Opzioni_Scrivi(FallimentiPiattaforme.OPZIONE_RIMBORSO_PERMUTA, "NO");
        DatabaseH2.Pers_Opzioni_Scrivi(FallimentiPiattaforme.OPZIONE_VALORE, "B");
        for (String id : FallimentiPiattaforme.LeggiProcedure().keySet()) FallimentiPiattaforme.CancellaProcedura(id);
        FallimentiPiattaforme.SalvaBuffer();
        archivio();
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
    }

    @AfterEach
    void rimette() {
        MovimentiStorico.AzzeraBuffer();
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.putAll(mappa);
        FallimentiPiattaforme.ScartaBuffer();
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    @Test
    void leTappeEIlContoTornanoConIlMotore() {
        Procedura p = demo();
        assertEquals(Stato.APERTA, p.Stato());
        assertEquals(1, Principale_FallimentiVista.Tappe(p).size());
        rimborso(p, "2024-01-15 10:04", "57.65", deposito("202401151005", false), deposito("202401151006", false));
        p = leggi("DEMO");
        List<Tappa> t = Principale_FallimentiVista.Tappe(p);
        assertEquals(2, t.size());
        assertEquals("0,8 BTC, 10 ETH, 7.000 EUR", t.get(0).monete());
        assertEquals("0,25 BTC, 1,9 ETH", t.get(1).monete());
        assertEquals("3,92%", Principale_FallimentiVista.Per(t.get(1).resta()));
        assertEquals("Coinbase, Main", t.get(1).dove());
        assertTrue(t.get(0).ids().stream().noneMatch(t.get(1).ids()::contains));
        BigDecimal motore = Principale.MappaCryptoWallet.values().stream().filter(v -> "S".equals(v[33])).map(v -> new BigDecimal(v[19])).reduce(BigDecimal.ZERO, BigDecimal::add);
        Principale_FallimentiVista.Conto c = Principale_FallimentiVista.Conto(p);
        assertEquals(0, motore.compareTo(p.Risultato()), motore + " " + p.Risultato());
        assertEquals(0, c.Risultato().compareTo(p.Risultato()));
        assertTrue(c.ricevuto().compareTo(new BigDecimal("14120")) < 0, "la parte del credito in euro sta fuori");
        //finito il credito, il resto è tutto plusvalenza
        rimborso(p, "2024-07-01 10:00", "2.75", euro("940"));
        rimborso(leggi("DEMO"), "2025-09-15 10:04", null, deposito("202509151005", false));
        p = leggi("DEMO");
        assertEquals(Stato.FINITO, p.Stato());
        assertEquals(new BigDecimal("950.00"), p.PerAnno().get("2025").setScale(2));
        c = Principale_FallimentiVista.Conto(p);
        assertEquals(0, c.Risultato().compareTo(p.Risultato()));
        assertEquals(0, p.CostoCheResta().signum());
    }

    private static Ricevuta euro(String quanti) {
        Ricevuta r = new Ricevuta();
        r.Moneta = "EUR";
        r.Tipo = "FIAT";
        r.Qta = r.ValoreEUR = new BigDecimal(quanti);
        return r;
    }

    @Test
    void unaRestituzioneInNaturaNonRealizzaEIlCostoPassa() {
        Procedura p = crea("Solo", "2241.41", Map.of("ETH", "2174.17"), "100");
        rimborso(p, "2023-06-20 10:04", "35", deposito("202306201005", true));
        p = leggi("SOLO");
        Principale_FallimentiVista.Conto c = Principale_FallimentiVista.Conto(p);
        assertEquals(0, c.ricevuto().signum());
        assertEquals(0, c.trasferito().compareTo(new BigDecimal("1150")));
        assertEquals(0, c.passato().add(p.CostoCheResta()).compareTo(p.crediti().get(0).Costo), "il costo o è passato o resta");
        assertEquals("65%", Principale_FallimentiVista.Per(p.Resta()));
    }

    @Test
    void iDatiDelPianoSeguonoIlSalvaEAnnulla() {
        Procedura p = demo();
        FallimentiPiattaforme.SalvaBuffer();
        assertFalse(FallimentiPiattaforme.DaSalvare());
        Map<String, String[]> salvati = new TreeMap<>(Principale.MappaCryptoWallet);
        rimborso(p, "2024-01-15 10:04", "57.65", deposito("202401151005", false));
        Principale_Fallimenti.EliminaProcedura("DEMO");
        assertNull(leggi("DEMO"));
        //Annulla: i movimenti del file e i dati del database
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.putAll(salvati);
        FallimentiPiattaforme.ScartaBuffer();
        p = leggi("DEMO");
        assertFalse(p.senzaPiano(), "B60");
        assertEquals(new BigDecimal("33058.85"), p.piano().CreditoUSD);
        assertEquals(0, p.piano().Tranche.size());
        //e con il Salva sparisce davvero
        Principale_Fallimenti.EliminaProcedura("DEMO");
        FallimentiPiattaforme.SalvaBuffer();
        FallimentiPiattaforme.ScartaBuffer();
        assertTrue(FallimentiPiattaforme.LeggiProcedure().isEmpty());
    }

    @Test
    void senzaIDatiDelPianoLaProceduraSiRicavaDaiMovimenti() {
        demo();
        FallimentiPiattaforme.CancellaProcedura("DEMO");
        Procedura p = leggi("DEMO");
        assertTrue(p.senzaPiano());
        assertEquals("Demo", p.Nome());
        assertEquals("2022-07-13", p.piano().DataDomanda);
        assertNull(p.piano().CreditoUSD);
        GUI_DatiProcedura.Pannello d = new GUI_DatiProcedura.Pannello(p, () -> { });
        d.dollari.setText("33.058,85");
        assertTrue(d.Cambia());
        assertEquals(new BigDecimal("33058.85"), leggi("DEMO").piano().CreditoUSD);
        assertFalse(leggi("DEMO").senzaPiano());
    }

    @Test
    void iNumeriSiScrivonoAllItaliana() {
        assertEquals(new BigDecimal("33058.85"), Principale_FallimentiVista.Importo("33.058,85"), "B59");
        assertEquals(new BigDecimal("1250.00"), Principale_FallimentiVista.Importo("1250"));
        assertEquals(new BigDecimal("1.25"), Principale_FallimentiVista.Importo("1.250"));
        assertNull(Principale_FallimentiVista.Importo("-5"));
        assertEquals(new BigDecimal("57.65"), Principale_FallimentiVista.LeggiPercentuale("57,65"));
        assertEquals(new BigDecimal("2.750"), Principale_FallimentiVista.LeggiPercentuale("2.750"));
        assertNull(Principale_FallimentiVista.LeggiPercentuale("1.234,5"));
        assertEquals("13/07/2022", Principale_FallimentiVista.DomandaNota("Celsius"));
        assertEquals("", Principale_FallimentiVista.DomandaNota("Demo"));
        assertEquals("", Principale_FallimentiVista.DomandaNota(null));
    }

    @Test
    void nuovaProceduraLasciaFuoriLaCustodiaERifaINomi() throws Exception {
        GUI_TokenScam_PannelloTest.sullEdt(() -> {
            GUI_NuovaProceduraFallimento.Pannello d = new GUI_NuovaProceduraFallimento.Pannello(List.of("2024"), () -> { });
            assertFalse(d.crea.isEnabled());
            d.piattaforma.setSelectedItem("Demo");
            assertEquals("DEMO", d.nome.getText());
            d.data.setText("13/07/2022");
            List<Posizione> l = Principale_Fallimenti.PosizioniAllaData("Demo", "2022-07-13");
            for (Posizione p : l) p.ValoreEUR = p.Moneta.equals("BTC") ? null : new BigDecimal("7000");
            d.Carica(new GUI_NuovaProceduraFallimento.Lettura("Demo", "2022-07-13", l, 0, new BigDecimal("0.9")));
            assertEquals(3, d.tabella.Spuntate().size(), "il conto Custody resta fuori");
            assertTrue(d.Manca().contains("BTC"), d.Manca());
            int btc = d.tabella.Spuntate().stream().filter(i -> d.tabella.modello.getValueAt(i, 2).equals("BTC")).findFirst().orElseThrow();
            d.tabella.modello.setValueAt(Principale_FallimentiVista.Importo("15.530,40"), btc, 4);
            assertEquals("", d.Manca());
            assertEquals("32811,56", d.dollari.getText(), "29.530,40 euro a 0,9");
            d.nome.setText("altro");
            assertEquals("ALTRO.CREDITO.BTC", d.tabella.modello.getValueAt(btc, 5), "B61");
            d.dollari.setText("33.058,8x");
            assertTrue(d.Manca().contains("credito in dollari"));
            d.dollari.setText("33.058,85");
            assertTrue(d.crea.isEnabled());
            int prima = Principale.MappaCryptoWallet.size();
            d.Costo();
            assertEquals(prima, Principale.MappaCryptoWallet.size(), "la prova toglie le sue righe");
            assertTrue(GUI_TokenScam_PannelloTest.testi(d).contains("38.200,00 €"), "0,8 BTC a 21.600, poi 2 ETH a 4.600 e 8 a 12.000: " + GUI_TokenScam_PannelloTest.testi(d));
            assertEquals("ALTRO", d.Crea());
            return null;
        });
        assertEquals(new BigDecimal("33058.85"), FallimentiPiattaforme.LeggiProcedure().get("ALTRO").CreditoUSD);
    }

    @Test
    void ilRimborsoSiVedePrimaDiRegistrarlo() throws Exception {
        Procedura p = demo();
        GUI_TokenScam_PannelloTest.sullEdt(() -> {
            GUI_RegistraTrancheFallimento.Pannello d = new GUI_RegistraTrancheFallimento.Pannello(p, List.of("2023", "2024"), () -> { });
            assertEquals(4, d.deposito.getRowCount(), "quello SCAM non è un rimborso");
            assertFalse(d.registra.isEnabled());
            d.deposito.modello.setValueAt(true, 1, 0);
            d.deposito.modello.setValueAt(true, 2, 0);
            assertEquals("15/01/2024 10:04", d.quando.getText());
            d.percentuale.setText("57,65");
            assertEquals("19058,43", d.dollari.getText());
            d.dollari.setText("19.058,43");
            assertEquals("57,65", d.percentuale.getText());
            d.natura.doClick(0);
            assertTrue(d.registra.isEnabled(), d.avviso.getText());
            String t = GUI_TokenScam_PannelloTest.testi(d);
            assertTrue(t.contains("Minusvalenza 2024") && t.contains("Hai già presentato il 2024") && t.contains("vanno al credito in euro"), t);
            d.euro.setText("1250");
            d.natura.doClick(0);
            d.euro.setText("");
            d.natura.doClick(0);
            assertTrue(d.Registra());
            return null;
        });
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        FallimentiPiattaforme.Invalida();
        Procedura q = leggi("DEMO");
        assertEquals(1, q.rimborsi().size());
        assertEquals(new BigDecimal("19058.43"), q.rimborsi().get(0).USD);
    }

    @Test
    void laChiusuraDiceCheCosaSiPerde() throws Exception {
        Procedura p = crea("Solo", "2241.41", Map.of("ETH", "2174.17"), "100");
        GUI_TokenScam_PannelloTest.sullEdt(() -> {
            GUI_ChiudiProcedura.Pannello d = new GUI_ChiudiProcedura.Pannello(p, List.of(), () -> { });
            String t = GUI_TokenScam_PannelloTest.testi(d);
            assertTrue(t.contains("Escono senza valore 2 ETH di credito"), t);
            d.quando.setText("01/01/2022");
            assertFalse(d.chiudi.isEnabled());
            d.quando.setText("31/12/2023 12:00");
            assertTrue(d.Chiudi());
            return null;
        });
        Procedura q = leggi("SOLO");
        assertEquals(Stato.CHIUSA, q.Stato());
        List<Tappa> t = Principale_FallimentiVista.Tappe(q);
        assertEquals("Chiusura", t.get(1).che());
        assertEquals(0, t.get(1).resta().signum());
        assertFalse(q.HaRimborsi());
    }

    @Test
    void laPaginaMostraLaProceduraELeDueScelte() throws Exception {
        rimborso(demo(), "2024-01-15 10:04", "57.65", deposito("202401151005", false), deposito("202401151006", false));
        List<String> chiesto = new ArrayList<>();
        GUI_TokenScam_PannelloTest.sullEdt(() -> {
            GUI_FallimentiPiattaforme_Pannello g = new GUI_FallimentiPiattaforme_Pannello(new GUI_FallimentiPiattaforme_Pannello.Azioni() {
                @Override
                public void MovimentiCambiati() {
                    chiesto.add("movimenti");
                    Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
                }

                @Override
                public void ValoriCambiati() {
                    chiesto.add("valori");
                }

                @Override
                public void DaSalvare() {
                    chiesto.add("da salvare");
                }

                @Override
                public void Salva() {
                }

                @Override
                public void Annulla() {
                }

                @Override
                public void VediMovimenti(String wallet, String sottoWallet, java.time.LocalDate giorno) {
                    chiesto.add(wallet + " " + sottoWallet + " " + giorno);
                }
            });
            g.setSize(1500, 900);
            g.Ricarica();
            assertEquals(2, g.Tappe().getRowCount());
            assertEquals(10, g.Movimenti().getRowCount(), "sei righe del credito, due uscite e i due depositi");
            GUI_TokenScam_PannelloTest.bottone(g, "Vedi in Transazioni").doClick(0);
            assertEquals("Demo Credito fallimento 2024-01-15", chiesto.get(0));
            BigDecimal prima = leggi("DEMO").Risultato();
            g.Vai(GUI_FallimentiPiattaforme_Pannello.Vista.CALCOLO);
            String t = GUI_TokenScam_PannelloTest.testi(g);
            //la pagina mostra gli ultimi tre anni chiusi
            int anno = java.time.LocalDate.now().getYear();
            assertTrue(t.contains("Plusvalenza 2024") && t.contains("Tutti i crediti a fine " + (anno - 1)) && t.contains("Tutti i crediti a fine " + (anno - 3)) && !t.contains("Tutti i crediti a fine " + anno), t);
            assertEquals(prima, leggi("DEMO").Risultato(), "la prova rimette tutto");
            assertFalse(FallimentiPiattaforme.RimborsoComePermuta());
            GUI_TokenScam_PannelloTest.trova(g, javax.swing.JRadioButton.class).get(1).doClick(0);
            assertTrue(FallimentiPiattaforme.RimborsoComePermuta());
            assertTrue(chiesto.contains("movimenti") && chiesto.contains("valori"));
            assertTrue(g.Striscia().contains("I rimborsi in cripto sono scambi"), g.Striscia());
            assertNotNull(Principale_FallimentiVista.Conto(leggi("DEMO")).passato());
            assertTrue(Principale_FallimentiVista.Conto(leggi("DEMO")).passato().signum() > 0);
            return null;
        });
        DatabaseH2.Pers_Opzioni_Scrivi(FallimentiPiattaforme.OPZIONE_RIMBORSO_PERMUTA, "NO");
    }
}
