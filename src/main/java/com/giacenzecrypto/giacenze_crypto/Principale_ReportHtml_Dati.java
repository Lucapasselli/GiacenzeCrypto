package com.giacenzecrypto.giacenze_crypto;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Raccoglie i dati di un anno e li mette nel {@link Principale_ReportHtml.Report}.
 *
 * <p>Non calcola niente di fiscale: ogni sezione legge quello che il programma ha già, con la stessa regola della sua scheda
 * (plusvalenze per aliquota, quadratura per cessione, giustificativi, copertura per rapporto, versamenti). Il report è
 * <b>informativo</b>: non entra nel manifest, nei totali né nel confronto con le definitive.
 * <ul>
 * <li>Il W/RW ha riepilogo, giustificativi, copertura e versamenti. Il T/RT ha in più le plusvalenze per aliquota e la quadratura,
 * che parlano di cessioni.</li>
 * <li>Una sezione che non riesce a costruirsi dice solo «non disponibile»: il report esiste comunque, e una sezione guasta non
 * impedisce di archiviare una dichiarazione.</li>
 * <li>Mai nome, codice fiscale o dati anagrafici del profilo.</li>
 * </ul>
 */
final class Principale_ReportHtml_Dati {

    private Principale_ReportHtml_Dati() {
    }

    private static final DateTimeFormatter FMT_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FMT_DATA_ORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /** @return il nome del file del report di una dichiarazione, per esempio {@code Report_RT_2025.html} */
    static String NomeFile(Dichiarazioni.Dichiarazione d) {
        return "Report_" + d.Fam.Sigla + "_" + d.Anno + ".html";
    }

    /** @return vero se per questa famiglia esiste un report (non per la DSU, il cui anno è quello del patrimonio) */
    static boolean Previsto(Dichiarazioni.Dichiarazione d) {
        return d != null && (d.Fam == Dichiarazioni.Famiglia.RW || d.Fam == Dichiarazioni.Famiglia.RT);
    }

