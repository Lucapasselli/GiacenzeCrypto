package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_OpzioniVista.*;
import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Le pagine {@link GUI_Opzioni_Pannello} e {@link GUI_Emoney_Pannello} senza la finestra: mostrano quello che dice il database, una scelta passa dalle azioni e si può
 * rimettere com'era. Database temporaneo, nessun movimento.
 */
class GUI_Opzioni_PannelloTest {

    @TempDir
    static Path tempDir;
    @TempDir
    Path radice;
    private Map<String, String[]> prima;
    private final List<String> chiamate = new ArrayList<>();

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void vuoto() throws Exception {
        Dichiarazioni.RadiceDiProva = radice.toFile();
        prima = new TreeMap<>(Principale.MappaCryptoWallet);
        Principale.MappaCryptoWallet.clear();
        Principale.Mappa_EMoney.clear();
        Principale.Mappa_EMoney_CaseSensitive.clear();
        try (Statement st = DatabaseH2.connectionPersonale.createStatement()) {
            st.execute("DELETE FROM OPZIONI");
            st.execute("DELETE FROM EMONEY");
        }
        DatabaseH2.Pers_Opzioni_InvalidaCache();
        DatabaseH2.Pers_Opzioni_Scrivi(SCAMBI_2022, "SI");
    }

    @AfterEach
    void rimette() {
        Dichiarazioni.RadiceDiProva = null;
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.putAll(prima);
        Principale.Mappa_EMoney.clear();
        Principale.Mappa_EMoney_CaseSensitive.clear();
    }

    private GUI_Opzioni_Pannello pagina(Pagina p) {
        GUI_Opzioni_Pannello g = new GUI_Opzioni_Pannello(p, new GUI_Opzioni_Pannello.Azioni() {
            @Override
            public void Scegli(String id, String valore) {
                chiamate.add(id + "=" + valore);
                if (id.equals(TRASFERIMENTI)) {
                    DatabaseH2.Pers_Opzioni_Scrivi("RW_ChiudiRWsuTrasferimento", valore.equals(CHIUDE) ? "SI" : "NO");
                    DatabaseH2.Pers_Opzioni_Scrivi("RW_InizioSuWOriginale", valore.equals(ORIGINE) ? "SI" : "NO");
                } else Database(id, valore).forEach(DatabaseH2::Pers_Opzioni_Scrivi);
            }

            @Override
            public void AnnoCashback(int anno) {
            }

            @Override
            public void Soglia(String opzione, String testo) {
                chiamate.add(opzione + ":" + testo);
                if (testo.matches("\\d+")) DatabaseH2.Pers_Opzioni_Scrivi(opzione, testo);
            }

            @Override
            public void Apri(Principale_Menu.Voce pagina) {
            }

            @Override
            public void Guida() {
            }

            @Override
            public List<String> AnniRw() {
                return List.of("2024", "2025");
            }

            @Override
            public List<Principale_ConfrontoRw.Modo> ConfrontaModi(String anno) {
                chiamate.add("confronta " + anno);
                return List.of();
            }
        });
        g.Aggiorna();
        return g;
    }

    private static void visita(Component c, java.util.function.Consumer<Component> che) {
        che.accept(c);
        if (c instanceof Container k) for (Component x : k.getComponents()) visita(x, che);
    }

    private static AbstractButton comando(Component c, String nome) {
        AbstractButton[] b = new AbstractButton[1];
        visita(c, x -> {
            if (x instanceof AbstractButton a && nome.equals(a.getName())) b[0] = a;
        });
        return b[0];
    }

    private static String testo(Component c) {
        StringBuilder s = new StringBuilder();
        visita(c, x -> {
            if (!x.isVisible()) return;
            if (x instanceof JLabel l) s.append(l.getText()).append('\n');
            else if (x instanceof JTextComponent t) s.append(t.getText()).append('\n');
            else if (x instanceof AbstractButton b) s.append(b.getText()).append('\n');
        });
        return s.toString();
    }

