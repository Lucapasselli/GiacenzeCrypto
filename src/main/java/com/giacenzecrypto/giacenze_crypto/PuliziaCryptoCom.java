package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Quale;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Toglie delle righe dal file della carta o del Fiat Wallet Crypto.com, e le può rimettere (27/12/2026). Questi file si scrivono subito, non con il Salva dei movimenti: per questo le righe tolte
 * restano in un file accanto ({@code .tolte}) finché non se ne tolgono altre.
 *
 * <p>Fino alla 1.0.67 il file si riscriveva sul posto, e se la scrittura non riusciva il programma diceva lo stesso «eliminati correttamente» (B49). Adesso il file nuovo si prepara accanto e prende
 * il posto di quello vecchio solo da intero: un errore lascia tutto com'era e lancia una {@link IOException}.</p>
 */
final class PuliziaCryptoCom {

    /** La prima riga del file delle righe tolte: la giacenza iniziale di allora, che togliendo la prima riga torna a zero. */
    private static final String GIACENZA = "#giacenza=";

    private PuliziaCryptoCom() {
    }

    /**
     * Le righe tolte l'ultima volta e non ancora rimesse.
     *
     * @param righe quante mancano davvero nel file di adesso: ricaricando il CSV possono essere già tornate
     * @param quando {@code yyyy-MM-dd}
     */
    record Tolte(int righe, String quando) {
    }

    private static Path File(Quale q) {
        return Path.of(q == Quale.CARTA ? VarStatiche.getFile_CDCCardWallet() : VarStatiche.getFile_CDCFiatWallet());
    }

    private static Path FileTolte(Quale q) {
        Path f = File(q);
        return f.resolveSibling(f.getFileName() + ".tolte");
    }

    //la codifica del sistema, come chi legge questi file
    private static List<String> Righe(Path f) throws IOException {
        return Files.isRegularFile(f) ? new ArrayList<>(Files.readAllLines(f, Charset.defaultCharset())) : new ArrayList<>();
    }

    private static void Scrivi(Path f, List<String> righe) throws IOException {
        Path nuovo = f.resolveSibling(f.getFileName() + ".nuovo");
        try {
            Files.write(nuovo, righe, Charset.defaultCharset());
            Files.move(nuovo, f, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(nuovo);
        }
    }

    private static Map<String, String> Leggi(Quale q, Path f) {
        if (!Files.isRegularFile(f)) return new TreeMap<>();
        return q == Quale.CARTA ? CDC_FiatECardWallet.LeggiRigheCarta(f.toString()) : CDC_FiatECardWallet.LeggiRigheFiatWallet(f.toString());
    }

    private static boolean Dentro(String riga, LocalDate dal, LocalDate al) {
        try {
            LocalDate d = riga.length() < 10 ? null : LocalDate.parse(riga.substring(0, 10));
            return d != null && !d.isBefore(dal) && !d.isAfter(al);
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    /**
     * Toglie le righe di un periodo, estremi compresi. Una riga senza una data valida resta.
     *
     * @return quante righe ha tolto
     * @throws IOException se non ha potuto scrivere: il file è rimasto com'era
     */
    static int Togli(ContoCryptoCom conto, LocalDate dal, LocalDate al) throws IOException {
        List<String> restano = new ArrayList<>(), tolte = new ArrayList<>();
        for (String r : Righe(File(conto.quale))) (Dentro(r, dal, al) ? tolte : restano).add(r);
        if (tolte.isEmpty()) return 0;
        int n = tolte.size();
        if (conto.SaldoIniziale().signum() != 0) tolte.add(0, GIACENZA + conto.SaldoIniziale().toPlainString() + "|" + conto.dataSaldoIniziale);
        Scrivi(FileTolte(conto.quale), tolte);
        Scrivi(File(conto.quale), restano);
        return n;
    }

    /** @return {@code null} se non c'è niente da rimettere */
    static Tolte Tolte(Quale q) {
        Path f = FileTolte(q);
        if (!Files.isRegularFile(f)) return null;
        int n = Mancanti(q).size();
        try {
            return n == 0 ? null : new Tolte(n, LocalDate.ofInstant(Files.getLastModifiedTime(f).toInstant(), java.time.ZoneId.of("Europe/Rome")).toString());
        } catch (IOException e) {
            return new Tolte(n, "");
        }
    }

    private static List<String> Mancanti(Quale q) {
        Map<String, String> tolte = Leggi(q, FileTolte(q));
        tolte.keySet().removeAll(Leggi(q, File(q)).keySet());
        return new ArrayList<>(tolte.values());
    }

    /**
     * Rimette le righe tolte l'ultima volta. Quelle già tornate, per esempio ricaricando il CSV, non si raddoppiano. Se la giacenza iniziale era tornata a zero per colpa di quella pulizia, e
     * intanto l'utente non ne ha scritta un'altra, torna anche lei.
     *
     * @return quante righe ha rimesso
     */
    static int Rimetti(ContoCryptoCom conto) throws IOException {
        List<String> mancano = Mancanti(conto.quale), righe = Righe(File(conto.quale));
        righe.addAll(mancano);
        String testa = Righe(FileTolte(conto.quale)).stream().findFirst().orElse("");
        Scrivi(File(conto.quale), righe);
        Files.deleteIfExists(FileTolte(conto.quale));
        conto.Rileggi();
        if (testa.startsWith(GIACENZA) && conto.SaldoIniziale().signum() == 0) {
            String[] p = testa.substring(GIACENZA.length()).split("\\|", -1);
            if (p.length == 2 && !conto.righe.isEmpty() && conto.righe.values().iterator().next().startsWith(p[1])) {
                conto.ScriviSaldoIniziale(new BigDecimal(p[0]));
                conto.dataSaldoIniziale = p[1];
            }
        }
        return mancano.size();
    }

    // ------------------------------------------------------------------------------------------------ tipi scelti dall'utente

    /** I tipi di movimento del Fiat Wallet di cui l'utente ha detto se entrano o escono. */
    static List<String> TipiScelti() {
        List<String> l = new ArrayList<>();
        if (VarCondivise.CDC_FiatWallet_MappaTipiMovimenti.isEmpty()) CDC_FiatECardWallet.CaricaTipiMovimento();
        for (String t : VarCondivise.CDC_FiatWallet_MappaTipiMovimenti.keySet()) if (CDC_FiatECardWallet.TipoSceltoDallUtente(t)) l.add(t);
        return l;
    }

    static void TogliTipiScelti() throws IOException {
        for (String t : TipiScelti()) CDC_FiatECardWallet.SalvaTipoMovimento(t, null);
    }
}
