package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Dichiarazione;
import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Famiglia;
import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.StatoFile;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import java.io.File;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * I testi, gli stati e le righe della scheda <i>Archivio dichiarazioni</i> (24/12/2026), senza componenti. Legge soltanto: l'archivio è in
 * {@link Dichiarazioni}, le azioni in {@link Principale_Dichiarazioni}, il disegno in {@link GUI_ArchivioDichiarazioni_Pannello}.
 *
 * <p>Tre stati soli. <b>Presentata</b> è la definitiva dell'archivio ({@link Dichiarazione#Definitiva}, nome che resta nel manifest),
 * <b>In preparazione</b> quella che segue le risposte ({@link Principale_DichiarazioneAnno#InPreparazione}), <b>Bozza</b> tutte le altre.</p>
 */
final class Principale_ArchivioVista {

    private Principale_ArchivioVista() {
    }

    // ------------------------------------------------------------------------------------------------ una dichiarazione

    static StatoAnno Stato(Dichiarazione d) {
        if (d.Definitiva) return new StatoAnno("Presentata", SezioniUI.Colore.VERDE, "");
        return Principale_DichiarazioneAnno.InPreparazione(d) ? new StatoAnno("In preparazione", SezioniUI.Colore.BLU, "I suoi PDF seguono le risposte che dai")
                : new StatoAnno("Bozza", SezioniUI.Colore.GRIGIO, "Non è segnata come presentata e non cambia più");
    }

    /** {@code T/RT 2025}, e per la DSU l'anno in cui si presenta: {@code DSU 2027}. */
    static String Nome(Dichiarazione d) {
        return d.Fam == Famiglia.ISEE ? d.Descrizione().replaceFirst(" \\(.*", "") : d.Descrizione();
    }

    /** Il giorno che conta per lo stato: quando è stata presentata, o l'ultima volta che è cambiata. ISO, come nel manifest. */
    static String Quando(Dichiarazione d) {
        String q = d.Definitiva && !d.DefinitivaDal.isEmpty() ? d.DefinitivaDal : !d.Aggiornata.isEmpty() ? d.Aggiornata : d.Creata;
        return q.length() > 10 ? q.substring(0, 10) : q;
    }

    /** Il risultato in due parole: la plusvalenza, il bollo o il patrimonio. */
    static String InBreve(Dichiarazione d) {
        if (d.Fam == Famiglia.RW) return "Bollo " + Soldi(d.Totali.get(Principale_Dichiarazioni.TOT_RW_IC));
        if (d.Fam == Famiglia.ISEE) return "Patrimonio " + Soldi(d.Totali.get(Principale_Dichiarazioni.TOT_ISEE_VALORE));
        String plus = d.Totali.get(Principale_Dichiarazioni.TOT_RT_PLUS);
        BigDecimal b = Numero(plus);
        return (b != null && b.signum() < 0 ? "Minusvalenza " : "Plusvalenza ") + Soldi(plus);
    }

    /** Il numero di un valore del manifest, {@code null} se è un testo. */
    static BigDecimal Numero(String v) {
        try {
            return v == null ? null : new BigDecimal(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Un importo del manifest come si legge, il testo com'è se non è un numero, un trattino se manca. */
    static String Soldi(String v) {
        if (v == null || v.isBlank()) return "-";
        BigDecimal b = Numero(v);
        return b == null ? v : SezioniUI.ConSimbolo(b);
    }

    /** La nota breve della soglia dei 51.645,69 euro, se c'è, poi quella dell'utente. Solo per la lettura. */
    static String NotaElenco(Dichiarazione d) {
        String soglia = Principale_RT_Soglia.NotaElenco(d.Totali), utente = d.Nota.replace('\n', ' ');
        if (soglia.isEmpty() || utente.isBlank()) return soglia.isEmpty() ? utente : soglia;
        return soglia + " - " + utente;
    }

    static String NotaEAllegati(Dichiarazione d) {
        String nota = NotaElenco(d), allegati = d.Allegati.isEmpty() ? "" : Quanti(d.Allegati.size(), "allegato", "allegati");
        return allegati.isEmpty() || nota.isEmpty() ? allegati + nota : allegati + ". " + nota;
    }

    static String Quanti(int n, String uno, String tanti) {
        return n + " " + (n == 1 ? uno : tanti);
    }

    /** {@code 20/12/2026 alle 18:40}, dalla data e ora del manifest. */
    static String Istante(String iso) {
        return iso.length() < 16 ? FunzioniDate.DataItaliana(iso) : FunzioniDate.DataItaliana(iso.substring(0, 10)) + " alle " + iso.substring(11, 16);
    }

    private static String Giorno(String iso) {
        return FunzioniDate.DataItaliana(iso.length() > 10 ? iso.substring(0, 10) : iso);
    }

    /** La riga sotto il nome: quando è stata presentata e quando preparata. */
    static String Storia(Dichiarazione d) {
        String dsu = d.Fam == Famiglia.ISEE ? "Patrimonio al 31/12/" + d.Anno + "\n" : "";
        return dsu + (d.Definitiva ? "Presentata il " + Giorno(d.DefinitivaDal) + ", preparata il " + Giorno(d.Creata) : "Preparata il " + Istante(d.Creata));
    }

    // ------------------------------------------------------------------------------------------------ anni

    private static int Posto(Dichiarazione d) {
        return d.Definitiva ? 0 : Principale_DichiarazioneAnno.InPreparazione(d) ? 1 : 2;
    }

    private static int Quadro(Dichiarazione d) {
        return d.Fam == Famiglia.RT ? 0 : d.Fam == Famiglia.RW ? 1 : 2;
    }

    /** Dall'anno più recente, e in un anno prima quella presentata, poi quella in preparazione, poi le bozze dalla più recente. */
    static List<Dichiarazione> Ordina(Collection<Dichiarazione> tutte) {
        List<Dichiarazione> l = new ArrayList<>(tutte);
        l.sort(Comparator.comparing((Dichiarazione d) -> d.Anno).reversed().thenComparingInt(Principale_ArchivioVista::Posto)
                .thenComparingInt(Principale_ArchivioVista::Quadro).thenComparing(Comparator.comparing((Dichiarazione d) -> d.Creata).reversed()));
        return l;
    }

    static List<Dichiarazione> DellAnno(Collection<Dichiarazione> tutte, String anno) {
        return Ordina(tutte.stream().filter(d -> d.Anno.equals(anno)).toList());
    }

    /** Gli anni con almeno una dichiarazione, dal più vecchio. */
    static List<String> Anni(Collection<Dichiarazione> tutte) {
        return tutte.stream().map(d -> d.Anno).distinct().sorted().toList();
    }

    /** La carta di un anno: lo stato, i quadri che ha e da quando. */
    record Anno(StatoAnno stato, String quadri, String quando) {
    }

    /**
     * L'anno è presentato quando lo sono tutti i quadri che ha. La DSU non conta, si presenta altrove e in un altro momento: decide lei solo
     * se l'anno non ha altro.
     */
    static Anno RiassuntoAnno(List<Dichiarazione> dellAnno) {
        List<Dichiarazione> quadri = dellAnno.stream().filter(d -> d.Fam != Famiglia.ISEE).toList();
        if (quadri.isEmpty()) quadri = dellAnno;
        Set<Famiglia> ci = new LinkedHashSet<>(), presentati = new LinkedHashSet<>();
        for (Dichiarazione d : quadri) {
            ci.add(d.Fam);
            if (d.Definitiva) presentati.add(d.Fam);
        }
        String presentata = quadri.stream().filter(d -> d.Definitiva).map(d -> d.DefinitivaDal).max(Comparator.naturalOrder()).orElse("");
        List<Dichiarazione> inCorso = quadri.stream().filter(Principale_DichiarazioneAnno::InPreparazione).toList();
        String aggiornata = inCorso.stream().map(Principale_ArchivioVista::Quando).max(Comparator.naturalOrder()).orElse("");
        StatoAnno stato;
        String quando;
        if (presentati.equals(ci)) {
            stato = new StatoAnno("Presentata", SezioniUI.Colore.VERDE, "");
            quando = "presentata il " + Giorno(presentata) + (inCorso.isEmpty() ? "" : ", nuova versione in corso");
        } else if (!presentati.isEmpty()) {
            stato = new StatoAnno("In parte", SezioniUI.Colore.ARANCIO, "");
            quando = "presentato solo il " + presentati.iterator().next().Etichetta;
        } else if (!inCorso.isEmpty()) {
            stato = new StatoAnno("In preparazione", SezioniUI.Colore.BLU, "");
            quando = "aggiornata il " + Giorno(aggiornata);
        } else {
            stato = new StatoAnno("Solo bozze", SezioniUI.Colore.GRIGIO, "");
            quando = "preparata il " + Giorno(quadri.stream().map(d -> d.Creata).max(Comparator.naturalOrder()).orElse(""));
        }
        Set<String> nomi = new LinkedHashSet<>();
        dellAnno.stream().sorted(Comparator.comparingInt(Principale_ArchivioVista::Quadro)).forEach(d -> nomi.add(d.Fam.Etichetta));
        return new Anno(stato, String.join(", ", nomi), quando);
    }

    // ------------------------------------------------------------------------------------------------ file

    /** Il nome di un file come si legge: {@code Quadro RT}, {@code Dettaglio del calcolo}, il nome dell'allegato senza il prefisso. */
    static String NomeFile(String file) {
        if (file.startsWith(Dichiarazioni.PREFISSO_ALLEGATO)) return file.substring(Dichiarazioni.PREFISSO_ALLEGATO.length());
        if (file.startsWith("Dettaglio_")) return "Dettaglio del calcolo";
        if (file.startsWith("Report_")) return "Report";
        if (file.startsWith("Prospetto_DSU")) return "Prospetto DSU";
        Matcher m = QUADRO.matcher(file);
        return m.matches() ? "Quadro " + m.group(1) : file;
    }

    private static final Pattern QUADRO = Pattern.compile("Quadro_([A-Z]+)_.*");

    static String TipoFile(String file) {
        String f = file.toLowerCase();
        return f.endsWith(".pdf") ? "PDF" : f.endsWith(".xlsx") ? "Excel" : f.endsWith(".html") ? "Pagina web" : f.contains(".") ? f.substring(f.lastIndexOf('.') + 1).toUpperCase() : "File";
    }

    static long DaVerificare(Map<String, StatoFile> integrita) {
        return integrita.values().stream().filter(s -> s != StatoFile.INTEGRO).count();
    }

    static StatoAnno Integrita(Map<String, StatoFile> integrita) {
        long n = DaVerificare(integrita);
        return n == 0 ? new StatoAnno("Integri", SezioniUI.Colore.VERDE, "I file sono quelli scritti dal programma")
                : new StatoAnno(n + " da verificare", SezioniUI.Colore.ARANCIO, "Dei file mancano o sono cambiati dopo la generazione");
    }

    /** L'avviso sui file, titolo e testo, vuoti se sono tutti integri. */
    static String[] AvvisoFile(Map<String, StatoFile> integrita) {
        int mancanti = 0, alterati = 0;
        for (StatoFile s : integrita.values()) {
            if (s == StatoFile.MANCANTE) mancanti++;
            else if (s == StatoFile.ALTERATO) alterati++;
        }
        if (mancanti + alterati == 0) return new String[] {"", ""};
        List<String> parti = new ArrayList<>();
        if (alterati > 0) parti.add(Quanti(alterati, "file cambiato", "file cambiati") + " dopo la generazione");
        if (mancanti > 0) parti.add(Quanti(mancanti, "file non c'è più", "file non ci sono più"));
        return new String[] {String.join(", ", parti), alterati > 0 ? "Può non essere quello che hai usato per la dichiarazione." : "Nella cartella della dichiarazione manca."};
    }

    /** Un documento di origine copiato nella dichiarazione: nome, sottocartella, stato, percorso. */
    static List<Object[]> Documenti(Dichiarazione d, Map<String, StatoFile> integrita) {
        List<Object[]> righe = new ArrayList<>();
        for (String percorso : d.Documenti.keySet()) {
            String[] p = percorso.split("/");
            String dove = p.length > 2 ? p[p.length - 2] : "";
            righe.add(new Object[] {p[p.length - 1], dove, integrita.getOrDefault(percorso, StatoFile.MANCANTE).Descrizione, percorso});
        }
        return righe;
    }

    /** Quanti documenti di origine e giustificativi sono stati copiati, e con quale scelta. */
    static String TestoDocumenti(Dichiarazione d, Map<String, StatoFile> integrita) {
        String senza = d.MovimentiSenzaDocumento > 0 ? "\n" + Quanti(d.MovimentiSenzaDocumento, "movimento dell'anno non ha", "movimenti dell'anno non hanno") + " un documento di origine." : "";
        if (d.DocumentiInclusi.isBlank() && !d.GiustificativiInclusi) return "Questa dichiarazione non ha una copia dei documenti di origine." + senza;
        String prefisso = Dichiarazioni.CARTELLA_DOCUMENTI + "/" + Dichiarazioni.CartellaGiustificativi(d.Anno) + "/";
        int giustificativi = 0, documenti = 0, daVerificare = 0;
        for (String percorso : d.Documenti.keySet()) {
            if (percorso.startsWith(prefisso)) giustificativi++;
            else documenti++;
            if (integrita.getOrDefault(percorso, StatoFile.MANCANTE) != StatoFile.INTEGRO) daVerificare++;
        }
        boolean origine = Dichiarazioni.INCLUSI_ANNO.equals(d.DocumentiInclusi) || Dichiarazioni.INCLUSI_TUTTI.equals(d.DocumentiInclusi);
        String inclusi = Dichiarazioni.INCLUSI_TUTTI.equals(d.DocumentiInclusi) ? "con movimenti del " + d.Anno + " e degli anni precedenti" : "con movimenti del " + d.Anno;
        //Con i soli giustificativi l'indice dei documenti di origine non conta: non c'è nessun documento di origine
        String testo = !origine || documenti == 0 ? "Documenti di origine non inclusi" : documenti + " file " + inclusi + ", indice compreso";
        if (d.GiustificativiInclusi) testo += ", più " + Quanti(giustificativi, "giustificativo di spesa", "giustificativi di spesa");
        if (documenti + giustificativi > 0) testo += ", " + (daVerificare == 0 ? "tutti integri" : daVerificare + " da verificare");
        return testo + "." + senza;
    }

    // ------------------------------------------------------------------------------------------------ valori

    /** I righi di un W/RW: rigo, che cosa, periodo, valore iniziale, finale, giorni, bollo, stato estero, errori. */
    static List<Object[]> RighiRW(Dichiarazione d) {
        List<Object[]> righe = new ArrayList<>();
        for (Map<String, String> r : d.Righi) {
            righe.add(new Object[] {Principale_RW_Vista.NomeGruppo(r.getOrDefault("Rigo", "")), Principale_RW_Vista.CheCosa(r.getOrDefault("Natura", "")), r.getOrDefault("Periodo", ""),
                r.getOrDefault("Valore iniziale", ""), r.getOrDefault("Valore finale", ""), r.getOrDefault("Giorni", ""),
                "SI".equalsIgnoreCase(r.getOrDefault("Bollo pagato", "")) ? "già pagato" : r.getOrDefault("IC dovuta", ""), r.getOrDefault("Stato estero", ""),
                Principale_RW_Vista.TestoErrore(r.getOrDefault("Errori", "")).replace('\n', ' ')});
        }
        return righe;
    }

    /** Da dove viene la plusvalenza di un T/RT: tipologia e importo. */
    static List<Object[]> RighiRT(Dichiarazione d) {
        List<Object[]> righe = new ArrayList<>();
        for (Map<String, String> r : d.Righi) righe.add(new Object[] {Principale_RW_Vista.Tipo(r.getOrDefault("Tipologia", "")), r.getOrDefault("Plusvalenza", "")});
        return righe;
    }

    /**
     * I rapporti di un prospetto DSU: nome, sezione, tipo, identificativo, operatore, valore al 31/12, giacenza media, media informativa dei
     * rapporti 99, date di inizio e fine, quello che c'è da sapere (avvisi, valore incompleto).
     */
    static List<Object[]> RighiDSU(Dichiarazione d) {
        List<Object[]> righe = new ArrayList<>();
        for (Map<String, String> r : d.Righi) {
            List<String> note = new ArrayList<>();
            if (!r.getOrDefault("Valore incompleto", "").isBlank()) note.add("Valore incompleto");
            BigDecimal avvisi = Numero(r.get("Avvisi"));
            if (avvisi != null && avvisi.signum() > 0) note.add(Quanti(avvisi.intValue(), "avviso", "avvisi"));
            righe.add(new Object[] {r.getOrDefault("Rapporto", ""), r.getOrDefault("Sezione", ""), r.getOrDefault("Tipo rapporto", ""), r.getOrDefault("Identificativo", ""),
                r.getOrDefault("Codice operatore", ""), r.getOrDefault("Valore al 31/12", ""), r.getOrDefault("Giacenza media", ""), r.getOrDefault(Principale_ISEE_Prospetto.RIGO_MEDIA, ""),
                r.getOrDefault("Data inizio", ""), r.getOrDefault("Data fine", ""), String.join(", ", note)});
        }
        return righe;
    }

    /** Le voci del manifest che sono conteggi e non importi. */
    private static final Set<String> CONTEGGI = Set.of("Righi", "Giorni", "Avvisi", Principale_ISEE_Prospetto.TOT_DSU, Principale_ISEE_Prospetto.TOT_RAPPORTI, "Tipo rapporto", "Codice operatore", "Identificativo");

    /** Una voce del manifest come si legge: l'imposta sulle cripto-attività è il bollo, come nelle altre schede. */
    static String Voce(String voce) {
        return voce.equals(Principale_Dichiarazioni.TOT_RW_IC) ? "Bollo dovuto" : voce.replace("IC dovuta", "Bollo dovuto").replace("(crypto)", "(cripto-attività)");
    }

    /** Il valore di una voce: gli importi in formato italiano, conteggi e testi come sono. */
    static String Valore(String voce, String valore) {
        String v = valore == null ? "" : valore.trim();
        return v.isEmpty() || CONTEGGI.contains(voce) || Numero(v) == null ? v : Soldi(v);
    }

    /** Tutto quello che la dichiarazione dice di sé e i suoi totali: voce, valore. */
    static List<Object[]> Dati(Dichiarazione d) {
        List<Object[]> righe = new ArrayList<>();
        for (Map.Entry<String, String> e : d.Totali.entrySet()) righe.add(new Object[] {Voce(e.getKey()), Valore(e.getKey(), e.getValue()).replace('\n', ' ')});
        righe.add(new Object[] {"Preparata il", Istante(d.Creata) + ", versione " + d.Versione});
        if (!d.Aggiornata.isEmpty()) righe.add(new Object[] {"PDF riscritti il", Istante(d.Aggiornata)});
        if (d.Definitiva) righe.add(new Object[] {"Segnata come presentata il", Istante(d.DefinitivaDal)});
        righe.add(new Object[] {"Errori quando è stata preparata", d.Errori.isBlank() ? "nessuno" : SenzaNumeri(d.Errori)});
        if (!d.Contribuente.isBlank()) righe.add(new Object[] {"Contribuente", d.Contribuente});
        if (!d.CodiceFiscale.isBlank()) righe.add(new Object[] {"Codice fiscale", d.CodiceFiscale});
        if (!d.ProfiloNome.isBlank() || Dichiarazioni.DaAltroProfilo(d)) righe.add(new Object[] {"Profilo", NomeProfilo(d) + (Dichiarazioni.DaAltroProfilo(d) ? ", diverso dal profilo aperto" : "")});
        if (!d.Backup.isBlank()) {
            righe.add(new Object[] {"Backup dei dati", d.Backup + (new File(VarStatiche.getCartella_ArchivioBackup(), d.Backup).isFile() ? "" : " (non più presente)")});
        }
        return righe;
    }

    static String NomeProfilo(Dichiarazione d) {
        return d.ProfiloNome.isBlank() ? ProfiliUtente.NOME_PREDEFINITO : d.ProfiloNome;
    }

    static List<Object[]> Opzioni(Dichiarazione d) {
        List<Object[]> righe = new ArrayList<>();
        d.Opzioni.forEach((k, v) -> righe.add(new Object[] {k, v}));
        return righe;
    }

    /** I quattro numeri in evidenza nella scheda di destra: nome, testo, valore del manifest se va colorato secondo il segno. */
    static List<String[]> InEvidenza(Dichiarazione d) {
        Map<String, String> t = d.Totali;
        if (d.Fam == Famiglia.RT) {
            return List.of(new String[] {"Plusvalenza", Soldi(t.get(Principale_Dichiarazioni.TOT_RT_PLUS)), t.get(Principale_Dichiarazioni.TOT_RT_PLUS)}, new String[] {"Latente", Soldi(t.get("Plusvalenze latenti")), null},
                    new String[] {"Corrispettivi", Soldi(t.get(Principale_Dichiarazioni.TOT_RT_CORRISPETTIVI)), null}, new String[] {"Costi", Soldi(t.get(Principale_Dichiarazioni.TOT_RT_COSTI)), null});
        }
        if (d.Fam == Famiglia.RW) {
            return List.of(new String[] {"Bollo dovuto", Soldi(t.get(Principale_Dichiarazioni.TOT_RW_IC)), null}, new String[] {"Righi", t.getOrDefault("Righi", String.valueOf(d.Righi.size())), null},
                    new String[] {"Valore iniziale", Soldi(t.get(Principale_Dichiarazioni.TOT_RW_INIZIALE)), null}, new String[] {"Valore finale", Soldi(t.get(Principale_Dichiarazioni.TOT_RW_FINALE)), null});
        }
        return List.of(new String[] {"Patrimonio al 31/12", Soldi(t.get(Principale_Dichiarazioni.TOT_ISEE_VALORE)), null},
                new String[] {"Rapporti", t.getOrDefault(Principale_ISEE_Prospetto.TOT_RAPPORTI, String.valueOf(d.Righi.size())), null});
    }

    // ------------------------------------------------------------------------------------------------ confronto

    private static final Pattern NUMERO_GRUPPO = Pattern.compile("\\d+ \\( ([^()]*) \\)");

    /** I gruppi wallet col solo nome, senza il numero del rigo. */
    private static String SenzaNumeri(String testo) {
        return NUMERO_GRUPPO.matcher(testo).replaceAll(m -> Matcher.quoteReplacement(m.group(1)));
    }

    /** Gli errori che c'erano quando la dichiarazione è stata preparata, come una frase. */
    static String TestoErrori(Dichiarazione d) {
        String t = Maiuscola(SenzaNumeri(d.Errori.trim()));
        return t.isEmpty() || t.endsWith(".") ? t : t + ".";
    }

    /** Le differenze di {@link Dichiarazioni#Confronta} come si leggono: voce, prima, dopo. */
    static List<Object[]> Differenze(Dichiarazione prima, Dichiarazione dopo) {
        List<Object[]> righe = new ArrayList<>();
        for (String[] x : Dichiarazioni.Confronta(prima, dopo)) {
            String voce = x[0], campo = voce.startsWith("Rigo ") && voce.contains(": ") ? voce.substring(voce.lastIndexOf(": ") + 2) : voce;
            righe.add(new Object[] {SenzaNumeri(Voce(voce)), Confrontato(campo, x[1]), Confrontato(campo, x[2])});
        }
        return righe;
    }

    private static String Confrontato(String campo, String valore) {
        String v = SenzaNumeri(campo.startsWith("Opzione: ") ? valore : Valore(campo, valore));
        return v.isBlank() ? "(vuoto)" : v;
    }

    /** L'intestazione di una colonna del confronto: due bozze dello stesso giorno si distinguono dall'ora. */
    static String Colonna(Dichiarazione d) {
        return Nome(d) + ", " + (d.Definitiva ? "presentata il " + Giorno(d.DefinitivaDal) : Stato(d).testo().toLowerCase() + " del " + Istante(d.Creata));
    }

    // ------------------------------------------------------------------------------------------------ continuità

    /** L'esito del confronto con l'anno prima: titolo, testo, colore, e le righe della tabella (vuote se il confronto non si fa). */
    record Continuo(String titolo, String testo, SezioniUI.Colore colore, List<Object[]> righe) {
    }

    /**
     * Confronta il valore iniziale di ogni rigo con quello finale della W/RW <b>presentata</b> dell'anno prima, alle condizioni di
     * {@link Dichiarazioni#ConfrontaContinuita}. Si chiama solo quando l'utente apre la vista: con molte opzioni di calcolo i due valori
     * differiscono per costruzione, e un avviso automatico sarebbe quasi sempre falso.
     */
    static Continuo Continuita(Dichiarazione d, Collection<Dichiarazione> tutte) {
        String prima = AnnoPrima(d.Anno);
        Dichiarazione p = tutte.stream().filter(x -> x.Definitiva && x.Fam == Famiglia.RW && x.Anno.equals(prima)).findFirst().orElse(null);
        if (p == null) return new Continuo("Nessun confronto possibile", "Nell'archivio non c'è una W/RW presentata per il " + prima + ".", SezioniUI.Colore.GRIGIO, List.of());
        Dichiarazioni.Continuita c = Dichiarazioni.ConfrontaContinuita(p, d);
        if (!c.NonVerificabile.isEmpty()) return new Continuo("Con queste opzioni i due anni non si confrontano", c.NonVerificabile, SezioniUI.Colore.GRIGIO, List.of());
        List<Object[]> righe = new ArrayList<>();
        int diversi = 0;
        for (Dichiarazioni.RigoContinuo x : c.Righi) {
            BigDecimal f = Numero(x.finale()), i = Numero(x.iniziale());
            if (!x.coincide()) diversi++;
            righe.add(new Object[] {Principale_RW_Vista.NomeGruppo(x.rigo()), x.finale(), x.iniziale(), x.coincide() || f == null || i == null ? "" : i.subtract(f).toPlainString(), x.coincide() ? "Coincide" : "Diverso"});
        }
        for (String x : c.NonConfrontati) {
            int k = x.indexOf(": ");
            righe.add(new Object[] {Principale_RW_Vista.NomeGruppo(k < 0 ? x : x.substring(0, k)), "", "", "", k < 0 ? "Non confrontato" : Maiuscola(x.substring(k + 2))});
        }
        if (diversi == 0) {
            return new Continuo(c.Confrontati == 0 ? "Nessun rigo da confrontare" : "I valori finali del " + prima + " coincidono con quelli iniziali del " + d.Anno, Quanti(c.Confrontati, "rigo confrontato", "righi confrontati") + ", all'euro come nel quadro.",
                    c.Confrontati == 0 ? SezioniUI.Colore.GRIGIO : SezioniUI.Colore.VERDE, righe);
        }
        String testo = "Il valore finale presentato per il " + prima + " è diverso da quello iniziale del " + d.Anno + ".";
        if (!c.OpzioniInUnaSola.isEmpty()) testo += "\nPuò dipendere da un'opzione che vale per uno solo dei due anni: " + String.join(", ", c.OpzioniInUnaSola) + ".";
        return new Continuo(Quanti(diversi, "rigo", "righi") + " su " + c.Confrontati + " non " + (diversi == 1 ? "coincide" : "coincidono"), testo, SezioniUI.Colore.ARANCIO, righe);
    }

    static String Maiuscola(String t) {
        return t.isEmpty() ? t : Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    static String AnnoPrima(String anno) {
        try {
            return String.valueOf(Integer.parseInt(anno.trim()) - 1);
        } catch (NumberFormatException e) {
            return "";
        }
    }
}
