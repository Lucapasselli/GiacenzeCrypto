package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Supplier;

/**
 * Lo scambio fatto da una <b>pool interna a un exchange</b> (il Liquid Swap di Binance), ricostruito a fine importazione.
 *
 * <p>Le pool interne non danno un token di ricevuta: l'importazione porta le monete versate su un sotto-wallet con un
 * trasferimento interno ({@code walletSpecularePerCausale}) e le riporta su <i>Principale</i> al ritiro. La pool però restituisce
 * le due monete in proporzioni diverse da quelle versate, perché nel frattempo ne ha scambiata una parte al suo prezzo. Senza
 * questo scambio il sotto-wallet resta negativo in una moneta e positivo nell'altra, la moneta ricevuta in più non ha costo di
 * carico e quella data si porta dietro un costo che non le appartiene più. Qui, per ogni ritiro, si scrive lo scambio sul
 * sotto-wallet: un normale scambio fra le due monete, nello stesso secondo del ritiro e ordinato prima di lui
 * ({@code numMovimento} 0), così il sotto-wallet non va mai sotto zero. La rilevanza fiscale la decide il motore dal tipo delle
 * monete, come per ogni scambio. Decisione dell'utente del 12/12/2026: uno scambio solo per ritiro, al momento del ritiro, perché
 * gli scambi veri della pool sono tanti, sparsi fra versamento e ritiro, e il file non li mostra.</p>
 *
 * <p><b>Le pool si riconoscono dalle righe.</b> Le gambe del sotto-wallet dello stesso secondo e dello stesso verso sono una
 * operazione, e un'operazione con due monete è di una pool, identificata dalla coppia. Per ogni pool si tiene la sua
 * liquidità come una pool a prodotto costante: un versamento aggiunge {@code √(a·b)}, un ritiro ne toglie {@code √(a·b)}, e il
 * rapporto fra le due è la quota ritirata (verificato sulle righe vere della segnalazione #32 al miliardesimo). Un ritiro
 * della quota {@code f} chiude {@code f} delle quantità versate e non ancora chiuse: la differenza con il ritirato è lo
 * scambio. Il ritiro che porta via tutta la liquidità ({@link #TOLLERANZA_CHIUSURA}) chiude tutte le quantità, esatte.</p>
 *
 * <p><b>Quando non si ricostruisce</b>, il ritiro resta com'è e la differenza sul sotto-wallet: un'operazione con una moneta
 * sola (Binance ne scambia una parte da sé, e il file mostra solo la moneta versata) o con più di due rende incerte, da quel
 * momento, tutte le pool con quelle monete; un ritiro senza versamenti noti, o con più liquidità di quella versata
 * ({@link #ECCESSO_MASSIMO}: il file dei versamenti non ancora importato, che rende incerta la pool da lì in avanti); una
 * differenza che non è uno scambio perché ha lo stesso segno sulle due monete (commissioni della pool, versamenti a prezzi
 * diversi). Questi ritiri non si marcano: alla prossima importazione si riprovano, così un file importato dopo li completa.</p>
 *
 * <p><b>Ogni ritiro si decide una volta.</b> Lo scambio porta in {@code [47]} la chiave del ritiro ({@link #CHIAVE_RITIRO}), le
 * gambe del ritiro sul sotto-wallet il marcatore {@link #CHIAVE_SCAMBIO} ({@code si} creato, {@code no} lasciato dall'utente):
 * un ritiro marcato non si ripropone, quindi uno scambio cancellato a mano non torna. Nessuno dei due entra nell'impronta del
 * ricalcolo. Gira sull'intero archivio dell'exchange a ogni importazione, come {@link GirocontiFiat}, quindi reimportare il file
 * sistema anche le righe entrate prima. Uno scambio con la data in un anno con una dichiarazione definitiva non si scrive da
 * solo: aspetta la scelta dell'utente nel resoconto ({@link #InAttesa}), come i derivati. Lo scambio eredita l'origine del
 * ritiro ({@link DocumentiFonte#SoloOrigine}): cancellando il documento si cancella anche lui.</p>
 */
public final class PoolInterne {

    /** In {@code [47]} dello scambio: la chiave del ritiro da cui nasce ({@link #ChiaveRitiro}). */
    public static final String CHIAVE_RITIRO = "poolRitiro";
    /** In {@code [47]} delle gambe di un ritiro sul sotto-wallet: {@code si} scambio creato, {@code no} lasciato dall'utente. */
    public static final String CHIAVE_SCAMBIO = "poolScambio";
    static final String SCAMBIO_CREATO = "si";
    static final String SCAMBIO_LASCIATO = "no";

