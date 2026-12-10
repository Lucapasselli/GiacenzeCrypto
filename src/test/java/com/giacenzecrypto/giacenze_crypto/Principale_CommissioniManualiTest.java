package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/**
 * Le commissioni scritte insieme a un movimento a mano ({@link Principale_CommissioniManuali}): categoria {@code CM}, uscita, manuali,
 * collegate al principale, e soprattutto <b>dopo</b> di lui nella mappa a parità di secondo, qualunque sia la sua categoria. Dati
 * inventati, nessuna rete: il valore c'è sempre, quindi {@code creaMovimento} non cerca prezzi.
 */
class Principale_CommissioniManualiTest {

    private static final long T = 1710495000000L;

    private static Moneta moneta(String simbolo, String tipo, String qta) {
        Moneta m = new Moneta();
        m.Moneta = simbolo;
        m.Tipo = tipo;
        m.Qta = qta;
        return m;
    }

    /** Un movimento principale con quell'ID (il codice categoria lo decidono comunque le monete), già nella mappa. */
    private static String[] principale(TreeMap<String, String[]> mappa, String id, Moneta out, Moneta in) {
        String[] p = MovimentiCrypto.creaMovimento(out, in, "Binance", "Principale", T, "100.00", null, 1, 1, id, "", "M", "", null, null);
        assertNotNull(p);
        mappa.put(p[0], p);
        return p;
    }

    private static TreeMap<String, String[]> mappa() {
        return new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    }

    private static Principale_CommissioniManuali.Voce bnb() {
        return new Principale_CommissioniManuali.Voce("Crypto", "BNB", "0.0012", "0.72", "");
    }

    @Test
    void laCommissioneEUnMovimentoCMInUscitaManualeELegatoAlPrincipale() {
        TreeMap<String, String[]> mappa = mappa();
        String[] p = principale(mappa, "20260102101500_Binance_001_001_AC", moneta("EUR", "FIAT", "-1000"), moneta("BTC", "Crypto", "0.023"));

        List<String[]> scritte = Principale_CommissioniManuali.Scrivi(mappa, p, List.of(bnb()));

        assertNotNull(scritte);
        assertEquals(1, scritte.size());
        String[] c = scritte.get(0);
        assertEquals("CM", c[0].split("_")[4]);
        assertEquals("COMMISSIONI", c[5]);
        assertEquals("BNB", c[8]);
        assertEquals("Crypto", c[9]);
        assertEquals("-0.0012", c[10]);
        assertEquals("", c[11], "una commissione esce soltanto");
        assertEquals("0.72", c[15]);
        assertEquals("M", c[22]);
        assertEquals("SI", c[32]);
        assertEquals("Binance", c[3]);
        assertEquals("Principale", c[4]);
        assertEquals("", c[20], "nessuna classificazione la lega: annullarla non la porta via");
        assertFalse(CommissioniCollegate.Chiave(c).isEmpty());
        assertEquals(CommissioniCollegate.Chiave(p), CommissioniCollegate.Chiave(c));
        assertTrue(mappa.containsKey(c[0]));
    }

    @Test
    void laCommissioneVieneDopoIlPrincipaleQualunqueSiaLaCategoria() {
        //DC e SC stanno dopo CM nell'ordine alfabetico, AC prima: con lo stesso quarto campo la commissione li precederebbe
        //(la giacenza di una moneta appena ricevuta sarebbe per un momento negativa)
        TreeMap<String, String[]> mappa = mappa();
        List<String[]> principali = new ArrayList<>();
        principali.add(principale(mappa, "20260102101500_Binance_001_001_AC", moneta("EUR", "FIAT", "-1000"), moneta("BTC", "Crypto", "0.02")));
        principali.add(principale(mappa, "20260102101501_Binance_001_001_SC", moneta("BTC", "Crypto", "-0.01"), moneta("BNB", "Crypto", "5")));
        principali.add(principale(mappa, "20260102101502_Binance_001_001_DC", null, moneta("BNB", "Crypto", "5")));
        principali.add(principale(mappa, "20260102101503_Binance_001_001_VC", moneta("BTC", "Crypto", "-0.01"), moneta("EUR", "FIAT", "300")));
        principali.add(principale(mappa, "20260102101504_Binance_001_001_PC", moneta("BTC", "Crypto", "-0.01"), null));
        for (String[] p : principali) {
            String[] c = Principale_CommissioniManuali.Scrivi(mappa, p, List.of(bnb())).get(0);
            assertTrue(c[0].compareToIgnoreCase(p[0]) > 0, "la commissione " + c[0] + " deve stare dopo " + p[0]);
            //E nella mappa vera subito dopo, prima di qualunque altro secondo
            String successivo = mappa.higherKey(p[0]);
            assertEquals(c[0], successivo);
        }
    }

