package com.giacenzecrypto.giacenze_crypto;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Che cosa racconta la pagina <i>Normative</i> ({@link GUI_Normativa_Pannello}, rifatta il 27/12/2026): i file di {@code fonti.csv} raccolti per atto, il testo diviso in articoli o pagine, la
 * ricerca, il confronto fra due versioni di un articolo e la citazione. Nessuna finestra, nessun file e nessun database: quelli stanno in {@link Principale_Normativa}.
 *
 * <p>Il testo di una legge o di una circolare non si riscrive e non si commenta mai: si sceglie da dove mostrarlo, e basta.</p>
 */
final class Principale_NormativaVista {

    private static final DateTimeFormatter GIORNO = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Principale_NormativaVista() {
    }

    enum Famiglia {
        LEGGI("Leggi", "Legge", "leggi e decreti dello Stato"), AGENZIA("Agenzia delle entrate", "Agenzia delle entrate", "circolari e risposte"),
        ISTRUZIONI("Istruzioni", "Istruzioni", "730 e Redditi, per anno"), ISEE("ISEE", "ISEE", "modello e istruzioni DSU"), EUROPA("Europa", "Unione europea", "MiCA e DAC8");

        final String nome, uno, sotto;

        Famiglia(String nome, String uno, String sotto) {
            this.nome = nome;
            this.uno = uno;
            this.sotto = sotto;
        }
    }

    /** I filtri per argomento: raccolgono le etichette del catalogo. */
    enum Argomento {
        TUTTO("Tutto"), PLUSVALENZE("Plusvalenze", "plusvalenze", "minusvalenze", "aliquota", "quadro RT", "imposta sostitutiva", "rideterminazione valore"),
        RW("W/RW", "quadro RW", "monitoraggio fiscale", "imposta sul valore delle cripto-attivita'", "IVAFE"), BOLLO("Bollo", "imposta di bollo"), VERSAMENTI("Versamenti", "codici tributo"),
        DERIVATI("Derivati", "derivati"), ISEE("ISEE", "ISEE");

        final String nome;
        private final Set<String> etichette;

        Argomento(String nome, String... etichette) {
            this.nome = nome;
            this.etichette = Set.of(etichette);
        }

        boolean Passa(Atto a) {
            if (this == TUTTO || a.argomenti().stream().anyMatch(etichette::contains)) return true;
            //il catalogo delle istruzioni del 730 dice solo che sono istruzioni: il quadro W c'è dal 2024, il T dal 2025
            if (a.famiglia() == Famiglia.ISTRUZIONI && a.nome().startsWith("730")) return this == RW && a.Anno() >= 2024 || this == PLUSVALENZE && a.Anno() >= 2025;
            return this == VERSAMENTI && a.tema().toLowerCase(Locale.ROOT).contains("versament");
        }
    }

    /**
     * Un pezzo di testo che si legge da solo: un articolo, un gruppo di commi o una pagina.
     *
     * @param articolo il suo numero, uguale in tutte le versioni della legge. Vuoto per una pagina
     */
    record Pezzo(String nome, String articolo, List<String> paragrafi) {
        String Testo() {
            return String.join("\n", paragrafi);
        }
    }

    /**
     * @param nota      che cos'ha di diverso questa versione
     * @param soloParte solo gli articoli che riguardano le cripto-attività, copiati da quello intero
     * @param nelTempo  un articolo a più date, uno sotto l'altro
     * @param attuale   il testo in vigore quando è stato letto
     */
    record Testo(DocumentoNormativa d, String versione, String nota, boolean soloParte, boolean nelTempo, boolean attuale, LocalDate giorno) {
    }

    /**
     * @param stato quando non è una legge che si applica adesso, vuoto altrimenti
     * @param data  quella dell'atto, non quella della copia. {@code null} per le istruzioni, che hanno solo l'anno
     */
    record Atto(String chiave, String nome, String tema, String citazione, String stato, Famiglia famiglia, LocalDate data, String quando, Set<String> argomenti, List<Testo> testi) {
        int Anno() {
            return data != null ? data.getYear() : quando.matches("\\d{4}") ? Integer.parseInt(quando) : 0;
        }

        /** Il testo che si apre per primo: quello attuale, e se c'è la sola parte che riguarda le cripto-attività. */
        Testo Primo() {
            return testi.stream().filter(t -> !t.nelTempo).min(Comparator.comparing((Testo t) -> !t.soloParte).thenComparing(t -> !t.attuale)
                    .thenComparing(t -> t.giorno == null ? LocalDate.MIN : t.giorno, Comparator.reverseOrder())).orElse(testi.get(0));
        }

        /** Dove si cerca: il testo intero attuale. Le versioni di prima e gli estratti conterebbero due volte le stesse parole. */
        List<Testo> Cercabili() {
            if (famiglia != Famiglia.LEGGI) return testi.stream().filter(Testo::attuale).toList();
            List<Testo> interi = testi.stream().filter(t -> !t.soloParte && !t.nelTempo).toList(), attuali = interi.stream().filter(Testo::attuale).toList();
            return !attuali.isEmpty() ? attuali : interi.isEmpty() ? testi : interi.subList(interi.size() - 1, interi.size());
        }

        /** Le altre versioni dello stesso testo, dalla più recente: con queste si fa il confronto. */
        List<Testo> Prima(Testo t) {
            return famiglia != Famiglia.LEGGI || t.nelTempo ? List.of() : Versioni(t.soloParte).stream().filter(x -> x != t && !x.attuale && x.giorno != null
                    && (t.attuale || t.giorno != null && x.giorno.isBefore(t.giorno))).toList();
        }

        /** I testi interi, o le sole parti sulle cripto, dal più recente. */
        List<Testo> Versioni(boolean soloParte) {
            return testi.stream().filter(t -> !t.nelTempo && t.soloParte == soloParte)
                    .sorted(Comparator.comparing((Testo t) -> !t.attuale).thenComparing(t -> t.giorno == null ? LocalDate.MIN : t.giorno, Comparator.reverseOrder())).toList();
        }
    }

