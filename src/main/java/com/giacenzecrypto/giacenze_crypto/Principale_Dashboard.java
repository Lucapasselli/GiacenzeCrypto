package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Logica della scheda <i>Dashboard</i>: un riepilogo <b>per anno</b> dei risultati che il motore ha già scritto nelle righe
 * dei movimenti. Non ricalcola niente e non prende nessuna decisione fiscale: somma i campi come li somma la tabella dei
 * movimenti ({@link Principale_PlusvalenzeAliquote#Totali}), quindi i numeri sono gli stessi dei tre riquadri della scheda
 * <i>Transazioni Crypto</i> con l'anno intero selezionato.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li><b>È informativo</b>: il quadro RT ha la sua elaborazione (soglia ante 2023, compensazioni, derivati con il conto), che
 * qui non si conosce. Il testo della scheda lo dice, e nessuno scrive questi totali nell'archivio delle dichiarazioni.</li>
 * <li><b>I derivati stanno a parte</b>: il risultato c-quater è in {@code [46]} e non va mai sommato alla plusvalenza
 * cripto ({@code v[19]}). La colonna è la stessa regola del quadro RT ({@link Principale_RT_Derivati#Calcola}).</li>
 * <li>Plusvalenze e minusvalenze sono la parte positiva e quella negativa di {@code v[19]} <b>riga per riga</b>, non il
 * segno del totale: un anno con più cessioni in guadagno e altre in perdita mostra entrambe.</li>
 * <li><b>Capitale investito e capitale a rischio</b> ({@link Capitale}): euro entrati dall'esterno (depositi FIAT e acquisti diretti con
 * carta o contanti) contro euro usciti o spesi (prelievi FIAT, cashout e spese con carta), <b>commissioni escluse</b>. Informativo, mai nel
 * motore né nel golden master. Regola di riga in {@link #Flusso}.</li>
 * <li>L'anno è quello di {@code v[1]}: i movimenti senza data leggibile non entrano in nessun anno e sono contati a parte
 * ({@link Riepilogo#senzaData}), perché la somma delle righe annuali deve restare quella del totale.</li>
 * </ul>
 * Solo logica: nessun Swing, quello che serve arriva dai parametri. Il pannello è {@link GUI_Dashboard}.
 */
final class Principale_Dashboard {

    private Principale_Dashboard() {}

    /**
     * Un anno.
     *
     * @param anno l'anno (0 per la riga del totale storico)
     * @param movimenti quante righe del registro (comprese le generate)
     * @param wallet quante coppie exchange/wallet distinte
     * @param documenti quanti documenti di origine o di supporto distinti
     * @param costi costi di carico delle righe con effetto sul riepilogo ({@code v[33]} = S)
     * @param corrispettivi corrispettivi delle stesse righe
     * @param plusvalenze somma delle sole {@code v[19]} positive
     * @param minusvalenze somma delle sole {@code v[19]} negative, con il segno (zero o negativa)
     * @param derivati risultato dei derivati dell'anno (c-quater), {@code null} se l'anno non ne ha
     * @param dichiarazioni le dichiarazioni archiviate per l'anno, già scritte per l'utente (vuoto se non ce ne sono)
     * @param errori gli errori dell'anno che si riconoscono dalle righe (gli altri sono solo globali, vedi {@link ErroriAnno})
     * @param capitale il capitale investito e i cashout dell'anno e fino a fine anno (vedi {@link Capitale})
     */
    record RigaAnno(int anno, int movimenti, int wallet, int documenti, BigDecimal costi, BigDecimal corrispettivi,
            BigDecimal plusvalenze, BigDecimal minusvalenze, BigDecimal derivati, String dichiarazioni, ErroriAnno errori,
            Capitale capitale) {

        /** La plusvalenza netta cripto: è la somma di {@code v[19]}, la stessa del riquadro della tabella. */
        BigDecimal netto() {
            return plusvalenze.add(minusvalenze);
        }
    }

    /**
     * Gli errori che stanno <b>nella riga</b> del movimento e quindi si possono attribuire a un anno: gli stessi tre contatori del pulsante
     * <i>Errori</i> calcolati dal ciclo di caricamento ({@link Principale_Errori#NonClassificato}, {@link Principale_Errori#SenzaPrezzo},
     * {@link Principale_Errori#LifoMancante}). Giacenze negative, movimenti collegati e trasferimenti senza collegamento nascono da controlli
     * sull'intero registro e restano solo nel totale del pulsante.
     */
    record ErroriAnno(int nonClassificati, int senzaPrezzo, int lifoMancante) {
        int totale() {
            return nonClassificati + senzaPrezzo + lifoMancante;
        }
    }

    /**
     * Quanto capitale è entrato e quanto è uscito, in euro, <b>commissioni escluse</b>.
     *
     * @param investito euro entrati nell'anno: depositi FIAT e acquisti diretti ({@code DAC}), esclusi i giroconti fra propri wallet
     * @param cashout euro usciti o spesi nell'anno: prelievi FIAT e {@code PCO} (cashout, spese con carta), meno i rimborsi carta
     * @param investitoCumulato investito dall'inizio del registro a fine anno (per il totale storico è il totale)
     * @param cashoutCumulato cashout dall'inizio del registro a fine anno
     * @param prelieviNonClassificati prelievi cripto senza classificazione dell'anno, <b>non inclusi</b>: potrebbero essere spese
     * @param valorePrelieviNonClassificati il loro valore in euro
     * @param depositiNonClassificati depositi cripto senza classificazione dell'anno, <b>non inclusi</b>: potrebbero essere acquisti
     * @param valoreDepositiNonClassificati il loro valore in euro
     */
    record Capitale(BigDecimal investito, BigDecimal cashout, BigDecimal investitoCumulato, BigDecimal cashoutCumulato,
            int prelieviNonClassificati, BigDecimal valorePrelieviNonClassificati,
            int depositiNonClassificati, BigDecimal valoreDepositiNonClassificati) {

        /** Investito meno cashout dell'anno: negativo se è uscito più di quanto è entrato. */
        BigDecimal nettoAnno() {
            return investito.subtract(cashout);
        }

        /** Il capitale ancora a rischio a fine anno: investito meno cashout dall'inizio, mai sotto zero. */
        BigDecimal aRischio() {
            return investitoCumulato.subtract(cashoutCumulato).max(BigDecimal.ZERO);
        }

        /** Quanto si è già recuperato oltre l'investito (zero finché il capitale non è rientrato del tutto). */
        BigDecimal oltreInvestito() {
            return cashoutCumulato.subtract(investitoCumulato).max(BigDecimal.ZERO);
        }

        int nonClassificati() {
            return prelieviNonClassificati + depositiNonClassificati;
        }
    }

    /** I depositi e prelievi cripto non classificati che il capitale non ha potuto contare. */
    record NonInclusi(int prelievi, BigDecimal valorePrelievi, int depositi, BigDecimal valoreDepositi) {
        int totale() {
            return prelievi + depositi;
        }

        /** @return il testo per la scheda ({@code null} se non c'è niente da dire) */
        String Testo() {
            if (totale() == 0) return null;
            StringBuilder sb = new StringBuilder("Non inclusi, da classificare: ");
            if (prelievi > 0) sb.append(prelievi).append(prelievi == 1 ? " prelievo " : " prelievi ").append(Euro(valorePrelievi));
            if (prelievi > 0 && depositi > 0) sb.append(" · ");
            if (depositi > 0) sb.append(depositi).append(depositi == 1 ? " deposito " : " depositi ").append(Euro(valoreDepositi));
            return sb.toString();
        }
    }

    /** I non classificati dal primo anno fino a {@code anno} compreso, gli stessi anni del capitale cumulato (0 = tutti). */
    static NonInclusi NonInclusiFinoAnno(Riepilogo riepilogo, int anno) {
        int prelievi = 0;
        int depositi = 0;
        BigDecimal valorePrelievi = BigDecimal.ZERO;
        BigDecimal valoreDepositi = BigDecimal.ZERO;
        for (RigaAnno r : riepilogo.anni()) {
            if (anno != 0 && r.anno() > anno) continue;
            prelievi += r.capitale().prelieviNonClassificati();
            valorePrelievi = valorePrelievi.add(r.capitale().valorePrelieviNonClassificati());
            depositi += r.capitale().depositiNonClassificati();
            valoreDepositi = valoreDepositi.add(r.capitale().valoreDepositiNonClassificati());
        }
        return new NonInclusi(prelievi, valorePrelievi, depositi, valoreDepositi);
    }

    /**
     * Le righe annuali (dall'anno più vecchio al più recente), il totale storico, le righe senza data e i movimenti da cui è stato
     * calcolato: l'elenco di una scheda ({@link #Righe}) si ricava da quelli, quindi somma sempre al numero della scheda.
     */
    record Riepilogo(List<RigaAnno> anni, RigaAnno totale, int senzaData, List<String[]> movimenti, List<Mese> mesi) {
        RigaAnno anno(int anno) {
            return anni.stream().filter(r -> r.anno() == anno).findFirst().orElse(null);
        }

        /** Le righe che compongono una scheda in un anno (0 = tutti gli anni), vedi {@link Principale_Dashboard#Righe}. */
        List<Contributo> Righe(Voce voce, int anno) {
            return Principale_Dashboard.Righe(movimenti, anno, voce);
        }

        /** Le righe che compongono una voce in un mese. */
        List<Contributo> Righe(Voce voce, YearMonth mese) {
            return Principale_Dashboard.Righe(movimenti, mese, voce);
        }
    }

    /**
     * I totali di un mese, con la stessa regola di riga delle schede ({@link #Contributo}): il grafico dell'andamento li legge, e la somma
     * dei mesi di un anno è il numero della scheda di quell'anno.
     *
     * @param investito euro entrati nel mese (scheda <i>Capitale investito</i>)
     * @param cashout euro usciti o spesi nel mese (scheda <i>Cashout e spese</i>)
     * @param netto plusvalenza netta cripto del mese
     */
    record Mese(YearMonth mese, BigDecimal investito, BigDecimal cashout, BigDecimal netto) {
        static Mese Vuoto(YearMonth mese) {
            return new Mese(mese, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
    }

    /** Il capitale cumulato dal primo mese del registro alla fine di un mese: i punti del grafico del capitale. */
    record PuntoCapitale(YearMonth mese, BigDecimal investito, BigDecimal cashout) {
        /** Investito meno cashout, mai sotto zero: la stessa regola della scheda <i>Capitale a rischio</i>. */
        BigDecimal aRischio() {
            return investito.subtract(cashout).max(BigDecimal.ZERO);
        }
    }

    /**
     * Un mese per ogni mese dal primo all'ultimo movimento con una data leggibile, compresi i mesi senza movimenti (a zero): il grafico
     * non salta i mesi vuoti.
     */
    static List<Mese> Mesi(Collection<String[]> movimenti) {
        TreeMap<YearMonth, BigDecimal[]> somme = new TreeMap<>();
        for (String[] v : movimenti) {
            if (v == null || v.length <= 33) continue;
            YearMonth m = MeseDi(v[1]);
            if (m == null) continue;
            BigDecimal[] s = somme.computeIfAbsent(m, k -> new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            s[0] = s[0].add(ContributoOZero(Voce.INVESTITO, v));
            s[1] = s[1].add(ContributoOZero(Voce.CASHOUT, v));
            s[2] = s[2].add(ContributoOZero(Voce.NETTO, v));
        }
        List<Mese> mesi = new ArrayList<>();
        if (somme.isEmpty()) return mesi;
        for (YearMonth m = somme.firstKey(); !m.isAfter(somme.lastKey()); m = m.plusMonths(1)) {
            BigDecimal[] s = somme.get(m);
            mesi.add(s == null ? Mese.Vuoto(m) : new Mese(m, s[0], s[1], s[2]));
        }
        return mesi;
    }

    /** Il capitale investito, il cashout e il capitale a rischio cumulati, mese per mese. */
    static List<PuntoCapitale> CapitaleNelTempo(List<Mese> mesi) {
        List<PuntoCapitale> punti = new ArrayList<>();
        BigDecimal investito = BigDecimal.ZERO;
        BigDecimal cashout = BigDecimal.ZERO;
        for (Mese m : mesi) {
            investito = investito.add(m.investito());
            cashout = cashout.add(m.cashout());
            punti.add(new PuntoCapitale(m.mese(), investito, cashout));
        }
        return punti;
    }

    /**
     * I dodici mesi di un anno, da gennaio a dicembre anche dove il registro non arriva (a zero); per {@code anno} = 0 tutti i mesi del
     * registro.
     */
    static List<Mese> MesiDellAnno(List<Mese> mesi, int anno) {
        if (anno == 0) return mesi;
        java.util.Map<YearMonth, Mese> perMese = new java.util.HashMap<>();
        for (Mese m : mesi) perMese.put(m.mese(), m);
        List<Mese> anno12 = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            YearMonth m = YearMonth.of(anno, i);
            anno12.add(perMese.getOrDefault(m, Mese.Vuoto(m)));
        }
        return anno12;
    }

    /** @return il mese di una data {@code yyyy-MM-dd...}, {@code null} se non è leggibile (come {@link #Anno}) */
    static YearMonth MeseDi(String data) {
        if (Anno(data) <= 0) return null;
        try {
            return YearMonth.of(Integer.parseInt(data.substring(0, 4)), Integer.parseInt(data.substring(5, 7)));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * Le schede che si aprono nell'elenco dei movimenti che le compongono. Il numero della scheda è la somma dei {@link #Contributo} delle
     * righe dell'anno, e i totali di {@link #Calcola} passano dalla stessa funzione: la regola è scritta una volta sola.
     */
    enum Voce {
        COSTI("Costi di carico", "Le righe con effetto sul riepilogo (le cessioni).\nL'importo è il costo di carico della riga."),
        CORRISPETTIVI("Corrispettivi", "Le righe con effetto sul riepilogo (le cessioni).\nL'importo è il corrispettivo della riga."),
        NETTO("Plusvalenza netta cripto", "Le righe con una plusvalenza o una minusvalenza.\nL'importo è il risultato della riga, "
                + "con il segno."),
        PLUSVALENZE("Plusvalenze", "Le righe in guadagno.\nL'importo è la plusvalenza della riga."),
        MINUSVALENZE("Minusvalenze", "Le righe in perdita.\nL'importo è la minusvalenza della riga, con il segno."),
        INVESTITO("Capitale investito", "Depositi FIAT e acquisti diretti con carta o contanti, senza i giroconti fra propri wallet.\n"
                + "L'importo è il valore in euro della riga.\nNon è un dato fiscale."),
        CASHOUT("Cashout e spese", "Prelievi FIAT, cashout e spese con carta, senza le commissioni.\nUn rimborso su carta ha l'importo "
                + "negativo perché toglie dal totale.\nNon è un dato fiscale."),
        CAPITALE_NETTO("Capitale entrato e uscito", "Gli euro entrati dall'esterno (importo positivo: depositi FIAT e acquisti diretti) "
                + "e quelli usciti o spesi (importo negativo: prelievi FIAT, cashout e spese con carta).\nCommissioni e giroconti fra propri "
                + "wallet esclusi.\nIl totale è investito meno cashout.\nNon è un dato fiscale."),
        DERIVATI("Redditi da derivati", "Le righe con un risultato dei derivati, che non entra mai nella plusvalenza cripto.\nL'importo è il "
                + "risultato della riga, con il segno.\nCome nel quadro RT, il totale arrotonda ai centesimi i positivi e i negativi di ogni "
                + "anno, quindi può differire di un centesimo dalla somma delle righe.");

        final String titolo;
        final String spiegazione;

        Voce(String titolo, String spiegazione) {
            this.titolo = titolo;
            this.spiegazione = spiegazione;
        }
    }

    /** Una riga dell'elenco di una scheda: il movimento e quanto pesa sul numero della scheda. */
    record Contributo(String[] v, BigDecimal importo) {
    }

    /**
     * Quanto una riga pesa su una scheda: {@code null} se la riga non ne fa parte. È la regola dei totali (vedi {@link #Aggiungi}):
     * <ul>
     * <li>costi e corrispettivi: le righe con {@code v[33]} = S, anche con importo zero ({@code v[16]} e {@link Prestiti#CorrispettivoFiscale});</li>
     * <li>plusvalenze, minusvalenze, netto: la parte positiva, quella negativa, o tutto {@code v[19]} se diverso da zero;</li>
     * <li>capitale investito e cashout: la regola di {@link #Flusso}, solo le righe che muovono il totale.</li>
     * </ul>
     */
    static BigDecimal Contributo(Voce voce, String[] v) {
        if (v == null || v.length <= 33) return null;
        switch (voce) {
            case COSTI:
                return "S".equals(v[33]) ? NumeroOZero(DeduzioneCommissioni.CostoFiscale(v)) : null;
            case CORRISPETTIVI:
                //Restituzioni e liquidazioni dei prestiti: il corrispettivo e' il valore del prestito, non v[15] (Prestiti)
                return "S".equals(v[33]) ? NumeroOZero(Prestiti.CorrispettivoFiscale(v)) : null;
            case NETTO:
            case PLUSVALENZE:
            case MINUSVALENZE: {
                if (!Funzioni.isNumeric(v[19], false)) return null;
                BigDecimal p = new BigDecimal(v[19]);
                if (p.signum() == 0) return null;
                if (voce == Voce.PLUSVALENZE) return p.signum() > 0 ? p : null;
                if (voce == Voce.MINUSVALENZE) return p.signum() < 0 ? p : null;
                return p;
            }
            case INVESTITO: {
                BigDecimal i = Flusso(v).investito();
                return i.signum() != 0 ? i : null;
            }
            case CASHOUT: {
                BigDecimal c = Flusso(v).cashout();
                return c.signum() != 0 ? c : null;
            }
            case DERIVATI: {
                //La stessa condizione di Principale_RT_Derivati.Calcola, che fa il numero della scheda
                BigDecimal r = Derivati.Risultato(v);
                return r != null && r.signum() != 0 ? r : null;
            }
            case CAPITALE_NETTO: {
                Flusso f = Flusso(v);
                BigDecimal n = f.investito().subtract(f.cashout());
                return f.investito().signum() != 0 || f.cashout().signum() != 0 ? n : null;
            }
            default:
                return null;
        }
    }

    private static BigDecimal ContributoOZero(Voce voce, String[] v) {
        BigDecimal c = Contributo(voce, v);
        return c == null ? BigDecimal.ZERO : c;
    }

    /**
     * Le righe che compongono una scheda, in ordine di ID (cioè di data). Le righe senza data leggibile non sono in nessun anno, nemmeno
     * nel totale storico, come nei totali.
     *
     * @param anno l'anno, 0 per tutti gli anni
     */
    static List<Contributo> Righe(Collection<String[]> movimenti, int anno, Voce voce) {
        return Righe(movimenti, voce, v -> {
            int a = Anno(v[1]);
            return a > 0 && (anno == 0 || a == anno);
        });
    }

    /** Le righe che compongono una voce in un mese, in ordine di ID. */
    static List<Contributo> Righe(Collection<String[]> movimenti, YearMonth mese, Voce voce) {
        return Righe(movimenti, voce, v -> mese.equals(MeseDi(v[1])));
    }

    private static List<Contributo> Righe(Collection<String[]> movimenti, Voce voce, java.util.function.Predicate<String[]> periodo) {
        List<Contributo> righe = new ArrayList<>();
        for (String[] v : movimenti) {
            if (v == null || v.length <= 33 || !periodo.test(v)) continue;
            BigDecimal c = Contributo(voce, v);
            if (c != null) righe.add(new Contributo(v, c));
        }
        righe.sort(java.util.Comparator.comparing(c -> c.v()[0] == null ? "" : c.v()[0]));
        return righe;
    }

    /** @return la somma degli importi di un elenco: è il numero della scheda (per i derivati vedi {@link #Totale(Voce, List)}) */
    static BigDecimal Totale(List<Contributo> righe) {
        BigDecimal t = BigDecimal.ZERO;
        for (Contributo c : righe) t = t.add(c.importo());
        return t;
    }

    /**
     * Il numero della scheda di una voce dalle sue righe. Per i derivati è la regola del quadro RT ({@link Principale_RT_Derivati#Calcola}),
     * anno per anno: positivi e negativi arrotondati ai centesimi separatamente, poi sottratti. Così l'elenco del totale storico torna
     * al centesimo con la scheda, che è la somma dei risultati annuali.
     */
    static BigDecimal Totale(Voce voce, List<Contributo> righe) {
        if (voce != Voce.DERIVATI) return Totale(righe);
        Map<Integer, List<String[]>> perAnno = new TreeMap<>();
        for (Contributo c : righe) perAnno.computeIfAbsent(Anno(c.v()[1]), k -> new ArrayList<>()).add(c.v());
        BigDecimal t = BigDecimal.ZERO;
        for (Map.Entry<Integer, List<String[]>> e : perAnno.entrySet()) {
            t = t.add(Principale_RT_Derivati.Calcola(Integer.toString(e.getKey()), e.getValue()).risultatoCentesimi());
        }
        return t;
    }

    /** Raccoglie le righe di un anno. */
    private static final class Accumulo {
        int movimenti;
        int nonClassificati;
        int senzaPrezzo;
        int lifoMancante;
        BigDecimal costi = BigDecimal.ZERO;
        BigDecimal corrispettivi = BigDecimal.ZERO;
        BigDecimal plus = BigDecimal.ZERO;
        BigDecimal minus = BigDecimal.ZERO;
        BigDecimal investito = BigDecimal.ZERO;
        BigDecimal cashout = BigDecimal.ZERO;
        int prelieviNC;
        BigDecimal valorePrelieviNC = BigDecimal.ZERO;
        int depositiNC;
        BigDecimal valoreDepositiNC = BigDecimal.ZERO;
        final Set<String> wallet = new HashSet<>();
        final Set<Integer> documenti = new HashSet<>();
        final List<String[]> righe = new ArrayList<>();
    }

    /**
     * @param movimenti il registro (l'ordine non conta)
     * @param dichiarazioniPerAnno per ogni anno il testo delle dichiarazioni archiviate, ad esempio {@code "RW definitiva · RT archiviata"}
     */
    static Riepilogo Calcola(Collection<String[]> movimenti, Map<Integer, String> dichiarazioniPerAnno) {
        Map<Integer, Accumulo> perAnno = new TreeMap<>();
        Accumulo storico = new Accumulo();
        int senzaData = 0;
        for (String[] v : movimenti) {
            if (v == null || v.length <= 33) continue;
            int anno = Anno(v[1]);
            if (anno <= 0) {
                senzaData++;
                continue;
            }
            Accumulo a = perAnno.computeIfAbsent(anno, k -> new Accumulo());
            Aggiungi(a, v);
            Aggiungi(storico, v);
        }
        List<RigaAnno> righe = new ArrayList<>();
        BigDecimal investitoFinora = BigDecimal.ZERO;
        BigDecimal cashoutFinora = BigDecimal.ZERO;
        for (Map.Entry<Integer, Accumulo> e : perAnno.entrySet()) {
            Accumulo a = e.getValue();
            Principale_RT_Derivati.Esito der = Principale_RT_Derivati.Calcola(Integer.toString(e.getKey()), a.righe);
            BigDecimal derivati = der.presente() ? der.risultatoCentesimi() : null;
            investitoFinora = investitoFinora.add(a.investito);
            cashoutFinora = cashoutFinora.add(a.cashout);
            righe.add(Riga(e.getKey(), a, derivati, dichiarazioniPerAnno.getOrDefault(e.getKey(), ""), investitoFinora, cashoutFinora));
        }
        BigDecimal derivatiTotali = null;
        for (RigaAnno r : righe) {
            if (r.derivati() != null) derivatiTotali = (derivatiTotali == null ? BigDecimal.ZERO : derivatiTotali).add(r.derivati());
        }
        return new Riepilogo(List.copyOf(righe), Riga(0, storico, derivatiTotali, "", storico.investito, storico.cashout), senzaData,
                java.util.Collections.unmodifiableList(new ArrayList<>(movimenti)), List.copyOf(Mesi(movimenti)));
    }

    private static RigaAnno Riga(int anno, Accumulo a, BigDecimal derivati, String dichiarazioni, BigDecimal investitoCumulato,
            BigDecimal cashoutCumulato) {
        return new RigaAnno(anno, a.movimenti, a.wallet.size(), a.documenti.size(), a.costi, a.corrispettivi, a.plus, a.minus,
                derivati, dichiarazioni, new ErroriAnno(a.nonClassificati, a.senzaPrezzo, a.lifoMancante),
                new Capitale(a.investito, a.cashout, investitoCumulato, cashoutCumulato, a.prelieviNC, a.valorePrelieviNC,
                        a.depositiNC, a.valoreDepositiNC));
    }

    /** Un movimento visto dal capitale: euro entrati dall'esterno e euro usciti (il cashout può essere negativo per un rimborso carta). */
    record Flusso(BigDecimal investito, BigDecimal cashout) {
        static final Flusso NESSUNO = new Flusso(BigDecimal.ZERO, BigDecimal.ZERO);
    }

    /**
     * La regola di riga del capitale investito, scritta una volta sola. Il valore in euro è sempre {@code v[15]}.
     * <ul>
     * <li><b>Investito</b>: {@code DF} (deposito FIAT) e {@code DC} con campo 18 {@code DAC} (acquisto con carta o contanti, senza gamba
     * FIAT nel registro). Gli {@code AC} non contano: sono pagati con euro già depositato e raddoppierebbero.</li>
     * <li><b>Cashout</b>: {@code PF} (prelievo FIAT, spesa con carta in FIAT) e {@code PC} con campo 18 {@code PCO} (cashout, spese con
     * carta). I rimborsi carta ({@code DF} «RIMBORSO SU CARTA», {@code DAC - Annullo spesa carta}) tolgono dal cashout.</li>
     * <li><b>Fuori</b>: i giroconti fra propri wallet ({@code PTW}/{@code DTW}), le <b>commissioni</b> (anche se classificate {@code PCO}
     * per la plusvalenza), le vendite ({@code VC}: se l'euro esce c'è il {@code PF}), i <b>prestiti</b> (i fondi ricevuti,
     * {@code DAC - Prestito}, non sono capitale versato, la liquidazione del collaterale, {@code PCO - Liquidazione}, e la
     * restituzione, {@code PCO - Restituzione prestito}, non portano euro fuori. La restituzione pagata in euro, un {@code PF} con quel
     * campo 18, è cashout solo per la parte che non paga il prestito: gli euro meno il valore dei prestiti che chiude, quanto valevano i
     * fondi all'arrivo. Su Nexo lo stesso pagamento salda anche le spese della carta, che restano nel cashout), tutto il resto.</li>
     * </ul>
     */
    static Flusso Flusso(String[] v) {
        if (v == null || v.length <= 19 || v[0] == null) return Flusso.NESSUNO;
        String categoria = v[0].substring(v[0].lastIndexOf('_') + 1).trim().toUpperCase();
        String campo5 = v[5] == null ? "" : v[5].trim().toUpperCase();
        String campo18 = v[18] == null ? "" : v[18].trim().toUpperCase();
        if (campo18.startsWith("PTW") || campo18.startsWith("DTW")) return Flusso.NESSUNO;
        BigDecimal valore = NumeroOZero(v[15]).abs();
        switch (categoria) {
            case "DF":
                return campo5.equals("RIMBORSO SU CARTA") ? new Flusso(BigDecimal.ZERO, valore.negate()) : new Flusso(valore, BigDecimal.ZERO);
            case "DC":
                if (!campo18.startsWith("DAC") || campo18.equals(GUI_ClassificazioneMovimento.CAMPO18_PRESTITO.toUpperCase())) return Flusso.NESSUNO;
                return campo18.contains("ANNULLO") ? new Flusso(BigDecimal.ZERO, valore.negate()) : new Flusso(valore, BigDecimal.ZERO);
            case "PF":
                if (campo18.equals(GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO.toUpperCase())) {
                    Prestiti.Esito e = Prestiti.Abbinamento(v[0]);
                    BigDecimal prestiti = e == null || e.ValorePrestiti == null ? BigDecimal.ZERO : e.ValorePrestiti.abs();
                    return new Flusso(BigDecimal.ZERO, valore.subtract(prestiti).max(BigDecimal.ZERO).setScale(2, java.math.RoundingMode.HALF_UP));
                }
                return new Flusso(BigDecimal.ZERO, valore);
            case "PC":
                if (!campo18.startsWith("PCO") || campo5.contains("COMMISSION") || campo18.contains("COMMISSION")
                        || campo18.equals(GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO.toUpperCase())
                        || campo18.equals(GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO.toUpperCase())) return Flusso.NESSUNO;
                return new Flusso(BigDecimal.ZERO, valore);
            default:
                return Flusso.NESSUNO;
        }
    }

    /** Le stesse regole di somma di {@link Principale_PlusvalenzeAliquote#Totali}, divise in parte positiva e negativa. */
    private static void Aggiungi(Accumulo a, String[] v) {
        a.movimenti++;
        a.righe.add(v);
        if (Principale_Errori.NonClassificato(v)) a.nonClassificati++;
        if (Principale_Errori.SenzaPrezzo(v)) a.senzaPrezzo++;
        if (Principale_Errori.LifoMancante(v)) a.lifoMancante++;
        //Le schede che si aprono in un elenco passano tutte da Contributo: l'elenco somma sempre al numero mostrato
        a.plus = a.plus.add(ContributoOZero(Voce.PLUSVALENZE, v));
        a.minus = a.minus.add(ContributoOZero(Voce.MINUSVALENZE, v));
        a.investito = a.investito.add(ContributoOZero(Voce.INVESTITO, v));
        a.cashout = a.cashout.add(ContributoOZero(Voce.CASHOUT, v));
        if (Principale_Errori.NonClassificato(v)) {
            // Un deposito o prelievo cripto che nessuno ha classificato non entra nel capitale: si conta a parte, per dirlo
            String categoria = v[0].substring(v[0].lastIndexOf('_') + 1).trim().toUpperCase();
            BigDecimal valore = NumeroOZero(v[15]).abs();
            if (categoria.equals("PC")) {
                a.prelieviNC++;
                a.valorePrelieviNC = a.valorePrelieviNC.add(valore);
            } else if (categoria.equals("DC")) {
                a.depositiNC++;
                a.valoreDepositiNC = a.valoreDepositiNC.add(valore);
            }
        }
        a.corrispettivi = a.corrispettivi.add(ContributoOZero(Voce.CORRISPETTIVI, v));
        a.costi = a.costi.add(ContributoOZero(Voce.COSTI, v));
        String exchange = v[3] == null ? "" : v[3].trim();
        String wallet = v.length > 4 && v[4] != null ? v[4].trim() : "";
        if (!(exchange + wallet).isEmpty()) a.wallet.add(exchange + " / " + wallet);
        if (v.length > 41 && v[41] != null && !v[41].isBlank()) {
            int origine = DocumentiFonte.IdDaCampo41(v[41]);
            if (origine > 0) a.documenti.add(origine);
            a.documenti.addAll(DocumentiFonte.Supporti(v[41]));
        }
    }

    private static BigDecimal NumeroOZero(String s) {
        return s != null && Funzioni.isNumeric(s, false) ? new BigDecimal(s) : BigDecimal.ZERO;
    }

    /** @return l'anno di una data {@code yyyy-MM-dd...}, 0 se non è leggibile */
    static int Anno(String data) {
        if (data == null || data.length() < 10 || data.charAt(4) != '-' || data.charAt(7) != '-') return 0;
        try {
            return Integer.parseInt(data.substring(0, 4));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Le dichiarazioni archiviate, anno per anno, come testo per l'utente: {@code "RW definitiva · RT archiviata"}. Una
     * famiglia compare una volta sola, con lo stato migliore fra le sue dichiarazioni (una definitiva vale più di una bozza).
     */
    static Map<Integer, String> DichiarazioniPerAnno(Collection<Dichiarazioni.Dichiarazione> elenco) {
        Map<Integer, Map<Dichiarazioni.Famiglia, Boolean>> stati = new TreeMap<>();
        for (Dichiarazioni.Dichiarazione d : elenco) {
            int anno = d.Anno == null ? 0 : Anno(d.Anno.trim() + "-01-01");
            if (anno <= 0 || d.Fam == null) continue;
            stati.computeIfAbsent(anno, k -> new TreeMap<>()).merge(d.Fam, d.Definitiva, Boolean::logicalOr);
        }
        Map<Integer, String> testo = new TreeMap<>();
        stati.forEach((anno, famiglie) -> {
            Set<String> voci = new TreeSet<>();
            famiglie.forEach((fam, definitiva) -> voci.add(fam.name() + (definitiva ? " presentata" : " archiviata")));
            testo.put(anno, String.join(" · ", voci));
        });
        return testo;
    }

    /**
     * Il valore delle cripto-attività all'inizio e alla fine di un anno, a prezzo di mercato o personalizzato.
     *
     * @param inizio valore al 1° gennaio alle 00:00
     * @param fine valore a fine anno ({@code null} se l'anno è appena iniziato e non c'è ancora un fine)
     * @param fineAl l'ultimo giorno compreso nel valore di fine ({@code yyyy-MM-dd}, per l'anno in corso è ieri)
     * @param senzaPrezzo le monete (distinte) che avevano una giacenza ma di cui non si è trovato il prezzo: il loro valore non è nella somma
     * @param negative le monete con giacenza negativa, valutate zero (sono già fra gli errori del registro)
     * @param composizione il valore di fine moneta per moneta, per il grafico a torta ({@code null} se non c'è un fine). Nasce
     *     nello stesso giro di {@code fine}: la somma delle sue posizioni è {@code fine}
     * @param prezziIstante quando sono stati scaricati i prezzi di adesso con cui è valutata la fine dell'anno in corso (millisecondi),
     *     zero se la fine è valutata con i prezzi già nel programma (anni chiusi, o anno in corso senza rete)
     * @param daCache le monete della fine che non hanno un prezzo di adesso e sono valutate con l'ultimo prezzo salvato (zero se
     *     {@code prezziIstante} è zero)
     * @param perGruppo la stessa composizione divisa per gruppo wallet (chiave = il gruppo, {@code "Wallet 04"}, mai l'alias: si
     *     risolve al momento di mostrarlo). Nasce nello stesso giro di {@code composizione}: la somma dei totali dei gruppi è {@code fine}
     * @param inizioPerGruppo il valore a inizio anno diviso per gruppo wallet, con le stesse chiavi: la somma è {@code inizio}
     */
    record ValoreAnno(BigDecimal inizio, BigDecimal fine, String fineAl, int senzaPrezzo, int negative, Composizione composizione,
            long prezziIstante, int daCache, Map<String, Composizione> perGruppo, Map<String, BigDecimal> inizioPerGruppo) {

        ValoreAnno(BigDecimal inizio, BigDecimal fine, String fineAl, int senzaPrezzo, int negative, Composizione composizione,
                Map<String, Composizione> perGruppo, Map<String, BigDecimal> inizioPerGruppo) {
            this(inizio, fine, fineAl, senzaPrezzo, negative, composizione, 0L, 0, perGruppo, inizioPerGruppo);
        }

        ValoreAnno(BigDecimal inizio, BigDecimal fine, String fineAl, int senzaPrezzo, int negative, Composizione composizione) {
            this(inizio, fine, fineAl, senzaPrezzo, negative, composizione, 0L, 0, Map.of(), Map.of());
        }

        ValoreAnno ConPrezziIstantanei(long istante, int monetaDaCache) {
            return new ValoreAnno(inizio, fine, fineAl, senzaPrezzo, negative, composizione, istante, monetaDaCache, perGruppo, inizioPerGruppo);
        }

        /** {@code true} se la fine è valutata con i prezzi di adesso. */
        boolean ConPrezziDiAdesso() {
            return prezziIstante > 0;
        }
    }

    /** Una moneta posseduta a fine periodo, con la quantità e il valore di tutti i gruppi wallet sommati. */
    record Posizione(String moneta, BigDecimal quantita, BigDecimal valore) {
    }

    /**
     * Ciò che si possiede a fine periodo, dal più al meno prezioso.
     *
     * @param posizioni le monete con un valore positivo, in ordine di valore decrescente (a parità, per nome)
     * @param senzaPrezzo le monete con una giacenza di cui non si è trovato il prezzo (il loro valore non è nelle posizioni)
     */
    record Composizione(List<Posizione> posizioni, List<String> senzaPrezzo) {
        BigDecimal Totale() {
            BigDecimal t = BigDecimal.ZERO;
            for (Posizione p : posizioni) t = t.add(p.valore());
            return t;
        }
    }

    /**
     * Le fette della torta per gruppo wallet: un gruppo per fetta, valutato con il totale delle sue monete. Riusa {@link #Fette}: la
     * posizione di un gruppo ha il nome mostrato al posto della moneta e nessuna quantità.
     *
     * @param perGruppo gruppo ({@code "Wallet 04"}) → ciò che possiede
     * @param nome come si scrive un gruppo (alias compreso), unico per gruppo
     * @return le fette, i gruppi con valore positivo dal più al meno prezioso
     */
    static List<Fetta> FettePerGruppo(Map<String, Composizione> perGruppo, java.util.function.Function<String, String> nome) {
        return Fette(PosizioniPerGruppo(perGruppo, nome));
    }

    /**
     * Come si scrive un gruppo wallet nella torta: {@code "Wallet 04"}, con l'alias se c'è ({@code "Wallet 04 ( Binance )"}). Il nome del
     * gruppo c'è sempre, quindi due gruppi non hanno mai lo stesso nome.
     *
     * @param alias gruppo → alias ({@code DatabaseH2.Pers_GruppoAlias_LeggiTabella}, l'alias è la colonna 1)
     */
    static String NomeGruppo(String gruppo, Map<String, String[]> alias) {
        String[] a = alias == null ? null : alias.get(gruppo);
        if (a == null || a.length < 2 || a[1] == null || a[1].isBlank()) return gruppo;
        return gruppo + " ( " + a[1].trim() + " )";
    }

    /** Un gruppo = una posizione (nome mostrato, nessuna quantità, valore totale), in ordine di valore decrescente e a parità di nome. */
    static List<Posizione> PosizioniPerGruppo(Map<String, Composizione> perGruppo, java.util.function.Function<String, String> nome) {
        List<Posizione> l = new ArrayList<>();
        perGruppo.forEach((g, c) -> {
            BigDecimal t = c.Totale();
            if (t.signum() > 0) l.add(new Posizione(nome.apply(g), null, t));
        });
        l.sort((x, y) -> {
            int c = y.valore().compareTo(x.valore());
            return c != 0 ? c : x.moneta().compareTo(y.moneta());
        });
        return l;
    }

    /**
     * Una fetta della torta: una moneta oppure l'insieme delle più piccole ({@code altri}). {@code contenute} sono le posizioni che la
     * compongono (una sola per una moneta).
     */
    record Fetta(String etichetta, BigDecimal valore, boolean altri, List<Posizione> contenute) {
    }

    /** Le monete che hanno una fetta tutta loro: le altre vanno in <i>Altri</i>. Sono quelle della palette (otto tinte). */
    static final int FETTE_MASSIME = 8;
    /** Sotto questa quota del totale una moneta non ha una fetta sua (a meno che sia l'unica, o la sola dopo le altre). */
    static final BigDecimal QUOTA_MINIMA_FETTA = new BigDecimal("0.02");

    /**
     * Le fette della torta: le monete più preziose una per una (al massimo {@link #FETTE_MASSIME}, ognuna almeno il 2% del totale),
     * tutte le altre in una fetta <i>Altri</i> che non è mai una moneta sola (una sola resta con il suo nome). Il valore delle fette somma
     * al valore delle posizioni.
     */
    static List<Fetta> Fette(List<Posizione> posizioni) {
        BigDecimal totale = BigDecimal.ZERO;
        for (Posizione p : posizioni) totale = totale.add(p.valore());
        List<Fetta> fette = new ArrayList<>();
        List<Posizione> altre = new ArrayList<>();
        for (Posizione p : posizioni) {
            boolean abbastanzaGrande = totale.signum() > 0 && p.valore().compareTo(totale.multiply(QUOTA_MINIMA_FETTA)) >= 0;
            if (altre.isEmpty() && fette.size() < FETTE_MASSIME && (abbastanzaGrande || fette.isEmpty())) {
                fette.add(new Fetta(p.moneta(), p.valore(), false, List.of(p)));
            } else {
                altre.add(p);
            }
        }
        if (altre.size() == 1) {
            Posizione p = altre.get(0);
            fette.add(new Fetta(p.moneta(), p.valore(), false, List.of(p)));
        } else if (!altre.isEmpty()) {
            BigDecimal somma = BigDecimal.ZERO;
            for (Posizione p : altre) somma = somma.add(p.valore());
            fette.add(new Fetta("Altri (" + altre.size() + ")", somma, true, List.copyOf(altre)));
        }
        return fette;
    }

    /**
     * Somma le righe di {@code Calcoli_RW_Giacenze} (colonna 5 valore iniziale, 10 valore finale). È la sola logica della Dashboard sul
     * patrimonio: la fotografia delle giacenze resta quella del quadro RW, qui non se ne fa una seconda.
     *
     * <p>Il valore a inizio anno è quello del 1° gennaio alle 00:00, cioè lo stesso di fine dell'anno prima: i righi di apertura di un
     * wallet nato durante l'anno ({@code Apertura Wallet/…} in colonna 12) non vi entrano.</p>
     *
     * <p>Un prezzo {@code null} non è zero: la moneta è contata fra quelle senza prezzo e il suo valore manca dalla somma. {@code 0.0000}
     * ({@code Calcoli_RW_Giacenze.VALORE_ZERO}) è una giacenza nulla o negativa, non un prezzo mancante.</p>
     */
    static ValoreAnno ValoreDaRighe(Map<String, List<String[]>> righePerGruppo, boolean conFine, String fineAl) {
        BigDecimal inizio = BigDecimal.ZERO;
        BigDecimal fine = BigDecimal.ZERO;
        Set<String> senzaPrezzo = new TreeSet<>();
        Set<String> negative = new TreeSet<>();
        //La fine moneta per moneta (stesso giro, stessa regola: la somma e' `fine`) e le monete di cui manca il prezzo di fine
        Map<String, BigDecimal[]> perMoneta = new TreeMap<>();
        Set<String> senzaPrezzoFine = new TreeSet<>();
        //Lo stesso, gruppo per gruppo (stessa regola, stesso giro: i totali dei gruppi sommano a `fine`)
        Map<String, Map<String, BigDecimal[]>> perGruppoMoneta = new TreeMap<>();
        Map<String, Set<String>> perGruppoSenzaPrezzo = new TreeMap<>();
        Map<String, BigDecimal> inizioPerGruppo = new TreeMap<>();
        for (Map.Entry<String, List<String[]>> gruppo : righePerGruppo.entrySet()) {
            Map<String, BigDecimal[]> monetaDelGruppo = perGruppoMoneta.computeIfAbsent(gruppo.getKey(), k -> new TreeMap<>());
            Set<String> senzaPrezzoDelGruppo = perGruppoSenzaPrezzo.computeIfAbsent(gruppo.getKey(), k -> new TreeSet<>());
            for (String[] r : gruppo.getValue()) {
                if (r == null || r.length < 16) continue;
                String moneta = (r[2] == null || r[2].isBlank() ? r[7] : r[2]) + "";
                //Un token SCAM non e' un prezzo da cercare: come per i contatori degli errori, non si segnala
                boolean scam = Funzioni.isSCAM(moneta);
                if (Calcoli_RW_Giacenze.ERRORE_GIACENZA_NEGATIVA.equals(r[15]) && !scam) negative.add(moneta);
                //Un wallet aperto durante l'anno ha un rigo di "Apertura Wallet": il quadro RW lo parte dal valore del suo primo
                //movimento, ma il 1° gennaio alle 00:00 quel wallet non esisteva. Il valore a inizio anno deve coincidere con quello
                //di fine dell'anno prima, quindi il valore iniziale di quel rigo non si somma (e un suo prezzo mancante non conta)
                boolean apertoNellAnno = r[12] != null && r[12].startsWith(Calcoli_RW_Giacenze.CAUSALE_APERTURA_WALLET);
                BigDecimal i = apertoNellAnno ? null : Importo(r[5]);
                if (i == null) {
                    if (!scam && !apertoNellAnno) senzaPrezzo.add(moneta);
                } else {
                    inizio = inizio.add(i);
                    inizioPerGruppo.merge(gruppo.getKey(), i, BigDecimal::add);
                }
                if (conFine) {
                    BigDecimal f = Importo(r[10]);
                    if (f == null) {
                        if (!scam) {
                            senzaPrezzo.add(moneta);
                            senzaPrezzoFine.add(moneta);
                            senzaPrezzoDelGruppo.add(moneta);
                        }
                    } else {
                        fine = fine.add(f);
                        //Un valore zero e' una giacenza nulla o negativa: non e' una fetta. La quantita' segue il valore, per non
                        //sommare a una giacenza positiva quella negativa di un altro gruppo, che vale zero
                        if (f.signum() > 0) {
                            BigDecimal[] x = perMoneta.computeIfAbsent(moneta, k -> new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO});
                            BigDecimal q = Importo(r[8]);
                            if (q != null) x[0] = x[0].add(q);
                            x[1] = x[1].add(f);
                            BigDecimal[] xg = monetaDelGruppo.computeIfAbsent(moneta, k -> new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO});
                            if (q != null) xg[0] = xg[0].add(q);
                            xg[1] = xg[1].add(f);
                        }
                    }
                }
            }
        }
        Composizione composizione = null;
        Map<String, Composizione> perGruppo = new TreeMap<>();
        if (conFine) {
            composizione = CostruisciComposizione(perMoneta, senzaPrezzoFine);
            perGruppoMoneta.forEach((g, m) -> perGruppo.put(g, CostruisciComposizione(m, perGruppoSenzaPrezzo.get(g))));
        }
        return new ValoreAnno(inizio, conFine ? fine : null, conFine ? fineAl : null, senzaPrezzo.size(), negative.size(), composizione,
                Collections.unmodifiableMap(perGruppo), Collections.unmodifiableMap(inizioPerGruppo));
    }

    /** Le posizioni (moneta → quantità e valore) in ordine di valore decrescente, a parità per nome. */
    private static Composizione CostruisciComposizione(Map<String, BigDecimal[]> perMoneta, Set<String> senzaPrezzo) {
        List<Posizione> posizioni = new ArrayList<>();
        perMoneta.forEach((m, x) -> posizioni.add(new Posizione(m, x[0], x[1])));
        posizioni.sort((x, y) -> {
            int c = y.valore().compareTo(x.valore());
            return c != 0 ? c : x.moneta().compareTo(y.moneta());
        });
        return new Composizione(List.copyOf(posizioni), List.copyOf(senzaPrezzo));
    }

    private static BigDecimal Importo(String s) {
        return s != null && Funzioni.isNumeric(s, false) ? new BigDecimal(s) : null;
    }

    /**
     * L'anno di cui si chiede il valore di fine periodo: l'anno scelto, e per il totale storico ({@code annoScelto} = 0) l'anno in corso,
     * perché il registro finisce oggi (a ieri, come per ogni anno in corso). Il 1° gennaio l'anno in corso non ha ancora un giorno da
     * valutare e si ripiega sull'anno prima, che si chiude il 31/12.
     */
    static int AnnoValore(int annoScelto, java.time.LocalDate oggi) {
        if (annoScelto != 0) return annoScelto;
        return FineValutazione(oggi.getYear(), oggi) != null ? oggi.getYear() : oggi.getYear() - 1;
    }

    /**
     * L'ultimo giorno da valutare per un anno: il 31/12 per gli anni chiusi, ieri per l'anno in corso (i prezzi di oggi non sono ancora
     * finiti), {@code null} se non c'è niente da valutare (anno futuro, o 1° gennaio dell'anno in corso).
     */
    static String FineValutazione(int anno, java.time.LocalDate oggi) {
        if (anno < oggi.getYear()) return anno + "-12-31";
        if (anno > oggi.getYear()) return null;
        java.time.LocalDate ieri = oggi.minusDays(1);
        return ieri.getYear() == anno ? ieri.toString() : null;
    }

    /**
     * Calcola il valore di un anno con la fotografia delle giacenze del quadro RW, <b>solo con i prezzi già nel programma</b> (nessun
     * scaricamento: un prezzo che non c'è è un prezzo mancante, contato e segnalato). Resta un calcolo su tutto il registro: va chiamato
     * <b>fuori dall'EDT</b>, e legge {@code MappaCryptoWallet} senza copiarla (può lanciare {@link java.util.ConcurrentModificationException}).
     */
    static ValoreAnno CalcolaValore(int anno, java.time.LocalDate oggi) {
        return CalcolaValore(anno, oggi, true);
    }

    /**
     * Come {@link #CalcolaValore(int, java.time.LocalDate)}. Per l'anno in corso la fine si valuta con i <b>prezzi di adesso</b>
     * ({@link PrezziIstantanei}: in memoria, mai nella cache) e arriva a oggi: il prezzo di adesso si applica alle giacenze di adesso. Il
     * prezzo personalizzato vince sullo spot e una moneta senza prezzo di adesso ripiega sull'ultimo prezzo salvato. Senza rete (o con
     * {@code conPrezziIstantanei} falso) tutto resta com'era: giacenze fino a ieri, prezzi già nel programma.
     */
    static ValoreAnno CalcolaValore(int anno, java.time.LocalDate oggi, boolean conPrezziIstantanei) {
        String fine = FineValutazione(anno, oggi);
        String a = Integer.toString(anno);
        long marcatore = 0;
        long istanteFine = 0;
        PrezziIstantanei.Istantanea istantanea = null;
        String fineValutata = fine;
        if (conPrezziIstantanei && fine != null && anno == oggi.getYear()) {
            //Prezzi di adesso: prima si raccolgono le monete in giacenza a oggi (senza cercare prezzi), poi si scaricano, fuori da "senza rete"
            marcatore = FunzioniDate.ConvertiDatainLongMinuto(oggi + " 00:00");
            istanteFine = FunzioniDate.ConvertiDatainLongMinuto(oggi.plusDays(1) + " 00:00");
            istantanea = PrezziIstantanei.Ottieni(MoneteAFine(a, oggi.toString(), istanteFine));
            if (istantanea != null) fineValutata = oggi.toString();
        }
        final String fineGiorno = fineValutata;
        if (istantanea == null) {
            //Senza rete: i prezzi sono quelli gia' nel programma (cache e personalizzati), niente si scarica aprendo una scheda
            Map<String, List<String[]>> righe = Funzioni.SenzaRete(() -> Calcoli_RW_Giacenze.GiacenzeFinestra(a, a + "-01-01",
                    fineGiorno == null ? a + "-01-01" : fineGiorno, Calcoli_RW_Giacenze.PREZZO_MERCATO));
            return ValoreDaRighe(righe, fine != null, fine);
        }
        Set<String> daCache = new TreeSet<>();
        Calcoli_RW_Giacenze.PrezzoGiacenza prezzo = PrezzoConIstantanei(marcatore, istanteFine, daCache);
        final PrezziIstantanei.Istantanea istantaneaFinale = istantanea;
        final long marcatoreFinale = marcatore;
        Map<String, List<String[]>> righe = Funzioni.SenzaRete(() -> PrezziIstantanei.Con(istantaneaFinale, marcatoreFinale,
                () -> Calcoli_RW_Giacenze.GiacenzeFinestra(a, a + "-01-01", fineGiorno, prezzo)));
        return ValoreDaRighe(righe, true, fineGiorno).ConPrezziIstantanei(istantanea.istante, daCache.size());
    }

    /** Le monete (distinte) che a fine finestra hanno una giacenza da valutare, senza cercare nessun prezzo. */
    private static List<Moneta> MoneteAFine(String anno, String fineGiorno, long istanteFine) {
        Map<String, Moneta> viste = new java.util.LinkedHashMap<>();
        Funzioni.SenzaRete(() -> Calcoli_RW_Giacenze.GiacenzeFinestra(anno, anno + "-01-01", fineGiorno, (m, istante) -> {
            if (istante == istanteFine) viste.putIfAbsent(m.Moneta + "|" + m.MonetaAddress + "|" + m.Rete, m);
            return "0";
        }));
        return new ArrayList<>(viste.values());
    }

    /**
     * Il prezzo di un'ora dei prezzi di adesso: l'istante di fine finestra (domani alle 00:00, che non ha prezzi) si chiede al marcatore (oggi
     * alle 00:00), dove scatta lo spot dopo i prezzi personalizzati. Ogni altro istante (1° gennaio, apertura di un wallet) resta storico.
     * Chi ha il prezzo da un'altra fonte che non è uno spot, ma di mercato, è contato in {@code daCache}.
     */
    private static Calcoli_RW_Giacenze.PrezzoGiacenza PrezzoConIstantanei(long marcatore, long istanteFine, Set<String> daCache) {
        return (m, istante) -> {
            if (istante != istanteFine) return Calcoli_RW_Giacenze.PREZZO_MERCATO.prezzo(m, istante);
            Prezzi.InfoPrezzo ip = Prezzi.DammiPrezzoInfoTransazione(m, null, marcatore, m.Rete, "");
            if (ip == null) return null;
            if (ip.prezzoQta == null) ip.prezzoQta = ip.Qta.multiply(ip.prezzoUnitario).abs();
            if (PrezziIstantanei.FonteDiMercato(ip.Fonte)) daCache.add(m.Moneta + "|" + m.MonetaAddress);
            //Come Calcoli_RW_Giacenze.PREZZO_MERCATO (DammiPrezzoTransazione): 15 decimali, senza segno
            return ip.prezzoQta.setScale(15, java.math.RoundingMode.HALF_UP).abs().toPlainString();
        };
    }

    /** @return la quota di {@code valore} su {@code totale} in percentuale (0-100) con due decimali, zero se il totale non è positivo */
    static BigDecimal Quota(BigDecimal valore, BigDecimal totale) {
        if (totale == null || totale.signum() <= 0) return BigDecimal.ZERO.setScale(2);
        return valore.multiply(BigDecimal.valueOf(100)).divide(totale, 2, java.math.RoundingMode.HALF_UP);
    }

    /** @return una quantità come si legge nel programma: tutte le cifre significative, la virgola per i decimali, mai l'esponente */
    static String Quantita(BigDecimal q) {
        if (q == null) return "-";
        return q.signum() == 0 ? "0" : q.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    /** @return un importo come lo mostra la scheda: {@code € 1.234,56}, con il meno davanti se negativo */
    static String Euro(BigDecimal v) {
        if (v == null) return "-";
        return (v.signum() < 0 ? "-" : "") + "€ " + Funzioni.formattaBigDecimal(v.abs(), true);
    }

    /** @return l'importo con il segno sempre scritto ({@code +€ ...} o {@code -€ ...}), per i risultati */
    static String EuroConSegno(BigDecimal v) {
        if (v == null) return "-";
        return (v.signum() > 0 ? "+" : v.signum() < 0 ? "-" : "") + "€ " + Funzioni.formattaBigDecimal(v.abs(), true);
    }
}
