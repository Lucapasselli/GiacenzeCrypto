package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImport.Cosa;
import com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImport.Dati;
import com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImport.Riga;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.awt.Component;
import java.awt.Container;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Il resoconto di fine importazione ({@link Principale_ResocontoImport}, {@link GUI_ResocontoImport}): che cosa è nuovo, che cosa resta da fare e che cosa c'era prima e
 * dopo. Movimenti inventati.
 */
class Principale_ResocontoImportTest {

    @TempDir
    static Path tempDir;
    private int progressivo;

    /** La riga del resoconto fatta con i contatori statici di adesso, {@code null} se non c'è: la usano anche i test degli importatori. */
    static Riga DaiContatori(Cosa cosa) {
        Dati d = new Dati(Principale_ResocontoImport.Fotografa(List.of()), false);
        d.Aggiungi("prova.csv");
        return Riga(d, cosa);
    }

    static Riga Riga(Dati d, Cosa cosa) {
        return Stream.concat(Principale_ResocontoImport.DaFare(d).stream(), Principale_ResocontoImport.Fatto(d).stream()).filter(r -> r.cosa() == cosa).findFirst().orElse(null);
    }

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
    @AfterEach
    void pulisce() {
        Principale.MappaCryptoWallet.clear();
        Importazioni.AzzeraContatori();
        Principale.TabellaCryptodaAggiornare = false;
    }

