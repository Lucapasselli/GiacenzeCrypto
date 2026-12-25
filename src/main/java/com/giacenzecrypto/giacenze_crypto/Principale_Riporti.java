package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Le minusvalenze che si riportano da un anno all'altro (18/12/2026): quanto si riporta, fino a quando, quanto ne resta e quanto si
 * può usare in un anno, e la catena RT57, RT43, RT88, RT89, RT45, RT90. È la logica della scheda «Riporti» di Dichiarazioni, senza
 * Swing. I dati scritti dall'utente stanno in {@link RiportiFiscali}.
 *
 * <p><b>Due gruppi che non si compensano fra loro</b> (verificato sulle fonti in {@code Normativa/}):
 * <ul>
 * <li>{@link Gruppo#CRIPTO}: le plusvalenze e le minusvalenze della lettera c-sexies, dal 2023 (art. 68, comma 9-bis, TUIR). Le sue
 * minusvalenze si usano solo contro le plusvalenze della stessa lettera (istruzioni del rigo RT57: «non possono essere portate in
 * diminuzione delle plusvalenze indicate nelle altre sezioni»), nel rigo RT43.</li>
 * <li>{@link Gruppo#FINANZIARIO}: i redditi diversi di natura finanziaria dell'articolo 68, comma 5, cioè le lettere da c) a
 * c-quinquies, fra cui i derivati. Qui stanno anche le minusvalenze <b>cripto fino al 2022</b>, che il comma 127 della legge di
 * bilancio 2023 manda proprio al comma 5. Non si usano contro le plusvalenze cripto dal 2023. Si usano nel rigo RT13.</li>
 * </ul>
 *
 * <p>Le regole comuni:
 * <ul>
 * <li><b>Si riporta fino al quarto anno dopo quello di origine</b>: chi nasce nel 2022 si usa fino al 2026, chi nasce nel 2025 fino al 2029.</li>
 * <li><b>Solo se è indicata nella dichiarazione dell'anno in cui è realizzata.</b> Senza, non si riporta: lo dice l'utente, il
 * programma non può saperlo.</li>
 * <li><b>Cripto 2023 e 2024: si riporta solo l'eccedenza oltre i 2.000 euro</b> (Circolare 30/E del 2023: con 2.500 euro di minusvalenza
 * si riportano 500). Dal 2025 la soglia non c'è più. Il testo di legge e le istruzioni dicono «integralmente», ma la scelta
 * dell'utente è stata di seguire la Circolare, e l'importo riportabile resta correggibile a mano. Il gruppo finanziario non ha soglia.</li>
 * <li><b>Le plusvalenze cripto del 2023 e 2024 contano solo per la parte oltre i 2.000 euro</b> (istruzioni del rigo RT57).</li>
 * <li><b>L'ordine di utilizzo fra anni diversi non è scritto nelle fonti</b>: si propone il più vecchio per primo, perché è il primo a scadere.</li>
 * <li>La catena dei righi (istruzioni Redditi PF 2026): RT88 = RT57 col. 2 - RT43, RT89 = 26% di RT88, RT90 = RT89 - RT45, tutto in euro interi.
 * Dal 2026 le aliquote sono due e non si calcola.</li>
 * </ul>
 *
 * <p>Il registro è informativo: non cambia nessun valore dei quadri, non entra nel manifest delle dichiarazioni né nel confronto con
 * le definitive. Non conosce le eccedenze certificate dagli intermediari (RT44), la rideterminazione del valore e gli altri redditi
 * diversi di natura finanziaria diversi dai derivati (l'utente li può scrivere a mano nel risultato del gruppo).
 */
public final class Principale_Riporti {

    private Principale_Riporti() {
    }

    /** La soglia dei 2.000 euro che valeva per le cripto-attività nel 2023 e nel 2024. */
    public static final BigDecimal SOGLIA = new BigDecimal("2000");
    /** Quanti anni dopo quello di origine si può ancora riportare. */
    public static final int ANNI_DI_RIPORTO = 4;
    /** Primo anno d'imposta delle nuove regole sulle cripto-attività. */
    public static final int PRIMO_ANNO_CRIPTO = 2023;
    /** Primo anno senza la soglia dei 2.000 euro. */
    public static final int PRIMO_ANNO_SENZA_SOGLIA = 2025;
    /** Primo anno che la scheda propone: prima non ci sono dati utili. */
    public static final int ANNO_MINIMO = 2015;
    /** L'aliquota dell'imposta sostitutiva fino al 2025. Dal 2026 ce ne sono due e la catena dei righi non si calcola. */
    public static final BigDecimal ALIQUOTA = new BigDecimal("0.26");
    /** L'ultimo anno per cui la catena RT88-RT90 si calcola con un'aliquota sola. */
    public static final int ULTIMO_ANNO_ALIQUOTA_UNICA = 2025;

    public static final String PROVENIENZA_DICHIARAZIONE = "Dichiarazione archiviata";
    public static final String PROVENIENZA_MANUALE = "Scritta a mano";
    /** Una minusvalenza che l'utente ha detto di non indicare in dichiarazione: la guida dell'archiviazione non la richiede più. */
    public static final String PROVENIENZA_RISPOSTA = "Risposta dell'utente";

    /**
     * Il gruppo di redditi a cui appartiene una minusvalenza: due gruppi che non si compensano fra loro. Il gruppo finanziario contiene
     * i derivati e le minusvalenze cripto fino al 2022.
     */
    public enum Gruppo {
        CRIPTO("Cripto dal 2023"),
        FINANZIARIO("Redditi finanziari");

        public final String testo;

        Gruppo(String testo) {
            this.testo = testo;
        }

        /**
         * @return il rigo del modulo Redditi PF in cui si usano le sue minusvalenze degli anni prima, che cambia con l'anno d'imposta: il
         *         2023 stava nella sezione II-B (cripto, RT34) e nella II-A (finanziari, RT24), dal 2024 nelle sezioni V (RT43) e II-A (RT13)
         */
        public String rigo(int anno) {
            if (this == CRIPTO) return anno <= PRIMO_ANNO_CRIPTO ? "RT34" : "RT43";
            return anno <= PRIMO_ANNO_CRIPTO ? "RT24" : "RT13";
        }

        /** @return il gruppo scritto nel database, {@code CRIPTO} se non lo riconosce */
        public static Gruppo Da(String nome) {
            try {
                return valueOf(nome == null ? "" : nome.trim());
            } catch (IllegalArgumentException e) {
                return CRIPTO;
            }
        }
    }

    /** Come sta una minusvalenza in un anno. */
    public enum Stato {
        DISPONIBILE("Disponibile"),
        ESAURITA("Esaurita"),
        SCADUTA("Scaduta"),
        NON_ANCORA("Non ancora utilizzabile"),
        NON_INDICATA("Non indicata in dichiarazione"),
        NIENTE_DA_RIPORTARE("Niente da riportare");

        public final String testo;

        Stato(String testo) {
            this.testo = testo;
        }
    }

    /**
     * Una minusvalenza del gruppo {@code gruppo} nell'anno {@code origine}. {@code realizzata} è la perdita netta dell'anno (positiva),
     * {@code riportabile} quello che si porta in avanti, {@code indicata} dice se è scritta nella dichiarazione di quell'anno.
     */
    public record Minusvalenza(int id, Gruppo gruppo, int origine, BigDecimal realizzata, BigDecimal riportabile, boolean indicata,
            String provenienza, String nota) {
    }

    /** Quanto di una minusvalenza è stato usato in un anno. */
    public record Utilizzo(int id, int minusId, int anno, BigDecimal importo, String nota) {
    }

    /** Una riga della proposta: quanto resta disponibile e quanto si propone di usare. */
    public record RigoProposta(Minusvalenza minus, BigDecimal disponibile, BigDecimal daUsare) {
    }

    /**
     * Quello che si può usare in un anno in un gruppo. {@code base} è la plusvalenza su cui i riporti possono agire, {@code restante}
     * quello che ne resta dopo averli usati.
     */
    public record Proposta(Gruppo gruppo, int anno, BigDecimal base, List<RigoProposta> righe, BigDecimal totale, BigDecimal restante) {
    }

    /**
     * La catena dei righi del quadro RT per le cripto dal 2023, in euro interi. {@code null} dove non si calcola: i campi di rigo sono
     * {@code null} se l'anno non ha l'aliquota unica.
     */
    public record Righi(int anno, BigDecimal rt57, BigDecimal rt43, BigDecimal rt88, BigDecimal rt89, BigDecimal rt45, BigDecimal rt90,
            BigDecimal creditoRt112, String nota) {
    }

    /** I nomi dei righi della catena delle cripto in un anno: il 2023 sta nella sezione II-B del modulo, dal 2024 nella V. */
    public record NomiRighi(String rt57, String rt43, String rt88, String rt89, String rt45, String rt90, String credito) {
    }

    /** @return i nomi dei righi della catena delle cripto per l'anno d'imposta (Redditi PF 2024 per il 2023, 2025 e 2026 poi) */
    public static NomiRighi Nomi(int anno) {
        if (anno <= PRIMO_ANNO_CRIPTO) return new NomiRighi("RT33 col. 2", "RT34", "RT36", "RT37", "RT38", "RT39", "credito d'imposta");
        return new NomiRighi("RT57 col. 2", "RT43", "RT88", "RT89", "RT45", "RT90", "RT112 col. 3");
    }

    // =================================================================================================
    // REGOLE
    // =================================================================================================
    /**
     * @return il gruppo in cui nasce il risultato <b>cripto</b> di un anno: fino al 2022 le cripto erano redditi diversi di natura finanziaria,
     *         dal 2023 hanno la lettera c-sexies
     */
    public static Gruppo GruppoDelRisultatoCripto(int anno) {
        return anno < PRIMO_ANNO_CRIPTO ? Gruppo.FINANZIARIO : Gruppo.CRIPTO;
    }

    /** @return l'ultimo anno in cui si può usare una minusvalenza nata in {@code origine} */
    public static int UltimoAnno(int origine) {
        return origine + ANNI_DI_RIPORTO;
    }

    /**
     * Quanto si riporta di un anno che chiude con un risultato netto {@code netto} nel gruppo.
     *
     * @param netto plusvalenze meno minusvalenze del gruppo, negativo se è una perdita
     * @return zero se non c'è una perdita; per le cripto del 2023 e del 2024 solo la parte oltre i 2.000 euro; altrimenti la perdita intera
     */
    public static BigDecimal Riportabile(Gruppo gruppo, int origine, BigDecimal netto) {
        if (netto == null || netto.signum() >= 0) return BigDecimal.ZERO;
        BigDecimal perdita = netto.negate();
        if (gruppo == Gruppo.CRIPTO && origine >= PRIMO_ANNO_CRIPTO && origine < PRIMO_ANNO_SENZA_SOGLIA) {
            return perdita.subtract(SOGLIA).max(BigDecimal.ZERO);
        }
        return perdita;
    }

    /**
     * La plusvalenza di un anno su cui possono agire i riporti del gruppo: per le cripto del 2023 e del 2024 solo la parte oltre i 2.000
     * euro, negli altri casi per intero. Una perdita non ha base.
     */
    public static BigDecimal Base(Gruppo gruppo, int anno, BigDecimal netto) {
        if (netto == null || netto.signum() <= 0) return BigDecimal.ZERO;
        if (gruppo == Gruppo.CRIPTO && anno >= PRIMO_ANNO_CRIPTO && anno < PRIMO_ANNO_SENZA_SOGLIA) return netto.subtract(SOGLIA).max(BigDecimal.ZERO);
        return netto;
    }

    /** @return {@code true} se per le cripto di quell'anno vale la soglia dei 2.000 euro (2023 e 2024) */
    public static boolean AnnoConSoglia(int anno) {
        return anno >= PRIMO_ANNO_CRIPTO && anno < PRIMO_ANNO_SENZA_SOGLIA;
    }

    /**
     * Il valore che il PDF del quadro RT stampa come risultato delle cripto di un anno: negli anni con la soglia solo la parte oltre i
     * 2.000 euro (il rigo RT57 del 2024 e il rigo RT33 del 2023, con la perdita in RT105 e RT94), con la stessa regola della scheda
     * (Circolare 30/E). Negli altri anni il risultato com'è. Una plusvalenza sotto soglia dà zero e una perdita sotto soglia dà zero.
     *
     * @param netto plusvalenze meno minusvalenze dell'anno in euro interi, negativo se è una perdita
     * @return il risultato da stampare, negativo se è una perdita da riportare
     */
    public static BigDecimal RisultatoStampato(int anno, BigDecimal netto) {
        if (netto == null || !AnnoConSoglia(anno)) return netto;
        if (netto.signum() > 0) return Base(Gruppo.CRIPTO, anno, netto);
        if (netto.signum() < 0) return Riportabile(Gruppo.CRIPTO, anno, netto).negate();
        return netto;
    }

    /**
     * La nota che il PDF del quadro RT stampa per gli anni con la soglia, perché il valore stampato non è quello della riga «Plusvalenze»
     * sopra il modulo.
     *
     * @return il testo in HTML, vuoto per gli altri anni
     */
    public static String NotaSogliaPdf(int anno) {
        if (!AnnoConSoglia(anno)) return "";
        String righi = anno == PRIMO_ANNO_CRIPTO ? "RT33 e RT94 colonna 5" : "RT105 colonna 5";
        String modulo = anno == PRIMO_ANNO_CRIPTO
                ? " Il testo del modulo " + anno + " parla di una differenza «non inferiore a 2.000 euro» e si può leggere come tutto o niente, il programma segue la Circolare 30/E."
                : " Lo dicono le istruzioni del rigo RT57.";
        return "<html><font size=\"2\" face=\"Courier New,Courier, mono\">"
                + "<b>Soglia dei 2.000 euro, anno " + anno + "</b><br>"
                + "Nei righi " + righi + " il programma stampa solo la parte oltre i 2.000 euro." + modulo
                + " Un anno sotto i 2.000 euro lascia quei righi vuoti.<br>"
                //nel modulo del 2023 la riga non c'è
                + (anno == PRIMO_ANNO_CRIPTO ? "" : "La riga «Plusvalenze Cripto-Attività» sotto il modulo riporta invece il risultato senza la soglia.<br>") + "<br>"
                + "</font></html>";
    }

    /**
     * Il risultato netto di un anno nel gruppo finanziario: i derivati e gli altri redditi finanziari, e fino al 2022 anche il risultato
     * delle cripto, che allora stava nello stesso gruppo.
     *
     * @return {@code null} se nessuno dei tre valori è noto
     */
    public static BigDecimal NettoFinanziario(int anno, BigDecimal cripto, BigDecimal derivati, BigDecimal altri) {
        BigDecimal c = anno < PRIMO_ANNO_CRIPTO ? cripto : null;
        if (c == null && derivati == null && altri == null) return null;
        BigDecimal s = BigDecimal.ZERO;
        if (c != null) s = s.add(c);
        if (derivati != null) s = s.add(derivati);
        if (altri != null) s = s.add(altri);
        return s;
    }

    /** @return quanto di una minusvalenza è stato usato, senza contare gli utilizzi di {@code annoDaEscludere} (zero o meno per contarli tutti) */
    public static BigDecimal Utilizzato(Minusvalenza m, List<Utilizzo> utilizzi, int annoDaEscludere) {
        BigDecimal s = BigDecimal.ZERO;
        for (Utilizzo u : utilizzi) {
            if (u.minusId() == m.id() && u.anno() != annoDaEscludere) s = s.add(u.importo());
        }
        return s;
    }

    /** @return quanto resta da riportare, senza contare gli utilizzi di {@code annoDaEscludere} (zero o meno per contarli tutti); mai sotto zero */
    public static BigDecimal Residuo(Minusvalenza m, List<Utilizzo> utilizzi, int annoDaEscludere) {
        return m.riportabile().subtract(Utilizzato(m, utilizzi, annoDaEscludere)).max(BigDecimal.ZERO);
    }

    /** @return come sta la minusvalenza nell'anno scelto, senza contare quello che si è già usato in quell'anno */
    public static Stato StatoNell(int anno, Minusvalenza m, List<Utilizzo> utilizzi) {
        if (!m.indicata()) return Stato.NON_INDICATA;
        if (m.riportabile().signum() <= 0) return Stato.NIENTE_DA_RIPORTARE;
        if (anno <= m.origine()) return Stato.NON_ANCORA;
        if (anno > UltimoAnno(m.origine())) return Stato.SCADUTA;
        if (Residuo(m, utilizzi, anno).signum() <= 0) return Stato.ESAURITA;
        return Stato.DISPONIBILE;
    }

    /**
     * Quello che si può usare in un anno in un gruppo, dal più vecchio, senza superare la base. Gli utilizzi già registrati per quell'anno
     * non contano: si propone da capo, e registrarla li sostituisce. Le minusvalenze degli altri gruppi non entrano.
     *
     * @param netto il risultato netto dell'anno nel gruppo, {@code null} se non lo si conosce (la base è zero e non si propone niente)
     */
    public static Proposta Proponi(Gruppo gruppo, int anno, BigDecimal netto, List<Minusvalenza> minus, List<Utilizzo> utilizzi) {
        BigDecimal base = Base(gruppo, anno, netto);
        BigDecimal restante = base;
        List<Minusvalenza> ordinate = new ArrayList<>();
        for (Minusvalenza m : minus) {
            if (m.gruppo() == gruppo) ordinate.add(m);
        }
        ordinate.sort(Comparator.comparingInt(Minusvalenza::origine).thenComparingInt(Minusvalenza::id));
        List<RigoProposta> righe = new ArrayList<>();
        BigDecimal totale = BigDecimal.ZERO;
        for (Minusvalenza m : ordinate) {
            if (StatoNell(anno, m, utilizzi) != Stato.DISPONIBILE) continue;
            BigDecimal disponibile = Residuo(m, utilizzi, anno);
            BigDecimal usa = disponibile.min(restante).max(BigDecimal.ZERO);
            righe.add(new RigoProposta(m, disponibile, usa));
            totale = totale.add(usa);
            restante = restante.subtract(usa);
        }
        return new Proposta(gruppo, anno, base, righe, totale, restante);
    }

    /**
     * Il risultato netto come lo stampa il quadro RT: corrispettivi e costi arrotondati all'unità ciascuno e poi sottratti (non il netto
     * arrotondato, che può differire di un euro).
     *
     * @return {@code null} se manca uno dei due
     */
    public static BigDecimal NettoArrotondato(BigDecimal corrispettivi, BigDecimal costi) {
        if (corrispettivi == null || costi == null) return null;
        return corrispettivi.setScale(0, RoundingMode.HALF_UP).subtract(costi.setScale(0, RoundingMode.HALF_UP));
    }

    /**
     * La catena dei righi del quadro RT per le cripto dal 2023: RT57 col. 2, RT43, RT88, RT89, RT45, RT90, in euro interi
     * (istruzioni Redditi PF 2026).
     *
     * @param nettoCripto il risultato netto delle cripto dell'anno, {@code null} se non lo si conosce
     * @param rt43 le minusvalenze del gruppo cripto che si usano, {@code null} per nessuna
     * @param rt45 l'eccedenza d'imposta della dichiarazione precedente che si può usare ({@link #EccedenzaDisponibile}), {@code null} per
     *             nessuna: nel rigo RT45 ne va solo la parte che l'imposta dell'anno assorbe, il resto è il credito
     */
    public static Righi CalcolaRighi(int anno, BigDecimal nettoCripto, BigDecimal rt43, BigDecimal rt45) {
        if (anno < PRIMO_ANNO_CRIPTO) {
            return new Righi(anno, null, null, null, null, null, null, null,
                    "Fino al 2022 le cripto stanno nel gruppo dei redditi finanziari, con un'altra imposta: la scheda non calcola i righi.");
        }
        if (anno > ULTIMO_ANNO_ALIQUOTA_UNICA) {
            return new Righi(anno, null, null, null, null, null, null, null,
                    "Dal 2026 le aliquote sono due: la scheda non calcola i righi dell'imposta.");
        }
        if (nettoCripto == null) {
            return new Righi(anno, null, null, null, null, null, null, null, "Senza il risultato netto delle cripto non si calcolano i righi.");
        }
        BigDecimal rt57 = Base(Gruppo.CRIPTO, anno, nettoCripto).setScale(0, RoundingMode.HALF_UP);
        BigDecimal uso43 = (rt43 == null ? BigDecimal.ZERO : rt43).setScale(0, RoundingMode.HALF_UP).min(rt57).max(BigDecimal.ZERO);
        BigDecimal rt88 = rt57.subtract(uso43);
        BigDecimal rt89 = rt88.multiply(ALIQUOTA).setScale(0, RoundingMode.HALF_UP);
        BigDecimal eccedenza = rt45 == null ? BigDecimal.ZERO : rt45.setScale(0, RoundingMode.HALF_UP).max(BigDecimal.ZERO);
        BigDecimal uso45 = eccedenza.min(rt89);
        BigDecimal rt90 = rt89.subtract(uso45);
        BigDecimal credito = eccedenza.subtract(uso45);
        return new Righi(anno, rt57, uso43, rt88, rt89, uso45, rt90, credito, "");
    }

    /**
     * La provenienza di una minusvalenza dopo che l'utente l'ha corretta: scritta a mano se ha cambiato un importo, una sua risposta se ha
     * tolto l'indicazione in dichiarazione, altrimenti quella di prima. Conta perché di una minusvalenza letta dalla dichiarazione e non
     * ancora confermata il programma chiede la conferma, di una scritta o risposta dall'utente no.
     */
    static String ProvenienzaDopoModifica(Minusvalenza prima, BigDecimal realizzata, BigDecimal riportabile, boolean indicata) {
        if (prima.realizzata().compareTo(realizzata) != 0 || prima.riportabile().compareTo(riportabile) != 0) return PROVENIENZA_MANUALE;
        return prima.indicata() && !indicata ? PROVENIENZA_RISPOSTA : prima.provenienza();
    }

    /**
     * Il modulo dell'anno ha la colonna 2 del rigo RT112 (T112 nel 730), «la parte dell'eccedenza compensata» con il modello F24? C'è solo
     * in quello dell'anno d'imposta 2024 (istruzioni Redditi PF 2025 e 730/2025): il 2023 non ha il rigo e dal 2025 la colonna non c'è
     * più (istruzioni Redditi PF 2026 e 730/2026).
     */
    public static boolean HaRt112Colonna2(int anno) {
        return anno == 2024;
    }

    /**
     * Quanto credito dell'anno prima si può usare in RT45: RT112 colonna 1 meno la colonna 2, negli anni in cui la colonna 2 esiste. Il
     * residuo della colonna 3 è poi la stessa differenza meno RT45, come nelle istruzioni.
     *
     * @param rt45 il credito scritto dall'utente per intero (RT112 colonna 1), {@code null} se non c'è
     * @param colonna2 la parte compensata con il modello F24, {@code null} se non è stata detta e vale zero
     * @return {@code null} se {@code rt45} è {@code null}
     */
    public static BigDecimal EccedenzaDisponibile(int anno, BigDecimal rt45, BigDecimal colonna2) {
        if (rt45 == null || colonna2 == null || !HaRt112Colonna2(anno)) return rt45;
        return rt45.subtract(colonna2).max(BigDecimal.ZERO);
    }

    /** Che cosa fare della parte del credito già compensata con il modello F24, per le proposte dell'RT45 di un anno. */
    static String NotaCompensazione(int anno) {
        return "Se una parte è già stata compensata con il modello F24 la proposta non la toglie: "
                + (HaRt112Colonna2(anno) ? "per il " + anno + " si scrive a parte, in RT112 colonna 2."
                : "nel modulo del " + anno + " il rigo RT112 non ha la colonna per indicarla, e in quel caso l'importo è da riscontrare.");
    }

    /** I righi di un anno e l'uso del rigo delle minusvalenze degli anni prima che era già registrato (zero se non c'è). */
    public record RighiDelloAnno(Righi righi, BigDecimal usoRegistrato) {
    }

    /**
     * I righi dell'imposta di un anno a partire dai riporti registrati: per il rigo delle minusvalenze degli anni prima vale l'uso già
     * registrato, se c'è, altrimenti quello proposto. È la stessa regola per l'anno scelto nella scheda e per l'anno prima da cui si
     * ricava l'eccedenza.
     *
     * @param criptoNelGruppo   il risultato cripto che agisce nel gruppo cripto, {@code null} se l'anno non ce l'ha
     * @param criptoArchiviato  il risultato archiviato dell'anno, per capire se quello scritto è l'archiviato o uno cambiato a mano
     * @param corrispettiviCosti {@code {corrispettivi, costi}} archiviati, {@code null} dove non ci sono
     */
    public static RighiDelloAnno CalcolaRighiDelloAnno(int anno, BigDecimal criptoNelGruppo, BigDecimal criptoArchiviato,
            BigDecimal[] corrispettiviCosti, List<Minusvalenza> minus, List<Utilizzo> utilizzi, BigDecimal rt45) {
        Proposta cripto = Proponi(Gruppo.CRIPTO, anno, criptoNelGruppo, minus, utilizzi);
        BigDecimal registrato = BigDecimal.ZERO;
        for (Utilizzo u : utilizzi) {
            if (u.anno() != anno) continue;
            for (Minusvalenza m : minus) {
                if (m.id() == u.minusId() && m.gruppo() == Gruppo.CRIPTO) registrato = registrato.add(u.importo());
            }
        }
        BigDecimal rt43 = registrato.signum() > 0 ? registrato : cripto.totale();
        //Il risultato dei righi si rifà come lo stampa il quadro (corrispettivi e costi arrotondati ciascuno), se è quello archiviato e non uno scritto a mano
        BigDecimal nettoRighi = criptoNelGruppo;
        if (corrispettiviCosti != null && criptoNelGruppo != null
                && criptoNelGruppo.compareTo(criptoArchiviato == null ? BigDecimal.valueOf(Long.MIN_VALUE) : criptoArchiviato) == 0) {
            nettoRighi = NettoArrotondato(corrispettiviCosti[0], corrispettiviCosti[1]);
        }
        return new RighiDelloAnno(CalcolaRighi(anno, nettoRighi, rt43, rt45), registrato);
    }

    /**
     * Cosa propone la scheda per l'eccedenza d'imposta dell'anno (RT45).
     *
     * @param daConfermare {@code true} se il T/RT dell'anno prima non è una dichiarazione definitiva
     */
    public record PropostaRt45(BigDecimal importo, boolean daConfermare, String nota) {
    }

    /**
     * Gli utilizzi di un anno come li propongono le proposte dei due gruppi: uno per ogni minusvalenza di cui si usa una parte.
     *
     * @return gli utilizzi, con id zero
     */
    public static List<Utilizzo> UtilizziDa(int anno, Proposta... proposte) {
        List<Utilizzo> nuovi = new ArrayList<>();
        for (Proposta proposta : proposte) {
            if (proposta == null) continue;
            for (RigoProposta r : proposta.righe()) {
                if (r.daUsare().signum() > 0) nuovi.add(new Utilizzo(0, r.minus().id(), anno, r.daUsare(), ""));
            }
        }
        return nuovi;
    }

    /**
     * La proposta per RT45 senza la parte chiesta a rimborso: vedi {@link #ProponiRt45(int, List, List, List, BigDecimal, BigDecimal)}.
     */
    public static PropostaRt45 ProponiRt45(int anno, List<Dichiarazioni.Dichiarazione> elenco, List<Minusvalenza> minus,
            List<Utilizzo> utilizzi, BigDecimal rt45DellAnnoPrima) {
        return ProponiRt45(anno, elenco, minus, utilizzi, rt45DellAnnoPrima, null);
    }

    /** Il minimo che si può chiedere a rimborso nel rigo RX21 colonna 4, per le istruzioni del quadro RX. */
    public static final BigDecimal MINIMO_RIMBORSO = new BigDecimal("12");

    /**
     * La proposta per RT45 di un anno: il credito residuo del rigo RT112 colonna 3 dell'anno prima, cioè l'eccedenza che l'anno prima non
     * ha trovato abbastanza imposta da coprire, meno la parte chiesta a rimborso nel rigo RX21 colonna 4 di quell'anno (nell'RT112 colonna 1
     * dell'anno dopo entra solo quanto stava nella colonna 5). Una parte già compensata con il modello F24 non si toglie: per il 2024 va in
     * RT112 colonna 2 ({@link #HaRt112Colonna2}), dal 2025 l'RT112 non ha più quella colonna e la proposta resta da riscontrare. Il
     * programma non conta un versamento in eccedenza rispetto all'RT90.
     *
     * @param rt45DellAnnoPrima il credito che l'anno prima poteva usare ({@link #EccedenzaDisponibile}), {@code null} se non c'è
     * @param rimborsoDellAnnoPrima l'RX21 colonna 4 dell'anno prima, {@code null} se non è stato detto
     */
    public static PropostaRt45 ProponiRt45(int anno, List<Dichiarazioni.Dichiarazione> elenco, List<Minusvalenza> minus,
            List<Utilizzo> utilizzi, BigDecimal rt45DellAnnoPrima, BigDecimal rimborsoDellAnnoPrima) {
        int prima = anno - 1;
        if (prima < PRIMO_ANNO_CRIPTO) {
            return new PropostaRt45(null, false, "Il " + PRIMO_ANNO_CRIPTO + " è il primo anno dell'imposta sostitutiva sulle cripto-attività: non c'è un anno prima da cui partire.");
        }
        if (prima > ULTIMO_ANNO_ALIQUOTA_UNICA) {
            return new PropostaRt45(null, false, "Dal 2026 le aliquote sono due: la scheda non ricava l'eccedenza.");
        }
        Dichiarazioni.Dichiarazione rt = Principale_Versamenti.Scegli(elenco, Dichiarazioni.Famiglia.RT, prima);
        BigDecimal archiviato = NettoArchiviato(elenco, prima);
        if (rt == null || archiviato == null) {
            return new PropostaRt45(null, false, "Manca il T/RT archiviato del " + prima + ": l'RT45 va scritto a mano.");
        }
        BigDecimal criptoNelGruppo = GruppoDelRisultatoCripto(prima) == Gruppo.CRIPTO ? archiviato : null;
        Righi r = CalcolaRighiDelloAnno(prima, criptoNelGruppo, archiviato, CorrispettiviECostiArchiviati(elenco, prima), minus, utilizzi,
                rt45DellAnnoPrima).righi();
        if (r.rt90() == null) {
            return new PropostaRt45(null, false, r.nota());
        }
        BigDecimal credito = r.creditoRt112();
        BigDecimal importo = rimborsoDellAnnoPrima == null ? credito : credito.subtract(rimborsoDellAnnoPrima).max(BigDecimal.ZERO);
        String nota = "Nel T/RT " + prima + " (" + (rt.Definitiva ? "presentata" : "bozza") + ") l'eccedenza non usata è di " + credito.toPlainString()
                + " euro, in " + Nomi(prima).credito() + "."
                + (rimborsoDellAnnoPrima == null
                        ? " Il programma non sa se ne hai chiesto una parte a rimborso nel rigo RX21 colonna 4: quella parte non si riporta."
                        : " Dell'eccedenza " + rimborsoDellAnnoPrima.toPlainString() + " euro sono stati chiesti a rimborso nel rigo RX21 colonna 4 e non si riportano.")
                + " " + NotaCompensazione(anno)
                + " Non conta un versamento in eccedenza rispetto all'RT90."
                + (rt.Definitiva ? "" : " Quella non è una dichiarazione presentata.");
        return new PropostaRt45(importo, !rt.Definitiva, nota);
    }

    // =================================================================================================
    // DALLE DICHIARAZIONI ARCHIVIATE
    // =================================================================================================
    /**
     * Il risultato netto delle cripto-attività di un anno come sta nella dichiarazione T/RT archiviata (la definitiva se c'è, altrimenti
     * la più recente): è il valore stampato, quindi tiene conto di quello che il quadro ha già azzerato.
     *
     * @return {@code null} se per quell'anno non c'è una dichiarazione RT o il totale non è un numero
     */
    public static BigDecimal NettoArchiviato(List<Dichiarazioni.Dichiarazione> elenco, int anno) {
        Dichiarazioni.Dichiarazione d = Principale_Versamenti.Scegli(elenco, Dichiarazioni.Famiglia.RT, anno);
        return d == null ? null : Principale_Versamenti.Numero(d.Totali.get(Principale_Dichiarazioni.TOT_RT_PLUS));
    }

    /**
     * I corrispettivi e i costi di un anno come stanno nella dichiarazione T/RT archiviata, per rifare il risultato con lo stesso arrotondamento
     * del quadro.
     *
     * @return {@code {corrispettivi, costi}}, {@code null} se per quell'anno non ci sono entrambi
     */
    public static BigDecimal[] CorrispettiviECostiArchiviati(List<Dichiarazioni.Dichiarazione> elenco, int anno) {
        Dichiarazioni.Dichiarazione d = Principale_Versamenti.Scegli(elenco, Dichiarazioni.Famiglia.RT, anno);
        if (d == null) return null;
        BigDecimal c = Principale_Versamenti.Numero(d.Totali.get(Principale_Dichiarazioni.TOT_RT_CORRISPETTIVI));
        BigDecimal k = Principale_Versamenti.Numero(d.Totali.get(Principale_Dichiarazioni.TOT_RT_COSTI));
        return c == null || k == null ? null : new BigDecimal[]{c, k};
    }

    /**
     * Il risultato dei derivati di un anno come sta nella dichiarazione T/RT archiviata: il totale c'è solo se l'anno ne ha.
     *
     * @return {@code null} se non c'è (anno senza derivati o dichiarazione vecchia)
     */
    public static BigDecimal DerivatiArchiviati(List<Dichiarazioni.Dichiarazione> elenco, int anno) {
        Dichiarazioni.Dichiarazione d = Principale_Versamenti.Scegli(elenco, Dichiarazioni.Famiglia.RT, anno);
        return d == null ? null : Principale_Versamenti.Numero(d.Totali.get(Principale_Dichiarazioni.TOT_RT_DER_RISULTATO));
    }

    /**
     * Le minusvalenze degli anni in cui la dichiarazione RT archiviata chiude in perdita, per gli anni e i gruppi che il registro non ha
     * ancora: le cripto dal 2023 nel gruppo cripto, le cripto fino al 2022 e i derivati (insieme alle cripto fino al 2022) nel gruppo
     * finanziario. Una minusvalenza si considera indicata in dichiarazione se la dichiarazione è segnata definitiva (presentata): in tutti
     * gli altri casi resta da confermare.
     *
     * @param registrate le minusvalenze già nel registro (non si ripropone un anno e un gruppo che ci sono)
     * @return le nuove minusvalenze, con id zero
     */
    public static List<Minusvalenza> DaDichiarazioni(List<Dichiarazioni.Dichiarazione> elenco, List<Minusvalenza> registrate) {
        List<Minusvalenza> nuove = new ArrayList<>();
        java.util.TreeSet<Integer> anni = new java.util.TreeSet<>();
        for (Dichiarazioni.Dichiarazione d : elenco) {
            if (d.Fam != Dichiarazioni.Famiglia.RT) continue;
            try {
                anni.add(Integer.parseInt(d.Anno.trim()));
            } catch (NumberFormatException e) {
                // anno illeggibile: non è una dichiarazione che si possa leggere
            }
        }
        for (int anno : anni) {
            if (anno < ANNO_MINIMO) continue;
            Dichiarazioni.Dichiarazione d = Principale_Versamenti.Scegli(elenco, Dichiarazioni.Famiglia.RT, anno);
            if (d == null) continue;
            BigDecimal cripto = Principale_Versamenti.Numero(d.Totali.get(Principale_Dichiarazioni.TOT_RT_PLUS));
            BigDecimal derivati = Principale_Versamenti.Numero(d.Totali.get(Principale_Dichiarazioni.TOT_RT_DER_RISULTATO));
            BigDecimal nettoCripto = anno >= PRIMO_ANNO_CRIPTO ? cripto : null;
            BigDecimal nettoFinanziario = NettoFinanziario(anno, cripto, derivati, null);
            //Fino al 2022 una perdita cripto conta solo se la giacenza ha superato i 51.645,69 euro: se la dichiarazione dice che non si è potuto
            //verificare, la minusvalenza resta da confermare anche se la dichiarazione è definitiva
            boolean sogliaNonVerificata = anno < PRIMO_ANNO_CRIPTO && cripto != null && cripto.signum() < 0 && SogliaNonVerificata(d.Errori);
            Aggiungi(nuove, registrate, Gruppo.CRIPTO, anno, nettoCripto, d.Definitiva, "");
            Aggiungi(nuove, registrate, Gruppo.FINANZIARIO, anno, nettoFinanziario, d.Definitiva && !sogliaNonVerificata,
                    anno < PRIMO_ANNO_CRIPTO && cripto != null && cripto.signum() < 0 ? NOTA_SOGLIA : "");
        }
        return nuove;
    }

    /** La nota delle perdite cripto fino al 2022: la soglia dei 51.645,69 euro decide se la perdita esiste. */
    static final String NOTA_SOGLIA = "Fino al 2022 una perdita cripto conta solo se la giacenza ha superato 51.645,69 euro per sette giorni lavorativi continui.";

    private static boolean SogliaNonVerificata(String errori) {
        String e = errori == null ? "" : errori.toLowerCase();
        return e.contains("51.645,69") && e.contains("non verificabile");
    }

    private static void Aggiungi(List<Minusvalenza> nuove, List<Minusvalenza> registrate, Gruppo gruppo, int anno, BigDecimal netto, boolean indicata, String nota) {
        if (netto == null || netto.signum() >= 0) return;
        if (registrate.stream().anyMatch(m -> m.gruppo() == gruppo && m.origine() == anno)) return;
        nuove.add(new Minusvalenza(0, gruppo, anno, netto.negate(), Riportabile(gruppo, anno, netto), indicata, PROVENIENZA_DICHIARAZIONE, nota));
    }
}