    /** Un ritiro che porta via almeno questa parte della liquidità della pool la chiude. */
    static final BigDecimal TOLLERANZA_CHIUSURA = new BigDecimal("0.999");
    /**
     * Un ritiro che porta via più di questa parte della liquidità nota non si ricostruisce: mancano versamenti (un file più vecchio
     * non ancora importato) o la pool ha accumulato molte commissioni. Si riprova alla prossima importazione.
     */
    static final BigDecimal ECCESSO_MASSIMO = new BigDecimal("1.01");
    private static final MathContext MC = MathContext.DECIMAL128;
    private static final int SCALA_MINIMA = 8;

    /** Scambi scritti dall'importazione in corso, per il resoconto. Azzerato da {@link Importazioni#AzzeraContatori()}. */
    public static int ScambiImportazione = 0;
    /** Ritiri che l'importazione in corso non ha potuto ricostruire e che lasciano il sotto-wallet negativo. */
    public static int NonRicostruitiImportazione = 0;

    /**
     * Anni con una dichiarazione definitiva archiviata: uno scambio con la data in uno di questi anni aspetta la scelta
     * dell'utente. Sostituibile nei test.
     */
    static Supplier<Set<String>> AnniConDefinitiva = () -> Principale_Derivati.AnniConDefinitiva.get();

    /** Scambi calcolati in anni con una definitiva, in attesa della scelta dell'utente, per chiave del ritiro. */
    private static final Map<String, Scambio> IN_ATTESA = new LinkedHashMap<>();

    private PoolInterne() {
    }

    /** Uno scambio calcolato: la riga da scrivere e gli ID delle gambe del ritiro sul sotto-wallet, da marcare. */
    static final class Scambio {
        final String chiave;
        final String[] riga;
        final List<String> gambeRitiro;

        Scambio(String chiave, String[] riga, List<String> gambeRitiro) {
            this.chiave = chiave;
            this.riga = riga;
            this.gambeRitiro = gambeRitiro;
        }
    }

    /** Un versamento o un ritiro: le gambe del sotto-wallet dello stesso secondo e dello stesso verso. */
    private static final class Operazione {
        final long istante;
        final String istanteID;
        final boolean versamento;
        final Map<String, BigDecimal> quantita = new TreeMap<>();
        final Map<String, String[]> gambe = new TreeMap<>();

        Operazione(long istante, String istanteID, boolean versamento) {
            this.istante = istante;
            this.istanteID = istanteID;
            this.versamento = versamento;
        }
    }

    /**
     * Paragrafo HTML per il riquadro del resoconto, o stringa vuota se l'importazione non ha toccato nessuna pool.
     */
    public static String TestoResoconto() {
        if (ScambiImportazione <= 0 && NonRicostruitiImportazione <= 0) return "";
        StringBuilder sb = new StringBuilder();
        if (ScambiImportazione > 0) {
            sb.append("<b><center>SCAMBI DELLE POOL INTERNE REGISTRATI : ").append(ScambiImportazione).append("</b><br><br>")
                    .append("<center>Una pool interna dell'exchange (come il Liquid Swap di Binance) restituisce le due monete in")
                    .append(" proporzioni diverse da quelle versate, perché nel frattempo ne scambia una parte.<br>")
                    .append("<center>Per ogni ritiro questo scambio è stato registrato sul sotto-wallet della pool, subito prima del")
                    .append(" ritiro: il costo di carico passa dalla moneta data a quella ricevuta.<br>")
                    .append("<center>Il conteggio comprende anche i ritiri che erano già in archivio.");
        }
        if (NonRicostruitiImportazione > 0) {
            if (sb.length() > 0) sb.append("<br><br>");
            sb.append("<b><center>RITIRI DALLE POOL NON RICOSTRUITI : ").append(NonRicostruitiImportazione).append("</b><br><br>")
                    .append("<center>Per questi ritiri lo scambio della pool non si ricava dalle righe del file: un versamento o un")
                    .append(" ritiro con una moneta sola, versamenti non ancora importati o quantità che non tornano con uno scambio.<br>")
                    .append("<center>La differenza resta sul sotto-wallet della pool e compare fra le giacenze negative.");
        }
        return sb.toString();
    }

