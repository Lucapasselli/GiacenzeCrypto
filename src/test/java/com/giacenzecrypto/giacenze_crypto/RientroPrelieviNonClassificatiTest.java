package com.giacenzecrypto.giacenze_crypto;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link GUI_ClassificazioneMovimento#PrelieviNonClassificatiPrimaDelRientro}: quali prelievi non classificati fermano la
 * classificazione di un rientro da piattaforma o da collaterale. Dati inventati.
 *
 * <p>Prima il controllo guardava tutto l'archivio: un prelievo qualunque della moneta, su qualunque wallet o exchange, fermava
 * anche lo sblocco del collaterale, dove la reward correttiva che il controllo protegge non nasce mai. Il messaggio poi non
 * diceva quale prelievo bloccava.</p>
 */
class RientroPrelieviNonClassificatiTest {

    private static String[] movimento(String ID, String data, String wallet, String moneta, String qta) {
        String v[] = new String[Importazioni.ColonneTabella];
        v[0] = ID;
        v[1] = data;
        v[2] = "1 di 1";
        v[3] = wallet;
        v[4] = "Wallet";
        boolean uscita = qta.startsWith("-");
        v[5] = uscita ? "PRELIEVO CRYPTO" : "DEPOSITO CRYPTO";
        if (uscita) {
            v[8] = moneta; v[9] = "Crypto"; v[10] = qta;
        } else {
            v[11] = moneta; v[12] = "Crypto"; v[13] = qta;
        }
        v[15] = "100.00";
        Importazioni.RiempiVuotiArray(v);
        return v;
    }

    private static final String WALLET = "WalletProva (ARB)";

    private final String[] rientro = movimento("20250610120000_WalletProva_001_001_DC", "2025-06-10 12:00", WALLET, "TOKA", "100");

    private List<String[]> archivio(String[]... altri) {
        List<String[]> l = new ArrayList<>(List.of(altri));
        l.add(rientro);
        return l;
    }

    @Test
    void sbloccoCollaterale_nonVieneMaiFermato() {
        String[] prelievo = movimento("20250501100000_WalletProva_001_001_PC", "2025-05-01 10:00", WALLET, "TOKA", "-50");
        assertTrue(GUI_ClassificazioneMovimento.PrelieviNonClassificatiPrimaDelRientro(archivio(prelievo), rientro, true).isEmpty());
    }

    @Test
    void rientroDaPiattaforma_fermatoDalPrelievoNonClassificatoDelloStessoWallet() {
        String[] prelievo = movimento("20250501100000_WalletProva_001_001_PC", "2025-05-01 10:00", WALLET, "TOKA", "-50");
        List<String[]> trovati = GUI_ClassificazioneMovimento.PrelieviNonClassificatiPrimaDelRientro(archivio(prelievo), rientro, false);
        assertEquals(1, trovati.size());
        assertSame(prelievo, trovati.get(0));
    }

    @Test
    void prelieviCheNonCentrano_nonFermano() {
        //Su un altro exchange: prima fermava, ora no
        String[] altroWallet = movimento("20250501100000_Exchange_001_001_PC", "2025-05-01 10:00", "Exchange", "TOKA", "-50");
        //Già classificato
        String[] classificato = movimento("20250502100000_WalletProva_001_001_PC", "2025-05-02 10:00", WALLET, "TOKA", "-5");
        classificato[18] = "PTW - Trasferimento a Vault/Piattaforma";
        //Dopo il rientro
        String[] dopo = movimento("20250611100000_WalletProva_001_001_PC", "2025-06-11 10:00", WALLET, "TOKA", "-5");
        //Altra moneta
        String[] altraMoneta = movimento("20250503100000_WalletProva_001_001_PC", "2025-05-03 10:00", WALLET, "TOKB", "-5");
        //Deposito, non prelievo
        String[] deposito = movimento("20250504100000_WalletProva_001_001_DC", "2025-05-04 10:00", WALLET, "TOKA", "7");
        assertTrue(GUI_ClassificazioneMovimento.PrelieviNonClassificatiPrimaDelRientro(
                archivio(altroWallet, classificato, dopo, altraMoneta, deposito), rientro, false).isEmpty());
    }

    @Test
    void ilMessaggio_elencaIPrelieviInOrdineEPocoPiu() {
        List<String[]> prelievi = new ArrayList<>();
        for (int k = 12; k >= 1; k--) {
            prelievi.add(movimento(String.format("202505%02d100000_WalletProva_001_001_PC", k),
                    String.format("2025-05-%02d 10:00", k), WALLET, "TOKA", "-" + k));
        }
        String testo = GUI_ClassificazioneMovimento.MessaggioPrelieviNonClassificati("TOKA", WALLET, prelievi);
        assertTrue(testo.contains("2025-05-01 10:00 - WalletProva (ARB) (Wallet) - -1 TOKA"), testo);
        assertTrue(testo.indexOf("2025-05-01 10:00") < testo.indexOf("2025-05-02 10:00"), "in ordine di ID");
        assertTrue(testo.contains("2025-05-10 10:00"), testo);
        assertFalse(testo.contains("2025-05-11 10:00"), "al massimo " + GUI_ClassificazioneMovimento.MAX_PRELIEVI_ELENCATI);
        assertTrue(testo.contains("e altri 2"), testo);
    }
}