    private String[] mov(String quando, String wallet, String cat, String moneta, String qta) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = quando.replaceAll("[-: ]", "") + "00_" + wallet + "_001_" + String.format("%03d", ++progressivo) + "_" + cat;
        v[1] = quando;
        v[3] = wallet;
        v[4] = "Principale";
        int g = qta.startsWith("-") ? 8 : 11;
        v[g] = moneta;
        v[g + 1] = "Crypto";
        v[g + 2] = qta;
        v[15] = "10.00";
        v[22] = "A";
        v[32] = "SI";
        Principale.MappaCryptoWallet.put(v[0], v);
        return v;
    }

    private static void contatori(int aggiunte, int scartate, int sconosciute, String righe) {
        Importazioni.AzzeraContatori();
        Importazioni.TransazioniAggiunte = aggiunte;
        Importazioni.TrasazioniScartate = scartate;
        Importazioni.TrasazioniSconosciute = sconosciute;
        if (!righe.isEmpty()) Importazioni.AccodaSconosciuti(righe);
    }

    // ------------------------------------------------------------------------------------------------ che cosa è nuovo

    @Test
    void unMovimentoRiclassificatoNonENuovo() {
        String[] vecchio = mov("2025-01-10 10:00", "Binance", "PC", "BTC", "-0.1");
        Principale_ResocontoImport.Foto prima = Principale_ResocontoImport.Fotografa();
        //l'importazione lo collega come trasferimento: cambia la categoria, e con uno scambio differito anche il secondo pezzo dell'ID
        Principale.MappaCryptoWallet.clear();
        String[] p = vecchio[0].split("_");
        vecchio[0] = p[0] + "_00" + p[1] + "_" + p[2] + "_" + p[3] + "_TI";
        vecchio[18] = "PTW - Scambio Differito";
        Principale.MappaCryptoWallet.put(vecchio[0], vecchio);
        String[] generato = mov("2025-01-10 10:01", "Binance", "SC", "BTC", "-0.1");
        generato[22] = "AU";
        String[] nuovo = mov("2025-02-10 10:00", "Binance", "DC", "BTC", "0.3");
        nuovo[0] = "~" + nuovo[0];

        Dati d = new Dati(prima, false);
        contatori(1, 4, 0, "");
        d.Aggiungi("a.csv");
        d.Chiudi();

        assertEquals(1, d.nuovi.size(), "né il riclassificato né quello generato dal programma");
        assertSame(nuovo, d.nuovi.get(0));
        assertEquals(1, d.Nuovi());
        assertEquals("1 movimento nuovo", Principale_ResocontoImport.Titolo(d));
        assertEquals("a.csv", Principale_ResocontoImport.Sottotitolo(d));
    }

    @Test
    void conLeSostituzioni_iRiscrittiNonSonoNuovi() {
        mov("2025-01-10 10:00", "Binance", "RW", "USDC", "1");
        mov("2025-01-11 10:00", "Binance", "RW", "USDC", "1");
        Principale_ResocontoImport.Foto prima = Principale_ResocontoImport.Fotografa();
        mov("2025-01-12 10:00", "Binance", "RW", "USDC", "1");
        Dati d = new Dati(prima, true);
        contatori(3, 0, 0, "");
        d.Aggiungi("a.csv");
        d.Chiudi();
        assertEquals(1, d.Nuovi());
        assertEquals(2, d.Riscritti());
        assertTrue(Principale_ResocontoImport.Numeri(d).stream().anyMatch(n -> n.nome().equals("Riscritti") && n.quanti() == 2));
    }

    @Test
    void quantitaPrimaEDopo_soloDelleMoneteCambiate() {
        mov("2025-01-10 10:00", "Binance", "DC", "BTC", "0.5");
        mov("2025-01-10 10:00", "Binance", "DC", "ETH", "2");
        mov("2025-01-10 10:00", "Kraken", "DC", "BTC", "7");
        Principale_ResocontoImport.Foto prima = Principale_ResocontoImport.Fotografa();
        mov("2025-03-10 10:00", "Binance", "PC", "BTC", "-0.2");
        String[] euro = mov("2025-03-11 10:00", "Binance", "DF", "EUR", "100");
        euro[12] = "FIAT";
        Dati d = new Dati(prima, false);
        contatori(2, 0, 0, "");
        d.Aggiungi("a.csv");
        d.Chiudi();
        var q = Principale_ResocontoImport.Quantita(d);
        assertEquals(List.of("Binance"), List.copyOf(q.keySet()));
        assertEquals(1, q.get("Binance").size(), "ETH non è cambiato, gli euro non si confrontano");
        assertEquals("BTC", q.get("Binance").get(0).moneta());
        assertEquals(0, new BigDecimal("0.5").compareTo(q.get("Binance").get(0).prima()));
        assertEquals(0, new BigDecimal("0.3").compareTo(q.get("Binance").get(0).adesso()));
        assertArrayEquals(new String[] {"2025-03-10", "2025-03-11"}, d.Periodo());
    }

    // ------------------------------------------------------------------------------------------------ le liste

    @Test
    void piuFileSiSommano_eIlResocontoDiceDaDoveVengonoLeRighe() {
        Dati d = new Dati(Principale_ResocontoImport.Fotografa(), false);
        contatori(3, 1, 1, "CAUSALE SCONOSCIUTA: Prodotto Demo | [1, 2]\n");
        Importazioni.ScambiDifferitiAutomatici.add("2025-01-10 10:00, Binance Principale: dà 1 BTC, riceve 10 ETH dopo 2 minuti");
        d.Aggiungi("uno.csv");
        contatori(2, 5, 2, "CAUSALE SCONOSCIUTA: Prodotto Demo | [3, 4]\nCAUSALE SCONOSCIUTA: Altro Demo | [5, 6]\n");
        d.Aggiungi("due.csv");
        contatori(0, 0, 0, "");

        assertEquals(5, d.Nuovi());
        assertEquals(6, d.scartati);
        assertEquals("2 file", Principale_ResocontoImport.Sottotitolo(d));
        Riga r = Riga(d, Cosa.SCONOSCIUTI);
        assertEquals(3, r.quanti());
        assertTrue(r.testo().startsWith("«Prodotto Demo», «Altro Demo»."), r.testo());
        assertTrue(r.elenco().contains("----- uno.csv -----") && r.elenco().contains("----- due.csv -----"));
        assertEquals("10/01/2025 10:00, Binance Principale: dà 1 BTC, riceve 10 ETH dopo 2 minuti", Riga(d, Cosa.SCAMBI).elenco().get(0));
    }

    @Test
    void depositiSenzaClassificazioneEMovimentiSenzaPrezzo() {
        Principale_ResocontoImport.Foto prima = Principale_ResocontoImport.Fotografa();
        mov("2025-03-10 10:00", "Binance", "PC", "BTC", "-0.2");
        String[] senza = mov("2025-03-11 10:00", "Binance", "RW", "DEMO", "5");
        senza[15] = "0.00";
        senza[32] = "NO";
        Dati d = new Dati(prima, false);
        contatori(2, 0, 0, "");
        d.Aggiungi("a.csv");
        d.Chiudi();
        assertEquals(1, Riga(d, Cosa.CLASSIFICARE).quanti());
        assertTrue(Riga(d, Cosa.CLASSIFICARE).testo().contains("contano come vendite"));
        assertEquals(1, Riga(d, Cosa.SENZA_PREZZO).quanti());
        DatabaseH2.Pers_Opzioni_Scrivi("PL_CosiderareMovimentiNC", "NO");
        try {
            assertTrue(Riga(d, Cosa.CLASSIFICARE).testo().contains("fuori dal calcolo"));
        } finally {
            DatabaseH2.Pers_Opzioni_Scrivi("PL_CosiderareMovimentiNC", "SI");
        }
    }

    @Test
    void loStatoDiceComEAndata() {
        Dati d = new Dati(Principale_ResocontoImport.Fotografa(), false);
        contatori(0, 12, 0, "");
        d.Aggiungi("a.csv");
        d.Chiudi();
        assertTrue(d.Vuoto());
        assertEquals("Avevi già tutto", Principale_ResocontoImport.Titolo(d));
        assertEquals(Colore.GRIGIO, Principale_ResocontoImport.Stato(d).colore());
        assertTrue(Principale_ResocontoImport.Spiegazione(d).startsWith("I 12 movimenti letti"));
        d.interrotto = true;
        assertEquals("Importazione interrotta", Principale_ResocontoImport.Stato(d).testo());
        assertEquals("Non è entrato nessun movimento", Principale_ResocontoImport.Titolo(d));
    }

    // ------------------------------------------------------------------------------------------------ la finestra

    static List<Component> tutti(Component c) {
        List<Component> l = new ArrayList<>(List.of(c));
        if (c instanceof Container k) for (Component x : k.getComponents()) l.addAll(tutti(x));
        return l;
    }

    static String testo(Component radice) {
        StringBuilder s = new StringBuilder();
        for (Component c : tutti(radice)) {
            if (c instanceof JLabel l) s.append(l.getText()).append('\n');
            else if (c instanceof JTextComponent t) s.append(t.getText()).append('\n');
            else if (c instanceof AbstractButton b) s.append(b.getText()).append('\n');
        }
        return s.toString();
    }

    static AbstractButton pulsante(Component radice, String testo) {
        return (AbstractButton) tutti(radice).stream().filter(c -> c instanceof AbstractButton b && testo.equals(b.getText())).findFirst().orElseThrow(() -> new AssertionError("manca " + testo));
    }

    @Test
    void laFinestraApreLeRigheEPortaDoveSiSistemano() {
        Principale_ResocontoImport.Foto prima = Principale_ResocontoImport.Fotografa();
        mov("2025-03-10 10:00", "Binance", "PC", "BTC", "-0.2");
        Dati d = new Dati(prima, false);
        contatori(1, 0, 1, "CAUSALE SCONOSCIUTA: Prodotto Demo | [1, 2]\n");
        d.Aggiungi("a.csv");
        d.Chiudi();
        List<Principale_ResocontoImport.Uscita> uscite = new ArrayList<>();
        Principale.TabellaCryptodaAggiornare = true;
        GUI_ResocontoImport.Pannello p = new GUI_ResocontoImport.Pannello(d, uscite::add);
        assertFalse(p.piccolo);
        assertTrue(p.salva.isVisible());
        assertFalse(testo(p).contains("[1, 2]"), "le righe si vedono solo aprendole");
        pulsante(p, "Guardala").doClick(0);
        assertTrue(testo(p).contains("[1, 2]") && testo(p).contains("Invia all'autore"));
        pulsante(p, "Nascondi").doClick(0);
        assertFalse(testo(p).contains("[1, 2]"));
        assertTrue(testo(p).contains("sotto zero"), "si è uscito più di quanto c'era");
        pulsante(p, "Classifica").doClick(0);
        assertEquals(List.of(Principale_ResocontoImport.Uscita.CLASSIFICA), uscite);
    }

    @Test
    void senzaNienteDiNuovoBastaUnaFrase() {
        Dati d = new Dati(Principale_ResocontoImport.Fotografa(), false);
        contatori(0, 3, 0, "");
        d.Aggiungi("a.csv");
        d.Chiudi();
        GUI_ResocontoImport.Pannello p = new GUI_ResocontoImport.Pannello(d, u -> { });
        assertTrue(p.piccolo);
        assertFalse(p.salva.isVisible(), "non c'è niente da salvare");
        assertFalse(p.vedi.isVisible());
        assertTrue(pulsante(p, "Carica un altro file").isVisible());
    }
}
