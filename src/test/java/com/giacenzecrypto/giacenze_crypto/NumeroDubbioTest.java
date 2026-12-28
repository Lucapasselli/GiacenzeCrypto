package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.GraphicsEnvironment;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** La domanda su un numero scritto a mano che si può leggere in due modi: quando compare, che cosa resta nel campo e chi la fa. */
class NumeroDubbioTest {

    private final List<String> chiesti = new ArrayList<>();
    private NumeroDubbio.Domanda finestra;
    private NumeroDubbio.Scelta risposta = NumeroDubbio.Scelta.DECIMALI;

    @BeforeEach
    void rispondeLaProva() {
        finestra = NumeroDubbio.domanda;
        NumeroDubbio.domanda = (scritto, decimali, intero, sopra) -> {
            chiesti.add(scritto + "|" + decimali + "|" + intero);
            return risposta;
        };
    }

    @AfterEach
    void rispondeLaFinestra() {
        NumeroDubbio.domanda = finestra;
    }

    @Test
    void siChiedeSoloNelDubbio() {
        for (String t : new String[] {"", "12", "1,234", "1.23", "0.500", "1234.567", "1.234,56", "abc"}) assertEquals(t, NumeroDubbio.Chiarisci(t, true, null));
        assertNull(NumeroDubbio.Chiarisci((String) null, true, null));
        assertTrue(chiesti.isEmpty(), chiesti.toString());
        assertEquals("1,23", NumeroDubbio.Chiarisci("1.234", true, null));
        assertEquals("1,234", NumeroDubbio.Chiarisci("1.234", false, null));
        assertEquals(List.of("1.234|1,23|1234", "1.234|1,234|1234"), chiesti);
    }

    @Test
    void ilCampoPrendeIlNumeroSceltoELaDomandaNonSiRipete() {
        JTextField c = new JTextField("1.710");
        assertEquals(NumeroDubbio.Esito.COME_LETTO, NumeroDubbio.Chiarisci(c, true, null));
        assertEquals("1,71", c.getText());
        c.setText("1.710");
        risposta = NumeroDubbio.Scelta.INTERO;
        assertEquals(NumeroDubbio.Esito.CAMBIATO, NumeroDubbio.Chiarisci(c, true, null));
        assertEquals("1710", c.getText());
        assertEquals(new BigDecimal("1710.00"), FormatoNumeri.Leggi(c.getText()));
        assertEquals(NumeroDubbio.Esito.COME_LETTO, NumeroDubbio.Chiarisci(c, true, null));
        assertEquals(2, chiesti.size());
        c.setText("2.000");
        risposta = NumeroDubbio.Scelta.NESSUNA;
        assertEquals(NumeroDubbio.Esito.ANNULLATO, NumeroDubbio.Chiarisci(c, true, null));
        assertEquals("2.000", c.getText());
    }

    /** Gli euro scritti come quantità si chiedono, le cripto no: lì tre decimali sono normali. */
    @Test
    void leQuantitaSiChiedonoSoloInValuta() {
        assertTrue(GUI_ModificaMovimento.QuantitaDaChiedere("1.500", "FIAT", false, Set.of()));
        assertFalse(GUI_ModificaMovimento.QuantitaDaChiedere("1.500", "Crypto", false, Set.of()));
        assertFalse(GUI_ModificaMovimento.QuantitaDaChiedere("1.500", null, false, Set.of()));
        assertFalse(GUI_ModificaMovimento.QuantitaDaChiedere("1.500", "FIAT", true, Set.of()), "aveva scritto la virgola");
        assertFalse(GUI_ModificaMovimento.QuantitaDaChiedere("1.500", "FIAT", false, Set.of("1.500")), "c'era già");
        assertFalse(GUI_ModificaMovimento.QuantitaDaChiedere("1500.5", "FIAT", false, Set.of()));
    }

