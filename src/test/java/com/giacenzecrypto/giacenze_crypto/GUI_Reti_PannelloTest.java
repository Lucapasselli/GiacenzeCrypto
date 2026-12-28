package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.GUI_Reti_Pannello.Carta;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Esito;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Servizio;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Stato;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import javax.swing.AbstractButton;
import javax.swing.JRadioButton;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** La pagina <i>Reti e chiavi</i> ({@link GUI_Reti_Pannello}): che cosa si salva e che cosa no (B70, B73). Nessuna prova esce in rete, chiavi inventate. */
class GUI_Reti_PannelloTest {

    @TempDir
    static Path tempDir;
    private TreeMap<String, String[]> mappa;
    private GUI_Reti_Pannello p;
    private final AtomicReference<Esito> esito = new AtomicReference<>();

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
        for (Servizio s : Servizio.values()) DatabaseH2.Opzioni_Scrivi(s.opzione, "");
        DatabaseH2.ProviderDefi_CancellaTutti();
        DatabaseH2.Opzioni_Scrivi(Importazioni.OPZIONE_PROVIDER_SCELTI, "");
        for (String rete : List.of("ETH", "SOL")) Principale.MappaCryptoWallet.put(rete, Principale_RetiVistaTest.mov(Principale_RetiVistaTest.W + rete + ")"));
        p = sullEdt(() -> {
            GUI_Reti_Pannello x = new GUI_Reti_Pannello(() -> { }, (s, k) -> esito.get());
            x.Aggiorna();
            return x;
        });
    }

    @AfterEach
    void rimette() {
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.putAll(mappa);
    }

    private static <T> T sullEdt(Callable<T> c) throws Exception {
        AtomicReference<T> r = new AtomicReference<>();
        AtomicReference<Throwable> e = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                r.set(c.call());
            } catch (Throwable t) {
                e.set(t);
            }
        });
        if (e.get() != null) throw new AssertionError(e.get());
        return r.get();
    }

    private String destra() throws Exception {
        return sullEdt(() -> Principale_EsportazioniVistaTest.trova(p.Destra_(), JTextArea.class).stream().map(JTextArea::getText).collect(Collectors.joining("\n")));
    }

    private void premi(String testo) throws Exception {
        sullEdt(() -> {
            Principale_EsportazioniVistaTest.trova(p, AbstractButton.class).stream().filter(b -> testo.equals(b.getText())).findFirst().orElseThrow(() -> new AssertionError("manca " + testo)).doClick(0);
            return null;
        });
    }

    private void apri(Carta c, int tabella, String riga) throws Exception {
        sullEdt(() -> {
            p.Vai(c);
            JTable t = p.Tabelle_().get(tabella);
            for (int i = 0; i < t.getRowCount(); i++) if (riga.equals(t.getValueAt(i, 0))) t.setRowSelectionInterval(i, i);
            return null;
        });
    }

    /** Scrive una chiave, la prova e aspetta la risposta. */
    private void prova(String chiave, Stato stato) throws Exception {
        esito.set(new Esito(stato, stato == Stato.VALIDA ? "" : "Helius dice di no."));
        sullEdt(() -> {
            p.Campo_().setText(chiave);
            p.Salva_().doClick(0);
            return null;
        });
        for (int i = 0; i < 200 && !sullEdt(() -> p.Campo_().isEnabled()); i++) Thread.sleep(20);
        sullEdt(() -> null);
    }

    @Test
    void unaChiaveRifiutataNonPrendeIlPostoDiQuellaCheCE() throws Exception {
        apri(Carta.CHIAVI, 1, "Helius");
        prova("buona", Stato.VALIDA);
        assertEquals("buona", Servizio.HELIUS.Chiave());
        prova("sbagliata", Stato.RIFIUTATA);
        assertEquals("buona", Servizio.HELIUS.Chiave(), "B73");
        assertTrue(destra().contains("Helius dice di no.\nResta quella di prima."), destra());
        assertEquals("sbagliata", sullEdt(() -> new String(p.Campo_().getPassword())), "per correggerla");
    }

    @Test
    void senzaReteLaChiaveSiSalvaLoStesso() throws Exception {
        apri(Carta.CHIAVI, 1, "Helius");
        prova("  nuova ", Stato.NON_PROVATA);
        assertEquals("nuova", Servizio.HELIUS.Chiave(), "B73");
        assertTrue(p.Striscia_().isVisible() && p.Striscia_().Testo().contains("salvata, ma non provata"), p.Striscia_().Testo());
        premi("Rimetti com'era");
        assertEquals("", Servizio.HELIUS.Chiave());
        assertFalse(p.Striscia_().isVisible());
    }

    @Test
    void unaChiaveSpostataNelCampoGiustoSiPuoSalvare() throws Exception {
        apri(Carta.CHIAVI, 1, "Helius");
        prova("finita-qui-per-sbaglio", Stato.VALIDA);
        premi("Togli");
        assertEquals("", Servizio.HELIUS.Chiave());
        apri(Carta.CHIAVI, 1, "Etherscan");
        sullEdt(() -> {
            p.Campo_().setText("finita-qui-per-sbaglio");
            return null;
        });
        assertTrue(p.Salva_().isEnabled(), "B73: prima il testo dei campi attaccati era lo stesso, e Salva restava spento");
        prova("finita-qui-per-sbaglio", Stato.VALIDA);
        assertEquals("finita-qui-per-sbaglio", Servizio.ETHERSCAN.Chiave());
    }

    @Test
    void aggiungereUnaChiaveNonFissaNessunServizio() throws Exception {
        apri(Carta.CHIAVI, 1, "Etherscan");
        prova("buona", Stato.VALIDA);
        assertTrue(DatabaseH2.ProviderDefi_LeggiTutti().isEmpty(), "B70");
        apri(Carta.TUE, 0, "Ethereum");
        assertTrue(destra().contains("C'è la chiave Etherscan"), destra());
        sullEdt(() -> {
            Principale_EsportazioniVistaTest.trova(p.Destra_(), JRadioButton.class).stream().filter(b -> "Sempre i nodi pubblici".equals(b.getAccessibleContext().getAccessibleName())).findFirst().orElseThrow().doClick(0);
            return null;
        });
        assertEquals(NodoPubblicoDefi.PROVIDER, Importazioni.DeFi_ProviderScelto("ETH"));
        assertTrue(p.Striscia_().Testo().contains("Ethereum si legge dai nodi pubblici"));
        premi("Rimetti com'era");
        assertEquals("ETHERSCAN", Importazioni.DeFi_ProviderEffettivo("ETH"));
        assertTrue(DatabaseH2.ProviderDefi_LeggiTutti().isEmpty());
    }

    @Test
    void daSistemareDiceSoloLeRetiDellUtente() throws Exception {
        apri(Carta.FERME, 0, "Solana");
        assertEquals(1, p.Tabelle_().get(0).getRowCount());
        assertTrue(destra().contains("la chiave Helius manca"), destra());
        apri(Carta.CHIAVI, 1, "Helius");
        prova("buona", Stato.VALIDA);
        apri(Carta.FERME, 0, "");
        assertEquals(0, p.Tabelle_().get(0).getRowCount());
    }

    @Test
    void ilRisultatoDiUnaProvaNonFinisceSottoUnAltraChiave() throws Exception {
        apri(Carta.CHIAVI, 1, "Helius");
        esito.set(new Esito(Stato.RIFIUTATA, "Helius dice di no."));
        sullEdt(() -> {
            p.Campo_().setText("sbagliata");
            p.Salva_().doClick(0);
            //l'utente cambia riga prima che arrivi la risposta
            JTable t = p.Tabelle_().get(1);
            for (int i = 0; i < t.getRowCount(); i++) if ("Etherscan".equals(t.getValueAt(i, 0))) t.setRowSelectionInterval(i, i);
            return null;
        });
        for (int i = 0; i < 200 && !sullEdt(() -> p.Campo_().isEnabled()); i++) Thread.sleep(20);
        assertFalse(destra().contains("Helius dice di no."), destra());
        assertEquals("", Servizio.HELIUS.Chiave());
        assertEquals("", Servizio.ETHERSCAN.Chiave());
    }

    @Test
    void nessunaChiaveNelleTabelle() throws Exception {
        apri(Carta.CHIAVI, 1, "Helius");
        prova("segreta-inventata", Stato.VALIDA);
        for (JTable t : p.Tabelle_()) for (int r = 0; r < t.getModel().getRowCount(); r++) for (int c = 0; c < t.getModel().getColumnCount(); c++) assertFalse(String.valueOf(t.getModel().getValueAt(r, c)).contains("segreta"));
        assertFalse(destra().contains("segreta"));
    }

    @Test
    void vaiATrovaChiaviEReti() throws Exception {
        List<Principale_Menu.Opzione> l = p.Opzioni(Principale_Menu.Voce.RETI);
        assertTrue(Principale_Menu.Cerca("chiave helius", l).stream().limit(2).anyMatch(r -> r.titolo().equals("Chiave Helius")));
        for (Principale_Menu.Opzione o : l) sullEdt(() -> {
            ((Runnable) o.componente()).run();
            return null;
        });
    }
}