    /**
     * Ricostruisce, sull'intero archivio, gli scambi delle pool dei sotto-wallet indicati di {@code exchange} e scrive quelli che
     * mancano.
     *
     * @param exchange    {@code [3]} dei movimenti ({@code nomeExchange} della configurazione)
     * @param sottoWallet i sotto-wallet che sono pool ({@code sottoWalletPool})
     * @param speculari   {@code walletSpecularePerCausale} della configurazione: le causali che portano le monete sul sotto-wallet
     * @return gli scambi scritti
     */
    public static int Chiudi(String exchange, Collection<String> sottoWallet, Map<String, String> speculari) {
        if (exchange == null || sottoWallet == null || sottoWallet.isEmpty() || speculari == null) return 0;
        //Importazione abbandonata per mancanza di connessione: non si scrive niente e non si marca niente, si riprova la prossima volta
        if (AttesaConnessione.Abortita()) return 0;
        Set<String> anniBloccati = null;
        List<Scambio> daScrivere = new ArrayList<>();
        int nonRicostruiti = 0;
        for (String sw : sottoWallet) {
            Set<String> causali = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (Map.Entry<String, String> e : speculari.entrySet()) {
                if (e.getValue() != null && e.getValue().trim().equalsIgnoreCase(sw.trim())) causali.add(e.getKey().trim());
            }
            if (causali.isEmpty()) continue;
            Calcolo c = Calcola(exchange.trim(), sw.trim(), causali);
            nonRicostruiti += c.nonRicostruiti;
            for (Scambio s : c.scambi) {
                if (anniBloccati == null) anniBloccati = AnniConDefinitiva.get();
                if (anniBloccati.contains(s.riga[1].substring(0, 4))) {
                    synchronized (IN_ATTESA) {
                        IN_ATTESA.putIfAbsent(s.chiave, s);
                    }
                } else {
                    daScrivere.add(s);
                }
            }
        }
        NonRicostruitiImportazione += nonRicostruiti;
        int scritti = Scrivi(daScrivere);
        ScambiImportazione += scritti;
        return scritti;
    }

    /** L'esito del calcolo su un sotto-wallet: gli scambi da scrivere e i ritiri non ricostruiti che lo lasciano negativo. */
    static final class Calcolo {
        final List<Scambio> scambi = new ArrayList<>();
        int nonRicostruiti = 0;
    }

