package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Quello che la scheda <i>Versamenti</i> mostra ({@link GUI_Versamenti_Pannello}, 22/12/2026): le sezioni degli anni con il loro stato, la
 * riga di riassunto, i totali e le prossime scadenze. <b>Nessuna regola fiscale</b>: i righi, le scadenze, la maggiorazione e i residui
 * sono quelli di {@link Principale_Versamenti}, qui si raccolgono e si dicono in parole semplici.
 *
 * <p>Nello stile delle estrazioni recenti: metodi {@code static}, nessun campo Swing, nessun riferimento a {@link Principale}.
 */
public final class Principale_VersamentiVista {

    private Principale_VersamentiVista() {
    }

    /** Come sta un anno. */
    public enum Stato {
        SCADUTO("Oltre la scadenza"),
        DA_VERSARE("Da versare"),
        MANCA_UN_DATO("Manca un dato"),
        TUTTO_VERSATO("Tutto versato"),
        NIENTE("Niente da versare"),
        MANCA_DICHIARAZIONE("Manca la dichiarazione");

        public final String testo;

        Stato(String testo) {
            this.testo = testo;
        }
    }

    /**
     * La sezione di un anno d'imposta.
     *
     * @param versamenti i versamenti scritti dall'utente che contano nelle righe di questo anno
     * @param proposta   la proposta per RW8 colonna 2, {@code null} per il primo anno del bollo, che non ha un anno prima
     * @param creditoPrima il credito del bollo dell'anno prima da cui nasce la proposta, {@code null} se non si conosce
     */
    public record Anno(int anno, Principale_Versamenti.Dati dati, List<Principale_Versamenti.Riga> righe, List<Principale_Versamenti.Versamento> versamenti,
            Principale_Versamenti.PropostaColonna2 proposta, BigDecimal creditoPrima, Stato stato) {

        /** @return quanto è dovuto in tutto, senza le righe che non si possono ancora calcolare */
        public BigDecimal Dovuto() {
            return righe.stream().map(Principale_Versamenti.Riga::dovuto).filter(x -> x != null).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        /** @return quanto è stato versato, senza la maggiorazione dello 0,40% */
        public BigDecimal Versato() {
            return righe.stream().map(Principale_Versamenti.Riga::versato).filter(x -> x != null).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        /** @return quanto resta da versare: un versamento in più su una riga non riduce le altre */
        public BigDecimal Resta() {
            return righe.stream().filter(Principale_VersamentiVista::SiVersa).map(Principale_Versamenti.Riga::residuo).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    /**
     * Una scadenza da mostrare in cima, con tutto quello che un anno versa entro lo stesso giorno.
     *
     * @param anno    l'anno d'imposta della dichiarazione
     * @param entro   l'ultimo giorno utile, {@code null} per i righi oltre la scadenza
     * @param giorni  quanti giorni mancano, negativo se la scadenza è passata
     * @param cosa    che cosa si versa, in parole semplici
     * @param importo quanto si versa, con la maggiorazione dello 0,40% se serve, senza sanzione e interessi
     * @param nota    una riga che spiega l'importo o che cosa si può fare
     */
    public record Scadenza(int anno, LocalDate entro, long giorni, String cosa, BigDecimal importo, String nota) {

        public boolean Passata() {
            return entro == null;
        }
    }

    /** @return {@code true} se per quella riga c'è ancora qualcosa da versare con il modello F24 */
    static boolean SiVersa(Principale_Versamenti.Riga r) {
        return r.residuo() != null && (r.stato() == Principale_Versamenti.Stato.DA_VERSARE || r.stato() == Principale_Versamenti.Stato.IN_PROROGA
                || r.stato() == Principale_Versamenti.Stato.SCADUTO);
    }

    /**
     * Legge la sezione di un anno.
     *
     * @param d gli stessi dati della scheda <i>Le mie dichiarazioni</i>
     */
    public static Anno Leggi(int anno, Principale_MieDichiarazioni.Dati d) {
        Principale_Versamenti.Dati dati = DatiDi(anno, d);
        List<Principale_Versamenti.Riga> righe = Principale_Versamenti.Calcola(dati, d.versamenti(), d.oggi());
        List<Principale_Versamenti.Versamento> suoi = new ArrayList<>();
        for (Principale_Versamenti.Versamento v : d.versamenti()) {
            if (righe.stream().anyMatch(r -> r.voce().codice.equals(v.codice()) && r.annoRiferimento() == v.annoRiferimento())) suoi.add(v);
        }
        suoi.sort(Comparator.comparing(Principale_Versamenti.Versamento::data, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparingInt(Principale_Versamenti.Versamento::id));
        Principale_Versamenti.PropostaColonna2 proposta = null;
        BigDecimal credito = null;
        if (anno > Principale_Versamenti.ANNO_MINIMO) {
            Principale_Versamenti.Dati prima = DatiDi(anno - 1, d);
            credito = Principale_Versamenti.CreditoRw8(prima, d.versamenti());
            proposta = Principale_Versamenti.ProponiColonna2(prima, d.versamenti(), d.Valore(VersamentiF24.CHIAVE_RX27_COL4, anno - 1));
        }
        return new Anno(anno, dati, righe, suoi, proposta, credito, StatoDi(dati, righe));
    }

    /** @return gli anni della scheda, dal più recente */
    public static List<Anno> Leggi(Principale_MieDichiarazioni.Dati d) {
        List<Anno> out = new ArrayList<>();
        for (int a = Principale_Versamenti.ANNO_MASSIMO; a >= Principale_Versamenti.ANNO_MINIMO; a--) out.add(Leggi(a, d));
        return out;
    }

    /**
     * @return i versamenti che non corrispondono a nessuna riga degli anni dati, dal più vecchio: per esempio quelli con l'anno di riferimento
     *         sbagliato, che senza questo elenco non si vedrebbero da nessuna parte e non si potrebbero correggere
     */
    public static List<Principale_Versamenti.Versamento> SenzaRiga(List<Anno> anni, List<Principale_Versamenti.Versamento> versamenti) {
        return versamenti.stream().filter(v -> anni.stream().noneMatch(a -> a.versamenti().contains(v)))
                .sorted(Comparator.comparing(Principale_Versamenti.Versamento::data, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparingInt(Principale_Versamenti.Versamento::id)).toList();
    }

    private static Principale_Versamenti.Dati DatiDi(int anno, Principale_MieDichiarazioni.Dati d) {
        return Principale_Versamenti.LeggiDati(anno, d.Valore(VersamentiF24.CHIAVE_RT90, anno), d.elenco())
                .ConColonneRw8(d.Valore(VersamentiF24.CHIAVE_RW8_COL2, anno), d.Valore(VersamentiF24.CHIAVE_RW8_COL3, anno))
                .ConRt74(d.Valore(VersamentiF24.CHIAVE_RT74, anno));
    }

    private static Stato StatoDi(Principale_Versamenti.Dati dati, List<Principale_Versamenti.Riga> righe) {
        if (righe.stream().anyMatch(r -> r.stato() == Principale_Versamenti.Stato.SCADUTO)) return Stato.SCADUTO;
        if (righe.stream().anyMatch(Principale_VersamentiVista::SiVersa)) return Stato.DA_VERSARE;
        boolean versato = righe.stream().anyMatch(r -> r.versato() != null && r.versato().signum() > 0);
        if (dati.rw8Colonna1() == null && dati.plusvalenzaRT() == null && dati.rt90() == null && !versato) return Stato.MANCA_DICHIARAZIONE;
        if (righe.stream().anyMatch(r -> r.dovuto() == null)) return Stato.MANCA_UN_DATO;
        return versato ? Stato.TUTTO_VERSATO : Stato.NIENTE;
    }

    /** @return il nome breve dell'imposta di una riga, per esempio «saldo del bollo»; l'acconto di novembre può essere l'unico */
    static String Nome(Principale_Versamenti.Riga r, List<Principale_Versamenti.Riga> righe) {
        return switch (r.voce()) {
            case SALDO_RT -> "imposta sulle plusvalenze";
            case SALDO_FIN -> "imposta sui redditi finanziari";
            case SALDO_RW -> "saldo del bollo";
            case PRIMO_ACCONTO -> "primo acconto del bollo";
            case SECONDO_ACCONTO -> {
                boolean due = righe.stream().anyMatch(x -> x.voce() == Principale_Versamenti.Voce.PRIMO_ACCONTO && x.dovuto() != null && x.dovuto().signum() > 0);
                yield due ? "secondo acconto del bollo" : "acconto unico del bollo";
            }
        };
    }

    /** @return la prima lettera maiuscola */
    static String Maiuscola(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** @return lo stato di una riga in poche parole, per la pillola */
    static String StatoBreve(Principale_Versamenti.Stato s) {
        return switch (s) {
            case IN_PROROGA -> "Con lo 0,40%";
            case SCADUTO -> "Oltre la scadenza";
            default -> s.testo;
        };
    }

    /** La riga di riassunto di un anno, in parole semplici. */
    public static String Riassunto(Anno a) {
        if (a.stato() == Stato.MANCA_DICHIARAZIONE) {
            return "Non c'è una dichiarazione per questo anno: si prepara dalla scheda Le mie dichiarazioni. L'imposta e i versamenti si possono scrivere a mano.";
        }
        List<String> pagati = new ArrayList<>(), restano = new ArrayList<>(), scaduti = new ArrayList<>(), mancano = new ArrayList<>(), inPiu = new ArrayList<>();
        for (Principale_Versamenti.Riga r : a.righe()) {
            String nome = Nome(r, a.righe());
            switch (r.stato()) {
                case VERSATO -> pagati.add(nome);
                case IN_CREDITO -> inPiu.add(nome);
                case DA_VERSARE, IN_PROROGA -> restano.add(nome);
                case SCADUTO -> scaduti.add(nome);
                case DA_DEFINIRE -> {
                    if (r.dovuto() == null) mancano.add(nome);
                }
                default -> {
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        Frase(sb, "Versati: ", pagati);
        Frase(sb, "Versati in più: ", inPiu);
        Frase(sb, "Oltre la scadenza: ", scaduti);
        Frase(sb, "Da versare: ", restano);
        Frase(sb, "Da definire: ", mancano);
        return sb.length() == 0 ? "Per questo anno non risulta niente da versare." : sb.toString();
    }

    private static void Frase(StringBuilder sb, String inizio, List<String> nomi) {
        if (nomi.isEmpty()) return;
        if (sb.length() > 0) sb.append(' ');
        sb.append(inizio).append(String.join(", ", nomi)).append('.');
    }

    /**
     * Le scadenze da mostrare in cima: prima quelle passate, una voce per anno, poi le prossime in ordine di data, una voce per giorno.
     *
     * @param anni le sezioni della scheda
     */
    public static List<Scadenza> Scadenze(List<Anno> anni, LocalDate oggi) {
        List<Scadenza> passate = new ArrayList<>(), prossime = new ArrayList<>();
        for (Anno a : anni) {
            List<Principale_Versamenti.Riga> scadute = new ArrayList<>();
            java.util.TreeMap<LocalDate, List<Principale_Versamenti.Riga>> perGiorno = new java.util.TreeMap<>();
            for (Principale_Versamenti.Riga r : a.righe()) {
                if (!SiVersa(r)) continue;
                if (r.stato() == Principale_Versamenti.Stato.SCADUTO) scadute.add(r);
                else perGiorno.computeIfAbsent(Entro(r), k -> new ArrayList<>()).add(r);
            }
            if (!scadute.isEmpty()) {
                LocalDate prima = scadute.stream().map(Principale_Versamenti.Riga::decorrenza).min(Comparator.naturalOrder()).get();
                passate.add(new Scadenza(a.anno(), null, -ChronoUnit.DAYS.between(prima, oggi), Cosa(scadute, a.righe()), Residui(scadute),
                        "Se l'hai già versato scrivilo con Ho pagato, altrimenti Prepara l'F24 calcola il ravvedimento."));
            }
            for (var e : perGiorno.entrySet()) {
                List<Principale_Versamenti.Riga> righe = e.getValue();
                BigDecimal residui = Residui(righe);
                BigDecimal importo = righe.stream().map(r -> r.stato() == Principale_Versamenti.Stato.IN_PROROGA ? Principale_Versamenti.Maggiorata(r.residuo())
                        : r.residuo()).reduce(BigDecimal.ZERO, BigDecimal::add);
                Principale_Versamenti.Riga r = righe.get(0);
                String nota = r.stato() == Principale_Versamenti.Stato.IN_PROROGA
                        ? Euro(residui) + " € più " + Euro(importo.subtract(residui)) + " € di maggiorazione, perché il " + r.scadenza().format(GUI_VersamentoF24.FORMATO_DATA) + " è passato."
                        : r.scadenzaLunga() == null ? "Per questo versamento non c'è il termine più lungo con la maggiorazione."
                                : "Oppure entro il " + r.scadenzaLunga().format(GUI_VersamentoF24.FORMATO_DATA) + ", con lo 0,40% in più.";
                prossime.add(new Scadenza(a.anno(), e.getKey(), ChronoUnit.DAYS.between(oggi, e.getKey()), Cosa(righe, a.righe()), importo, nota));
            }
        }
        passate.sort(Comparator.comparingInt(Scadenza::anno).reversed());
        prossime.sort(Comparator.comparing(Scadenza::entro).thenComparing(Scadenza::anno));
        List<Scadenza> out = new ArrayList<>(passate);
        out.addAll(prossime);
        return out;
    }

    /** @return l'ultimo giorno utile di una riga: il termine più lungo quando la scadenza ordinaria è passata e quello no */
    static LocalDate Entro(Principale_Versamenti.Riga r) {
        return r.stato() == Principale_Versamenti.Stato.IN_PROROGA ? r.scadenzaLunga() : r.scadenza();
    }

    private static BigDecimal Residui(List<Principale_Versamenti.Riga> righe) {
        return righe.stream().map(Principale_Versamenti.Riga::residuo).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String Cosa(List<Principale_Versamenti.Riga> righe, List<Principale_Versamenti.Riga> dellAnno) {
        return Maiuscola(String.join(", ", righe.stream().map(r -> Nome(r, dellAnno) + " " + r.annoRiferimento()).toList()));
    }

    /**
     * Il giorno da proporre a chi preme <i>Ho pagato</i>: oggi, oppure la scadenza ordinaria quando è già passato anche il termine più
     * lungo, perché di solito è un versamento fatto a suo tempo e non ancora scritto.
     */
    public static LocalDate DataProposta(Principale_Versamenti.Riga r, LocalDate oggi) {
        return r.stato() == Principale_Versamenti.Stato.SCADUTO && !r.termineLungo() ? r.scadenza() : oggi;
    }

    /**
     * Quanto si versa per chiudere una riga in un giorno: il residuo, con lo 0,40% in più se il giorno cade fra la scadenza e il termine
     * più lungo, o dopo quando il ritardo parte da quel termine. È la stessa regola con cui
     * {@link Principale_Versamenti#MaggiorazioneProposta} ricava la maggiorazione, quindi le due proposte tornano fra loro.
     */
    public static BigDecimal ImportoProposto(Principale_Versamenti.Riga r, LocalDate data) {
        if (r.scadenzaLunga() == null || !data.isAfter(r.scadenza())) return r.residuo();
        return !data.isAfter(r.scadenzaLunga()) || r.termineLungo() ? Principale_Versamenti.Maggiorata(r.residuo()) : r.residuo();
    }

    private static String Euro(BigDecimal b) {
        return Principale_MieDichiarazioni.Due(b.setScale(2, RoundingMode.HALF_UP));
    }
}
