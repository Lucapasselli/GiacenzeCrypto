package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.GUI_TokenScam_Pannello.Carta;
import com.giacenzecrypto.giacenze_crypto.Principale_TokenScamVista.Token;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** La pagina <i>Token scam</i> ({@link GUI_TokenScam_Pannello}): riquadri, scelta, che cosa si propone di togliere e il segno. Dati inventati. */
class GUI_TokenScam_PannelloTest {

    @TempDir
    static Path tempDir;
    private TreeMap<String, String[]> mappa;
    private final List<String> chiesto = new ArrayList<>();
    private GUI_TokenScam_Pannello p;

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
        for (String k : DatabaseH2.RinominaToken_LeggiTabella().keySet()) DatabaseH2.RinominaToken_Cancella(k);
        Principale_TokenScamVistaTest.archivio();
        Principale_TokenScam.RimettiInTabella(Principale.MappaCryptoWallet.values());
        MovimentiDaSalvare.Fotografa(Principale.MappaCryptoWallet.values());
        chiesto.clear();
        sullEdt(() -> {
            p = new GUI_TokenScam_Pannello(new GUI_TokenScam_Pannello.Azioni() {
                @Override
                public void MovimentiCambiati() {
                    chiesto.add("cambiati");
                    //come il caricamento della tabella
                    Map<String, String> nomi = DatabaseH2.RinominaToken_LeggiTabella();
                    for (String[] v : Principale.MappaCryptoWallet.values()) {
                        String n = Funzioni.noData(v[28]) ? null : nomi.get(v[28] + "_" + v[34]);
                        if (n != null) v[11] = IdentitaNFT.NomeRinominato(v[11], n);
                    }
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
                public void Apri(Principale_Menu.Voce pagina) {
                    chiesto.add("apri " + pagina);
                }

                @Override
                public GUI_TokenScam_Pannello.Risposta Controlla(List<Token> token) {
                    chiesto.add("controlla " + token.size());
                    return new GUI_TokenScam_Pannello.Risposta(Map.of(token.stream().filter(t -> t.nome().equals("KITTENAI")).findFirst().orElseThrow().chiave(), "is_honeypot"), 1);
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

    static <T> T sullEdt(Callable<T> c) throws Exception {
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

    static <T> List<T> trova(Container c, Class<T> tipo) {
        List<T> l = new ArrayList<>();
        for (Component x : c.getComponents()) {
            if (!x.isVisible()) continue;
            if (tipo.isInstance(x)) l.add(tipo.cast(x));
            if (x instanceof Container k) l.addAll(trova(k, tipo));
        }
        return l;
    }

    static String testi(Container c) {
        StringBuilder s = new StringBuilder();
        for (Component x : trova(c, Component.class)) {
            if (x instanceof JLabel l) s.append(l.getText()).append('\n');
            else if (x instanceof AbstractButton b) s.append(b.getText()).append('\n');
            else if (x instanceof JTextComponent t) s.append(t.getText()).append('\n');
        }
        return s.toString();
    }

    static AbstractButton bottone(Container c, String testo) {
        return trova(c, AbstractButton.class).stream().filter(b -> testo.equals(b.getText())).findFirst().orElse(null);
    }

    @Test
    void iRiquadriContanoEFiltrano() throws Exception {
        sullEdt(() -> {
            String t = testi(p);
            assertTrue(t.contains("Solo ricevuti") && t.contains("Forse SCAM"), t);
            assertEquals(4, p.Tabella().getRowCount());
            p.Vai(Carta.RICEVUTI);
            assertEquals(3, p.Tabella().getRowCount());
            p.Vai(Carta.GUARDARE);
            assertEquals(1, p.Tabella().getRowCount());
            p.Vai(Carta.FORSE);
            assertEquals(3, p.Tabella().getRowCount());
            return null;
        });
    }

    @Test
    void loScambioSiEliminaSoloConLaSuaCasella() throws Exception {
        sullEdt(() -> {
            p.Scegli("MOONDOG");
            assertEquals(2, p.TabellaMovimenti().getRowCount());
            assertTrue(bottone(p, "Elimina solo un movimento") != null, testi(p));
            assertTrue(testi(p).contains("Lo scambio resta fuori"), testi(p));
            JCheckBox c = (JCheckBox) bottone(p, "Elimina anche lo scambio");
            assertFalse(c.isSelected());
            c.doClick(0);
            assertTrue(bottone(p, "Elimina 2 movimenti") != null, testi(p));
            assertTrue(testi(p).contains("La giacenza non è più quella vera."), testi(p));
            //un altro token non eredita la casella
            p.Scegli("WINCOIN");
            p.Scegli("MOONDOG");
            assertTrue(bottone(p, "Elimina solo un movimento") != null, testi(p));
            return null;
        });
    }

    @Test
    void togliereIlSegnoValeSubitoESiRimette() throws Exception {
        sullEdt(() -> {
            p.Scegli("WINCOIN");
            bottone(p, "Non è SCAM").doClick(0);
            assertEquals(List.of("cambiati"), chiesto);
            assertEquals(3, p.Tabella().getRowCount());
            assertTrue(p.Avviso().contains("WINCOIN non è più segnato"), p.Avviso());
            bottone(p, "Rimetti com'era").doClick(0);
            assertEquals(4, p.Tabella().getRowCount());
            assertEquals("", p.Avviso());
            return null;
        });
    }

    @Test
    void unSospettoSiSegnaOSiDiceCheEVero() throws Exception {
        sullEdt(() -> {
            p.Vai(Carta.FORSE);
            p.Scegli("KITTENAI");
            bottone(p, "Segna come SCAM").doClick(0);
            assertEquals(2, p.Tabella().getRowCount());
            bottone(p, "Rimetti com'era").doClick(0);
            assertEquals(3, p.Tabella().getRowCount(), "torna fra i sospetti");
            p.Scegli("KITTENAI");
            bottone(p, "È un token vero").doClick(0);
            assertEquals(2, p.Tabella().getRowCount());
            p.Vai(Carta.SEGNATI);
            assertEquals(4, p.Tabella().getRowCount());
            return null;
        });
    }

    @Test
    void ilControlloInReteSceglieENonSegna() throws Exception {
        sullEdt(() -> {
            p.Vai(Carta.FORSE);
            bottone(p, "Controlla tutti e 3").doClick(0);
            assertEquals(List.of("controlla 3"), chiesto);
            assertEquals(1, p.Tabella().getSelectedRowCount());
            assertTrue(p.Avviso().contains("KITTENAI"), p.Avviso());
            assertTrue(p.Avviso().contains("Ne conosce 1 su 3"), p.Avviso());
            assertEquals(3, p.Tabella().getRowCount(), "a segnarlo è l'utente");
            return null;
        });
    }

    @Test
    void conPiuTokenIlPulsanteCheEliminaDiceQuanti() throws Exception {
        sullEdt(() -> {
            p.Vai(Carta.RICEVUTI);
            p.Tabella().selectAll();
            assertTrue(bottone(p, "Elimina 7 movimenti") != null, testi(p));
            assertTrue(testi(p).contains("Le giacenze delle altre monete restano uguali"), testi(p));
            return null;
        });
    }
}
