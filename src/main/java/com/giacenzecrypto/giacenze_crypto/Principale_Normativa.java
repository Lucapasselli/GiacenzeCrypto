package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_NormativaVista.Pezzo;
import java.awt.Desktop;
import java.awt.Window;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Logica operativa del tab "Normative": legge il catalogo da {@code Normativa/fonti.csv},
 * orchestra l'aggiornamento dal repository GitHub, estrae e tiene in cache il testo dei documenti,
 * apre una copia del file o la fonte ufficiale in browser. Atti, ricerca e confronti sono in
 * {@link Principale_NormativaVista}.
 *
 * <p>Sul modello di {@link Principale_DocumentiFonte}: metodi {@code public static}, nessun campo
 * Swing, nessun riferimento a {@link Principale}. La parte grafica resta in
 * {@link GUI_Normativa_Pannello}.
 */
public class Principale_Normativa {

    /**
     * Cartella di primo livello sotto {@code Normativa/} (due livelli sotto {@code Leggi/}, dove
     * "originale"/"estratti"/"consolidato" sono la distinzione che conta) -> etichetta leggibile
     * della categoria. Le sei chiavi sono le cartelle descritte in {@code Normativa/README.md}.
     */
    private static final Map<String, String> ETICHETTE_CATEGORIA = new LinkedHashMap<>();
    static {
        ETICHETTE_CATEGORIA.put("Leggi/Originale", "Leggi — testo originale");
        ETICHETTE_CATEGORIA.put("Leggi/Estratti", "Leggi — estratti");
        ETICHETTE_CATEGORIA.put("Leggi/Consolidato", "Leggi — consolidato");
        ETICHETTE_CATEGORIA.put("Prassi_AgenziaEntrate", "Prassi Agenzia delle Entrate");
        ETICHETTE_CATEGORIA.put("Istruzioni_Dichiarazioni", "Istruzioni dichiarazioni");
        ETICHETTE_CATEGORIA.put("ISEE_DSU", "ISEE / DSU");
    }

    /** @return l'etichetta di categoria del percorso, o la cartella stessa se non mappata */
    public static String Categoria(String percorso) {
        String[] parti = percorso.split("/");
        String chiave = (parti.length > 1 && "Leggi".equals(parti[0])) ? parti[0] + "/" + parti[1] : parti[0];
        return ETICHETTE_CATEGORIA.getOrDefault(chiave, chiave);
    }

    // ------------------------------------------------------------------ catalogo (fonti.csv)

