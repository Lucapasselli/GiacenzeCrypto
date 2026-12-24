package com.giacenzecrypto.giacenze_crypto;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Il report in HTML di un anno: un file solo, che si apre con qualsiasi browser (anche dal telefono) senza rete.
 *
 * <p>Questa classe è il solo scrittore della pagina e non conosce i dati del programma: riceve un {@link Report} già
 * costruito (vedi {@link Principale_ReportHtml_Dati}). Regole da non rompere:
 * <ul>
 * <li><b>Nessuna rete.</b> Stile e script stanno nel file, una {@code Content-Security-Policy} vieta ogni richiesta esterna.</li>
 * <li><b>I testi dei dati sono dati, mai codice.</b> I nomi dei token vengono dalla blockchain e possono contenere markup:
 * nel codice HTML ogni testo passa da {@link #Html(String)}, nei dati JSON ogni {@code <} diventa {@code <}, e lo script
 * della pagina li scrive solo con {@code textContent}.</li>
 * <li><b>Le tabelle piccole si leggono anche senza script</b> (anteprima di una mail): per ogni tabella fino a
 * {@link #RIGHE_SENZA_SCRIPT} righe c'è una copia statica dentro {@code <noscript>}.</li>
 * <li><b>Niente dati del contribuente.</b> Nome, codice fiscale e dati anagrafici del profilo non entrano mai nel file.</li>
 * </ul>
 */
final class Principale_ReportHtml {

    private Principale_ReportHtml() {
    }

    /** Fino a questo numero di righe una tabella ha anche la copia statica per chi non ha gli script. */
    static final int RIGHE_SENZA_SCRIPT = 300;

    private static final String RISORSA_STILE = "/ReportHtml/report.css";
    private static final String RISORSA_SCRIPT = "/ReportHtml/report.js";

    /** Una colonna: se è numerica si ordina e si somma come numero, se ha {@code filtro} ha un menu dei valori. */
    record Colonna(String titolo, boolean numerica, boolean filtro, boolean somma) {

        static Colonna Testo(String titolo) {
            return new Colonna(titolo, false, false, false);
        }

        static Colonna Filtro(String titolo) {
            return new Colonna(titolo, false, true, false);
        }

        static Colonna Numero(String titolo) {
            return new Colonna(titolo, true, false, false);
        }

        static Colonna Somma(String titolo) {
            return new Colonna(titolo, true, false, true);
        }
    }

    /** Una tabella. {@code dettagli} porta, per l'indice di una riga, le righe del suo dettaglio (per esempio i lotti di una cessione). */
    static final class Tabella {

        final String id;
        final String titolo;
        final List<String> note = new ArrayList<>();
        final List<Colonna> colonne = new ArrayList<>();
        final List<String[]> righe = new ArrayList<>();
        final List<String> colonneDettaglio = new ArrayList<>();
        final Map<Integer, List<String[]>> dettagli = new LinkedHashMap<>();

        Tabella(String id, String titolo) {
            this.id = id;
            this.titolo = titolo;
        }

        Tabella colonna(Colonna c) {
            colonne.add(c);
            return this;
        }

        Tabella riga(String... celle) {
            righe.add(celle);
            return this;
        }

        /** Aggiunge una riga con il suo dettaglio. */
        Tabella rigaConDettaglio(String[] celle, List<String[]> dettaglio) {
            righe.add(celle);
            if (dettaglio != null && !dettaglio.isEmpty()) {
                dettagli.put(righe.size() - 1, dettaglio);
            }
            return this;
        }
    }

    /** Una sezione del report: testi, coppie voce-valore e tabelle. Se {@code nonDisponibile} non è vuoto, la sezione dice solo quello. */
    static final class Sezione {

        final String id;
        final String titolo;
        final List<String> testi = new ArrayList<>();
        final List<String[]> coppie = new ArrayList<>();
        final List<Tabella> tabelle = new ArrayList<>();
        String nonDisponibile = "";

        Sezione(String id, String titolo) {
            this.id = id;
            this.titolo = titolo;
        }

        Sezione testo(String t) {
            testi.add(t);
            return this;
        }

        Sezione coppia(String voce, String valore) {
            coppie.add(new String[]{voce, valore});
            return this;
        }

        Sezione tabella(Tabella t) {
            tabelle.add(t);
            return this;
        }
    }

    /** Il report intero: titolo, righe dell'intestazione (voce, valore) e sezioni nell'ordine in cui si leggono. */
    static final class Report {

        String titolo = "";
        final List<String[]> intestazione = new ArrayList<>();
        final List<Sezione> sezioni = new ArrayList<>();
    }

    // =================================================================================================
    // PAGINA
    // =================================================================================================
    /** @return la pagina HTML completa */
    static String Genera(Report r) {
        StringBuilder h = new StringBuilder(64 * 1024);
        h.append("<!DOCTYPE html>\n<html lang=\"it\">\n<head>\n<meta charset=\"utf-8\">\n");
        h.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n");
        h.append("<meta name=\"color-scheme\" content=\"light dark\">\n");
        h.append("<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; style-src 'unsafe-inline'; "
                + "script-src 'unsafe-inline'; img-src data:\">\n");
        h.append("<title>").append(Html(r.titolo)).append("</title>\n<style>\n").append(Risorsa(RISORSA_STILE)).append("\n</style>\n</head>\n<body>\n");

        h.append("<header>\n<h1>").append(Html(r.titolo)).append("</h1>\n<dl class=\"intestazione\">\n");
        for (String[] c : r.intestazione) {
            h.append("<div><dt>").append(Html(c[0])).append("</dt><dd>").append(Testo(c[1])).append("</dd></div>\n");
        }
        h.append("</dl>\n</header>\n");

        h.append("<nav aria-label=\"Sezioni\">");
        for (Sezione s : r.sezioni) {
            h.append("<a href=\"#").append(Html(s.id)).append("\">").append(Html(s.titolo)).append("</a>");
        }
        h.append("</nav>\n<main>\n");

        List<Tabella> tutte = new ArrayList<>();
        for (Sezione s : r.sezioni) {
            h.append("<details class=\"sezione\" id=\"").append(Html(s.id)).append("\" open>\n<summary><h2>").append(Html(s.titolo))
                    .append("</h2></summary>\n<div class=\"corpo\">\n");
            if (!s.nonDisponibile.isEmpty()) {
                h.append("<p class=\"avviso\">").append(Html(s.nonDisponibile)).append("</p>\n");
            }
            for (String t : s.testi) {
                h.append("<p>").append(Testo(t)).append("</p>\n");
            }
            if (!s.coppie.isEmpty()) {
                h.append("<dl class=\"coppie\">\n");
                for (String[] c : s.coppie) {
                    h.append("<div><dt>").append(Html(c[0])).append("</dt><dd>").append(Testo(c[1])).append("</dd></div>\n");
                }
                h.append("</dl>\n");
            }
            for (Tabella t : s.tabelle) {
                int indice = tutte.size();
                tutte.add(t);
                h.append("<div class=\"blocco\"><h3>").append(Html(t.titolo)).append("</h3>\n");
                for (String n : t.note) {
                    h.append("<p class=\"nota\">").append(Testo(n)).append("</p>\n");
                }
                h.append("<div class=\"tabella\" data-indice=\"").append(indice).append("\"></div>\n<noscript>");
                if (t.righe.size() <= RIGHE_SENZA_SCRIPT) {
                    TabellaStatica(h, t);
                } else {
                    h.append("<p class=\"avviso\">Questa tabella ha ").append(t.righe.size()).append(" righe e si legge solo con gli script attivi.</p>");
                }
                h.append("</noscript>\n</div>\n");
            }
            h.append("</div>\n</details>\n");
        }
        h.append("</main>\n<footer>Report generato dal programma, senza collegamenti a internet. Non sostituisce i quadri della dichiarazione.</footer>\n");

        h.append("<script type=\"application/json\" id=\"dati\">").append(DatiJson(tutte)).append("</script>\n");
        h.append("<script>\n").append(Risorsa(RISORSA_SCRIPT)).append("\n</script>\n</body>\n</html>\n");
        return h.toString();
    }

    private static void TabellaStatica(StringBuilder h, Tabella t) {
        h.append("<div class=\"scorri\"><table><thead><tr>");
        for (Colonna c : t.colonne) {
            h.append("<th>").append(Html(c.titolo())).append("</th>");
        }
        h.append("</tr></thead><tbody>");
        for (String[] riga : t.righe) {
            h.append("<tr>");
            for (int i = 0; i < t.colonne.size(); i++) {
                h.append(t.colonne.get(i).numerica() ? "<td class=\"num\">" : "<td>").append(Testo(i < riga.length ? riga[i] : "")).append("</td>");
            }
            h.append("</tr>");
        }
        h.append("</tbody></table></div>");
    }

    // =================================================================================================
    // DATI PER LO SCRIPT
    // =================================================================================================
    /**
     * @return le tabelle come JSON da mettere dentro {@code <script type="application/json">}: ogni {@code <}, {@code >}, {@code &}
     *         e i separatori di riga Unicode sono scritti con la sequenza di escape Unicode, così nessun testo può chiudere il tag o aprirne un altro
     */
    static String DatiJson(List<Tabella> tabelle) {
        JSONArray a = new JSONArray();
        for (Tabella t : tabelle) {
            JSONObject o = new JSONObject();
            o.put("id", t.id);
            JSONArray colonne = new JSONArray();
            for (Colonna c : t.colonne) {
                JSONObject jc = new JSONObject();
                jc.put("t", c.titolo());
                jc.put("n", c.numerica());
                jc.put("f", c.filtro());
                jc.put("s", c.somma());
                colonne.put(jc);
            }
            o.put("colonne", colonne);
            JSONArray righe = new JSONArray();
            for (String[] riga : t.righe) {
                JSONArray jr = new JSONArray();
                for (int i = 0; i < t.colonne.size(); i++) {
                    jr.put(i < riga.length && riga[i] != null ? FunzioniDate.DataItaliana(riga[i]) : "");
                }
                righe.put(jr);
            }
            o.put("righe", righe);
            if (!t.dettagli.isEmpty()) {
                JSONArray colDett = new JSONArray();
                for (String c : t.colonneDettaglio) {
                    colDett.put(c);
                }
                o.put("colonneDettaglio", colDett);
                JSONObject dett = new JSONObject();
                for (Map.Entry<Integer, List<String[]>> e : t.dettagli.entrySet()) {
                    JSONArray rr = new JSONArray();
                    for (String[] r : e.getValue()) {
                        JSONArray jr = new JSONArray();
                        for (int i = 0; i < t.colonneDettaglio.size(); i++) {
                            jr.put(i < r.length && r[i] != null ? FunzioniDate.DataItaliana(r[i]) : "");
                        }
                        rr.put(jr);
                    }
                    dett.put(String.valueOf(e.getKey()), rr);
                }
                o.put("dettagli", dett);
            }
            a.put(o);
        }
        return Sicuro(a.toString());
    }

    /** Rende una stringa JSON innocua dentro un tag {@code <script>}. */
    static String Sicuro(String json) {
        StringBuilder s = new StringBuilder(json.length() + 64);
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            switch (c) {
                case '<' -> s.append("\\u003c");
                case '>' -> s.append("\\u003e");
                case '&' -> s.append("\\u0026");
                case 0x2028 -> s.append("\\u2028");
                case 0x2029 -> s.append("\\u2029");
                default -> s.append(c);
            }
        }
        return s.toString();
    }

    /**
     * Un testo dei dati nel codice HTML: le date si mostrano in formato italiano, come nel programma. Nelle tabelle lo script le ordina
     * e le cerca come date (funzione {@code chiave} di {@code report.js}), quindi chi prepara i dati può scriverle nelle due forme.
     */
    private static String Testo(String testo) {
        return Html(FunzioniDate.DataItaliana(testo));
    }

    /** Il testo come contenuto o valore di attributo HTML: ogni carattere speciale diventa un'entità. */
    static String Html(String testo) {
        if (testo == null) {
            return "";
        }
        StringBuilder s = new StringBuilder(testo.length() + 16);
        for (int i = 0; i < testo.length(); i++) {
            char c = testo.charAt(i);
            switch (c) {
                case '&' -> s.append("&amp;");
                case '<' -> s.append("&lt;");
                case '>' -> s.append("&gt;");
                case '"' -> s.append("&quot;");
                case '\'' -> s.append("&#39;");
                default -> s.append(c);
            }
        }
        return s.toString();
    }

    private static String Risorsa(String percorso) {
        try (InputStream in = Principale_ReportHtml.class.getResourceAsStream(percorso)) {
            if (in == null) {
                throw new IllegalStateException("risorsa mancante: " + percorso);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("</script", "<\\/script").replace("</style", "<\\/style");
        } catch (IOException e) {
            throw new IllegalStateException("risorsa non leggibile: " + percorso, e);
        }
    }
}
