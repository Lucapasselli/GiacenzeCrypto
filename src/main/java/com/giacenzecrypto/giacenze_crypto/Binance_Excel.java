package com.giacenzecrypto.giacenze_crypto;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * L'esportazione delle transazioni di Binance scaricata in Excel invece che in CSV (01/01/2027): diventa le stesse righe del CSV, e da lì in poi la strada è una sola
 * ({@code Binance CSV.json}). Le colonne sono le stesse sette del CSV, sotto un'intestazione con il logo e i dati del titolare.
 *
 * <p>Da non perdere cambiando questa classe:</p>
 * <ul>
 * <li><b>nome, email e indirizzo del titolare non escono mai da qui</b>: le righe prima della tabella non si restituiscono, o finirebbero fra le righe scartate che
 *     l'utente può segnalare;</li>
 * <li>si legge solo quello che Binance ha scritto come testo. Un numero o una data di Excel nella tabella vuol dire che il file è stato modificato, e le cifre
 *     possono non essere più quelle: il file non si legge;</li>
 * <li>nel dubbio {@code null}, cioè «serve il CSV»: mai una parte delle righe.</li>
 * </ul>
 */
final class Binance_Excel {

    private Binance_Excel() {
    }

    /**
     * @param righe come nel CSV, la prima è l'intestazione
     * @param fuso  quello scritto nel file («Period(UTC+1)»), {@code null} se non c'è. È uno scostamento fisso, anche quando in Italia c'è l'ora legale
     */
    record Foglio(List<String> righe, String fuso) {
    }

    /** L'ordine delle colonne del CSV, che la configurazione legge per posizione. */
    private static final List<String> COLONNE = List.of("User ID", "Time", "Account", "Operation", "Coin", "Change", "Remark");

