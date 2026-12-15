package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.GraphicsEnvironment;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * La scheda <i>Carte</i>: scegliere una riga nella tabella in alto limita i movimenti sotto a quel periodo, e <i>Azzera filtri</i> li
 * rimette tutti. Serve uno schermo (il popup dei filtri per colonna è una finestra): saltato in headless e sul desktop Wayland, si fa
 * girare sul display virtuale come {@code DownloadEseguiBloccanteTest}. Dati inventati.
 */
class GUI_CarteFiltriTest {

    @BeforeAll
    static void serveLoSchermo() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Ambiente headless: prova saltata");
        String wayland = System.getenv("WAYLAND_DISPLAY");
        Assumptions.assumeTrue(wayland == null || wayland.isBlank() || Boolean.getBoolean("gui.desktop"),
                "Desktop Wayland: prova saltata, va lanciata sul display virtuale");
    }

    private static Object campo(Object o, String nome) throws Exception {
        Field f = o.getClass().getDeclaredField(nome);
        f.setAccessible(true);
        return f.get(o);
    }

    private static Principale_Carte.Voce spesa(String data, String descrizione, String importo) {
        return new Principale_Carte.Voce(Principale_Carte.CARTA_CRYPTOCOM, data, Principale_Carte.Tipo.SPESA, descrizione,
                new BigDecimal(importo), "", null);
    }

    @Test
    void laRigaInAltoLimitaIMovimentiEAzzeraFiltriLiRimette() throws Exception {
        Throwable[] errore = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                GUI_Carte c = new GUI_Carte(() -> {
                }, id -> {
                });
                List<Principale_Carte.Voce> voci = List.of(spesa("2025-03-05 10:00:00", "Uno", "-10"),
                        spesa("2026-01-05 10:00:00", "Due", "-20"), spesa("2026-02-05 10:00:00", "Tre", "-30"));
                c.Imposta(voci, null, null);
                JTable alto = (JTable) campo(c, "tabellaRiepilogo");
                JTable basso = (JTable) campo(c, "tabellaMovimenti");
                assertEquals(2, alto.getRowCount(), "due anni");
                assertEquals(3, basso.getRowCount(), "senza scelta, tutti i movimenti");

                int riga2026 = -1;
                for (int r = 0; r < alto.getRowCount(); r++) {
                    if ("2026".equals(alto.getValueAt(r, 0))) riga2026 = r;
                }
                alto.setRowSelectionInterval(riga2026, riga2026);
                assertEquals(2, basso.getRowCount(), "solo il 2026");

                //Un ricalcolo (per esempio una categoria cambiata) non perde la scelta
                c.Imposta(voci, null, null);
                assertEquals(2, basso.getRowCount(), "la scelta resta dopo un ricalcolo");

                //Con una ricerca in più le righe scendono, e Azzera filtri toglie tutto: scelta e ricerca
                ((JTextField) campo(c, "cerca")).setText("Due");
                assertEquals(1, basso.getRowCount());
                ((JButton) campo(c, "bottoneAzzeraFiltri")).doClick();
                assertEquals(3, basso.getRowCount(), "dopo Azzera filtri ci sono tutti i movimenti");
                assertEquals("", ((JTextField) campo(c, "cerca")).getText());
                assertEquals(-1, alto.getSelectedRow());
            } catch (Throwable t) {
                errore[0] = t;
            }
        });
        if (errore[0] != null) throw new AssertionError(errore[0]);
    }
}
