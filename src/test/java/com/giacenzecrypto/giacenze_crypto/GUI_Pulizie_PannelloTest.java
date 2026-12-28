package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.Periodo;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** La pagina <i>Pulizie</i> ({@link GUI_Pulizie_Pannello}): viste, periodo, effetto della scelta e che cosa si propone di togliere. Dati inventati. */
class GUI_Pulizie_PannelloTest {

    @TempDir
    static Path tempDir;
    private TreeMap<String, String[]> mappa;
    private final List<String> chiesto = new ArrayList<>();
    private final ContoCryptoCom carta = new ContoCryptoCom(ContoCryptoCom.Quale.CARTA), fiat = new ContoCryptoCom(ContoCryptoCom.Quale.FIAT);
    private GUI_Pulizie_Pannello p;
    /** Il movimento che la finestra dell'elenco CSV toglierebbe, {@code null} se l'utente rinuncia. */
    private String daElenco;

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
    void pagina() throws Exception {
        mappa = new TreeMap<>(Principale.MappaCryptoWallet);
        Principale.MappaCryptoWallet.clear();
        MovimentiStorico.AzzeraBuffer();
        Principale_PulizieVistaTest.archivio();
        MovimentiDaSalvare.Fotografa(Principale.MappaCryptoWallet.values());
        Files.write(Path.of(VarStatiche.getFile_CDCCardWallet()), List.of("2024-02-10 09:15:00,Forno,EUR,-12.00,,,EUR,-12.00,0.00,,", "2025-03-01 10:07:00,Bar,EUR,-3.50,,,EUR,-3.50,0.00,,"));
        carta.Rileggi();
        fiat.Rileggi();
        chiesto.clear();
        sullEdt(() -> {
            p = new GUI_Pulizie_Pannello(new GUI_Pulizie_Pannello.Azioni() {
                @Override
                public void MovimentiCambiati() {
                    chiesto.add("cambiati");
                }

                @Override
                public void DaSalvare() {
                    chiesto.add("da salvare");
                }

                @Override
                public void Salva() {
                    chiesto.add("salva");
                }

                @Override
                public void Annulla() {
                    chiesto.add("annulla");
                }

                @Override
                public void EliminaDaElenco() {
                    chiesto.add("elenco");
                    if (daElenco != null) Principale.MappaCryptoWallet.remove(daElenco);
                }

                @Override
                public ContoCryptoCom Conto(ContoCryptoCom.Quale q) {
                    return q == ContoCryptoCom.Quale.CARTA ? carta : fiat;
                }

                @Override
                public void ContoCambiato(boolean giacenza) {
                    carta.Rileggi();
                    chiesto.add("conto");
                }

                @Override
                public void VediMovimenti(String wallet, LocalDate dal, LocalDate al) {
                    chiesto.add("vedi " + wallet + " " + dal + " " + al);
                }

                @Override
                public void Apri(Principale_Menu.Voce pagina) {
                    chiesto.add("apri " + pagina);
                }

                @Override
                public void Menu(JTable tabella, MouseEvent e) {
                }
            });
            p.setSize(1500, 900);
            p.Aggiorna();
            return null;
        });
    }

