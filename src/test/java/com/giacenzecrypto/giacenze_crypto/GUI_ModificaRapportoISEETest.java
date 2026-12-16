package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.GraphicsEnvironment;
import java.lang.reflect.Field;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * La finestra dei dati di un rapporto ISEE: regole degli avvisi, anteprima del prospetto e testi del campo di aiuto (senza schermo),
 * più una prova del dialogo vero che serve uno schermo (saltata in headless e sul desktop Wayland, va sul display virtuale). Dati inventati.
 */
class GUI_ModificaRapportoISEETest {

    @Test
    void identificativo_unIbanVaBene_oltreIlLimiteDiUnIbanEUnAvviso_oltreIlDatabaseNo() {
        assertEquals("", GUI_ModificaRapportoISEE.AvvisoIdentificativo(""));
        assertEquals("", GUI_ModificaRapportoISEE.AvvisoIdentificativo("IT00X0000000000000000000000"), "27 caratteri");
        assertEquals("", GUI_ModificaRapportoISEE.AvvisoIdentificativo("A".repeat(34)));
        assertTrue(GUI_ModificaRapportoISEE.AvvisoIdentificativo("A".repeat(35)).startsWith("Più lungo di un IBAN"));
        assertTrue(GUI_ModificaRapportoISEE.AvvisoIdentificativo("A".repeat(255)).startsWith("Più lungo di un IBAN"));
        assertTrue(GUI_ModificaRapportoISEE.AvvisoIdentificativo("A".repeat(256)).startsWith("Troppo lungo"),
                "la colonna del database è di 255 caratteri");
        assertEquals("", GUI_ModificaRapportoISEE.AvvisoIdentificativo("  " + "A".repeat(34) + "  "), "gli spazi ai bordi non contano");
    }

    @Test
    void operatore_soloLettereECifre_alMassimoSedici() {
        assertEquals("", GUI_ModificaRapportoISEE.AvvisoOperatore(""));
        assertEquals("", GUI_ModificaRapportoISEE.AvvisoOperatore("E675475"));
        assertEquals("", GUI_ModificaRapportoISEE.AvvisoOperatore("end"));
        assertEquals("", GUI_ModificaRapportoISEE.AvvisoOperatore("ABCDEF12G34H567I"), "un codice fiscale e' di 16");
        assertEquals("", GUI_ModificaRapportoISEE.AvvisoOperatore("E" + "1".repeat(15)), "la E e 15 caratteri");
        assertTrue(GUI_ModificaRapportoISEE.AvvisoOperatore("E" + "1".repeat(16)).startsWith("Al massimo 16 caratteri"));
        assertTrue(GUI_ModificaRapportoISEE.AvvisoOperatore("E-675475").startsWith("Solo lettere e cifre"));
        assertTrue(GUI_ModificaRapportoISEE.AvvisoOperatore("E 675475").startsWith("Solo lettere e cifre"));
    }

    @Test
    void anteprima_comeCompariraNelProspetto() {
        assertEquals("Binance - 0123456", GUI_ModificaRapportoISEE.AnteprimaIdentificativo("Binance", " 0123456 "));
        assertEquals("Binance (solo il nome, con un avviso)", GUI_ModificaRapportoISEE.AnteprimaIdentificativo("Binance", " "));
        assertEquals("E675475", GUI_ModificaRapportoISEE.AnteprimaOperatore(" e675475", "EX", false), "maiuscolo come lo salva il dialogo");
        assertEquals("EX (dal periodo FIAT)", GUI_ModificaRapportoISEE.AnteprimaOperatore("", "EX", false));
        assertEquals("END (con un avviso)", GUI_ModificaRapportoISEE.AnteprimaOperatore("", "", false), "senza codice neanche nel periodo");
        assertEquals("END (con un avviso)", GUI_ModificaRapportoISEE.AnteprimaOperatore("", "EX", true), "una carta non ha il periodo FIAT");
    }