    /** Il calcolo, senza scrivere niente: gli scambi che mancano ai ritiri non ancora decisi. */
    static Calcolo Calcola(String exchange, String sottoWallet, Set<String> causali) {
        Calcolo esito = new Calcolo();
        //Le operazioni, in ordine di tempo (a parità di secondo i versamenti prima dei ritiri)
        Map<String, Operazione> perChiave = new TreeMap<>();
        Set<String> ritiriConScambio = new java.util.HashSet<>();
        for (String[] v : MappaCryptoWallet.values()) {
            if (v == null || v.length <= Derivati.CAMPO_DATI || v[3] == null || !v[3].trim().equalsIgnoreCase(exchange)) continue;
            if (v[4] == null || !v[4].trim().equalsIgnoreCase(sottoWallet)) continue;
            String gia = Derivati.Dati(v).get(CHIAVE_RITIRO);
            if (gia != null && !gia.isBlank()) {
                ritiriConScambio.add(gia);
                continue;
            }
            if (!"TI".equalsIgnoreCase(Categoria(v)) || v[7] == null || !causali.contains(v[7].trim())) continue;
            boolean entrata = !Funzioni.noData(v[11]) && Positiva(v[13]) != null && Funzioni.noData(v[8]);
            boolean uscita = !Funzioni.noData(v[8]) && Positiva(v[10]) != null && Funzioni.noData(v[11]);
            if (entrata == uscita) continue;
            String istanteID = v[0].split("_")[0];
            long istante = FunzioniDate.ConvertiDataIDinLong(istanteID);
            String chiave = istanteID + (entrata ? "0" : "1");
            Operazione op = perChiave.computeIfAbsent(chiave, k -> new Operazione(istante, istanteID, entrata));
            String moneta = (entrata ? v[11] : v[8]).trim();
            op.quantita.merge(moneta, Positiva(entrata ? v[13] : v[10]), BigDecimal::add);
            op.gambe.put(moneta, v);
        }
        //Monete rese incerte, dall'istante indicato, da un'operazione che non ha esattamente due monete
        Map<String, Long> incerteDa = new TreeMap<>();
        Map<String, List<Operazione>> perPool = new TreeMap<>();
        for (Operazione op : perChiave.values()) {
            if (op.quantita.size() != 2) {
                for (String m : op.quantita.keySet()) incerteDa.merge(m, op.istante, Math::min);
                continue;
            }
            perPool.computeIfAbsent(String.join("/", op.quantita.keySet()), k -> new ArrayList<>()).add(op);
        }
        Map<String, BigDecimal> saldiFinali = SaldiSottoWallet(exchange, sottoWallet);
        for (Map.Entry<String, List<Operazione>> pool : perPool.entrySet()) {
            String[] monete = pool.getKey().split("/");
            long incerta = Math.min(incerteDa.getOrDefault(monete[0], Long.MAX_VALUE), incerteDa.getOrDefault(monete[1], Long.MAX_VALUE));
            BigDecimal versatoA = BigDecimal.ZERO;
            BigDecimal versatoB = BigDecimal.ZERO;
            BigDecimal liquidita = BigDecimal.ZERO;
            int scala = SCALA_MINIMA;
            for (Operazione op : pool.getValue()) {
                for (BigDecimal q : op.quantita.values()) scala = Math.max(scala, q.stripTrailingZeros().scale());
            }
            boolean negativa = saldiFinali.getOrDefault(monete[0], BigDecimal.ZERO).signum() < 0
                    || saldiFinali.getOrDefault(monete[1], BigDecimal.ZERO).signum() < 0;
            for (Operazione op : pool.getValue()) {
                BigDecimal a = op.quantita.get(monete[0]);
                BigDecimal b = op.quantita.get(monete[1]);
                if (op.versamento) {
                    versatoA = versatoA.add(a);
                    versatoB = versatoB.add(b);
                    liquidita = liquidita.add(a.multiply(b).sqrt(MC));
                    continue;
                }
                String chiave = ChiaveRitiro(pool.getKey(), op.istanteID);
                boolean deciso = ritiriConScambio.contains(chiave) || Marcato(op);
                if (op.istante >= incerta || liquidita.signum() <= 0) {
                    if (!deciso && negativa) esito.nonRicostruiti++;
                    continue;
                }
                BigDecimal ritirata = a.multiply(b).sqrt(MC);
                if (ritirata.compareTo(liquidita.multiply(ECCESSO_MASSIMO)) > 0) {
                    //Più liquidità di quella versata: mancano versamenti, lo stato della pool non si conosce più
                    if (!deciso && negativa) esito.nonRicostruiti++;
                    incerta = op.istante;
                    continue;
                }
                boolean chiude = ritirata.compareTo(liquidita.multiply(TOLLERANZA_CHIUSURA)) >= 0;
                BigDecimal chiusoA;
                BigDecimal chiusoB;
                if (chiude) {
                    chiusoA = versatoA;
                    chiusoB = versatoB;
                } else {
                    BigDecimal quota = ritirata.divide(liquidita, MC);
                    chiusoA = versatoA.multiply(quota).setScale(scala, RoundingMode.HALF_UP);
                    chiusoB = versatoB.multiply(quota).setScale(scala, RoundingMode.HALF_UP);
                }
                versatoA = versatoA.subtract(chiusoA);
                versatoB = versatoB.subtract(chiusoB);
                liquidita = chiude ? BigDecimal.ZERO : liquidita.subtract(ritirata);
                //Data dalla pool se positiva, ricevuta se negativa
                BigDecimal dataA = chiusoA.subtract(a);
                BigDecimal dataB = chiusoB.subtract(b);
                if (deciso || (dataA.signum() == 0 && dataB.signum() == 0)) {
                    if (ritiriConScambio.contains(chiave) && !Marcato(op)) Marca(op.gambe.values(), SCAMBIO_CREATO);
                    continue;
                }
                if (dataA.signum() * dataB.signum() >= 0) {
                    //Stesso segno (o una sola moneta cambiata): non è uno scambio
                    if (negativa) esito.nonRicostruiti++;
                    continue;
                }
                boolean daA = dataA.signum() > 0;
                String[] riga = RigaScambio(op, pool.getKey(), daA ? monete[0] : monete[1], (daA ? dataA : dataB),
                        daA ? monete[1] : monete[0], (daA ? dataB : dataA).negate(), chiave);
                if (riga == null) {
                    if (negativa) esito.nonRicostruiti++;
                    continue;
                }
                List<String> gambe = new ArrayList<>();
                for (String[] g : op.gambe.values()) gambe.add(g[0]);
                esito.scambi.add(new Scambio(chiave, riga, gambe));
            }
        }
        return esito;
    }