    @AfterEach
    void rimette() {
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.putAll(mappa);
        MovimentiDaSalvare.Fotografa(mappa.values());
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    private static <T> T sullEdt(Callable<T> c) throws Exception {
        Object[] r = new Object[2];
        SwingUtilities.invokeAndWait(() -> {
            try {
                r[0] = c.call();
            } catch (Throwable t) {
                r[1] = t;
            }
        });
        if (r[1] != null) throw new AssertionError(((Throwable) r[1]).getMessage(), (Throwable) r[1]);
        @SuppressWarnings("unchecked")
        T t = (T) r[0];
        return t;
    }

    private static <T> List<T> trova(Container c, Class<T> tipo) {
        List<T> l = new ArrayList<>();
        for (Component x : c.getComponents()) {
            if (!x.isVisible()) continue;
            if (tipo.isInstance(x)) l.add(tipo.cast(x));
            if (x instanceof Container k) l.addAll(trova(k, tipo));
        }
        return l;
    }

    private String testi() {
        StringBuilder s = new StringBuilder();
        for (Component x : trova(p, Component.class)) s.append(x instanceof JLabel l ? l.getText() : x instanceof AbstractButton b ? b.getText() : x instanceof JTextComponent t ? t.getText() : "").append('\n');
        return s.toString();
    }

    private AbstractButton bottone(String testo) {
        return trova(p, AbstractButton.class).stream().filter(b -> testo.equals(b.getText())).findFirst().orElseThrow(() -> new AssertionError("manca " + testo + "\n" + testi()));
    }

    /** L'effetto parte un attimo dopo la scelta. */
    private void aspetta() throws Exception {
        for (int i = 0; i < 100 && sullEdt(p::Effetto_) == null; i++) Thread.sleep(30);
        assertNotNull(sullEdt(p::Effetto_));
    }

    @Test
    void ilWalletSceltoSiRitrovaEIlPeriodoCambiaIConti() throws Exception {
        JTable t = p.Tabelle_().get(0);
        assertEquals("Kraken", t.getValueAt(0, 0));
        assertEquals(-1, t.getSelectedRow(), "accanto c'è il pulsante che elimina: niente si sceglie da solo");
        assertTrue(testi().contains("Scegli un wallet"), testi());
        sullEdt(() -> {
            t.setRowSelectionInterval(0, 0);
            return null;
        });
        aspetta();
        assertTrue(testi().contains("Kraken, tutto"), testi());
        assertTrue(testi().contains("1 movimento torna da classificare"), testi());
        sullEdt(() -> {
            p.Periodo_(Periodo.Anno(2025));
            return null;
        });
        assertTrue(testi().contains("Kraken, 2025"), testi());
        assertNotNull(bottone("Elimina 1 movimento"));
        sullEdt(() -> {
            bottone("Vedi i movimenti").doClick(0);
            return null;
        });
        assertEquals(List.of("vedi Kraken 2025-03-01 2025-03-01"), chiesto);
        sullEdt(() -> {
            p.Periodo_(new Periodo(LocalDate.of(2025, 5, 1), LocalDate.of(2025, 4, 1)));
            return null;
        });
        assertTrue(testi().contains("La seconda data viene prima della prima."), testi());
    }

    @Test
    void conPiuWalletSiVedeSoloQuelloCheIFiltriSannoMostrare() throws Exception {
        sullEdt(() -> {
            p.Tabelle_().get(0).setRowSelectionInterval(0, 1);
            return null;
        });
        assertFalse(bottone("Vedi i movimenti").isEnabled());
        sullEdt(() -> {
            bottone("Scegli tutti i wallet").doClick(0);
            return null;
        });
        assertTrue(testi().contains("Tutti i wallet, tutto"), testi());
        assertTrue(bottone("Vedi i movimenti").isEnabled());
    }

    @Test
    void conModificheNonSalvateLoDiceEPropoDiSalvare() throws Exception {
        Principale_PulizieVistaTest.mov("2025-07-01 10:00", "OKX", "AC", "EUR", "-10", "ETH", "0.01", "10");
        sullEdt(() -> {
            p.Aggiorna();
            p.Tabelle_().get(0).setRowSelectionInterval(0, 0);
            return null;
        });
        assertTrue(testi().contains("C'è già un movimento da salvare."), testi());
    }

    @Test
    void laVistaCryptoComDiceCheCosaCambiaEComeRimettere() throws Exception {
        sullEdt(() -> {
            p.Vai(GUI_Pulizie_Pannello.Vista.CRYPTO_COM);
            p.Periodo_(Periodo.Anno(2025));
            return null;
        });
        assertTrue(testi().contains("1 riga su 2") && testi().contains("Spariscono 3,50 € di uscite"), testi());
        PuliziaCryptoCom.Togli(carta, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31));
        carta.Rileggi();
        sullEdt(() -> {
            p.Aggiorna();
            return null;
        });
        AbstractButton rimetti = trova(p, AbstractButton.class).stream().filter(b -> b.getText() != null && b.getText().startsWith("Rimetti la riga tolta il")).findFirst().orElseThrow();
        sullEdt(() -> {
            rimetti.doClick(0);
            return null;
        });
        assertEquals(2, carta.Righe().size());
        assertTrue(p.Stato_().contains("Rimessa 1 riga."), p.Stato_());
        assertEquals(List.of("conto"), chiesto);
    }

    @Test
    void daSistemareConNienteDaFareDiceCheEAPosto() throws Exception {
        sullEdt(() -> {
            p.Vai(GUI_Pulizie_Pannello.Vista.DA_SISTEMARE);
            return null;
        });
        assertTrue(testi().contains("Non c'è niente da sistemare") && testi().contains("Nell'archivio non ce ne sono."), testi());
        List<String> viste = new ArrayList<>();
        for (Principale_Menu.Opzione o : p.Opzioni(Principale_Menu.Voce.PULIZIE)) {
            sullEdt(() -> {
                ((Runnable) o.componente()).run();
                return null;
            });
            viste.add(p.Stato_().replaceAll("(?s)[^A-Z_].*", ""));
        }
        assertEquals(List.of("MOVIMENTI", "CRYPTO_COM", "DA_SISTEMARE", "DA_SISTEMARE", "DA_SISTEMARE", "SPAZIO", "MOVIMENTI"), viste);
    }

    @Test
    void daUnElencoCsvSiEliminaESiPuoAnnullare() throws Exception {
        assertTrue(testi().contains("Un file CSV con gli ID"), testi());
        sullEdt(() -> {
            bottone("Elimina da un elenco CSV").doClick(0);
            return null;
        });
        assertFalse(p.Stato_().contains("Fino al Salva"), "chi rinuncia non ha eliminato niente");
        daElenco = Principale.MappaCryptoWallet.firstKey();
        sullEdt(() -> {
            bottone("Elimina da un elenco CSV").doClick(0);
            return null;
        });
        assertTrue(p.Stato_().contains("Eliminato 1 movimento"), p.Stato_());
        assertEquals(List.of("elenco", "elenco"), chiesto);
    }
}
