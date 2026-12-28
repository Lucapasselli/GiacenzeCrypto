package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.ProfiliUtente.DatiAnagrafici;
import com.giacenzecrypto.giacenze_crypto.ProfiliUtente.DatiContribuente;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Che cosa mostra la pagina <i>Profili</i> di Opzioni (27/12/2026): quanto c'è in ogni profilo, l'ultimo backup e i dati che mancano per il modello F24. Senza Swing.
 *
 * <p>I profili chiusi si leggono solo dai file, mai aprendo i loro database. Il nome di un profilo non va mai nel log.</p>
 */
final class Principale_ProfiliVista {

    private Principale_ProfiliVista() {
    }

    /**
     * @param movimenti {@code -1} se il file non si legge
     * @param backup    il giorno dell'ultimo, {@code yyyy-MM-dd}, vuoto se non ce n'è
     * @param byteTotali quanto occupa, senza quello che è in comune fra i profili
     */
    record Misura(int movimenti, String backup, long byteTotali) {
    }

    /** I file e le cartelle di un profilo. Nella cartella di lavoro ci sono anche quelli in comune, e a volte il programma stesso. */
    private static final Pattern DEL_PROFILO = Pattern.compile("(database|personale|movimenti|crypto\\.com|cambioUSDEUR|avvio\\.tempi|GiacenzeCrypto\\.log).*"
            + "|Backup|ArchivioBackup|DocumentiFonte|Dichiarazioni|Temporanei", Pattern.CASE_INSENSITIVE);
    private static final Pattern DATA_NEL_NOME = Pattern.compile("(\\d{4})(\\d{2})(\\d{2})_\\d{6}");

    /** Da chiamare fuori dall'EDT: guarda tutti i file. {@code movimentiAperti} negativo per un profilo chiuso. */
    static Misura Misura(File cartella, int movimentiAperti) {
        long peso = 0;
        File[] f = cartella.listFiles(x -> DEL_PROFILO.matcher(x.getName()).matches());
        if (f != null) for (File x : f) peso += Peso(x.toPath());
        return new Misura(movimentiAperti >= 0 ? movimentiAperti : Righe(new File(cartella, "movimenti.crypto.db")), UltimoBackup(new File(cartella, "ArchivioBackup")), peso);
    }

    private static long Peso(Path p) {
        long[] n = {0};
        try {
            Files.walkFileTree(p, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path x, BasicFileAttributes a) {
                    n[0] += a.size();
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path x, IOException e) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            //un file che sparisce mentre si conta: quello che si è contato basta
        }
        return n[0];
    }

    private static int Righe(File movimenti) {
        if (!movimenti.isFile()) return 0;
        try (Stream<String> s = Files.lines(movimenti.toPath(), StandardCharsets.UTF_8)) {
            return (int) s.filter(r -> r.indexOf(';') > 0).count();
        } catch (IOException | java.io.UncheckedIOException e) {
            return -1;
        }
    }

    static String UltimoBackup(File archivio) {
        File[] f = archivio.listFiles(x -> x.isFile() && x.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".zip"));
        String ultimo = "";
        if (f != null) for (File x : f) {
            Matcher m = DATA_NEL_NOME.matcher(x.getName());
            String d = m.find() ? m.group(1) + "-" + m.group(2) + "-" + m.group(3) : Instant.ofEpochMilli(x.lastModified()).atZone(ZoneId.systemDefault()).toLocalDate().toString();
            if (d.compareTo(ultimo) > 0) ultimo = d;
        }
        return ultimo;
    }

    /** I dati che il modello F24 lascerebbe in bianco. */
    static List<String> MancaPerF24(DatiContribuente d) {
        DatiAnagrafici a = d.anagrafica();
        List<String> l = new ArrayList<>();
        if (d.codiceFiscale().isBlank()) l.add("codice fiscale");
        if (d.cognome().isBlank() && d.nome().isBlank()) l.add("nome e cognome");
        else if (d.cognome().isBlank()) l.add("cognome");
        else if (d.nome().isBlank()) l.add("nome");
        if (a.nascita() == null) l.add("data di nascita");
        if (a.sesso().isBlank()) l.add("sesso");
        if (a.comuneNascita().isBlank() || a.provinciaNascita().isBlank()) l.add("luogo di nascita");
        if (a.comuneDomicilio().isBlank() || a.provinciaDomicilio().isBlank() || a.indirizzo().isBlank()) l.add("domicilio");
        return l;
    }

    static String Elenco(List<String> l) {
        return l.size() < 2 ? String.join("", l) : String.join(", ", l.subList(0, l.size() - 1)) + " e " + l.get(l.size() - 1);
    }

    static String Nascita(DatiAnagrafici a) {
        String luogo = Luogo(a.comuneNascita(), a.provinciaNascita()), giorno = a.nascita() == null ? "" : FunzioniDate.DataItaliana(a.nascita().toString());
        return giorno.isEmpty() ? luogo : luogo.isEmpty() ? giorno : giorno + ", " + luogo;
    }

    static String Domicilio(DatiAnagrafici a) {
        String luogo = Luogo(a.comuneDomicilio(), a.provinciaDomicilio());
        return a.indirizzo().isBlank() ? luogo : luogo.isEmpty() ? a.indirizzo() : a.indirizzo() + ", " + luogo;
    }

    private static String Luogo(String comune, String provincia) {
        return comune.isBlank() ? "" : comune + (provincia.isBlank() ? "" : " (" + provincia + ")");
    }
}