    /**
     * Legge {@code Normativa/fonti.csv} e lo converte nel catalogo dei documenti.
     * @return il catalogo, vuoto se {@code Normativa/} non è (ancora) stato scaricato o il file manca
     */
    public static List<DocumentoNormativa> LeggiCatalogo() {
        List<DocumentoNormativa> risultato = new ArrayList<>();
        Path file = Paths.get(VarStatiche.getCartella_Normativa(), "fonti.csv");
        if (!Files.exists(file)) {
            return risultato;
        }
        try (BufferedReader br = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String intestazione = br.readLine();
            if (intestazione == null) {
                return risultato;
            }
            String riga;
            while ((riga = br.readLine()) != null) {
                if (riga.isBlank()) {
                    continue;
                }
                List<String> c = ParsaRigaCSV(riga);
                //11 colonne: file;tipo;titolo;autorita;identificativo;data_documento;argomenti;url;scaricato_il;sha256;byte
                if (c.size() < 11) {
                    continue;
                }
                String percorso = c.get(0);
                risultato.add(new DocumentoNormativa(
                        percorso, c.get(1), c.get(2), c.get(3), c.get(4),
                        ParsaData(c.get(5)), ParsaArgomenti(c.get(6)), c.get(7), c.get(9),
                        Categoria(percorso), ParsaData(c.get(8))));
            }
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return risultato;
    }

    private static LocalDate ParsaData(String valore) {
        if (valore == null || valore.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(valore.trim());
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private static List<String> ParsaArgomenti(String valore) {
        List<String> risultato = new ArrayList<>();
        if (valore == null || valore.isBlank()) {
            return risultato;
        }
        for (String a : valore.split(",")) {
            String t = a.trim();
            if (!t.isEmpty()) {
                risultato.add(t);
            }
        }
        return risultato;
    }

    /**
     * Un piccolo parser CSV a mano: {@code fonti.csv} è scritto da Python {@code csv.writer} con
     * delimitatore {@code ;} e virgolette per i soli campi che contengono il delimitatore (oggi solo
     * l'{@code url} dei consolidati, che elenca più file separati da {@code "; "}). Niente a che
     * vedere con il formato di {@code movimenti.crypto.db}, che invece non cita mai il delimitatore
     * e per questo può usare uno split ingenuo.
     */
    private static List<String> ParsaRigaCSV(String riga) {
        List<String> campi = new ArrayList<>();
        StringBuilder corrente = new StringBuilder();
        boolean inQuote = false;
        for (int i = 0; i < riga.length(); i++) {
            char c = riga.charAt(i);
            if (inQuote) {
                if (c == '"') {
                    if (i + 1 < riga.length() && riga.charAt(i + 1) == '"') {
                        corrente.append('"');
                        i++;
                    } else {
                        inQuote = false;
                    }
                } else {
                    corrente.append(c);
                }
            } else if (c == '"') {
                inQuote = true;
            } else if (c == ';') {
                campi.add(corrente.toString());
                corrente.setLength(0);
            } else {
                corrente.append(c);
            }
        }
        campi.add(corrente.toString());
        return campi;
    }

    // ------------------------------------------------------------------ aggiornamento da GitHub

    /**
     * Scarica/aggiorna {@code Normativa/} dal repository GitHub, con la finestra di attesa
     * {@link Download}. Quello che è andato bene lo racconta la pagina: qui si avvisa solo di quello
     * che non è riuscito.
     *
     * @param owner finestra a cui agganciare l'attesa e i messaggi
     * @return il riepilogo dell'operazione, o {@code null} se si è fermata per un errore
     */
    static Funzioni.RisultatoNormativa Aggiorna(Window owner) {
        Download dow = new Download();
        dow.Titolo("Normative");
        dow.SetLabel("Confronto l'archivio con quello su GitHub.");
        dow.setIndeterminate(true);
        dow.setLocationRelativeTo(owner);
        AtomicReference<Funzioni.RisultatoNormativa> esito = new AtomicReference<>();
        dow.EseguiBloccante(() -> esito.set(Funzioni.AggiornamentoNormativaDaRepository((fatti, quanti) -> {
            if (fatti == 0) {
                dow.setIndeterminate(false);
                dow.SetMassimo(quanti);
                dow.SetLabel("Scarico i documenti nuovi o cambiati.");
            }
            dow.SetAvanzamento(fatti);
            dow.SetMessaggioAvanzamento(fatti + " di " + quanti);
        }, () -> Principale.InterrompiCiclo)), "l'aggiornamento delle normative", owner);
        Funzioni.RisultatoNormativa r = esito.get();
        String avviso = r == null ? "" : Avviso(r);
        if (!avviso.isEmpty()) Messaggi.WarningMessage("Normative", r.riuscito() ? "Mancano dei documenti" : "Non riesco a leggere l'archivio", avviso, owner);
        return r;
    }

    /** Che cosa non è riuscito, vuoto se niente (B64): un file che manca si dice sempre, anche se gli altri ci sono. */
    static String Avviso(Funzioni.RisultatoNormativa r) {
        if (!r.riuscito()) return "GitHub non risponde.<br>I documenti già scaricati restano come sono.";
        int n = r.falliti().size();
        String perche = "<br>Riprova più tardi con «Aggiorna da GitHub», riparte da quelli che mancano.";
        if (r.interrotto()) return "L'aggiornamento è stato fermato." + perche;
        return n == 0 ? "" : (n == 1 ? "Un documento non si è potuto scaricare o salvare." : n + " documenti non si sono potuti scaricare o salvare.") + perche + "<br>Il dettaglio è nel log.";
    }

    // ------------------------------------------------------------------ apertura file/url

    /**
     * Apre una copia del documento con l'applicazione predefinita del sistema. Un XML Akoma Ntoso e
     * un estratto in Markdown non sono fatti per essere letti così (B66): diventano prima una pagina
     * HTML in {@code Temporanei/}, ed è quella copia ad essere aperta.
     */
    public static void ApriCopia(DocumentoNormativa d, Window owner) {
        if (d == null) {
            return;
        }
        File file = new File(VarStatiche.getCartella_Normativa(), d.percorso());
        if (!file.exists()) {
            Messaggi.WarningMessage("File non trovato",
                    "Il documento non è su questo computer.<br>Si scarica con «Aggiorna da GitHub».", owner);
            return;
        }
        File daAprire = file;
        if (!d.percorso().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            File leggibile = PreparaLeggibile(d, file);
            if (leggibile != null) {
                daAprire = leggibile;
            }
        }
        try {
            Desktop.getDesktop().open(daAprire);
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            Messaggi.WarningMessage("Impossibile aprire il file", ex.getMessage(), owner);
        }
    }

    /**
     * Converte l'XML, o un estratto, in una pagina HTML autosufficiente in {@code Temporanei/} (nessun link a
     * risorse esterne: l'installazione locale non ha lo {@code stile.css} del sito), con
     * l'intestazione del documento (titolo/identificativo/autorità) e il corpo reso leggibile da
     * {@link #EstraiXmlLeggibile} o da {@link #MarkdownInHtml}. {@code Desktop.getDesktop().open()} la apre con il browser
     * predefinito del sistema, che è l'associazione normale per {@code .html}. Copia di comodo:
     * {@code Temporanei/} è svuotata automaticamente.
     *
     * @return il file HTML, {@code null} se la conversione fallisce (in quel caso si apre il file com'è)
     */
    static File PreparaLeggibile(DocumentoNormativa d, File file) {
        try {
            boolean xml = file.getName().toLowerCase(Locale.ROOT).endsWith(".xml");
            String corpo = xml ? EstraiXmlLeggibile(file) : MarkdownInHtml(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            File cartella = new File(VarStatiche.getCartella_Temporanei());
            if (!cartella.exists()) {
                cartella.mkdirs();
            }
            String nomeBase = file.getName().replaceFirst("(?i)\\.(xml|md)$", "");
            File out = new File(cartella, nomeBase + ".html");
            Files.writeString(out.toPath(), ComponiPaginaLeggibile(d, corpo, xml), StandardCharsets.UTF_8);
            return out;
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            return null;
        }
    }

    /**
     * Pagina HTML autosufficiente per {@link #PreparaLeggibile}: stile inline (nessun file
     * esterno), con colori fissi. Il sito ha la sua, con lo stesso corpo e le variabili del suo tema.
     */
    private static String ComponiPaginaLeggibile(DocumentoNormativa d, String corpoHtml, boolean xml) {
        return """
                <!DOCTYPE html>
                <html lang="it">
                <head>
                <meta charset="UTF-8">
                <title>%s — Giacenze Crypto</title>
                <style>
                  body { margin:0; font-family:"Segoe UI","Noto Sans",Arial,sans-serif; background:#ffffff; color:#1a1a1a; }
                  .pagina-leggibile { max-width:760px; margin:0 auto; padding:40px 24px 80px; }
                  .pagina-leggibile h1 { font-size:1.5rem; margin:0 0 10px; }
                  .pagina-leggibile .meta-doc { color:#5a5a52; font-size:0.9rem; margin:0 0 6px; }
                  .pagina-leggibile .avviso-conversione { background:#f7f7f2; border:1px solid #ddd; border-left:4px solid #8a8a1f; border-radius:6px; padding:14px 18px; font-size:0.85rem; color:#5a5a52; margin:20px 0 28px; }
                  .corpo-testo { font-size:0.98rem; line-height:1.7; }
                  .corpo-testo p { margin:0 0 14px; }
                  .intestazione-atto { margin-bottom:32px; padding-bottom:20px; border-bottom:1px solid #ddd; }
                  .intestazione-atto .tipo-atto { margin:0 0 6px; font-weight:700; text-transform:uppercase; letter-spacing:0.03em; font-size:0.85rem; color:#6b6b16; }
                  .intestazione-atto .titolo-atto { margin:0; font-size:1.1rem; color:#5a5a52; font-style:italic; }
                  .formula-preambolo { text-align:center; font-style:italic; color:#5a5a52; margin:0 0 10px; }
                  .titolo-struttura { font-size:1.25rem; color:#6b6b16; margin:36px 0 16px; padding-bottom:8px; border-bottom:2px solid #ddd; }
                  .articolo { margin:28px 0; padding-top:20px; border-top:1px solid #ddd; }
                  .articolo:first-child { border-top:none; padding-top:0; }
                  .titolo-articolo, .titolo-articolo-allegato { font-size:1.05rem; margin:0 0 14px; font-weight:700; }
                  .comma { display:flex; gap:10px; margin:0 0 12px; align-items:baseline; }
                  .comma .numero-comma { flex:0 0 auto; font-weight:700; color:#6b6b16; font-size:0.88rem; min-width:1.6em; }
                  .comma > *:not(.numero-comma) { flex:1 1 auto; min-width:0; }
                  .comma p { margin:0 0 8px; }
                  .comma p:last-child { margin-bottom:0; }
                  .elenco-normativo { margin:8px 0 12px 1.8em; }
                  .punto-elenco { display:flex; gap:10px; margin:0 0 8px; align-items:baseline; }
                  .punto-elenco .numero-punto { flex:0 0 auto; font-weight:700; color:#5a5a52; min-width:1.6em; }
                  .punto-elenco p { margin:0; }
                  .nota-atto { font-size:0.85rem; color:#5a5a52; background:#f7f7f2; border-left:3px solid #ddd; padding:10px 14px; margin:0 0 20px; }
                </style>
                </head>
                <body>
                <div class="pagina-leggibile">
                  <h1>%s</h1>
                  <p class="meta-doc">%s</p>
                  <p class="meta-doc">%s</p>
                  <div class="avviso-conversione">%s A scopo di consultazione, non sostituisce il testo ufficiale.</div>
                  <div class="corpo-testo">%s</div>
                </div>
                </body>
                </html>
                """.formatted(EscapeHtml(d.titolo()), EscapeHtml(d.titolo()),
                EscapeHtml(d.autorita() == null ? "" : d.autorita()),
                EscapeHtml(d.identificativo() == null ? "" : d.identificativo()),
                xml ? "Versione resa leggibile dal documento XML originale (struttura di articoli e commi ricostruita dai tag)." : "Estratto preparato per questo archivio dal testo ufficiale.",
                corpoHtml);
    }

    /** Quello che c'è negli estratti e niente di più: titoli, citazioni, elenchi e grassetti. */
    static String MarkdownInHtml(String s) {
        StringBuilder b = new StringBuilder();
        boolean elenco = false;
        for (String r : s.split("\n")) {
            String t = EscapeHtml(r.strip()).replaceAll("\\*\\*(.+?)\\*\\*", "<b>$1</b>").replaceAll("`(.+?)`", "<code>$1</code>").replaceAll("&lt;(/?sub)&gt;", "<$1>");
            boolean voce = t.startsWith("- ");
            if (elenco != voce && !t.isEmpty()) {
                b.append(voce ? "<div class=\"elenco-normativo\">" : "</div>");
                elenco = voce;
            }
            if (t.isEmpty() || t.startsWith("# ")) continue;
            if (t.startsWith("### ")) b.append("<h3 class=\"titolo-articolo\">").append(t.substring(4)).append("</h3>");
            else if (t.startsWith("## ")) b.append("<h2 class=\"titolo-struttura\">").append(t.substring(3)).append("</h2>");
            else if (t.startsWith("&gt;")) b.append("<p class=\"nota-atto\">").append(t.substring(4).strip()).append("</p>");
            else b.append("<p>").append(voce ? t.substring(2) : t).append("</p>");
        }
        //le righe di una citazione stanno in un riquadro solo
        return b.append(elenco ? "</div>" : "").toString().replace("</p><p class=\"nota-atto\">", "<br>");
    }

    /** @return {@code true} se {@link DocumentoNormativa#url()} è un indirizzo apribile in browser */
    public static boolean UrlApribile(DocumentoNormativa d) {
        return d != null && d.url() != null
                && (d.url().startsWith("http://") || d.url().startsWith("https://"));
    }

    /** Apre la fonte ufficiale nel browser predefinito, per confrontare il testo con l'originale. */
    public static void ApriFonteUfficiale(DocumentoNormativa d, Window owner) {
        if (!UrlApribile(d)) {
            return;
        }
        try {
            Desktop.getDesktop().browse(new URI(d.url()));
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            Messaggi.WarningMessage("Impossibile aprire l'indirizzo", ex.getMessage(), owner);
        }
    }

    // ------------------------------------------------------------------ testo da leggere e da cercare

    /** Cambia quando cambia il modo di leggere i file: i testi tenuti prima non valgono più, e si rileggono una volta. */
    private static final String FORMATO = "p2:";

    /** Con quale impronta si tiene il testo: la colonna del database è lunga quanto uno sha256. */
    static String Impronta(DocumentoNormativa d) {
        return FORMATO + d.sha256().substring(0, Math.min(60, d.sha256().length()));
    }

    /**
     * Il testo del documento diviso in articoli o pagine, dalla cache {@code NORMATIVA_TESTO} se il file non è cambiato (lo sha sta in {@code fonti.csv}), altrimenti letto adesso e messo in
     * cache. Fa I/O (file e database): da chiamare fuori dall'EDT.
     *
     * @return vuoto se il file manca o non si legge
     */
    static List<Pezzo> Pezzi(DocumentoNormativa d) {
        if (d.sha256() == null || d.sha256().isBlank()) return List.of();
        if (Impronta(d).equalsIgnoreCase(DatabaseH2.NormativaTesto_LeggiSha(d.percorso()))) {
            String testo = DatabaseH2.NormativaTesto_Leggi(d.percorso());
            if (testo != null) return Principale_NormativaVista.DaCache(testo);
        }
        File file = new File(VarStatiche.getCartella_Normativa(), d.percorso());
        if (!file.exists()) return List.of();
        try {
            byte[] contenuto = Files.readAllBytes(file.toPath());
            List<Pezzo> l = Leggi(d.percorso(), contenuto, file);
            //un aggiornamento riuscito a metà lascia il file di prima con l'impronta nuova: in cache ci resterebbe per sempre
            if (d.sha256().equalsIgnoreCase(Dichiarazioni.Sha256(contenuto))) DatabaseH2.NormativaTesto_Scrivi(d.percorso(), Impronta(d), Principale_NormativaVista.PerCache(l));
            return l;
        } catch (Exception | LinkageError ex) {
            //LinkageError: un PDF cifrato con AES, che OpenPDF decifra con bouncycastle, non incluso nel
            //programma. Quel documento resta fuori dalla ricerca invece di fermarla.
            LoggerGC.ScriviErrore(ex);
            return List.of();
        }
    }

    /** Legge un documento e lo mette in cache, se non c'è già. */
    static void PreparaTesto(DocumentoNormativa d) {
        if (d.sha256() != null && !Impronta(d).equalsIgnoreCase(DatabaseH2.NormativaTesto_LeggiSha(d.percorso()))) Pezzi(d);
    }

    /** Il testo di un file, senza cache. Lo chiama anche chi prepara i dati della pagina Normative del sito. */
    static List<Pezzo> Leggi(String percorso, byte[] contenuto, File file) throws Exception {
        String nome = percorso.toLowerCase(Locale.ROOT);
        if (nome.endsWith(".xml")) return Principale_NormativaVista.DaHtml(EstraiXmlLeggibile(file));
        if (nome.endsWith(".md") || nome.endsWith(".txt")) return Principale_NormativaVista.DaMarkdown(new String(contenuto, StandardCharsets.UTF_8));
        List<Pezzo> l = new ArrayList<>();
        //Si passa il byte[] e non il percorso: su Windows il file mappato in memoria resterebbe bloccato fino al GC
        if (nome.endsWith(".pdf")) {
            List<String> pagine = LettorePdf.Pagine(contenuto);
            //una scansione ha solo la filigrana, uguale in ogni pagina: non è testo da leggere né da cercare
            if (pagine.size() > 2 && pagine.stream().map(p -> p.replaceAll("\\s+", "")).distinct().count() == 1) return l;
            for (String p : pagine) l.add(Principale_NormativaVista.Pagina(l.size() + 1, p));
        }
        return l;
    }

    private static void RaccogliTesto(Node nodo, StringBuilder sb) {
        if (nodo.getNodeType() == Node.TEXT_NODE) {
            String v = nodo.getNodeValue();
            if (v != null && !v.isBlank()) {
                sb.append(v.trim()).append(' ');
            }
        }
        NodeList figli = nodo.getChildNodes();
        for (int i = 0; i < figli.getLength(); i++) {
            RaccogliTesto(figli.item(i), sb);
        }
    }

    /**
     * Il testo di un atto come si legge, senza le note di Normattiva sulle modifiche ({@code meta}): lo usano la copia da aprire, la pagina e la ricerca, che così non trova parole che poi
     * non si vedono (B65). Usa la struttura reale del documento (docType/docTitle nell'intestazione, capitoli e articoli come titoli, i
     * commi come paragrafi numerati — {@link #RenderNodo}). Lo usa anche chi prepara i dati della pagina
     * Normative del sito. Se il render strutturato non produce nulla (variante di schema
     * non prevista) ripiega su {@link #RaccogliTestoLeggibile}, l'euristica "un elemento, una riga"
     * che non richiede capire lo schema — verificata leggibile su un vero atto.
     *
     * @return un frammento HTML (non un documento completo): lo compone {@link #ComponiPaginaLeggibile}
     */
    static String EstraiXmlLeggibile(File file) throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        Document doc = dbf.newDocumentBuilder().parse(file);

        String strutturato = RenderNodo(doc.getDocumentElement());
        if (strutturato != null && !strutturato.isBlank()) {
            return DividiAllegati(strutturato);
        }

        StringBuilder sb = new StringBuilder();
        RaccogliTestoLeggibile(doc, sb);
        String testo = sb.toString()
                .replaceAll("[ \\t]+\\n", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .strip();
        StringBuilder fallback = new StringBuilder();
        for (String riga : testo.split("\n")) {
            String r = riga.strip();
            if (!r.isEmpty()) {
                fallback.append("<p>").append(EscapeHtml(r)).append("</p>");
            }
        }
        return fallback.toString();
    }

    private static final Pattern ARTICOLO_ALLEGATO = Pattern.compile("(?s)<p>\\s*ART\\.\\s*(\\d+(?:-[a-z]+)*)\\s+(.*?)</p>"),
            //il titolo finisce dove comincia l'articolo di origine fra parentesi, o il primo comma
            FINE_TITOLO = Pattern.compile("[\\s(]*\\(\\s*(?:articol|art\\.|comm)|\\s(?:\\(\\()?1\\.\\s"), NUOVA_RIGA = Pattern.compile("(?<=[.;:)])\\s(?=(?:\\(\\()?\\d{1,3}(?:-[a-z]+)?\\. ?(?:\\(\\()?[A-Z(])|(?<=[;:])\\s(?=(?:\\(\\()?[a-z](?:-[a-z]+)?\\) )");

    /**
     * Un testo unico è l'allegato di un decreto, e Normattiva dà ogni suo articolo in un paragrafo solo. Qui diventano articoli, con i commi e le lettere a capo. Lavora
     * sull'HTML di {@link #RenderNodo}, dove l'allegato è un paragrafo come gli altri.
     */
    static String DividiAllegati(String html) {
        return ARTICOLO_ALLEGATO.matcher(html).replaceAll(m -> {
            String t = m.group(2).replaceAll("\\s+", " ").strip();
            Matcher f = FINE_TITOLO.matcher(t);
            int fine = f.find() && f.start() < 400 ? f.start() : 0;
            String titolo = t.substring(0, fine).replace("((", "").replace("))", "").replaceAll("^[ (]+|[ .]+$", "").strip();
            return Matcher.quoteReplacement("<div class=\"articolo\"><h3 class=\"titolo-articolo-allegato\">Art. " + m.group(1) + ". " + titolo + "</h3><p>"
                    + String.join("</p><p>", NUOVA_RIGA.split(t.substring(fine).strip())) + "</p></div>");
        });
    }

    private static void RaccogliTestoLeggibile(Node nodo, StringBuilder sb) {
        if (nodo.getNodeType() == Node.TEXT_NODE) {
            String v = nodo.getNodeValue();
            if (v != null && !v.isBlank()) {
                sb.append(v.trim()).append(' ');
            }
            return;
        }
        NodeList figli = nodo.getChildNodes();
        for (int i = 0; i < figli.getLength(); i++) {
            RaccogliTestoLeggibile(figli.item(i), sb);
        }
        if (nodo.getNodeType() == Node.ELEMENT_NODE) {
            sb.append('\n');
        }
    }

    // ------------------------------------------------------------------ XML -> HTML strutturato

    private static final Set<String> TAG_CONTENITORE = Set.of("akomaNtoso", "act", "bill", "doc");
    private static final Set<String> TAG_STRUTTURA = Set.of("part", "book", "title", "chapter", "section", "subsection");
    private static final Set<String> ESCLUDI_NUM = Set.of("num");
    private static final Set<String> ESCLUDI_NUM_HEADING = Set.of("num", "heading");

    /**
     * Traduce ricorsivamente un elemento Akoma Ntoso in HTML, un tag alla volta. I nomi di classe CSS
     * li usano anche lo stile delle pagine del sito e {@link Principale_NormativaVista#DaHtml}. I file del repository non usano un prefisso di
     * namespace sugli elementi (verificato: {@code <article>}, non {@code <akn:article>}), quindi
     * {@link Element#getTagName()} è già il nome locale e non serve un parser namespace-aware.
     *
     * <p>{@code meta} è escluso deliberatamente: contiene lo storico delle modifiche (fino a
     * centinaia di KB su un testo come il TUIR) e non porterebbe nulla di leggibile prima del
     * titolo vero.
     */
    static String RenderNodo(Element el) {
        String tag = el.getTagName();

        if ("meta".equals(tag)) {
            return "";
        }
        if (TAG_CONTENITORE.contains(tag)) {
            return RenderFigli(el, Set.of());
        }
        if ("preface".equals(tag)) {
            String numero = TestoDiretto(FiglioDiretto(el, "docNumber"));
            String etichetta = Stream.of(
                            TestoDiretto(FiglioDiretto(el, "docType")),
                            TestoDiretto(FiglioDiretto(el, "docDate")),
                            numero.isEmpty() ? "" : "n. " + numero)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.joining(" "));
            String titolo = TestoCompleto(FiglioDiretto(el, "docTitle"));
            StringBuilder out = new StringBuilder("<div class=\"intestazione-atto\">");
            if (!etichetta.isEmpty()) {
                out.append("<p class=\"tipo-atto\">").append(EscapeHtml(etichetta)).append("</p>");
            }
            if (!titolo.isEmpty()) {
                out.append("<p class=\"titolo-atto\">").append(EscapeHtml(titolo)).append("</p>");
            }
            out.append("</div>");
            NodeList note = el.getElementsByTagName("authorialNote");
            for (int i = 0; i < note.getLength(); i++) {
                out.append(RenderNodo((Element) note.item(i)));
            }
            return out.toString();
        }
        if ("preamble".equals(tag)) {
            StringBuilder out = new StringBuilder();
            NodeList formule = el.getElementsByTagName("formula");
            for (int i = 0; i < formule.getLength(); i++) {
                String t = TestoCompleto((Element) formule.item(i));
                if (!t.isEmpty()) {
                    out.append("<p class=\"formula-preambolo\">").append(EscapeHtml(t)).append("</p>");
                }
            }
            return out.toString();
        }
        if ("body".equals(tag) || "intro".equals(tag) || "content".equals(tag)) {
            return RenderFigli(el, Set.of());
        }
        if (TAG_STRUTTURA.contains(tag)) {
            String num = TestoDiretto(FiglioDiretto(el, "num"));
            String heading = TestoCompleto(FiglioDiretto(el, "heading"));
            String titolo = Stream.of(num, heading).filter(s -> !s.isEmpty()).collect(Collectors.joining(" — "));
            String intestazione = titolo.isEmpty() ? "" : "<h2 class=\"titolo-struttura\">" + EscapeHtml(titolo) + "</h2>";
            return intestazione + RenderFigli(el, ESCLUDI_NUM_HEADING);
        }
        if ("article".equals(tag)) {
            String num = TestoDiretto(FiglioDiretto(el, "num"));
            String heading = TestoCompleto(FiglioDiretto(el, "heading"));
            String titolo = Stream.of(num, heading).filter(s -> !s.isEmpty()).collect(Collectors.joining(" "));
            StringBuilder out = new StringBuilder("<div class=\"articolo\">");
            if (!titolo.isEmpty()) {
                out.append("<h3 class=\"titolo-articolo\">").append(EscapeHtml(titolo)).append("</h3>");
            }
            out.append(RenderFigli(el, ESCLUDI_NUM_HEADING));
            out.append("</div>");
            return out.toString();
        }
        if ("paragraph".equals(tag) || "alinea".equals(tag)) {
            String num = TestoDiretto(FiglioDiretto(el, "num"));
            String corpo = RenderFigli(el, ESCLUDI_NUM);
            if (corpo.isBlank()) {
                return "";
            }
            String prefisso = num.isEmpty() ? "" : "<span class=\"numero-comma\">" + EscapeHtml(num) + "</span>";
            return "<div class=\"comma\">" + prefisso + corpo + "</div>";
        }
        if ("point".equals(tag)) {
            String num = TestoDiretto(FiglioDiretto(el, "num"));
            String corpo = RenderFigli(el, ESCLUDI_NUM);
            if (corpo.isBlank()) {
                return "";
            }
            String prefisso = num.isEmpty() ? "" : "<span class=\"numero-punto\">" + EscapeHtml(num) + "</span>";
            return "<div class=\"punto-elenco\">" + prefisso + corpo + "</div>";
        }
        if ("list".equals(tag)) {
            return "<div class=\"elenco-normativo\">" + RenderFigli(el, Set.of()) + "</div>";
        }
        if ("authorialNote".equals(tag)) {
            String t = TestoCompleto(el);
            return t.isEmpty() ? "" : "<p class=\"nota-atto\">" + EscapeHtml(t) + "</p>";
        }
        if ("p".equals(tag)) {
            String t = TestoCompleto(el);
            return t.isEmpty() ? "" : "<p>" + EscapeHtml(t) + "</p>";
        }
        if ("num".equals(tag) || "heading".equals(tag)) {
            return ""; // gestiti dal genitore; se raggiunti qui non c'è niente da fare
        }
        // Tag non censiti sopra (varianti non ancora viste): si scende comunque nei figli, così il
        // testo non sparisce mai — solo la formattazione speciale manca finché non si aggiunge un caso.
        return RenderFigli(el, Set.of());
    }

    private static String RenderFigli(Element el, Set<String> escludi) {
        StringBuilder sb = new StringBuilder();
        NodeList figli = el.getChildNodes();
        for (int i = 0; i < figli.getLength(); i++) {
            Node n = figli.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE) {
                Element f = (Element) n;
                if (!escludi.contains(f.getTagName())) {
                    sb.append(RenderNodo(f));
                }
            }
        }
        return sb.toString();
    }

    /** Primo figlio diretto con questo nome, altrimenti il primo discendente — come {@code el.find()}/{@code .//} in Python. */
    private static Element FiglioDiretto(Element el, String nome) {
        if (el == null) {
            return null;
        }
        NodeList figli = el.getChildNodes();
        for (int i = 0; i < figli.getLength(); i++) {
            Node n = figli.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE && nome.equals(((Element) n).getTagName())) {
                return (Element) n;
            }
        }
        NodeList discendenti = el.getElementsByTagName(nome);
        return discendenti.getLength() > 0 ? (Element) discendenti.item(0) : null;
    }

    /** Solo il testo dei nodi di testo diretti (non dei discendenti), spazi collassati. */
    private static String TestoDiretto(Element el) {
        if (el == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        NodeList figli = el.getChildNodes();
        for (int i = 0; i < figli.getLength(); i++) {
            Node n = figli.item(i);
            if (n.getNodeType() == Node.TEXT_NODE) {
                String v = n.getNodeValue();
                if (v != null && !v.isBlank()) {
                    sb.append(v.trim()).append(' ');
                }
            }
        }
        return sb.toString().strip();
    }

    /** Tutto il testo del sottoalbero (equivalente a {@code el.itertext()}), spazi collassati. */
    private static String TestoCompleto(Element el) {
        if (el == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        RaccogliTesto(el, sb);
        return sb.toString().strip();
    }

    /** Neutralizza i caratteri che romperebbero il markup HTML generato. */
    private static String EscapeHtml(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    // ------------------------------------------------------------------ ricerca per estremi

    /**
     * Tipo di atto, nell'ordine di prova (il primo che combacia vince). Il CSV distingue solo
     * ufficiale/derivato: il tipo si ricava dagli estremi.
     */
    private static final List<Map.Entry<Pattern, String>> TIPI_ATTO = List.of(
            Map.entry(Pattern.compile("^(Allegato \\d+ al )?Provvedimento", Pattern.CASE_INSENSITIVE), "Provvedimento"),
            Map.entry(Pattern.compile("^Circolare", Pattern.CASE_INSENSITIVE), "Circolare"),
            Map.entry(Pattern.compile("^Risoluzione", Pattern.CASE_INSENSITIVE), "Risoluzione"),
            Map.entry(Pattern.compile("^Risposta a interpello", Pattern.CASE_INSENSITIVE), "Risposta a interpello"),
            Map.entry(Pattern.compile("^(Legge|L\\.\\s)", Pattern.CASE_INSENSITIVE), "Legge"),
            Map.entry(Pattern.compile("^(D\\.L\\.|Decreto[- ]legge)", Pattern.CASE_INSENSITIVE), "Decreto-legge"),
            Map.entry(Pattern.compile("^(D\\.Lgs\\.|Decreto legislativo)", Pattern.CASE_INSENSITIVE), "Decreto legislativo"),
            Map.entry(Pattern.compile("^(D\\.P\\.R\\.|D\\.P\\.C\\.M\\.|D\\.M\\.|Decreto|TUIR)", Pattern.CASE_INSENSITIVE),
                    "Decreto, DPR, DPCM, DM"),
            Map.entry(Pattern.compile("^(Direttiva|Regolamento)", Pattern.CASE_INSENSITIVE), "Normativa UE"),
            Map.entry(Pattern.compile("^(Modello|Istruzioni|Dichiarazione Sostitutiva)", Pattern.CASE_INSENSITIVE),
                    "Modelli e istruzioni"));

    private static final Pattern ESTREMI_DA_IDENTIFICATIVO = Pattern.compile(
            "^(Circolare|Risoluzione|Risposta a interpello|Provvedimento|Allegato|D\\.M\\.|Modello)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SEPARATORE_TITOLO = Pattern.compile("\\s+[-\u2014\u2013]\\s+");

    /** "12/E", "12 / e": la sigla di circolari e risoluzioni, da unire in "12e" (come {@code SIGLA} del sito). */
    private static final Pattern SIGLA = Pattern.compile("\\b(\\d{1,4})\\s*/\\s*([a-z])\\b");
    private static final Pattern PAROLA = Pattern.compile("[a-z0-9]+");

    /** Parole che non dicono nulla su quale atto si cerca ("circolare n. 12/E"). */
    private static final Set<String> PAROLE_VUOTE = Set.of(
            "il", "lo", "la", "i", "gli", "le", "un", "uno", "una",
            "di", "del", "dello", "della", "dei", "degli", "delle",
            "a", "al", "allo", "alla", "ai", "agli", "alle",
            "da", "dal", "dallo", "dalla", "dai", "dagli", "dalle",
            "in", "nel", "nello", "nella", "nei", "negli", "nelle",
            "con", "col", "coi", "su", "sul", "sullo", "sulla", "sui", "sugli", "sulle",
            "per", "tra", "fra", "che", "n", "nr", "num", "numero");

    /**
     * Designazione dell'atto ("Circolare n. 12/E dell'8 aprile 2016", "Legge 29 dicembre 2022, n.
     * 197"). Per la prassi sta nell'identificativo (il titolo è l'oggetto); per le leggi
     * l'identificativo è un URN e la designazione è la prima parte del titolo, prima del trattino.
     */
    public static String Estremi(DocumentoNormativa d) {
        String ident = d.identificativo() == null ? "" : d.identificativo().strip();
        if (ESTREMI_DA_IDENTIFICATIVO.matcher(ident).find()) {
            return ident;
        }
        String titolo = d.titolo() == null ? "" : d.titolo();
        return SEPARATORE_TITOLO.split(titolo, 2)[0].strip();
    }

    /** @return il tipo di atto ("Circolare", "Legge"...), {@code "Altro"} se non riconosciuto */
    public static String TipoAtto(DocumentoNormativa d) {
        String estremi = Estremi(d);
        String titolo = d.titolo() == null ? "" : d.titolo();
        for (Map.Entry<Pattern, String> t : TIPI_ATTO) {
            if (t.getKey().matcher(estremi).find() || t.getKey().matcher(titolo).find()) {
                return t.getValue();
            }
        }
        if (d.percorso() != null && d.percorso().startsWith("Istruzioni_Dichiarazioni/")) {
            return "Modelli e istruzioni";
        }
        return "Altro";
    }

    private static String Normalizza(String testo) {
        return Normalizer.normalize(testo == null ? "" : testo, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ITALIAN);
    }

    private static List<String> Parole(String normalizzato) {
        List<String> parole = new ArrayList<>();
        Matcher m = PAROLA.matcher(normalizzato);
        while (m.find()) {
            parole.add(m.group());
        }
        return parole;
    }

    /**
     * Parole del testo digitato per il confronto con gli estremi: sigla unita ("12/e" diventa
     * "12e"), senza le parole vuote ("n", "del"...).
     */
    static List<String> ParoleRicerca(String ricerca) {
        String unito = SIGLA.matcher(Normalizza(ricerca)).replaceAll("$1$2");
        List<String> parole = Parole(unito);
        parole.removeIf(PAROLE_VUOTE::contains);
        return parole;
    }

    /** Termini degli estremi in entrambe le forme: "12" e "e" separati, e la sigla unita "12e". */
    private static Set<String> TermineEstremi(DocumentoNormativa d) {
        String n = Normalizza(Estremi(d) + " " + TipoAtto(d));
        Set<String> termini = new HashSet<>(Parole(n));
        termini.addAll(Parole(SIGLA.matcher(n).replaceAll("$1$2")));
        return termini;
    }

    /**
     * @return {@code true} se gli estremi del documento contengono tutte le parole della ricerca: i
     *         numeri devono coincidere per intero ("12" non è "2012"), le parole possono essere
     *         l'inizio di un termine. Così "circolare 12/e", "circolare 12e", "circolare n. 12/E"
     *         e "circolare 12" trovano la stessa circolare. Stessa regola della pagina Normative
     *         del sito ({@code corrispondeEstremi} in {@code normative-regole.js}).
     */
    public static boolean CorrispondeEstremi(DocumentoNormativa d, String ricerca) {
        List<String> parole = ParoleRicerca(ricerca);
        if (parole.isEmpty()) {
            return false;
        }
        Set<String> termini = TermineEstremi(d);
        for (String p : parole) {
            boolean numero = p.chars().allMatch(Character::isDigit);
            boolean trovata = numero ? termini.contains(p) : termini.stream().anyMatch(t -> t.startsWith(p));
            if (!trovata) {
                return false;
            }
        }
        return true;
    }
}
