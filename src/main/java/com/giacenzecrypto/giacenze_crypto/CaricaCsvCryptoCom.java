package com.giacenzecrypto.giacenze_crypto;

import java.awt.Component;
import java.awt.Cursor;
import java.awt.Window;
import java.io.File;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/**
 * Le finestre che caricano i CSV dell'app Crypto.com, le stesse dalla finestra di importazione e dalle pagine <i>Carta Crypto.com</i> e <i>Fiat Wallet
 * Crypto.com</i>: scelta dei file, controllo che siano quelli giusti, resoconto. I tre export dell'app hanno la stessa intestazione, e un file caricato nel
 * posto sbagliato finirebbe fra le righe di un altro conto. Le righe le tiene {@link ContoCryptoCom}.
 */
final class CaricaCsvCryptoCom {

    private CaricaCsvCryptoCom() {
    }

    static CDC_FiatECardWallet.TipoFileCDC Atteso(ContoCryptoCom.Quale quale) {
        return quale == ContoCryptoCom.Quale.FIAT ? CDC_FiatECardWallet.TipoFileCDC.FIAT_WALLET : CDC_FiatECardWallet.TipoFileCDC.CARD_WALLET;
    }

    /**
     * Il pulsante delle due pagine: sceglie i file, anche più di uno, li controlla e li carica.
     *
     * @return {@code true} se qualcosa è stato caricato
     */
    static boolean ScegliECarica(Component da, ContoCryptoCom.Quale quale) {
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi("Directory_ImportazioniGestione"));
        fc.setDialogTitle(quale.nome + ", i CSV da caricare");
        fc.setMultiSelectionEnabled(true);
        if (fc.showOpenDialog(da) != JFileChooser.APPROVE_OPTION || fc.getSelectedFiles().length == 0) return false;
        File[] files = fc.getSelectedFiles();
        DatabaseH2.Pers_Opzioni_Scrivi("Directory_ImportazioniGestione", files[0].getParent());
        files = Controlla(da, files, Atteso(quale));
        return files != null && Carica(da, files, quale, true);
    }

    /**
     * Per ogni file che sembra un altro dei tre export, o nemmeno un export dell'app, dice dove va caricato e lascia scegliere se saltarlo o caricarlo
     * comunque: il riconoscimento può sbagliare, quindi non blocca mai.
     *
     * @return i file da caricare, {@code null} se non ne resta nessuno
     */
    static File[] Controlla(Component da, File[] files, CDC_FiatECardWallet.TipoFileCDC atteso) {
        List<File> buoni = new ArrayList<>();
        for (File file : files) {
            String avviso = Avviso(file.getName(), CDC_FiatECardWallet.RiconosciFile(file), atteso);
            if (avviso == null) {
                buoni.add(file);
                continue;
            }
            Object[] opzioni = {"Salta il file", "Importa comunque"};
            int scelta = Dialoghi.showOptionDialog(da, avviso, "File non riconosciuto", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, opzioni, opzioni[0]);
            if (scelta == 1) buoni.add(file);
        }
        return buoni.isEmpty() ? null : buoni.toArray(new File[0]);
    }

    /** @return {@code null} se il file è quello giusto */
    static String Avviso(String nome, CDC_FiatECardWallet.TipoFileCDC tipo, CDC_FiatECardWallet.TipoFileCDC atteso) {
        if (tipo == atteso) return null;
        if (tipo == CDC_FiatECardWallet.TipoFileCDC.SCONOSCIUTO) {
            return "Il file \"" + nome + "\" non sembra un export dell'App Crypto.com:\nmanca l'intestazione \"Timestamp (UTC),Transaction Description,...\".\n\n"
                    + "Controlla di aver scelto il file giusto, o il tipo di importazione giusto.";
        }
        String effetto = switch (atteso) {
            case FIAT_WALLET -> "Caricato qui, le sue righe finirebbero fra quelle del Fiat Wallet,\nda cui si calcola anche la parte FIAT del quadro W/RW.";
            case CARD_WALLET -> "Caricato qui, le sue righe finirebbero fra quelle della carta.";
            default -> "Importato qui, i suoi movimenti risulterebbero sconosciuti.";
        };
        return "Il file \"" + nome + "\" sembra " + Descrizione(tipo) + " di Crypto.com,\nnon " + Descrizione(atteso) + ".\n\nVa caricato " + switch (tipo) {
            case FIAT_WALLET -> "dalla pagina Fiat Wallet Crypto.com,\noppure da Carica un file, Crypto.com, \"Fiat Wallet dell'app\"";
            case CARD_WALLET -> "dalla pagina Carta Crypto.com,\noppure da Carica un file, Crypto.com, \"Carta dell'app\"";
            default -> "da Carica un file, Crypto.com, \"Transazioni dell'app\"";
        } + ".\n" + effetto;
    }

    private static String Descrizione(CDC_FiatECardWallet.TipoFileCDC tipo) {
        return switch (tipo) {
            case FIAT_WALLET -> "l'estratto del Fiat Wallet";
            case CARD_WALLET -> "l'estratto della carta";
            default -> "l'export delle transazioni crypto dell'App";
        };
    }

    /**
     * Carica i file, già controllati, e dice quante righe sono entrate.
     *
     * @param dallaPagina {@code true} se le righe si vedono già lì dove si è premuto il pulsante
     */
    static boolean Carica(Component da, File[] files, ContoCryptoCom.Quale quale, boolean dallaPagina) {
        Window finestra = da instanceof Window w ? w : SwingUtilities.getWindowAncestor(da);
        int[] esito;
        da.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            esito = Principale.CDC_CaricaCsvDaImportazione(Arrays.stream(files).map(File::getAbsolutePath).toList(), quale);
        } catch (UncheckedIOException ex) {
            Messaggi.WarningMessage(quale.nome, "Le righe sono state lette ma non si sono potute salvare: alla chiusura del programma andrebbero perse.", String.valueOf(ex.getCause().getMessage()), finestra);
            return false;
        } finally {
            da.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        }
        if (esito == null) {
            Messaggi.WarningMessage(quale.nome, "La finestra principale non &egrave; aperta: nessun file &egrave; stato caricato.", finestra);
            return false;
        }
        String dove = dallaPagina ? "" : "<br><br>Queste righe non sono movimenti e non compaiono fra le Transazioni.<br>Si vedono in <b>Carte</b>, <b>" + quale.nome + "</b>"
                + (quale == ContoCryptoCom.Quale.FIAT ? ", e servono alla parte FIAT del quadro W/RW." : ", e in <b>Tutte le carte</b> insieme alle altre.");
        String iniziale = Principale.CDC_GiacenzaAzzerata(quale);
        Messaggi.SuccessMessage(quale.nome, Righe(esito, files.length) + dove
                + (iniziale == null ? "" : "<br><br><b>La giacenza iniziale &egrave; tornata a zero.</b><br>" + iniziale.replace("\n", "<br>")), finestra);
        return true;
    }

    /** @param esito righe nuove e righe totali */
    static String Righe(int[] esito, int file) {
        String tutte = " (" + Numero(esito[1]) + " in tutto).";
        if (esito[0] == 0) return "Nessuna riga nuova: " + (file == 1 ? "il file era gi&agrave; caricato" : "i file erano gi&agrave; caricati") + tutte;
        return (esito[0] == 1 ? "1 riga nuova caricata" : Numero(esito[0]) + " righe nuove caricate") + (file > 1 ? " da " + file + " file" : "") + tutte;
    }

    private static String Numero(int n) {
        return FormatoNumeri.Formatta(String.valueOf(n), FormatoNumeri.Tipo.QUANTITA);
    }
}
