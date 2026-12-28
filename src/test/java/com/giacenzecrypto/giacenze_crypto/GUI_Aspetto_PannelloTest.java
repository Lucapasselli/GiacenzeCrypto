package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.Aggiornamenti.Rilascio;
import com.giacenzecrypto.giacenze_crypto.Aggiornamenti.Risultato;
import java.io.InputStream;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Le pagine <i>Aspetto e programma</i> ({@link GUI_Aspetto_Pannello}) e <i>Donazioni</i> ({@link GUI_Donazioni_Pannello}). */
class GUI_Aspetto_PannelloTest {

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    private static GUI_Aspetto_Pannello pagina() {
        GUI_Aspetto_Pannello p = new GUI_Aspetto_Pannello("Chiaro", Principale_AspettoVista.NORMALI, new GUI_Aspetto_Pannello.Azioni() {
            @Override
            public void Riavvia() {
            }

            @Override
            public void VerificaServizi() {
            }

            @Override
            public void InviaSegnalazione() {
            }
        }, () -> null);
        p.Aggiorna();
        return p;
    }

    @Test
    void temaECaratteriSiScrivonoSubitoELaStrisciaDiceCheMancaIlRiavvio() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GUI_Aspetto_Pannello p = pagina();
            assertTrue(p.Temi_().get(0).isSelected() && p.Caratteri_()[1].isSelected());
            assertFalse(p.Striscia_().isVisible());
            p.Temi_().get(2).doClick(0);
            assertEquals(FlatTemaBluLaf.NOME_TEMA, DatabaseH2.Opzioni_Leggi("Tema"));
            assertTrue(p.Striscia_().Testo().startsWith("Il tema cambia al prossimo avvio"));
            p.Caratteri_()[3].doClick(0);
            assertEquals(16, Principale_AspettoVista.CaratteriScelti());
            assertTrue(p.Striscia_().Testo().startsWith("Il tema e i caratteri cambiano"));
            p.Temi_().get(0).doClick(0);
            p.Caratteri_()[1].doClick(0);
            assertFalse(p.Striscia_().isVisible(), "tornando alla scelta di adesso non c'è niente da riavviare");
        });
    }

    @Test
    void unaGrandezzaCheNonSiProponeValeComeQuellaNormale() {
        for (String v : List.of("", "abc", "99", "12.5")) {
            DatabaseH2.Opzioni_Scrivi(Principale_AspettoVista.OPZIONE_CARATTERI, v);
            assertEquals(12, Principale_AspettoVista.CaratteriScelti(), v);
        }
        assertTrue(ProfiliUtente.PRINCIPALE_ASPETTO.contains(Principale_AspettoVista.OPZIONE_CARATTERI), "un profilo nuovo può copiarla con l'aspetto");
    }

    @Test
    void iLogSiAccendonoDaQui() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GUI_Aspetto_Pannello p = pagina();
            p.Interruttori_().get(1).doClick(0);
            assertTrue(VarCondivise.LogJsonDefi);
            assertEquals("SI", DatabaseH2.Pers_Opzioni_Leggi("LogJsonDefi"));
            p.Interruttori_().get(1).doClick(0);
            assertFalse(VarCondivise.LogJsonDefi);
        });
    }

    @Test
    void cheCosaDireDegliAggiornamenti() {
        LocalDate oggi = LocalDate.of(2026, 6, 10);
        long quando = oggi.atTime(9, 5).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        assertEquals("È uscita la 9.9.9.01, una beta", Principale_AspettoVista.Aggiornamento(new Risultato(Aggiornamenti.Stato.DISPONIBILE, new Rilascio("9.9.9.01", true, "", List.of()), null), quando, oggi));
        assertEquals("È l'ultima, controllato oggi alle 09:05", Principale_AspettoVista.Aggiornamento(new Risultato(Aggiornamenti.Stato.AGGIORNATO, null, null), quando, oggi));
        assertEquals("Il controllo non è riuscito il 10/06/2026 alle 09:05", Principale_AspettoVista.Aggiornamento(new Risultato(Aggiornamenti.Stato.SCONOSCIUTO, null, "x"), quando, oggi.plusDays(1)), "non sapere non è essere aggiornati");
        assertEquals("Non ancora controllato in questa sessione", Principale_AspettoVista.Aggiornamento(null, 0, oggi));
    }

    /** I disegni letti con {@code zbarimg} il 27/12/2026: ognuno porta l'indirizzo del suo pulsante. Un disegno o un indirizzo cambiato va riletto. */
    @Test
    void iDisegniDelleDonazioniSonoQuelliVerificati() throws Exception {
        Map<String, String> letti = Map.of("qrcode_ethereum", "d4b70e7e446353b1", "qrcode_solana", "57792b2b7c53f612", "qrcode_paypal", "731f10814735c591");
        assertEquals(letti.size(), GUI_Donazioni_Pannello.MODI.size());
        for (GUI_Donazioni_Pannello.Modo m : GUI_Donazioni_Pannello.MODI) {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            try (InputStream i = GUI_Aspetto_PannelloTest.class.getResourceAsStream("/Images/" + m.immagine() + ".png")) {
                d.update(i.readAllBytes());
            }
            d.update(m.valore().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            assertEquals(letti.get(m.immagine()), HexFormat.of().formatHex(d.digest()).substring(0, 16), m.nome());
        }
    }
}