    /** La chiave di un ritiro: la coppia della pool e il secondo, nella forma dell'ID ({@code ATOM/BUSD@20220906120000}). */
    static String ChiaveRitiro(String pool, String istanteID) {
        return pool + "@" + istanteID;
    }

    /**
     * La riga dello scambio, nello stesso secondo del ritiro e prima delle sue gambe ({@code numMovimento} 0). Il valore è quello
     * della moneta ricevuta al ritiro, dalla gamba del ritiro (la regola di {@link Prezzi#OrdineGambe}: l'entrata, l'uscita se
     * l'entrata non ha prezzo), senza cercare prezzi; senza prezzo su nessuna delle due lo cerca {@link MovimentiCrypto#creaMovimento}.
     */
    private static String[] RigaScambio(Operazione op, String pool, String monetaData, BigDecimal qtaData, String monetaRicevuta,
            BigDecimal qtaRicevuta, String chiave) {
        String[] gambaData = op.gambe.get(monetaData);
        String[] gambaRicevuta = op.gambe.get(monetaRicevuta);
        Moneta out = MonetaDaGamba(gambaData, qtaData.negate());
        Moneta in = MonetaDaGamba(gambaRicevuta, qtaRicevuta);
        String prezzo = null;
        String info = null;
        for (Object[] g : new Object[][]{{gambaRicevuta, qtaRicevuta}, {gambaData, qtaData}}) {
            BigDecimal unitario = Unitario((String[]) g[0]);
            if (unitario == null) continue;
            prezzo = unitario.multiply((BigDecimal) g[1]).setScale(2, RoundingMode.HALF_UP).toPlainString();
            info = ((String[]) g[0])[40];
            break;
        }
        String identificazione = gambaData[0].split("_")[1];
        if (identificazione.startsWith(OrdineTrasferimenti.MARCATORE)) identificazione = identificazione.substring(1);
        String nota = "Scambio fatto dalla pool " + pool + " fra il versamento e il ritiro del "
                + FunzioniDate.ConvertiDatadaLongAlSecondo(op.istante)
                + ", ricavato dalle quantità versate e ritirate";
        String[] t = MovimentiCrypto.creaMovimento(out, in, gambaData[3], gambaData[4], op.istante, prezzo, null, 0, 1, null,
                nota, "A", "", null, identificazione);
        if (t == null) return null;
        if (prezzo != null && info != null && !info.isBlank()) t[40] = info;
        if (t.length > 41) t[41] = DocumentiFonte.SoloOrigine(gambaData[41]);
        Map<String, String> dati = new LinkedHashMap<>();
        dati.put(CHIAVE_RITIRO, chiave);
        Derivati.ImpostaDati(t, dati);
        return t;
    }

    private static Moneta MonetaDaGamba(String[] g, BigDecimal qta) {
        Moneta m = new Moneta();
        boolean entrata = Funzioni.noData(g[8]);
        m.Moneta = (entrata ? g[11] : g[8]).trim();
        m.Tipo = entrata ? g[12] : g[9];
        m.MonetaAddress = entrata ? g[28] : g[26];
        m.Rete = Funzioni.TrovaReteDaID(g[0]);
        m.Qta = qta.stripTrailingZeros().toPlainString();
        return m;
    }

    /** Il prezzo unitario della moneta di una gamba, dal suo valore; {@code null} se la gamba non ha prezzo. */
    private static BigDecimal Unitario(String[] g) {
        if (g == null || !"SI".equalsIgnoreCase(g[32])) return null;
        BigDecimal valore = Positiva(g[15]);
        BigDecimal qta = Positiva(Funzioni.noData(g[8]) ? g[13] : g[10]);
        if (valore == null || qta == null) return null;
        return valore.divide(qta, MC);
    }

