package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import org.junit.jupiter.api.Test;

/**
 * La larghezza di un campo con elenco a tendina ({@link MascheraUI#CampoElenco}): conta la voce scelta, non la più lunga dell'elenco. Prima un
 * solo token dal nome lunghissimo faceva comparire la barra di scorrimento orizzontale nella maschera del movimento, anche con BTC scelto.
 */
class MascheraUICampoElencoTest {

    private static final String LUNGA = "Un token inventato dal nome lunghissimo che nessuno ha scelto (BSC)";

    private static JComboBox<String> Elenco(String scelta) {
        JComboBox<String> c = new JComboBox<>(new String[]{"", "BTC", "Portafoglio di prova", LUNGA});
        c.setSelectedItem(scelta);
        return c;
    }

    @Test
    void laVoceLungaNonSceltaNonAllargaIlCampo() {
        JComboBox<String> c = Elenco("BTC");
        assertTrue(c.getPreferredSize().width > 300, "l'elenco intero deve essere largo, o la prova non dice niente");
        assertEquals(120, MascheraUI.CampoElenco("Moneta", c, 120, 300).getPreferredSize().width);
    }

    @Test
    void ilCampoSegueLaVoceSceltaFraIDueLimiti() {
        JComboBox<String> c = Elenco("");
        JPanel p = MascheraUI.CampoElenco("Moneta", c, 60, 300);
        assertEquals(60, p.getPreferredSize().width);
        c.setSelectedItem("Portafoglio di prova");
        int media = p.getPreferredSize().width;
        assertTrue(media > 60 && media < 300, "larghezza " + media);
        c.setSelectedItem(LUNGA);
        assertEquals(300, p.getPreferredSize().width);
        c.setSelectedItem("BTC");
        assertTrue(p.getPreferredSize().width < media);
    }

    @Test
    void ilMinimoNonDipendeDalleVoci() {
        assertEquals(120, MascheraUI.CampoElenco("Moneta", Elenco(LUNGA), 120, 300).getMinimumSize().width);
    }
}
