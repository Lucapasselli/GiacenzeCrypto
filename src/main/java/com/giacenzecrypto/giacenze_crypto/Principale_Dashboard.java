package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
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

    /** Le righe annuali (dall'anno più vecchio al più recente), il totale storico e le righe senza data. */
    record Riepilogo(List<RigaAnno> anni, RigaAnno totale, int senzaData) {
        RigaAnno anno(int anno) {
            return anni.stream().filter(r -> r.anno() == anno).findFirst().orElse(null);
        }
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
        return new Riepilogo(List.copyOf(righe), Riga(0, storico, derivatiTotali, "", storico.investito, storico.cashout), senzaData);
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
     * per la plusvalenza), le vendite ({@code VC}: se l'euro esce c'è il {@code PF}), tutto il resto.</li>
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
                if (!campo18.startsWith("DAC")) return Flusso.NESSUNO;
                return campo18.contains("ANNULLO") ? new Flusso(BigDecimal.ZERO, valore.negate()) : new Flusso(valore, BigDecimal.ZERO);
            case "PF":
                return new Flusso(BigDecimal.ZERO, valore);
            case "PC":
                if (!campo18.startsWith("PCO") || campo5.contains("COMMISSION") || campo18.contains("COMMISSION")) return Flusso.NESSUNO;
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
        if (Funzioni.isNumeric(v[19], false)) {
            BigDecimal p = new BigDecimal(v[19]);
            if (p.signum() > 0) a.plus = a.plus.add(p);
            else a.minus = a.minus.add(p);
        }
        Flusso f = Flusso(v);
        a.investito = a.investito.add(f.investito());
        a.cashout = a.cashout.add(f.cashout());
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
        if ("S".equals(v[33])) {
            a.corrispettivi = a.corrispettivi.add(NumeroOZero(v[15]));
            a.costi = a.costi.add(NumeroOZero(v[16]));
        }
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
            famiglie.forEach((fam, definitiva) -> voci.add(fam.name() + (definitiva ? " definitiva" : " archiviata")));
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
     */
    record ValoreAnno(BigDecimal inizio, BigDecimal fine, String fineAl, int senzaPrezzo, int negative) {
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
        for (List<String[]> righe : righePerGruppo.values()) {
            for (String[] r : righe) {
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
                }
                if (conFine) {
                    BigDecimal f = Importo(r[10]);
                    if (f == null) {
                        if (!scam) senzaPrezzo.add(moneta);
                    } else {
                        fine = fine.add(f);
                    }
                }
            }
        }
        return new ValoreAnno(inizio, conFine ? fine : null, conFine ? fineAl : null, senzaPrezzo.size(), negative.size());
    }

    private static BigDecimal Importo(String s) {
        return s != null && Funzioni.isNumeric(s, false) ? new BigDecimal(s) : null;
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
        String fine = FineValutazione(anno, oggi);
        String a = Integer.toString(anno);
        //Senza rete: i prezzi sono quelli gia' nel programma (cache e personalizzati), niente si scarica aprendo una scheda
        Map<String, List<String[]>> righe = Funzioni.SenzaRete(() -> Calcoli_RW_Giacenze.GiacenzeFinestra(a, a + "-01-01",
                fine == null ? a + "-01-01" : fine, Calcoli_RW_Giacenze.PREZZO_MERCATO));
        return ValoreDaRighe(righe, fine != null, fine);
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
