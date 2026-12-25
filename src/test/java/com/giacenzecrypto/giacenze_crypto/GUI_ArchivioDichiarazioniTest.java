package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Dichiarazione;
import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Famiglia;
import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * La scheda <i>Archivio dichiarazioni</i> ({@link GUI_ArchivioDichiarazioni_Pannello}, {@link Principale_ArchivioVista}): stati degli anni,
 * confronto e continuità dentro la scheda, segno di presentata mai con un clic sulla tabella, eliminazione che dice com'è andata. Dati
 * inventati.
 */
class GUI_ArchivioDichiarazioniTest {

    @TempDir
    static Path cartella;
    @TempDir
    Path radice;
    private GUI_ArchivioDichiarazioni_Pannello p;
    private final List<String> portatoA = new ArrayList<>();

    @BeforeAll
    static void database() {
        VarStatiche.setWorkingDirectory(cartella + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void archivioVuoto() {
        Dichiarazioni.RadiceDiProva = radice.toFile();
    }

    @AfterEach
    void pulisci() {
        Dichiarazioni.RadiceDiProva = null;
        if (p != null) Tabelle.Tabelle_Rilascia(p.Elenco());
    }

    // ------------------------------------------------------------------------------------------------ archivio inventato

    private static Dichiarazione rt(String anno, String creata, String plus) {
        Dichiarazione d = new Dichiarazione();
        d.Fam = Famiglia.RT;
        d.Anno = anno;
        d.Creata = creata;
        d.Versione = "1.0.0";
        d.Totali.put(Principale_Dichiarazioni.TOT_RT_COSTI, "100.00");
        d.Totali.put(Principale_Dichiarazioni.TOT_RT_CORRISPETTIVI, "300.00");
        d.Totali.put(Principale_Dichiarazioni.TOT_RT_PLUS, plus);
        d.Righi.add(new LinkedHashMap<>(Map.of("Tipologia", "Vendite", "Plusvalenza", plus)));
        d.Opzioni.put("LiFo", "sulla totalità dei wallet");
        return d;
    }

    /** {@code righi}: nome, valore iniziale, valore finale, imposta. */
    private static Dichiarazione rw(String anno, String creata, String ic, String... righi) {
        Dichiarazione d = new Dichiarazione();
        d.Fam = Famiglia.RW;
        d.Anno = anno;
        d.Creata = creata;
        d.Versione = "1.0.0";
        for (int i = 0; i < righi.length; i += 4) {
            Map<String, String> r = new LinkedHashMap<>();
            r.put("Rigo", righi[i]);
            r.put("Natura", "CRYPTO");
            r.put("Periodo", "");
            r.put("Valore iniziale", righi[i + 1]);
            r.put("Valore finale", righi[i + 2]);
            r.put("Giorni", "365");
            r.put("IC dovuta", righi[i + 3]);
            r.put("Bollo pagato", "NO");
            d.Righi.add(r);
        }
        d.Totali.put("Righi", String.valueOf(righi.length / 4));
        d.Totali.put(Principale_Dichiarazioni.TOT_RW_IC, ic);
        d.Opzioni.put(Dichiarazioni.OPZIONE_METODO_RW, Dichiarazioni.METODO_RW_SOLO_VALORI_INIZIO_FINE);
        return d;
    }

    private static Dichiarazione registra(Dichiarazione d, boolean presentata) throws Exception {
        File t = Dichiarazioni.NuovaCartellaTemporanea();
        String pdf = "Quadro_" + d.Fam.Sigla + "_" + d.Anno + ".pdf";
        Files.writeString(t.toPath().resolve(pdf), "inventato " + d.Creata);
        Dichiarazioni.Registra(t, d, List.of(pdf));
        if (presentata) Dichiarazioni.ImpostaDefinitiva(d, true);
        return d;
    }

    private void apri() {
        p = new GUI_ArchivioDichiarazioni_Pannello(portatoA::add);
    }

    private static String testi(Container dove) {
        StringBuilder sb = new StringBuilder();
        for (Component c : dove.getComponents()) {
            if (!c.isVisible()) continue;
            if (c instanceof JLabel l) sb.append(l.getText()).append('\n');
            else if (c instanceof JTextComponent t) sb.append(t.getText()).append('\n');
            else if (c instanceof AbstractButton b) sb.append(b.getText()).append('\n');
            if (c instanceof Container k) sb.append(testi(k));
        }
        return sb.toString();
    }

    private static AbstractButton pulsante(Container dove, String testo) {
        for (Component c : dove.getComponents()) {
            if (!c.isVisible()) continue;
            if (c instanceof AbstractButton b && testo.equals(b.getText())) return b;
            if (c instanceof Container k) {
                AbstractButton b = pulsante(k, testo);
                if (b != null) return b;
            }
        }
        return null;
    }

    private static List<String> colonna(JTable t, int c) {
        List<String> l = new ArrayList<>();
        for (int r = 0; r < t.getRowCount(); r++) l.add(String.valueOf(t.getModel().getValueAt(t.convertRowIndexToModel(r), c)));
        return l;
    }

    private void scegli(int... righe) {
        p.Elenco().clearSelection();
        for (int r : righe) p.Elenco().addRowSelectionInterval(r, r);
    }

    // ------------------------------------------------------------------------------------------------ prove

    @Test
    void gliStatiDegliAnniELOrdineDentroLAnno() throws Exception {
        registra(rt("2022", "2023-05-01 10:00:00", "10"), true);
        registra(rw("2022", "2023-05-01 10:00:01", "2", "1 ( A )", "0", "100", "2"), true);
        registra(rt("2023", "2024-05-01 10:00:00", "20"), true);
        registra(rw("2023", "2024-05-01 10:00:01", "2", "1 ( A )", "100", "200", "2"), false);
        registra(rw("2024", "2025-04-01 10:00:00", "2", "1 ( A )", "200", "300", "2"), false);
        Dichiarazione corso = rw("2024", "2025-05-01 10:00:00", "2", "1 ( A )", "200", "310", "2");
        corso.Fotografia = "{}";
        registra(corso, false);
        apri();
        List<String> carte = p.CarteDegliAnni().stream().map(c -> c.getAccessibleContext().getAccessibleName()).toList();
        assertEquals(List.of("2024, In preparazione, W/RW", "2023, In parte, T/RT, W/RW", "2022, Presentata, T/RT, W/RW"), carte);
        assertEquals(List.of("In preparazione", "Bozza"), colonna(p.Elenco(), 1), "prima quella in preparazione, poi la bozza");
        p.TuttiGliAnni(true);
        assertEquals(6, p.Elenco().getRowCount());
        p.SoloPresentate(true);
        assertEquals(List.of("T/RT 2023", "T/RT 2022", "W/RW 2022"), colonna(p.Elenco(), 0));
    }

    @Test
    void laDsuNonCambiaLoStatoDellAnnoSeCiSonoIQuadri() {
        Dichiarazione dsu = new Dichiarazione();
        dsu.Fam = Famiglia.ISEE;
        dsu.Anno = "2024";
        dsu.Creata = "2026-01-10 10:00:00";
        Dichiarazione rw = rw("2024", "2025-05-01 10:00:00", "2");
        rw.Definitiva = true;
        rw.DefinitivaDal = "2025-10-28 11:00:00";
        Principale_ArchivioVista.Anno a = Principale_ArchivioVista.RiassuntoAnno(List.of(dsu, rw));
        assertEquals("Presentata", a.stato().testo());
        assertEquals("W/RW, DSU", a.quadri());
        assertEquals("presentata il 28/10/2025", a.quando());
        assertEquals("Solo bozze", Principale_ArchivioVista.RiassuntoAnno(List.of(dsu)).stato().testo(), "da sola decide lei");
    }

    @Test
    void ilSegnoDiPresentataNonSiMetteConUnClicSullaTabella() throws Exception {
        registra(rt("2024", "2025-05-01 10:00:00", "10"), false);
        apri();
        assertEquals(0, java.util.Arrays.stream(p.Elenco().getMouseListeners()).filter(l -> l.getClass().getName().contains("GUI_ArchivioDichiarazioni")).count());
        assertFalse(p.Elenco().isCellEditable(0, 1));
        assertNotNull(pulsante(p, "Segna presentata"));
        assertNull(pulsante(p, "Togli il segno"));
    }

    @Test
    void ilConfrontoStaNellaSchedaEDiceSoloQuelloCheCambia() throws Exception {
        registra(rw("2024", "2025-04-01 10:00:00", "55", "3 ( Kraken )", "10.00", "11890.00", "17.45", "4 ( Ledger )", "5", "6", "1"), false);
        registra(rw("2024", "2025-05-01 10:00:00", "62", "3 ( Kraken )", "10.00", "12110.00", "24.22", "4 ( Ledger )", "5", "6", "1"), true);
        registra(rt("2024", "2025-05-01 10:00:00", "10"), false);
        apri();
        List<String> nomi = colonna(p.Elenco(), 0);
        scegli(nomi.indexOf("W/RW 2024"), nomi.lastIndexOf("W/RW 2024"));
        JTable t = p.TabellaDettaglio();
        assertEquals(List.of("Bollo dovuto", "Rigo Kraken: Valore finale", "Rigo Kraken: Bollo dovuto"), colonna(t, 0));
        assertEquals(List.of("55,00 €", "11.890,00 €", "17,45 €"), colonna(t, 1), "la più vecchia a sinistra");
        assertEquals(List.of("62,00 €", "12.110,00 €", "24,22 €"), colonna(t, 2));
        assertTrue(testi(p).contains("Cambiano 3 voci fra valori, righi e opzioni"), testi(p));
        assertNotNull(pulsante(p, "Elimina tutte e 2"));
        assertNull(pulsante(p, "Continuità"), "con due scelte le viste di una sola non ci sono");

        scegli(nomi.indexOf("W/RW 2024"), nomi.indexOf("T/RT 2024"));
        assertNull(p.TabellaDettaglio());
        assertTrue(testi(p).contains("Si confrontano solo dichiarazioni dello stesso quadro."), testi(p));
    }

    @Test
    void laContinuitaRigoPerRigo_conLaPresentataDellAnnoPrima() throws Exception {
        registra(rw("2023", "2024-05-01 10:00:00", "2", "1 ( A )", "0", "100.20", "2", "2 ( B )", "0", "500.00", "1", "3 ( C )", "0", "7", "0"), true);
        registra(rw("2024", "2025-05-01 10:00:00", "2", "1 ( A )", "100.40", "300", "2", "2 ( B )", "550.00", "1", "0"), false);
        apri();
        p.ScegliVista(GUI_ArchivioDichiarazioni_Pannello.VISTA_CONTINUITA);
        JTable t = p.TabellaDettaglio();
        assertEquals(List.of("A", "B", "C"), colonna(t, 0));
        assertEquals(List.of("Coincide", "Diverso", "Solo nel 2023"), colonna(t, 4), "venti centesimi non sono una differenza, si confronta all'euro");
        assertEquals(List.of("", "50.00", ""), colonna(t, 3));
        assertTrue(testi(p).contains("1 rigo su 2 non coincide"), testi(p));

        p.ScegliAnno("2023");
        assertTrue(testi(p).contains("Nell'archivio non c'è una W/RW presentata per il 2022."), testi(p));
    }

    @Test
    void passandoAUnQuadroSenzaContinuitaSiTornaAiRighi() throws Exception {
        registra(rw("2024", "2025-05-01 10:00:00", "2", "1 ( A )", "100", "300", "2"), true);
        registra(rt("2024", "2025-05-01 10:00:00", "-10"), true);
        apri();
        scegli(colonna(p.Elenco(), 0).indexOf("W/RW 2024"));
        p.ScegliVista(GUI_ArchivioDichiarazioni_Pannello.VISTA_CONTINUITA);
        scegli(colonna(p.Elenco(), 0).indexOf("T/RT 2024"));
        assertNull(pulsante(p, "Continuità"));
        assertEquals(List.of("Vendite"), colonna(p.TabellaDettaglio(), 0));
        assertTrue(colonna(p.Elenco(), 3).contains("Minusvalenza -10,00 €"));
    }

    @Test
    void unFileCambiatoOMancanteSiVede() throws Exception {
        Dichiarazione d = registra(rt("2024", "2025-05-01 10:00:00", "10"), true);
        File pdf = new File(d.Cartella, "Quadro_RT_2024.pdf");
        assertTrue(pdf.setWritable(true));
        Files.writeString(pdf.toPath(), "cambiato");
        apri();
        assertEquals(List.of("1 da verificare"), colonna(p.Elenco(), 4));
        assertTrue(testi(p).contains("1 file cambiato dopo la generazione"), testi(p));
        assertTrue(testi(p).contains("Cambiato dopo la generazione"));
        assertTrue(pdf.delete());
        p.Ricarica();
        assertTrue(testi(p).contains("1 file non c'è più"), testi(p));
    }

    @Test
    void daQuellaInPreparazioneSiVaALeMieDichiarazioni() throws Exception {
        Dichiarazione d = rt("2024", "2025-05-01 10:00:00", "10");
        d.Fotografia = "{}";
        registra(d, false);
        apri();
        pulsante(p, "Vai a Le mie dichiarazioni").doClick(0);
        assertEquals(List.of("2024"), portatoA);
    }

    @Test
    void lEliminazioneDiceComEAndata() throws Exception {
        Dichiarazione a = registra(rt("2023", "2024-05-01 10:00:00", "10"), false), b = registra(rt("2024", "2025-05-01 10:00:00", "10"), false);
        //la cartella tolta a mano: non è un errore, dall'elenco sparisce anche lei
        for (File f : b.Cartella.listFiles()) assertTrue(f.delete());
        assertTrue(b.Cartella.delete());
        Principale_Dichiarazioni.EsitoEliminazione e = Principale_Dichiarazioni.EliminaTutte(List.of(a, b));
        assertEquals(1, e.eliminate());
        assertEquals(1, e.giaTolte());
        assertEquals(List.of(), e.nonRiuscite());
        assertEquals(List.of(), Dichiarazioni.Elenco());

        //una cartella che non si può rinominare (su Windows un file aperto, qui la radice di sola lettura)
        Dichiarazione c = registra(rt("2022", "2023-05-01 10:00:00", "10"), false);
        if (radice.toFile().setWritable(false) && !new File(radice.toFile(), "prova").mkdir()) {
            try {
                e = Principale_Dichiarazioni.EliminaTutte(List.of(c));
                assertEquals(List.of("T/RT 2022 del 01/05/2023 10:00:00"), e.nonRiuscite());
                assertTrue(c.Cartella.isDirectory(), "è ancora intera");
            } finally {
                radice.toFile().setWritable(true);
            }
        }
    }

    @Test
    void iTotaliHannoTuttoQuelloCheIlManifestDice() throws Exception {
        Dichiarazione d = rt("2021", "2022-05-01 10:00:00", "-800.00");
        d.Totali.put(Principale_RT_Soglia.TOTALE_NOTA, "Prima frase.\nSeconda frase.");
        d.Backup = "backup_x.zip";
        registra(d, true);
        apri();
        p.ScegliVista(GUI_ArchivioDichiarazioni_Pannello.VISTA_TOTALI);
        Map<String, String> m = new LinkedHashMap<>();
        for (int r = 0; r < p.TabellaDettaglio().getRowCount(); r++) m.put(colonna(p.TabellaDettaglio(), 0).get(r), colonna(p.TabellaDettaglio(), 1).get(r));
        assertEquals("-800,00 €", m.get(Principale_Dichiarazioni.TOT_RT_PLUS));
        assertEquals("Prima frase. Seconda frase.", m.get(Principale_RT_Soglia.TOTALE_NOTA));
        assertEquals("01/05/2022 alle 10:00, versione 1.0.0", m.get("Preparata il"));
        assertEquals("backup_x.zip (non più presente)", m.get("Backup dei dati"));
        assertEquals("nessuno", m.get("Errori quando è stata preparata"));
        assertTrue(testi(p).contains("Sotto la soglia dei 51.645,69 euro\nMinusvalenza non riportata in RT."), testi(p));
    }

    @Test
    void nessunTestoDellUtenteDiceAncoraDefinitiva() throws Exception {
        Pattern letterale = Pattern.compile("\"((?:[^\"\\\\\\n]|\\\\.)*)\"");
        List<String> trovati = new ArrayList<>();
        try (var file = Files.list(Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto"))) {
            for (Path f : file.filter(x -> x.toString().endsWith(".java")).toList()) {
                for (String riga : Files.readString(f).split("\n")) {
                    if (riga.strip().startsWith("*") || riga.strip().startsWith("//") || riga.strip().startsWith("/*")) continue;
                    Matcher m = letterale.matcher(riga);
                    while (m.find()) if (m.group(1).matches("(?i).*(dichiarazion[ei] (non )?definitiv|la definitiva|segna come definitiv|come definitiva).*")) trovati.add(f.getFileName() + ": " + m.group(1));
                }
            }
        }
        assertEquals(List.of(), trovati, "nell'archivio e in Le mie dichiarazioni si dice «presentata»");
    }
}
