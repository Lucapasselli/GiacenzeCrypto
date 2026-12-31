package com.giacenzecrypto.giacenze_crypto;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Il «Riepilogo per la compilazione» di un anno d'imposta (21/12/2026): un PDF a tabelle con tutti i righi che il programma conosce,
 * da ricopiare sul modulo della dichiarazione, quadro RX compreso. Si prepara dalla scheda Le mie dichiarazioni e si può allegare alla
 * dichiarazione archiviata, senza cambiarne i file né i valori. I numeri vengono da {@link Principale_RighiStampa}, gli stessi che
 * compilano i PDF dei quadri: nessuna regola propria. Senza Swing: lancia eccezione se il PDF non si scrive.
 */
public final class Principale_RiepilogoCompilazione {

    private Principale_RiepilogoCompilazione() {
    }

    /** @return il nome del file del riepilogo di un anno */
    public static String NomeFile(int anno) {
        return "Riepilogo_compilazione_" + anno + ".pdf";
    }

    private static String Euro(BigDecimal b) {
        if (b == null) return "";
        String t = FormatoNumeri.Formatta(b.setScale(2, RoundingMode.HALF_UP).toPlainString(), FormatoNumeri.Tipo.EURO);
        return t == null ? b.toPlainString() : t;
    }

    /** @return l'importo all'euro come sul modulo, vuoto se il programma non lo compila */
    private static String Intero(BigDecimal b) {
        return b == null ? "" : Euro(b.setScale(0, RoundingMode.HALF_UP));
    }

    private static String[] Riga(String rigo, String cosa, BigDecimal importo) {
        return Riga(rigo, cosa, importo, false);
    }

    /** @param calcolato {@code true} se il programma ha fatto il conto: un importo assente vuol dire zero, e la casella resta vuota */
    private static String[] Riga(String rigo, String cosa, BigDecimal importo, boolean calcolato) {
        return new String[]{rigo, cosa, importo != null ? Intero(importo) : calcolato ? "zero, casella vuota" : "non calcolato, vedi le note"};
    }

    /** @return {@code true} se il T/RT archiviato dell'anno chiude con una plusvalenza, anche sotto la soglia dei 2.000 euro */
    private static boolean InGuadagno(int anno, Principale_MieDichiarazioni.Dati d) {
        BigDecimal netto = Principale_Riporti.NettoArchiviato(d.elenco(), anno);
        return netto != null && netto.signum() > 0;
    }

    /** Le righe della tabella del quadro RT: corrispettivi e costi, il risultato e la catena. */
    static List<String[]> RigheRT(int anno, Principale_MieDichiarazioni.Dati d, Principale_RighiStampa.Rt rt) {
        List<String[]> out = new ArrayList<>();
        Principale_Riporti.NomiRighi n = Principale_Riporti.Nomi(anno);
        BigDecimal[] ck = Principale_Riporti.CorrispettiviECostiArchiviati(d.elenco(), anno);
        boolean conPlusvalenza = false;
        if (ck != null) {
            //le caselle dove le scrive il PDF del quadro: nel modulo 2026 (anno 2025) RT41 ha quattro colonne e le cessioni dell'anno
            //stanno nella 3 e nella 4, nel modulo 2025 (anno 2024) le colonne sono due
            String corrispettivi = anno <= Principale_Riporti.PRIMO_ANNO_CRIPTO ? "RT31" : anno == 2024 ? "RT41 col. 1" : "RT41 col. 3";
            String costi = anno <= Principale_Riporti.PRIMO_ANNO_CRIPTO ? "RT32 col. 2" : anno == 2024 ? "RT41 col. 2" : "RT41 col. 4";
            out.add(Riga(corrispettivi, "Corrispettivi delle cessioni", ck[0]));
            out.add(Riga(costi, "Costi delle cessioni", ck[1]));
            BigDecimal netto = Principale_Riporti.NettoArrotondato(ck[0], ck[1]);
            BigDecimal stampato = Principale_Riporti.RisultatoStampato(anno, netto);
            conPlusvalenza = stampato.signum() > 0;
            if (stampato.signum() >= 0) {
                out.add(Riga(n.rt57(), "Plusvalenza" + (Principale_Riporti.AnnoConSoglia(anno) ? ", solo la parte oltre i 2.000 euro" : ""), stampato));
            } else {
                out.add(Riga(n.rt57().replace("col. 2", "col. 1") + " e " + (anno <= Principale_Riporti.PRIMO_ANNO_CRIPTO ? "RT94 col. 5" : "RT105 col. 5"),
                        "Perdita da riportare negli anni dopo", stampato.negate()));
            }
        }
        //la catena dell'imposta c'è solo con una plusvalenza: in un anno in perdita resta solo il credito dell'anno prima
        if (rt != null && (conPlusvalenza || (rt.catena() && InGuadagno(anno, d)))) {
            out.add(Riga(n.rt43(), "Minusvalenze degli anni prima usate", rt.rt43(), rt.catena()));
            out.add(Riga(n.rt88(), "Plusvalenza su cui si paga l'imposta", rt.rt88(), rt.catena()));
            out.add(Riga(n.rt89(), "Imposta del 26%", rt.rt89(), rt.catena()));
            out.add(Riga(n.rt45(), "Credito dell'anno prima usato", rt.rt45(), rt.catena()));
            out.add(Riga(n.rt90(), "Imposta da versare, codice 1715", rt.rt90(), rt.catena()));
        }
        if (rt != null && (rt.catena() || conPlusvalenza) && anno > Principale_Riporti.PRIMO_ANNO_CRIPTO) {
            out.add(Riga("RT112 col. 1", "Credito dell'anno prima", rt.rt112c1(), rt.catena()));
            if (Principale_Riporti.HaRt112Colonna2(anno)) out.add(Riga("RT112 col. 2", "Parte già usata in F24", rt.rt112c2(), rt.catena()));
            out.add(Riga("RT112 col. 3", "Credito che resta", rt.rt112c3(), rt.catena()));
        }
        return out;
    }

