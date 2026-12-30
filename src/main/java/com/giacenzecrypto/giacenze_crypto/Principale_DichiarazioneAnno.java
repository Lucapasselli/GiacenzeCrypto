package com.giacenzecrypto.giacenze_crypto;

import java.awt.Window;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * La dichiarazione di un anno d'imposta come la vede l'utente nella scheda «Le mie dichiarazioni» (23/12/2026,
 * {@code Analisi_Percorso_Dichiarazione.md}): il T/RT e il W/RW insieme, in due stati.
 *
 * <ul>
 * <li><b>In preparazione</b>: una cartella sola per quadro. I PDF si riscrivono da soli quando cambiano le risposte ({@link #AggiornaPdf}),
 * senza ricalcolare, dalla {@linkplain FotografiaQuadri fotografia} salvata nel manifest. Prepararla di nuovo sostituisce quella di prima.</li>
 * <li><b>Presentata</b>: è la definitiva dell'archivio ({@link Dichiarazioni#ImpostaDefinitiva}). Non cambia più.</li>
 * </ul>
 *
 * <p>Una dichiarazione archiviata senza fotografia (da una versione di prima, oppure una definitiva superata da un'altra) non è in
 * preparazione: non si riscrive e non si sostituisce mai.
 */
public final class Principale_DichiarazioneAnno {

    private Principale_DichiarazioneAnno() {
    }

    // =================================================================================================
    // STATO
    // =================================================================================================
    /** @return {@code true} se i PDF della dichiarazione seguono le risposte e una nuova preparazione la sostituisce */
    public static boolean InPreparazione(Dichiarazioni.Dichiarazione d) {
        return d != null && (d.Fam == Dichiarazioni.Famiglia.RT || d.Fam == Dichiarazioni.Famiglia.RW) && !d.Definitiva
                && !d.Fotografia.isEmpty() && !Dichiarazioni.DaAltroProfilo(d);
    }

    /** @return le dichiarazioni in preparazione di un anno e di un quadro: di norma una, di più solo dopo il ripristino di un backup */
    static List<Dichiarazioni.Dichiarazione> InPreparazione(List<Dichiarazioni.Dichiarazione> elenco, Dichiarazioni.Famiglia fam, String anno) {
        return elenco.stream().filter(d -> d.Fam == fam && d.Anno.equals(anno) && InPreparazione(d)).toList();
    }

    /** Il modello che l'utente presenta per l'anno: decide quali PDF mostrare. @return {@code null} se non l'ha ancora detto */
    public static Principale_RiepilogoCompilazione.Modello Modello(int anno) {
        BigDecimal v = VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_MODELLO, anno);
        if (v == null) return null;
        return v.intValue() == 1 ? Principale_RiepilogoCompilazione.Modello.M730 : Principale_RiepilogoCompilazione.Modello.REDDITI_PF;
    }

    public static boolean ScriviModello(int anno, Principale_RiepilogoCompilazione.Modello m) {
        return VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_MODELLO, anno,
                m == null ? null : m == Principale_RiepilogoCompilazione.Modello.M730 ? BigDecimal.ONE : BigDecimal.TWO);
    }

    /** I due PDF di un quadro: prima quello del 730 (T, W), poi quello dei Redditi PF (RT, RW). */
    static List<String> NomiPdf(Dichiarazioni.Famiglia fam, String anno) {
        return fam == Dichiarazioni.Famiglia.RT ? List.of("Quadro_T_" + anno + ".pdf", "Quadro_RT_" + anno + ".pdf")
                : List.of("Quadro_W_" + anno + ".pdf", "Quadro_RW_" + anno + ".pdf");
    }

    static String NomeExcel(Dichiarazioni.Famiglia fam, String anno) {
        return "Dettaglio_" + fam.Sigla + "_" + anno + ".xlsx";
    }

    // =================================================================================================
    // IMPRONTA DEI DATI DEL CALCOLO
    // =================================================================================================
    /** Cambia se cambia la composizione dell'impronta: due impronte di versioni diverse non si confrontano. */
    private static final String VERSIONE_IMPRONTA_DATI = "1:";
    /**
     * I campi di un movimento da cui dipendono i quadri: data, wallet, tipo, monete, prezzo, sottotipo e quello che il motore ha già scritto
     * (costi, plusvalenza, rilevanza, derivati). Niente note, documenti e ID, che cambiano senza cambiare un numero.
     */
    private static final int[] CAMPI_IMPRONTA = {1, 3, 4, 5, 8, 9, 10, 11, 12, 13, 15, 16, 18, 19, 22, 33, 44, 46};

    /**
     * Un'impronta di tutto quello che entra nel calcolo dei quadri di un anno e che l'utente può cambiare: i movimenti fino al 31 dicembre, le
     * opzioni, i gruppi dei wallet, i periodi di detenzione e i prezzi scritti a mano. Serve a dire che un quadro è da ricalcolare senza
     * ricalcolarlo. I prezzi di mercato della cache non ci sono: un prezzo riscaricato non si vede da qui.
     *
     * @param anno    l'anno d'imposta: i movimenti dopo non contano
     * @param opzioni le opzioni di calcolo del quadro, come nel manifest
     */
    static String ImprontaDati(int anno, Collection<String[]> movimenti, Map<String, String> opzioni) {
        long[] h = {SEME};
        String limite = String.valueOf(anno);
        Set<String> wallet = new TreeSet<>();
        for (String[] v : movimenti) {
            if (v[1] == null || v[1].length() < 4 || v[1].substring(0, 4).compareTo(limite) > 0) continue;
            for (int c : CAMPI_IMPRONTA) Mescola(h, c < v.length ? v[c] : "");
            if (v[3] != null && !v[3].isEmpty()) wallet.add(v[3]);
        }
        for (Map.Entry<String, String> o : new TreeMap<>(opzioni).entrySet()) {
            Mescola(h, o.getKey());
            Mescola(h, o.getValue());
        }
        //Solo i gruppi dei wallet che c'erano: un wallet nuovo dell'anno dopo non cambia l'anno
        Set<String> gruppi = new TreeSet<>();
        for (String w : wallet) {
            String g = DatabaseH2.Mappa_Wallet_Gruppo.get(w);
            Mescola(h, w);
            Mescola(h, g);
            if (g != null) gruppi.add(g);
        }
        if (DatabaseH2.connectionPersonale != null) {
            Righe(h, gruppi, "SELECT Gruppo, PagaBollo FROM GRUPPO_ALIAS ORDER BY 1");
            Righe(h, gruppi, "SELECT Gruppo, * FROM GRUPPO_PERIODO_RW ORDER BY Gruppo_Tipo_Prog");
            //Fino alla mezzanotte del 1° gennaio dopo, che è il prezzo di fine anno
            long fine = java.time.LocalDate.of(anno + 1, 1, 2).atStartOfDay(java.time.ZoneId.of("Europe/Rome")).toInstant().toEpochMilli();
            Righe(h, null, "SELECT * FROM PrezziNew WHERE timestamp < " + fine + " ORDER BY timestamp, exchange, symbol, rete, address, gruppo");
        }
        return VERSIONE_IMPRONTA_DATI + Long.toHexString(h[0]);
    }

    /**
     * Le opzioni del manifest non bastano per l'impronta: due voci ci sono solo se il calcolo, o la cache dei prezzi, dicono che contano per
     * l'anno. Qui serve quello che ha scelto l'utente, altrimenti il quadro risulta da ricalcolare senza che nessuno abbia cambiato niente.
     *
     * @param opzioni le opzioni del quadro come nel manifest, cambiate sul posto
     */
    static void OpzioniDellImpronta(Dichiarazioni.Famiglia fam, Map<String, String> opzioni) {
        //La soglia sta nel manifest solo quando azzera l'anno, e per saperlo bisogna calcolare
        if (fam == Dichiarazioni.Famiglia.RT) opzioni.put("Soglia", String.valueOf(Principale_RT_Soglia.attiva()));
        //Le voci aggiunte dopo, e quella corretta, come le aveva chi ha preparato la dichiarazione prima: il loro effetto è già nelle plusvalenze dei movimenti
        opzioni.keySet().removeAll(Principale_RT_Opzioni.VOCI);
        if (opzioni.containsKey(Principale_RT_Opzioni.SCAMBI)) opzioni.put(Principale_RT_Opzioni.SCAMBI, Principale_RT_Opzioni.ScambiRilevanti(2023) ? Principale_RT_Opzioni.RILEVANTI : Principale_RT_Opzioni.NON_RILEVANTI);
        //Le pool DEX solo se la cache ha un loro prezzo dell'anno: ce lo può mettere il W/RW calcolato subito dopo il T/RT, o un'altra scheda
        if (PrezziPoolDex.Attiva()) opzioni.put(Principale.NOME_OPZIONE_POOL_DEX, "Sì");
        else opzioni.remove(Principale.NOME_OPZIONE_POOL_DEX);
    }

    /** Aggiunge le righe di una tabella personale; con {@code solo} quelle il cui primo campo è nell'insieme. */
    private static void Righe(long[] h, Set<String> solo, String sql) {
        try (PreparedStatement ps = DatabaseH2.connectionPersonale.prepareStatement(sql); ResultSet r = ps.executeQuery()) {
            int n = r.getMetaData().getColumnCount();
            while (r.next()) {
                if (solo != null && !solo.contains(r.getString(1))) continue;
                for (int i = 1; i <= n; i++) Mescola(h, r.getString(i));
            }
        } catch (SQLException e) {
            LoggerGC.ScriviErrore(e);
        }
    }

    private static final long SEME = 0xcbf29ce484222325L, PRIMO = 0x100000001b3L;

    /** La lunghezza entra prima del contenuto, così {@code "AB"+"C"} e {@code "A"+"BC"} sono diversi. */
    private static void Mescola(long[] h, String s) {
        String t = s == null ? "" : s;
        long x = (h[0] ^ t.length()) * PRIMO;
        for (int i = 0; i < t.length(); i++) x = (x ^ t.charAt(i)) * PRIMO;
        h[0] = x;
    }

    /**
     * @param adesso l'impronta dei dati di adesso ({@link #ImprontaDati})
     * @return {@code true} se i dati sono cambiati dopo il calcolo. Senza un'impronta confrontabile non si sa, quindi {@code false}
     */
    static boolean DatiCambiati(Dichiarazioni.Dichiarazione d, String adesso) {
        return d != null && d.ImprontaDati.startsWith(VERSIONE_IMPRONTA_DATI) && adesso != null && adesso.startsWith(VERSIONE_IMPRONTA_DATI)
                && !d.ImprontaDati.equals(adesso);
    }

    // =================================================================================================
    // SCRITTURA DEI PDF
    // =================================================================================================
    /** Scrive i due PDF di un quadro dalla fotografia in JSON: la stessa strada per una dichiarazione nuova e per una da aggiornare. */
    private static void ScriviPdf(File cartella, Dichiarazioni.Famiglia fam, String anno, String fotografia, Principale_StampaQuadri.Righi righi)
            throws IOException {
        List<String> nomi = NomiPdf(fam, anno);
        if (fam == Dichiarazioni.Famiglia.RT) {
            FotografiaQuadri.Rt f = FotografiaQuadri.Rt.Da(fotografia);
            Principale_StampaQuadri.Righi r = righi.ConErrori(f.errori());
            Principale_StampaQuadri.ScriviRT(new File(cartella, nomi.get(0)).getPath(), f, r, true);
            Principale_StampaQuadri.ScriviRT(new File(cartella, nomi.get(1)).getPath(), f, r, false);
        } else {
            FotografiaQuadri.Rw f = FotografiaQuadri.Rw.Da(fotografia);
            Principale_StampaQuadri.Righi r = righi.ConErrori(f.righi().stream().anyMatch(FotografiaQuadri.RigoRw::errori));
            Principale_StampaQuadri.ScriviRW(new File(cartella, nomi.get(0)).getPath(), f, r, true);
            Principale_StampaQuadri.ScriviRW(new File(cartella, nomi.get(1)).getPath(), f, r, false);
        }
        for (String nome : nomi) {
            if (!Stampe.PdfValido(new File(cartella, nome))) throw new IOException("il file " + nome + " non risulta un PDF valido");
        }
    }

    /**
     * L'esito di {@link #AggiornaPdf}.
     *
     * @param aggiornate le dichiarazioni con i PDF riscritti adesso
     * @param nonRiuscite quelle che andavano riscritte ma non si è potuto ({@link Dichiarazioni.Dichiarazione#Id()}), con il motivo: i loro PDF
     *                    sono rimasti quelli di prima
     * @param mancano per ogni dichiarazione in preparazione ({@link Dichiarazioni.Dichiarazione#Id()}) quello che manca ai suoi righi
     */
    public record Aggiornamento(List<Dichiarazioni.Dichiarazione> aggiornate, Map<String, String> nonRiuscite, Map<String, List<String>> mancano) {
    }

    /**
     * Riscrive i PDF delle dichiarazioni in preparazione i cui righi, con le risposte di adesso, sono diversi da quelli stampati. Non ricalcola
     * niente e non mostra dialoghi. Quando non è cambiato nulla costa solo il calcolo dei righi. Una dichiarazione che non si può
     * riscrivere (un PDF aperto in un altro programma su Windows) resta com'era e si riprova la volta dopo.
     */
    public static Aggiornamento AggiornaPdf(Principale_MieDichiarazioni.Dati d) {
        List<Dichiarazioni.Dichiarazione> fatte = new ArrayList<>();
        Map<String, String> fallite = new java.util.LinkedHashMap<>();
        Map<String, List<String>> mancano = new HashMap<>();
        for (Dichiarazioni.Dichiarazione x : d.elenco()) {
            if (!InPreparazione(x)) continue;
            File temporanea = null;
            String improntaDiPrima = x.ImprontaRighi, aggiornataDiPrima = x.Aggiornata, chiDiPrima = x.Contribuente, cfDiPrima = x.CodiceFiscale;
            try {
                int anno = Integer.parseInt(x.Anno.trim());
                //I righi si calcolano con questa dichiarazione al suo anno, anche quando accanto c'è già quella presentata
                Principale_StampaQuadri.Righi righi = Principale_StampaQuadri.CalcolaRighi(x.Fam, anno, Principale_MieDichiarazioni.ConBozza(d, x));
                mancano.put(x.Id(), righi.manca());
                ProfiliUtente.DatiContribuente chi = ProfiliUtente.Aperto().dati();
                boolean stessoIntestatario = chi.intestatario().equals(x.Contribuente) && chi.codiceFiscale().equals(x.CodiceFiscale);
                if (righi.impronta().isEmpty() || righi.impronta().equals(x.ImprontaRighi) && stessoIntestatario) continue;
                temporanea = Dichiarazioni.NuovaCartellaTemporanea();
                ScriviPdf(temporanea, x.Fam, x.Anno, x.Fotografia, righi);
                Dichiarazioni.SostituisciFile(x, temporanea, NomiPdf(x.Fam, x.Anno), () -> {
                    x.ImprontaRighi = righi.impronta();
                    x.Aggiornata = Dichiarazioni.Adesso();
                    //I PDF portano l'intestatario del profilo di adesso: il manifest dice lo stesso
                    x.Contribuente = chi.intestatario();
                    x.CodiceFiscale = chi.codiceFiscale();
                });
                System.out.println("Dichiarazioni : PDF riscritti con le risposte di adesso, " + x.Descrizione());
                fatte.add(x);
            } catch (IOException | RuntimeException e) {
                Dichiarazioni.Scarta(temporanea);
                LoggerGC.ScriviErrore(e);
                //I file sono tornati quelli di prima: anche i campi, o la scheda direbbe che i PDF sono stati riscritti
                x.ImprontaRighi = improntaDiPrima;
                x.Aggiornata = aggiornataDiPrima;
                x.Contribuente = chiDiPrima;
                x.CodiceFiscale = cfDiPrima;
                fallite.put(x.Id(), String.valueOf(e.getMessage()));
            }
        }
        return new Aggiornamento(fatte, fallite, mancano);
    }

    // =================================================================================================
    // PREPARAZIONE
    // =================================================================================================
    /**
     * Un quadro calcolato e pronto da scrivere.
     *
     * @param bozza i valori, con {@code Fotografia} e {@code ImprontaDati} già a posto
     * @param altri scrive l'Excel e il report: i PDF li scrive questa classe
     */
    public record Quadro(Dichiarazioni.Dichiarazione bozza, Principale_Dichiarazioni.Scrittore altri) {
    }

    /** Le scelte di {@link #Conferma}. */
    static final String PROSEGUI = "prosegui", CORREGGI = "correggi", ANNULLA = "annulla";

    /**
     * Dopo il calcolo e prima di scrivere: un dialogo solo con tutto quello che c'è da dire. Senza niente da dire non compare.
     *
     * @param daCorreggere gli errori che conviene correggere prima, in HTML
     * @param daSapere     quello che non è un errore, in HTML
     * @return {@link #PROSEGUI}, {@link #CORREGGI} (solo se c'è qualcosa da correggere) o {@link #ANNULLA}
     */
    static String Conferma(int anno, List<String> daCorreggere, List<String> daSapere, Window owner) {
        if (daCorreggere.isEmpty() && daSapere.isEmpty()) return PROSEGUI;
        boolean errori = !daCorreggere.isEmpty();
        StringBuilder sb = new StringBuilder();
        for (String x : daCorreggere) sb.append("- ").append(x).append("<br>");
        if (errori) sb.append("Finché ci sono, i PDF hanno la scritta INCOMPLETA.<br><br>");
        for (String x : daSapere) sb.append("- ").append(x.strip().replace("\n", "<br>")).append("<br>");
        AppDialog.Builder b = AppDialog.builder(owner).windowTitle("Dichiarazione " + anno)
                .bodyTitle(errori ? "Ci sono degli errori da correggere" : "Prima di preparare la dichiarazione").showTitleInBody(true).theme()
                .type(errori ? AppDialog.DialogType.WARNING : AppDialog.DialogType.INFO).message("").details(sb.toString())
                .action(AppDialog.DialogAction.builder(ANNULLA, "Annulla").role(AppDialog.ActionRole.SECONDARY).build());
        if (errori) {
            b.action(AppDialog.DialogAction.builder(PROSEGUI, "Prepara lo stesso").role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder(CORREGGI, "Vai a correggere").role(AppDialog.ActionRole.PRIMARY).build());
        } else {
            b.action(AppDialog.DialogAction.builder(PROSEGUI, "Prosegui").role(AppDialog.ActionRole.PRIMARY).build());
        }
        AppDialog.DialogResult r = b.showDialog();
        return r == null ? ANNULLA : r.isAction(PROSEGUI) ? PROSEGUI : r.isAction(CORREGGI) ? CORREGGI : ANNULLA;
    }

    /**
     * @return la scelta dei documenti di origine fatta per la dichiarazione in preparazione dell'anno, da riproporre quando la si prepara di
     *         nuovo; {@code -1} se non ce n'è una
     */
    static int SceltaDocumentiDiPrima(List<Dichiarazioni.Dichiarazione> elenco, String anno) {
        for (Dichiarazioni.Dichiarazione d : elenco) {
            if (d.Anno.equals(anno) && InPreparazione(d)) return Principale_Dichiarazioni.SceltaDi(d);
        }
        return -1;
    }

    /**
     * Scrive e archivia i quadri di un anno, in preparazione. Quella di prima dello stesso quadro, se era in preparazione, si cancella solo
     * dopo che la nuova è nell'archivio: nota e allegati passano alla nuova. Le presentate e quelle senza fotografia non si toccano.
     *
     * @param scelta quali documenti di origine includere ({@link Principale_Dichiarazioni#ScegliDocumenti})
     * @return le dichiarazioni archiviate; se qualcosa non riesce prima della registrazione nessuna, e l'errore è già stato mostrato
     */
    public static List<Dichiarazioni.Dichiarazione> Prepara(List<Quadro> quadri, Dichiarazioni.DocumentiDiOrigine documenti, int scelta, Window owner) {
        List<Dichiarazioni.Dichiarazione> fatte = new ArrayList<>();
        try {
            Scrivi(quadri, documenti, scelta, fatte);
        } catch (Exception e) {
            LoggerGC.ScriviErrore(e);
            StringBuilder sb = new StringBuilder("La preparazione si è interrotta: ").append(e.getMessage() == null ? e.toString() : e.getMessage());
            if (!fatte.isEmpty()) sb.append("<br><br>È stato archiviato solo il ").append(fatte.get(0).Descrizione()).append('.');
            else sb.append("<br><br>Quello che c'era prima è rimasto com'era.");
            Messaggi.WarningMessage("Dichiarazione non preparata", fatte.isEmpty() ? "Non è stato archiviato nessun file." : "Manca un quadro.", sb.toString(), owner);
        }
        return fatte;
    }

    /**
     * La parte di {@link #Prepara} senza dialoghi: scrive tutti i quadri nelle cartelle temporanee e solo dopo li registra.
     *
     * @param fatte si aggiungono le dichiarazioni registrate, anche se poi una successiva non riesce
     */
    static void Scrivi(List<Quadro> quadri, Dichiarazioni.DocumentiDiOrigine documenti, int scelta, List<Dichiarazioni.Dichiarazione> fatte) throws Exception {
        List<File> temporanee = new ArrayList<>();
        try {
            List<List<Dichiarazioni.Dichiarazione>> prima = new ArrayList<>();
            List<Dichiarazioni.Dichiarazione> elenco = Dichiarazioni.Elenco();
            //I righi di ogni quadro si calcolano con le risposte già date e con tutti i quadri nuovi al posto di quelli di prima
            Principale_MieDichiarazioni.Dati dati = Principale_MieDichiarazioni.Leggi(java.time.LocalDate.now());
            for (Quadro q : quadri) dati = Principale_MieDichiarazioni.ConBozza(dati, q.bozza());
            for (Quadro q : quadri) {
                Dichiarazioni.Dichiarazione b = q.bozza();
                File t = Dichiarazioni.NuovaCartellaTemporanea();
                temporanee.add(t);
                Principale_StampaQuadri.Righi righi = Principale_StampaQuadri.CalcolaRighi(b.Fam, Integer.parseInt(b.Anno.trim()), dati);
                b.ImprontaRighi = righi.impronta();
                ScriviPdf(t, b.Fam, b.Anno, b.Fotografia, righi);
                q.altri().Scrivi(t);
                Principale_Dichiarazioni.IncludiDocumenti(b, t, documenti, scelta);
                List<Dichiarazioni.Dichiarazione> vecchie = InPreparazione(elenco, b.Fam, b.Anno);
                for (Dichiarazioni.Dichiarazione v : vecchie) {
                    b.Nota = UnisciNote(b.Nota, v.Nota);
                    Dichiarazioni.CopiaAllegati(v, t, b.Allegati);
                }
                prima.add(vecchie);
            }
            for (int i = 0; i < quadri.size(); i++) {
                Dichiarazioni.Dichiarazione b = quadri.get(i).bozza();
                List<String> attesi = new ArrayList<>(NomiPdf(b.Fam, b.Anno));
                attesi.add(NomeExcel(b.Fam, b.Anno));
                fatte.add(Dichiarazioni.Registra(temporanee.get(i), b, Principale_Dichiarazioni.FileDaRegistrare(temporanee.get(i), attesi,
                        List.of(Principale_ReportHtml_Dati.NomeFile(b)))));
                for (Dichiarazioni.Dichiarazione v : prima.get(i)) {
                    //Con un file aperto in un altro programma su Windows la cartella resta intera, e la toglie la preparazione dopo
                    if (!Dichiarazioni.Elimina(v)) System.out.println("Dichiarazioni : resta la cartella di prima " + v.Id());
                }
            }
        } finally {
            //Quelle registrate non esistono più con il nome temporaneo: qui restano solo le cartelle di una preparazione interrotta
            for (File t : temporanee) Dichiarazioni.Scarta(t);
        }
    }

    /** Le note di due dichiarazioni sostituite dalla stessa: tutte e due, una sotto l'altra, senza ripetere quella che c'è già. */
    static String UnisciNote(String nota, String altra) {
        if (altra.isBlank() || ("\n" + nota + "\n").contains("\n" + altra + "\n")) return nota;
        return nota.isBlank() ? altra : nota + "\n" + altra;
    }

    // =================================================================================================
    // I PASSI
    // =================================================================================================
    /** I passi della dichiarazione, nell'ordine in cui si fanno. */
    public enum Passo {
        MODELLO("Modello"), QUADRI("Movimenti e quadri"), DATI("Dati da completare"), DOCUMENTI("Documenti"), PRESENTATA("Presentazione");

        public final String testo;

        Passo(String testo) {
            this.testo = testo;
        }
    }

    public enum StatoPasso {
        FATTO("Fatto"), DA_FARE("Da fare"), DA_RIFARE("Da rifare"), DA_GUARDARE("Da guardare"), ATTESA("In attesa");

        public final String testo;

        StatoPasso(String testo) {
            this.testo = testo;
        }
    }

    /** La prossima cosa da fare: il pulsante principale della sezione. Il segno di presentata non c'è: si mette dopo, quando è vero. */
    public enum Azione {
        PREPARA("Prepara la dichiarazione"), AGGIORNA("Aggiorna la dichiarazione"), RISPONDI("Rispondi"), APRI("Apri i PDF"), NESSUNA("");

        public final String testo;

        Azione(String testo) {
            this.testo = testo;
        }
    }

    public record Voce(Passo passo, StatoPasso stato, String testo) {
    }

    /**
     * Il percorso di un anno.
     *
     * @param presentata    tutti i quadri dell'anno sono definitivi
     * @param daRicalcolare un quadro in preparazione è nato da movimenti o opzioni che poi sono cambiati
     */
    public record Percorso(int anno, List<Voce> voci, Azione azione, boolean presentata, boolean daRicalcolare) {

        public Voce Voce(Passo p) {
            for (Voce v : voci) if (v.passo() == p) return v;
            throw new IllegalArgumentException(p.name());
        }
    }

    /**
     * Quello che serve ai passi oltre al riquadro dell'anno.
     *
     * @param rt         il T/RT che la scheda usa ({@link Principale_Versamenti#Scegli}), {@code null} se non c'è
     * @param rw         il W/RW, come sopra
     * @param cambiati   i quadri da ricalcolare ({@link #DatiCambiati})
     * @param pdfVecchi  i quadri i cui PDF non hanno le risposte di adesso ({@link Principale_RighiStampa#PdfNonAggiornati}), o che non si sono
     *                   potuti riscrivere ({@link Aggiornamento#nonRiuscite()}: vale anche per il quadro RX e per l'intestatario)
     * @param incompleti i quadri in preparazione a cui manca qualcosa: i loro PDF hanno la scritta INCOMPLETA
     * @param nuove      le versioni in preparazione accanto a quelle già presentate: i numeri della sezione restano quelli presentati
     * @param nuoveVecchie una di loro è nata da movimenti o opzioni che poi sono cambiati
     * @param nuoveIncomplete a una di loro manca qualcosa
     * @param nuovePdfVecchi  i PDF di una di loro non si sono potuti riscrivere
     */
    public record Situazione(Principale_RiepilogoCompilazione.Modello modello, Dichiarazioni.Dichiarazione rt, Dichiarazioni.Dichiarazione rw,
            Set<Dichiarazioni.Famiglia> cambiati, List<Dichiarazioni.Famiglia> pdfVecchi, Set<Dichiarazioni.Famiglia> incompleti,
            List<Dichiarazioni.Dichiarazione> nuove, boolean nuoveVecchie, boolean nuoveIncomplete, boolean nuovePdfVecchi) {
    }

    /**
     * Raccoglie quello che serve ai passi di un anno.
     *
     * @param pdf      l'esito di {@link #AggiornaPdf} sugli stessi dati
     * @param impronta l'impronta dei dati di adesso per quadro ({@link #ImprontaDati}), chiesta solo per i quadri in preparazione
     */
    static Situazione Situa(int anno, Principale_MieDichiarazioni.Dati d, Aggiornamento pdf, java.util.function.Function<Dichiarazioni.Famiglia, String> impronta) {
        Dichiarazioni.Dichiarazione rt = Principale_Versamenti.Scegli(d.elenco(), Dichiarazioni.Famiglia.RT, anno);
        Dichiarazioni.Dichiarazione rw = Principale_Versamenti.Scegli(d.elenco(), Dichiarazioni.Famiglia.RW, anno);
        Set<Dichiarazioni.Famiglia> cambiati = java.util.EnumSet.noneOf(Dichiarazioni.Famiglia.class), incompleti = java.util.EnumSet.noneOf(Dichiarazioni.Famiglia.class);
        List<Dichiarazioni.Dichiarazione> nuove = new ArrayList<>();
        List<Dichiarazioni.Famiglia> pdfVecchi = new ArrayList<>(Principale_RighiStampa.PdfNonAggiornati(anno, d));
        for (Dichiarazioni.Dichiarazione x : new Dichiarazioni.Dichiarazione[]{rt, rw}) {
            if (x == null) continue;
            if (x.Definitiva) {
                //Una sola, la più recente: segnarne due come presentate lascerebbe valida la più vecchia. Una nata prima di quella presentata
                //(tornata con un backup) non è una nuova versione
                InPreparazione(d.elenco(), x.Fam, x.Anno).stream().filter(n -> n.Creata.compareTo(x.Creata) >= 0).findFirst().ifPresent(nuove::add);
            } else if (InPreparazione(x)) {
                if (Cambiata(x, impronta)) cambiati.add(x.Fam);
                if (Incompleta(x, pdf)) incompleti.add(x.Fam);
                if (pdf.nonRiuscite().containsKey(x.Id()) && !pdfVecchi.contains(x.Fam)) pdfVecchi.add(x.Fam);
            }
        }
        return new Situazione(Modello(anno), rt, rw, cambiati, pdfVecchi, incompleti, nuove, nuove.stream().anyMatch(x -> Cambiata(x, impronta)),
                nuove.stream().anyMatch(x -> Incompleta(x, pdf)), nuove.stream().anyMatch(x -> pdf.nonRiuscite().containsKey(x.Id())));
    }

    private static boolean Cambiata(Dichiarazioni.Dichiarazione x, java.util.function.Function<Dichiarazioni.Famiglia, String> impronta) {
        return !x.ImprontaDati.isEmpty() && DatiCambiati(x, impronta.apply(x.Fam));
    }

    private static boolean Incompleta(Dichiarazioni.Dichiarazione x, Aggiornamento pdf) {
        return !pdf.mancano().getOrDefault(x.Id(), List.of()).isEmpty() || !x.Errori.isBlank();
    }

    /** @return i passi dell'anno con il loro stato, ricavato sempre dai dati: un passo salvato come fatto mentirebbe dopo una modifica */
    public static Percorso Calcola(Principale_MieDichiarazioni.Riquadro r, Situazione s) {
        List<Dichiarazioni.Dichiarazione> ci = new ArrayList<>();
        if (s.rt() != null) ci.add(s.rt());
        if (s.rw() != null) ci.add(s.rw());
        boolean presentata = ci.size() == 2 && ci.stream().allMatch(d -> d.Definitiva);
        boolean daRicalcolare = !s.cambiati().isEmpty();
        List<Voce> voci = new ArrayList<>();
        voci.add(PassoModello(s));
        voci.add(PassoQuadri(r, s, ci, presentata));
        voci.add(PassoDati(r, ci));
        voci.add(PassoDocumenti(s, ci));
        voci.add(PassoPresentata(s, ci, presentata));
        Azione azione;
        if (ci.size() < 2) azione = ci.isEmpty() || r.DaFare() == 0 ? Azione.PREPARA : Azione.RISPONDI;
        else if (daRicalcolare) azione = Azione.AGGIORNA;
        else if (r.DaFare() > 0) azione = Azione.RISPONDI;
        else if (!presentata) azione = Azione.APRI;
        else azione = Azione.NESSUNA;
        return new Percorso(r.anno(), voci, azione, presentata, daRicalcolare);
    }

    private static Voce PassoModello(Situazione s) {
        if (s.modello() == null) return new Voce(Passo.MODELLO, StatoPasso.DA_FARE, "Il 730 o i Redditi Persone fisiche: dice quali quadri ti servono.");
        return new Voce(Passo.MODELLO, StatoPasso.FATTO, s.modello() == Principale_RiepilogoCompilazione.Modello.M730
                ? "Modello 730, con i quadri T e W." : "Redditi Persone fisiche, con i quadri RT, RW e RX.");
    }

    private static Voce PassoQuadri(Principale_MieDichiarazioni.Riquadro r, Situazione s, List<Dichiarazioni.Dichiarazione> ci, boolean presentata) {
        if (ci.isEmpty()) {
            return new Voce(Passo.QUADRI, StatoPasso.DA_FARE, "Il programma calcola il T/RT e il W/RW del " + r.anno() + " dai movimenti, e prepara i PDF.");
        }
        StringBuilder sb = new StringBuilder();
        if (ci.size() == 1) {
            sb.append("Calcolato il ").append(ci.get(0).Fam.Etichetta).append(" il ").append(Data(ci.get(0).Creata)).append('.');
        } else {
            String prima = Data(ci.get(0).Creata), dopo = Data(ci.get(1).Creata);
            sb.append("Calcolati il ").append(ci.get(0).Fam.Etichetta).append(prima.equals(dopo) ? "" : " il " + prima).append(" e il ")
                    .append(ci.get(1).Fam.Etichetta).append(" il ").append(dopo).append('.');
        }
        StatoPasso stato = StatoPasso.FATTO;
        if (ci.size() == 1) {
            stato = StatoPasso.DA_FARE;
            sb.append("\nManca il ").append(s.rt() == null ? Dichiarazioni.Famiglia.RT.Etichetta : Dichiarazioni.Famiglia.RW.Etichetta).append('.');
        }
        for (Dichiarazioni.Dichiarazione d : ci) {
            if (d.Errori.isBlank()) continue;
            if (stato == StatoPasso.FATTO) stato = StatoPasso.DA_GUARDARE;
            sb.append("\nIl ").append(d.Fam.Etichetta).append(" è stato calcolato con dei movimenti da correggere: ").append(MinuscolaIniziale(d.Errori)).append('.');
        }
        if (!s.cambiati().isEmpty() && !presentata) {
            stato = StatoPasso.DA_RIFARE;
            sb.append("\nDopo il calcolo sono cambiati dei movimenti o delle opzioni: i numeri qui sotto sono quelli di prima.");
        }
        return new Voce(Passo.QUADRI, stato, sb.toString());
    }

    private static Voce PassoDati(Principale_MieDichiarazioni.Riquadro r, List<Dichiarazioni.Dichiarazione> ci) {
        if (ci.isEmpty()) {
            return new Voce(Passo.DATI, StatoPasso.ATTESA, "Crediti e perdite degli anni prima, acconti versati: il programma li chiede mentre prepara la dichiarazione.");
        }
        StringBuilder sb = new StringBuilder();
        if (r.DaFare() > 0) {
            sb.append("Mancano questi dati:");
            for (Principale_RiportiGuida.Domanda q : r.domande()) sb.append("\n- ").append(q.titolo()).append('.');
            if (!r.usoProposto().isEmpty()) {
                sb.append("\n- Registrare l'uso di ").append(Principale_RiportiGuida.Due(Principale_RiportiGuida.Totale(r.usoProposto())))
                        .append(" euro di minusvalenze degli anni prima, così gli anni dopo sanno quanto ne resta.");
            }
        }
        if (r.attesa() != null) {
            if (sb.length() > 0) sb.append('\n');
            sb.append("Questa dichiarazione parte da quella del ").append(r.attesa()).append(", che ha ancora delle risposte da dare.")
                    .append("\nFinché non le dai, i numeri qui sotto possono cambiare, e l'imposta da confermare si chiede dopo.");
        }
        if (sb.length() == 0 && ci.size() < 2) {
            return new Voce(Passo.DATI, StatoPasso.ATTESA, "Per ora niente. Il resto si chiede quando ci sono tutti e due i quadri.");
        }
        if (sb.length() == 0) {
            return new Voce(Passo.DATI, StatoPasso.FATTO, r.date().domande().isEmpty() ? "Il programma non ha niente da chiederti." : "Hai dato tutte le risposte.");
        }
        return new Voce(Passo.DATI, r.DaFare() > 0 ? StatoPasso.DA_FARE : StatoPasso.ATTESA, sb.toString());
    }

    private static final String NON_RISCRITTI = "non si sono potuti riscrivere, forse perché sono aperti in un altro programma.";

    private static Voce PassoDocumenti(Situazione s, List<Dichiarazioni.Dichiarazione> ci) {
        if (ci.isEmpty()) return new Voce(Passo.DOCUMENTI, StatoPasso.ATTESA, "I PDF dei quadri, gli Excel con i dettagli e i report.");
        StringBuilder sb = new StringBuilder();
        StatoPasso stato = StatoPasso.FATTO;
        String aggiornati = "";
        boolean seguono = false;
        for (Dichiarazioni.Dichiarazione d : ci) {
            seguono |= InPreparazione(d);
            if (d.Aggiornata.compareTo(aggiornati) > 0) aggiornati = d.Aggiornata;
            if (!s.pdfVecchi().contains(d.Fam)) continue;
            stato = StatoPasso.DA_GUARDARE;
            if (sb.length() > 0) sb.append('\n');
            sb.append("I PDF del ").append(d.Fam.Etichetta).append(" non hanno le risposte di adesso");
            if (d.Definitiva) sb.append(": sono quelli della dichiarazione presentata, che non cambia.");
            else if (InPreparazione(d)) sb.append(": ").append(NON_RISCRITTI).append("\nChiudili e premi Aggiorna in alto.");
            else sb.append(", perché li ha archiviati una versione precedente del programma.\nPer averli aggiornati usa Ricalcola nel passo 2.");
        }
        if (!s.incompleti().isEmpty()) {
            stato = StatoPasso.DA_GUARDARE;
            if (sb.length() > 0) sb.append('\n');
            sb.append("Finché mancano dei dati i PDF hanno la scritta INCOMPLETA.\nQuando li completi il programma li riscrive da solo.");
        } else if (seguono && s.pdfVecchi().isEmpty()) {
            sb.append("I PDF hanno le risposte di adesso").append(aggiornati.isEmpty() ? "." : ", riscritti il " + Data(aggiornati) + ".")
                    .append("\nSe ne cambi una il programma li riscrive da solo.");
        } else if (sb.length() == 0) {
            sb.append("I PDF dei quadri, gli Excel con i dettagli e i report.");
        }
        return new Voce(Passo.DOCUMENTI, stato, sb.toString());
    }

    private static Voce PassoPresentata(Situazione s, List<Dichiarazioni.Dichiarazione> ci, boolean presentata) {
        if (presentata) {
            String dal = "";
            for (Dichiarazioni.Dichiarazione d : ci) if (d.DefinitivaDal.compareTo(dal) > 0) dal = d.DefinitivaDal;
            String nuova = s.nuove().isEmpty() ? "" : "\nC'è anche una nuova versione in preparazione, del " + Data(s.nuove().get(0).Creata)
                    + ".\nI numeri qui sotto restano quelli della dichiarazione presentata, finché non segni come presentata la nuova.";
            if (s.nuoveVecchie()) nuova += "\nDopo averla calcolata sono cambiati dei movimenti o delle opzioni: per averla aggiornata premi Ricalcola la nuova versione.";
            if (s.nuoveIncomplete()) nuova += "\nAlla nuova versione mancano dei dati, e i suoi PDF hanno la scritta INCOMPLETA.";
            if (s.nuovePdfVecchi()) nuova += "\nI PDF della nuova versione non hanno le risposte di adesso: " + NON_RISCRITTI + "\nChiudili e premi Aggiorna in alto.";
            return new Voce(Passo.PRESENTATA, s.nuoveVecchie() || s.nuoveIncomplete() || s.nuovePdfVecchi() ? StatoPasso.DA_GUARDARE : StatoPasso.FATTO,
                    "Segnata come presentata il " + Data(dal) + ".\nI suoi PDF non cambiano più." + nuova);
        }
        for (Dichiarazioni.Dichiarazione d : ci) {
            if (d.Definitiva) {
                return new Voce(Passo.PRESENTATA, StatoPasso.DA_FARE, "Per ora è segnato come presentato solo il " + d.Fam.Etichetta + ".");
            }
        }
        return new Voce(Passo.PRESENTATA, ci.isEmpty() ? StatoPasso.ATTESA : StatoPasso.DA_FARE,
                "Dopo averla inviata segnala come presentata: i PDF si bloccano come sono e nasce un backup dei dati.");
    }

    private static String MinuscolaIniziale(String s) {
        String t = s.strip();
        return t.isEmpty() ? t : Character.toLowerCase(t.charAt(0)) + t.substring(1);
    }

    /** {@code yyyy-MM-dd HH:mm:ss} nel formato italiano, senza i secondi. */
    static String Data(String iso) {
        if (iso == null || iso.length() < 10) return iso == null ? "" : iso;
        String g = iso.substring(8, 10) + "/" + iso.substring(5, 7) + "/" + iso.substring(0, 4);
        return iso.length() >= 16 ? g + " alle " + iso.substring(11, 16) : g;
    }

    // =================================================================================================
    // GLI ANNI
    // =================================================================================================
    /**
     * @param annoInCorso l'anno solare di oggi, che non è ancora chiuso
     * @return gli anni d'imposta di cui si può preparare la dichiarazione, dal più vecchio: dal primo movimento all'anno scorso, con quelli in
     *         mezzo senza movimenti perché le giacenze ci sono lo stesso, più quelli già archiviati
     */
    static List<Integer> Anni(Collection<String[]> movimenti, List<Dichiarazioni.Dichiarazione> elenco, int annoInCorso) {
        TreeSet<Integer> anni = new TreeSet<>();
        int primo = Integer.MAX_VALUE;
        for (String[] v : movimenti) {
            if (v[1] == null || v[1].length() < 4) continue;
            try {
                primo = Math.min(primo, Integer.parseInt(v[1].substring(0, 4)));
            } catch (NumberFormatException e) {
                //una data illeggibile non dà un anno
            }
        }
        for (int a = Math.max(primo, 2009); a < annoInCorso && primo != Integer.MAX_VALUE; a++) anni.add(a);
        for (Dichiarazioni.Dichiarazione d : elenco) {
            if (d.Fam != Dichiarazioni.Famiglia.RT && d.Fam != Dichiarazioni.Famiglia.RW) continue;
            try {
                anni.add(Integer.parseInt(d.Anno.trim()));
            } catch (NumberFormatException e) {
                //un anno illeggibile non si mostra
            }
        }
        return new ArrayList<>(anni);
    }

    // =================================================================================================
    // PRESENTATA
    // =================================================================================================
    /**
     * Quello che l'utente deve sapere prima di segnare come presentati dei quadri, perché da lì i PDF non cambiano più.
     *
     * @param s      la situazione letta adesso, dopo {@link #AggiornaPdf}: un PDF che era aperto può essere stato chiuso nel frattempo
     * @param quadri quelli da segnare, presi dagli stessi dati di {@code s}
     * @return una voce ciascuno, in HTML
     */
    static List<String> AvvisiPresentata(Situazione s, List<Dichiarazioni.Dichiarazione> quadri) {
        List<String> avvisi = new ArrayList<>();
        List<Dichiarazioni.Dichiarazione> daSegnare = quadri.stream().filter(d -> !d.Definitiva).toList();
        if (daSegnare.isEmpty()) return avvisi;
        boolean nuova = s.nuove().containsAll(daSegnare);
        if (nuova ? s.nuoveVecchie() : !s.cambiati().isEmpty()) avvisi.add("Dopo il calcolo sono cambiati dei movimenti o delle opzioni: i PDF hanno i numeri di prima.");
        if (nuova ? s.nuoveIncomplete() : !s.incompleti().isEmpty()) avvisi.add("Mancano ancora dei dati: i PDF hanno la scritta INCOMPLETA.");
        if (nuova && s.nuovePdfVecchi()) avvisi.add(AvvisoPdfVecchi("I PDF della nuova versione", true));
        for (Dichiarazioni.Dichiarazione d : daSegnare) {
            if (!nuova && s.pdfVecchi().contains(d.Fam)) avvisi.add(AvvisoPdfVecchi("I PDF del " + d.Fam.Etichetta, InPreparazione(d)));
        }
        return avvisi;
    }

    /** @param inPreparazione {@code false} per una bozza che il programma non riscrive mai */
    static String AvvisoPdfVecchi(String quali, boolean inPreparazione) {
        return quali + " non hanno le risposte di adesso: " + (inPreparazione ? NON_RISCRITTI + "<br>Per averli aggiornati premi Annulla, chiudili e riprova."
                : "li ha archiviati una versione precedente del programma.<br>Per averli aggiornati premi Annulla e usa Ricalcola.")
                + "<br>Se prosegui restano così.";
    }

    /**
     * Segna come presentati i quadri dell'anno, dopo una conferma sola: nell'archivio diventano definitivi, con un backup dei dati in comune.
     *
     * @param avvisi quello che l'utente deve sapere prima ({@link #AvvisiPresentata})
     * @return {@code true} se è cambiato qualcosa
     */
    public static boolean SegnaPresentata(int anno, List<Dichiarazioni.Dichiarazione> quadri, List<String> avvisi, Window owner) {
        List<Dichiarazioni.Dichiarazione> daSegnare = quadri.stream().filter(d -> d != null && !d.Definitiva).toList();
        if (daSegnare.isEmpty()) return false;
        StringBuilder sb = new StringBuilder();
        for (String a : avvisi) sb.append("- ").append(a).append("<br>");
        if (!avvisi.isEmpty()) sb.append("<br>");
        sb.append("Da adesso i PDF restano come sono, anche se poi cambi una risposta o un movimento.");
        for (Dichiarazioni.Dichiarazione d : daSegnare) {
            Dichiarazioni.Dichiarazione prima = Dichiarazioni.Definitiva(d.Fam, d.Anno);
            if (prima != null) {
                sb.append("<br>Il ").append(d.Fam.Etichetta).append(" del ").append(Data(prima.Creata))
                        .append(", oggi segnato come presentato, resta nell'archivio ma non è più quello valido.");
            }
        }
        sb.append("<br>Viene creato anche un backup dei dati di adesso, per ricostruire i valori dichiarati.").append(Principale_Dichiarazioni.NonNelBackup())
                .append("<br>Il segno si può togliere, e la dichiarazione torna in preparazione.");
        AppDialog.DialogResult r = AppDialog.builder(owner).windowTitle("Dichiarazione presentata").bodyTitle("Hai presentato la dichiarazione del " + anno + "?")
                .showTitleInBody(true).theme().type(avvisi.isEmpty() ? AppDialog.DialogType.INFO : AppDialog.DialogType.WARNING).message("")
                .details(sb.toString())
                .action(AppDialog.DialogAction.builder("no", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("si", "Segna come presentata").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("si")) return false;
        try {
            for (Dichiarazioni.Dichiarazione d : daSegnare) Dichiarazioni.ImpostaDefinitiva(d, true);
        } catch (IOException e) {
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Dichiarazione presentata", "Non è stato possibile salvare la scelta.", String.valueOf(e.getMessage()), owner);
            return true;
        }
        File zip = Principale_Dichiarazioni.CreaBackup(owner);
        if (zip == null) {
            Messaggi.WarningMessage("Dichiarazione presentata", "La dichiarazione è segnata come presentata, ma il backup non è stato creato.",
                    "Si può creare a mano da Opzioni - Backup e ripristino.", owner);
            return true;
        }
        try {
            for (Dichiarazioni.Dichiarazione d : daSegnare) Dichiarazioni.ImpostaBackup(d, zip.getName());
        } catch (IOException e) {
            LoggerGC.ScriviErrore(e);
        }
        return true;
    }

    /** Toglie il segno di presentata ai quadri dell'anno, dopo una conferma. @return {@code true} se tolto */
    public static boolean TogliPresentata(int anno, List<Dichiarazioni.Dichiarazione> quadri, Window owner) {
        List<Dichiarazioni.Dichiarazione> segnate = quadri.stream().filter(d -> d != null && d.Definitiva).toList();
        if (segnate.isEmpty()) return false;
        boolean seguiranno = segnate.stream().anyMatch(d -> !d.Fotografia.isEmpty());
        AppDialog.DialogResult r = AppDialog.builder(owner).windowTitle("Dichiarazione presentata").bodyTitle("Riaprire la dichiarazione del " + anno + "?")
                .showTitleInBody(true).theme().type(AppDialog.DialogType.WARNING).message("")
                .details("Serve se l'hai segnata per errore: la dichiarazione torna in preparazione."
                        + (seguiranno ? "<br>I suoi PDF si riscrivono con le risposte di adesso, e quelli presentati non restano nell'archivio." : "<br>I suoi PDF restano com'erano.")
                        + "<br><br>Per correggere una dichiarazione già inviata usa invece Prepara una nuova versione, che lascia questa com'è.")
                .action(AppDialog.DialogAction.builder("no", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("si", "Riapri la dichiarazione").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("si")) return false;
        try {
            for (Dichiarazioni.Dichiarazione d : segnate) Dichiarazioni.ImpostaDefinitiva(d, false);
        } catch (IOException e) {
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Dichiarazione presentata", "Non è stato possibile salvare la scelta.", String.valueOf(e.getMessage()), owner);
        }
        return true;
    }

    /**
     * Chiede quale modello si presenta per l'anno e lo salva.
     *
     * @return il modello, {@code null} se l'utente annulla
     */
    public static Principale_RiepilogoCompilazione.Modello ChiediModello(int anno, Window owner) {
        AppDialog.DialogResult r = AppDialog.builder(owner).windowTitle("Dichiarazione " + anno).bodyTitle("Quale modello presenti per il " + anno + "?")
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("")
                .details("730: quadri T e W.<br>Redditi Persone fisiche: quadri RT, RW e RX."
                        + "<br><br>Il programma prepara sempre i PDF di tutti e due, la scelta dice quali mostrarti, e si può cambiare.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("730", "Modello 730").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("pf", "Redditi Persone fisiche").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !(r.isAction("730") || r.isAction("pf"))) return null;
        Principale_RiepilogoCompilazione.Modello m = r.isAction("730") ? Principale_RiepilogoCompilazione.Modello.M730 : Principale_RiepilogoCompilazione.Modello.REDDITI_PF;
        if (!ScriviModello(anno, m)) System.out.println("Dichiarazioni : modello dell'anno " + anno + " non salvato");
        return m;
    }
}