    @Test
    void laPaginaDiceQuelloCheEScrittoNelDatabase() {
        DatabaseH2.Pers_Opzioni_Scrivi(PER_GRUPPO, "SI");
        GUI_Opzioni_Pannello g = pagina(Pagina.CALCOLO);
        assertTrue(comando(g, "opzione." + PER_GRUPPO).isSelected());
        assertTrue(comando(g, "opzione." + SCAMBI_2022).isSelected());
        assertFalse(comando(g, "opzione." + SCAMBI).isSelected());
        assertTrue(testo(g).contains("Tutte (14)") && testo(g).contains("Cambiate da te (1)"), testo(g));
        //cambiata da un'altra parte: riaprendo la pagina si vede
        DatabaseH2.Pers_Opzioni_Scrivi(PER_GRUPPO, "NO");
        g.Aggiorna();
        assertFalse(comando(g, "opzione." + PER_GRUPPO).isSelected());
        assertTrue(chiamate.isEmpty(), "guardare non cambia niente");
        //B24
        GUI_Opzioni_Pannello r = pagina(Pagina.RW);
        assertTrue(comando(r, "opzione." + TRASFERIMENTI + "." + NON_CONTA).isSelected());
        assertFalse(comando(r, "opzione." + TRASFERIMENTI + "." + CHIUDE).isSelected());
    }

    @Test
    void unaSceltaSiApplicaESiRimette() {
        GUI_Opzioni_Pannello g = pagina(Pagina.RW);
        comando(g, "opzione." + TRASFERIMENTI + "." + CHIUDE).doClick(0);
        assertEquals(List.of(TRASFERIMENTI + "=" + CHIUDE), chiamate);
        assertTrue(testo(g).contains("Hai scelto «Chiude il rigo e ne apre uno nel wallet di arrivo»"), testo(g));
        assertTrue(comando(g, "opzione." + TRASFERIMENTI + "." + CHIUDE).isSelected());
        AbstractButton[] rimetti = new AbstractButton[1];
        visita(g, x -> {
            if (rimetti[0] == null && x instanceof AbstractButton b && "Rimetti com'era".equals(b.getText())) rimetti[0] = b;
        });
        rimetti[0].doClick(0);
        assertEquals(TRASFERIMENTI + "=" + NON_CONTA, chiamate.get(1));
        assertFalse(testo(g).contains("Hai scelto"), testo(g));
        //premere quella già scelta non rifà i calcoli
        comando(g, "opzione." + MODO_RW + ".C").doClick(0);
        assertEquals(2, chiamate.size());
        comando(g, "opzioni.confronta").doClick(0);
        assertEquals("confronta 2025", chiamate.get(2), "si parte dall'ultimo anno");
    }

    @Test
    void laLiquiditaELaSoglia() {
        GUI_Opzioni_Pannello g = pagina(Pagina.RW);
        String apporti = Calcoli_RW_Fiat.OPZIONE_SPEZZA_SU_APPORTI;
        assertNull(comando(g, "opzione." + apporti));
        comando(g, "opzione." + FIAT).doClick(0);
        comando(g, "opzione." + apporti).doClick(0);
        JTextField[] t = new JTextField[1];
        visita(g, x -> {
            if (x instanceof JTextField f && ("soglia." + apporti).equals(f.getName())) t[0] = f;
        });
        assertEquals("500", t[0].getText());
        t[0].setText("900");
        t[0].postActionEvent();
        assertEquals("900", DatabaseH2.Pers_Opzioni_Leggi(Calcoli_RW_Fiat.OPZIONE_SOGLIA_APPORTI));
        t[0].setText("zero");
        t[0].postActionEvent();
        assertEquals("900", t[0].getText(), "un valore rifiutato torna quello salvato");
        int n = chiamate.size();
        t[0].postActionEvent();
        assertEquals(n, chiamate.size(), "senza modifiche non si salva");
        comando(g, "opzione." + FIAT).doClick(0);
        assertNull(comando(g, "opzione." + apporti), "spenta la liquidità le sue voci spariscono");
    }