    /** Scrive gli scambi tutti insieme e marca le gambe dei loro ritiri. */
    private static int Scrivi(List<Scambio> scambi) {
        if (scambi.isEmpty()) return 0;
        List<String[]> righe = new ArrayList<>();
        for (Scambio s : scambi) righe.add(s.riga);
        int scritti = Importazioni.ScriviListaSuMappaCrypto(righe, false, 0)[0];
        //Scrittura rifiutata (importazione abbandonata): i ritiri restano da decidere. Altrimenti uno scambio non scritto ne ha
        //già uno uguale in archivio (deduplica per chiave logica) e il ritiro è deciso lo stesso
        if (AttesaConnessione.Abortita()) return 0;
        for (Scambio s : scambi) {
            List<String[]> gambe = new ArrayList<>();
            for (String id : s.gambeRitiro) {
                String[] g = MappaCryptoWallet.get(id);
                if (g != null) gambe.add(g);
            }
            Marca(gambe, SCAMBIO_CREATO);
        }
        if (scritti > 0) Principale.TabellaCryptodaAggiornare = true;
        return scritti;
    }

    private static boolean Marcato(Operazione op) {
        for (String[] g : op.gambe.values()) {
            String m = Derivati.Dati(g).get(CHIAVE_SCAMBIO);
            if (m != null && !m.isBlank()) return true;
        }
        return false;
    }

    private static void Marca(Collection<String[]> gambe, String valore) {
        for (String[] g : gambe) {
            Map<String, String> d = Derivati.Dati(g);
            d.put(CHIAVE_SCAMBIO, valore);
            Derivati.ImpostaDati(g, d);
        }
    }

    /** Saldo di ogni moneta del sotto-wallet dopo tutti i movimenti. */
    private static Map<String, BigDecimal> SaldiSottoWallet(String exchange, String sottoWallet) {
        Map<String, BigDecimal> s = new TreeMap<>();
        for (String[] v : MappaCryptoWallet.values()) {
            if (v == null || v[3] == null || !v[3].trim().equalsIgnoreCase(exchange)) continue;
            if (v[4] == null || !v[4].trim().equalsIgnoreCase(sottoWallet)) continue;
            Aggiungi(s, v[8], v[10]);
            Aggiungi(s, v[11], v[13]);
        }
        return s;
    }

    private static void Aggiungi(Map<String, BigDecimal> s, String moneta, String qta) {
        if (Funzioni.noData(moneta) || Funzioni.noData(qta)) return;
        try {
            s.merge(moneta.trim(), new BigDecimal(qta.trim()), BigDecimal::add);
        } catch (NumberFormatException ex) {
            //quantità non numerica: non conta
        }
    }

    /** Il valore assoluto di una quantità, {@code null} se vuota, non numerica o zero. */
    private static BigDecimal Positiva(String q) {
        if (Funzioni.noData(q)) return null;
        try {
            BigDecimal b = new BigDecimal(q.trim()).abs();
            return b.signum() == 0 ? null : b;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String Categoria(String[] v) {
        String[] id = v[0].split("_");
        return id.length > 4 ? id[4] : "";
    }

    /** Gli scambi in anni con una dichiarazione definitiva, in attesa della scelta dell'utente nel resoconto. */
    static List<Scambio> InAttesa() {
        synchronized (IN_ATTESA) {
            return new ArrayList<>(IN_ATTESA.values());
        }
    }

    /** @return gli anni degli scambi in attesa, in ordine */
    static Set<String> AnniInAttesa() {
        Set<String> anni = new TreeSet<>();
        for (Scambio s : InAttesa()) anni.add(s.riga[1].substring(0, 4));
        return anni;
    }

    /**
     * Scrive gli scambi in attesa, come se l'anno non avesse una definitiva. Chi chiama fa ricalcolare.
     *
     * @return quanti scambi sono stati scritti
     */
    static int ScriviInAttesa() {
        List<Scambio> scambi = InAttesa();
        synchronized (IN_ATTESA) {
            IN_ATTESA.clear();
        }
        return Scrivi(scambi);
    }

    /** Dimentica gli scambi in attesa senza marcare niente: alla prossima importazione si ripropongono. */
    static void ScartaInAttesa() {
        synchronized (IN_ATTESA) {
            IN_ATTESA.clear();
        }
    }

    /** Lascia i ritiri in attesa come sono: le loro gambe si marcano, così non si ripropongono alle importazioni successive. */
    static void LasciaInAttesa() {
        List<Scambio> scambi = InAttesa();
        synchronized (IN_ATTESA) {
            IN_ATTESA.clear();
        }
        for (Scambio s : scambi) {
            List<String[]> gambe = new ArrayList<>();
            for (String id : s.gambeRitiro) {
                String[] g = MappaCryptoWallet.get(id);
                if (g != null) gambe.add(g);
            }
            Marca(gambe, SCAMBIO_LASCIATO);
        }
    }
}
