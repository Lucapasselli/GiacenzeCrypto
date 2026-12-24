package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Scheda «Versamenti» di Dichiarazioni: che cosa va versato con il modello F24 per le imposte sulle cripto-attività di un anno
 * d'imposta, quanto è già stato versato e quanto resta. <b>Informativa</b>: niente motore, niente {@code Epoca()}, niente
 * dichiarazioni archiviate (nessun totale nuovo nel manifest, perché ogni definitiva già archiviata risulterebbe diversa).
 *
 * <p>Parte dai valori già archiviati ({@link Dichiarazioni}) e non rifà nessun calcolo fiscale: l'imposta del bollo è il totale
 * IC del W/RW ({@link Principale_Dichiarazioni#TOT_RW_IC}, somma dei righi arrotondati all'unità, la stessa del PDF), mentre
 * l'imposta sostitutiva sulle plusvalenze (rigo RT90) la scrive l'utente copiandola dalla dichiarazione presentata, perché
 * dipende da minusvalenze e eccedenze degli anni prima (RT43, RT44, RT45) che il programma non tiene. Una stima sul P&amp;L
 * archiviato si mostra solo per il 2025, dove l'aliquota è unica e senza soglia, e dice cosa non comprende.
 *
 * <p>Regole verificate sulle fonti ufficiali in {@code Normativa/} (decisioni del 17/12/2026):
 * <ul>
 * <li>codici tributo: 1715 saldo RT90, 1727 saldo bollo, 1728 e 1729 acconti del bollo (Risoluzioni 36/E del 2023 e 10/E del 2024), 1100
 * saldo RT74 dei redditi finanziari (istruzioni Redditi PF 2026, quadro RT);</li>
 * <li>RT90 va in RX21 e RW8 colonna 5 in RX27 (istruzioni Redditi PF 2026, fascicolo 1);</li>
 * <li>bollo: non si versa se la colonna 5 di RW8 non supera 12 euro (istruzioni, fascicolo 2). Per l'imposta sostitutiva di RT90
 * le istruzioni non danno questa soglia: vale solo il minimo di 1,03 euro per ogni rigo F24;</li>
 * <li>acconto del bollo: 100% di RW8 colonna 1 (già netta del credito estero) dell'anno prima, non dovuto sotto 52 euro, in una
 * sola rata (codice 1729, entro il 30 novembre) sotto 257,52 euro, altrimenti 40% (1728, entro il 30 giugno) e il resto (1729).
 * Le soglie sono quelle dell'Irpef, richiamate dalla Circolare 30/E del 2023. La base resta da riscontrare su una fonte
 * ufficiale: la dicono le istruzioni per l'IVAFE e due fonti professionali per il bollo cripto;</li>
 * <li>campo rateazione: {@code 0101} per 1727 e 1728 in un'unica soluzione, vuoto per 1729 (scheda ufficiale dell'Agenzia),
 * vuoto per 1715 (nessuna fonte lo dice);</li>
 * <li>gli importi in dichiarazione sono in unità di euro, il 40% e il 60% dell'acconto si calcolano al centesimo;</li>
 * <li>i termini che cadono di sabato o domenica slittano al lunedì (30 giugno e 30 novembre non sono mai festivi).</li>
 * </ul>
 *
 * <p>Non è coperto, e la scheda lo dice: eccedenze e compensazioni, metodo previsionale, rateazione, 730 con sostituto
 * d'imposta, IVAFE dei conti in valuta e dei righi codice 9, anni diversi da quelli verificati.
 *
 * <p>Nello stile delle estrazioni recenti: metodi {@code static}, nessun campo Swing, nessun riferimento a {@link Principale}.
 */
public final class Principale_Versamenti {

    private Principale_Versamenti() {
    }

    /** Primo e ultimo anno d'imposta con le regole verificate (RT dal 2023, bollo dal 2023, acconti del bollo dal 2024). */
    public static final int ANNO_MINIMO = 2023, ANNO_MASSIMO = 2025;
    /** Importo minimo di un rigo del modello F24. */
    static final BigDecimal MINIMO_RIGO = new BigDecimal("1.03");
    /** Il bollo non si versa se la colonna 5 di RW8 non supera questa cifra. */
    static final BigDecimal SOGLIA_BOLLO = new BigDecimal("12");
    /** L'acconto non è dovuto sotto questa cifra (51,65 con gli importi in unità di euro). */
    static final BigDecimal SOGLIA_ACCONTO = new BigDecimal("52");
    /** Sotto questa cifra l'acconto è in una sola rata. */
    static final BigDecimal SOGLIA_DUE_RATE = new BigDecimal("257.52");
    /** L'unica aliquota dell'imposta sostitutiva con una stima verificata (anno d'imposta 2025). */
    static final BigDecimal ALIQUOTA_RT_2025 = new BigDecimal("0.26");

    /** Le righe del modello F24 che la scheda prepara. */
    public enum Voce {
        SALDO_RT("Saldo imposta sostitutiva sulle plusvalenze", "1715", "", "RT90 / RX21", false, 6, 30, true),
        SALDO_FIN("Saldo imposta sostitutiva sui redditi finanziari", "1100", "0101", "RT74 / RX20", false, 6, 30, true),
        SALDO_RW("Saldo imposta sulle cripto-attività (bollo)", "1727", "0101", "RW8 col. 5 / RX27", false, 6, 30, true),
        PRIMO_ACCONTO("Primo acconto del bollo", "1728", "0101", "RW8 col. 1 dell'anno prima", true, 6, 30, true),
        SECONDO_ACCONTO("Secondo o unico acconto del bollo", "1729", "", "RW8 col. 1 dell'anno prima", true, 11, 30, false);

        public final String nome, codice, rateazione, rigo;
        public final boolean acconto;
        /**
         * {@code true} se si può versare entro il trentesimo giorno dopo la scadenza maggiorando la somma dello 0,40% (art. 17,
         * comma 2, del DPR 435/2001): il saldo e il primo acconto, non il secondo acconto di novembre.
         */
        public final boolean proroga;
        final int meseScadenza, giornoScadenza;

        Voce(String nome, String codice, String rateazione, String rigo, boolean acconto, int mese, int giorno, boolean proroga) {
            this.proroga = proroga;
            this.nome = nome;
            this.codice = codice;
            this.rateazione = rateazione;
            this.rigo = rigo;
            this.acconto = acconto;
            this.meseScadenza = mese;
            this.giornoScadenza = giorno;
        }

        /** @return l'anno d'imposta a cui si riferisce il versamento nel modello F24, dato l'anno della dichiarazione */
        public int annoRiferimento(int anno) {
            return acconto ? anno + 1 : anno;
        }

        /** @return la scadenza ordinaria: i saldi e gli acconti dell'anno dopo cadono nell'anno dopo la dichiarazione */
        public LocalDate scadenza(int anno) {
            return Scadenza(anno + 1, meseScadenza, giornoScadenza);
        }

        /**
         * @return l'ultimo giorno per versare con la maggiorazione dello 0,40%, cioè il trentesimo giorno dopo la scadenza ordinaria
         *         (spostato al lunedì se è un sabato o una domenica), {@code null} se questo rigo non ha la proroga
         */
        public LocalDate scadenzaLunga(int anno) {
            if (!proroga) return null;
            LocalDate d = scadenza(anno).plusDays(30);
            while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) d = d.plusDays(1);
            return d;
        }
    }

    /** Come sta una riga. */
    public enum Stato {
        DA_VERSARE("Da versare"),
        IN_PROROGA("Da versare con la maggiorazione dello 0,40%"),
        VERSATO("Versato"),
        NON_DOVUTO("Non dovuto"),
        SCADUTO("Residuo oltre la scadenza"),
        IN_CREDITO("Versato in più"),
        DA_DEFINIRE("Da definire");

        public final String testo;

        Stato(String testo) {
            this.testo = testo;
        }
    }

    /**
     * Un versamento fatto con il modello F24, scritto dall'utente. {@code documento} è l'id della quietanza, 0 se non c'è.
     *
     * @param importo       l'importo del rigo dell'F24, tutto quello che si è versato con quel codice
     * @param maggiorazione quanto di {@code importo} è la maggiorazione dello 0,40%, che si versa nello stesso rigo del tributo ma non è
     *                      tributo: {@code null} se non è stata indicata, e vale zero. La sanzione e gli interessi del ravvedimento
     *                      hanno righi propri (8945 e 1945) e qui non entrano
     */
    public record Versamento(int id, String codice, int annoRiferimento, LocalDate data, BigDecimal importo, String nota,
            int documento, BigDecimal maggiorazione) {

        /** Un versamento senza maggiorazione. */
        public Versamento(int id, String codice, int annoRiferimento, LocalDate data, BigDecimal importo, String nota, int documento) {
            this(id, codice, annoRiferimento, data, importo, nota, documento, null);
        }

        /** @return la parte che estingue il tributo, cioè l'importo meno la maggiorazione: è quella che conta per il residuo e per RW8 */
        public BigDecimal tributo() {
            return importo == null || maggiorazione == null ? importo : importo.subtract(maggiorazione);
        }
    }

    /**
     * Quello che serve della dichiarazione. {@code null} dove il dato non c'è: {@code rw8Colonna1} senza un W/RW archiviato,
     * {@code rt90} se l'utente non l'ha scritto, {@code plusvalenzaRT} senza un T/RT archiviato.
     */
    public record Dati(int anno, BigDecimal rw8Colonna1, BigDecimal rt90, BigDecimal plusvalenzaRT, String fonteRW,
            String fonteRT, BigDecimal rw8Colonna2, BigDecimal rw8Colonna3, BigDecimal rt74) {

        /** I dati senza le colonne 2 e 3 di RW8, scritte dall'utente: valgono zero. */
        public Dati(int anno, BigDecimal rw8Colonna1, BigDecimal rt90, BigDecimal plusvalenzaRT, String fonteRW, String fonteRT) {
            this(anno, rw8Colonna1, rt90, plusvalenzaRT, fonteRW, fonteRT, null, null, null);
        }

        /** I dati senza l'RT74 dei redditi finanziari. */
        public Dati(int anno, BigDecimal rw8Colonna1, BigDecimal rt90, BigDecimal plusvalenzaRT, String fonteRW, String fonteRT,
                BigDecimal rw8Colonna2, BigDecimal rw8Colonna3) {
            this(anno, rw8Colonna1, rt90, plusvalenzaRT, fonteRW, fonteRT, rw8Colonna2, rw8Colonna3, null);
        }

        /** @return gli stessi dati con le colonne 2 e 3 di RW8 scritte dall'utente, {@code null} dove non le ha scritte */
        public Dati ConColonneRw8(BigDecimal colonna2, BigDecimal colonna3) {
            return new Dati(anno, rw8Colonna1, rt90, plusvalenzaRT, fonteRW, fonteRT, colonna2, colonna3, rt74);
        }

        /** @return gli stessi dati con l'RT74 dei redditi finanziari scritto dall'utente, {@code null} dove non l'ha scritto */
        public Dati ConRt74(BigDecimal valore) {
            return new Dati(anno, rw8Colonna1, rt90, plusvalenzaRT, fonteRW, fonteRT, rw8Colonna2, rw8Colonna3, valore);
        }
    }

    /** L'inizio della nota della riga dei redditi finanziari quando l'RT74 non è scritto: la riga non entra fra le escluse dell'F24. */
    static final String NOTA_RT74_ASSENTE = "RT74 non scritto: conta zero.";

    /** Il valore di una colonna di RW8 che l'utente non ha scritto: conta zero. */
    private static BigDecimal ODiZero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    /**
     * RW8 colonna 5 prima di decidere se è debito o credito: colonna 1 meno colonna 2 più colonna 3 meno colonna 4 (istruzioni Redditi
     * PF 2026, fascicolo 2, rigo RW8). Positivo è debito (colonna 5), negativo è credito (colonna 6).
     *
     * @param accontiVersati la colonna 4, già in unità di euro
     * @return {@code null} senza la colonna 1, cioè senza un W/RW archiviato
     */
    static BigDecimal Rw8Risultato(Dati d, BigDecimal accontiVersati) {
        if (d.rw8Colonna1() == null) return null;
        return d.rw8Colonna1().subtract(ODiZero(d.rw8Colonna2())).add(ODiZero(d.rw8Colonna3())).subtract(accontiVersati);
    }

    /** @return gli acconti del bollo di un anno d'imposta (codici 1728 e 1729), in unità di euro come RW8 colonna 4 */
    static BigDecimal AccontiBollo(List<Versamento> pagamenti, int anno) {
        return Versato(pagamenti, Voce.PRIMO_ACCONTO.codice, anno).add(Versato(pagamenti, Voce.SECONDO_ACCONTO.codice, anno))
                .setScale(0, RoundingMode.HALF_UP);
    }

    /**
     * Il credito del bollo di un anno, RW8 colonna 6.
     *
     * @return l'importo (zero se il risultato non è un credito), {@code null} se manca il W/RW archiviato di quell'anno
     */
    public static BigDecimal CreditoRw8(Dati d, List<Versamento> pagamenti) {
        BigDecimal r = Rw8Risultato(d, AccontiBollo(pagamenti, d.anno()));
        return r == null ? null : r.signum() < 0 ? r.negate() : BigDecimal.ZERO;
    }

    /**
     * Cosa propone la scheda per RW8 colonna 2 dell'anno dopo: il credito di quest'anno.
     *
     * @param daConfermare {@code true} se il W/RW dell'anno prima non è una dichiarazione definitiva
     */
    public record PropostaColonna2(BigDecimal importo, boolean daConfermare, String nota) {
    }

    /** La proposta per RW8 colonna 2 senza la parte chiesta a rimborso: vedi {@link #ProponiColonna2(Dati, List, BigDecimal)}. */
    public static PropostaColonna2 ProponiColonna2(Dati precedente, List<Versamento> pagamenti) {
        return ProponiColonna2(precedente, pagamenti, null);
    }

    /**
     * La proposta per RW8 colonna 2 di un anno, ricavata dal credito del bollo dell'anno prima meno la parte che l'utente ha chiesto a
     * rimborso nel rigo RX27 colonna 4 (un credito rimborsato non si riporta: le istruzioni di RW8 colonna 2 dicono solo «il credito che
     * risulta dalla dichiarazione precedente» e non nominano la colonna 5, ma quelle dell'RT112 sì). La scheda non sa quanto del credito è
     * stato compensato con il modello F24: lo dice la colonna 3 che scrive l'utente, e qui non si toglie.
     *
     * @param precedente i dati dell'anno prima, con le sue colonne 2 e 3 se l'utente le ha scritte
     * @param rimborsoPrecedente l'RX27 colonna 4 dell'anno prima, {@code null} se non è stato detto
     */
    public static PropostaColonna2 ProponiColonna2(Dati precedente, List<Versamento> pagamenti, BigDecimal rimborsoPrecedente) {
        BigDecimal credito = CreditoRw8(precedente, pagamenti);
        if (credito == null) {
            return new PropostaColonna2(null, false, "Manca il W/RW archiviato del " + precedente.anno() + ": la colonna 2 va scritta a mano.");
        }
        boolean bozza = precedente.fonteRW() == null || !precedente.fonteRW().startsWith("definitiva");
        BigDecimal importo = rimborsoPrecedente == null ? credito : credito.subtract(rimborsoPrecedente).max(BigDecimal.ZERO);
        String nota = "Il W/RW " + precedente.anno() + " (" + FunzioniDate.DataItaliana(precedente.fonteRW()) + ") chiude con un credito di " + credito.toPlainString()
                + " euro in RW8 colonna 6, in RX27 colonna 2."
                + (rimborsoPrecedente == null
                        ? " Il programma non sa se ne hai chiesto una parte a rimborso (RX27 colonna 4) né quanto ne hai compensato con il modello F24."
                        : " Di quel credito " + rimborsoPrecedente.toPlainString() + " euro sono stati chiesti a rimborso in RX27 colonna 4 e non si riportano."
                        + " La parte compensata con il modello F24 è quella della colonna 3 e qui non si toglie.")
                + (bozza ? " Quella non è una dichiarazione definitiva." : "");
        return new PropostaColonna2(importo, bozza, nota);
    }

    /**
     * Una riga della scheda. {@code dovuto} è {@code null} se non si può ancora dire. {@code versato} è il solo tributo, senza la
     * maggiorazione dello 0,40%.
     *
     * @param termineLungo {@code true} se il primo versamento di questo rigo è stato fatto fra la scadenza e il termine con la
     *                     maggiorazione: solo in quel caso un residuo in ritardo si conta da {@code scadenzaLunga}
     */
    public record Riga(Voce voce, int annoRiferimento, LocalDate scadenza, LocalDate scadenzaLunga, BigDecimal dovuto,
            BigDecimal versato, BigDecimal residuo, Stato stato, String nota, boolean termineLungo) {

        /** @return il giorno da cui si conta il ritardo del ravvedimento, vedi {@link Principale_Versamenti#TermineLungo} */
        public LocalDate decorrenza() {
            return termineLungo ? scadenzaLunga : scadenza;
        }
    }

    /**
     * Da quale termine si conta il ritardo di un residuo, per i righi che hanno la proroga con lo 0,40% (Circolare 27/E del 2013
     * dell'Agenzia delle entrate, paragrafo 2):
     * <ul>
     * <li>non si è versato niente, né entro la scadenza né entro il termine con la maggiorazione: vale «la data naturale di
     * scadenza», e la maggiorazione non è dovuta;</li>
     * <li>si è versato qualcosa: vale «il termine entro cui si è scelto di eseguire l'originario versamento da correggere». Se era
     * quello con la maggiorazione il ritardo parte da lì e il dovuto è l'imposta più la maggiorazione.</li>
     * </ul>
     * Chi ha versato una parte entro la scadenza e una parte nei trenta giorni dopo non è un caso della circolare: qui decide il primo
     * versamento, quindi la scadenza naturale, che è il ritardo più lungo.
     *
     * @param pagamenti tutti i versamenti scritti dall'utente
     * @return {@code true} se il primo versamento di quel codice e anno è fra la scadenza e il termine con la maggiorazione
     */
    static boolean TermineLungo(Voce v, int anno, List<Versamento> pagamenti) {
        LocalDate lunga = v.scadenzaLunga(anno);
        if (lunga == null) return false;
        LocalDate primo = null;
        for (Versamento p : pagamenti) {
            if (!p.codice().equals(v.codice) || p.annoRiferimento() != v.annoRiferimento(anno) || p.data() == null || p.importo() == null) continue;
            if (p.importo().signum() > 0 && (primo == null || p.data().isBefore(primo))) primo = p.data();
        }
        return primo != null && primo.isAfter(v.scadenza(anno)) && !primo.isAfter(lunga);
    }

    /**
     * Quanto di un versamento è la maggiorazione dello 0,40%, da proporre a chi lo scrive: la parte che sta sopra il tributo se la somma
     * è stata versata nel termine con la maggiorazione, o dopo quando il ritardo parte da quel termine ({@link #TermineLungo}).
     *
     * @param altri gli altri versamenti scritti, senza questo
     * @return zero se la maggiorazione non c'entra (codice senza proroga, versamento nei termini, ravvedimento dalla scadenza naturale)
     */
    public static BigDecimal MaggiorazioneProposta(String codice, int annoRiferimento, LocalDate data, BigDecimal importo, List<Versamento> altri) {
        BigDecimal zero = BigDecimal.ZERO.setScale(2);
        if (codice == null || data == null || importo == null || importo.signum() <= 0) return zero;
        for (Voce v : Voce.values()) {
            if (!v.codice.equals(codice.trim()) || !v.proroga) continue;
            int anno = v.acconto ? annoRiferimento - 1 : annoRiferimento;
            if (!data.isAfter(v.scadenza(anno))) return zero;
            if (data.isAfter(v.scadenzaLunga(anno)) && !TermineLungo(v, anno, altri)) return zero;
            return importo.subtract(importo.divide(BigDecimal.ONE.add(MAGGIORAZIONE), 2, RoundingMode.HALF_UP)).setScale(2, RoundingMode.HALF_UP);
        }
        return zero;
    }

    private static final java.time.format.DateTimeFormatter GIORNO = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** La maggiorazione dello 0,40% di chi versa entro 30 giorni dalla scadenza (art. 17, comma 2, del DPR 435/2001). */
    static final BigDecimal MAGGIORAZIONE = new BigDecimal("0.004");

    /**
     * @return la somma da versare con la maggiorazione dello 0,40%, al centesimo: la maggiorazione è parte del tributo e si versa
     *         insieme a questo, senza un codice a parte (Circolare 27/E del 2013 dell'Agenzia delle entrate)
     */
    static BigDecimal Maggiorata(BigDecimal importo) {
        return importo.add(importo.multiply(MAGGIORAZIONE)).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * @return il termine di pagamento: se cade di sabato o di domenica, il lunedì dopo. Il 30 giugno e il 30 novembre non sono
     *         mai festivi, quindi i giorni festivi non servono
     */
    static LocalDate Scadenza(int anno, int mese, int giorno) {
        LocalDate d = LocalDate.of(anno, mese, giorno);
        while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) d = d.plusDays(1);
        return d;
    }

    /** @return {@code true} se le regole di questa scheda sono state verificate per quell'anno d'imposta */
    public static boolean AnnoSupportato(int anno) {
        return anno >= ANNO_MINIMO && anno <= ANNO_MASSIMO;
    }

    /**
     * @return la quota di acconto del bollo che spetta a una rata, dato RW8 colonna 1 dell'anno prima (in unità di euro): zero
     *         sotto 52 euro, tutto sul secondo acconto sotto 257,52, altrimenti 40% e resto
     */
    static BigDecimal QuotaAcconto(Voce voce, BigDecimal base) {
        if (base.compareTo(SOGLIA_ACCONTO) < 0) return BigDecimal.ZERO.setScale(2);
        BigDecimal primo = base.compareTo(SOGLIA_DUE_RATE) < 0 ? BigDecimal.ZERO.setScale(2)
                : base.multiply(new BigDecimal("0.40")).setScale(2, RoundingMode.HALF_UP);
        return voce == Voce.PRIMO_ACCONTO ? primo : base.subtract(primo).setScale(2, RoundingMode.HALF_UP);
    }

    /** @return la stima dell'imposta sostitutiva sul P&amp;L archiviato, in euro interi, {@code null} dove non è verificata */
    static BigDecimal StimaRT(int anno, BigDecimal plusvalenza) {
        if (anno != 2025 || plusvalenza == null) return null;
        return plusvalenza.max(BigDecimal.ZERO).multiply(ALIQUOTA_RT_2025).setScale(0, RoundingMode.HALF_UP);
    }

    /** @return il tributo versato con un codice per un anno, senza la maggiorazione dello 0,40% (non è un acconto né riduce il residuo) */
    private static BigDecimal Versato(List<Versamento> pagamenti, String codice, int annoRiferimento) {
        BigDecimal t = BigDecimal.ZERO;
        for (Versamento v : pagamenti) {
            if (v.codice().equals(codice) && v.annoRiferimento() == annoRiferimento && v.importo() != null) t = t.add(v.tributo());
        }
        return t;
    }

    /**
     * Le cinque righe di un anno (1715, 1100, 1727, 1728, 1729).
     *
     * @param pagamenti tutti i versamenti scritti dall'utente, di qualunque anno: per ogni riga contano solo quelli con il suo
     *                  codice e il suo anno di riferimento
     * @param oggi      la data della valutazione, per distinguere un residuo da versare da uno oltre la scadenza
     */
    public static List<Riga> Calcola(Dati d, List<Versamento> pagamenti, LocalDate oggi) {
        List<Riga> righe = new ArrayList<>();
        int anno = d.anno();
        //RW8 colonna 4 e' in unita' di euro come tutta la dichiarazione: il saldo che ne deriva non ha centesimi
        BigDecimal accontiDellAnno = AccontiBollo(pagamenti, anno);
        for (Voce v : Voce.values()) {
            int rif = v.annoRiferimento(anno);
            LocalDate scadenza = v.scadenza(anno);
            LocalDate lunga = v.scadenzaLunga(anno);
            BigDecimal versato = Versato(pagamenti, v.codice, rif);
            boolean lungo = TermineLungo(v, anno, pagamenti);
            BigDecimal dovuto;
            String nota = "";
            switch (v) {
                case SALDO_RT -> {
                    //il 2023 ha altri numeri di rigo: RT39 al posto di RT90
                    Principale_Riporti.NomiRighi n = Principale_Riporti.Nomi(anno);
                    if (d.rt90() == null) {
                        BigDecimal stima = StimaRT(anno, d.plusvalenzaRT());
                        righe.add(new Riga(v, rif, scadenza, lunga, null, versato, null, Stato.DA_DEFINIRE,
                                "Scrivi " + n.rt90() + " dalla dichiarazione presentata, oppure calcolalo dalla scheda Riporti." + (stima == null ? ""
                                        : " Stima sul P&L archiviato al 26%: " + stima.toPlainString()
                                        + " euro, prima di minusvalenze degli anni prima (" + n.rt43() + (anno > Principale_Riporti.PRIMO_ANNO_CRIPTO ? ", RT44" : "")
                                        + ") e di eccedenza d'imposta (" + n.rt45() + "), senza i derivati."), lungo));
                        continue;
                    }
                    dovuto = d.rt90().compareTo(MINIMO_RIGO) < 0 ? BigDecimal.ZERO : d.rt90();
                    nota = "Importo scritto dall'utente dal rigo " + n.rt90() + ".";
                }
                case SALDO_FIN -> {
                    //Senza l'RT74 scritto la riga non dà fastidio: chi non ha redditi finanziari non ha niente da versare
                    if (d.rt74() == null) {
                        dovuto = BigDecimal.ZERO;
                        nota = NOTA_RT74_ASSENTE + " Con redditi finanziari, per esempio derivati, si calcola dalla scheda Riporti.";
                    } else {
                        dovuto = d.rt74().compareTo(MINIMO_RIGO) < 0 ? BigDecimal.ZERO : d.rt74();
                        nota = "Importo scritto dall'utente dal rigo RT74 (codice tributo 1100 per le plusvalenze del quadro RT).";
                    }
                }
                case SALDO_RW -> {
                    if (d.rw8Colonna1() == null) {
                        righe.add(new Riga(v, rif, scadenza, lunga, null, versato, null, Stato.DA_DEFINIRE,
                                "Manca il W/RW archiviato di questo anno.", lungo));
                        continue;
                    }
                    //RW8: colonna 5 (debito) o colonna 6 (credito) = colonna 1 - colonna 2 + colonna 3 - colonna 4. La 2 e la 3 le scrive
                    //l'utente, la 4 sono gli acconti scritti qui
                    BigDecimal colonna5 = Rw8Risultato(d, accontiDellAnno);
                    dovuto = colonna5.compareTo(SOGLIA_BOLLO) > 0 ? colonna5 : BigDecimal.ZERO;
                    nota = "RW8 col. 1 " + d.rw8Colonna1().toPlainString()
                            + (d.rw8Colonna2() == null ? "" : " meno col. 2 " + d.rw8Colonna2().toPlainString())
                            + (d.rw8Colonna3() == null ? "" : " più col. 3 " + d.rw8Colonna3().toPlainString())
                            + " meno acconti versati " + accontiDellAnno.toPlainString()
                            + (colonna5.signum() < 0 ? ". Credito di " + colonna5.negate().toPlainString() + " euro in colonna 6, non compensato" : "")
                            + (colonna5.signum() >= 0 && dovuto.signum() == 0 ? ". Non si versa se non supera 12 euro" : "")
                            + (d.rw8Colonna2() == null && d.rw8Colonna3() == null
                                    ? ". Le colonne 2 e 3 non sono scritte e contano zero" : "") + ".";
                }
                default -> {
                    if (d.rw8Colonna1() == null) {
                        righe.add(new Riga(v, rif, scadenza, lunga, null, versato, null, Stato.DA_DEFINIRE,
                                "Manca il W/RW archiviato di questo anno.", lungo));
                        continue;
                    }
                    dovuto = QuotaAcconto(v, d.rw8Colonna1());
                    if (d.rw8Colonna1().compareTo(SOGLIA_ACCONTO) < 0) {
                        nota = "Acconto non dovuto: RW8 col. 1 è sotto 52 euro.";
                    } else if (v == Voce.PRIMO_ACCONTO && dovuto.signum() == 0) {
                        nota = "Sotto 257,52 euro l'acconto si versa in una sola rata, con il codice 1729.";
                    } else {
                        nota = (v == Voce.PRIMO_ACCONTO ? "40%" : d.rw8Colonna1().compareTo(SOGLIA_DUE_RATE) < 0 ? "100%" : "60%")
                                + " di RW8 col. 1 " + d.rw8Colonna1().toPlainString() + " dell'anno prima.";
                    }
                }
            }
            BigDecimal residuo = dovuto.subtract(versato);
            Stato stato;
            if (dovuto.signum() == 0 && versato.signum() == 0) {
                stato = Stato.NON_DOVUTO;
            } else if (residuo.signum() < 0) {
                stato = Stato.IN_CREDITO;
            } else if (residuo.signum() == 0) {
                stato = Stato.VERSATO;
            } else if (residuo.compareTo(MINIMO_RIGO) < 0) {
                stato = Stato.DA_DEFINIRE;
                nota += " Il residuo è sotto il minimo di 1,03 euro per un rigo F24.";
            } else if (oggi.isAfter(scadenza) && lunga != null && !oggi.isAfter(lunga)) {
                stato = Stato.IN_PROROGA;
                nota += " La scadenza ordinaria è passata: fino al " + lunga.format(GIORNO)
                        + " si versa maggiorando la somma dello 0,40%, da Prepara l'F24.";
            } else if (oggi.isAfter(lunga != null ? lunga : scadenza)) {
                stato = Stato.SCADUTO;
                nota += lunga == null ? " Il ravvedimento si calcola da Prepara l'F24."
                        : " Anche il termine con la maggiorazione dello 0,40% è passato. Il ravvedimento si calcola da Prepara l'F24, dal "
                        + (lungo ? lunga.format(GIORNO) + ", perché il primo versamento è stato fatto in quel termine."
                                : scadenza.format(GIORNO) + ", perché " + (versato.signum() > 0 ? "il primo versamento non è stato fatto in quel termine."
                                        : "non è stato versato niente."));
            } else {
                stato = Stato.DA_VERSARE;
            }
            righe.add(new Riga(v, rif, scadenza, lunga, dovuto, versato, residuo, stato, nota.trim(), lungo));
        }
        return righe;
    }

    /** Un rigo che non va nel modello F24, e perché. */
    public record Esclusa(Riga riga, String motivo) {
    }

    /** Un rigo del modello F24 come va scritto nella sezione Erario: codice, rateazione, anno di riferimento e importo a debito. */
    public record RigoF24(String codice, String rateazione, int annoRiferimento, BigDecimal importo, String descrizione) {
    }

    /**
     * Un modello F24: i righi che condividono la scadenza e, se sono in ritardo, anche l'anno di riferimento.
     * <ul>
     * <li>nei termini: solo i tributi;</li>
     * <li>{@code maggiorazione} senza {@code ravvedimento}: si versa entro il trentesimo giorno dopo la scadenza, e le somme dei tributi
     * sono maggiorate dello 0,40%;</li>
     * <li>{@code ravvedimento}: i tributi sono seguiti da sanzione e interessi. Con anche {@code maggiorazione} il primo versamento era
     * stato fatto nel termine con lo 0,40%: il ritardo si conta da lì e i tributi sono maggiorati, perché è su quella somma che si
     * calcolano. Senza, il ritardo si conta dalla scadenza ordinaria e la maggiorazione non c'è.</li>
     * </ul>
     * {@code scadenza} è la data da cui si conta il ritardo, o la scadenza ordinaria se si è nei termini o in proroga.
     */
    public record Modello(LocalDate scadenza, LocalDate pagamento, boolean ravvedimento, boolean maggiorazione, List<Riga> righe,
            List<RigoF24> righiF24, List<Principale_Ravvedimento.Calcolo> calcoli) {

        /** @return il totale da versare, somma di tutti i righi del modello */
        public BigDecimal totale() {
            BigDecimal t = BigDecimal.ZERO;
            for (RigoF24 r : righiF24) t = t.add(r.importo());
            return t;
        }

        /** @return la sanzione totale del ravvedimento, zero se il modello è nei termini */
        public BigDecimal sanzione() {
            BigDecimal t = BigDecimal.ZERO;
            for (Principale_Ravvedimento.Calcolo c : calcoli) t = t.add(c.sanzione());
            return t;
        }

        /** @return gli interessi totali del ravvedimento, zero se il modello è nei termini */
        public BigDecimal interessi() {
            BigDecimal t = BigDecimal.ZERO;
            for (Principale_Ravvedimento.Calcolo c : calcoli) t = t.add(c.interessi());
            return t;
        }
    }

    /** Che cosa si può mettere nel modello F24 e che cosa no, con il motivo di ogni esclusione. */
    public record Preparazione(List<Modello> modelli, List<Esclusa> escluse) {
    }

    private static final String DESCRIZIONE_MAGGIORAZIONE = " (con la maggiorazione dello 0,40%)";

    /**
     * Sceglie i righi che vanno nel modello F24 per un versamento fatto il giorno {@code pagamento}: quelli con un residuo almeno
     * pari al minimo del rigo. Un modello per ogni scadenza, in ordine di data.
     *
     * <p>Tre casi, in base al giorno:
     * <ul>
     * <li><b>entro la scadenza ordinaria</b>: il modello porta i soli tributi;</li>
     * <li><b>entro il trentesimo giorno dopo</b>, per il saldo e il primo acconto: si versa maggiorando la somma dello 0,40% a titolo di
     * interesse corrispettivo, nello stesso rigo del tributo e con lo stesso codice (art. 17, comma 2, del DPR 435/2001 e Circolare 27/E
     * del 2013): non è un versamento tardivo e non ha sanzione;</li>
     * <li><b>dopo</b>: il rigo si regolarizza con il ravvedimento ({@link Principale_Ravvedimento}), un modello per decorrenza e anno di
     * riferimento con il tributo, la sanzione ridotta e gli interessi. Il ritardo si conta dalla scadenza ordinaria, sul tributo senza
     * maggiorazione; per il saldo e il primo acconto si conta dal termine lungo, sulla somma maggiorata, solo se il primo versamento era
     * stato fatto in quel termine ({@link #TermineLungo}).</li>
     * </ul>
     * Un rigo in ritardo di cui non si può calcolare il ravvedimento, o con una sanzione o interessi sotto il minimo del rigo F24, non
     * entra e se ne dice il motivo. Nessuna fonte ufficiale dice come trattare una sanzione o degli interessi sotto 1,03 euro, quindi
     * di norma non si prepara il modello: con {@code ammettiSottoMinimo} si scrive comunque l'importo calcolato, che è la prassi più
     * citata ma non è confermata.
     */
    public static Preparazione PreparaModelli(List<Riga> righe, LocalDate pagamento, boolean ammettiSottoMinimo) {
        java.util.TreeMap<String, List<Riga>> neiTermini = new java.util.TreeMap<>();
        java.util.TreeMap<String, List<Riga>> inProroga = new java.util.TreeMap<>();
        java.util.TreeMap<String, List<Riga>> inRitardo = new java.util.TreeMap<>();
        List<Esclusa> escluse = new ArrayList<>();
        for (Riga r : righe) {
            switch (r.stato()) {
                case DA_VERSARE, IN_PROROGA, SCADUTO -> {
                    LocalDate lunga = r.scadenzaLunga();
                    if (!pagamento.isAfter(r.scadenza())) {
                        neiTermini.computeIfAbsent(r.scadenza().toString(), k -> new ArrayList<>()).add(r);
                    } else if (lunga != null && !pagamento.isAfter(lunga)) {
                        inProroga.computeIfAbsent(r.scadenza().toString(), k -> new ArrayList<>()).add(r);
                    } else {
                        inRitardo.computeIfAbsent(r.decorrenza() + "|" + r.annoRiferimento(), k -> new ArrayList<>()).add(r);
                    }
                }
                case DA_DEFINIRE -> escluse.add(new Esclusa(r, "Manca un dato o il residuo è sotto il minimo del rigo. " + r.nota()));
                case VERSATO -> escluse.add(new Esclusa(r, "È già stato versato per intero."));
                case IN_CREDITO -> escluse.add(new Esclusa(r, "Si è versato più del dovuto."));
                case NON_DOVUTO -> {
                    //Senza l'RT74 scritto è come se la riga non ci fosse: non serve dire a chi non ha redditi finanziari che non c'è niente
                    if (!(r.voce() == Voce.SALDO_FIN && r.nota().startsWith(NOTA_RT74_ASSENTE))) {
                        escluse.add(new Esclusa(r, "Non c'è nulla da versare."));
                    }
                }
            }
        }
        List<Modello> modelli = new ArrayList<>();
        neiTermini.forEach((k, l) -> {
            List<RigoF24> f24 = new ArrayList<>();
            for (Riga r : l) f24.add(new RigoF24(r.voce().codice, r.voce().rateazione, r.annoRiferimento(), r.residuo(), r.voce().nome));
            modelli.add(new Modello(l.get(0).scadenza(), pagamento, false, false, List.copyOf(l), List.copyOf(f24), List.of()));
        });
        inProroga.forEach((k, l) -> {
            List<RigoF24> f24 = new ArrayList<>();
            for (Riga r : l) {
                f24.add(new RigoF24(r.voce().codice, r.voce().rateazione, r.annoRiferimento(), Maggiorata(r.residuo()),
                        r.voce().nome + DESCRIZIONE_MAGGIORAZIONE));
            }
            modelli.add(new Modello(l.get(0).scadenza(), pagamento, false, true, List.copyOf(l), List.copyOf(f24), List.of()));
        });
        inRitardo.forEach((k, l) -> {
            List<Riga> ammessi = new ArrayList<>();
            List<RigoF24> tributi = new ArrayList<>();
            List<Principale_Ravvedimento.Calcolo> calcoli = new ArrayList<>();
            boolean conMaggiorazione = l.get(0).termineLungo();
            LocalDate da = l.get(0).decorrenza();
            for (Riga r : l) {
                //Solo se si era scelto il termine con la maggiorazione il ritardo parte da lì e la base è la somma maggiorata
                BigDecimal base = conMaggiorazione ? Maggiorata(r.residuo()) : r.residuo();
                try {
                    calcoli.add(Principale_Ravvedimento.Calcola(base, da, pagamento));
                    ammessi.add(r);
                    tributi.add(new RigoF24(r.voce().codice, r.voce().rateazione, r.annoRiferimento(), base,
                            r.voce().nome + (conMaggiorazione ? DESCRIZIONE_MAGGIORAZIONE : "")));
                } catch (IllegalArgumentException e) {
                    escluse.add(new Esclusa(r, e.getMessage()));
                }
            }
            if (ammessi.isEmpty()) return;
            BigDecimal sanzione = BigDecimal.ZERO;
            BigDecimal interessi = BigDecimal.ZERO;
            for (Principale_Ravvedimento.Calcolo c : calcoli) {
                sanzione = sanzione.add(c.sanzione());
                interessi = interessi.add(c.interessi());
            }
            String sotto = null;
            if (ammettiSottoMinimo) {
                sotto = null;
            } else if (sanzione.signum() > 0 && sanzione.compareTo(MINIMO_RIGO) < 0) {
                sotto = "La sanzione del ravvedimento (" + sanzione.toPlainString() + " euro)";
            } else if (interessi.signum() > 0 && interessi.compareTo(MINIMO_RIGO) < 0) {
                sotto = "Gli interessi del ravvedimento (" + interessi.toPlainString() + " euro)";
            }
            if (sotto != null) {
                for (Riga r : ammessi) {
                    escluse.add(new Esclusa(r, sotto + " sono sotto il minimo di 1,03 euro per un rigo del modello F24 e nessuna fonte ufficiale dice come trattarli, quindi il modello non si prepara. Si può chiedere di scrivere comunque l'importo calcolato."));
                }
                return;
            }
            int anno = ammessi.get(0).annoRiferimento();
            List<RigoF24> f24 = new ArrayList<>(tributi);
            if (sanzione.signum() > 0) {
                f24.add(new RigoF24(Principale_Ravvedimento.CODICE_SANZIONE, "", anno, sanzione, "Sanzione per ravvedimento"));
            }
            if (interessi.signum() > 0) {
                f24.add(new RigoF24(Principale_Ravvedimento.CODICE_INTERESSI, "", anno, interessi, "Interessi per ravvedimento"));
            }
            modelli.add(new Modello(da, pagamento, true, conMaggiorazione, List.copyOf(ammessi), List.copyOf(f24), List.copyOf(calcoli)));
        });
        modelli.sort(java.util.Comparator.comparing(Modello::scadenza).thenComparing(Modello::ravvedimento)
                .thenComparingInt(m -> m.righe().get(0).annoRiferimento()));
        return new Preparazione(List.copyOf(modelli), List.copyOf(escluse));
    }

    /** @return il valore numerico di un totale archiviato, {@code null} se manca o non è un numero */
    static BigDecimal Numero(String testo) {
        if (testo == null || testo.isBlank()) return null;
        try {
            return new BigDecimal(testo.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Legge dall'archivio delle dichiarazioni i valori di un anno: per ogni famiglia la definitiva se c'è, altrimenti la più
     * recente. Non scrive nulla.
     *
     * @param rt90 l'importo scritto dall'utente, {@code null} se non c'è
     */
    public static Dati LeggiDati(int anno, BigDecimal rt90) {
        return LeggiDati(anno, rt90, Dichiarazioni.Elenco())
                .ConColonneRw8(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RW8_COL2, anno),
                        VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RW8_COL3, anno))
                .ConRt74(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT74, anno));
    }

    static Dati LeggiDati(int anno, BigDecimal rt90, List<Dichiarazioni.Dichiarazione> elenco) {
        Dichiarazioni.Dichiarazione rw = Scegli(elenco, Dichiarazioni.Famiglia.RW, anno);
        Dichiarazioni.Dichiarazione rt = Scegli(elenco, Dichiarazioni.Famiglia.RT, anno);
        return new Dati(anno,
                rw == null ? null : Numero(rw.Totali.get(Principale_Dichiarazioni.TOT_RW_IC)),
                rt90,
                rt == null ? null : Numero(rt.Totali.get(Principale_Dichiarazioni.TOT_RT_PLUS)),
                Fonte(rw), Fonte(rt));
    }

    static Dichiarazioni.Dichiarazione Scegli(List<Dichiarazioni.Dichiarazione> elenco, Dichiarazioni.Famiglia fam, int anno) {
        Dichiarazioni.Dichiarazione ultima = null;
        for (Dichiarazioni.Dichiarazione d : elenco) {
            if (d.Fam != fam || !d.Anno.equals(String.valueOf(anno))) continue;
            if (d.Definitiva) return d;
            if (ultima == null || d.Creata.compareTo(ultima.Creata) > 0) ultima = d;
        }
        return ultima;
    }

    private static String Fonte(Dichiarazioni.Dichiarazione d) {
        if (d == null) return "non archiviata";
        return (d.Definitiva ? "definitiva" : "bozza") + " del " + (d.Creata.length() >= 10 ? d.Creata.substring(0, 10) : d.Creata);
    }
}
