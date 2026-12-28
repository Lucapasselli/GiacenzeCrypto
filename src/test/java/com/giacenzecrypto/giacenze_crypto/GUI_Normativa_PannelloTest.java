package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** La pagina Normative senza finestra, su sei atti dell'archivio pubblico del progetto copiati in una cartella temporanea. */
class GUI_Normativa_PannelloTest {

    private static final List<String> ATTI = List.of("TUIR_artt_", "TUIR_art6", "Risoluzione_10E", "Risposta_135", "Risoluzione_71E", "LB2025_L207");

    @TempDir
    static Path tempDir;
    private static String cartella;

    @BeforeAll
    static void prepara() throws Exception {
        cartella = VarStatiche.getCartellaComune();
        Copia(tempDir.resolve("Normativa"), ATTI);
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
        VarStatiche.setWorkingDirectory(cartella);
    }

    private static void Copia(Path dove, List<String> quali) throws Exception {
        List<String> righe = Files.readAllLines(Path.of("Normativa/fonti.csv")), si = new java.util.ArrayList<>(List.of(righe.get(0)));
        for (String r : righe) {
            String f = r.split(";")[0];
            if (quali.stream().noneMatch(f::contains)) continue;
            si.add(r);
            Files.createDirectories(dove.resolve(f).getParent());
            Files.copy(Path.of("Normativa", f), dove.resolve(f), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        Files.write(dove.resolve("fonti.csv"), si);
    }

    private static void suEdt(Runnable r) throws Exception {
        Throwable[] e = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                r.run();
            } catch (Throwable x) {
                e[0] = x;
            }
        });
        if (e[0] instanceof Error x) throw x;
        if (e[0] != null) throw new AssertionError(e[0]);
    }

    private static GUI_Normativa_Pannello pagina() {
        GUI_Normativa_Pannello p = new GUI_Normativa_Pannello(true);
        p.setSize(1400, 900);
        p.doLayout();
        assertTrue(p.Pronta());
        return p;
    }

    private static List<String> elenco(GUI_Normativa_Pannello p) {
        List<String> l = new java.util.ArrayList<>();
        for (int i = 0; i < p.Tabella().getRowCount(); i++) l.add(p.Tabella().getValueAt(i, 0) + " " + p.Tabella().getModel().getValueAt(p.Tabella().convertRowIndexToModel(i), GUI_Normativa_Pannello.T_QUANTI));
        return l;
    }

    @Test
    void siLeggeLAttoScelto() throws Exception {
        suEdt(() -> {
            GUI_Normativa_Pannello p = pagina();
            assertEquals(5, p.Tabella().getRowCount());
            assertTrue(p.ScegliAtto("D.P.R. 917/1986") || p.ScegliAtto("TUIR"), elenco(p).toString());
            String t = p.FoglioAperto().getText();
            assertTrue(t.contains("c-sexies) le plusvalenze e gli altri proventi"), t.substring(0, 200));
            assertTrue(p.CitazioneMostrata().endsWith("art. 67, comma 1, lettera c-sexies)"), p.CitazioneMostrata());
            assertEquals("", p.PassaggioMostrato());
            assertTrue(p.ScegliAtto("Interpello 135"));
            assertTrue(p.CitazioneMostrata().endsWith(", pagina 1"), p.CitazioneMostrata());
        });
    }

    @Test
    void cercandoSiVaSulPrimoPassaggioEAvantiSiGira() throws Exception {
        suEdt(() -> {
            GUI_Normativa_Pannello p = pagina();
            p.Cerca("opzioni binarie");
            assertEquals(1, p.Tabella().getRowCount(), elenco(p).toString());
            assertTrue(p.PassaggioMostrato().startsWith("Passaggio 1 di "), p.PassaggioMostrato());
            assertTrue(Principale_NormativaVista.Piatto(p.FoglioAperto().getText()).contains("opzioni binarie"));
            p.Cerca("parola che non esiste da nessuna parte");
            assertEquals(0, p.Tabella().getRowCount(), elenco(p).toString());
            assertTrue(p.Conteggio().startsWith("Nessun risultato."), p.Conteggio());
            assertEquals("", p.PassaggioMostrato());
            p.Cerca("RW");
            assertTrue(p.Conteggio().contains("almeno tre lettere"), p.Conteggio());
            p.Cerca("");
            assertEquals(5, p.Tabella().getRowCount());
        });
    }

    /** I testi aperti da poco si tengono, e dopo un po' i più vecchi si buttano: mai quelli che servono al confronto. */
    @Test
    void ilConfrontoHaSempreTuttiITesti() throws Exception {
        suEdt(() -> {
            GUI_Normativa_Pannello p = pagina();
            for (int giro = 0; giro < 6; giro++) {
                for (int i = 0; i < p.Tabella().getRowCount(); i++) p.Tabella().setRowSelectionInterval(i, i);
                assertTrue(p.ScegliAtto("D.P.R. 917/1986") || p.ScegliAtto("TUIR"));
                p.VaiAllArticolo("68");
                p.Confronta(true);
                String era = p.FogliDelConfronto()[0].getText();
                assertTrue(era.contains("per un importo superiore a 2.000 euro"), giro + " " + era);
                assertFalse(p.FogliDelConfronto()[1].getText().contains("2.000 euro"));
                for (int n = 0; n < p.Versioni(); n++) p.ApriVersione(n);
            }
        });
    }

    @Test
    void leNovitaRestanoFinchéNonSiAprono() throws Exception {
        suEdt(() -> {
            GUI_Normativa_Pannello p = pagina();
            assertEquals("", p.Avviso(), "la prima volta niente è nuovo");
            try {
                Copia(tempDir.resolve("Normativa"), java.util.stream.Stream.concat(ATTI.stream(), java.util.stream.Stream.of("Risoluzione_36E")).toList());
                p.Ricarica();
                assertTrue(p.Avviso().startsWith("Dall'ultimo aggiornamento: un atto nuovo."), p.Avviso());
                //una pagina aperta un'altra volta lo dice ancora
                assertTrue(pagina().Avviso().contains("un atto nuovo"));
                assertTrue(p.ScegliAtto("Risoluzione 36/E"));
                assertEquals("", p.Avviso());
                assertEquals("", pagina().Avviso());
                Files.delete(tempDir.resolve("Normativa/fonti.csv"));
                Copia(tempDir.resolve("Normativa"), ATTI);
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
    }
}
