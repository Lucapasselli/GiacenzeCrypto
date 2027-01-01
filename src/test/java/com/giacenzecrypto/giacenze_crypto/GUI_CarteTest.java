package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_CarteVistaTest.*;
import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_Carte.Tipo;
import com.giacenzecrypto.giacenze_crypto.Principale_Carte.Voce;
import com.giacenzecrypto.giacenze_crypto.Principale_CarteVista.Archivio;
import java.awt.Component;
import java.awt.Container;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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

/** La pagina <i>Tutte le carte</i> ({@link GUI_Carte}): riquadri, viste, ricerca, classificazione con un clic e scelte che restano. Righe inventate. */
class GUI_CarteTest {

    @TempDir
    static Path tempDir;

    private final List<String> chiesto = new ArrayList<>();
    private GUI_Carte p;

    @BeforeAll
    static void apre() throws Exception {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void pagina() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            p = new GUI_Carte(new GUI_Carte.Azioni() {
                @Override
                public void Rileggi() {
                    chiesto.add("rileggi");
                }

                @Override
                public void ApriMovimento(String id) {
                    chiesto.add("apri " + id);
                }

                @Override
                public void ScriviPrezzo(String id) {
                    chiesto.add("prezzo " + id);
                }

                @Override
                public void CaricaFile(String fornitore) {
                    chiesto.add("carica " + fornitore);
                }

                @Override
                public void Portafogli() {
                    chiesto.add("portafogli");
                }
            });
            p.setSize(1400, 900);
        });
    }

    @AfterEach
    void pulisce() {
        for (String k : Principale_CarteCategorie.LeggiScelte().keySet()) Principale_CarteCategorie.SalvaScelta(k, null);
        Principale.MappaCryptoWallet.remove("ID2");
        Principale.MappaCryptoWallet.keySet().removeIf(k -> k.contains("_X_1_"));
    }

    private static List<Voce> righe() {
        return List.of(s("2025-03-05", "Supermarket Rossi", "-40"), s("2026-01-05", "Supermarket Rossi", "-10"), s("2026-02-05", "Bottega", "-30"), s("2026-02-06", "Bottega", "-20"), s("2026-03-01", "Pizzeria Luna", "-25"),
                v("Crypto.com", "2026-03-02 09:00:00", Tipo.RICARICA, "EUR Deposit", "500"), c("OKX", "2026-03-06", "ID1", "", "-7", false), c("OKX", "2026-03-07", "ID2", "", "0", true));
    }

    private void imposta(List<Voce> l) {
        p.Imposta(new Archivio(l, Map.of(), REGOLE, Principale_CarteCategorie.LeggiScelte()), null);
    }

    private static <T> List<T> trova(Container c, Class<T> tipo) {
        List<T> l = new ArrayList<>();
        for (Component x : c.getComponents()) {
            if (tipo.isInstance(x)) l.add(tipo.cast(x));
            if (x instanceof Container k) l.addAll(trova(k, tipo));
        }
        return l;
    }

    /** I testi delle parti che si vedono: una scheda di un {@code CardLayout} spenta non conta. */
    private String testi() {
        StringBuilder s = new StringBuilder();
        for (Component c : trova(p, Component.class)) {
            boolean si = true;
            for (Component k = c; k != p; k = k.getParent()) si &= k.isVisible();
            if (si) s.append(c instanceof JLabel l ? l.getText() : c instanceof AbstractButton b ? b.getText() : c instanceof JTextComponent t ? t.getText() : "").append('\n');
        }
        return s.toString();
    }

    private AbstractButton bottone(String testo) {
        List<AbstractButton> l = bottoni(testo);
        assertFalse(l.isEmpty(), "manca il pulsante " + testo + "\n" + testi());
        return l.get(0);
    }

    private List<AbstractButton> bottoni(String testo) {
        return trova(p, AbstractButton.class).stream().filter(b -> {
            for (Component k = b; k != p; k = k.getParent()) if (!k.isVisible()) return false;
            return testo.equals(b.getText());
        }).toList();
    }

    private static List<Object> colonna(JTable t, int c) {
        List<Object> l = new ArrayList<>();
        for (int r = 0; r < t.getRowCount(); r++) l.add(t.getModel().getValueAt(t.convertRowIndexToModel(r), c));
        return l;
    }

    private void sullEdt(Runnable r) throws Exception {
        Throwable[] errore = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                r.run();
            } catch (Throwable t) {
                errore[0] = t;
            }
        });
        if (errore[0] != null) throw new AssertionError(errore[0].getMessage(), errore[0]);
    }

    @Test
    void siApreSullUltimoAnnoEIRiquadriFiltranoPerCarta() throws Exception {
        sullEdt(() -> {
            imposta(righe());
            assertEquals("|2026|MOVIMENTI", p.Stato());
            JTable m = p.Tabelle_().get(0);
            assertEquals(7, m.getRowCount());
            assertEquals(3, p.Riquadri_().size(), "Tutte, Crypto.com e OKX");
            assertTrue(testi().contains("92,00 €"), testi());
            p.Riquadri_().get(2).doClick();
            assertEquals("OKX|2026|MOVIMENTI", p.Stato());
            assertEquals(2, m.getRowCount());
            //un nuovo caricamento non perde carta e anno, e una carta che non c'è più torna a tutte
            imposta(righe());
            assertEquals("OKX|2026|MOVIMENTI", p.Stato());
            imposta(righe().subList(0, 6));
            assertEquals("|2026|MOVIMENTI", p.Stato());
            bottone("Sempre").doClick();
            assertEquals(6, m.getRowCount());
        });
    }

    @Test
    void unaSpesaSenzaPrezzoSiVedeESiPuoScrivere() throws Exception {
        String[] mov = new String[Importazioni.ColonneTabella];
        java.util.Arrays.fill(mov, "");
        mov[0] = "ID2";
        Principale.MappaCryptoWallet.put("ID2", mov);
        sullEdt(() -> {
            imposta(righe());
            assertTrue(testi().contains("Senza prezzo, e fuori dai totali: 1"), testi());
            assertTrue(testi().contains("Una spesa senza prezzo"));
            bottone("Vedi la spesa senza prezzo").doClick();
            bottone("Scrivi il prezzo che manca").doClick();
            bottone("Apri il movimento").doClick();
            assertEquals(List.of("prezzo ID2", "apri ID2"), chiesto);
            JTable m = p.Tabelle_().get(0);
            Component x = m.prepareRenderer(m.getCellRenderer(m.getSelectedRow(), 4), m.getSelectedRow(), 4);
            assertEquals("senza prezzo", ((JLabel) x).getText());
        });
    }

    /** Una spesa uscita dal wallet in due volte è una riga, e ogni movimento si apre dal suo pulsante. */
    @Test
    void unaSpesaInPiuPartiApreOgniMovimento() throws Exception {
        String[] a = Principale_CarteTest.parte("20240305064000_X_1_1_PC", "2024-03-05 06:40", "USDG", "-2", "1.80", "0.10", Principale_CarteTest.SPESA_A, " 1/2");
        String[] b = Principale_CarteTest.parte("20240305072000_X_1_1_PC", "2024-03-05 07:20", "aXlrUSDG", "-40", "36.20", "-0.30", Principale_CarteTest.SPESA_A, " 2/2");
        for (String[] v : List.of(a, b)) Principale.MappaCryptoWallet.put(v[0], v);
        sullEdt(() -> {
            imposta(Principale_Carte.DaMovimenti(List.of(a, b)));
            assertEquals(1, p.Tabelle_().get(0).getRowCount());
            assertTrue(testi().contains("1 spesa") && testi().contains("38,00 €") && testi().contains("Uscita dal wallet in 2 volte"), testi());
            bottone("06:40, 2 USDG, 1,80 €").doClick();
            bottone("07:20, 40 aXlrUSDG, 36,20 €").doClick();
            assertEquals(List.of("apri " + a[0], "apri " + b[0]), chiesto);
            assertFalse(testi().contains("Apri il movimento"), testi());
        });
    }

    @Test
    void leVisteDannoGliStessiTotaliELaSceltaSopraRiempieSotto() throws Exception {
        sullEdt(() -> {
            imposta(righe());
            JTable movimenti = p.Tabelle_().get(0), gruppi = p.Tabelle_().get(1), dentro = p.Tabelle_().get(2), mesi = p.Tabelle_().get(3);
            bottone("Per esercente").doClick();
            assertEquals(List.of("Bottega", "Pizzeria Luna", "Supermarket Rossi", "Esercente non indicato"), colonna(gruppi, 0));
            assertEquals(2, movimenti.getRowCount());
            assertTrue(testi().contains("2 movimenti, speso 50,00 €"), testi());
            gruppi.setRowSelectionInterval(1, 1);
            assertEquals(List.of("Pizzeria Luna"), colonna(movimenti, 1));
            bottone("Per categoria").doClick();
            assertEquals(List.of("Da classificare", "Ristoranti", "Supermercati"), colonna(gruppi, 0));
            assertEquals(List.of("Bottega", "Esercente non indicato"), colonna(dentro, 0));
            bottone("Per mese").doClick();
            assertEquals(List.of("Marzo 2026", "Febbraio 2026", "Gennaio 2026"), colonna(mesi, 0));
            BigDecimal somma = BigDecimal.ZERO;
            for (Object o : colonna(mesi, 5)) somma = somma.add((BigDecimal) o);
            assertEquals(0, new BigDecimal("92").compareTo(somma));
            //i mesi si ordinano per data, non per nome
            mesi.getRowSorter().toggleSortOrder(0);
            assertEquals(List.of("Gennaio 2026", "Febbraio 2026", "Marzo 2026"), colonna(mesi, 0));
        });
    }

    @Test
    void laRicercaNascondeRigheENonCambiaIRiquadri() throws Exception {
        sullEdt(() -> {
            imposta(righe());
            JTable m = p.Tabelle_().get(0);
            p.Ricerca().setText("bottega");
            assertEquals(2, m.getRowCount());
            assertTrue(testi().contains("2 movimenti, speso 50,00 €"), testi());
            p.Ricerca().setText("ricarica");
            assertTrue(testi().contains("1 movimento\n"), testi());
            assertTrue(testi().contains("92,00 €"));
            p.Ricerca().setText("non c'è");
            assertEquals(0, m.getRowCount());
            assertTrue(testi().contains("Niente con questa ricerca."));
            p.Ricerca().setText("");
            assertEquals(7, m.getRowCount());
        });
    }

    @Test
    void laClassificazioneConUnClicPassaAlProssimoESiAnnulla() throws Exception {
        sullEdt(() -> {
            imposta(righe());
            JTable d = p.Tabelle_().get(4);
            bottone("Da classificare (3)").doClick();
            assertEquals(List.of("Bottega"), colonna(d, 0).subList(0, 1));
            classifica("Ristoranti");
        });
        sullEdt(() -> {
            assertEquals("Ristoranti", Principale_CarteCategorie.LeggiScelte().get("bottega"));
            assertEquals(2, p.Tabelle_().get(4).getRowCount());
            assertEquals(0, p.Tabelle_().get(4).getSelectedRow(), "passa al prossimo");
            assertTrue(testi().contains("Bottega: Ristoranti"), testi());
            assertTrue(testi().contains("la categoria vale solo per questa spesa"), testi());
            bottone("Annulla").doClick();
            assertTrue(Principale_CarteCategorie.LeggiScelte().isEmpty());
            assertEquals("Bottega", colonna(p.Tabelle_().get(4), 0).get(0));
            assertEquals(0, p.Tabelle_().get(4).getSelectedRow());
            bottone("Salta").doClick();
            assertEquals(1, p.Tabelle_().get(4).getSelectedRow());
        });
        //l'ultimo lascia la pagina che lo dice
        sullEdt(() -> imposta(List.of(s("2026-02-05", "Bottega", "-30"))));
        sullEdt(() -> classifica("Supermercati"));
        sullEdt(() -> {
            assertTrue(testi().contains("Tutto classificato"), testi());
            bottone("Vedi i movimenti").doClick();
            assertEquals("|2026|MOVIMENTI", p.Stato());
        });
    }

    /** Preme la riga della categoria, come fa il mouse. */
    private void classifica(String nome) {
        JLabel l = trova(p, JLabel.class).stream().filter(x -> nome.equals(x.getText()) && SwingUtilities.getAncestorOfClass(javax.swing.JTable.class, x) == null && ancora(x) != null).findFirst().orElseThrow(() -> new AssertionError(nome + "\n" + testi()));
        Component r = ancora(l);
        for (var x : r.getMouseListeners()) x.mousePressed(new java.awt.event.MouseEvent(r, java.awt.event.MouseEvent.MOUSE_PRESSED, 0, 0, 2, 2, 1, false, java.awt.event.MouseEvent.BUTTON1));
    }

    private static Component ancora(Component c) {
        for (Component k = c; k != null; k = k.getParent()) if (k.isFocusable() && k instanceof javax.swing.JPanel && k.getAccessibleContext().getAccessibleName() != null) return k;
        return null;
    }

    @Test
    void senzaCarteLaPaginaDiceDaDoveArrivano() throws Exception {
        sullEdt(() -> {
            imposta(List.of());
            assertTrue(testi().contains("Nessuna spesa con una carta"), testi());
            assertFalse(testi().contains("Da classificare"));
            bottone("Gestione portafogli").doClick();
            assertEquals(List.of("portafogli"), chiesto);
        });
    }

    @Test
    void ilFileDellaCartaSiProponeGiaScelto() throws Exception {
        sullEdt(() -> {
            imposta(righe());
            p.Riquadri_().get(2).doClick();
            //il primo è quello in testa alla pagina, senza una piattaforma
            List<AbstractButton> b = bottoni("Carica un file");
            assertEquals(2, b.size());
            b.get(0).doClick();
            b.get(1).doClick();
            assertEquals(List.of("carica null", "carica OKX Estratto conto della carta"), chiesto);
        });
        //i tipi di file esistono davvero, con quel nome
        var tipi = Importazioni_Gestione.RaccogliEstrazioni();
        for (String carta : List.of("OKX", "ether.fi", "MiniPay")) {
            String resto = Principale_CarteVista.FileDaProporre(carta).substring(carta.length() + 1);
            assertTrue(tipi.get(carta).stream().anyMatch(v -> v.estrazione.startsWith(resto)), carta + ": " + resto);
        }
        assertNull(Principale_CarteVista.FileDaProporre("Binance"));
    }

    @Test
    void unEsercenteSuPiuCarteDiceConQuale() throws Exception {
        sullEdt(() -> {
            List<Voce> l = new ArrayList<>(righe());
            l.add(c("ether.fi", "2026-03-09", "ID3", "Carta ether.fi: Bottega, 09/03/2026", "-100", false));
            imposta(l);
            bottone("Per esercente").doClick();
            assertTrue(testi().contains("ether.fi, 1 spesa") && testi().contains("Crypto.com, 2 spese"), testi());
        });
    }
}