    /**
     * Le righe dei redditi finanziari, vuoto se l'anno non ne ha: i redditi da derivati della sezione II-A come li stampa il PDF del
     * quadro (dai movimenti di adesso) e la catena dell'imposta.
     */
    static List<String[]> RigheFinanziari(int anno, Principale_RT_Derivati.Esito derivati, Principale_RighiStampa.Rt rt) {
        List<String[]> out = new ArrayList<>();
        if (derivati != null && derivati.presente()) {
            boolean vecchio = anno <= Principale_Riporti.PRIMO_ANNO_CRIPTO;
            out.add(Riga(vecchio ? "RT21" : "RT11 col. 1", "Redditi da derivati, differenziali positivi e proventi", derivati.colonna1(), true));
            out.add(Riga(vecchio ? "RT22 col. 3" : "RT11 col. 2", "Redditi da derivati, costi e differenziali negativi", derivati.colonna2(), true));
            if (derivati.risultato().signum() >= 0) {
                out.add(Riga(vecchio ? "RT23" : "RT52 col. 2", "Risultato dei redditi finanziari", derivati.risultato(), true));
            } else {
                out.add(Riga(vecchio ? "RT93 col. 5" : "RT102 col. 5", "Perdita dei redditi finanziari da riportare", derivati.risultato().abs(), true));
            }
        }
        if (rt == null || !rt.finanziari()) return out;
        //senza derivati resta solo il credito dell'anno prima, in RT111
        if (derivati == null || derivati.presente() || rt.rt73() != null) {
            out.add(Riga("RT71 col. 3", "Minusvalenze usate", rt.rt71(), true));
            out.add(Riga("RT72", "Base dell'imposta", rt.rt72(), true));
            out.add(Riga("RT73", "Imposta del 26%", rt.rt73(), true));
            out.add(Riga("RT15", "Credito dell'anno prima usato", rt.rt15(), true));
            out.add(Riga("RT74", "Imposta da versare, codice 1100", rt.rt74(), true));
        }
        out.add(Riga("RT111 col. 1", "Credito dell'anno prima", rt.rt111c1(), true));
        out.add(Riga("RT111 col. 2", "Parte già usata in F24", rt.rt111c2(), true));
        out.add(Riga("RT111 col. 3", "Credito che resta", rt.rt111c3(), true));
        return out;
    }

    static List<String[]> RigheRW8(Principale_RighiStampa.Rw8 rw) {
        List<String[]> out = new ArrayList<>();
        if (rw == null || rw.Colonna(1) == null) return out;
        String[] cosa = {"", "Imposta dell'anno", "Credito della dichiarazione precedente", "Credito già usato in F24", "Acconti versati",
            "Imposta a debito, codice 1727", "Imposta a credito"};
        boolean del2023 = rw.anno() <= Principale_Versamenti.ANNO_MINIMO;
        for (int c = 1; c <= 6; c++) {
            if (del2023 && c != 1 && c != 5) continue;
            out.add(Riga("RW8 col. " + c, cosa[c], rw.Colonna(c), rw.Nota(c)));
        }
        return out;
    }

