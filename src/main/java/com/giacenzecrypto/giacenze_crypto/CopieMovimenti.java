package com.giacenzecrypto.giacenze_crypto;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Le copie dei soli movimenti che il programma fa da solo ({@code Importazioni.Scrivi_Movimenti_Crypto}), mostrate nella pagina <i>Backup e ripristino</i> dal 27/12/2026: quella di prima
 * dell'ultimo Salva, una sola, e quelle nella cartella {@code Backup/}, una per ogni volta che una versione nuova ha sistemato l'archivio, tolte da sole dopo sei mesi.
 *
 * <p>Non sono backup: dentro non ci sono opzioni, gruppi, prezzi e documenti.</p>
 */
final class CopieMovimenti {

    private static final Pattern NOME = Pattern.compile("movimenti\\.crypto\\.backup\\.(\\d{4})(\\d{2})(\\d{2})(\\d{2})(\\d{2})(\\d{2})");
    private static final DateTimeFormatter QUANDO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private CopieMovimenti() {
    }

    /**
     * @param quando      {@code yyyy-MM-dd HH:mm}
     * @param ultimoSalva è quella di prima dell'ultimo Salva
     */
    record Copia(File file, String quando, boolean ultimoSalva, long pesa) {
        String Nome() {
            return ultimoSalva ? "Prima dell'ultimo Salva" : "Prima di una versione nuova";
        }

        /** Cambia quando cambia il file: chi tiene da parte quello che ha letto lo butta. */
        String Chiave() {
            return file.getName() + "|" + pesa + "|" + file.lastModified();
        }
    }

    /**
     * @param primo e ultimo la data del movimento, {@code yyyy-MM-dd HH:mm}
     */
    record Riassunto(int movimenti, Map<String, Integer> perWallet, String primo, String ultimo) {
    }

    /** Dalla più recente. Un file con un altro nome nella stessa cartella non è una copia del programma. */
    static List<Copia> Elenco() {
        List<Copia> l = new ArrayList<>();
        File[] file = new File(VarStatiche.getCartella_Backup()).listFiles();
        if (file != null) for (File f : file) {
            Matcher m = NOME.matcher(f.getName());
            if (f.isFile() && m.matches()) l.add(new Copia(f, m.group(1) + "-" + m.group(2) + "-" + m.group(3) + " " + m.group(4) + ":" + m.group(5), false, f.length()));
        }
        File ultimo = new File(VarStatiche.getCartellaProfilo() + "movimenti.crypto.backup");
        if (ultimo.isFile()) l.add(new Copia(ultimo, LocalDateTime.ofInstant(Instant.ofEpochMilli(ultimo.lastModified()), ZoneId.of("Europe/Rome")).format(QUANDO), true, ultimo.length()));
        l.sort(Comparator.comparing(Copia::quando).thenComparing(Copia::ultimoSalva).reversed());
        return l;
    }

    /** Le righe di un file di movimenti, ognuna con tutti i campi di adesso. Non le mette da nessuna parte. */
    static List<String[]> Leggi(File f) throws IOException {
        try (InputStream in = Files.newInputStream(f.toPath())) {
            return Leggi(in);
        }
    }

    static List<String[]> Leggi(InputStream in) throws IOException {
        List<String[]> l = new ArrayList<>();
        //la codifica del sistema, come il FileReader del caricamento e il FileWriter del Salva
        BufferedReader r = new BufferedReader(new InputStreamReader(in, Charset.defaultCharset()));
        for (String riga; (riga = r.readLine()) != null;) if (!riga.isBlank()) l.add(Importazioni.DeserializzaRiga(riga));
        return l;
    }

    static Riassunto Riassumi(Collection<String[]> movimenti) {
        Map<String, Integer> perWallet = new TreeMap<>();
        String primo = "", ultimo = "";
        for (String[] v : movimenti) {
            perWallet.merge(Wallet(v), 1, Integer::sum);
            String d = v[1] == null ? "" : v[1].trim();
            if (d.isEmpty()) continue;
            if (primo.isEmpty() || d.compareTo(primo) < 0) primo = d;
            if (d.compareTo(ultimo) > 0) ultimo = d;
        }
        return new Riassunto(movimenti.size(), perWallet, primo, ultimo);
    }

    /** Il wallet di una riga come lo scrive anche il manifest dei backup. */
    static String Wallet(String[] v) {
        return v[3] == null || v[3].isBlank() ? "(senza wallet)" : v[3].trim();
    }

    /** @return {@code false} se non si è potuta eliminare */
    static boolean Elimina(Copia c) {
        return c.file.delete();
    }
}
