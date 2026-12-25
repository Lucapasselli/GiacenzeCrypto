package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import javax.swing.JPanel;
import org.junit.jupiter.api.Test;

/**
 * Le file di pulsanti dei passi in <i>Le mie dichiarazioni</i>: nella beta 1.0.67.01, sotto i 1200 pixel di finestra, il pulsante che andava a
 * capo restava nascosto perché la fila chiedeva sempre l'altezza di una riga.
 */
class SezioniUIFilaACapoTest {

    private static JPanel Blocco(int larghezza) {
        JPanel b = new JPanel();
        b.setPreferredSize(new Dimension(larghezza, 20));
        return b;
    }

    /** Due passate, come fa Swing: la prima dà la larghezza, la seconda l'altezza che ne deriva. */
    private static JPanel Disposta(int larghezza) {
        JPanel fila = SezioniUI.FilaACapo(4, Blocco(200), Blocco(200), Blocco(250));
        JPanel fuori = new JPanel(new BorderLayout());
        fuori.add(fila, BorderLayout.NORTH);
        fuori.setSize(larghezza, 400);
        for (int i = 0; i < 2; i++) {
            fila.invalidate();
            fuori.doLayout();
            fila.doLayout();
        }
        return fila;
    }

    @Test
    void conLoSpazioRestaSuUnaRiga() {
        assertEquals(20, Disposta(900).getHeight());
    }

    @Test
    void senzaSpazioCresceEOgniPulsanteSiVede() {
        for (int larghezza : new int[]{600, 420, 270}) {
            JPanel fila = Disposta(larghezza);
            assertEquals(larghezza == 270 ? 60 : 40, fila.getHeight(), "larga " + larghezza);
            for (Component c : fila.getComponents()) {
                assertTrue(c.getY() + c.getHeight() <= fila.getHeight() && c.getX() + c.getWidth() <= fila.getWidth(), "a " + larghezza + " esce: " + c.getBounds());
            }
        }
    }
}