    static List<String[]> RigheRX(Principale_RighiStampa.Rx rx) {
        List<String[]> out = new ArrayList<>();
        boolean del2023 = rx.anno() <= Principale_Riporti.PRIMO_ANNO_CRIPTO;
        Object[][] righe = {{"RX20", "Redditi finanziari", rx.rx20()}, {"RX21", "Plusvalenze cripto", rx.rx21()}, {"RX27", "Bollo cripto", rx.rx27()}};
        for (Object[] r : righe) {
            BigDecimal[] v = (BigDecimal[]) r[2];
            boolean vuota = true;
            for (int c = 1; c <= 5; c++) if (v[c] != null) vuota = false;
            if (vuota) continue;
            String[] riga = new String[7];
            riga[0] = (String) r[0];
            riga[1] = (String) r[1];
            boolean tre = del2023 && !"RX20".equals(r[0]);
            for (int c = 1; c <= 5; c++) {
                riga[c + 1] = tre && (c == 2 || c == 5) ? "non c'è" : Intero(v[c]);
            }
            out.add(riga);
        }
        return out;
    }

    static List<String[]> RigheF24(Principale_MieDichiarazioni.Riquadro r) {
        List<String[]> out = new ArrayList<>();
        if (r == null) return out;
        for (Principale_Versamenti.Riga v : r.versamenti()) {
            out.add(new String[]{v.voce().codice, v.voce().nome, String.valueOf(v.annoRiferimento()),
                v.scadenza().format(GUI_VersamentoF24.FORMATO_DATA), Euro(v.dovuto()), Euro(v.versato()), Euro(v.residuo()), v.stato().testo});
        }
        return out;
    }

    /** Il modello della dichiarazione per cui si prepara il riepilogo: i righi hanno nomi diversi. */
    public enum Modello {
        REDDITI_PF("Redditi Persone fisiche", "RedditiPF"),
        M730("730", "730");

        public final String nome, file;

        Modello(String nome, String file) {
            this.nome = nome;
            this.file = file;
        }
    }

    /**
     * Le righe del quadro T del 730 (sezione V, cripto-attività) che il contribuente scrive: T41, T43, T45, T112. Il quadro T non ha i
     * righi dell'imposta: la calcola chi presta l'assistenza fiscale nel prospetto 730-3. Esiste dal 730/2025 (anno 2024).
     */
    static List<String[]> RigheT(int anno, Principale_MieDichiarazioni.Dati d, Principale_RighiStampa.Rt rt) {
        List<String[]> out = new ArrayList<>();
        BigDecimal[] ck = Principale_Riporti.CorrispettiviECostiArchiviati(d.elenco(), anno);
        boolean conPlusvalenza = false;
        if (ck != null) {
            //nel 730/2026 le cessioni del 2025 vanno nelle colonne 3 e 4, nel 730/2025 il rigo ha due colonne
            out.add(Riga(anno == 2024 ? "T41 col. 1" : "T41 col. 3", "Corrispettivi delle cessioni", ck[0]));
            out.add(Riga(anno == 2024 ? "T41 col. 2" : "T41 col. 4", "Costi delle cessioni", ck[1]));
            conPlusvalenza = Principale_Riporti.RisultatoStampato(anno, Principale_Riporti.NettoArrotondato(ck[0], ck[1])).signum() > 0;
        }
        if (rt != null && (conPlusvalenza || (rt.catena() && InGuadagno(anno, d)))) {
            out.add(Riga("T43", "Minusvalenze degli anni prima usate", rt.rt43(), rt.catena()));
            out.add(Riga("T45", "Credito dell'anno prima usato", rt.rt45(), rt.catena()));
        }
        if (rt != null && (rt.catena() || conPlusvalenza)) {
            out.add(Riga("T112 col. 1", "Credito dell'anno prima", rt.rt112c1(), rt.catena()));
            if (Principale_Riporti.HaRt112Colonna2(anno)) out.add(Riga("T112 col. 2", "Parte già usata in F24", rt.rt112c2(), rt.catena()));
        }
        return out;
    }