    @Test
    void ConPiuCommissioniGliIDCrescono_EDopoIlPrincipaleAnchePiuAlto() {
        TreeMap<String, String[]> mappa = mappa();
        //Il principale ha già il quarto campo spostato da un altro movimento dello stesso secondo
        String[] p = principale(mappa, "20260102101500_Binance_001_004_SC", moneta("BTC", "Crypto", "-0.01"), moneta("BNB", "Crypto", "5"));

        List<String[]> scritte = Principale_CommissioniManuali.Scrivi(mappa, p, List.of(bnb(),
                new Principale_CommissioniManuali.Voce("Crypto", "ETH", "0.001", "2.00", ""),
                new Principale_CommissioniManuali.Voce("FIAT", "EUR", "0.50", "0.50", "")));

        assertEquals(3, scritte.size());
        String precedente = p[0];
        for (String[] c : scritte) {
            assertTrue(c[0].compareToIgnoreCase(precedente) > 0, c[0] + " dopo " + precedente);
            precedente = c[0];
        }
        assertEquals(4, mappa.size());
        assertEquals("FIAT", scritte.get(2)[9]);
        assertEquals("EUR", scritte.get(2)[8]);
    }

    @Test
    void unIDGiaOccupatoFaSalireIlQuartoCampoSenzaSovrascrivere() {
        TreeMap<String, String[]> mappa = mappa();
        String[] p = principale(mappa, "20260102101500_Binance_001_001_AC", moneta("EUR", "FIAT", "-1000"), moneta("BTC", "Crypto", "0.02"));
        String[] intruso = new String[Importazioni.ColonneTabella];
        java.util.Arrays.fill(intruso, "");
        intruso[0] = "20260102101500_Binance_001_002_CM";
        mappa.put(intruso[0], intruso);

        String[] c = Principale_CommissioniManuali.Scrivi(mappa, p, List.of(bnb())).get(0);

        assertEquals("20260102101500_Binance_001_003_CM", c[0]);
        assertEquals(3, mappa.size());
        assertEquals("", mappa.get(intruso[0])[8], "il movimento che c'era non è toccato");
    }

    @Test
    void unValoreCalcolatoPortaLeInformazioniDelPrezzoUnoScrittoAManoResta_Personalizzato() {
        TreeMap<String, String[]> mappa = mappa();
        String[] p = principale(mappa, "20260102101500_Binance_001_001_AC", moneta("EUR", "FIAT", "-1000"), moneta("BTC", "Crypto", "0.02"));

        List<String[]> r = Principale_CommissioniManuali.Scrivi(mappa, p, List.of(
                new Principale_CommissioniManuali.Voce("Crypto", "BNB", "0.0012", "0.72", "BNB|1710495000000|600|Binance"),
                new Principale_CommissioniManuali.Voce("Crypto", "ETH", "0.001", "2.00", "")));

        assertEquals("BNB|1710495000000|600|Binance", r.get(0)[40]);
        assertEquals("|||Personalizzato", r.get(1)[40]);
    }

    @Test
    void unaRigaNonValidaNonScriveNienteECostruisciNonTocca() {
        TreeMap<String, String[]> mappa = mappa();
        String[] p = principale(mappa, "20260102101500_Binance_001_001_AC", moneta("EUR", "FIAT", "-1000"), moneta("BTC", "Crypto", "0.02"));

        //La seconda ha la quantità a zero: nessuna delle due viene scritta
        List<Principale_CommissioniManuali.Voce> voci = List.of(bnb(), new Principale_CommissioniManuali.Voce("Crypto", "ETH", "0", "2.00", ""));
        assertNull(Principale_CommissioniManuali.Scrivi(mappa, p, voci));
        assertEquals(1, mappa.size());
        assertEquals("", CommissioniCollegate.Chiave(p));

        //Un valore negativo, una moneta vuota
        assertNull(Principale_CommissioniManuali.Costruisci(mappa, p,
                List.of(new Principale_CommissioniManuali.Voce("Crypto", "BNB", "0.001", "-1", ""))));
        assertNull(Principale_CommissioniManuali.Costruisci(mappa, p,
                List.of(new Principale_CommissioniManuali.Voce("Crypto", " ", "0.001", "1", ""))));

        //Costruire una riga valida non scrive: serve a controllare prima di salvare il principale
        List<String[]> prova = Principale_CommissioniManuali.Costruisci(mappa, p, List.of(bnb()));
        assertEquals(1, prova.size());
        assertEquals(1, mappa.size());
        assertEquals("", CommissioniCollegate.Chiave(p));
    }

