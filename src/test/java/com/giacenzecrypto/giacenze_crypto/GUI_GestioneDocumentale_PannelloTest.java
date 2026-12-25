package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_GestioneDocumentale.Doc;
import com.giacenzecrypto.giacenze_crypto.Principale_GestioneDocumentale.Famiglia;
import com.giacenzecrypto.giacenze_crypto.Principale_GestioneDocumentale.Quadro;
import com.giacenzecrypto.giacenze_crypto.Principale_GestioneDocumentale.Senza;
import com.giacenzecrypto.giacenze_crypto.Principale_GestioneDocumentale.Usi;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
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

/**
 * La scheda <i>Gestione Documentale</i> ({@link GUI_GestioneDocumentale_Pannello}, {@link Principale_GestioneDocumentale}): che cos'è un documento, a
 * che cosa serve, che cosa si perde eliminandolo e quali movimenti non ne hanno uno. Documenti e movimenti inventati.
 */
class GUI_GestioneDocumentale_PannelloTest {

    @TempDir
    static Path tempDir;

    private static final String META = "0x1111111111111111111111111111111111111111";

    private int progressivo;
    private GUI_GestioneDocumentale_Pannello p;
    private final List<String> chiesto = new ArrayList<>();

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
        for (String rete : new String[] {"ETH", "ARB", "BASE"}) DatabaseH2.Pers_GruppoWallet_Scrivi(META + " (" + rete + ")", "Wallet 02");
        DatabaseH2.Pers_GruppoAlias_Scrivi("Wallet 02", "MetaMask", false);
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void vuota() throws Exception {
        Principale.MappaCryptoWallet.clear();
        try (var s = DatabaseH2.connectionPersonale.createStatement()) {
            for (String t : new String[] {"DOCUMENTIFONTE", "VERSAMENTI_F24", "SCARTI_IMPORT"}) s.executeUpdate("DELETE FROM " + t);
        }
    }

    @AfterEach
    void rilascia() {
        DocumentiFonte.ScartaBuffer();
        Principale.MappaCryptoWallet.clear();
        if (p == null) return;
        for (JTable t : List.of(p.Elenco(), p.TabellaSenza(), p.TabellaWallet())) Tabelle.Tabelle_Rilascia(t);
    }

    // ------------------------------------------------------------------------------------------------ dati