    /** Quello che il prospetto 730-3 dovrebbe mostrare, calcolato con le stesse regole: da riscontrare, non da scrivere. */
    static List<String[]> RighePerIl7303(int anno, Principale_MieDichiarazioni.Dati d, Principale_RighiStampa.Rt rt, Principale_RighiStampa.Rw8 rw) {
        List<String[]> out = new ArrayList<>();
        if (rt != null && rt.catena()) out.add(Riga("730-3", "Imposta sulle plusvalenze delle cripto-attività, codice 1715", rt.rt90(), true));
        BigDecimal[] ck = Principale_Riporti.CorrispettiviECostiArchiviati(d.elenco(), anno);
        if (ck != null) {
            BigDecimal stampato = Principale_Riporti.RisultatoStampato(anno, Principale_Riporti.NettoArrotondato(ck[0], ck[1]));
            if (stampato.signum() < 0) out.add(Riga("730-3", "Perdita delle cripto-attività da riportare negli anni dopo (l'anno dopo va in T105)", stampato.negate(), true));
        }
        if (rt != null && rt.finanziari()) out.add(Riga("730-3", "Imposta sui redditi finanziari, codice 1100", rt.rt74(), true));
        if (rw != null && rw.Colonna(1) != null) {
            out.add(Riga("730-3", "Imposta sul valore delle cripto-attività dell'anno (bollo)", rw.Colonna(1), true));
            if (rw.anno() > Principale_Versamenti.ANNO_MINIMO) {
                out.add(Riga("730-3", "Bollo a debito, codice 1727", rw.Colonna(5), rw.Nota(5)));
                out.add(Riga("730-3", "Bollo a credito", rw.Colonna(6), rw.Nota(6)));
            }
        }
        return out;
    }

    /** Le righe del rigo W8 che il contribuente scrive: colonne 2, 3 e 4 dal 730/2025. */
    static List<String[]> RigheW8(Principale_RighiStampa.Rw8 rw) {
        List<String[]> out = new ArrayList<>();
        if (rw == null || rw.Colonna(1) == null || rw.anno() <= Principale_Versamenti.ANNO_MINIMO) return out;
        out.add(Riga("W8 col. 2", "Credito della dichiarazione precedente", rw.Colonna(2), rw.Nota(2)));
        out.add(Riga("W8 col. 3", "Credito già usato in F24", rw.Colonna(3), rw.Nota(3)));
        out.add(Riga("W8 col. 4", "Acconti versati, codici 1728 e 1729", rw.Colonna(4), rw.Nota(4)));
        return out;
    }

    /** Le righe dei redditi da derivati del quadro T (sezione II) e del credito T111. */
    static List<String[]> RigheFinanziariT(int anno, Principale_RT_Derivati.Esito derivati, Principale_RighiStampa.Rt rt) {
        List<String[]> out = new ArrayList<>();
        if (derivati != null && derivati.presente()) {
            out.add(Riga("T11 col. 1", "Redditi da derivati, differenziali positivi e proventi", derivati.colonna1(), true));
            out.add(Riga("T11 col. 2", "Redditi da derivati, costi e differenziali negativi", derivati.colonna2(), true));
        }
        if (rt != null && rt.finanziari()) {
            out.add(Riga("T15", "Credito dell'anno prima usato", rt.rt15(), true));
            out.add(Riga("T111 col. 1", "Credito dell'anno prima", rt.rt111c1(), true));
            out.add(Riga("T111 col. 2", "Parte già usata in F24", rt.rt111c2(), true));
        }
        return out;
    }

    /** Gli altri righi del 730 che riguardano queste imposte: scelte dell'utente o dati che il programma non calcola. */
    static List<String[]> AltriRighi730(int anno) {
        List<String[]> out = new ArrayList<>();
        out.add(new String[]{"I2", "Quanto credito delle imposte dei quadri T e W usare con il modello F24 per pagare altre imposte. La parte non usata la rimborsa l'Agenzia", "tua scelta"});
        out.add(new String[]{"F6 col. 8 e 9", "Per non versare l'acconto del bollo dell'anno dopo, o per versarne uno minore", "tua scelta"});
        if (anno <= Principale_Versamenti.ANNO_MINIMO) {
            out.add(new String[]{"W8 col. 7", "Eccedenza di versamento a saldo del bollo (codice 1727)", "non calcolata dal programma"});
        } else {
            out.add(new String[]{"F14", "Eccedenza di versamento a saldo: codice 1 per il bollo, 14 per le plusvalenze cripto (730/2026)", "non calcolata dal programma"});
        }
        return out;
    }

    /** Scrive il riepilogo dell'anno per il modello Redditi Persone fisiche. */
    public static void ScriviPdf(int anno, Principale_MieDichiarazioni.Dati d, File f) throws IOException {
        ScriviPdf(anno, d, f, Modello.REDDITI_PF);
    }