    @Test
    void iPremi() {
        GUI_Opzioni_Pannello g = pagina(Pagina.PREMI);
        comando(g, "opzione." + CASHBACK + "." + EURO).doClick(0);
        assertEquals(EURO, Valore(CASHBACK));
        comando(g, "opzione." + CASHBACK + "." + ZERO).doClick(0);
        assertEquals("NO", DatabaseH2.Pers_Opzioni_Leggi("CashBackComeFIAT"));
        assertEquals("NO", DatabaseH2.Pers_Opzioni_Leggi(CASHBACK));
        assertNull(comando(g, "opzione.PDD_Staking." + EURO), "come euro c'è solo per il cashback");
    }

    @Test
    void vaiATrovaLeVociELeApre() {
        GUI_Opzioni_Pannello g = pagina(Pagina.CALCOLO);
        List<Principale_Menu.Opzione> l = g.Opzioni(Principale_Menu.Voce.OPZIONI_CALCOLO);
        assertEquals(14, l.size());
        List<Principale_Menu.Risultato> r = Principale_Menu.Cerca("ricalcolo incrementale", l);
        assertEquals("Ricalcola solo da dove è cambiato", r.get(0).titolo(), "si trova con il nome di prima");
        ((Runnable) r.get(0).opzione().componente()).run();
        assertTrue(testo(g).contains("spegnerla serve a controllare un numero"), "la voce è quella mostrata a destra");
        List<Principale_Menu.Opzione> rw = pagina(Pagina.RW).Opzioni(Principale_Menu.Voce.OPZIONI_RW);
        assertTrue(rw.stream().anyMatch(o -> o.testo().startsWith("D. A ogni operazione")), "ogni modo si trova per conto suo");
        assertTrue(rw.stream().noneMatch(o -> o.testo().contains("deposito grande")), "le voci nascoste no");
    }

    @Test
    void gliEMoneyToken() {
        DatabaseH2.Pers_Emoney_Scrivi("USDC", "2024-07-01");
        int[] ricalcoli = new int[1];
        GUI_Emoney_Pannello g = new GUI_Emoney_Pannello(new GUI_Emoney_Pannello.Azioni() {
            @Override
            public void Applica(Map<String, String> scrivi, Collection<String> togli) {
                ricalcoli[0]++;
                togli.forEach(DatabaseH2::Pers_Emoney_Cancella);
                scrivi.forEach((t, v) -> DatabaseH2.Pers_Emoney_Scrivi(t, Principale_EmoneyVista.Data(v), v.substring(v.indexOf('|') + 1)));
            }

            @Override
            public String ChiediNome() {
                return " PROVA ";
            }

            @Override
            public boolean ConfermaTogli(String token) {
                return token.equals("PROVA");
            }

            @Override
            public void Menu(JTable tabella, MouseEvent e) {
            }

            @Override
            public void Apri(Principale_Menu.Voce pagina) {
            }

            @Override
            public void Guida() {
            }
        });
        g.Aggiorna();
        assertTrue(testo(g).contains("1 token in tabella"));
        comando(g, "emoney.insieme.0").doClick(0);
        assertEquals(1, ricalcoli[0], "molti token, un ricalcolo solo");
        assertEquals("2024-07-01", Principale.Mappa_EMoney.get("USDC"), "la data di chi c'era resta la sua");
        assertTrue(Principale.Mappa_EMoney.size() > 5);
        comando(g, "emoney.togli").doClick(0);
        assertEquals(1, ricalcoli[0], "senza conferma non si toglie");
        comando(g, "emoney.aggiungi").doClick(0);
        assertEquals(Principale_EmoneyVista.DA_SEMPRE, Principale.Mappa_EMoney.get("PROVA"));
        comando(g, "emoney.esatte").doClick(0);
        assertEquals("SI", Principale.Mappa_EMoney_CaseSensitive.get("PROVA"));
        comando(g, "emoney.togli").doClick(0);
        assertFalse(Principale.Mappa_EMoney.containsKey("PROVA"));
        assertTrue(testo(g).contains("Hai tolto PROVA dalla tabella"), testo(g));
    }
}