    // =================================================================================================
    // SCRITTURA
    // =================================================================================================
    /**
     * Scrive il report di una dichiarazione in una cartella. Non lancia eccezioni per un dato che manca (la sezione lo dice):
     * solo per un errore di scrittura.
     *
     * @param quadratura le cessioni già controllate per l'Excel della stessa dichiarazione, o {@code null} per calcolarle qui
     *        (serve che Excel e report dicano la stessa cosa)
     */
    static void Scrivi(File cartella, Dichiarazioni.Dichiarazione d, Principale_QuadraturaCessioni.Esito quadratura) throws IOException {
        Principale_ReportHtml.Report r = Costruisci(d, quadratura, LocalDateTime.now());
        Files.write(new File(cartella, NomeFile(d)).toPath(), Principale_ReportHtml.Genera(r).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Come {@link #Scrivi}, per il flusso di archiviazione: se il report non riesce non lancia niente e non lascia un file a metà,
     * così la dichiarazione si archivia senza (è un file informativo, vedi {@link Principale_Dichiarazioni#Genera}).
     *
     * @return vero se il file è stato scritto
     */
    static boolean ScriviSenzaBloccare(File cartella, Dichiarazioni.Dichiarazione d, Principale_QuadraturaCessioni.Esito quadratura) {
        try {
            Scrivi(cartella, d, quadratura);
            return true;
        } catch (IOException | RuntimeException e) {
            LoggerGC.ScriviErrore(e);
            new File(cartella, NomeFile(d)).delete();
            return false;
        }
    }

    // =================================================================================================
    // COSTRUZIONE
    // =================================================================================================
    /**
     * @param d la dichiarazione di cui è il report: quella che si sta archiviando, oppure una già archiviata
     * @param quadratura le cessioni già controllate, o {@code null} per calcolarle ora (solo per il T/RT)
     */
    static Principale_ReportHtml.Report Costruisci(Dichiarazioni.Dichiarazione d, Principale_QuadraturaCessioni.Esito quadratura, LocalDateTime adesso) {
        int anno = Integer.parseInt(d.Anno.trim());
        boolean rt = d.Fam == Dichiarazioni.Famiglia.RT;
        Principale_ReportHtml.Report r = new Principale_ReportHtml.Report();
        r.titolo = "Report " + d.Descrizione();
        r.intestazione.add(new String[]{"Quadro", d.Descrizione()});
        r.intestazione.add(new String[]{"Dati al", adesso.format(FMT_DATA_ORA)});
        if (!d.Creata.isBlank()) {
            r.intestazione.add(new String[]{"Dichiarazione archiviata il", d.Creata});
        }
        r.intestazione.add(new String[]{"Versione del programma", VarStatiche.Versione == null ? "" : VarStatiche.Versione});

        r.sezioni.add(Protetta("riepilogo", "Riepilogo", () -> SezioneRiepilogo(d)));
        if (rt) {
            r.sezioni.add(Protetta("aliquote", "Plusvalenze per aliquota", () -> SezioneAliquote(anno, d, MovimentiDellAnno(anno), EmoneyToken.Carica())));
            r.sezioni.add(Protetta("quadratura", "Quadratura per cessione", () -> SezioneQuadratura(anno,
                    quadratura != null ? quadratura : Principale_QuadraturaCessioni.CalcolaAnno(d.Anno.trim()))));
        }
        r.sezioni.add(Protetta("giustificativi", "Giustificativi di spesa", () -> SezioneGiustificativi(anno, Principale_Giustificativi.Righe())));
        r.sezioni.add(Protetta("copertura", "Copertura documentale", () -> SezioneCopertura(anno,
                Principale_CoperturaRapporti.Calcola(anno, DocumentiFonte.Elenco(), LocalDate.now()))));
        r.sezioni.add(Protetta("versamenti", "Versamenti", () -> SezioneVersamenti(anno, d)));
        return r;
    }

    static Principale_ReportHtml.Sezione Protetta(String id, String titolo, Supplier<Principale_ReportHtml.Sezione> costruttore) {
        try {
            return costruttore.get();
        } catch (RuntimeException | Error e) {
            if (e instanceof OutOfMemoryError) {
                throw e;
            }
            LoggerGC.ScriviErrore(e instanceof Exception ex ? ex : new RuntimeException(e));
            Principale_ReportHtml.Sezione s = new Principale_ReportHtml.Sezione(id, titolo);
            s.nonDisponibile = "Questa sezione non è disponibile: non è stato possibile raccogliere i dati.";
            return s;
        }
    }

    private static List<String[]> MovimentiDellAnno(int anno) {
        String prefisso = String.valueOf(anno);
        List<String[]> dellAnno = new ArrayList<>();
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (v != null && v.length > 33 && v[1] != null && v[1].startsWith(prefisso)) {
                dellAnno.add(v);
            }
        }
        return dellAnno;
    }

    // =================================================================================================
    // RIEPILOGO
    // =================================================================================================
    static Principale_ReportHtml.Sezione SezioneRiepilogo(Dichiarazioni.Dichiarazione d) {
        Principale_ReportHtml.Sezione s = new Principale_ReportHtml.Sezione("riepilogo", "Riepilogo");
        s.testo("Valori della dichiarazione come sono stati stampati. Il report non li ricalcola.");
        if (d.Definitiva) {
            s.coppia("Stato", "Presentata il " + d.DefinitivaDal);
        }
        for (java.util.Map.Entry<String, String> e : d.Totali.entrySet()) {
            s.coppia(e.getKey(), e.getValue());
        }
        s.coppia("Errori al momento della stampa", d.Errori.isBlank() ? "nessuno" : d.Errori);
        if (!d.Opzioni.isEmpty()) {
            Principale_ReportHtml.Tabella o = new Principale_ReportHtml.Tabella("opzioni", "Opzioni di calcolo");
            o.colonna(Principale_ReportHtml.Colonna.Testo("Opzione")).colonna(Principale_ReportHtml.Colonna.Testo("Valore"));
            for (java.util.Map.Entry<String, String> e : d.Opzioni.entrySet()) {
                o.riga(e.getKey(), e.getValue());
            }
            s.tabella(o);
        }
        if (!d.Righi.isEmpty()) {
            Set<String> chiavi = new LinkedHashSet<>();
            for (java.util.Map<String, String> rigo : d.Righi) {
                chiavi.addAll(rigo.keySet());
            }
            Principale_ReportHtml.Tabella t = new Principale_ReportHtml.Tabella("righi", "Righi del quadro");
            for (String k : chiavi) {
                t.colonna(Principale_ReportHtml.Colonna.Testo(k));
            }
            for (java.util.Map<String, String> rigo : d.Righi) {
                String[] celle = new String[chiavi.size()];
                int i = 0;
                for (String k : chiavi) {
                    celle[i++] = rigo.getOrDefault(k, "");
                }
                t.riga(celle);
            }
            s.tabella(t);
        }
        return s;
    }

    // =================================================================================================
    // PLUSVALENZE PER ALIQUOTA
    // =================================================================================================
    static Principale_ReportHtml.Sezione SezioneAliquote(int anno, Dichiarazioni.Dichiarazione d, Collection<String[]> movimenti, EmoneyToken.Elenco elenco) {
        Principale_ReportHtml.Sezione s = new Principale_ReportHtml.Sezione("aliquote", "Plusvalenze per aliquota");
        Principale_PlusvalenzeAliquote.Risultato r = Principale_PlusvalenzeAliquote.Calcola(movimenti, elenco);
        s.testo("Tutti i movimenti con plusvalenza del " + anno + ", senza filtri. Non cambia nessun valore dei quadri.");
        String archiviata = d.Totali.get(Principale_Dichiarazioni.TOT_RT_PLUS);
        if (archiviata != null && !archiviata.isBlank()) {
            s.coppia("Plusvalenze del quadro RT", archiviata);
        }
        s.coppia("Plusvalenza dei movimenti", Euro(r.totale.plusvalenza));
        BigDecimal quadro = Principale_Versamenti.Numero(archiviata);
        if (quadro != null && quadro.subtract(r.totale.plusvalenza).abs().compareTo(new BigDecimal("0.01")) > 0) {
            s.testo("Le due plusvalenze sono calcolate in modo indipendente e qui non coincidono: il quadro RT applica le sue regole dell'anno,"
                    + " per esempio la soglia dei 51.645,69 euro per gli anni fino al 2022.");
        }
        if (r.senzaValori > 0) {
            s.testo(r.senzaValori + " movimenti con plusvalenza calcolata hanno corrispettivo o plusvalenza senza un valore numerico: contano per quello che c'è.");
        }

        Principale_ReportHtml.Tabella a = new Principale_ReportHtml.Tabella("aliquote-tab", "Per aliquota");
        a.colonna(Principale_ReportHtml.Colonna.Testo("Aliquota")).colonna(Principale_ReportHtml.Colonna.Numero("Movimenti"))
                .colonna(Principale_ReportHtml.Colonna.Numero("Vendite (euro)")).colonna(Principale_ReportHtml.Colonna.Numero("Costi di carico (euro)"))
                .colonna(Principale_ReportHtml.Colonna.Numero("Plusvalenza (euro)")).colonna(Principale_ReportHtml.Colonna.Numero("Guadagni (euro)"))
                .colonna(Principale_ReportHtml.Colonna.Numero("Perdite (euro)")).colonna(Principale_ReportHtml.Colonna.Numero("Imposta indicativa (euro)"));
        for (int aliquota : Principale_PlusvalenzeAliquote.ALIQUOTE) {
            Principale_PlusvalenzeAliquote.Riga riga = r.perAliquota.get(aliquota);
            if (riga == null) {
                riga = new Principale_PlusvalenzeAliquote.Riga();
            }
            a.riga(aliquota + "%", String.valueOf(riga.movimenti), Euro(riga.vendite), Euro(riga.costi), Euro(riga.plusvalenza),
                    Euro(riga.positivi), Euro(riga.negativi), Euro(Principale_PlusvalenzeAliquote.Imposta(riga.plusvalenza, aliquota)));
        }
        a.riga("Totale", String.valueOf(r.totale.movimenti), Euro(r.totale.vendite), Euro(r.totale.costi), Euro(r.totale.plusvalenza),
                Euro(r.totale.positivi), Euro(r.totale.negativi), Euro(r.impostaTotale()));
        a.note.addAll(NoteAliquote(anno, r));
        s.tabella(a);

        Principale_ReportHtml.Tabella m = new Principale_ReportHtml.Tabella("aliquote-mov", "Movimenti");
        m.colonna(Principale_ReportHtml.Colonna.Testo("Data e ora")).colonna(Principale_ReportHtml.Colonna.Testo("Wallet"))
                .colonna(Principale_ReportHtml.Colonna.Filtro("Tipologia")).colonna(Principale_ReportHtml.Colonna.Testo("Moneta uscita"))
                .colonna(Principale_ReportHtml.Colonna.Numero("Qta uscita")).colonna(Principale_ReportHtml.Colonna.Testo("Moneta entrata"))
                .colonna(Principale_ReportHtml.Colonna.Numero("Qta entrata")).colonna(Principale_ReportHtml.Colonna.Somma("Corrispettivo"))
                .colonna(Principale_ReportHtml.Colonna.Somma("Costo di carico")).colonna(Principale_ReportHtml.Colonna.Somma("Plusvalenza"))
                .colonna(Principale_ReportHtml.Colonna.Filtro("Aliquota")).colonna(Principale_ReportHtml.Colonna.Testo("ID"));
        for (Principale_PlusvalenzeAliquote.Voce voce : r.voci(0)) {
            String[] v = voce.movimento();
            boolean calcolata = "S".equals(v[33]);
            m.riga(FunzioniDate.DataOraAlSecondo(v), (v[3] + " " + v[4]).trim(), v[5], v[8], Qta(Numero(v[10])), v[11], Qta(Numero(v[13])),
                    calcolata ? Euro(Numero(Prestiti.CorrispettivoFiscale(v))) : "", calcolata ? Euro(Numero(DeduzioneCommissioni.CostoFiscale(v))) : "", Euro(Numero(v[19])),
                    voce.categoria().aliquota + "%", v[0]);
        }
        s.tabella(m);
        return s;
    }

    /**
     * Le note sotto la tabella per aliquota: i token E-Money come li dice il dialogo del programma, poi che cos'è l'imposta
     * indicativa <b>di quest'anno</b> (il dialogo parla di tutti gli anni insieme, il report di uno).
     */
    static List<String> NoteAliquote(int anno, Principale_PlusvalenzeAliquote.Risultato r) {
        List<String> note = new ArrayList<>();
        for (String frase : GUI_PlusvalenzeAliquote.TestoNote(r).split("\n")) {
            String f = frase.trim();
            if (f.startsWith("L'imposta mostrata")) {
                break;
            }
            if (!f.isEmpty()) {
                note.add(f);
            }
        }
        note.add("L'imposta indicativa è la plusvalenza di ogni aliquota per l'aliquota stessa, solo per il " + anno + ", e zero dove la somma è negativa.");
        note.add("Non tiene conto di compensazioni fra le due aliquote o con minusvalenze di altri anni.");
        note.add("Non tiene conto nemmeno delle regole del quadro RT dell'anno, per esempio la soglia dei 51.645,69 euro per gli anni fino al 2022.");
        return note;
    }

    // =================================================================================================
    // QUADRATURA PER CESSIONE
    // =================================================================================================
    static Principale_ReportHtml.Sezione SezioneQuadratura(int anno, Principale_QuadraturaCessioni.Esito e) {
        Principale_ReportHtml.Sezione s = new Principale_ReportHtml.Sezione("quadratura", "Quadratura per cessione");
        if (e.vuoto()) {
            s.testo("Nel " + anno + " non ci sono cessioni di cripto-attività da controllare.");
            return s;
        }
        for (String frase : e.TestoControlli()) {
            s.testo(frase);
        }
        Principale_ReportHtml.Tabella t = new Principale_ReportHtml.Tabella("quadratura-tab", "Cessioni");
        t.colonna(Principale_ReportHtml.Colonna.Testo("Data e ora")).colonna(Principale_ReportHtml.Colonna.Filtro("Tipologia"))
                .colonna(Principale_ReportHtml.Colonna.Testo("Wallet")).colonna(Principale_ReportHtml.Colonna.Testo("Moneta"))
                .colonna(Principale_ReportHtml.Colonna.Numero("Qta venduta")).colonna(Principale_ReportHtml.Colonna.Numero("Qta dei lotti"))
                .colonna(Principale_ReportHtml.Colonna.Numero("Lotti")).colonna(Principale_ReportHtml.Colonna.Somma("Corrispettivo"))
                .colonna(Principale_ReportHtml.Colonna.Somma("Costo registrato")).colonna(Principale_ReportHtml.Colonna.Somma("Costo dei lotti"))
                .colonna(Principale_ReportHtml.Colonna.Somma("Plusvalenza")).colonna(Principale_ReportHtml.Colonna.Filtro("Esito"))
                .colonna(Principale_ReportHtml.Colonna.Testo("Dettaglio")).colonna(Principale_ReportHtml.Colonna.Testo("ID"));
        t.colonneDettaglio.addAll(List.of("Moneta", "Quantità", "Costo (euro)", "ID del lotto"));
        t.note.add("Il segno + a sinistra di una cessione ne apre i lotti usciti dalla pila.");
        for (Principale_QuadraturaCessioni.Riga r : e.righe) {
            List<String[]> lotti = new ArrayList<>();
            for (String[] l : r.lottiUsciti) {
                lotti.add(new String[]{l.length > 0 ? l[0] : "", l.length > 1 ? Qta(Numero(l[1])) : "", l.length > 2 ? Euro(Numero(l[2])) : "",
                    l.length > 3 ? l[3] : ""});
            }
            t.rigaConDettaglio(new String[]{r.data, r.tipologia, r.wallet, r.moneta, Qta(r.qtaVenduta), Qta(r.qtaLotti), String.valueOf(r.lotti),
                Euro(r.corrispettivo), Euro(r.costoRegistrato), Euro(r.costoLotti), Euro(r.plusvalenza), r.stato.testo, r.dettaglio, r.id}, lotti);
        }
        s.tabella(t);
        return s;
    }

    // =================================================================================================
    // GIUSTIFICATIVI
    // =================================================================================================
    static Principale_ReportHtml.Sezione SezioneGiustificativi(int anno, Collection<Principale_Giustificativi.Riga> tutte) {
        Principale_ReportHtml.Sezione s = new Principale_ReportHtml.Sezione("giustificativi", "Giustificativi di spesa");
        List<Principale_Giustificativi.Riga> righe = new ArrayList<>();
        for (Principale_Giustificativi.Riga r : tutte) {
            if (r.giorno().startsWith(String.valueOf(anno))) {
                righe.add(r);
            }
        }
        if (righe.isEmpty()) {
            s.testo("Nel " + anno + " non ci sono acquisti da giustificare.");
            return s;
        }
        Principale_Giustificativi.Totali tot = Principale_Giustificativi.Somma(righe);
        s.testo("Gli acquisti dell'anno pagati con denaro e i documenti collegati a ciascuno.");
        s.coppia("Acquisti", tot.movimenti() + " per " + Euro(tot.euro()) + " euro");
        s.coppia("Coperti da un documento", tot.coperti() + " per " + Euro(tot.euroCoperti()) + " euro");
        s.coppia("Coperti ma fuori periodo", tot.fuoriPeriodo() + " per " + Euro(tot.euroFuoriPeriodo()) + " euro");
        s.coppia("Non richiesti", String.valueOf(tot.nonRichiesti()));
        s.coppia("Non coperti", tot.nonCoperti() + " per " + Euro(tot.euroNonCoperti()) + " euro");
        Principale_ReportHtml.Tabella t = new Principale_ReportHtml.Tabella("giustificativi-tab", "Acquisti");
        t.colonna(Principale_ReportHtml.Colonna.Testo("Giorno")).colonna(Principale_ReportHtml.Colonna.Testo("Wallet"))
                .colonna(Principale_ReportHtml.Colonna.Filtro("Tipo")).colonna(Principale_ReportHtml.Colonna.Somma("Importo (euro)"))
                .colonna(Principale_ReportHtml.Colonna.Filtro("Stato")).colonna(Principale_ReportHtml.Colonna.Testo("Documenti"))
                .colonna(Principale_ReportHtml.Colonna.Testo("ID"));
        for (Principale_Giustificativi.Riga r : righe) {
            t.riga(r.giorno(), r.wallet(), r.tipo(), Euro(r.importo()), r.stato().testo, r.nomiDocumenti(), r.id());
        }
        s.tabella(t);
        return s;
    }

    // =================================================================================================
    // COPERTURA
    // =================================================================================================
    static Principale_ReportHtml.Sezione SezioneCopertura(int anno, List<Principale_CoperturaRapporti.Riga> righe) {
        Principale_ReportHtml.Sezione s = new Principale_ReportHtml.Sezione("copertura", "Copertura documentale");
        if (righe.isEmpty()) {
            s.testo("Nessun rapporto ha estratti dichiarati per il " + anno + ".");
            return s;
        }
        s.testo("Per ogni rapporto bancario, i giorni dell'anno coperti dagli estratti collegati.");
        s.testo("Il periodo di ogni estratto è quello scritto sul documento: il programma non lo ricava dai movimenti.");
        s.testo("Un rapporto chiuso prima dell'anno compare con tutti i giorni scoperti, perché il programma non sa quando un conto si chiude.");
        Principale_ReportHtml.Tabella t = new Principale_ReportHtml.Tabella("copertura-tab", "Rapporti");
        t.colonna(Principale_ReportHtml.Colonna.Testo("Rapporto")).colonna(Principale_ReportHtml.Colonna.Testo("Periodo atteso"))
                .colonna(Principale_ReportHtml.Colonna.Numero("Giorni attesi")).colonna(Principale_ReportHtml.Colonna.Numero("Giorni coperti"))
                .colonna(Principale_ReportHtml.Colonna.Numero("Giorni scoperti")).colonna(Principale_ReportHtml.Colonna.Numero("Estratti"))
                .colonna(Principale_ReportHtml.Colonna.Numero("Senza periodo")).colonna(Principale_ReportHtml.Colonna.Filtro("Stato"))
                .colonna(Principale_ReportHtml.Colonna.Testo("Lacune"));
        for (Principale_CoperturaRapporti.Riga r : righe) {
            t.riga(r.nome(), Periodo(r.atteso()), String.valueOf(r.giorniAttesi()), String.valueOf(r.giorniCoperti()),
                    String.valueOf(r.giorniScoperti()), String.valueOf(r.estrattiNellAnno()), String.valueOf(r.senzaPeriodo()),
                    r.stato().etichetta, Lacune(r.lacune()));
        }
        s.tabella(t);
        return s;
    }

    // =================================================================================================
    // VERSAMENTI
    // =================================================================================================
    static Principale_ReportHtml.Sezione SezioneVersamenti(int anno, Dichiarazioni.Dichiarazione d) {
        BigDecimal rt90 = VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT90, anno);
        return SezioneVersamenti(anno, DatiDellaDichiarazione(Principale_Versamenti.LeggiDati(anno, rt90), d),
                VersamentiF24.Leggi(), LocalDate.now());
    }

    /**
     * I dati della scheda Versamenti, con i valori di questa dichiarazione al posto di quelli dell'ultima archiviata della stessa
     * famiglia: la dichiarazione che si sta archiviando non è ancora nell'elenco. Tutto il resto, RT74 compreso, resta quello di
     * {@code base}.
     */
    static Principale_Versamenti.Dati DatiDellaDichiarazione(Principale_Versamenti.Dati base, Dichiarazioni.Dichiarazione d) {
        String ora = "questa dichiarazione";
        if (d.Fam == Dichiarazioni.Famiglia.RW) {
            return new Principale_Versamenti.Dati(base.anno(), Principale_Versamenti.Numero(d.Totali.get(Principale_Dichiarazioni.TOT_RW_IC)),
                    base.rt90(), base.plusvalenzaRT(), ora, base.fonteRT(), base.rw8Colonna2(), base.rw8Colonna3(), base.rt74());
        }
        if (d.Fam == Dichiarazioni.Famiglia.RT) {
            return new Principale_Versamenti.Dati(base.anno(), base.rw8Colonna1(), base.rt90(),
                    Principale_Versamenti.Numero(d.Totali.get(Principale_Dichiarazioni.TOT_RT_PLUS)), base.fonteRW(), ora,
                    base.rw8Colonna2(), base.rw8Colonna3(), base.rt74());
        }
        return base;
    }

    static Principale_ReportHtml.Sezione SezioneVersamenti(int anno, Principale_Versamenti.Dati dati,
            List<Principale_Versamenti.Versamento> registrati, LocalDate oggi) {
        Principale_ReportHtml.Sezione s = new Principale_ReportHtml.Sezione("versamenti", "Versamenti");
        if (!Principale_Versamenti.AnnoSupportato(anno)) {
            s.testo("Per il " + anno + " la scheda dei versamenti non ha ancora le scadenze: nessun calcolo.");
            return s;
        }
        s.testo("Quello che risulta dovuto, quello già versato con il modello F24 scritto nel programma e il residuo, alla data del report.");
        s.coppia("Bollo sulle cripto-attività (RW8 col. 1)", dati.rw8Colonna1() == null ? "non disponibile" : Euro(dati.rw8Colonna1()) + " euro");
        s.coppia("Fonte del W/RW", dati.fonteRW());
        s.coppia("Imposta sostitutiva (RT90)", dati.rt90() == null ? "non scritta" : Euro(dati.rt90()) + " euro");
        s.coppia("Plusvalenze del T/RT", dati.plusvalenzaRT() == null ? "non disponibile" : Euro(dati.plusvalenzaRT()) + " euro");
        s.coppia("Fonte del T/RT", dati.fonteRT());

        Principale_ReportHtml.Tabella t = new Principale_ReportHtml.Tabella("versamenti-tab", "Righe da versare");
        t.colonna(Principale_ReportHtml.Colonna.Testo("Voce")).colonna(Principale_ReportHtml.Colonna.Testo("Codice tributo"))
                .colonna(Principale_ReportHtml.Colonna.Numero("Anno di riferimento")).colonna(Principale_ReportHtml.Colonna.Testo("Scadenza"))
                .colonna(Principale_ReportHtml.Colonna.Numero("Dovuto (euro)")).colonna(Principale_ReportHtml.Colonna.Numero("Versato (euro)"))
                .colonna(Principale_ReportHtml.Colonna.Numero("Residuo (euro)")).colonna(Principale_ReportHtml.Colonna.Filtro("Stato"))
                .colonna(Principale_ReportHtml.Colonna.Testo("Nota"));
        for (Principale_Versamenti.Riga r : Principale_Versamenti.Calcola(dati, registrati, oggi)) {
            t.riga(r.voce().nome, r.voce().codice, String.valueOf(r.annoRiferimento()), r.scadenza() == null ? "" : r.scadenza().format(FMT_DATA),
                    Euro(r.dovuto()), Euro(r.versato()), Euro(r.residuo()), r.stato().testo, r.nota() == null ? "" : r.nota());
        }
        s.tabella(t);

        Principale_ReportHtml.Tabella p = new Principale_ReportHtml.Tabella("versamenti-fatti", "Versamenti registrati");
        p.colonna(Principale_ReportHtml.Colonna.Testo("Codice tributo")).colonna(Principale_ReportHtml.Colonna.Numero("Anno di riferimento"))
                .colonna(Principale_ReportHtml.Colonna.Testo("Data")).colonna(Principale_ReportHtml.Colonna.Somma("Importo (euro)"))
                .colonna(Principale_ReportHtml.Colonna.Somma("Di cui maggiorazione 0,40% (euro)")).colonna(Principale_ReportHtml.Colonna.Testo("Nota"));
        for (Principale_Versamenti.Versamento v : registrati) {
            if (v.annoRiferimento() == anno || v.annoRiferimento() == anno + 1) {
                p.riga(v.codice(), String.valueOf(v.annoRiferimento()), v.data() == null ? "" : v.data().format(FMT_DATA), Euro(v.importo()),
                        v.maggiorazione() == null ? "" : Euro(v.maggiorazione()), v.nota() == null ? "" : v.nota());
            }
        }
        if (!p.righe.isEmpty()) {
            s.tabella(p);
        } else {
            s.testo("Nessun versamento registrato per questi anni di riferimento.");
        }
        return s;
    }

    // =================================================================================================
    // FORMATI
    // =================================================================================================
    /** @return l'importo come lo mostra il programma, {@code 1.234,56}, o vuoto se manca */
    static String Euro(BigDecimal b) {
        return b == null ? "" : Funzioni.formattaBigDecimal(b, true);
    }

    /** @return la quantità senza zeri inutili e con la virgola, o vuoto se manca */
    static String Qta(BigDecimal b) {
        if (b == null) {
            return "";
        }
        String t = b.signum() == 0 ? "0" : b.stripTrailingZeros().toPlainString();
        return t.replace('.', ',');
    }

    private static BigDecimal Numero(String s) {
        return s != null && Funzioni.isNumeric(s, false) ? new BigDecimal(s.trim()) : null;
    }

    private static String Periodo(Principale_CoperturaRapporti.Intervallo i) {
        return i == null ? "" : i.dal().format(FMT_DATA) + " - " + i.al().format(FMT_DATA);
    }

    private static String Lacune(List<Principale_CoperturaRapporti.Intervallo> lacune) {
        List<String> t = new ArrayList<>();
        for (Principale_CoperturaRapporti.Intervallo i : lacune) {
            t.add(Periodo(i));
        }
        return String.join(", ", t);
    }
}