    /**
     * Scrive il riepilogo dell'anno.
     *
     * @param d       i dati letti adesso ({@link Principale_MieDichiarazioni#Leggi})
     * @param modello il modello della dichiarazione: con il 730 i righi sono quelli dei quadri T e W, senza il quadro RX
     */
    public static void ScriviPdf(int anno, Principale_MieDichiarazioni.Dati d, File f, Modello modello) throws IOException {
        ScriviPdf(anno, d, f, modello, null);
    }

    /** @param breve l'anno in parole semplici, da mettere prima dei righi ({@link Principale_AnnoInBreve#Prepara}), {@code null} per i soli righi */
    static void ScriviPdf(int anno, Principale_MieDichiarazioni.Dati d, File f, Modello modello, Principale_AnnoInBreve.Pagina breve) throws IOException {
        if (modello == Modello.M730) {
            ScriviPdf730(anno, d, f, breve);
            return;
        }
        Principale_MieDichiarazioni.Riquadro riquadro = null;
        for (Principale_MieDichiarazioni.Riquadro r : Principale_MieDichiarazioni.Esamina(d)) if (r.anno() == anno) riquadro = r;
        Principale_RighiStampa.Rt rt = Principale_RighiStampa.CalcolaRT(anno, d);
        Principale_RighiStampa.Rw8 rw = Principale_RighiStampa.CalcolaRw8(anno, d);
        Principale_RighiStampa.Rx rx = Principale_RighiStampa.CalcolaRx(anno, d, rt, rw);

        Stampe stampa = new Stampe(f.getPath());
        stampa.AttivaVesteProspetto("RIEPILOGO PER LA COMPILAZIONE", "Anno " + anno);
        stampa.ApriDocumento();
        stampa.AggiungiCopertina("Riepilogo per la compilazione", "Dichiarazione delle cripto-attività", "Anno d'imposta",
                String.valueOf(anno), new SimpleDateFormat("dd/MM/yyyy HH:mm").format(new Date()));
        AnnoInBreve(stampa, breve);
        stampa.NuovaPagina();
        stampa.ContestoPagina("Riepilogo per la compilazione - anno " + anno, false);
        stampa.AggiungiTitoloSezione("Riepilogo per la compilazione", "Dichiarazione presentata nel " + (anno + 1));
        String contribuente = "";
        try {
            contribuente = ProfiliUtente.Aperto().dati().riga();
        } catch (RuntimeException e) {
            //nessun profilo aperto: niente intestazione
        }
        if (!contribuente.isEmpty()) stampa.AggiungiParagrafoReport(contribuente, true, 9f);
        stampa.AggiungiParagrafoReport("I righi dell'imposta dei quadri RT e RW, il quadro RX e i versamenti con il modello F24 che il programma conosce, da ricopiare sul modulo della dichiarazione."
                + " I righi dei singoli gruppi del quadro RW sono nel PDF del quadro."
                + " I nomi dei righi sono quelli del modello Redditi Persone fisiche: con il modello 730 gli stessi dati vanno nei quadri T e W, e il quadro RX non c'è."
                + " Vengono dalle dichiarazioni archiviate e dalle risposte date nelle schede Le mie dichiarazioni, Riporti e Versamenti."
                + " Una casella che il programma non compila resta da scrivere a mano, oppure è vuota perché vale zero."
                + " Il programma non dà consulenza fiscale: prima di presentare la dichiarazione conviene riscontrare gli importi con un professionista.", false, 8.5f);

        String[] colonne = {"Rigo", "Che cosa è", "Importo in euro"};
        float[] larghezze = {22, 53, 25};
        boolean[] destra = {false, false, true};
        List<String[]> righeRT = RigheRT(anno, d, rt);
        if (!righeRT.isEmpty()) {
            stampa.AggiungiParagrafoReport("Quadro RT - plusvalenze delle cripto-attività", true, 11f);
            stampa.AggiungiTabellaReport(colonne, larghezze, destra, righeRT, null);
        }
        Principale_RT_Derivati.Esito derivati = null;
        try {
            derivati = Principale_RT_Derivati.Calcola(String.valueOf(anno));
        } catch (RuntimeException e) {
            //senza i movimenti caricati (o con un errore) la sezione dei derivati non si mostra
        }
        List<String[]> righeFin = RigheFinanziari(anno, derivati, rt);
        if (!righeFin.isEmpty()) {
            stampa.AggiungiParagrafoReport("Quadro RT - redditi finanziari (derivati)", true, 11f);
            if (derivati != null && derivati.presente()) {
                stampa.AggiungiParagrafoReport("I redditi da derivati vengono dai movimenti di adesso, come nel PDF del quadro. Gli altri redditi della stessa sezione, se ci sono, vanno sommati a mano.", false, 8f);
            }
            stampa.AggiungiTabellaReport(colonne, larghezze, destra, righeFin, null);
        }
        List<String[]> righeRW = RigheRW8(rw);
        if (!righeRW.isEmpty()) {
            stampa.AggiungiParagrafoReport("Quadro RW - rigo RW8, imposta sul valore delle cripto-attività", true, 11f);
            stampa.AggiungiTabellaReport(colonne, larghezze, destra, righeRW, null);
        }
        List<String[]> righeRX = RigheRX(rx);
        if (!righeRX.isEmpty()) {
            stampa.AggiungiParagrafoReport("Quadro RX - risultato della dichiarazione", true, 11f);
            stampa.AggiungiParagrafoReport("Solo per chi presenta il modello Redditi Persone fisiche: il 730 non ha il quadro RX, debiti e crediti sono nel prospetto 730-3 e l'uso del credito si sceglie nel rigo I2.", false, 8f);
            stampa.AggiungiParagrafoReport("Colonne: 1 debito, 2 credito, 3 eccedenza di versamento a saldo, 4 credito chiesto a rimborso, 5 credito da riportare o compensare.", false, 8f);
            stampa.AggiungiTabellaReport(new String[]{"Rigo", "Imposta", "Col. 1", "Col. 2", "Col. 3", "Col. 4", "Col. 5"},
                    new float[]{10, 24, 13, 13, 13, 13, 14}, new boolean[]{false, false, true, true, true, true, true}, righeRX, null);
        }
        List<String[]> righeF24 = RigheF24(riquadro);
        if (!righeF24.isEmpty()) {
            stampa.AggiungiParagrafoReport("Modello F24 - versamenti dell'anno", true, 11f);
            stampa.AggiungiTabellaReport(new String[]{"Codice", "Che cosa versa", "Anno rif.", "Scadenza", "Dovuto", "Versato", "Resta", "Stato"},
                    new float[]{8, 27, 8, 10, 11, 11, 11, 14}, new boolean[]{false, false, false, false, true, true, true, false}, righeF24, null);
        }

        List<String> note = new ArrayList<>();
        //l'anno in breve ha già l'elenco di quello che manca
        if (riquadro != null && breve == null) {
            for (Principale_MieDichiarazioni.Mancanza m : riquadro.mancanze()) note.add(m.testo().replace("\n", " "));
            for (Principale_RiportiGuida.Domanda q : riquadro.domande()) note.add("Manca una risposta: " + q.titolo() + ". Si dà con Rispondi nella scheda Le mie dichiarazioni.");
            if (riquadro.attesa() != null) note.add("Prima va completata la dichiarazione del " + riquadro.attesa() + ", da cui questa dipende.");
        }
        note.addAll(rt.note());
        note.addAll(rw.note());
        note.addAll(rx.note());
        if (!note.isEmpty()) {
            stampa.AggiungiParagrafoReport("Note", true, 11f);
            for (String n : note) stampa.AggiungiParagrafoReport(n, false, 8f);
        }
        if (!stampa.ScriviPDF(false)) throw new IOException("il PDF del riepilogo non si è potuto scrivere");
    }