    // ------------------------------------------------------------------------------------------------ dal catalogo agli atti

    private static final Pattern FILE_DI_LEGGE = Pattern.compile("(?:^|/)([A-Z]+_\\d{4}-\\d{2}-\\d{2}_\\d+)");
    private static final Pattern APPLICABILE = Pattern.compile("applicabile dal (\\d+)°? (\\p{L}+) (\\d{4})"), BILANCIO = Pattern.compile("_(ante|post)_bilancio(\\d{4})");

    /** I nomi in breve di quello che il catalogo dice nel titolo. Un atto che qui non c'è prende le prime parole del suo titolo. */
    private static final Map<String, String> TEMI = Map.of("D.L. 201/2011", "Imposta sul valore delle cripto-attività, patrimonio ISEE", "D.Lgs. 241/1997", "Versamento unitario, modello F24",
            "D.Lgs. 194/2025", "Attuazione della direttiva DAC8", "D.Lgs. 117/2026", "Nuovo testo unico delle imposte sui redditi", "D.Lgs. 148/2026", "Redditi finanziari e altre correzioni",
            "D.L. 167/1990", "Monitoraggio fiscale, quadro RW", "D.Lgs. 461/1997", "Imposta sostitutiva sui redditi finanziari");

    static List<Atto> Atti(List<DocumentoNormativa> catalogo) {
        Map<String, List<DocumentoNormativa>> m = new LinkedHashMap<>();
        for (DocumentoNormativa d : catalogo) m.computeIfAbsent(Chiave(d), k -> new ArrayList<>()).add(d);
        List<Atto> l = new ArrayList<>();
        m.forEach((k, v) -> l.add(Uno(k, v)));
        l.sort(Comparator.comparing((Atto a) -> a.data != null ? a.data : LocalDate.of(Math.max(1, a.Anno()), 4, 30)).reversed().thenComparing(Atto::nome));
        return l;
    }

    /** I file dello stesso atto hanno la stessa chiave. Un estratto dice nel campo dell'indirizzo da quale file ufficiale viene. */
    private static String Chiave(DocumentoNormativa d) {
        String p = d.percorso();
        //il testo leggibile di una scansione sta con la scansione
        if (p.startsWith("Prassi_") && !d.ufficiale()) return d.url();
        if (p.startsWith("Leggi/")) {
            Matcher m = FILE_DI_LEGGE.matcher(d.ufficiale() ? p : d.url());
            if (m.find()) return m.group(1);
        }
        if (p.startsWith("Istruzioni_")) return p.replaceAll(".*/(\\d{4}_[A-Za-z0-9]+)_.*", "$1");
        if (p.contains("_Provvedimento_")) return p.replaceAll(".*/(\\d{4}-\\d{2}-\\d{2})_.*", "$1_Provvedimento") + (p.contains("DAC8") ? "_DAC8" : "");
        return p.contains("/DSU_modello") ? "DSU_modello" : p;
    }