    @Test
    void testiDiAiuto_unaFrasePerRigaSenzaPuntoEVirgola() {
        List<String> testi = List.of(
                GUI_ModificaRapportoISEE.AiutoGenerale(false, 0), GUI_ModificaRapportoISEE.AiutoGenerale(true, 2025),
                GUI_ModificaRapportoISEE.AiutoIdentificativo(false), GUI_ModificaRapportoISEE.AiutoIdentificativo(true),
                GUI_ModificaRapportoISEE.AiutoOperatore(false, "E675475"), GUI_ModificaRapportoISEE.AiutoOperatore(true, ""),
                GUI_ModificaRapportoISEE.AiutoApertura(false), GUI_ModificaRapportoISEE.AiutoApertura(true),
                GUI_ModificaRapportoISEE.AiutoChiusura(false), GUI_ModificaRapportoISEE.AiutoChiusura(true),
                GUI_ModificaRapportoISEE.AiutoSaldo(2025, "170,60"));
        for (String t : testi) {
            assertFalse(t.isBlank());
            assertFalse(t.contains(";"), "niente punto e virgola: " + t);
            assertFalse(t.matches("(?s).*[.!?] [A-ZÈÀ].*"), "ogni frase va a capo: " + t);
            assertTrue(t.lines().count() <= 7, "il campo di aiuto ha sette righe, il testo deve starci: " + t);
        }
        assertTrue(GUI_ModificaRapportoISEE.AiutoIdentificativo(false).contains("ID utente (UID)"));
        assertTrue(GUI_ModificaRapportoISEE.AiutoOperatore(false, "E675475").contains("E675475"));
        for (boolean carta : new boolean[] {false, true}) {
            String o = GUI_ModificaRapportoISEE.AiutoOperatore(carta, "E675475");
            assertTrue(o.contains("codice fiscale") && o.contains("la E e al massimo 15") && o.contains("END (non disponibile)"),
                    "l'informativa dice le tre regole delle istruzioni DSU: " + o);
        }
    }

    // --- il dialogo vero ---------------------------------------------------------------------

    private static Object campo(Object o, String nome) throws Exception {
        Field f = GUI_ModificaRapportoISEE.class.getDeclaredField(nome);
        f.setAccessible(true);
        return f.get(o);
    }

    private static void suEdt(Runnable r) throws Exception {
        SwingUtilities.invokeAndWait(r);
    }

    @Test
    void ildialogoSiCostruisce_leNoteSeguonoICampi_eIlPulsanteRimetteIValoriCalcolati() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Ambiente headless: prova saltata");
        String wayland = System.getenv("WAYLAND_DISPLAY");
        Assumptions.assumeTrue(wayland == null || wayland.isBlank() || Boolean.getBoolean("gui.desktop"),
                "Desktop Wayland: prova saltata, va lanciata sul display virtuale");
        Calcoli_ISEE.DatiUtente salvati = new Calcoli_ISEE.DatiUtente();
        salvati.identificativo = "UID-12345";
        salvati.operatore = "EZZ123";
        GUI_ModificaRapportoISEE[] d = new GUI_ModificaRapportoISEE[1];
        suEdt(() -> d[0] = new GUI_ModificaRapportoISEE(null, "Exchange di prova, rapporto 99 altri strumenti", salvati,
                "Exchange di prova", "EPERIODO1"));
        try {
            JTextField ident = (JTextField) campo(d[0], "Campo_Ident");
            JTextField operatore = (JTextField) campo(d[0], "Campo_Operatore");
            JLabel notaIdent = (JLabel) campo(d[0], "Nota_Ident");
            JLabel notaOperatore = (JLabel) campo(d[0], "Nota_Operatore");
            JLabel anteIdent = (JLabel) campo(d[0], "Anteprima_Ident");
            JLabel anteOperatore = (JLabel) campo(d[0], "Anteprima_Operatore");
            assertEquals("Exchange di prova - UID-12345", anteIdent.getText());
            assertEquals("EZZ123", anteOperatore.getText());
            assertEquals("9 caratteri", notaIdent.getText());

            suEdt(() -> ident.setText("X".repeat(40)));
            assertTrue(notaIdent.getText().startsWith("Più lungo di un IBAN"), notaIdent.getText());
            suEdt(() -> operatore.setText("E-1"));
            assertTrue(notaOperatore.getText().startsWith("Solo lettere e cifre"), notaOperatore.getText());

            javax.swing.JButton valori = (javax.swing.JButton) campo(d[0], "Bottone_Valori");
            suEdt(valori::doClick);
            assertEquals("", ident.getText());
            assertEquals("", operatore.getText());
            assertEquals("Exchange di prova (solo il nome, con un avviso)", anteIdent.getText());
            assertEquals("EPERIODO1 (dal periodo FIAT)", anteOperatore.getText());
            assertEquals("Vuoto = quello del periodo FIAT: EPERIODO1", notaOperatore.getText());

            suEdt(() -> d[0].PerCarta(2025, new java.math.BigDecimal("12.5"), new java.math.BigDecimal("170.6")));
            assertEquals("END (con un avviso)", ((JLabel) campo(d[0], "Anteprima_Operatore")).getText());
            assertEquals("Vuoto = il saldo dalle righe della carta: 170,60", ((JLabel) campo(d[0], "Nota_Saldo")).getText());
            assertEquals("12,5", ((JTextField) campo(d[0], "Campo_ValoreAnno")).getText());
        } finally {
            suEdt(() -> d[0].dispose());
        }
    }
}