    /** Le pagine dell'anno in parole semplici, prima di quelle con i righi. */
    private static void AnnoInBreve(Stampe stampa, Principale_AnnoInBreve.Pagina p) {
        if (p == null) return;
        stampa.NuovaPaginaTesto(Principale_AnnoInBreve.TITOLO + " - " + p.anno(), Principale_AnnoInBreve.TITOLO, p.sotto() + " I righi da scrivere nel modulo sono nelle pagine dopo.");
        stampa.AggiungiRiquadriReport(p.numeri().stream().map(n -> new String[] {n.nome(), n.valore(), n.sotto()}).toList());
        for (Principale_AnnoInBreve.Sezione s : p.sezioni()) {
            List<String[]> righe = new ArrayList<>();
            for (Principale_AnnoInBreve.Riga r : s.righe()) {
                String[] x = new String[2 + r.valori().length];
                x[0] = r.nome();
                x[1] = r.sotto();
                System.arraycopy(r.valori(), 0, x, 2, r.valori().length);
                righe.add(x);
            }
            stampa.AggiungiSezioneReport(s.titolo(), s.colonne(), Larghezze(s), righe, s.importi(), s.conTotale(), s.testo());
        }
    }

    private static float[] Larghezze(Principale_AnnoInBreve.Sezione s) {
        float[] l = new float[s.colonne().length];
        java.util.Arrays.fill(l, s.importi() ? 15 : 78);
        if (l.length > 0) l[0] = s.importi() ? 100 - 15 * (l.length - 1) : l.length == 1 ? 100 : 22;
        return l;
    }

