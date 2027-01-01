package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Le prime righe di un documento conservato, per la Gestione Documentale: un CSV come tabella, uno scarico come elenco delle richieste, una nota
 * o un altro testo com'è. Solo lettura e solo per guardare: chi importa legge il file per conto suo, con la configurazione giusta. Le celle
 * restano come sono nel file, date comprese.
 *
 * <p>Uno scarico può avere risposte di molti megabyte: va chiamata fuori dall'EDT.</p>
 */
final class Principale_AnteprimaDocumento {

    private Principale_AnteprimaDocumento() {
    }

    /** Quante righe si mostrano. */
    static final int RIGHE = 200;
    /** Una cella più lunga si taglia: serve a riconoscere il file, non a leggerlo tutto. */
    static final int LUNGHEZZA_CELLA = 300;
    /** Oltre queste colonne non è una tabella che si legge. */
    private static final int COLONNE = 60;
    private static final int RIGHE_UNITE = 20, BYTE_PER_LA_CODIFICA = 65536;
    private static final char[] SEPARATORI = {',', ';', '\t', '|'};

    enum Tipo {
        /** Un CSV. */
        TABELLA,
        /** Uno scarico: una riga per richiesta. */
        RICHIESTE, TESTO,
        /** PDF, immagini: si aprono con il programma del computer. */
        NESSUNA,
        /** La copia non c'è più o non si legge. */
        ILLEGGIBILE
    }

    /**
     * @param prima quante righe di intestazione stanno prima della tabella
     * @param continua il file ha altre righe
     */
    record Anteprima(Tipo tipo, String[] colonne, List<String[]> righe, String testo, int prima, boolean continua) {

        static Anteprima Vuota(Tipo t) {
            return new Anteprima(t, new String[0], List.of(), "", 0, false);
        }
    }

    /** Come si guarda un documento, dal tipo e dall'estensione del file. */
    static Tipo TipoDi(DocumentiFonte.Documento d) {
        if (DocumentiFonte.TIPO_NDJSON.equalsIgnoreCase(d.Tipo)) return Tipo.RICHIESTE;
        if (DocumentiFonte.TIPO_CSV.equalsIgnoreCase(d.Tipo)) return Tipo.TABELLA;
        if (d.ENota() || DocumentiFonte.TIPO_JSON.equalsIgnoreCase(d.Tipo)) return Tipo.TESTO;
        String n = d.NomeOriginale.toLowerCase(Locale.ROOT);
        return n.endsWith(".csv") ? Tipo.TABELLA : n.endsWith(".txt") || n.endsWith(".json") ? Tipo.TESTO : Tipo.NESSUNA;
    }

    /** @param compresso la copia conservata, {@code null} se non c'è più */
    static Anteprima Leggi(File compresso, Tipo tipo) {
        if (tipo == Tipo.NESSUNA) return Anteprima.Vuota(tipo);
        if (compresso == null) return Anteprima.Vuota(Tipo.ILLEGGIBILE);
        try (InputStream in = new BufferedInputStream(new GZIPInputStream(new FileInputStream(compresso)), BYTE_PER_LA_CODIFICA)) {
            //le transazioni di Binance in Excel sono le stesse righe del suo CSV
            Binance_Excel.Foglio excel = tipo == Tipo.TABELLA ? Binance_Excel.Leggi(in) : null;
            BufferedReader r = new BufferedReader(excel != null ? new StringReader(String.join("\n", excel.righe())) : new InputStreamReader(in, Codifica(in)));
            return switch (tipo) {
                case RICHIESTE -> Richieste(r);
                case TABELLA -> Tabella(r);
                default -> Testo(r);
            };
        } catch (IOException | RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
            return Anteprima.Vuota(Tipo.ILLEGGIBILE);
        }
    }