    private static Atto Uno(String chiave, List<DocumentoNormativa> l) {
        //dà il nome il primo ufficiale che non è un allegato
        DocumentoNormativa d = l.stream().filter(DocumentoNormativa::ufficiale).min(Comparator.comparing((DocumentoNormativa x) -> x.identificativo().startsWith("Allegato"))).orElse(l.get(0));
        String p = d.percorso(), t = d.titolo(), nome, tema, stato = "", citazione = Principale_Normativa.Estremi(d);
        LocalDate data = d.dataDocumento();
        Famiglia f = p.contains("/NormeUnioneEuropea/") ? Famiglia.EUROPA : p.startsWith("Leggi/") ? Famiglia.LEGGI : p.startsWith("Istruzioni_") ? Famiglia.ISTRUZIONI : p.startsWith("ISEE") ? Famiglia.ISEE : Famiglia.AGENZIA;
        String quando = null, dopo = t.contains(" - ") ? t.substring(t.indexOf(" - ") + 3) : t;
        switch (f) {
            case LEGGI -> {
                String[] k = chiave.split("_");
                if (FILE_DI_LEGGE.matcher(chiave).matches()) data = LocalDate.parse(k[1]);
                nome = switch (k[0]) {
                    case "L" -> "L. ";
                    case "DLGS" -> "D.Lgs. ";
                    case "DL" -> "D.L. ";
                    case "DPCM" -> "D.P.C.M. ";
                    case "DPR" -> "D.P.R. ";
                    default -> k[0] + " ";
                } + (k.length > 2 ? k[2] + "/" + data.getYear() : "");
                Matcher bilancio = Pattern.compile("legge di bilancio \\d{4}").matcher(t);
                tema = TEMI.containsKey(nome) ? TEMI.get(nome) : k[0].equals("L") && bilancio.find() ? Maiuscola(bilancio.group()) : Breve(dopo);
                if (t.contains("(TUIR)")) {
                    tema += ", " + nome;
                    nome = "TUIR";
                }
                citazione = t.split(" - ", 2)[0].replaceAll(" \\(conv.*", "");
                Matcher dal = APPLICABILE.matcher(t);
                if (dal.find()) stato = "Si applica dal " + LocalDate.parse(dal.group(1) + " " + dal.group(2) + " " + dal.group(3), DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ITALIAN)).format(GIORNO);
                else if (t.contains("Capo abrogato")) stato = "Abrogato";
            }
            case ISTRUZIONI -> {
                quando = chiave.substring(0, 4);
                nome = (chiave.contains("730") ? "730 " : "Redditi Persone fisiche ") + quando;
                tema = "Istruzioni per i redditi del " + (Integer.parseInt(quando) - 1);
                citazione = "Modello " + nome + ", istruzioni per la compilazione";
            }
            case ISEE -> {
                boolean modello = chiave.equals("DSU_modello"), decreto = p.contains("_DM_");
                nome = modello ? "Modello DSU" : decreto ? d.identificativo().replaceAll("^D\\.M\\. \\d+ \\p{L}+ (\\d{4}), n\\. (\\d+).*", "D.M. $2/$1") : "Istruzioni DSU";
                tema = modello ? "Integrale e mini" : decreto ? "Approva il modello e le istruzioni DSU" : "Dichiarazione Sostitutiva Unica";
                if (!decreto) citazione = modello ? "Modello di Dichiarazione Sostitutiva Unica" : "Dichiarazione Sostitutiva Unica, istruzioni per la compilazione";
            }
            case EUROPA -> {
                Matcher m = Pattern.compile("^(Direttiva|Regolamento) \\(UE\\) (\\d+/\\d+)").matcher(t);
                nome = m.find() ? m.group(1) + " UE " + m.group(2) : citazione;
                tema = t.contains("(MiCA)") ? "MiCA, mercati delle cripto-attività" : t.contains("(DAC8)") ? "DAC8, scambio di informazioni sulle cripto-attività" : t;
                citazione = t.split(", ", 2)[0];
            }
            default -> {
                nome = d.identificativo().replaceAll(" del(l'| ).*", "").replace("Risposta a interpello n.", "Interpello").replace(" n. ", " ");
                if (d.identificativo().startsWith("Provvedimento")) nome = "Provvedimento" + (data == null ? "" : " " + data.format(GIORNO));
                tema = t.replaceAll("^(Consulenza giuridica|Interpello ai sensi[^-]*) - ", "");
            }
        }
        if (quando == null) quando = data == null ? "" : data.format(GIORNO);
        Set<String> argomenti = new LinkedHashSet<>();
        l.forEach(x -> argomenti.addAll(x.argomenti()));
        LocalDate letto = l.stream().map(DocumentoNormativa::scaricatoIl).filter(java.util.Objects::nonNull).max(Comparator.naturalOrder()).orElse(null);
        boolean trascritto = f == Famiglia.AGENZIA && l.stream().anyMatch(x -> !x.ufficiale());
        List<Testo> testi = l.stream().map(x -> !trascritto ? Versione(x, f, chiave, letto) : x.ufficiale() ? new Testo(x, "Gazzetta Ufficiale", SCANSIONE, false, false, false, x.dataDocumento())
                : new Testo(x, "Testo", "dalla banca dati del Ministero", false, false, true, x.dataDocumento())).toList();
        return new Atto(chiave, nome, Accenti(tema), Accenti(citazione), stato, f, data, quando, argomenti, testi);
    }

    /** La nota di un documento ufficiale che è solo un'immagine: nel programma si legge il testo che gli sta accanto, e la scansione resta fuori dalla ricerca. */
    static final String SCANSIONE = "scansione";

    private static Testo Versione(DocumentoNormativa d, Famiglia f, String chiave, LocalDate letto) {
        String p = d.percorso(), t = d.titolo(), versione, nota = "";
        boolean parte = p.contains("/Estratti/"), tempo = p.contains("/Consolidato/"), attuale = f != Famiglia.LEGGI || p.contains("_vigente.");
        if (f == Famiglia.LEGGI) {
            Matcher b = BILANCIO.matcher(p);
            if (tempo) versione = Maiuscola(Accenti(t.replaceAll(" — .*", "").replaceAll("^(TUIR|D\\.[A-Za-z. ]+\\d+/\\d+|Legge di bilancio \\d+), ", "")));
            else if (attuale) {
                versione = "Testo attuale";
                nota = letto == null ? "" : "letto da Normattiva il " + letto.format(GIORNO);
            } else if (p.contains("_originario.")) {
                versione = "Testo pubblicato";
                nota = "in Gazzetta Ufficiale";
            } else if (parte && t.contains(" — scheda: ")) versione = Maiuscola(Accenti(t.substring(t.indexOf(" — scheda: ") + 11)));
            else if (parte && !p.matches(".*_\\d{4}-\\d{2}-\\d{2}_.*")) versione = Maiuscola(t.replaceAll(".* — ", ""));
            else {
                versione = d.dataDocumento() == null ? "Senza data" : "Al " + d.dataDocumento().format(GIORNO);
                nota = b.find() ? (b.group(1).equals("ante") ? "prima della" : "dopo la") + " legge di bilancio " + b.group(2) : p.contains("corpo_aggiornato") ? "la prima copia con la modifica nel testo" : "";
            }
        } else if (f == Famiglia.ISTRUZIONI) versione = t.contains("fascicolo") ? "Fascicolo " + t.replaceAll(".*fascicolo (\\d+).*", "$1") : "Istruzioni";
        else if (d.identificativo().startsWith("Allegato")) versione = d.identificativo().replaceAll("^(Allegato \\d+).*", "$1");
        else versione = chiave.equals("DSU_modello") ? p.contains("mini") ? "Mini" : "Integrale" : "Testo";
        return new Testo(d, versione, nota, parte, tempo, attuale, d.dataDocumento());
    }

    /** Il titolo fino al primo segno. Un «artt.» in testa non dice niente, e allora si tiene tutto. */
    private static String Breve(String s) {
        String b = s.replaceAll("[:(,].*", "").strip();
        return b.length() < 4 || b.startsWith("art") ? s.replaceAll(" \\([^)]*\\)$", "") : b;
    }

    private static String Maiuscola(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** Il catalogo scrive «attivita'»: è nostro, e a video ha l'accento. Il testo di un atto invece resta com'è. */
    static String Accenti(String s) {
        return s.replaceAll("(?<=[a-z]t)a'(?=\\P{L}|$)", "à").replaceAll("\\bgia'(?=\\P{L}|$)", "già").replaceAll("\\be'(?=\\P{L}|$)", "è").replaceAll("(?<=[a-z][iu])u'(?=\\P{L}|$)", "ù");
    }

    // ------------------------------------------------------------------------------------------------ dal file ai pezzi

    private static final Pattern NUMERO = Pattern.compile("^(?:\\(\\()?\\s*(\\d+(?:-[a-z]+)*)\\s*\\.(?=\\s|$)"), LETTERA = Pattern.compile("^(?:\\(\\()?\\s*([a-z]+(?:-[a-z]+)*)\\)(?=\\s|$)"),
            ARTICOLO = Pattern.compile("^(?:\\(\\()?Art\\. ?(\\d+(?:-[a-z]+)*)\\.?(?:\\)\\))?(?:[ .—-]+(.*))?$");
    /** Oltre, un articolo si divide: l'articolo 1 di una legge di bilancio ha novecento commi. */
    private static final int LUNGO = 45_000;

    private static Pezzo Articolo(String titolo, String allegato, List<String> paragrafi) {
        Matcher m = ARTICOLO.matcher(titolo.strip());
        if (!m.matches()) return new Pezzo(titolo.strip(), "", paragrafi);
        String nome = m.group(2) == null ? "" : m.group(2).replace("((", "").replace("))", "").strip().replaceAll("^\\((.*)\\)\\.?$", "$1").replaceAll("\\.$", "");
        return new Pezzo("Art. " + m.group(1) + (nome.isEmpty() ? "" : " - " + nome), allegato + m.group(1), paragrafi);
    }

    /** I file di {@code Estratti} e {@code Consolidato}: un articolo, o una data, per ogni titolo. */
    static List<Pezzo> DaMarkdown(String s) {
        List<Pezzo> l = new ArrayList<>();
        String titolo = "Inizio";
        List<String> p = new ArrayList<>();
        for (String r : (s + "\n## ").split("\n")) {
            r = r.strip();
            if (r.startsWith("##")) {
                if (!p.isEmpty()) l.add(Articolo(titolo, "", p));
                titolo = r.replaceAll("^#+ ?", "").replace(". — ", " - ");
                p = new ArrayList<>();
            } else if (!r.isEmpty() && !r.startsWith("# ") && !r.startsWith(">")) p.add(r.replaceAll("</?sub>", "").replaceAll("\\*\\*|`", "").replaceAll("^- ", ""));
        }
        return Dividi(l);
    }

    private static final Pattern RIQUADRO = Pattern.compile("<(/?)div[^>]*>"), TITOLO_ARTICOLO = Pattern.compile("(?s)<h3 class=\"titolo-articolo(-allegato)?\">(.*?)</h3>");

    /** L'HTML di {@link Principale_Normativa#EstraiXmlLeggibile}: un articolo per ogni suo riquadro, e quello che resta fuori in un pezzo suo (premessa, firma, allegati). */
    static List<Pezzo> DaHtml(String h) {
        List<Pezzo> l = new ArrayList<>();
        int da = 0;
        for (int i = h.indexOf("<div class=\"articolo\">"); i >= 0; i = h.indexOf("<div class=\"articolo\">", da)) {
            Fuori(h.substring(da, i), l);
            Matcher m = RIQUADRO.matcher(h).region(i, h.length());
            int aperti = 0, fine = h.length();
            while (m.find()) if ((aperti += m.group(1).isEmpty() ? 1 : -1) == 0) {
                fine = m.end();
                break;
            }
            String a = h.substring(i, fine);
            Matcher t = TITOLO_ARTICOLO.matcher(a);
            boolean c = t.find();
            l.add(Articolo(c ? Pulito(t.group(2)) : "Seguito", c && t.group(1) != null ? "allegato " : "", Righe(t.replaceAll(""))));
            da = fine;
        }
        Fuori(h.substring(da), l);
        return Dividi(l);
    }

    private static void Fuori(String h, List<Pezzo> l) {
        List<String> r = Righe(h);
        if (!r.isEmpty()) l.add(new Pezzo(l.isEmpty() ? "Inizio" : r.stream().mapToInt(String::length).sum() > 3000 ? "Allegati" : "Chiusura", "", r));
    }

    private static List<String> Righe(String h) {
        List<String> p = new ArrayList<>();
        for (String r : h.replaceAll("(?s)<span class=\"numero-(comma|punto)\">(.*?)</span>", "$2 ").split("</?(p|div|h2)[^>]*>")) {
            String q = Pulito(r);
            if (q.isEmpty()) continue;
            //il numero e il testo di un comma sono in due pezzi
            String ultimo = p.isEmpty() ? "" : p.get(p.size() - 1);
            if (ultimo.length() < 20 && !ultimo.contains(" ") && (NUMERO.matcher(ultimo).lookingAt() || LETTERA.matcher(ultimo).lookingAt())) p.set(p.size() - 1, ultimo + " " + q);
            else p.add(q);
        }
        return p;
    }

    private static String Pulito(String s) {
        return s.replaceAll("<[^>]*>", " ").replace("&#39;", "'").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").replaceAll("\\s+", " ").strip();
    }

    private static List<Pezzo> Dividi(List<Pezzo> tutti) {
        List<Pezzo> l = new ArrayList<>();
        for (Pezzo z : tutti) {
            if (z.paragrafi.stream().mapToInt(String::length).sum() < LUNGO * 3 / 2) {
                l.add(z);
                continue;
            }
            String corto = z.articolo.isEmpty() ? z.nome : "Art. " + z.articolo.replace("allegato ", ""), primo = "", ultimo = "";
            List<String> p = new ArrayList<>();
            int n = 0, parte = 1;
            for (String s : z.paragrafi) {
                Matcher c = NUMERO.matcher(s);
                boolean comma = c.lookingAt();
                if (n > LUNGO && comma || n > LUNGO * 3 / 2) {
                    l.add(new Pezzo(corto + Commi(primo, ultimo, parte++), z.articolo, p));
                    p = new ArrayList<>();
                    n = 0;
                    primo = "";
                }
                if (comma) {
                    ultimo = c.group(1);
                    if (primo.isEmpty()) primo = ultimo;
                }
                p.add(s);
                n += s.length();
            }
            l.add(new Pezzo(corto + Commi(primo, ultimo, parte), z.articolo, p));
        }
        return l;
    }

    private static String Commi(String primo, String ultimo, int parte) {
        return primo.isEmpty() ? ", parte " + parte : primo.equals(ultimo) ? ", comma " + primo : ", commi da " + primo + " a " + ultimo;
    }

    private static final Pattern FINE_CON_PUNTO = Pattern.compile(".*[.:;»”)]$"), ABBREVIATA = Pattern.compile("(?i).*\\b(es|art|artt|n|nn|lett|c\\.d|cd|cfr|pag|pagg|co|cit|ss)\\.$");

    /** Le righe di una pagina di PDF riunite in paragrafi. */
    static Pezzo Pagina(int numero, String s) {
        s = s.replaceAll("([“«(]) +(?=\\p{L})", "$1").replaceAll(" +([”»)])", "$1").replaceAll("(?<!\\bpo)(’) (?=\\p{Ll})", "$1")
                //il quadratino degli elenchi dell'Agenzia è una «n» di un altro carattere
                .replaceAll("(?m)^n (?=\\p{Ll})", "• ").replaceFirst("^\\s*\\d{1,3}\\s*\\n", "");
        int largo = Math.max(40, Arrays.stream(s.split("\n")).mapToInt(String::length).max().orElse(80)), prima = 0;
        List<String> l = new ArrayList<>();
        StringBuilder b = new StringBuilder();
        for (String r : s.split("\n")) {
            r = r.strip();
            boolean staccata = r.isEmpty() || b.length() > 0 && (prima < largo * 0.72 && (Character.isUpperCase(r.charAt(0)) || Character.isDigit(r.charAt(0))) || r.startsWith("• "));
            if (staccata) {
                if (b.length() > 0) l.add(b.toString());
                b.setLength(0);
                if (r.isEmpty()) continue;
            }
            if (b.length() > 0) {
                //una parola divisa a fine riga si riunisce, «cripto-attività» resta con il suo trattino
                if (b.charAt(b.length() - 1) == '-' && Character.isLowerCase(r.charAt(0))) {
                    if (!b.toString().toLowerCase(Locale.ROOT).endsWith("cripto-")) b.setLength(b.length() - 1);
                } else b.append(' ');
            }
            b.append(r);
            prima = r.length();
            if (prima < largo * 0.88 && FINE_CON_PUNTO.matcher(r).matches() && !ABBREVIATA.matcher(r).matches()) {
                l.add(b.toString());
                b.setLength(0);
            }
        }
        if (b.length() > 0) l.add(b.toString());
        return new Pezzo("Pagina " + numero, "", l);
    }

    //I pezzi si tengono nella cache del database come testo: tre segni che nei documenti non ci sono
    private static final char FRA_PEZZI = '\u001e', FRA_CAMPI = '\u001f';

    static String PerCache(List<Pezzo> l) {
        return l.stream().map(p -> p.nome + FRA_CAMPI + p.articolo + FRA_CAMPI + p.Testo()).collect(Collectors.joining(String.valueOf(FRA_PEZZI)));
    }

    static List<Pezzo> DaCache(String s) {
        List<Pezzo> l = new ArrayList<>();
        if (s.isEmpty()) return l;
        for (String p : s.split(String.valueOf(FRA_PEZZI), -1)) {
            String[] c = p.split(String.valueOf(FRA_CAMPI), 3);
            if (c.length == 3) l.add(new Pezzo(c[0], c[1], c[2].isEmpty() ? List.of() : List.of(c[2].split("\n"))));
        }
        return l;
    }

    // ------------------------------------------------------------------------------------------------ ricerca

    /**
     * Il testo come si cerca: minuscolo, senza accenti, con un solo tipo di apostrofo, di trattino e di spazio. Normattiva scrive «attivita'», i PDF l'apostrofo tipografico (B62).
     *
     * @param dove per ogni lettera la sua posizione nel testo vero, {@code null} se non serve
     */
    static String Piatto(String t, int[] dove) {
        StringBuilder b = new StringBuilder(t.length());
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (Character.isWhitespace(c) || c == '\u00a0') {
                if (b.length() == 0 || b.charAt(b.length() - 1) == ' ') continue;
                c = ' ';
            } else if (c == '\u00ad') continue;
            else if ("’‘`´".indexOf(c) >= 0) c = '\'';
            else if ("‐‑–—−".indexOf(c) >= 0) c = '-';
            if (c == '\'' && b.length() > 1 && "aeiou".indexOf(b.charAt(b.length() - 1)) >= 0 && Character.isLetter(b.charAt(b.length() - 2))
                    && (i + 1 == t.length() || !Character.isLetter(t.charAt(i + 1)))) continue;
            //una lettera sola per ogni lettera: così le posizioni restano quelle
            c = Character.toLowerCase(c < 128 ? c : Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD).charAt(0));
            if (dove != null) dove[b.length()] = i;
            b.append(c);
        }
        return b.toString();
    }

    static String Piatto(String t) {
        return Piatto(t, null);
    }

    /** Che cosa si cerca: la frase com'è scritta, o tutte le sue parole se quella frase non c'è da nessuna parte. */
    record Ricerca(String scritto, List<String> termini) {
        static final Ricerca NIENTE = new Ricerca("", List.of());

        boolean Vuota() {
            return scritto.isEmpty();
        }

        /** Con due lettere si cerca solo il nome di un atto. */
        boolean NelTesto() {
            return !termini.isEmpty();
        }

        boolean PerParole() {
            return termini.size() > 1;
        }

        Ricerca Parole() {
            List<String> p = Arrays.stream(Piatto(scritto).split("[^\\p{L}\\p{N}-]+")).filter(x -> x.length() > 2).distinct().toList();
            return p.size() < 2 ? this : new Ricerca(scritto, p);
        }
    }

    static Ricerca Cerca(String scritto) {
        String p = Piatto(scritto).strip();
        return new Ricerca(scritto.strip(), p.length() < 3 ? List.of() : List.of(p));
    }

    /** Quanti passaggi ci sono in un pezzo già {@link #Piatto}. Cercando per parole conta la più lunga, e solo dove ci sono tutte. */
    static int Quanti(String piatto, Ricerca r) {
        if (!r.NelTesto()) return 0;
        for (String t : r.termini) if (!piatto.contains(t)) return 0;
        String t = Principale(r);
        int n = 0;
        for (int i = piatto.indexOf(t); i >= 0; i = piatto.indexOf(t, i + t.length())) n++;
        return n;
    }

    private static String Principale(Ricerca r) {
        return r.termini.stream().max(Comparator.comparingInt(String::length)).orElse("");
    }

    /** Inizio e fine nel testo vero di ogni passaggio, nell'ordine in cui li conta {@link #Quanti}. */
    static List<int[]> Passaggi(String testo, Ricerca r) {
        if (!r.NelTesto()) return List.of();
        int[] dove = new int[testo.length()];
        String p = Piatto(testo, dove);
        for (String t : r.termini) if (!p.contains(t)) return List.of();
        return Dove(p, dove, Principale(r));
    }

    /** Le altre parole cercate, da segnare più piano. */
    static List<int[]> Altri(String testo, Ricerca r) {
        if (!r.PerParole()) return List.of();
        int[] dove = new int[testo.length()];
        String p = Piatto(testo, dove);
        return r.termini.stream().filter(t -> !t.equals(Principale(r))).flatMap(t -> Dove(p, dove, t).stream()).toList();
    }

    private static List<int[]> Dove(String p, int[] dove, String t) {
        List<int[]> l = new ArrayList<>();
        for (int i = p.indexOf(t); i >= 0; i = p.indexOf(t, i + t.length())) l.add(new int[] {dove[i], dove[i + t.length() - 1] + 1});
        return l;
    }

    /** «circolare 30/E», «tuir», «legge di bilancio 2025»: chi scrive così vuole quell'atto. */
    static boolean PerNome(Atto a, Ricerca r) {
        if (r.Vuota()) return false;
        String c = Piatto(r.scritto).strip(), n = Piatto(a.nome), t = Piatto(a.tema);
        //«RW» è troppo corto per cercarlo nei testi, ma è nel nome di una legge
        if (n.startsWith(c) || c.length() > 2 && (n.contains(c) || a.famiglia == Famiglia.LEGGI && t.startsWith(c)) || c.length() == 2 && (" " + t + " ").contains(" " + c + " ")) return true;
        return Principale_Normativa.ParoleRicerca(r.scritto).stream().anyMatch(x -> x.matches("\\d+\\p{L}?")) && a.testi.stream().anyMatch(x -> x.d.ufficiale() && Principale_Normativa.CorrispondeEstremi(x.d, r.scritto));
    }

    // ------------------------------------------------------------------------------------------------ com'era e com'è

    /** @param che {@code -1} tolta, {@code 0} uguale, {@code 1} aggiunta */
    record Parola(String testo, int che) {
    }

    /**
     * Un comma o una lettera che è cambiata.
     *
     * @param parole  tolte, aggiunte e uguali, nell'ordine
     * @param nuovo   prima non c'era
     * @param tolto   adesso non c'è più
     */
    record Cambio(List<Parola> parole, boolean nuovo, boolean tolto) {
        /** Com'era: le parole di prima vicine a quello che cambia. In un comma di una pagina la modifica non si troverebbe. */
        List<Parola> Era(int intorno) {
            return Lato(-1, intorno);
        }

        List<Parola> E(int intorno) {
            return Lato(1, intorno);
        }

        /** Che cosa sta vicino si decide sulle parole dei due lati insieme: dove ne sono state aggiunte, a sinistra si vede il punto. */
        private List<Parola> Lato(int quale, int intorno) {
            boolean[] si = new boolean[parole.size()];
            for (int i = 0; i < si.length; i++) if (nuovo || tolto) si[i] = true;
            else if (parole.get(i).che != 0) for (int j = Math.max(0, i - intorno); j < Math.min(si.length, i + intorno + 1); j++) si[j] = true;
            //il numero del comma resta sempre
            for (int i = 0; i < Math.min(3, si.length); i++) si[i] = true;
            List<Parola> r = new ArrayList<>();
            for (int i = 0; i < si.length; i++) {
                Parola p = parole.get(i);
                if (p.che == -quale) continue;
                if (si[i]) r.add(p);
                else if (r.isEmpty() || r.get(r.size() - 1) != SALTO) r.add(SALTO);
            }
            return r;
        }
    }

    static final Parola SALTO = new Parola("[...]", 0);

    /**
     * @param cambi   quelli cambiati, nell'ordine della legge
     * @param quanti  quanti commi e lettere ha adesso l'articolo
     * @param manca   l'articolo non c'è in una delle due versioni
     */
    record Confronto(List<Cambio> cambi, int quanti, boolean manca) {
        String Riassunto() {
            return cambi.isEmpty() ? "Non cambia niente" : cambi.size() == 1 ? "Cambia un punto su " + Math.max(1, quanti) : "Cambiano " + cambi.size() + " punti su " + Math.max(cambi.size(), quanti);
        }
    }

    private static List<String> Paragrafi(List<Pezzo> l, String articolo) {
        //i segni delle modifiche e i numeri delle note li mette Normattiva: non sono parole della legge
        return l.stream().filter(p -> p.articolo.equals(articolo)).flatMap(p -> p.paragrafi.stream()).takeWhile(s -> !s.matches("-{4,}.*|AGGIORNAMENTO \\(\\d+\\).*")).map(Principale_NormativaVista::SenzaSegni).filter(s -> !s.isEmpty()).toList();
    }

    static String SenzaSegni(String s) {
        return s.replaceAll("\\(\\((\\.\\.\\.|\\(?\\d{1,3}\\)?)\\)\\)", "").replace("((", "").replace("))", "").replaceAll("\\s*\\(\\d{1,3}\\)(?=\\s|$)", "").replaceAll("\\s+([,;.:])", "$1")
                .replaceAll("\\s+", " ").strip();
    }

    static Confronto Confronta(List<Pezzo> era, List<Pezzo> e, String articolo) {
        List<String> a = Paragrafi(era, articolo), b = Paragrafi(e, articolo);
        List<Cambio> l = new ArrayList<>();
        List<String> via = new ArrayList<>(), nuove = new ArrayList<>();
        for (Parola p : Differenze(a, b)) {
            if (p.che < 0) via.add(p.testo);
            else if (p.che > 0) nuove.add(p.testo);
            else {
                Accoppia(via, nuove, l);
                via.clear();
                nuove.clear();
            }
        }
        Accoppia(via, nuove, l);
        return new Confronto(l, b.size(), a.isEmpty() || b.isEmpty());
    }

    /** Un comma cambiato va accanto a quello con lo stesso numero, o alla stessa lettera. */
    private static void Accoppia(List<String> via, List<String> nuove, List<Cambio> l) {
        List<String> restano = new ArrayList<>(nuove);
        Map<String, String> altra = new HashMap<>();
        for (String v : via) restano.stream().filter(n -> Segno(n).equals(Segno(v)) && (!Segno(v).isEmpty() || via.size() == 1 && nuove.size() == 1)).findFirst().ifPresent(n -> {
            altra.put(v, n);
            restano.remove(n);
        });
        for (String v : via) l.add(altra.containsKey(v) ? new Cambio(Differenze(List.of(v.split(" ")), List.of(altra.get(v).split(" "))), false, false)
                : new Cambio(List.of(new Parola(v, -1)), false, true));
        for (String n : restano) l.add(new Cambio(List.of(new Parola(n, 1)), true, false));
    }

    private static String Segno(String s) {
        Matcher n = NUMERO.matcher(s), c = LETTERA.matcher(s);
        return n.lookingAt() ? n.group(1) : c.lookingAt() ? c.group(1) + ")" : "";
    }

    /** Le voci uguali, tolte e aggiunte. Inizio e fine uguali si saltano, e oltre una certa misura il resto conta come tutto cambiato. */
    static List<Parola> Differenze(List<String> a, List<String> b) {
        int testa = 0, coda = 0;
        while (testa < Math.min(a.size(), b.size()) && a.get(testa).equals(b.get(testa))) testa++;
        while (coda < Math.min(a.size(), b.size()) - testa && a.get(a.size() - 1 - coda).equals(b.get(b.size() - 1 - coda))) coda++;
        List<Parola> l = new ArrayList<>();
        for (int i = 0; i < testa; i++) l.add(new Parola(a.get(i), 0));
        List<String> x = a.subList(testa, a.size() - coda), y = b.subList(testa, b.size() - coda);
        if ((long) x.size() * y.size() > 9_000_000) {
            x.forEach(s -> l.add(new Parola(s, -1)));
            y.forEach(s -> l.add(new Parola(s, 1)));
        } else {
            int[][] c = new int[x.size() + 1][y.size() + 1];
            for (int i = x.size() - 1; i >= 0; i--) for (int j = y.size() - 1; j >= 0; j--) c[i][j] = x.get(i).equals(y.get(j)) ? c[i + 1][j + 1] + 1 : Math.max(c[i + 1][j], c[i][j + 1]);
            int i = 0, j = 0;
            while (i < x.size() || j < y.size()) {
                if (i < x.size() && j < y.size() && x.get(i).equals(y.get(j))) {
                    l.add(new Parola(x.get(i++), 0));
                    j++;
                } else if (i < x.size() && (j >= y.size() || c[i + 1][j] >= c[i][j + 1])) l.add(new Parola(x.get(i++), -1));
                else l.add(new Parola(y.get(j++), 1));
            }
        }
        for (int i = a.size() - coda; i < a.size(); i++) l.add(new Parola(a.get(i), 0));
        return l;
    }

    // ------------------------------------------------------------------------------------------------ dove andare

    /** Dove apre la pagina senza una ricerca: in una legge il primo comma che parla di cripto-attività. */
    static int[] Inizio(Atto a, List<Pezzo> l) {
        if (a.famiglia == Famiglia.LEGGI) {
            Ricerca r = Cerca("cripto-attività");
            for (int i = 0; i < l.size(); i++) {
                List<int[]> p = Passaggi(l.get(i).Testo(), r);
                if (!p.isEmpty()) return new int[] {i, InizioParagrafo(l.get(i).Testo(), p.get(0)[0])};
            }
        }
        return new int[] {0, 0};
    }

    static int InizioParagrafo(String t, int posto) {
        return t.lastIndexOf('\n', Math.max(0, posto - 1)) + 1;
    }

    /** I quadri che riguardano le cripto-attività, per modello. */
    static List<String> Quadri(Atto a) {
        return a.famiglia != Famiglia.ISTRUZIONI ? List.of() : a.nome.startsWith("730") ? List.of("T", "W") : List.of("RT", "RW", "RX");
    }

    /**
     * Dove comincia un quadro: la pagina con il suo titolo numerato, e non l'indice delle prime due.
     *
     * @return la posizione del pezzo e quella nel testo, {@code null} se in questo fascicolo non c'è
     */
    static int[] Quadro(List<Pezzo> l, String quadro) {
        Pattern p = Pattern.compile("(?:^|\\s)(\\d+\\. ?QUADRO " + quadro + " ?[-–—])");
        for (int i = 2; i < l.size(); i++) {
            Matcher m = p.matcher(l.get(i).Testo());
            if (m.find()) return new int[] {i, InizioParagrafo(l.get(i).Testo(), m.start(1))};
        }
        return null;
    }

    /** Il numero di un paragrafo di una circolare, {@code 2.1.3}. */
    private static final Pattern PARAGRAFO = Pattern.compile("(\\d+(?:\\.\\d+)+)\\b");

    /** {@code D.P.R. 22 dicembre 1986, n. 917, art. 67, comma 1, lettera c-sexies)}. */
    static String Citazione(Atto a, Testo t, Pezzo p, int posto) {
        String c = a.citazione;
        if (t.nelTempo) return c;
        Matcher numerato = PARAGRAFO.matcher(p.nome);
        if (a.famiglia == Famiglia.AGENZIA && !t.d.ufficiale()) return c + (numerato.lookingAt() ? ", paragrafo " + numerato.group(1) : "");
        if (a.famiglia != Famiglia.LEGGI) return c + (a.testi.size() > 1 ? ", " + t.versione.toLowerCase(Locale.ITALIAN) : "") + ", " + p.nome.toLowerCase(Locale.ITALIAN);
        if (p.articolo.isEmpty()) return c;
        String comma = "", lettera = "", prima = p.Testo().substring(0, Math.min(Math.max(0, posto) + 1, p.Testo().length()));
        for (String s : FinoA(p.Testo(), prima.length())) {
            Matcher n = NUMERO.matcher(s), l = LETTERA.matcher(s);
            if (n.lookingAt()) {
                comma = n.group(1);
                lettera = "";
            } else if (l.lookingAt()) lettera = l.group(1);
        }
        return c + ", art. " + p.articolo.replace("allegato ", "") + (comma.isEmpty() ? "" : ", comma " + comma) + (comma.isEmpty() || lettera.isEmpty() ? "" : ", lettera " + lettera + ")")
                + (t.attuale || t.giorno == null ? "" : ", testo al " + t.giorno.format(GIORNO));
    }

    /** I paragrafi cominciati prima di questo punto. */
    private static List<String> FinoA(String testo, int posto) {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < posto && i < testo.length(); ) {
            int f = testo.indexOf('\n', i);
            l.add(testo.substring(i, f < 0 ? testo.length() : f));
            if (f < 0) break;
            i = f + 1;
        }
        return l;
    }

    /** Che cosa serve sapere leggendo questo testo: titolo e spiegazione. Fatti, mai come trattare un caso. */
    static List<String[]> DaSapere(Atto a, Testo t, boolean parentesi) {
        List<String[]> l = new ArrayList<>();
        if (a.stato.startsWith("Si applica dal")) l.add(new String[] {a.stato, "Lo dice il titolo dell'atto. Fino ad allora valgono le leggi di prima."});
        if (a.stato.equals("Abrogato")) {
            Matcher m = Pattern.compile("Capo abrogato dal ([^(]+)").matcher(a.testi.stream().map(x -> x.d.titolo()).filter(x -> x.contains("Capo abrogato")).findFirst().orElse(""));
            l.add(new String[] {"Non è più in vigore", m.find() ? "Il Capo III è stato abrogato dal " + m.group(1).strip() + "." : "È stato abrogato."});
        }
        if (a.famiglia == Famiglia.AGENZIA && !t.d.ufficiale()) l.add(new String[] {"Il testo viene dalla banca dati del Ministero", "Le parole non sono cambiate. Il documento ufficiale è la Gazzetta Ufficiale, che nell'archivio è una scansione."});
        if (t.soloParte && t.d.titolo().contains(" — scheda: ")) l.add(new String[] {"Non è un testo di legge", "È il risultato di una ricerca nel testo ufficiale, scritto per questo archivio."});
        else if (t.soloParte) l.add(new String[] {"Sono solo alcuni articoli", "Copiati dal testo ufficiale senza cambiare le parole. Per il valore legale vale il testo su Normattiva."});
        else if (t.nelTempo) l.add(new String[] {"Mette vicine più copie", "Ogni testo è quello ufficiale di quel giorno. Non è un testo promulgato."});
        if (t.d.percorso().contains("TUIR") && t.d.percorso().contains("2023-01-01"))
            l.add(new String[] {"Qui manca la lettera c-sexies", "Normattiva l'ha portata nell'articolo 67 nelle settimane dopo. C'è nella copia al 01/03/2023."});
        if (parentesi) l.add(new String[] {"Le doppie parentesi", "Le mette Normattiva, attorno alle parole cambiate dall'ultima modifica."});
        return l;
    }

    // ------------------------------------------------------------------------------------------------ novità

    enum Novita { NUOVO, CAMBIATO }

    /** Com'è fatto adesso ogni atto: cambia se cambia, si aggiunge o si toglie un suo file. */
    static Map<String, String> Impronte(Collection<Atto> l) {
        Map<String, String> m = new LinkedHashMap<>();
        for (Atto a : l) m.put(a.chiave, Integer.toHexString(a.testi.stream().map(t -> t.d.percorso() + t.d.sha256()).sorted().toList().hashCode()));
        return m;
    }

    /** @param viste quelle dell'ultima volta. Vuote quando l'archivio non c'era ancora: allora niente è una novità */
    static Map<String, Novita> Novita(Map<String, String> viste, Map<String, String> adesso) {
        Map<String, Novita> m = new LinkedHashMap<>();
        if (!viste.isEmpty()) adesso.forEach((k, v) -> {
            if (!v.equals(viste.get(k))) m.put(k, viste.containsKey(k) ? Novita.CAMBIATO : Novita.NUOVO);
        });
        return m;
    }

    static String Viste(Map<String, String> m) {
        return m.entrySet().stream().map(e -> e.getKey() + "\t" + e.getValue()).collect(Collectors.joining("\n"));
    }

    static Map<String, String> LeggiViste(String s) {
        if (s == null || s.isBlank()) return Collections.emptyMap();
        Map<String, String> m = new LinkedHashMap<>();
        for (String r : s.split("\n")) if (r.contains("\t")) m.put(r.substring(0, r.indexOf('\t')), r.substring(r.indexOf('\t') + 1));
        return m;
    }

    /** {@code 3 atti nuovi, uno cambiato}. */
    static String Quante(Collection<Novita> l) {
        long n = l.stream().filter(x -> x == Novita.NUOVO).count(), c = l.size() - n;
        String a = n == 0 ? "" : n == 1 ? "un atto nuovo" : n + " atti nuovi", b = c == 0 ? "" : c == 1 ? (n == 0 ? "un atto cambiato" : "uno cambiato") : c + (n == 0 ? " atti cambiati" : " cambiati");
        return a + (a.isEmpty() || b.isEmpty() ? "" : ", ") + b;
    }
}
