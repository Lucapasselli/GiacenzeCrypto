package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * I righi che le stampe dei quadri RT, RW e RX possono compilare con le risposte date dall'utente (21/12/2026): la catena delle
 * plusvalenze (RT43, RT88, RT89, RT45, RT90, RT112), i redditi finanziari (RT71-RT74, RT15, RT111), le colonne 2-6 di RW8 e i righi
 * RX20, RX21 e RX27. Una sola fonte per i PDF dei quadri e per il riepilogo della compilazione. Non ha regole proprie: usa
 * {@link Principale_Riporti#CalcolaRighiDelloAnno}, {@link Principale_RedditiFinanziari} e {@link Principale_Versamenti}.
 *
 * <p>Un valore {@code null} vuol dire che il programma non lo sa con certezza, e la casella resta vuota. In particolare la catena si
 * compila solo quando la scheda Le mie dichiarazioni non ha domande da cui dipende, le colonne 4-6 di RW8 solo quando gli acconti
 * dell'anno risultano tutti versati o non dovuti, la colonna 5 di RX solo quando si sa quanto è stato chiesto a rimborso e non c'è un
 * versamento in più da spiegare. Senza Swing e senza scrivere nulla.</p>
 */
public final class Principale_RighiStampa {

    private Principale_RighiStampa() {
    }

    /**
     * I righi della sezione delle plusvalenze e dei redditi finanziari del quadro RT, {@code null} dove non si stampa niente.
     * {@code rt112c2} c'è solo per il 2024 ({@link Principale_Riporti#HaRt112Colonna2}).
     *
     * @param catena {@code true} se la catena delle plusvalenze è calcolata: un rigo {@code null} vuol dire zero
     * @param finanziari come {@code catena}, per i righi dei redditi finanziari
     */
    public record Rt(int anno, BigDecimal rt43, BigDecimal rt88, BigDecimal rt89, BigDecimal rt45, BigDecimal rt90,
            BigDecimal rt112c1, BigDecimal rt112c2, BigDecimal rt112c3, BigDecimal rt71, BigDecimal rt72, BigDecimal rt73, BigDecimal rt15, BigDecimal rt74,
            BigDecimal rt111c1, BigDecimal rt111c2, BigDecimal rt111c3, List<String> note, boolean catena, boolean finanziari) {

        static Rt Vuoto(int anno, List<String> note) {
            return new Rt(anno, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, note, false, false);
        }

        /** @return {@code true} se c'è almeno un rigo da stampare */
        public boolean Presente() {
            for (BigDecimal b : new BigDecimal[]{rt43, rt88, rt89, rt45, rt90, rt112c1, rt112c2, rt112c3, rt71, rt72, rt73, rt15, rt74, rt111c1, rt111c2, rt111c3}) {
                if (b != null) return true;
            }
            return false;
        }
    }

    /**
     * Le sei colonne del rigo RW8, indice 1-6 ({@code colonne[0]} non si usa), {@code null} dove la casella resta vuota.
     *
     * @param note le spiegazioni da stampare
     * @param conosciute fino a quale colonna il programma ha fatto il conto (0 nessuna, 1 la sola imposta, 3 anche le risposte sul
     *                   credito, 6 tutte): fin lì un {@code null} vuol dire zero e non «non lo so»
     */
    public record Rw8(int anno, BigDecimal[] colonne, List<String> note, int conosciute) {

        public BigDecimal Colonna(int c) {
            return colonne[c];
        }

        /** @return {@code true} se il programma ha fatto il conto della colonna, zero compreso */
        public boolean Nota(int c) {
            return c <= conosciute;
        }

        /** @return {@code true} se tutte le colonne sono calcolate */
        public boolean completo() {
            return conosciute >= 6;
        }
    }

    /**
     * I righi del quadro RX con le colonne 1-5 (indice 1-5, {@code [0]} non si usa), {@code null} dove la casella resta vuota. Nel
     * modello dell'anno d'imposta 2023 RX21 e RX27 hanno solo le colonne 1, 3 e 4.
     */
    public record Rx(int anno, BigDecimal[] rx20, BigDecimal[] rx21, BigDecimal[] rx27, List<String> note) {

        /** @return {@code true} se almeno una casella ha un valore: una pagina RX vuota non si stampa */
        public boolean Presente() {
            for (BigDecimal[] r : new BigDecimal[][]{rx20, rx21, rx27}) {
                for (BigDecimal b : r) if (b != null) return true;
            }
            return false;
        }
    }

    /** @return il nome del modulo del quadro RX dell'anno d'imposta in {@code Immagini/}, {@code null} se il programma non lo ha */
    public static String ModuloRx(int anno) {
        return anno >= 2023 && anno <= 2025 ? "QuadroRX_" + anno + ".pdf" : null;
    }

    /** Le note dei righi compilati, in HTML per le pagine di note dei PDF: un paragrafo per nota, testo protetto. */
    public static String NoteHtml(List<String> note) {
        if (note == null || note.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("<html><font size=\"2\" face=\"Courier New,Courier, mono\"><br><b>RIGHI COMPILATI DAL PROGRAMMA CON LE RISPOSTE</b><br>");
        for (String n : note) sb.append(n.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")).append("<br>");
        return sb.append("</font></html>").toString();
    }

    /** Le domande della scheda Le mie dichiarazioni da cui dipende la catena del quadro RT. */
    private static final Set<Principale_RiportiGuida.Tipo> DOMANDE_RT = Set.of(Principale_RiportiGuida.Tipo.PERDITA,
            Principale_RiportiGuida.Tipo.CONFERMA, Principale_RiportiGuida.Tipo.RIMBORSO, Principale_RiportiGuida.Tipo.CREDITO_RT45,
            Principale_RiportiGuida.Tipo.COMPENSATO_RT112);
    /** Quelle da cui dipendono i redditi finanziari. */
    private static final Set<Principale_RiportiGuida.Tipo> DOMANDE_FIN = Set.of(Principale_RiportiGuida.Tipo.CREDITO_RT111,
            Principale_RiportiGuida.Tipo.COMPENSATO_RT111);
    /** Quelle sul credito del bollo, da cui dipendono le colonne 2 e 3 del rigo RW8 e quindi anche le altre. */
    private static final Set<Principale_RiportiGuida.Tipo> DOMANDE_CREDITO_RW = Set.of(Principale_RiportiGuida.Tipo.RIMBORSO_BOLLO,
            Principale_RiportiGuida.Tipo.CREDITO_RW8, Principale_RiportiGuida.Tipo.COMPENSATO_RW8);
    /** Tutte quelle da cui dipende il rigo RW8: gli acconti lasciano comunque compilate le colonne 2 e 3. */
    private static final Set<Principale_RiportiGuida.Tipo> DOMANDE_RW = Set.of(Principale_RiportiGuida.Tipo.RIMBORSO_BOLLO,
            Principale_RiportiGuida.Tipo.CREDITO_RW8, Principale_RiportiGuida.Tipo.COMPENSATO_RW8, Principale_RiportiGuida.Tipo.ACCONTI_BOLLO);

    /**
     * Le domande da cui dipendono i righi di un quadro, fra quelle che la scheda Le mie dichiarazioni mostra per l'anno. L'imposta da confermare non c'è, perché riguarda la dichiarazione già presentata.
     */
    static boolean RiguardaIlQuadro(Dichiarazioni.Famiglia fam, Principale_RiportiGuida.Tipo tipo) {
        return fam == Dichiarazioni.Famiglia.RW ? DOMANDE_RW.contains(tipo) : fam == Dichiarazioni.Famiglia.RT && (DOMANDE_RT.contains(tipo) || DOMANDE_FIN.contains(tipo));
    }

    /**
     * Che cosa manca al quadro T/RT dell'anno perché i suoi righi siano tutti compilati, una frase breve per voce: è l'elenco che la
     * stampa mette sotto la scritta INCOMPLETA.
     *
     * @return vuoto se non manca niente, o se il programma non compila i righi di quell'anno
     */
    public static List<String> MancaRT(int anno, Principale_MieDichiarazioni.Dati d) {
        List<String> out = new ArrayList<>();
        Principale_MieDichiarazioni.Riquadro r = Principale_Versamenti.AnnoSupportato(anno) ? Riquadro(anno, d) : null;
        if (r == null || Principale_Versamenti.Scegli(d.elenco(), Dichiarazioni.Famiglia.RT, anno) == null) return out;
        if (r.attesa() != null) out.add(DaRispondere(r.attesa(), anno));
        out.addAll(Risposte(r, Dichiarazioni.Famiglia.RT));
        BigDecimal derivati = Principale_Riporti.DerivatiArchiviati(d.elenco(), anno);
        if ((derivati == null || derivati.signum() == 0) && Principale_RedditiFinanziari.AnnoCalcolabile(anno)
                && Positivo(d.Valore(VersamentiF24.CHIAVE_RT111_COL1, anno)) != null && d.Valore(VersamentiF24.CHIAVE_RT111_COL2, anno) == null) {
            out.add("Quanto del credito sui redditi finanziari è già stato usato con il modello F24, nella scheda Riporti.");
        }
        return out;
    }

    /** Come {@link #MancaRT} per il rigo W8/RW8 del quadro W/RW. */
    public static List<String> MancaRW(int anno, Principale_MieDichiarazioni.Dati d, Rw8 rw) {
        List<String> out = new ArrayList<>();
        if (rw == null || rw.conosciute() == 0 || rw.completo()) return out;
        Principale_MieDichiarazioni.Riquadro r = Riquadro(anno, d);
        if (r != null) out.addAll(Risposte(r, Dichiarazioni.Famiglia.RW));
        if (!out.isEmpty()) return out;
        if (!rw.Nota(2)) {
            //Il credito viene dall'anno prima, e quello a sua volta da prima: la causa è la prima domanda sul bollo che si trova risalendo
            for (int a = anno - 1; a > Principale_Versamenti.ANNO_MINIMO; a--) {
                Principale_MieDichiarazioni.Riquadro prima = Riquadro(a, d);
                if (prima != null && Chiede(prima, DOMANDE_RW)) {
                    out.add(DaRispondere(a, anno));
                    return out;
                }
                //un anno con il suo credito già scritto non dipende da quelli prima, solo dai suoi acconti
                if (d.Valore(VersamentiF24.CHIAVE_RW8_COL2, a) != null) break;
            }
            out.add("Gli acconti del bollo versati per il " + (anno - 1) + ", oppure il credito dell'anno prima riportato nel " + anno
                    + " (zero se non c'era), nella scheda Versamenti.");
        } else if (Principale_Versamenti.LeggiDati(anno - 1, null, d.elenco()).rw8Colonna1() == null) {
            out.add("Il W/RW del " + (anno - 1) + ", da preparare anche se è vuoto: dice quanti acconti del bollo erano dovuti per il " + anno + ".");
        } else {
            //ad anno finito c'è la domanda sugli acconti, che chi non li ha versati chiude con una risposta: qui l'anno è ancora in corso
            out.add("Gli acconti del bollo del " + anno + " (codici 1728 e 1729), che nella scheda Versamenti non risultano tutti versati."
                    + " Se non li versi, lo puoi dire dal 1° gennaio " + (anno + 1) + " nella scheda Le mie dichiarazioni.");
        }
        return out;
    }

    private static String DaRispondere(int attesa, int anno) {
        return "Le risposte del " + attesa + " nella scheda Le mie dichiarazioni, da cui dipende il " + anno + ".";
    }

    private static List<String> Risposte(Principale_MieDichiarazioni.Riquadro r, Dichiarazioni.Famiglia fam) {
        List<String> out = new ArrayList<>();
        for (Principale_RiportiGuida.Domanda q : r.domande()) if (RiguardaIlQuadro(fam, q.tipo())) out.add("Una risposta: " + q.titolo() + ".");
        return out;
    }

    // ------------------------------------------------------------------------------------------------ con i righi del 730
    /**
     * Le note di {@link #CalcolaRT} con i nomi dei righi del quadro T: il 730 non ha i righi dell'imposta, che si riscontrano nel 730-3.
     * Fino al 2023 il quadro T non esiste e le note restano quelle del quadro RT.
     */
    static List<String> NoteT(Rt rt) {
        if (rt.anno() <= Principale_Riporti.PRIMO_ANNO_CRIPTO) return rt.note();
        Principale_Riporti.NomiRighi n = Principale_Riporti.Nomi(rt.anno());
        String catena = "I righi " + n.rt43() + ", " + n.rt88() + ", " + n.rt89() + ", " + n.rt45() + " e " + n.rt90();
        List<String> out = new ArrayList<>();
        for (String x : rt.note()) {
            boolean conImposta = x.startsWith(catena + " sono compilati") || x.startsWith("I righi RT71-RT74, RT15 e RT111 dei redditi finanziari sono compilati");
            out.add(x.replace(catena, "I righi T43, T45 e T112")
                    .replace("I righi RT71-RT74, RT15 e RT111 dei redditi finanziari", "I righi T15 e T111 dei redditi finanziari")
                    .replace("resta in RT112 colonna 3 e passa in RX21 colonna 2", "si indica in T112 colonna 1")
                    .replace("resta in colonna 3 e passa in RX20 colonna 2", "si indica in colonna 1")
                    .replace("le colonne 2 e 3 non sono compilate", "la colonna 2 non è compilata")
                    .replace("RT111", "T111") + (conImposta ? " L'imposta la calcola il prospetto 730-3." : ""));
        }
        return out;
    }

    /** Le note di {@link #CalcolaRw8} con il rigo W8 del 730, che ha solo le colonne 2, 3 e 4. Vuoto fino al 2023, che non le aveva. */
    static List<String> NoteW8(Rw8 rw) {
        if (rw == null || rw.anno() <= Principale_Versamenti.ANNO_MINIMO) return List.of();
        List<String> out = new ArrayList<>();
        for (String x : rw.note()) {
            int formula = x.indexOf(", colonne 5 e 6 dalla formula");
            if (formula > 0) x = x.substring(0, formula) + ". Le caselle vuote sono a zero.";
            out.add(x.replace("RW8", "W8").replace("le colonne 2-6 non sono compilate", "le colonne 2, 3 e 4 non sono compilate")
                    .replace("le colonne 4, 5 e 6 non sono compilate", "la colonna 4 non è compilata"));
        }
        return out;
    }

    // ------------------------------------------------------------------------------------------------ l'impronta dei righi stampati
    /** Il valore di {@link Dichiarazioni.Dichiarazione#ImprontaRighi} quando le risposte non compilano niente e non manca niente. */
    static final String NESSUN_RIGO = "0-0";

    /**
     * Un'impronta di quello che le risposte hanno scritto nei PDF di una dichiarazione: due stampe con gli stessi valori ma con risposte
     * diverse hanno la stessa {@link Dichiarazioni.Dichiarazione#Impronta()} e questa diversa. Non contiene gli importi. La parte dopo il
     * trattino è quella del quadro RX, che cambia anche con dati che arrivano dopo la presentazione (il rimborso chiesto si dice
     * archiviando l'anno dopo).
     *
     * @param righi i valori dei righi, {@code null} per una casella vuota
     * @param manca quello che manca ({@link #MancaRT}, {@link #MancaRW})
     */
    private static String Impronta(BigDecimal[] righi, List<String> manca, Rx rx) {
        List<BigDecimal> diRx = new ArrayList<>();
        if (rx != null) for (BigDecimal[] r : new BigDecimal[][]{rx.rx20(), rx.rx21(), rx.rx27()}) diRx.addAll(java.util.Arrays.asList(r));
        return Sommario(java.util.Arrays.asList(righi), manca) + "-" + Sommario(diRx, List.of());
    }

    /** @return {@code "0"} se non c'è nessun valore e non manca niente, altrimenti il digest */
    private static String Sommario(List<BigDecimal> valori, List<String> manca) {
        if (manca.isEmpty() && valori.stream().allMatch(java.util.Objects::isNull)) return "0";
        StringBuilder sb = new StringBuilder();
        for (BigDecimal v : valori) sb.append(v == null ? "" : v.stripTrailingZeros().toPlainString()).append('|');
        for (String m : manca) sb.append(m).append('|');
        return Dichiarazioni.Sha256(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    static String ImprontaRT(Rt rt, List<String> manca, Rx rx) {
        return Impronta(new BigDecimal[]{rt.rt43(), rt.rt88(), rt.rt89(), rt.rt45(), rt.rt90(), rt.rt112c1(), rt.rt112c2(), rt.rt112c3(), rt.rt71(),
            rt.rt72(), rt.rt73(), rt.rt15(), rt.rt74(), rt.rt111c1(), rt.rt111c2(), rt.rt111c3()}, manca, rx);
    }

    /** La colonna 1 di RW8 non conta: è un totale della dichiarazione e sta già nella sua impronta. */
    static String ImprontaRW(Rw8 rw, List<String> manca, Rx rx) {
        BigDecimal[] righi = new BigDecimal[5];
        for (int c = 2; c <= 6; c++) righi[c - 2] = rw.Colonna(c);
        return Impronta(righi, manca, rx);
    }

    /**
     * I quadri archiviati dell'anno i cui PDF non hanno i righi che le risposte di adesso compilerebbero, perché le risposte sono arrivate
     * o cambiate dopo. Vale la dichiarazione scelta per l'anno, cioè quella presentata se c'è. Il quadro RX non conta (vedi {@link #Impronta}). Un quadro archiviato da una versione che non
     * scriveva l'impronta dei righi non c'è: non si può sapere.
     */
    public static List<Dichiarazioni.Famiglia> PdfNonAggiornati(int anno, Principale_MieDichiarazioni.Dati d) {
        List<Dichiarazioni.Famiglia> out = new ArrayList<>();
        for (Dichiarazioni.Famiglia fam : new Dichiarazioni.Famiglia[]{Dichiarazioni.Famiglia.RT, Dichiarazioni.Famiglia.RW}) {
            Dichiarazioni.Dichiarazione scelta = Principale_Versamenti.Scegli(d.elenco(), fam, anno);
            if (scelta == null || scelta.ImprontaRighi.isEmpty()) continue;
            String adesso;
            if (fam == Dichiarazioni.Famiglia.RT) {
                adesso = ImprontaRT(CalcolaRT(anno, d), MancaRT(anno, d), null);
            } else {
                Rw8 rw = CalcolaRw8(anno, d);
                adesso = ImprontaRW(rw, MancaRW(anno, d, rw), null);
            }
            //si guarda solo quella scelta, che è quella che la scheda apre: una nuova versione accanto non la rende aggiornata
            if (!SoloRighi(scelta.ImprontaRighi).equals(SoloRighi(adesso))) out.add(fam);
        }
        return out;
    }

    /** L'impronta senza la parte del quadro RX. */
    private static String SoloRighi(String impronta) {
        int t = impronta.indexOf('-');
        return t < 0 ? impronta : impronta.substring(0, t);
    }

    private static Principale_MieDichiarazioni.Riquadro Riquadro(int anno, Principale_MieDichiarazioni.Dati d) {
        for (Principale_MieDichiarazioni.Riquadro r : Principale_MieDichiarazioni.Esamina(d)) {
            if (r.anno() == anno) return r;
        }
        return null;
    }

    private static boolean Chiede(Principale_MieDichiarazioni.Riquadro r, Set<Principale_RiportiGuida.Tipo> tipi) {
        return r.domande().stream().anyMatch(q -> tipi.contains(q.tipo()));
    }

    /** @return il valore se è positivo, altrimenti {@code null}: una casella a zero sul modulo resta vuota */
    private static BigDecimal Positivo(BigDecimal b) {
        return b == null || b.signum() <= 0 ? null : b.setScale(0, RoundingMode.HALF_UP);
    }

    /**
     * I righi del quadro RT dell'anno.
     *
     * @param d i dati con la dichiarazione che si stampa al posto di quella che la scheda usa ({@link Principale_MieDichiarazioni#ConBozza})
     */
    public static Rt CalcolaRT(int anno, Principale_MieDichiarazioni.Dati d) {
        List<String> note = new ArrayList<>();
        if (!Principale_Versamenti.AnnoSupportato(anno)) {
            return Rt.Vuoto(anno, note);
        }
        Principale_MieDichiarazioni.Riquadro r = Riquadro(anno, d);
        if (r == null || Principale_Versamenti.Scegli(d.elenco(), Dichiarazioni.Famiglia.RT, anno) == null) return Rt.Vuoto(anno, note);
        Principale_Riporti.NomiRighi n = Principale_Riporti.Nomi(anno);
        boolean rtCompleto = r.attesa() == null && !Chiede(r, DOMANDE_RT);

        BigDecimal rt43 = null, rt88 = null, rt89 = null, rt45 = null, rt90 = null, c1 = null, c2 = null, c3 = null;
        boolean conCatena = false, conFinanziari = false;
        BigDecimal netto = Principale_Riporti.NettoArchiviato(d.elenco(), anno);
        BigDecimal criptoNelGruppo = Principale_Riporti.GruppoDelRisultatoCripto(anno) == Principale_Riporti.Gruppo.CRIPTO ? netto : null;
        if (!rtCompleto) {
            note.add("I righi " + n.rt43() + ", " + n.rt88() + ", " + n.rt89() + ", " + n.rt45() + " e " + n.rt90()
                    + " non sono compilati perché per il " + anno + (r.attesa() != null ? " va prima completata la dichiarazione del " + r.attesa()
                    : " mancano delle risposte") + " nella scheda Le mie dichiarazioni.");
        } else if (criptoNelGruppo != null) {
            BigDecimal eccedenza = d.EccedenzaRt45(anno);
            BigDecimal credito = d.Valore(VersamentiF24.CHIAVE_RT45, anno);
            //In un anno senza plusvalenze la catena dell'imposta non c'è, ma il credito dell'anno prima va comunque riportato
            boolean conPlusvalenza = criptoNelGruppo.signum() > 0;
            Principale_Riporti.Righi righi = Principale_Riporti.CalcolaRighiDelloAnno(anno, criptoNelGruppo, netto,
                    Principale_Riporti.CorrispettiviECostiArchiviati(d.elenco(), anno), d.minus(), d.utilizzi(), eccedenza).righi();
            if (righi.rt90() != null && (conPlusvalenza || (Positivo(credito) != null && anno > Principale_Riporti.PRIMO_ANNO_CRIPTO))) {
                conCatena = true;
                rt43 = Positivo(righi.rt43());
                rt88 = Positivo(righi.rt88());
                rt89 = Positivo(righi.rt89());
                rt45 = Positivo(righi.rt45());
                rt90 = Positivo(righi.rt90());
                //il 2023 non ha il rigo del credito che resta
                if (anno > Principale_Riporti.PRIMO_ANNO_CRIPTO) {
                    c1 = Positivo(credito);
                    if (Principale_Riporti.HaRt112Colonna2(anno)) c2 = Positivo(d.Valore(VersamentiF24.CHIAVE_RT112_COL2, anno));
                    c3 = Positivo(righi.creditoRt112());
                }
                if (!conPlusvalenza) {
                    note.add("Il " + anno + " non ha plusvalenze su cui usare il credito dell'anno prima: resta in RT112 colonna 3 e passa in RX21 colonna 2.");
                } else note.add("I righi " + n.rt43() + ", " + n.rt88() + ", " + n.rt89() + ", " + n.rt45() + " e " + n.rt90()
                        + " sono compilati con i riporti registrati e le risposte date nel programma. Le caselle a zero restano vuote.");
            }
        }

        BigDecimal r71 = null, r72 = null, r73 = null, r15 = null, r74 = null, f1 = null, f2 = null, f3 = null;
        BigDecimal derivati = Principale_Riporti.DerivatiArchiviati(d.elenco(), anno);
        boolean conDerivati = derivati != null && derivati.signum() != 0;
        if (!conDerivati && Principale_RedditiFinanziari.AnnoCalcolabile(anno) && Positivo(d.Valore(VersamentiF24.CHIAVE_RT111_COL1, anno)) != null) {
            //Senza redditi finanziari l'imposta non c'è, ma il credito dell'anno prima scritto dall'utente va comunque riportato
            BigDecimal k1 = d.Valore(VersamentiF24.CHIAVE_RT111_COL1, anno), k2 = d.Valore(VersamentiF24.CHIAVE_RT111_COL2, anno);
            f1 = Positivo(k1);
            if (k2 == null) {
                note.add("Rigo RT111: le colonne 2 e 3 non sono compilate perché nella scheda Riporti manca la colonna 2, la parte del credito già compensata con il modello F24 (zero se non c'è).");
            } else {
                conFinanziari = true;
                f2 = Positivo(k2);
                f3 = Positivo(k1.subtract(k2));
                note.add("Rigo RT111: il " + anno + " non ha redditi da derivati, quindi il credito dell'anno prima resta in colonna 3 e passa in RX20 colonna 2."
                        + " Se ci sono altri redditi finanziari i righi vanno rifatti a mano.");
            }
        }
        if (conDerivati && Principale_RedditiFinanziari.AnnoCalcolabile(anno)) {
            if (r.attesa() != null || Chiede(r, DOMANDE_FIN) || Chiede(r, DOMANDE_RT)) {
                note.add("I righi RT71-RT74, RT15 e RT111 dei redditi finanziari non sono compilati perché mancano delle risposte nella scheda Le mie dichiarazioni.");
            } else {
                BigDecimal k1 = d.Valore(VersamentiF24.CHIAVE_RT111_COL1, anno), k2 = d.Valore(VersamentiF24.CHIAVE_RT111_COL2, anno);
                BigDecimal nettoFin = Principale_Riporti.NettoFinanziario(anno, netto, derivati, null);
                Principale_Riporti.Proposta fin = Principale_Riporti.Proponi(Principale_Riporti.Gruppo.FINANZIARIO, anno, nettoFin, d.minus(), d.utilizzi());
                Principale_RedditiFinanziari.Catena catena = Principale_RedditiFinanziari.Calcola(anno, nettoFin,
                        Principale_RedditiFinanziari.MinusUsate(anno, fin, d.minus(), d.utilizzi()), k1, k2);
                if (catena.Calcolata()) {
                    conFinanziari = true;
                    r71 = Positivo(catena.rt71());
                    r72 = Positivo(catena.rt72());
                    r73 = Positivo(catena.rt73());
                    r15 = Positivo(catena.rt15());
                    r74 = Positivo(catena.rt74());
                    f1 = Positivo(k1);
                    f2 = Positivo(k2);
                    f3 = Positivo(catena.creditoRt111());
                    note.add("I righi RT71-RT74, RT15 e RT111 dei redditi finanziari sono compilati con il risultato dei derivati archiviato e le risposte date nel programma."
                            + " Gli altri redditi della stessa sezione, se ci sono, vanno sommati a mano.");
                }
            }
        }
        return new Rt(anno, rt43, rt88, rt89, rt45, rt90, c1, c2, c3, r71, r72, r73, r15, r74, f1, f2, f3, note, conCatena, conFinanziari);
    }

    /**
     * I due acconti del bollo di un anno (1728 e 1729) risultano tutti versati o non dovuti, oppure l'utente ha detto che quelli scritti in
     * Versamenti sono tutti ({@link VersamentiF24#CHIAVE_RW8_ACCONTI})? In quel caso non serve sapere quanti ne erano dovuti.
     *
     * @return {@code null} se sì, altrimenti il motivo per cui le colonne 4-6 di RW8 non si compilano
     */
    static String AccontiNonNoti(int anno, Principale_MieDichiarazioni.Dati d) {
        if (d.Valore(VersamentiF24.CHIAVE_RW8_ACCONTI, anno) != null) return null;
        Principale_Versamenti.Dati prima = Principale_Versamenti.LeggiDati(anno - 1, d.Valore(VersamentiF24.CHIAVE_RT90, anno - 1), d.elenco());
        if (prima.rw8Colonna1() == null) {
            return "Rigo RW8: le colonne 4, 5 e 6 non sono compilate perché manca il W/RW del " + (anno - 1)
                    + " archiviato, quindi il programma non sa quanti acconti del " + anno + " erano dovuti.";
        }
        for (Principale_Versamenti.Riga x : Principale_Versamenti.Calcola(prima, d.versamenti(), d.oggi())) {
            if (!x.voce().acconto) continue;
            Principale_Versamenti.Stato s = x.stato();
            if (s != Principale_Versamenti.Stato.VERSATO && s != Principale_Versamenti.Stato.NON_DOVUTO && s != Principale_Versamenti.Stato.IN_CREDITO) {
                return "Rigo RW8: le colonne 4, 5 e 6 non sono compilate perché nella scheda Versamenti gli acconti del " + anno
                        + " (codici 1728 e 1729) non risultano tutti scritti come versati.";
            }
        }
        return null;
    }

    /** Le colonne del rigo RW8 dell'anno. */
    public static Rw8 CalcolaRw8(int anno, Principale_MieDichiarazioni.Dati d) {
        BigDecimal[] c = new BigDecimal[7];
        List<String> note = new ArrayList<>();
        Principale_Versamenti.Dati dati = Principale_Versamenti.LeggiDati(anno, d.Valore(VersamentiF24.CHIAVE_RT90, anno), d.elenco());
        if (!Principale_Versamenti.AnnoSupportato(anno) || dati.rw8Colonna1() == null) return new Rw8(anno, c, note, 0);
        c[1] = dati.rw8Colonna1();
        if (anno <= Principale_Versamenti.ANNO_MINIMO) {
            //Nel modello del 2023 si compilano solo le colonne 1 e 5, che coincidono
            c[5] = Positivo(dati.rw8Colonna1());
            note.add("Rigo RW8: per il " + anno + " si compilano solo le colonne 1 e 5, e la colonna 5 è uguale alla colonna 1.");
            return new Rw8(anno, c, note, 6);
        }
        Principale_MieDichiarazioni.Riquadro r = Riquadro(anno, d);
        BigDecimal col2 = d.Valore(VersamentiF24.CHIAVE_RW8_COL2, anno), col3 = d.Valore(VersamentiF24.CHIAVE_RW8_COL3, anno);
        boolean chiede = r == null || Chiede(r, DOMANDE_CREDITO_RW);
        if (!chiede && col2 == null) {
            //Nessuna domanda e nessuna colonna 2 scritta: o l'anno prima non ha lasciato un credito, e la colonna 2 è zero, o il programma
            //non lo sa, perché dell'anno prima gli manca qualcosa. Lo decide il rigo RW8 di quell'anno
            Rw8 prima = CalcolaRw8(anno - 1, d);
            if (prima.completo() && prima.Colonna(6) == null) {
                col2 = BigDecimal.ZERO;
            } else {
                note.add("Rigo RW8: le colonne 2-6 non sono compilate perché i dati del " + (anno - 1) + " non bastano a dire se ha lasciato un credito del bollo."
                        + " Si compilano dopo aver scritto nella scheda Versamenti gli acconti versati per il " + (anno - 1)
                        + ", oppure la colonna 2 del " + anno + ", zero se non c'era un credito.");
                return new Rw8(anno, c, note, 1);
            }
        }
        if (chiede || col2 == null || (col2.signum() > 0 && col3 == null)) {
            note.add("Rigo RW8: le colonne 2-6 non sono compilate perché mancano le risposte sul credito del bollo dell'anno prima, nella scheda Le mie dichiarazioni.");
            return new Rw8(anno, c, note, 1);
        }
        BigDecimal k3 = col3 == null ? BigDecimal.ZERO : col3;
        c[2] = Positivo(col2);
        c[3] = Positivo(k3);
        String motivo = AccontiNonNoti(anno, d);
        if (motivo != null) {
            note.add(motivo);
            return new Rw8(anno, c, note, 3);
        }
        BigDecimal acconti = Principale_Versamenti.AccontiBollo(d.versamenti(), anno);
        c[4] = Positivo(acconti);
        BigDecimal risultato = Principale_Versamenti.Rw8Risultato(dati.ConColonneRw8(col2, k3), acconti);
        if (risultato.signum() > 0) c[5] = Positivo(risultato);
        else if (risultato.signum() < 0) c[6] = Positivo(risultato.negate());
        note.add("Rigo RW8: colonne 2 e 3 dalle risposte date nel programma, colonna 4 " + (acconti.signum() == 0 && d.Valore(VersamentiF24.CHIAVE_RW8_ACCONTI, anno) != null
                ? "vuota perché hai indicato di non aver versato acconti" : "dagli acconti scritti nella scheda Versamenti") + ", colonne 5 e 6 dalla formula delle istruzioni (colonna 1 meno colonna 2 più colonna 3 meno colonna 4).");
        return new Rw8(anno, c, note, 6);
    }

    /**
     * La colonna 3 di RX (eccedenza di versamento a saldo) si può dire zero? Solo se il saldo non risulta versato in più: un versamento
     * in più nella scheda Versamenti può essere una vera eccedenza oppure la maggiorazione dello 0,40% non separata o un ravvedimento
     * scritto in una sola riga, che non lo sono.
     *
     * @return {@code true} se la colonna 3 è certamente zero
     */
    private static boolean SenzaEccedenza(Principale_Versamenti.Voce voce, Principale_Versamenti.Dati dati, Principale_MieDichiarazioni.Dati d) {
        for (Principale_Versamenti.Riga x : Principale_Versamenti.Calcola(dati, d.versamenti(), d.oggi())) {
            if (x.voce() == voce) return x.stato() != Principale_Versamenti.Stato.IN_CREDITO;
        }
        return true;
    }

    /**
     * Una riga di RX: colonna 1 il debito, 2 il credito, 4 il rimborso chiesto, 5 quello che resta. La colonna 3 non si compila mai da
     * sola (vedi {@link #SenzaEccedenza}).
     *
     * @param soloTre il modello del 2023, dove RX21 e RX27 hanno solo le colonne 1, 3 e 4
     */
    private static BigDecimal[] RigaRx(BigDecimal debito, BigDecimal credito, BigDecimal rimborso, boolean senzaEccedenza, boolean soloTre) {
        BigDecimal[] x = new BigDecimal[6];
        x[1] = Positivo(debito);
        if (soloTre) {
            x[4] = Positivo(rimborso);
            return x;
        }
        x[2] = Positivo(credito);
        x[4] = Positivo(rimborso);
        BigDecimal disponibile = credito == null ? BigDecimal.ZERO : credito;
        if (rimborso != null && senzaEccedenza && disponibile.signum() > 0) x[5] = Positivo(disponibile.subtract(rimborso).max(BigDecimal.ZERO));
        return x;
    }

    /**
     * I righi RX20 e RX21 (dal quadro RT) e RX27 (dal quadro RW) dell'anno.
     *
     * @param rt i righi del quadro RT dello stesso anno, {@code null} se non si stampano
     * @param rw8 il rigo RW8 dello stesso anno, {@code null} se non si stampa
     */
    public static Rx CalcolaRx(int anno, Principale_MieDichiarazioni.Dati d, Rt rt, Rw8 rw8) {
        List<String> note = new ArrayList<>();
        boolean soloTre = anno <= Principale_Riporti.PRIMO_ANNO_CRIPTO;
        BigDecimal[] rx20 = new BigDecimal[6], rx21 = new BigDecimal[6], rx27 = new BigDecimal[6];
        Principale_Versamenti.Dati dati = Principale_Versamenti.LeggiDati(anno, d.Valore(VersamentiF24.CHIAVE_RT90, anno), d.elenco())
                .ConColonneRw8(d.Valore(VersamentiF24.CHIAVE_RW8_COL2, anno), d.Valore(VersamentiF24.CHIAVE_RW8_COL3, anno))
                .ConRt74(d.Valore(VersamentiF24.CHIAVE_RT74, anno));
        if (rt != null && (rt.rt90() != null || rt.rt112c3() != null)) {
            rx21 = RigaRx(rt.rt90(), rt.rt112c3(), d.Valore(VersamentiF24.CHIAVE_RX21_COL4, anno),
                    SenzaEccedenza(Principale_Versamenti.Voce.SALDO_RT, dati, d), soloTre);
        }
        if (rt != null && (rt.rt74() != null || rt.rt111c3() != null)) {
            //per RX20 il programma non chiede il rimborso: le colonne 4 e 5 restano da scrivere
            rx20 = RigaRx(rt.rt74(), rt.rt111c3(), null, false, false);
        }
        if (rw8 != null && rw8.Colonna(1) != null) {
            rx27 = RigaRx(rw8.Colonna(5), rw8.Colonna(6), d.Valore(VersamentiF24.CHIAVE_RX27_COL4, anno),
                    SenzaEccedenza(Principale_Versamenti.Voce.SALDO_RW, dati, d), soloTre);
        }
        note.add("Quadro RX: colonna 1 e 2 dai righi del quadro, colonna 4 dal rimborso scritto nel programma, colonna 5 il credito meno il rimborso."
                + " La colonna 3 (eccedenza di versamento a saldo) il programma non la compila: un versamento in più del dovuto va riscontrato, perché la maggiorazione dello 0,40%, la sanzione e gli interessi non sono eccedenze.");
        if (soloTre) note.add("Nel modello dell'anno d'imposta " + anno + " i righi RX21 e RX27 hanno solo le colonne 1, 3 e 4.");
        return new Rx(anno, rx20, rx21, rx27, note);
    }
}