    /** UTF-8, UTF-16 se il file comincia con la sua firma, altrimenti la codifica di Excel in italiano. */
    private static Charset Codifica(InputStream in) throws IOException {
        in.mark(BYTE_PER_LA_CODIFICA);
        byte[] b = in.readNBytes(BYTE_PER_LA_CODIFICA - 1);
        in.reset();
        if (b.length >= 2 && (b[0] == (byte) 0xFF && b[1] == (byte) 0xFE || b[0] == (byte) 0xFE && b[1] == (byte) 0xFF)) return StandardCharsets.UTF_16;
        //l'ultimo carattere può essere tagliato a metà: si guarda fino all'ultimo a capo
        int fine = b.length;
        if (b.length == BYTE_PER_LA_CODIFICA - 1) while (fine > 0 && b[fine - 1] != '\n') fine--;
        try {
            StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(b, 0, fine));
            return StandardCharsets.UTF_8;
        } catch (CharacterCodingException e) {
            return Charset.forName("windows-1252");
        }
    }

    private static String Taglia(String s) {
        String t = s.length() <= LUNGHEZZA_CELLA ? s : s.substring(0, LUNGHEZZA_CELLA) + "...";
        return t.replace('\n', ' ').replace('\r', ' ').trim();
    }

    private static String Riga(BufferedReader r) throws IOException {
        String s = r.readLine();
        return s == null ? null : s.replace("\uFEFF", "");
    }

    private static Anteprima Testo(BufferedReader r) throws IOException {
        StringBuilder s = new StringBuilder();
        String riga = Riga(r);
        for (int i = 0; riga != null && i < RIGHE; i++) {
            s.append(riga.length() > 20 * LUNGHEZZA_CELLA ? riga.substring(0, 20 * LUNGHEZZA_CELLA) + "..." : riga).append('\n');
            riga = Riga(r);
        }
        return new Anteprima(Tipo.TESTO, new String[0], List.of(), s.toString().stripTrailing(), 0, riga != null);
    }

    // ------------------------------------------------------------------------------------------------ CSV

    private static Anteprima Tabella(BufferedReader r) throws IOException {
        List<String> righe = new ArrayList<>();
        String riga = Riga(r);
        while (riga != null && righe.size() < RIGHE + 1) {
            //un campo fra virgolette può contenere degli a capo
            StringBuilder s = new StringBuilder(riga);
            for (int i = 0; i < RIGHE_UNITE && Virgolette(s) % 2 != 0; i++) {
                String altra = Riga(r);
                if (altra == null) break;
                s.append(' ').append(altra);
            }
            if (!s.toString().isBlank()) righe.add(s.toString());
            riga = Riga(r);
        }
        if (righe.isEmpty()) return new Anteprima(Tipo.TESTO, new String[0], List.of(), "", 0, false);
        String separatore = String.valueOf(Separatore(righe));
        List<String[]> campi = new ArrayList<>();
        for (String s : righe) campi.add(ImportazioneGenerica.splitCsvRispettoVirgolette(s, separatore));
        int colonne = Colonne(campi), testa = 0;
        while (testa < campi.size() - 1 && campi.get(testa).length < colonne) testa++;
        String[] titoli = new String[Math.min(COLONNE, colonne)];
        for (int c = 0; c < titoli.length; c++) titoli[c] = c < campi.get(testa).length ? Taglia(campi.get(testa)[c]) : "";
        List<String[]> dati = new ArrayList<>();
        for (String[] x : campi.subList(testa + 1, campi.size())) {
            String[] y = new String[titoli.length];
            for (int c = 0; c < y.length; c++) y[c] = c < x.length ? Taglia(x[c]) : "";
            dati.add(y);
        }
        return new Anteprima(Tipo.TABELLA, titoli, dati, "", testa, riga != null);
    }

    private static int Virgolette(CharSequence s) {
        return (int) s.chars().filter(c -> c == '"').count();
    }

    /** Il separatore che divide più righe nello stesso numero di campi. */
    private static char Separatore(List<String> righe) {
        char scelto = SEPARATORI[0];
        long migliore = -1;
        for (char c : SEPARATORI) {
            List<String[]> campi = new ArrayList<>();
            for (String s : righe.subList(0, Math.min(30, righe.size()))) campi.add(ImportazioneGenerica.splitCsvRispettoVirgolette(s, String.valueOf(c)));
            int colonne = Colonne(campi);
            long punti = colonne < 2 ? 0 : campi.stream().filter(x -> x.length == colonne).count() * 100 + Math.min(99, colonne);
            if (punti > migliore) {
                migliore = punti;
                scelto = c;
            }
        }
        return scelto;
    }

    /** Il numero di campi più frequente: le righe di intestazione prima della tabella ne hanno di solito meno. */
    private static int Colonne(List<String[]> campi) {
        Map<Integer, Integer> quante = new HashMap<>();
        for (String[] x : campi) quante.merge(x.length, 1, Integer::sum);
        return quante.entrySet().stream().max(Map.Entry.<Integer, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey())).orElseThrow().getKey();
    }

    // ------------------------------------------------------------------------------------------------ scarichi

    private static final String[] COLONNE_RICHIESTE = {"Ora", "Servizio", "Richiesta", "Righe ricevute"};

    /** Una riga per richiesta, vedi {@link DocumentiFonte#AggiungiAllaSessione}. Le risposte non si mostrano: si dice quante righe avevano. */
    private static Anteprima Richieste(BufferedReader r) throws IOException {
        DateTimeFormatter ora = DateTimeFormatter.ofPattern("HH:mm:ss");
        List<String[]> righe = new ArrayList<>();
        String riga = Riga(r);
        while (riga != null && righe.size() < RIGHE) {
            if (!riga.isBlank()) {
                String quando = "", servizio = "", richiesta = "";
                int ricevute = -1;
                try (JsonReader j = new JsonReader(new StringReader(riga))) {
                    j.beginObject();
                    while (j.hasNext()) {
                        switch (j.nextName()) {
                            case "ts" -> quando = Instant.ofEpochMilli(j.nextLong()).atZone(ZoneId.of("Europe/Rome")).format(ora);
                            case "script" -> servizio = j.nextString();
                            case "argomenti" -> richiesta = j.nextString();
                            case "risposta" -> ricevute = Righe(j, 0);
                            default -> j.skipValue();
                        }
                    }
                } catch (IOException | RuntimeException ex) {
                    //una riga scritta a metà (scarico interrotto): si mostra quello che se ne è letto
                    if (servizio.isEmpty()) servizio = "Riga illeggibile";
                }
                righe.add(new String[] {quando, Servizio(servizio, richiesta), Taglia(richiesta), ricevute < 0 ? "" : Principale_GestioneDocumentale.Numero(ricevute)});
            }
            riga = Riga(r);
        }
        return new Anteprima(Tipo.RICHIESTE, COLONNE_RICHIESTE, righe, "", 0, riga != null);
    }

    /** Per un explorer il nome del sito, che sta nell'indirizzo interrogato. */
    private static String Servizio(String script, String richiesta) {
        if (!"explorer".equals(script)) return Taglia(script);
        int a = richiesta.indexOf("://"), b = a < 0 ? -1 : richiesta.indexOf('/', a + 3);
        return a < 0 ? script : richiesta.substring(a + 3, b < 0 ? richiesta.length() : b);
    }

    /** Quante righe ha una risposta: gli elementi dell'elenco, o quelli di tutti gli elenchi che contiene. {@code -1} se non ha elenchi. */
    private static int Righe(JsonReader j, int livello) throws IOException {
        int n = -1;
        if (j.peek() == JsonToken.BEGIN_ARRAY) {
            n = 0;
            j.beginArray();
            while (j.hasNext()) {
                j.skipValue();
                n++;
            }
            j.endArray();
        } else if (j.peek() == JsonToken.BEGIN_OBJECT && livello < 3) {
            j.beginObject();
            while (j.hasNext()) {
                j.nextName();
                int k = Righe(j, livello + 1);
                if (k >= 0) n = Math.max(n, 0) + k;
            }
            j.endObject();
        } else {
            j.skipValue();
        }
        return n;
    }
}