    @Test
    void laQuantitaInNotazioneScientificaConEsponenteNegativoRestaUnaUscita_M7() {
        TreeMap<String, String[]> mappa = mappa();
        String[] p = principale(mappa, "20260102101500_Binance_001_001_AC", moneta("EUR", "FIAT", "-1000"), moneta("BTC", "Crypto", "0.02"));

        String[] c = Principale_CommissioniManuali.Scrivi(mappa, p,
                List.of(new Principale_CommissioniManuali.Voce("Crypto", "SHIB", "2.5E-9", "0.01", ""))).get(0);

        assertEquals("SHIB", c[8], "esce e non entra");
        assertEquals("", c[11]);
        assertEquals("-2.5E-9", c[10]);
        assertEquals("CM", c[0].split("_")[4]);
    }

    @Test
    void unaCommissioneAUnPrincipaleGiaCollegatoEntraNelSuoGruppo() {
        TreeMap<String, String[]> mappa = mappa();
        String[] p = principale(mappa, "20260102101500_Binance_001_001_AC", moneta("EUR", "FIAT", "-1000"), moneta("BTC", "Crypto", "0.02"));
        String[] prima = Principale_CommissioniManuali.Scrivi(mappa, p, List.of(bnb())).get(0);
        String chiave = CommissioniCollegate.Chiave(p);

        String[] dopo = Principale_CommissioniManuali.Scrivi(mappa, p,
                List.of(new Principale_CommissioniManuali.Voce("Crypto", "ETH", "0.001", "2.00", ""))).get(0);

        assertEquals(chiave, CommissioniCollegate.Chiave(prima));
        assertEquals(chiave, CommissioniCollegate.Chiave(dopo));
        assertEquals(chiave, CommissioniCollegate.Chiave(p), "il gruppo è lo stesso, non ne nasce uno nuovo");
        assertTrue(dopo[0].compareToIgnoreCase(prima[0]) > 0);
    }

    @Test
    void laCommissioneNellaMonetaDelMovimentoNeTieneLIndirizzo() {
        //Movimento importato da una rete: la moneta nativa ha per indirizzo il simbolo. Con l'indirizzo vuoto la commissione
        //finiva in Giacenze a data su una riga sua, negativa, accanto a quella della moneta
        TreeMap<String, String[]> mappa = mappa();
        Moneta bnb = moneta("BNB", "Crypto", "-0.5");
        bnb.MonetaAddress = "BNB";
        bnb.Rete = "BSC";
        Moneta token = moneta("TOKA", "Crypto", "100");
        token.MonetaAddress = "0xtokenprova";
        token.Rete = "BSC";
        String[] p = principale(mappa, "20260102101500_0xwalletprova (BSC)_001_001_SC", bnb, token);
        assertEquals("BSC", p[34]);

        String[] c = Principale_CommissioniManuali.Costruisci(mappa, p,
                List.of(new Principale_CommissioniManuali.Voce("Crypto", "BNB", "0.0012", "0.72", "", "BNB"))).get(0);
        assertEquals("BNB", c[26]);
        assertEquals("BSC", c[34]);
        assertEquals(Principale_GiacenzeaData.ChiaveRiga(p[8], p[9], p[26], "BSC"), Principale_GiacenzeaData.ChiaveRiga(c[8], c[9], c[26], "BSC"),
                "stessa riga di Giacenze a data della moneta del movimento");

        String[] senza = Principale_CommissioniManuali.Costruisci(mappa, p, List.of(bnb())).get(0);
        assertEquals("", senza[26], "una moneta che non è nel movimento resta senza indirizzo");
    }

    @Test
    void unIDDelPrincipaleNonValidoNonProduceNiente() {
        TreeMap<String, String[]> mappa = mappa();
        String[] finto = new String[Importazioni.ColonneTabella];
        java.util.Arrays.fill(finto, "");
        finto[0] = "non-un-id";
        assertNull(Principale_CommissioniManuali.Costruisci(mappa, finto, List.of(bnb())));
        finto[0] = "20260102101500_Binance_001_abc_AC";
        assertNull(Principale_CommissioniManuali.Costruisci(mappa, finto, List.of(bnb())));
        assertEquals(0, Principale_CommissioniManuali.Costruisci(mappa, finto, List.of()).size(), "nessuna commissione: nessun problema");
    }
}
