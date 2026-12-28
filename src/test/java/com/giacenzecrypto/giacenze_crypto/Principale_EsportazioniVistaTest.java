package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.Principale_EsportazioniVista.Dove;
import com.giacenzecrypto.giacenze_crypto.Principale_EsportazioniVista.Filtro;
import com.giacenzecrypto.giacenze_crypto.Principale_EsportazioniVista.Modifica;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeMap;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Che cosa si esporta e le modifiche fatte a mano ({@link Principale_EsportazioniVista}, {@link GUI_Esportazioni_Pannello}). Dati inventati. */
class Principale_EsportazioniVistaTest {

    @TempDir
    static Path tempDir;
    private TreeMap<String, String[]> mappa;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void archivio() {
        mappa = new TreeMap<>(Principale.MappaCryptoWallet);
        Principale.MappaCryptoWallet.clear();
        MovimentiStorico.AzzeraBuffer();
        Principale_PulizieVistaTest.archivio();
    }

    @AfterEach
    void rimette() {
        MovimentiStorico.AzzeraBuffer();
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.putAll(mappa);
    }

    private static String[] primo(String wallet) {
        return Principale.MappaCryptoWallet.values().stream().filter(v -> v[3].equals(wallet)).findFirst().orElseThrow();
    }

    @Test
    void siSceglieUnAnnoEUnWallet() {
        var tutti = Principale.MappaCryptoWallet.values();
        List<Dove> l = Principale_EsportazioniVista.Tendina(tutti);
        assertEquals(Dove.TUTTI, l.get(0));
        assertEquals(List.of("Kraken", "Ledger", "OKX"), l.stream().filter(d -> d.wallet() != null).map(Dove::nome).toList());
        assertEquals("2025", Principale_EsportazioniVista.Anni(tutti).get(0));
        assertEquals(tutti.size(), Principale_EsportazioniVista.Scelti(tutti, Dove.TUTTI, null).size());
        Dove kraken = l.stream().filter(d -> "Kraken".equals(d.wallet())).findFirst().orElseThrow();
        assertTrue(Principale_EsportazioniVista.Scelti(tutti, kraken, "2025").stream().allMatch(v -> v[3].equals("Kraken") && v[1].startsWith("2025")));
        assertFalse(Principale_EsportazioniVista.Scelti(tutti, kraken, "2025").isEmpty());
        assertEquals("tatax_Kraken_2025.csv", Principale_EsportazioniVista.NomeFile(kraken, "2025"));
        assertEquals("tatax.csv", Principale_EsportazioniVista.NomeFile(Dove.TUTTI, null));
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 07");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Ledger", "Wallet 07");
        Dove gruppo = Principale_EsportazioniVista.Tendina(tutti).stream().filter(d -> d.gruppo() != null).findFirst().orElseThrow();
        assertEquals("Wallet 07", gruppo.gruppo());
        assertTrue(Principale_EsportazioniVista.Scelti(tutti, gruppo, null).stream().noneMatch(v -> v[3].equals("OKX")));
    }

    @Test
    void leModificheDiconoPrimaEAdesso() {
        String[] v = primo("OKX");
        MovimentiStorico.AccodaPrimaDiModificare(v, MovimentiStorico.OP_PREZZO);
        v[15] = "120.00";
        MovimentiStorico.AccodaPrimaDiModificare(v, MovimentiStorico.OP_NOTE);
        v[21] = "da estratto conto";
        List<Modifica> l = Principale_EsportazioniVista.Modifiche(Principale.MappaCryptoWallet.values(), MovimentiStorico.TutteLeVersioni());
        assertEquals(2, l.size());
        assertEquals(1, Principale_EsportazioniVista.Movimenti(l));
        Modifica prezzo = l.stream().filter(Filtro.PREZZO::Passa).findFirst().orElseThrow(), note = l.stream().filter(Filtro.NOTE::Passa).findFirst().orElseThrow();
        assertEquals("100,00 €", prezzo.prima());
        assertEquals("120,00 €", prezzo.dopo());
        assertEquals("da estratto conto", note.dopo());
        assertEquals(v[0], note.id());
        assertEquals("ETH", note.moneta());
        for (Modifica m : l) assertEquals(1, List.of(Filtro.PREZZO, Filtro.QUANTITA, Filtro.ORARIO, Filtro.NOTE, Filtro.ALTRO).stream().filter(f -> f.Passa(m)).count());
        Principale.MappaCryptoWallet.remove(v[0]);
        assertTrue(Principale_EsportazioniVista.Modifiche(Principale.MappaCryptoWallet.values(), MovimentiStorico.TutteLeVersioni()).stream().allMatch(m -> m.id().isEmpty()), "il movimento non c'è più, la modifica sì");
    }

    @Test
    void lAnteprimaHaINumeriDeiFile() throws Exception {
        GUI_Esportazioni_Pannello[] g = new GUI_Esportazioni_Pannello[1];
        SwingUtilities.invokeAndWait(() -> {
            g[0] = new GUI_Esportazioni_Pannello(new GUI_Esportazioni_Pannello.Azioni() {
                @Override
                public void EsportaModifiche() {
                }

                @Override
                public boolean RimettiModifiche() {
                    return false;
                }

                @Override
                public void Menu(JTable t, MouseEvent e, int c, Runnable dopo) {
                }
            });
            g[0].Aggiorna();
        });
        int righe = EsportaTatax.Costruisci(Principale.MappaCryptoWallet.values(), false).righe().size();
        SwingUtilities.invokeAndWait(() -> {
            int somma = 0;
            JTable t = g[0].Tabelle_().get(0);
            for (int i = 0; i < t.getRowCount(); i++) somma += (Integer) t.getModel().getValueAt(i, 2);
            assertEquals(righe, somma);
            assertTrue(testi(g[0].Riquadri_().get(0)).contains(righe + " righe"));
            JToggleButton anno = trova(g[0], JToggleButton.class).stream().filter(b -> "2025".equals(b.getText())).findFirst().orElseThrow();
            anno.doClick(0);
            assertTrue(testi(g[0].Riquadri_().get(0)).contains(EsportaTatax.Costruisci(Principale_EsportazioniVista.Scelti(Principale.MappaCryptoWallet.values(), Dove.TUTTI, "2025"), false).righe().size() + " righ"));
        });
    }

    static <T extends Component> List<T> trova(Component radice, Class<T> tipo) {
        List<T> l = new java.util.ArrayList<>();
        if (tipo.isInstance(radice)) l.add(tipo.cast(radice));
        if (radice instanceof Container k) for (Component x : k.getComponents()) l.addAll(trova(x, tipo));
        return l;
    }

    private static String testi(Component c) {
        StringBuilder s = new StringBuilder();
        if (c instanceof javax.swing.JLabel l) s.append(l.getText()).append('\n');
        if (c instanceof Container k) for (Component x : k.getComponents()) s.append(testi(x));
        return s.toString();
    }
}