    /** Il riepilogo per il modello 730: quadro T, rigo W8, gli altri righi del 730, quello da riscontrare nel 730-3 e i versamenti. */
    private static void ScriviPdf730(int anno, Principale_MieDichiarazioni.Dati d, File f, Principale_AnnoInBreve.Pagina breve) throws IOException {
        Principale_MieDichiarazioni.Riquadro riquadro = null;
        for (Principale_MieDichiarazioni.Riquadro r : Principale_MieDichiarazioni.Esamina(d)) if (r.anno() == anno) riquadro = r;
        Principale_RighiStampa.Rt rt = Principale_RighiStampa.CalcolaRT(anno, d);
        Principale_RighiStampa.Rw8 rw = Principale_RighiStampa.CalcolaRw8(anno, d);
        Principale_RT_Derivati.Esito derivati = null;
        try {
            derivati = Principale_RT_Derivati.Calcola(String.valueOf(anno));
        } catch (RuntimeException e) {
            //senza i movimenti caricati la sezione dei derivati non si mostra
        }

        Stampe stampa = new Stampe(f.getPath());
        stampa.AttivaVesteProspetto("RIEPILOGO PER LA COMPILAZIONE - 730", "Anno " + anno);
        stampa.ApriDocumento();
        stampa.AggiungiCopertina("Riepilogo per la compilazione", "Modello 730 - cripto-attività", "Anno d'imposta",
                String.valueOf(anno), new SimpleDateFormat("dd/MM/yyyy HH:mm").format(new Date()));
        AnnoInBreve(stampa, breve);
        stampa.NuovaPagina();
        stampa.ContestoPagina("Riepilogo per la compilazione, modello 730 - anno " + anno, false);
        stampa.AggiungiTitoloSezione("Riepilogo per la compilazione, modello 730", "Dichiarazione presentata nel " + (anno + 1));
        String contribuente = "";
        try {
            contribuente = ProfiliUtente.Aperto().dati().riga();
        } catch (RuntimeException e) {
            //nessun profilo aperto: niente intestazione
        }
        if (!contribuente.isEmpty()) stampa.AggiungiParagrafoReport(contribuente, true, 9f);
        stampa.AggiungiParagrafoReport("I righi dei quadri T e W del modello 730 che il programma conosce, da ricopiare sul modulo."
                + " Con il 730 l'imposta non la calcoli tu: la calcola chi presta l'assistenza fiscale (sostituto, CAF o professionista) e la mostra nel prospetto di liquidazione 730-3."
                + " Le righe segnate 730-3 sono quello che il prospetto dovrebbe mostrare con le stesse regole, da riscontrare."
                + " Il 730 non ha il quadro RX. Una casella che il programma non compila resta da scrivere a mano, oppure è vuota perché vale zero."
                + " Il programma non dà consulenza fiscale: prima di presentare la dichiarazione conviene riscontrare gli importi con un professionista.", false, 8.5f);

        String[] colonne = {"Rigo", "Che cosa è", "Importo in euro"};
        float[] larghezze = {22, 53, 25};
        boolean[] destra = {false, false, true};
        if (anno <= Principale_Riporti.PRIMO_ANNO_CRIPTO) {
            //il 730/2024 non ha il quadro T: le plusvalenze cripto si dichiarano con il quadro RT del Redditi PF, insieme al 730
            stampa.AggiungiParagrafoReport("Plusvalenze delle cripto-attività: quadro RT del modello Redditi PF", true, 11f);
            stampa.AggiungiParagrafoReport("Per il " + anno + " il 730 non ha il quadro T: le istruzioni dicono di presentare in aggiunta il quadro RT del modello Redditi Persone fisiche " + (anno + 1) + ", con questi righi.", false, 8f);
            List<String[]> righeRT = RigheRT(anno, d, rt);
            if (!righeRT.isEmpty()) stampa.AggiungiTabellaReport(colonne, larghezze, destra, righeRT, null);
        } else {
            List<String[]> righeT = RigheT(anno, d, rt);
            if (!righeT.isEmpty()) {
                stampa.AggiungiParagrafoReport("Quadro T - sezione V, plusvalenze delle cripto-attività", true, 11f);
                stampa.AggiungiTabellaReport(colonne, larghezze, destra, righeT, null);
            }
            List<String[]> righeFin = RigheFinanziariT(anno, derivati, rt);
            if (!righeFin.isEmpty()) {
                stampa.AggiungiParagrafoReport("Quadro T - redditi finanziari (derivati)", true, 11f);
                if (derivati != null && derivati.presente()) {
                    stampa.AggiungiParagrafoReport("I redditi da derivati vengono dai movimenti di adesso, come nel PDF del quadro. Gli altri redditi della stessa sezione, se ci sono, vanno sommati a mano.", false, 8f);
                }
                stampa.AggiungiTabellaReport(colonne, larghezze, destra, righeFin, null);
            }
        }
        List<String[]> righeW = RigheW8(rw);
        if (!righeW.isEmpty()) {
            stampa.AggiungiParagrafoReport("Quadro W - rigo W8, imposta sul valore delle cripto-attività", true, 11f);
            stampa.AggiungiTabellaReport(colonne, larghezze, destra, righeW, null);
        } else if (rw.Colonna(1) != null) {
            stampa.AggiungiParagrafoReport("Quadro W - rigo W8", true, 11f);
            stampa.AggiungiParagrafoReport("Per il " + anno + " il rigo W8 ha solo la colonna 7, l'eccedenza di versamento a saldo, che il programma non calcola. L'imposta la calcola il 730-3.", false, 8f);
        }
        List<String[]> righe7303 = RighePerIl7303(anno, d, rt, rw);
        if (!righe7303.isEmpty()) {
            stampa.AggiungiParagrafoReport("Da riscontrare nel prospetto 730-3", true, 11f);
            stampa.AggiungiTabellaReport(colonne, larghezze, destra, righe7303, null);
        }
        stampa.AggiungiParagrafoReport("Altri righi del 730", true, 11f);
        stampa.AggiungiTabellaReport(new String[]{"Rigo", "A che cosa serve", "Dal programma"}, new float[]{16, 60, 24},
                new boolean[]{false, false, false}, AltriRighi730(anno), null);
        List<String[]> righeF24 = RigheF24(riquadro);
        if (!righeF24.isEmpty()) {
            stampa.AggiungiParagrafoReport("Modello F24 - versamenti dell'anno", true, 11f);
            stampa.AggiungiParagrafoReport("Con il 730 il modello F24 di queste imposte lo prepara chi presta l'assistenza fiscale: il sostituto non le trattiene in busta paga. I codici e le scadenze sono gli stessi.", false, 8f);
            stampa.AggiungiTabellaReport(new String[]{"Codice", "Che cosa versa", "Anno rif.", "Scadenza", "Dovuto", "Versato", "Resta", "Stato"},
                    new float[]{8, 27, 8, 10, 11, 11, 11, 14}, new boolean[]{false, false, false, false, true, true, true, false}, righeF24, null);
        }
        List<String> note = new ArrayList<>();
        //l'anno in breve ha già l'elenco di quello che manca
        if (riquadro != null && breve == null) {
            for (Principale_MieDichiarazioni.Mancanza m : riquadro.mancanze()) note.add(m.testo().replace("\n", " "));
            for (Principale_RiportiGuida.Domanda q : riquadro.domande()) note.add("Manca una risposta: " + q.titolo() + ". Si dà con Rispondi nella scheda Le mie dichiarazioni.");
            if (riquadro.attesa() != null) note.add("Prima va completata la dichiarazione del " + riquadro.attesa() + ", da cui questa dipende.");
        }
        //le note dei righi parlano dei righi del Redditi PF: per il 730 si dicono con i righi T e W8, come nei PDF dei quadri
        note.addAll(Principale_RighiStampa.NoteT(rt));
        note.addAll(Principale_RighiStampa.NoteW8(rw));
        if (!note.isEmpty()) {
            stampa.AggiungiParagrafoReport("Note", true, 11f);
            for (String n : note) stampa.AggiungiParagrafoReport(n, false, 8f);
        }
        if (!stampa.ScriviPDF(false)) throw new IOException("il PDF del riepilogo non si è potuto scrivere");
    }
}
