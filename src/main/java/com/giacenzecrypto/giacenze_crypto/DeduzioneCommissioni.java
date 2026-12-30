package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Deduzione delle commissioni dalla plusvalenza cripto (28/12/2026), a scelta dell'utente: mai, solo fino al 2022 (di norma), quelle pagate fino al 2022
 * anche nelle vendite di dopo, sempre, solo quelle degli scambi che non realizzano.
 *
 * <p><b>Un archivio nuovo parte da {@link #DI_NORMA}, uno che c'era già resta su {@link #MAI}</b> (decisione dell'utente del 29/12/2026): quando non c'è scritto niente vale
 * sempre {@link #MAI}, e la scelta di un archivio nuovo si scrive al primo avvio ({@link #ScegliPerUnArchivioNuovo}). Mai cambiare il valore che vale quando manca: gli anni già
 * dichiarati, e quelli dei backup di prima, cambierebbero da soli.</p>
 *
 * <p>Fino al 2022 le operazioni seguono l'art. 68 comma 6 TUIR (comma 127 L. 197/2022), dove il costo è aumentato di ogni onere inerente. Dal 2023 vale il
 * comma 9-bis, e la Circolare 30/E del 2023 (pag. 50) non tiene conto dei costi inerenti. Nessuna fonte parla di chi compra prima e vende dopo: per questo
 * le scelte sul 2022 sono due. Fonti e decisioni in
 * {@code nocommit/Documentazione/Analisi_Deduzione_Commissioni.md}.</p>
 *
 * <p>Dove va la commissione, che resta anche una cessione della moneta con cui è pagata:</p>
 * <ul>
 * <li>vendita in valuta: si deduce nella vendita;</li>
 * <li>acquisto con valuta: segue il lotto comprato e si deduce quando esce;</li>
 * <li>scambio che realizza: nella vendita della moneta ceduta, tranne la commissione di un exchange nella moneta ceduta, che segue il lotto ricevuto.
 * Il gas di un wallet DeFi va sempre nella vendita, in qualunque moneta;</li>
 * <li>scambio che non realizza: segue il lotto ricevuto, insieme a quelle che la moneta ceduta portava già;</li>
 * <li>trasferimento fra i propri wallet, solo se l'utente lo sceglie ({@link #OPZIONE_TRASFERIMENTI}): segue la moneta spostata. Fra gruppi diversi è il lotto che
 * arriva. Nello stesso gruppo il motore non muove niente, e la commissione si lega ai lotti in cima alla pila per la quantità spostata, gli stessi che si
 * sposterebbero fra due gruppi ({@code Calcoli_PlusvalenzeNew.LegaAiLotti}, {@link CommissioniDelLotto}).</li>
 * </ul>
 *
 * <p>Con {@link #SCAMBI} (29/12/2026, chiesta da un utente) contano solo le commissioni degli scambi che non realizzano, e quelle dei trasferimenti se l'utente le
 * vuole: seguono la moneta ricevuta come sopra. Quelle di acquisti, vendite e scambi che realizzano no, in nessun anno. Se uno scambio realizza lo sa solo il motore
 * ({@code [33]}), quindi lo si guarda dopo che l'ha elaborato ({@link #Conta}), mai con una copia della sua regola.</p>
 *
 * <p><b>Quanto si deduce</b>: il valore della commissione, perché pagarla in cripto è una vendita e la differenza con il costo è già tassata. Se l'utente ha scelto
 * che le commissioni non generano plusvalenza ({@link #AlCosto}) si deduce quello che è costata la moneta usata (decisione del 28/12/2026): con il valore si toglierebbe
 * anche un guadagno mai tassato. In tutti e due i casi il totale è quello degli euro entrati meno quelli usciti. Il costo lo sa solo il motore, quando elabora la
 * commissione, quindi si applica alla seconda fra lei e la sua operazione ({@code Calcoli_PlusvalenzeNew.DeduciCommissioni}), senza un secondo giro.</p>
 *
 * <p>Da non rompere:</p>
 * <ul>
 * <li><b>I costi di carico non cambiano</b>: {@code [16]}, {@code [17]} e le pile hanno sempre il costo senza commissioni. La parte dedotta viaggia nel quinto
 * elemento del lotto e riduce solo {@code [19]}. Così le copie delle pile (quadro RT, <i>Giacenze a data</i>) e il W/RW non la vedono, e con <i>solo fino al
 * 2022</i> una vendita dal 2023 torna da sola al costo senza commissioni.</li>
 * <li>Chi somma i costi accanto alla plusvalenza usa {@link #CostoFiscale}, mai {@code [16]}: corrispettivo meno costo deve dare {@code [19]}.</li>
 * <li>Le commissioni dei derivati sono già un onere dei derivati ({@code [46]}): qui non entrano mai.</li>
 * <li>Contano solo le commissioni collegate alla loro operazione ({@link CommissioniCollegate}). Quella che la classificazione ricava da un trasferimento
 * ({@code AU}, prelievo meno deposito) non ha la chiave: si riconosce da {@code [20]}.</li>
 * </ul>
 */
final class DeduzioneCommissioni {

    private DeduzioneCommissioni() {
    }

    static final String OPZIONE = "Plusvalenze_DeduzioneCommissioni";
    /** Se si deducono anche le commissioni dei trasferimenti, {@code SI} o {@code NO}. Conta solo con {@link #OPZIONE} diversa da {@link #MAI}. */
    static final String OPZIONE_TRASFERIMENTI = "Plusvalenze_DeduzioneCommissioniTrasferimenti";
    /** {@code SI} se la scelta l'ha scritta il programma in un archivio nuovo e l'utente non l'ha più toccata. Non entra in nessun calcolo: serve a {@link #ComeNelBackup}. */
    static final String OPZIONE_DEL_PROGRAMMA = "Plusvalenze_DeduzioneCommissioniDelProgramma";
    static final String MAI = "NO", FINO_2022 = "FINO2022", PAGATE_FINO_2022 = "PAGATE2022", SEMPRE = "SEMPRE", SCAMBI = "SCAMBI";
    /** La scelta di un archivio nuovo. Non è quella di chi non ha mai scelto: vedi {@link #MaiScelta}. */
    static final String DI_NORMA = FINO_2022;
    /** Nome dell'opzione nel manifest delle dichiarazioni e nelle opzioni stampate. */
    static final String NOME_OPZIONE = "Commissioni dedotte dalla plusvalenza";

    /**
     * Quanto un'operazione può dedurre, in euro.
     *
     * @param cedute le commissioni di un exchange pagate nella moneta ceduta
     * @param trasferite quelle di un trasferimento
     * @param salta quanta moneta spostata esce subito dopo per pagare la commissione: non è fra quella arrivata
     */
    record Quota(BigDecimal cedute, BigDecimal altre, BigDecimal trasferite, BigDecimal salta) {
        private Quota Con(Quota q) {
            return new Quota(cedute.add(q.cedute), altre.add(q.altre), trasferite.add(q.trasferite), salta.add(q.salta));
        }

        BigDecimal ConIlLotto(boolean realizza, boolean esceCripto, boolean entraCripto) {
            return (SegueIlLotto(realizza, esceCripto, entraCripto, true) ? cedute : BigDecimal.ZERO).add(SegueIlLotto(realizza, esceCripto, entraCripto, false) ? altre : BigDecimal.ZERO);
        }

        BigDecimal Subito(boolean realizza, boolean esceCripto, boolean entraCripto) {
            return cedute.add(altre).subtract(ConIlLotto(realizza, esceCripto, entraCripto));
        }
    }

    /**
     * La parte di una commissione che spetta a un'operazione. Serve a dire da dove vengono i totali di {@link Quota} ({@link OrigineCommissioni}).
     *
     * @param parte quanta della commissione, fra zero e uno
     * @param euro la stessa parte del suo valore. Quella che si deduce la dice {@link DeduzioneCommissioni#Euro}
     */
    record Parte(String commissione, String operazione, BigDecimal parte, BigDecimal euro, boolean ceduta, boolean sposta) {
        /** @param v la riga dell'operazione, già calcolata, @return vero se si deduce quando uscirà la moneta ricevuta, falso se nell'operazione stessa */
        boolean SegueIlLotto(String[] v) {
            return DeduzioneCommissioni.SegueIlLotto("S".equals(v[33]), !"FIAT".equalsIgnoreCase(v[9]), !"FIAT".equalsIgnoreCase(v[12]), ceduta);
        }
    }

    /**
     * @param quote per ID dell'operazione, vuote se si deduce il costo: lo si sa solo durante la passata
     * @param operazioni per ogni commissione che ha un'operazione, gli ID di quelle fra cui si divide
     * @param fuori quante restano fuori perché non hanno un'operazione
     * @param trasferimenti quante sono di trasferimenti: fra quelle con un'operazione o fra quelle fuori, secondo la scelta
     */
    record Quadro(String scelta, Map<String, Quota> quote, List<Parte> parti, Map<String, List<String>> operazioni, int fuori, int trasferimenti) {
        /** @return vero se questa commissione entra nel conto */
        boolean Usa(String commissione) {
            for (String o : operazioni.getOrDefault(commissione, List.of())) if (Conta(o)) return true;
            return false;
        }

        /** Gli ID delle commissioni che entrano nel conto. Con {@link DeduzioneCommissioni#SCAMBI} conta quello che ha detto l'ultima passata del motore. */
        Set<String> usate() {
            Set<String> s = new HashSet<>(operazioni.keySet());
            if (scelta.equals(SCAMBI)) s.removeIf(x -> !Usa(x));
            return s;
        }

        private boolean Conta(String operazione) {
            return !scelta.equals(SCAMBI) || DeduzioneCommissioni.Conta(scelta, Principale.MappaCryptoWallet.get(operazione));
        }
    }

    private static final Quadro VUOTO = new Quadro(MAI, Map.of(), List.of(), Map.of(), 0, 0);
    /** Se si deduce il costo, le parti per commissione e per operazione. */
    private static volatile boolean alCosto = false;
    private static volatile Map<String, List<Parte>> perCommissione = Map.of(), perOperazione = Map.of();
    private static volatile Quadro quadro = VUOTO;

    /** La scelta salvata: un valore sconosciuto vale {@link #MAI}. */
    static String Scelta() {
        String s = DatabaseH2.Pers_Opzioni_Leggi(OPZIONE, MAI);
        for (String x : List.of(FINO_2022, PAGATE_FINO_2022, SEMPRE, SCAMBI)) if (x.equalsIgnoreCase(s)) return x;
        return MAI;
    }

    /** @return vero se non c'è scritto niente: l'archivio è nato prima di questa scelta, e vale {@link #MAI} */
    static boolean MaiScelta() {
        return DatabaseH2.Pers_Opzioni_Leggi(OPZIONE) == null;
    }

    /**
     * Va chiesto all'avvio a database aperti, dopo il ripristino iniziale di un profilo e prima delle preferenze copiate da un altro.
     *
     * @return vero se il programma non ha mai lavorato in questa cartella: non ci sono movimenti e manca un'opzione che il primo avvio scrive sempre. Un database rifatto
     *         perché era danneggiato non basta, i movimenti ci sono ancora
     */
    static boolean ArchivioNuovo() {
        return DatabaseH2.Pers_Opzioni_Leggi(Principale_OpzioniVista.SCAMBI_2022) == null && new java.io.File(VarStatiche.getFile_CryptoWallet()).length() == 0;
    }

    /** Scrive la scelta di norma in un archivio nuovo, se non ne ha già una copiata da un altro profilo. */
    static void ScegliPerUnArchivioNuovo() {
        if (!MaiScelta()) return;
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE, DI_NORMA);
        DelProgramma(true);
    }

    /** @return vero se la scelta scritta non è dell'utente ma del programma ({@link #ScegliPerUnArchivioNuovo}) */
    static boolean DelProgramma() {
        return !MaiScelta() && "SI".equals(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_DEL_PROGRAMMA));
    }

    /** Va tolto quando sceglie l'utente. */
    static void DelProgramma(boolean si) {
        if (si) DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_DEL_PROGRAMMA, "SI");
        else DatabaseH2.Pers_Opzioni_CancellaOpzione(OPZIONE_DEL_PROGRAMMA);
    }

    /**
     * @param allora le opzioni scritte nel manifest di un backup
     * @return vero se, rimettendone i movimenti ma non le opzioni, la deduzione torna su {@link #MAI}: qui l'aveva accesa il programma e là non c'era, quindi quegli anni
     *         sono stati calcolati senza. Una scelta dell'utente resta sempre
     */
    static boolean TornaSuMai(Map<String, String> allora) {
        return DelProgramma() && Attiva() && MAI.equalsIgnoreCase(allora.getOrDefault(OPZIONE, MAI));
    }

    /** Vedi {@link #TornaSuMai}. @return vero se la scelta è cambiata */
    static boolean ComeNelBackup(Map<String, String> allora) {
        if (!TornaSuMai(allora)) return false;
        if (allora.containsKey(OPZIONE)) DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE, MAI);
        else DatabaseH2.Pers_Opzioni_CancellaOpzione(OPZIONE);
        DelProgramma(false);
        return true;
    }

    /**
     * Rimette la scelta del programma tolta da {@link #ComeNelBackup}, tornando a com'era prima di quel ripristino. Guarda {@link #Attiva} e non {@link #MaiScelta}, perché un
     * backup può avere {@link #MAI} scritto. Una deduzione scelta nel frattempo dall'utente resta.
     */
    static void AnnullaComeNelBackup() {
        if (Attiva()) return;
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE, DI_NORMA);
        DelProgramma(true);
    }

    /** @return vero se le commissioni si deducono, in tutti gli anni o in qualcuno: allora collegarne o scollegarne una cambia la plusvalenza */
    static boolean Attiva() {
        return !Scelta().equals(MAI);
    }

    /** @return vero se l'utente vuole dedurre anche le commissioni dei trasferimenti: da sola non basta, serve {@link #Attiva} */
    static boolean ConTrasferimenti() {
        return "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_TRASFERIMENTI, "NO"));
    }

    /** @return vero se le commissioni non generano plusvalenza: allora si deduce il costo della moneta usata, non il suo valore */
    static boolean AlCosto() {
        return "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi(Principale_OpzioniVista.COMMISSIONI, "NO"));
    }

    /** Che cosa fa il collegamento di una commissione alla sua operazione, per i dialoghi e le pagine che lo cambiano. */
    static String EffettoDelCollegamento() {
        return Attiva() ? "Hai scelto di dedurre le commissioni: il collegamento può cambiare la plusvalenza." : "Il collegamento è solo informativo e non cambia nessun calcolo.";
    }

    /** @return vero se con quella scelta le commissioni di un'operazione di quella data si deducono, subito o quando uscirà la moneta comprata */
    static boolean Vale(String scelta, String data) {
        return scelta.equals(SEMPRE) || scelta.equals(SCAMBI) || !scelta.equals(MAI) && data != null && data.compareTo("2023") < 0;
    }

    /** @return vero se in quella data si deducono le commissioni che i lotti portano con sé, pagate prima */
    static boolean ValgonoQuelleDeiLotti(String scelta, String data) {
        return scelta.equals(PAGATE_FINO_2022) || Vale(scelta, data);
    }

    /**
     * @param o la riga dell'operazione, già calcolata
     * @return vero se con quella scelta le sue commissioni si deducono. La data l'ha già guardata {@link #Vale}: qui conta che operazione è
     */
    static boolean Conta(String scelta, String[] o) {
        return !scelta.equals(SCAMBI) || o != null && (Trasferimento(o) || Tipo(o).equals("SC") && !"S".equals(o[33]));
    }

    /** @return vero se è un acquisto, una vendita o uno scambio che la scelta di adesso lascia fuori, insieme alle sue commissioni */
    static boolean Esclusa(String[] o) {
        return Operazione(o) && !Conta(Scelta(), o);
    }

    /** Dove va una commissione, unica copia della regola: vero con la moneta ricevuta, falso nella plusvalenza dell'operazione stessa. */
    static boolean SegueIlLotto(boolean realizza, boolean esceCripto, boolean entraCripto, boolean ceduta) {
        return !realizza || !esceCripto || entraCripto && ceduta;
    }

    /** Prepara le quote per la passata del motore. Si chiama insieme alle impronte, che le contengono. */
    static void Prepara(Collection<String[]> movimenti) {
        String s = Scelta();
        Quadro q = s.equals(MAI) ? VUOTO : Calcola(movimenti, s);
        alCosto = !s.equals(MAI) && AlCosto();
        Map<String, List<Parte>> c = new HashMap<>(), o = new HashMap<>();
        if (alCosto) for (Parte p : q.parti) {
            c.computeIfAbsent(p.commissione, k -> new ArrayList<>()).add(p);
            o.computeIfAbsent(p.operazione, k -> new ArrayList<>()).add(p);
        }
        //sempre nello stesso ordine: quello di Calcola dipende da come è fatta una HashMap, e l'impronta cambierebbe per niente
        o.values().forEach(l -> l.sort(java.util.Comparator.comparing(Parte::commissione, String.CASE_INSENSITIVE_ORDER)));
        perCommissione = c;
        perOperazione = o;
        quadro = q;
    }

    /** @return vero se in questa passata il motore deduce il costo delle commissioni */
    static boolean PassataAlCosto() {
        return alCosto;
    }

    /** Quando si deduce il costo: le parti che questo movimento può mettere al loro posto, perché l'altro della coppia è già passato. */
    static List<Parte> Pronte(String id) {
        List<Parte> sue = perCommissione.getOrDefault(id, List.of()), l = new ArrayList<>();
        for (Parte p : sue.isEmpty() ? perOperazione.getOrDefault(id, List.of()) : sue)
            if (ScambiMultipli.Ordine(sue.isEmpty() ? p.commissione : p.operazione, id) < 0) l.add(p);
        return l;
    }

    /** @return vero se di questa commissione si deduce il costo: quello che i lotti usciti portavano con sé ne fa parte, e non è perso */
    static boolean PrendeIlCosto(String[] c) {
        return perCommissione.containsKey(c[0]) && ContaIlCosto(c) && quadro.Usa(c[0]);
    }

    /** Una valuta non ha un costo di carico, e chi ha generato plusvalenza ha già tassato la differenza fra il valore e il costo. */
    private static boolean ContaIlCosto(String[] c) {
        return alCosto && !"FIAT".equalsIgnoreCase(c[9]) && !"S".equals(c[33]);
    }

    /** Quanto si deduce in tutto di questa commissione, in euro. Con il costo vale solo dopo che il motore l'ha elaborata. */
    static BigDecimal Pagata(String[] c) {
        if (!ContaIlCosto(c)) return Importo(c[15]);
        Calcoli_PlusvalenzeNew.LifoXID l = Calcoli_PlusvalenzeNew.getIDLiFo(c[0]);
        return Importo(c[16]).add(l == null || l.CommissioniUscite == null ? BigDecimal.ZERO : l.CommissioniUscite);
    }

    /** Quanto si deduce di questa parte, in euro. */
    static BigDecimal Euro(Parte p) {
        String[] c = alCosto ? Principale.MappaCryptoWallet.get(p.commissione) : null;
        return c == null ? p.euro : Pagata(c).multiply(p.parte).setScale(VarStatiche.DecimaliCalcoli, RoundingMode.HALF_UP);
    }

    /** Quando si deduce il costo: quanto spetta a un'operazione per una sua commissione già elaborata. È già uscita dalla pila, quindi non c'è niente da saltare. */
    static Quota AlCosto(Parte p) {
        BigDecimal euro = Euro(p), zero = BigDecimal.ZERO;
        return p.sposta ? new Quota(zero, zero, euro, zero) : p.ceduta ? new Quota(euro, zero, zero, zero) : new Quota(zero, euro, zero, zero);
    }

    /** Le parti che si deducono, dopo la passata del motore. */
    static List<Parte> Parti() {
        Quadro q = quadro;
        return q.scelta.equals(SCAMBI) ? q.parti.stream().filter(p -> q.Conta(p.operazione)).toList() : q.parti;
    }

    /** Le parti di una commissione che spettano a operazioni che con questa scelta non contano. Vuota se non se ne deduce nessuna: allora è tutta fuori. */
    static List<Parte> PartiFuori(String commissione) {
        Quadro q = quadro;
        return q.scelta.equals(SCAMBI) && q.Usa(commissione) ? q.parti.stream().filter(p -> p.commissione.equals(commissione) && !q.Conta(p.operazione)).toList() : List.of();
    }

    static Quota Quota(String id) {
        return quadro.quote.get(id);
    }

    /**
     * Per l'impronta del ricalcolo incrementale: cambiare o scollegare una commissione cambia la sua operazione. Vuota se non c'è niente da dedurre. Il costo non ne fa
     * parte, come ogni cosa che il motore calcola: se cambia, la commissione si rielabora e lo applica di nuovo.
     */
    static String DatiImpronta(String id) {
        if (alCosto) {
            List<Parte> l = perOperazione.get(id);
            if (l == null) return "";
            StringBuilder b = new StringBuilder();
            for (Parte p : l) b.append(p.commissione).append('|').append(p.parte.toPlainString()).append('|').append(p.ceduta ? 'C' : p.sposta ? 'T' : 'A').append('|');
            return b.toString();
        }
        Quota q = quadro.quote.get(id);
        return q == null ? "" : q.cedute.toPlainString() + "|" + q.altre.toPlainString() + (q.trasferite.signum() == 0 ? "" : "|" + q.trasferite.toPlainString() + "|" + q.salta.toPlainString());
    }

    /** @return vero se il valore di questa commissione entra in una deduzione: senza prezzo la plusvalenza dell'operazione non è completa. Del costo il prezzo non serve */
    static boolean ServeIlPrezzo(String id) {
        if (!quadro.Usa(id)) return false;
        String[] c = alCosto ? Principale.MappaCryptoWallet.get(id) : null;
        return c == null || !ContaIlCosto(c);
    }

    /** @return vero se questa commissione entra nella deduzione */
    static boolean Usata(String id) {
        return quadro.Usa(id);
    }

    /** @return vero se questa commissione ha la sua operazione, ma con {@link #SCAMBI} quell'operazione non conta */
    static boolean DiUnOperazioneEsclusa(String id) {
        return quadro.operazioni.containsKey(id) && !quadro.Usa(id);
    }

    /** Le quote di ogni operazione, senza guardare lo stato del motore. */
    static Quadro Calcola(Collection<String[]> movimenti, String scelta) {
        return Calcola(movimenti, scelta, ConTrasferimenti());
    }

    /** @param trasferimenti se contano anche le commissioni dei trasferimenti */
    static Quadro Calcola(Collection<String[]> movimenti, String scelta, boolean trasferimenti) {
        Map<String, List<String[]>> commissioni = new HashMap<>(), operazioni = new HashMap<>(), spostamenti = new HashMap<>();
        int fuori = 0, spostate = 0;
        for (String[] v : movimenti) {
            if (v == null || v.length <= CommissioniCollegate.CAMPO || !Vale(scelta, v[1]) || DeiDerivati(v)) continue;
            String k = CommissioniCollegate.Chiave(v);
            if (CommissioniCollegate.isCommissione(v)) {
                if (k.isEmpty()) {
                    List<String[]> sue = RicavataDa(v);
                    if (sue.isEmpty()) {
                        fuori++;
                        continue;
                    }
                    //una chiave solo per questo giro: l'ID non può essere anche la chiave di un gruppo, che è casuale
                    k = v[0];
                    spostamenti.put(k, sue);
                }
                commissioni.computeIfAbsent(k, x -> new ArrayList<>()).add(v);
            } else if (!k.isEmpty() && Operazione(v)) operazioni.computeIfAbsent(k, x -> new ArrayList<>()).add(v);
            else if (!k.isEmpty() && Trasferimento(v)) spostamenti.computeIfAbsent(k, x -> new ArrayList<>()).add(v);
        }
        boolean costo = AlCosto();
        Map<String, Quota> quote = new HashMap<>();
        List<Parte> parti = new ArrayList<>();
        Map<String, List<String>> usate = new HashMap<>();
        for (Map.Entry<String, List<String[]>> e : commissioni.entrySet()) {
            List<String[]> op = operazioni.get(e.getKey());
            //una transazione con uno scambio e un trasferimento è dello scambio
            boolean sposta = op == null && spostamenti.containsKey(e.getKey());
            if (sposta) {
                spostate += e.getValue().size();
                if (trasferimenti) op = Partenze(spostamenti.get(e.getKey()));
            }
            if (op == null) {
                fuori += e.getValue().size();
                continue;
            }
            BigDecimal totale = Valore(op);
            List<String> sue = op.stream().map(o -> o[0]).toList();
            for (String[] c : e.getValue()) {
                usate.put(c[0], sue);
                BigDecimal valore = Importo(c[15]);
                if (valore.signum() == 0 && !costo) continue;
                boolean gas = Funzioni_WalletDeFi.isValidDefiWallet(c[3]);
                for (String[] o : op) {
                    BigDecimal parte = Quanta(o, totale, op.size());
                    BigDecimal euro = valore.multiply(parte).setScale(VarStatiche.DecimaliCalcoli, RoundingMode.HALF_UP).stripTrailingZeros();
                    boolean ceduta = !sposta && !gas && c[8].equals(o[8]) && !c[8].equals(o[11]);
                    parti.add(new Parte(c[0], o[0], parte, euro, ceduta, sposta));
                    if (costo) continue;
                    BigDecimal zero = BigDecimal.ZERO;
                    quote.merge(o[0], sposta ? new Quota(zero, zero, euro, EsceDopo(o, c)) : ceduta ? new Quota(euro, zero, zero, zero) : new Quota(zero, euro, zero, zero), Quota::Con);
                }
            }
        }
        return new Quadro(scelta, quote, parti, usate, fuori, spostate);
    }

    /** Quanta di una commissione tocca a uno dei suoi movimenti: su più operazioni (il gas di una transazione, un ordine in più parti) si divide in base al valore. */
    static BigDecimal Quanta(String[] o, BigDecimal totale, int quanti) {
        return totale.signum() == 0 ? BigDecimal.ONE.divide(BigDecimal.valueOf(quanti), VarStatiche.DecimaliCalcoli, RoundingMode.HALF_UP)
                : Importo(o[15]).divide(totale, VarStatiche.DecimaliCalcoli, RoundingMode.HALF_UP);
    }

    static BigDecimal Valore(List<String[]> movimenti) {
        BigDecimal totale = BigDecimal.ZERO;
        for (String[] o : movimenti) totale = totale.add(Importo(o[15]));
        return totale;
    }

    /** I due movimenti di un trasferimento da cui la classificazione ha ricavato questa commissione, vuoto se è un'altra commissione. */
    static List<String[]> RicavataDa(String[] c) {
        List<String[]> l = new ArrayList<>();
        if (!"AU".equalsIgnoreCase(c[22]) || c[20].isBlank()) return l;
        for (String id : c[20].split(",")) {
            String[] v = Principale.MappaCryptoWallet.get(id);
            if (v != null && !CommissioniCollegate.isCommissione(v) && Trasferimento(v)) l.add(v);
        }
        return l;
    }

    /** Le uscite se ci sono: con prelievo e deposito dello stesso trasferimento la commissione si conterebbe a metà su tutti e due. */
    static List<String[]> Partenze(List<String[]> l) {
        List<String[]> uscite = l.stream().filter(v -> !v[8].isBlank()).toList();
        return uscite.isEmpty() ? l : uscite;
    }

    /** Quanta della moneta spostata esce dalla pila subito dopo, per pagare questa commissione. */
    private static BigDecimal EsceDopo(String[] o, String[] c) {
        return !o[8].isBlank() && c[8].equals(o[8]) && c[3].equals(o[3]) && String.CASE_INSENSITIVE_ORDER.compare(c[0], o[0]) > 0 ? Importo(c[10]) : BigDecimal.ZERO;
    }

    /** Un movimento fra i propri wallet, come lo riconosce il motore: interno, o classificato come trasferimento. Mai quelli in valuta. */
    static boolean Trasferimento(String[] v) {
        if (v[8].isBlank() == v[11].isBlank() || "FIAT".equalsIgnoreCase(v[8].isBlank() ? v[12] : v[9])) return false;
        return Tipo(v).equalsIgnoreCase("TI") || v[18].contains("PTW") || v[18].contains("DTW");
    }

    /** La categoria scritta nell'ID, vuota se l'ID non è completo. */
    private static String Tipo(String[] v) {
        String[] id = v[0].split("_");
        return id.length > 4 ? id[4].trim() : "";
    }

    /** Acquisti e vendite in valuta e scambi: le sole operazioni che possono portare una commissione dedotta. */
    static boolean Operazione(String[] v) {
        if (v[8].isBlank() || v[11].isBlank()) return false;
        String t = Tipo(v);
        return t.equals("AC") || t.equals("VC") || t.equals("SC");
    }

    static boolean DeiDerivati(String[] v) {
        return Derivati.HaMarcatore(v) || Derivati.isDerivato(v) && !Derivati.IsDual(v) || Derivati.IsTipologiaDerivato(v[9]) || Derivati.IsTipologiaDerivato(v[12]);
    }

    private static BigDecimal Importo(String s) {
        return s != null && Funzioni.isNumeric(s, false) ? new BigDecimal(s.trim()).abs() : BigDecimal.ZERO;
    }

    // ------------------------------------------------------------------------------------------------ dopo il calcolo

    /** Le commissioni che l'ultima passata del motore ha tolto dalla plusvalenza di questa riga, zero se nessuna. */
    static BigDecimal Dedotte(String[] v) {
        Calcoli_PlusvalenzeNew.LifoXID l = v == null || !"S".equals(v[33]) ? null : Calcoli_PlusvalenzeNew.getIDLiFo(v[0]);
        return l == null || l.CommissioniDedotte == null ? BigDecimal.ZERO : l.CommissioniDedotte;
    }

    /** Il costo da mettere accanto al corrispettivo: {@code [16]} più le commissioni dedotte. Senza deduzioni è {@code [16]} com'è scritto. */
    static String CostoFiscale(String[] v) {
        BigDecimal d = Dedotte(v);
        return d.signum() == 0 ? v[16] : Importo(v[16]).add(d).toPlainString();
    }

    /**
     * @param anno anno della dichiarazione ({@code yyyy})
     * @return la descrizione dell'opzione, {@code null} se in quell'anno nessuna plusvalenza ne risente. Si scrive nelle dichiarazioni solo quando ha un
     *         effetto: scritta sempre farebbe risultare diversa ogni dichiarazione archiviata prima
     */
    static String DescrizioneNellAnno(String anno) {
        if (anno == null || anno.isBlank() || !Attiva()) return null;
        for (String[] v : Principale.MappaCryptoWallet.values())
            if (v != null && v.length > 33 && v[1] != null && v[1].startsWith(anno.trim()) && Dedotte(v).signum() != 0)
                return switch (Scelta()) {
                    case SEMPRE -> "sempre";
                    case SCAMBI -> SCAMBI_NELLE_STAMPE;
                    case PAGATE_FINO_2022 -> "quelle pagate fino al 2022, anche nelle vendite successive";
                    default -> "solo fino al 2022";
                } + (TrasferimentiFinoAllAnno(anno.trim()) ? COMPRESI_TRASFERIMENTI : "");
        return null;
    }

    private static final String SCAMBI_NELLE_STAMPE = "quelle degli scambi senza plusvalenza";
    /** In fondo alla descrizione dell'opzione, quando si deducono anche le commissioni dei trasferimenti. */
    static final String COMPRESI_TRASFERIMENTI = ", trasferimenti compresi";

    /** Come si dice nel PDF del quadro T/RT. @param descrizione quella di {@link #DescrizioneNellAnno} */
    static String FraseNellaStampa(String descrizione) {
        boolean trasferimenti = descrizione.endsWith(COMPRESI_TRASFERIMENTI);
        String quali = descrizione.replace(COMPRESI_TRASFERIMENTI, "");
        boolean soliScambi = quali.equals(SCAMBI_NELLE_STAMPE);
        return (soliScambi ? "Le commissioni degli scambi che non generano plusvalenza" : "Le commissioni di acquisti, vendite e scambi") + (trasferimenti ? " e quelle dei trasferimenti" : "")
                + " sono dedotte dalla plusvalenza" + (soliScambi ? " di quando esce la moneta ricevuta" + (trasferimenti ? " o spostata" : "") : " (" + quali + ")");
    }

    /** @return vero se fino a quell'anno c'è la commissione di un trasferimento da dedurre: la moneta spostata si può vendere anche dopo */
    private static boolean TrasferimentiFinoAllAnno(String anno) {
        if (!ConTrasferimenti()) return false;
        for (Parte p : quadro.parti) {
            String[] o = Principale.MappaCryptoWallet.get(p.operazione);
            if (o != null && o[1].substring(0, 4).compareTo(anno) <= 0 && Trasferimento(o)) return true;
        }
        return false;
    }
}