    /** Nella maschera vera: la virgola diventa un punto mentre si scrive, e chi l'ha scritta non deve ricevere la domanda. */
    @Test
    void laMascheraDelMovimentoChiedeGliEuro() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Ambiente headless");
        SwingUtilities.invokeAndWait(() -> {
            GUI_ModificaMovimento d = new GUI_ModificaMovimento();
            try {
                JTextField uscita = (JTextField) campo(d, "MonetaUscitaQuantita_TextField"), entrata = (JTextField) campo(d, "MonetaEntrataQuantita_TextField");
                ((JComboBox<?>) campo(d, "MonetaUscitaTipo_ComboBox")).setSelectedItem("FIAT");
                ((JComboBox<?>) campo(d, "MonetaEntrataTipo_ComboBox")).setSelectedItem("Crypto");
                entrata.setText("1.234");
                uscita.setText("1,500");
                chiama(d, "EvidenziaProblemi");
                assertEquals("1.500", uscita.getText());
                assertEquals(NumeroDubbio.Esito.COME_LETTO, chiama(d, "ChiarisciQuantita"));
                assertTrue(chiesti.isEmpty(), chiesti.toString());
                uscita.setText("2.500");
                chiama(d, "EvidenziaProblemi");
                risposta = NumeroDubbio.Scelta.NESSUNA;
                assertEquals(NumeroDubbio.Esito.ANNULLATO, chiama(d, "ChiarisciQuantita"));
                risposta = NumeroDubbio.Scelta.INTERO;
                assertEquals(NumeroDubbio.Esito.CAMBIATO, chiama(d, "ChiarisciQuantita"));
                assertEquals("2500", uscita.getText());
                uscita.setText("3.500");
                chiama(d, "EvidenziaProblemi");
                risposta = NumeroDubbio.Scelta.DECIMALI;
                assertEquals(NumeroDubbio.Esito.COME_LETTO, chiama(d, "ChiarisciQuantita"));
                assertEquals("3.500", uscita.getText());
                assertEquals(NumeroDubbio.Esito.COME_LETTO, chiama(d, "ChiarisciQuantita"));
                assertEquals(List.of("2.500|2,500|2500", "2.500|2,500|2500", "3.500|3,500|3500"), chiesti, "la domanda non si ripete, e le cripto non chiedono");
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            } finally {
                d.dispose();
            }
        });
    }

    private static Object campo(Object o, String nome) throws ReflectiveOperationException {
        java.lang.reflect.Field f = o.getClass().getDeclaredField(nome);
        f.setAccessible(true);
        return f.get(o);
    }

    private static Object chiama(Object o, String nome) throws ReflectiveOperationException {
        java.lang.reflect.Method m = o.getClass().getDeclaredMethod(nome);
        m.setAccessible(true);
        return m.invoke(o);
    }

    @Test
    void ancheUnaCommissioneInEuroChiede() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GUI_CommissioniManuali p = new GUI_CommissioniManuali(t -> List.of(), () -> null, (t, m, q) -> null, () -> { });
            p.AggiungiRiga("FIAT", "EUR", "1.500", "");
            p.AggiungiRiga("Crypto", "BNB", "1.500", "2.000");
            risposta = NumeroDubbio.Scelta.INTERO;
            assertTrue(p.ChiarisciValori());
            assertEquals("1500", p.Righe().get(0).quantita);
            assertEquals("1.500", p.Righe().get(1).quantita, "tre decimali di BNB sono normali");
            assertEquals("2000", p.Righe().get(1).valore, "il valore è in euro");
            assertEquals(2, chiesti.size());
        });
    }

    /** Nel log dei dialoghi non va mai quello che l'utente ha scritto in un campo. */
    @Test
    void ilNumeroNonVaNelLog() throws Exception {
        assertEquals("Hai scritto «...»", AppDialog.SenzaVirgolette(NumeroDubbio.Titolo("1.234")));
        String s = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto/NumeroDubbio.java"));
        assertEquals(2, s.split("DialogAction\\.builder\\(AppDialog\\.ID_NUMERO", -1).length - 1);
    }

    /** Nella tabella dei fallimenti la cella resta aperta se si rinuncia, e prende il numero scelto altrimenti. */
    @Test
    void ancheLaCellaDiUnaTabellaChiede() throws Exception {
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            TabellaConSpunte t = new TabellaConSpunte("prova", new String[] {"", "Moneta", "Valore"},
                    new SchedaUI.Colonne[] {SchedaUI.Colonne.TESTO, SchedaUI.Colonne.TESTO, SchedaUI.Colonne.TESTO}, 2);
            t.modello.addRow(new Object[] {true, "ETH", null});
            assertTrue(t.editCellAt(0, 2));
            ((JTextField) t.getEditorComponent()).setText("1.250");
            risposta = NumeroDubbio.Scelta.NESSUNA;
            assertFalse(t.Ferma());
            assertTrue(t.isEditing());
            risposta = NumeroDubbio.Scelta.INTERO;
            assertTrue(t.Ferma());
            assertEquals(new BigDecimal("1250.00"), t.Euro(0));
            assertEquals(2, chiesti.size());
        });
    }

    /** Chi legge un importo scritto a mano e non chiede darebbe per scontato un valore. */
    @Test
    void ogniFinestraConUnImportoChiede() throws Exception {
        for (String f : new String[] {"GUI_VersamentoF24", "GUI_Riporto", "GUI_RiportiGuida", "GUI_ImportiRigo", "GUI_ContoCryptoCom_Pannello", "GUI_ModificaPrezzo", "GUI_RegistraTrancheFallimento",
            "GUI_NuovaProceduraFallimento", "GUI_DatiProcedura", "GUI_ModificaRapportoISEE", "GUI_PrezziMancantiISEE", "GUI_PosizioneLiquidita", "GUI_ClassificazioneMovimento", "GUI_CommissioniManuali",
            "Principale_GiacenzeaData_Microsaldi", "Principale_GiacenzeaData", "GUI_ModificaMovimento", "Principale", "Funzioni"}) {
            String t = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto/" + f + ".java"));
            assertTrue(t.contains("NumeroDubbio.Chiarisci("), f);
            assertFalse(t.contains("per esempio 1.234,56") || t.contains("così: 1.234,56"), f + ": gli esempi non insegnano il punto delle migliaia");
        }
    }
}
