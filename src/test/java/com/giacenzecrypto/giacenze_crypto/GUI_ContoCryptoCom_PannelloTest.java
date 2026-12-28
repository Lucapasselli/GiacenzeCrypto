package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Quale;
import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Riga;
import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Tipo;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Le pagine <i>Carta Crypto.com</i> e <i>Fiat Wallet Crypto.com</i> ({@link GUI_ContoCryptoCom_Pannello}): filtri, viste, avvisi. Dati inventati. */
class GUI_ContoCryptoCom_PannelloTest {

    @TempDir
    static Path cartella;

    private Principale_Periodo periodo = Principale_Periodo.Anno(2025);
    private GUI_ContoCryptoCom_Pannello p;
    private final List<String> chieste = new ArrayList<>();
    private final ContoCryptoCom carta = new ContoCryptoCom(Quale.CARTA), fiat = new ContoCryptoCom(Quale.FIAT);

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(cartella + "/");
        VarCondivise.CDC_FiatWallet_MappaTipiMovimenti.clear();
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiude() throws Exception {
        VarCondivise.CDC_FiatWallet_MappaTipiMovimenti.clear();
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @AfterEach
    void rilascia() {
        for (JTable t : trova(p, JTable.class)) Tabelle.Tabelle_Rilascia(t);
    }

    private void apri(Quale quale) throws Exception {
        Files.write(Path.of(VarStatiche.getFile_CDCCardWallet()), List.of("2024-06-01 08:00:00,EUR Deposit,EUR,500,,,EUR,500,540,,", "2025-02-01 08:00:00,EUR Deposit,EUR,100,,,EUR,100,108,,",
                "2025-02-03 08:00:00,Bottega Uno,EUR,-30,,,EUR,-30,-33,,", "2025-03-03 08:00:00,Bottega Uno,EUR,-20,,,EUR,-20,-22,,", "2025-03-04 08:00:00,Refund: Bottega Uno,EUR,5,,,EUR,5,6,,", "2025-04-04 08:00:00,Bottega Due,EUR,-7.5,,,EUR,-7.5,-8,,"));
        Files.write(Path.of(VarStatiche.getFile_CDCFiatWallet()), List.of("2025-01-31 09:00:00,EUR Deposit (via SEPA),EUR,100,EUR,100,EUR,100,108,viban_deposit,", "2025-02-01 07:59:00,Top Up Card,EUR,100,EUR,100,EUR,100,108,viban_card_top_up,",
                "2024-02-01 07:59:00,Bonus,EUR,9,EUR,9,EUR,9,10,viban_bonus,"));
        carta.Rileggi();
        fiat.Rileggi();
        boolean c = quale == Quale.CARTA;
        p = new GUI_ContoCryptoCom_Pannello(c ? carta : fiat, c ? fiat : carta, new GUI_ContoCryptoCom_Pannello.Azioni() {
            @Override
            public Principale_Periodo Periodo() {
                return periodo;
            }

            @Override
            public void Periodo(Principale_Periodo nuovo) {
                periodo = nuovo;
            }

            @Override
            public JComponent ComandoPeriodo(Supplier<java.util.Collection<String>> date) {
                return new JPanel();
            }

            @Override
            public void ContoCambiato() {
                chieste.add("conto");
            }

            @Override
            public void TipiCambiati() {
                chieste.add("tipi");
            }

            @Override
            public void Vedi(Quale q, Riga riga) {
                chieste.add(q + " " + riga.istante());
            }

            @Override
            public void Apri(Principale_Menu.Voce pagina) {
                chieste.add(pagina.name());
            }

            @Override
            public void Menu(JTable tabella, MouseEvent evento) {
            }
        });
        p.setSize(1400, 900);
        //fuori da una finestra Ricarica aspetta di essere visibile: Mostra riempie subito
        p.Mostra((c ? carta : fiat).Righe().get((c ? carta : fiat).Righe().size() - 1));
    }

    private static <T extends Component> List<T> trova(Container k, Class<T> tipo) {
        List<T> l = new ArrayList<>();
        for (Component x : k.getComponents()) {
            if (tipo.isInstance(x)) l.add(tipo.cast(x));
            if (x instanceof Container y) l.addAll(trova(y, tipo));
        }
        return l;
    }

    private String testi() {
        StringBuilder s = new StringBuilder();
        for (JLabel l : trova(p, JLabel.class)) s.append(l.getText()).append('\n');
        for (JTextComponent t : trova(p, JTextComponent.class)) s.append(t.getText()).append('\n');
        return s.toString();
    }

    private void premi(String testoONome) {
        trova(p, AbstractButton.class).stream().filter(b -> testoONome.equals(b.getText()) || testoONome.equals(b.getName())).findFirst().orElseThrow(() -> new AssertionError("manca " + testoONome)).doClick(0);
    }

    @Test
    void ilRiquadroFiltraEIlSecondoClicRimetteTutto() throws Exception {
        apri(Quale.CARTA);
        assertEquals(5, p.Movimenti().getRowCount());
        String t = testi();
        assertTrue(t.contains("500,00 €") && t.contains("547,50 €"), t);
        premi("SPESE");
        assertEquals(3, p.Movimenti().getRowCount());
        assertTrue(testi().contains("3 movimenti, in tutto -57,50 €"), testi());
        assertTrue(testi().contains("547,50 €"), "un filtro non cambia i saldi");
        premi("SPESE");
        assertEquals(5, p.Movimenti().getRowCount());
    }

    @Test
    void perEsercenteIlRimborsoStaConLaSpesa() throws Exception {
        apri(Quale.CARTA);
        premi("Per esercente");
        JTable g = p.Gruppi();
        assertEquals(2, g.getRowCount());
        assertEquals("Bottega Uno", g.getModel().getValueAt(0, 0));
        assertEquals("-45", g.getModel().getValueAt(0, 3).toString());
        assertEquals(3, p.Movimenti().getRowCount(), "sotto ci sono i suoi movimenti, rimborso compreso");
        g.setRowSelectionInterval(1, 1);
        assertEquals(1, p.Movimenti().getRowCount());
        premi("Per mese");
        assertEquals(4, p.Gruppi().getRowCount(), "da gennaio ad aprile, anche il mese vuoto");
    }

    @Test
    void laRicaricaPortaAllAltroConto() throws Exception {
        apri(Quale.CARTA);
        p.Mostra(carta.Righe().get(1));
        assertTrue(testi().contains("Arriva dal Fiat Wallet"), testi());
        premi("Vedi nel Fiat Wallet");
        assertEquals(List.of("FIAT 2025-02-01 07:59:00"), chieste);
        p.Mostra(carta.Righe().get(0));
        assertTrue(testi().contains("Nel Fiat Wallet non c'è"), testi());
        assertEquals(Principale_Periodo.Anno(2024), periodo, "una riga fuori dal periodo si porta dietro il suo anno");
    }

    @Test
    void unMovimentoSconosciutoSiDiceESiRitrova() throws Exception {
        apri(Quale.FIAT);
        assertTrue(p.Avviso(Tipo.SCONOSCIUTO).startsWith("1 movimento che il programma non conosce"), p.Avviso(Tipo.SCONOSCIUTO));
        assertEquals("", p.Avviso(Tipo.SENZA_EURO));
        premi("Mostrali");
        assertEquals(Principale_Periodo.Anno(2024), periodo);
        assertTrue(testi().contains("Entra nel conto o esce?") && testi().contains("9,00 €"), testi());
        premi("Entra");
        assertEquals(List.of("tipi"), chieste);
        assertTrue(CDC_FiatECardWallet.TipoSceltoDallUtente("viban_bonus"));
        CDC_FiatECardWallet.SalvaTipoMovimento("viban_bonus", null);
    }

    @Test
    void ilModoDellaMediaSiSalva() throws Exception {
        apri(Quale.CARTA);
        premi("Il più alto del giorno");
        assertTrue(carta.massimoDelGiorno);
        assertEquals(List.of("conto"), chieste);
        premi("Il più alto del giorno");
        assertEquals(1, chieste.size(), "lo stesso pulsante non cambia niente");
    }

    @Test
    void iPulsantiHannoLIconaENienteTreplicePuntino() throws Exception {
        apri(Quale.FIAT);
        for (JButton b : trova(p, JButton.class)) {
            if (b.getText() == null || b.getText().isBlank()) continue;
            assertFalse(b.getText().endsWith("..."), b.getText());
            assertTrue(b.getIcon() != null, b.getText());
        }
    }
}