    /** @return {@code null} se non è l'esportazione delle transazioni di Binance in Excel, o se non si legge per intero */
    static Foglio Leggi(File file) {
        try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
            return Leggi(in);
        } catch (IOException ex) {
            return null;
        }
    }

    /** @param in deve saper tornare indietro ({@code mark}): se non è uno zip resta dov'era */
    static Foglio Leggi(InputStream in) throws IOException {
        in.mark(4);
        byte[] b = in.readNBytes(4);
        in.reset();
        if (b.length < 4 || b[0] != 'P' || b[1] != 'K' || b[2] != 3 || b[3] != 4) return null;
        //i testi in comune possono stare nello zip dopo i fogli che li usano
        Map<String, byte[]> fogli = new TreeMap<>(Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()));
        byte[] comuni = null;
        try {
            ZipInputStream z = new ZipInputStream(in);
            for (ZipEntry e; (e = z.getNextEntry()) != null;) {
                if (e.getName().equals("xl/sharedStrings.xml")) comuni = z.readAllBytes();
                else if (e.getName().matches("xl/worksheets/[^/]+\\.xml")) fogli.put(e.getName(), z.readAllBytes());
            }
            List<String> testi = comuni == null ? List.of() : Testi(comuni);
            List<String> righe = new ArrayList<>();
            String fuso = null;
            for (byte[] f : fogli.values()) {
                Tabella t = new Tabella(testi);
                if (!t.Leggi(f)) return null;
                if (t.righe.isEmpty()) continue;
                if (righe.isEmpty()) righe.add(String.join(",", COLONNE));
                righe.addAll(t.righe.subList(1, t.righe.size()));
                if (fuso != null && !fuso.equals(t.fuso)) return null;
                fuso = t.fuso;
            }
            return righe.isEmpty() ? null : new Foglio(righe, fuso);
        } catch (IOException | XMLStreamException | RuntimeException ex) {
            //uno zip o un foglio rovinato
            return null;
        }
    }

    private static XMLStreamReader Xml(byte[] b) throws XMLStreamException {
        XMLInputFactory f = XMLInputFactory.newDefaultFactory();
        f.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        f.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        return f.createXMLStreamReader(new ByteArrayInputStream(b));
    }

    private static List<String> Testi(byte[] xml) throws XMLStreamException {
        List<String> l = new ArrayList<>();
        XMLStreamReader x = Xml(xml);
        while (x.hasNext()) if (x.next() == XMLStreamConstants.START_ELEMENT && x.getLocalName().equals("si")) l.add(Testo(x, "si"));
        return l;
    }

    /** I pezzi di testo fino alla fine di {@code elemento}: uno solo, o uno per ogni formattazione. */
    private static String Testo(XMLStreamReader x, String elemento) throws XMLStreamException {
        StringBuilder s = new StringBuilder();
        while (x.hasNext()) {
            int e = x.next();
            if (e == XMLStreamConstants.END_ELEMENT && x.getLocalName().equals(elemento)) break;
            if (e == XMLStreamConstants.START_ELEMENT && x.getLocalName().equals("t")) s.append(x.getElementText());
        }
        return s.toString();
    }

    /** La tabella di un foglio: comincia dalla riga con i nomi delle colonne. */
    private static final class Tabella {
        private final List<String> testi;
        private final List<String> righe = new ArrayList<>();
        private String fuso;
        /** In quale colonna del foglio sta ognuna di {@link #COLONNE}, {@code null} prima dell'intestazione. */
        private String[] dove;
        private boolean qualcosa;

        Tabella(List<String> testi) {
            this.testi = testi;
        }

        /** @return {@code false} se il foglio ha un contenuto che non si sa leggere. Un foglio vuoto va bene */
        boolean Leggi(byte[] xml) throws XMLStreamException {
            XMLStreamReader x = Xml(xml);
            Map<String, String> riga = new HashMap<>();
            while (x.hasNext()) {
                int e = x.next();
                if (e == XMLStreamConstants.START_ELEMENT && x.getLocalName().equals("c")) {
                    String colonna = x.getAttributeValue(null, "r").replaceAll("\\d", ""), tipo = x.getAttributeValue(null, "t");
                    String v = Cella(x, tipo);
                    if (v == null) return false;
                    if (!v.isEmpty()) riga.put(colonna, v);
                } else if (e == XMLStreamConstants.END_ELEMENT && x.getLocalName().equals("row")) {
                    if (!riga.isEmpty()) Riga(riga);
                    riga.clear();
                }
            }
            return dove != null || !qualcosa;
        }

        /** @return il testo della cella, vuoto se non ne ha, {@code null} se nella tabella c'è un valore che non è testo */
        private String Cella(XMLStreamReader x, String tipo) throws XMLStreamException {
            StringBuilder s = new StringBuilder();
            while (x.hasNext()) {
                int e = x.next();
                if (e == XMLStreamConstants.END_ELEMENT && x.getLocalName().equals("c")) break;
                if (e != XMLStreamConstants.START_ELEMENT) continue;
                if (x.getLocalName().equals("is")) s.append(Testo(x, "is"));
                else if (x.getLocalName().equals("v")) {
                    String v = x.getElementText();
                    if ("s".equals(tipo)) s.append(testi.get(Integer.parseInt(v.trim())));
                    else if ("str".equals(tipo) || dove == null) s.append(v);
                    else if (!v.isBlank()) return null;
                }
            }
            return s.toString().replaceAll("\\s+", " ").trim();
        }

        private void Riga(Map<String, String> riga) {
            qualcosa = true;
            if (dove == null) {
                riga.values().forEach(this::Fuso);
                dove = Intestazione(riga);
                if (dove != null) righe.add(String.join(",", COLONNE));
                return;
            }
            righe.add(Arrays.stream(dove).map(d -> Campo(riga.getOrDefault(d, ""))).collect(Collectors.joining(",")));
        }

        /** «Period(UTC+1)» sopra la tabella, o «Time(UTC+1)» nell'intestazione, che viene dopo e vince. */
        private void Fuso(String cella) {
            if (!cella.endsWith(")")) return;
            String f = ImportazioneGenerica.estraiFusoDaRigaIntestazione(cella.substring(0, cella.length() - 1), "(");
            if (f != null) fuso = f;
        }

        private static String Campo(String v) {
            String s = v.replace("\"", "");
            return s.contains(",") ? "\"" + s + "\"" : s;
        }

        /** @return dove stanno le colonne, {@code null} se la riga non è l'intestazione della tabella */
        private static String[] Intestazione(Map<String, String> riga) {
            String[] d = new String[COLONNE.size()];
            for (Map.Entry<String, String> c : riga.entrySet()) {
                //«User_ID» e «UTC_Time» sono i nomi dei file più vecchi
                String n = c.getValue().replaceAll("\\(.*", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "").replace("utctime", "time");
                for (int i = 0; i < d.length; i++) if (n.equals(COLONNE.get(i).toLowerCase(Locale.ROOT).replace(" ", ""))) d[i] = c.getKey();
            }
            for (String x : d) if (x == null) return null;
            return d;
        }
    }
}