    private String[] mov(String quando, String wallet, String documento, String origine) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = quando.replaceAll("[-: ]", "") + "00_" + wallet.replaceAll("\\W", "") + "_1_" + (++progressivo) + "_DC";
        v[1] = quando;
        v[3] = wallet;
        v[11] = "BTC";
        v[12] = "Crypto";
        v[13] = "1";
        v[22] = origine;
        v[41] = documento;
        Principale.MappaCryptoWallet.put(v[0], v);
        return v;
    }

    private int doc(String nome, String tipo, String origine, String importato) throws Exception {
        return doc(nome, tipo, origine, importato, "Data,Moneta\n2025-01-02," + nome + "\n");
    }

    private int doc(String nome, String tipo, String origine, String importato, String contenuto) throws Exception {
        int id = DocumentiFonte.RegistraContenuto(contenuto, nome, tipo, origine).Id;
        assertTrue(id > 0);
        long quando = LocalDateTime.parse(importato).atZone(ZoneId.of("Europe/Rome")).toInstant().toEpochMilli();
        try (var s = DatabaseH2.connectionPersonale.createStatement()) {
            s.executeUpdate("UPDATE DOCUMENTIFONTE SET DataImport = " + quando + " WHERE Id = " + id);
        }
        return id;
    }

    private static Doc uno(int id) {
        return Principale_GestioneDocumentale.Calcola().documenti().stream().filter(d -> d.Id() == id).findFirst().orElseThrow();
    }

    private static String stato(int id) {
        return Principale_GestioneDocumentale.Stato(uno(id)).testo();
    }

    private static List<String> titoli(List<Fatto> l) {
        return l.stream().map(Fatto::titolo).toList();
    }

    private static List<String> effetti(Integer... id) {
        List<Integer> voluti = List.of(id);
        return titoli(Principale_GestioneDocumentale.Effetti(Principale_GestioneDocumentale.Calcola().documenti().stream().filter(d -> voluti.contains(d.Id())).toList(), Usi.Leggi()));
    }

    // ------------------------------------------------------------------------------------------------ che cos'è un documento

    @Test
    void nomeTipoEProvenienza() throws Exception {
        int csv = doc("binance.csv", "CSV", "Binance CSV.json", "2026-08-15T10:00");
        int okx = doc("OKX_1.ndjson", "NDJSON", "OKX", "2026-12-23T08:10");
        int b1 = doc("DeFi_1.ndjson", "NDJSON", "DeFi", "2026-11-13T18:22"), b2 = doc("DeFi_2.ndjson", "NDJSON", "DeFi", "2026-11-13T18:29"), api = doc("binance_1.ndjson", "NDJSON", "binance", "2026-11-13T18:29");
        int g = doc("estratto.pdf", "GIUSTIFICATIVO", "Giustificativi di spesa", "2026-12-16T21:00"), f24 = doc("f24.pdf", "QUIETANZA", "Versamenti F24", "2026-12-18T19:00");
        DocumentiFonte.ImpostaDatiGiustificativo(g, "Estratto conto 2025", "2025-01-01", "2025-12-31");
        assertEquals("binance.csv", uno(csv).nome);
        assertEquals("Scarico OKX del 23/12/2026", uno(okx).nome);
        assertEquals("Blockchain del 13/11/2026, 18:22", uno(b1).nome, "due letture dello stesso giorno si distinguono dall'ora");
        assertEquals("Blockchain del 13/11/2026, 18:29", uno(b2).nome);
        assertEquals("Scarico Binance del 13/11/2026", uno(api).nome);
        assertEquals("Estratto conto 2025", uno(g).nome);
        assertEquals(List.of(Famiglia.FILE, Famiglia.EXCHANGE, Famiglia.CATENA, Famiglia.GIUSTIFICATIVI, Famiglia.GIUSTIFICATIVI), java.util.stream.Stream.of(csv, okx, b1, g, f24).map(i -> uno(i).famiglia).toList());
        assertEquals(List.of("CSV", "API", "Blockchain", "Giustificativo", "Quietanza"), java.util.stream.Stream.of(csv, okx, b1, g, f24).map(i -> uno(i).arriva).toList());
        assertEquals("2025-01-01 2025-12-31", uno(g).Dal() + " " + uno(g).Al());
        assertEquals(okx, Principale_GestioneDocumentale.Calcola().documenti().get(0).Id(), "prima l'ultimo importato");
    }

    @Test
    void conteggiPerWallet() throws Exception {
        int id = doc("DeFi_1.ndjson", "NDJSON", "DeFi", "2026-12-16T20:00"), carta = doc("carta.csv", "CSV", "MiniPay carta", "2026-12-17T20:00");
        mov("2026-10-01 10:00", META + " (ETH)", "" + id, "A");
        mov("2026-11-01 10:00", META + " (ARB)", id + "|" + carta, "A");
        mov("2026-09-01 10:00", META + " (ARB)", "" + id, "A");
        mov("2026-12-01 10:00", "Binance", "|" + id, "A");
        Doc d = uno(id);
        assertEquals(3, d.movimenti);
        assertEquals(1, d.collegati);
        assertEquals("2026-09-01 2026-12-01", d.Dal() + " " + d.Al());
        assertEquals("Binance, MetaMask, 2 reti", d.Wallet());
        assertEquals(List.of("MetaMask, ARB", "MetaMask, ETH", "Binance"), d.wallet.values().stream().map(w -> w.nome).toList());
        assertEquals("MetaMask, ARB", uno(carta).Wallet());
        assertEquals("Ha movimenti", stato(id));
        assertEquals("Collegato", stato(carta));
        assertEquals(List.of("Ne nascono 3 movimenti", "È collegato a un altro movimento"), titoli(Principale_GestioneDocumentale.Fatti(d)));
        assertEquals(List.of("Spariscono anche i suoi 3 movimenti", "Il movimento collegato resta", "Si può tornare indietro"), effetti(id));
        assertEquals(List.of("Il movimento collegato resta", "Si può tornare indietro"), effetti(carta));
    }

    /** Senza movimenti non vuol dire inutile: chi lo usa si dice nella scheda e nella conferma di eliminazione. */
    @Test
    void documentiUsatiAncheSenzaMovimenti() throws Exception {
        int f24 = doc("f24.pdf", "QUIETANZA", "Versamenti F24", "2026-12-18T19:00"), okx = doc("OKX_1.ndjson", "NDJSON", "OKX", "2026-10-25T08:10"), okx2 = doc("OKX_2.ndjson", "NDJSON", "OKX", "2026-10-26T08:10");
        int conto = doc("e.pdf", "GIUSTIFICATIVO", "Giustificativi di spesa", "2026-12-16T21:00"), nexo = doc("nexo.csv", "CSV", "Nexo CSV.json", "2026-12-16T22:00"), niente = doc("DeFi_1.ndjson", "NDJSON", "DeFi", "2026-11-13T18:22");
        VersamentiF24.Aggiungi("1727", 2025, LocalDate.of(2026, 6, 30), BigDecimal.TEN, "", f24);
        ScartiImport.Registra("OKX", okx, List.of(new String[] {"a:1", "Tipo 9", "2026-10-20 10:00:00"}, new String[] {"a:2", "Tipo 9", "2026-10-21 10:00:00"}));
        DocumentiFonte.ImpostaDatiGiustificativo(conto, "", "2024-01-01", "2024-12-31");
        DocumentiFonte.ImpostaRapporto(conto, "Conto <b>Uno</b>");
        assertEquals(List.of("Versamento F24", "Righe da recuperare", "Usato dal programma", "Estratto conto", "Usato dal programma", "Senza movimenti"),
                java.util.stream.Stream.of(f24, okx, okx2, conto, nexo, niente).map(GUI_GestioneDocumentale_PannelloTest::stato).toList());

        Fatto f = Principale_GestioneDocumentale.Fatti(uno(f24)).get(0);
        assertEquals("È la quietanza di un versamento F24", f.titolo());
        assertEquals("Codice 1727 per il 2025, del 30/06/2026.", f.testo());
        assertEquals(List.of("Il versamento F24 resta senza quietanza", "Nessun movimento cambia"), effetti(f24));
        assertEquals(List.of("Le 2 righe non riconosciute vanno perse", "I saldi di OKX perdono questo scarico", "Nessun movimento cambia"), effetti(okx));
        assertEquals(List.of("Il conto «Conto <b>Uno</b>» perde un estratto", "Nessun movimento cambia"), effetti(conto));
        assertEquals(List.of("Le spese Nexo perdono questo file", "Nessun movimento cambia"), effetti(nexo));
        assertEquals(List.of("Nessun movimento cambia"), effetti(niente));
        assertEquals(List.of("Il versamento F24 resta senza quietanza", "Le 2 righe non riconosciute vanno perse", "I saldi di OKX perdono questi scarichi", "Nessun movimento cambia"), effetti(f24, okx, okx2));

        String html = Principale_GestioneDocumentale.PerditeHtml(DocumentiFonte.Elenco(), Usi.Leggi());
        assertTrue(html.contains("Conto &lt;b&gt;Uno&lt;/b&gt;") && html.contains("resta senza quietanza"), html);
        assertEquals("", Principale_GestioneDocumentale.PerditeHtml(List.of(DocumentiFonte.Leggi(niente)), Usi.Leggi()));
    }

    /** L'id di un documento eliminato si riusa: senza scollegarla, il versamento avrebbe come quietanza il prossimo file importato. */
    @Test
    void eliminandoLaQuietanzaIlVersamentoNonPrendeIlDocumentoSuccessivo() throws Exception {
        int f24 = doc("f24.pdf", "QUIETANZA", "Versamenti F24", "2026-12-18T19:00");
        VersamentiF24.Aggiungi("1727", 2025, LocalDate.of(2026, 6, 30), BigDecimal.TEN, "", f24);
        DocumentiFonte.Annulla(f24);
        assertEquals(0, VersamentiF24.Leggi().get(0).documento());
        int dopo = doc("altro.csv", "CSV", "Prova", "2026-12-19T19:00");
        assertEquals(f24, dopo, "l'id si riusa davvero");
        assertEquals("Senza movimenti", stato(dopo));
    }

    @Test
    void importazioneRifattaECopiaMancante() throws Exception {
        int id = doc("OKX_1.ndjson", "NDJSON", "OKX", "2026-10-25T08:10"), rotto = doc("a.csv", "CSV", "Prova", "2026-10-26T08:10");
        DocumentiFonte.AggiornaMovimenti(id, 588);
        assertTrue(titoli(Principale_GestioneDocumentale.Fatti(uno(id))).contains("Aveva dato 588 movimenti"));
        Files.delete(DocumentiFonte.FileConservato(rotto).toPath());
        assertEquals("Copia mancante", stato(rotto));
        assertEquals("La copia del file non c'è più", Principale_GestioneDocumentale.Fatti(uno(rotto)).get(0).titolo());
    }

    // ------------------------------------------------------------------------------------------------ movimenti senza documento

    @Test
    void senzaDocumento_soloQuelliImportati() throws Exception {
        int id = doc("binance.csv", "CSV", "Binance CSV.json", "2026-08-15T10:00");
        mov("2024-01-01 10:00", "Binance", "" + id, "A");
        mov("2021-04-01 10:00", "Binance", "", "A");
        mov("2022-05-01 10:00", "Binance", "", "A");
        mov("2023-05-01 10:00", "Binance", "|" + id, "A");
        mov("2020-05-01 10:00", "Binance", "", "M");
        mov("2020-06-01 10:00", "Binance", "", "AU");
        mov("2023-05-01 10:00", "Ledger", "", "M");
        mov("2023-05-01 10:00", META + " (ETH)", "", "A")[23] = "123";
        mov("2023-05-01 10:00", "Crypto.com App", "", "A");
        mov("2023-05-01 10:00", "Kraken", "999", "A");
        Quadro q = Principale_GestioneDocumentale.Calcola();
        Map<String, Senza> w = q.wallet().stream().collect(Collectors.toMap(x -> x.nome, x -> x));
        Senza b = w.get("Binance");
        assertEquals("2 2 2 2021-04-01 2022-05-01", b.conDocumento + " " + b.senza + " " + b.altri + " " + b.dal + " " + b.al);
        assertEquals("Binance", q.wallet().get(0).nome, "prima chi ne ha di più");
        assertEquals(5, q.MovimentiSenzaDocumento());
        assertEquals(1, w.get("Kraken").senza, "un documento che non c'è più nel registro non vale");
        assertEquals("Una parte", Principale_GestioneDocumentale.Stato(b).testo());
        assertEquals("A mano", Principale_GestioneDocumentale.Stato(w.get("Ledger")).testo());
        assertEquals("Nessun documento", Principale_GestioneDocumentale.Stato(w.get("MetaMask, ETH")).testo());
        assertTrue(b.Raccordabile());
        assertFalse(w.get("MetaMask, ETH").Raccordabile() || w.get("Crypto.com App").Raccordabile() || w.get("Ledger").Raccordabile());
    }

    // ------------------------------------------------------------------------------------------------ pannello

    private void pannello() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            p = new GUI_GestioneDocumentale_Pannello(new GUI_GestioneDocumentale_Pannello.Azioni() {
                @Override
                public void ApriMovimenti(String documento, String wallet, LocalDate dal, LocalDate al) {
                    chiesto.add("movimenti " + documento + " " + wallet + " " + dal + " " + al);
                }

                @Override
                public void Raccorda(String exchange) {
                    chiesto.add("raccorda " + exchange);
                }

                @Override
                public void Versamenti() {
                    chiesto.add("versamenti");
                }

                @Override
                public void Giustificativi() {
                    chiesto.add("giustificativi");
                }

                @Override
                public void MovimentiCambiati() {
                    chiesto.add("cambiati");
                }

                @Override
                public void Menu(JTable tabella, MouseEvent evento, int colonnaID) {
                }
            });
            p.setSize(1440, 900);
            disponi(p);
        });
    }

    private static void disponi(Container c) {
        c.doLayout();
        for (Component x : c.getComponents()) if (x instanceof Container y) disponi(y);
    }

    private static void visita(Container c, List<Component> l) {
        for (Component x : c.getComponents()) {
            if (!x.isVisible()) continue;
            l.add(x);
            if (x instanceof Container y && !(x instanceof JTable)) visita(y, l);
        }
    }

    private String testi() {
        List<Component> l = new ArrayList<>();
        visita(p, l);
        return l.stream().map(x -> x instanceof JLabel e ? e.getText() : x instanceof JTextComponent t ? t.getText() : x instanceof AbstractButton b ? b.getText() : "").collect(Collectors.joining("\n"));
    }

    private AbstractButton pulsante(String testo) {
        List<Component> l = new ArrayList<>();
        visita(p, l);
        return l.stream().filter(x -> x instanceof AbstractButton b && testo.equals(b.getText())).map(x -> (AbstractButton) x).reduce((a, b) -> b).orElse(null);
    }

    private void suEdt(Runnable r) throws Exception {
        SwingUtilities.invokeAndWait(r);
    }

    private void aspettaContenuto() throws Exception {
        for (int i = 0; i < 200; i++) {
            boolean[] pronto = new boolean[1];
            suEdt(() -> pronto[0] = p.LAnteprima() != null);
            if (pronto[0]) return;
            Thread.sleep(20);
        }
        fail("il contenuto non è arrivato");
    }

    @Test
    void pannello_filtriECarte() throws Exception {
        int csv = doc("binance.csv", "CSV", "Binance CSV.json", "2026-08-15T10:00"), carta = doc("carta.csv", "CSV", "MiniPay carta", "2026-08-16T10:00"), vuoto = doc("DeFi_1.ndjson", "NDJSON", "DeFi", "2026-11-13T18:22");
        mov("2025-01-10 10:00", "Binance", csv + "|" + carta, "A");
        mov("2021-01-10 10:00", "Binance", "", "A");
        pannello();
        suEdt(() -> {
            assertEquals(List.of(3, 3), List.of(p.Elenco().getRowCount(), p.IlQuadro().documenti().size()));
            assertEquals(6, p.Carte().size());
            assertTrue(testi().contains("Tutti (3)") && testi().contains("Con movimenti (1)") && testi().contains("Solo collegati (1)") && testi().contains("Senza movimenti (1)"), testi());
            p.ScegliFiltro(GUI_GestioneDocumentale_Pannello.SENZA_MOVIMENTI);
            assertEquals(1, p.Elenco().getRowCount());
            assertEquals(vuoto, p.Elenco().getModel().getValueAt(0, 8));
            p.Carte().get(1).doClick(0);
            assertEquals(0, p.Elenco().getRowCount(), "fra i file caricati nessuno è senza movimenti");
            assertTrue(testi().contains("Con Tutti si vedono gli altri."), testi());
            p.ScegliFiltro(GUI_GestioneDocumentale_Pannello.TUTTI);
            assertEquals(2, p.Elenco().getRowCount());
            p.Cerca("carta");
            assertEquals(1, p.Elenco().getRowCount());
            assertTrue(testi().contains("È collegato a un movimento"), testi());
            p.Cerca("");
            p.Carte().get(5).doClick(0);
            assertEquals(1, p.TabellaSenza().getRowCount());
            assertTrue(testi().contains("I movimenti ci sono tutti") && !testi().contains("Senza movimenti (1)"), testi());
            pulsante("Vedi i movimenti").doClick(0);
            pulsante("Raccorda un estratto").doClick(0);
        });
        assertEquals(List.of("movimenti SENZA Binance 2021-01-10 2021-01-10", "raccorda Binance"), chiesto);
    }

    @Test
    void pannello_azioniESelezioneCheResta() throws Exception {
        int csv = doc("binance.csv", "CSV", "Binance CSV.json", "2026-08-15T10:00"), f24 = doc("f24.pdf", "QUIETANZA", "Versamenti F24", "2026-12-18T19:00"), vuoto = doc("DeFi_1.ndjson", "NDJSON", "DeFi", "2026-11-13T18:22"),
                g = doc("e.pdf", "GIUSTIFICATIVO", "Giustificativi di spesa", "2026-12-16T21:00");
        VersamentiF24.Aggiungi("1727", 2025, LocalDate.of(2026, 6, 30), BigDecimal.TEN, "", f24);
        mov("2025-01-10 10:00", "Binance", "" + csv, "A");
        mov("2025-03-10 10:00", "Binance", "" + csv, "A");
        pannello();
        suEdt(() -> {
            p.ScegliDocumenti(csv);
            assertTrue(testi().contains("Spariscono anche i suoi 2 movimenti") && testi().contains("File caricato con la configurazione Binance CSV."), testi());
            pulsante("Vedi i movimenti").doClick(0);
            p.TabellaWallet().setRowSelectionInterval(0, 0);
            p.TabellaWallet().dispatchEvent(new MouseEvent(p.TabellaWallet(), MouseEvent.MOUSE_CLICKED, 0, 0, 5, 5, 2, false, MouseEvent.BUTTON1));
            p.ScegliDocumenti(f24);
            pulsante("Vai a Versamenti").doClick(0);
            p.ScegliDocumenti(g);
            pulsante("Vai a Giustificativi acquisti").doClick(0);
            p.ScegliDocumenti(f24, vuoto);
            assertTrue(testi().contains("2 documenti scelti") && testi().contains("Il versamento F24 resta senza quietanza"), testi());
            assertTrue(pulsante("Elimina i 2").isEnabled() && pulsante("Esporta i 2").isEnabled());
            p.Ricarica();
            assertEquals(2, p.Elenco().getSelectedRowCount(), "la scelta si ritrova dagli id");
            p.ScegliDocumenti(f24, csv);
            assertFalse(pulsante("Elimina i 2").isEnabled(), "un documento con movimenti si elimina da solo");
            assertTrue(testi().contains("Insieme non si possono eliminare"), testi());
        });
        assertEquals(List.of("movimenti " + csv + " null 2025-01-10 2025-03-10", "movimenti " + csv + " Binance 2025-01-10 2025-03-10", "versamenti", "giustificativi"), chiesto);
    }

    @Test
    void pannello_ilContenutoSiVedeComeNelFile() throws Exception {
        int csv = doc("a.csv", "CSV", "Prova", "2026-08-15T10:00", "Data,Nota\n2025-01-02 10:00:00,<html><b>x</b>\n"), pdf = doc("e.pdf", "GIUSTIFICATIVO", "Giustificativi di spesa", "2026-08-14T10:00");
        pannello();
        aspettaContenuto();
        suEdt(() -> {
            JTable t = p.Contenuto();
            assertEquals("Nota", t.getColumnName(1));
            JLabel data = (JLabel) t.prepareRenderer(t.getCellRenderer(0, 0), 0, 0);
            assertEquals("2025-01-02 10:00:00", data.getText(), "qui la data non si riscrive in italiano");
            JLabel nota = (JLabel) t.prepareRenderer(t.getCellRenderer(0, 1), 0, 1);
            assertNull(nota.getClientProperty(javax.swing.plaf.basic.BasicHTML.propertyKey), "una cella del file non è mai HTML");
            assertTrue(testi().contains("Una riga"), testi());
            assertEquals(csv, p.Elenco().getModel().getValueAt(0, 8));
            p.ScegliDocumenti(pdf);
        });
        aspettaContenuto();
        suEdt(() -> assertTrue(testi().contains("L'anteprima non c'è per questo tipo di file."), testi()));
    }

    @Test
    void pannello_vuotoETestiSenzaPuntoEVirgola() throws Exception {
        pannello();
        suEdt(() -> assertTrue(testi().contains("Nessun documento"), testi()));
        int okx = doc("OKX_1.ndjson", "NDJSON", "OKX", "2026-10-25T08:10");
        mov("2021-01-10 10:00", "Binance", "", "A");
        suEdt(() -> {
            p.Ricarica();
            assertEquals(1, p.Elenco().getRowCount());
            String t = testi();
            p.Carte().get(5).doClick(0);
            assertFalse((t + testi()).contains(";"), t);
            assertEquals(okx, p.IlQuadro().documenti().get(0).Id());
        });
    }
}
