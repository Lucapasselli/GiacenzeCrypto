package com.giacenzecrypto.giacenze_crypto;

import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link GUI_ModificaPrezzo#Chiedi}: la finestra di attesa si chiude <b>prima</b> che compaia quella dei prezzi, e chi la apre
 * riprende solo quando l'utente ha finito. Fino al 23/12/2026 «Attendi scaricamento dei prezzi» restava aperta sotto, o davanti, a quella
 * dei prezzi. Vuole il display virtuale, come {@link DownloadEseguiBloccanteTest}.
 */
class GUI_ModificaPrezzoAttesaTest {

    @BeforeAll
    static void serveLoSchermo() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Ambiente headless");
        String wayland = System.getenv("WAYLAND_DISPLAY");
        Assumptions.assumeTrue(wayland == null || wayland.isBlank() || Boolean.getBoolean("gui.desktop"), "Desktop Wayland: va lanciata sul display virtuale");
    }

    private static Principale_PrezzoVista.Domanda domanda() {
        Moneta m = new Moneta();
        m.Moneta = "ETH";
        m.Qta = "1";
        m.Tipo = "Crypto";
        return Principale_PrezzoVista.DiMonete(Principale_PrezzoVista.Uso.MONETA, m, null, new Prezzi.InfoPrezzo(null, "", 0, java.math.BigDecimal.ZERO, null, "ETH"), 1741602000000L, "", "Per la prova.");
    }

    private static Window visibile(Class<? extends Window> tipo) {
        return Arrays.stream(Window.getWindows()).filter(w -> tipo.isInstance(w) && w.isShowing()).findFirst().orElse(null);
    }

    private static void attendi(BooleanSupplier cosa, String descrizione) throws Exception {
        long fine = System.currentTimeMillis() + 15000;
        while (!cosa.getAsBoolean()) {
            assertTrue(System.currentTimeMillis() < fine, descrizione);
            Thread.sleep(30);
        }
    }

    private static CountDownLatch apri(Download attesa, java.util.function.Supplier<Principale_PrezzoVista.Domanda> leggi) {
        CountDownLatch tornato = new CountDownLatch(1);
        SwingUtilities.invokeLater(() -> {
            assertNull(GUI_ModificaPrezzo.Chiedi(attesa, leggi, null, "la prova"), "chiudere la finestra è una rinuncia");
            tornato.countDown();
        });
        return tornato;
    }

    @Test
    void lAttesaSiChiudePrimaDellaFinestraDeiPrezzi() throws Exception {
        Download attesa = new Download();
        CountDownLatch pronti = new CountDownLatch(1);
        CountDownLatch tornato = apri(attesa, () -> {
            try { pronti.await(10, TimeUnit.SECONDS); } catch (InterruptedException e) { return null; }
            return domanda();
        });
        attendi(attesa::isShowing, "mentre si leggono i prezzi l'attesa è aperta");
        assertNull(visibile(GUI_ModificaPrezzo.class));
        pronti.countDown();
        attendi(() -> visibile(GUI_ModificaPrezzo.class) != null, "la finestra dei prezzi si apre");
        assertNull(visibile(Download.class), "l'attesa non resta aperta insieme a quella dei prezzi");
        assertEquals(1, tornato.getCount(), "chi l'ha aperta aspetta la scelta dell'utente");
        SwingUtilities.invokeLater(visibile(GUI_ModificaPrezzo.class)::dispose);
        assertTrue(tornato.await(10, TimeUnit.SECONDS), "chiusa la finestra dei prezzi si riprende");
    }

    /** Chi chiude l'attesa ha rinunciato: la finestra dei prezzi non deve comparire dopo, da sola. */
    @Test
    void chiudereLAttesaEUnaRinuncia() throws Exception {
        Download attesa = new Download();
        CountDownLatch pronti = new CountDownLatch(1), finito = new CountDownLatch(1);
        CountDownLatch tornato = apri(attesa, () -> {
            try { pronti.await(10, TimeUnit.SECONDS); } catch (InterruptedException e) { return null; }
            Principale_PrezzoVista.Domanda t = domanda();
            finito.countDown();
            return t;
        });
        attendi(attesa::isShowing, "l'attesa è aperta");
        SwingUtilities.invokeLater(attesa::dispose);
        assertTrue(tornato.await(10, TimeUnit.SECONDS));
        pronti.countDown();
        assertTrue(finito.await(10, TimeUnit.SECONDS));
        Thread.sleep(500);
        assertNull(visibile(GUI_ModificaPrezzo.class));
    }
}
