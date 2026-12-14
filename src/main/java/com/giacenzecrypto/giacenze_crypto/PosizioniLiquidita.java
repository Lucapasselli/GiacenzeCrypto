package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Posizioni di liquidità rappresentate da un NFT (Orca Whirlpool, Uniswap V3 e fork): riconoscimento e quantità dell'NFT nei libri.
 *
 * <p>Sulla catena l'NFT è solo la chiave della posizione e resta 1 finché non viene bruciato: aggiunte e ritiri cambiano la liquidità
 * {@code L} scritta nel conto della posizione. Nei libri l'NFT resta 1 finché la posizione è aperta e aggiunte e ritiri parziali
 * muovono solo il costo (decisione D-P5-bis dell'08/12/2026, {@code Analisi_Token_Posizione_Pool.md}, che sostituisce la quantità che
 * seguiva la liquidità): un'aggiunta ha la gamba NFT a quantità {@code 0}, un ritiro parziale a {@code -0}. La pila dell'NFT si scarica
 * in LIFO sulle <b>quote della posizione</b> ({@link #CHIAVE_QUOTE}, decisione del 09/12/2026): l'apertura vale 1, un'aggiunta la sua
 * parte del valore della posizione, un ritiro parziale toglie la sua parte delle quote. Il ritiro di tutto, la chiusura e il burn
 * insieme al ritiro fanno uscire l'NFT intero; un'aggiunta su un NFT a quantità zero nei libri è una riapertura e lo fa rientrare intero.</p>
 *
 * <p>Quantità e quote non si scrivono una volta per sempre: ogni riga porta nel campo dati il suo ingresso (liquidità dagli eventi,
 * percentuale scelta a mano, «chiude») e {@link #RicalcolaQuantita} rifà in ordine di ID le quantità e le quote di tutte le righe
 * dell'NFT. Annullare o riclassificare un ritiro rimette a posto le righe successive, e un'uscita dell'NFT sulla catena (chiusura,
 * burn, invio) prende il residuo, mai un 1 letterale. Righe senza ingresso: un'entrata carica la quantità importata, un'uscita
 * chiude. Sugli archivi senza aggiunte né ritiri parziali (posizioni aperte e chiuse per intero) le righe non cambiano.</p>
 */
public class PosizioniLiquidita {

    /** Liquidità aggiunta o tolta dalla riga (dagli eventi del protocollo). */
    static final String CHIAVE_DELTA_L = "posDeltaL";
    /** Liquidità della posizione prima della riga (dagli eventi del protocollo). */
    static final String CHIAVE_L_PRIMA = "posLPrima";
    /** Percentuale della posizione ritirata, scelta a mano (0-100). */
    static final String CHIAVE_QUOTA = "posQuota";
    /**
     * Valore in euro della posizione subito prima di un'aggiunta (09/12/2026, quote della posizione): decide le quote dell'aggiunta
     * quando mancano gli eventi del protocollo ({@link #RapportoAggiunta}). Lo propone la classificazione ({@link #ValorePrimaProposto}):
     * valutazione automatica della posizione, o il costo nei libri se non riesce. Si può scrivere a mano.
     */
    static final String CHIAVE_VALORE_PRIMA = "posValorePrima";
    /** Da dove viene {@link #CHIAVE_VALORE_PRIMA}: {@link #FONTE_VALUTAZIONE}, {@link #FONTE_COSTO} o {@link #FONTE_MANO}. Solo per spiegarlo. */
    static final String CHIAVE_VALORE_PRIMA_FONTE = "posValorePrimaFonte";
    static final String FONTE_VALUTAZIONE = "valutazione";
    static final String FONTE_COSTO = "costo";
    static final String FONTE_MANO = "mano";
    /** La riga chiude la posizione: esce tutto il residuo. */
    static final String CHIAVE_CHIUDE = "posChiude";
    /**
     * Quote della posizione che la gamba NFT della riga carica o scarica dalla pila dell'NFT, calcolate da {@link #RicalcolaQuantita}
     * (mai un ingresso). Scritte solo dove sono diverse dalla quantità della gamba: aggiunte, ritiri parziali e, dopo di loro, chiusure
     * e trasferimenti. Chi tiene la pila (motore, quadro RT, Giacenze a data) le usa al posto della quantità ({@link #QtaPila}).
     */
    static final String CHIAVE_QUOTE = "posQuote";
    /**
     * Da dove vengono le quote di un'aggiunta, scritto da {@link #RicalcolaQuantita} su ogni gamba: {@code eventi}, {@code stima} o
     * {@code valore <euro> <fonte>}. Solo per il tooltip, non entra nell'impronta.
     */
    static final String CHIAVE_QUOTE_DA = "posQuoteDa";
    /** La quota del costo usata fino al 09/12/2026 al posto delle quote: il ricalcolo la toglie dalle righe. */
    private static final String CHIAVE_QUOTA_COSTO_VECCHIA = "posQuotaCosto";
    /**
     * Percentuale della posizione che la gamba porta, calcolata da {@link #RicalcolaQuantita} sulle quote presenti prima della riga: per il
     * ritiro parziale la parte che esce (divisa per valore: con due gambe 37,5 e 12,5 per un ritiro del 50%), per l'aggiunta l'aumento
     * (con due gambe da 100 € su una posizione da 600 €, 16,67 ciascuna). Solo per mostrarla nella cella della quantità
     * ({@link #TestoQuantita}), il motore non la legge e non entra nell'impronta.
     */
    static final String CHIAVE_QUOTA_POSIZIONE = "posQuotaPosizione";
    /**
     * Percentuale della posizione ritirata, o aggiunta, da tutta la transazione (50 e 33,33 negli esempi di sopra), per le spiegazioni.
     * Solo resa, come la precedente.
     */
    static final String CHIAVE_QUOTA_RITIRO = "posQuotaRitiro";
    /** Le chiavi di sopra: i soli ingressi del ricalcolo. */
    static final Set<String> CHIAVI_INGRESSI = Set.of(CHIAVE_DELTA_L, CHIAVE_L_PRIMA, CHIAVE_QUOTA, CHIAVE_VALORE_PRIMA, CHIAVE_CHIUDE,
            CHIAVE_VALORE_PRIMA_FONTE);

    /** Nomi estesi dei position manager EVM (Uniswap V3 verificato sui dati). */
    private static final Set<String> NOMI_POSITION_MANAGER = Set.of(
            "uniswap v3 positions nft-v1",
            "pancake v3 positions nft-v1",
            "sushiswap v3 positions nft-v1",
            "slipstream position nft v1");

    private static final MathContext MC = new MathContext(40, RoundingMode.HALF_EVEN);
    /** Decimali delle quantità scritte nelle righe. */
    private static final int DECIMALI = 18;

    // ------------------------------------------------------------------------------------------------------ riconoscimento

    /**
     * @param simbolo nome della moneta ({@code [8]} o {@code [11]})
     * @param nome nome esteso ({@code [25]} o {@code [27]})
     * @param tipo tipologia ({@code [9]} o {@code [12]})
     * @return vero per l'NFT di una posizione di liquidità. Orca dal simbolo {@code OWP} (le posizioni Token-2022 hanno nome
     *         {@code OWP xxxx...yyyy}, le vecchie {@code Orca Whirlpool Position}), gli EVM dal nome del position manager
     */
    static boolean IsNFTPosizione(String simbolo, String nome, String tipo) {
        if (tipo == null || !tipo.trim().equalsIgnoreCase("NFT")) return false;
        String s = simbolo == null ? "" : simbolo.trim();
        String n = nome == null ? "" : nome.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("OWP ") || s.equals("OWP") || n.equals("orca whirlpool position") || n.startsWith("owp ")) return true;
        return NOMI_POSITION_MANAGER.contains(n);
    }

    /** @return vero se la gamba in uscita ({@code uscita}) o in entrata della riga è l'NFT di una posizione */
    static boolean Gamba(String[] v, boolean uscita) {
        if (v == null || v.length < 28) return false;
        return uscita ? IsNFTPosizione(v[8], v[25], v[9]) : IsNFTPosizione(v[11], v[27], v[12]);
    }

    // ------------------------------------------------------------------------------------------------------ ordine delle gambe

    /**
     * Ordine delle gambe di una transazione con l'NFT di una posizione (regola dell'utente del 09/12/2026, vale sempre): gli E-Money
     * token, o se nella transazione non ce ne sono le stablecoin, <b>entrano per ultimi nella posizione ed escono per primi</b>. In
     * entrata la loro gamba carica il lotto più recente della pila dell'NFT, in uscita la loro gamba lo scarica per prima: la
     * stablecoin che esce porta con sé il costo con cui era entrata e non quello delle cripto versate. Senza la regola decideva
     * l'ordine degli ID, cioè l'ordine in cui l'importazione aveva scritto le gambe.
     *
     * <p><b>Solo quando le righe nascono, mai nel motore</b> (decisione dell'utente del 10/12/2026): all'importazione DeFi
     * ({@code ScritturaMovimentiDefi}, sulle righe appena scritte) e alla classificazione delle posizioni, automatica o a mano
     * ({@link #Scrivi}, sulle righe nuove). Le righe già in archivio non si riordinano: il pregresso deve restare identico, e la regola
     * vale per le transazioni importate o classificate da oggi in avanti.</p>
     *
     * <p>Le righe si scambiano fra gli ID che la transazione ha già (stesso secondo, stesso segmento 1, stessa categoria): l'insieme
     * degli ID non cambia e la mappa non subisce modifiche strutturali. Tutte le copie delle regole di carico e scarico, che scorrono
     * la mappa in ordine di ID, vedono lo stesso ordine. I riferimenti {@code [20]} che citano gli ID scambiati si aggiornano. Nessuna
     * voce di storico: è un ordinamento, come {@link OrdineTrasferimenti}, il lignaggio {@code [42]} resta sulla riga.</p>
     *
     * <p>E-Money secondo la sezione dell'utente alla data ({@link Funzioni#RitornaTipoCrypto}), stablecoin secondo gli elenchi del
     * pulsante dei token standard ({@code EmoneyToken.json}, {@code stablecoinDubbie} e {@code stablecoinAltre} di {@code Simboli.json}).</p>
     *
     * @param mappa i movimenti
     * @param IDs le righe appena nate (importate o classificate): solo queste si possono riordinare fra loro
     * @return righe spostate
     */
    static int OrdinaGambe(Map<String, String[]> mappa, Collection<String> IDs) {
        if (IDs == null || IDs.isEmpty()) return 0;
        java.util.TreeSet<String> InOrdine = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        InOrdine.addAll(IDs);
        //transazione + verso + NFT + prefisso dell'ID → righe in ordine di ID
        Map<String, List<String[]>> Gruppi = new LinkedHashMap<>();
        for (String Id : InOrdine) {
            String[] v = mappa.get(Id);
            if (v == null || v.length <= 27 || v[24] == null || v[24].isBlank()) continue;
            if (v[8] == null || v[11] == null || v[8].isBlank() || v[11].isBlank()) continue;
            boolean U = Gamba(v, true), E = Gamba(v, false);
            if (U == E) continue;
            String[] p = v[0].split("_");
            if (p.length < 5) continue;
            String Chiave = v[24].trim() + "|" + v[3] + "|" + (E ? "E" : "U") + "|" + (E ? v[11].trim() : v[8].trim())
                    + "|" + p[0] + "_" + p[1] + "|" + p[p.length - 1];
            Gruppi.computeIfAbsent(Chiave, k -> new ArrayList<>()).add(v);
        }
        Set<String> Stable = null;
        int Spostate = 0;
        for (List<String[]> Righe : Gruppi.values()) {
            if (Righe.size() < 2) continue;
            boolean Entrata = Gamba(Righe.get(0), false);
            List<String[]> Prioritarie = new ArrayList<>(), Altre = new ArrayList<>();
            for (String[] v : Righe) {
                String Moneta = Entrata ? v[8].trim() : v[11].trim();
                String Tipo = Entrata ? v[9] : v[12];
                if (Tipo != null && Funzioni.RitornaTipoCrypto(Moneta, v[1].trim(), Tipo.trim()).equalsIgnoreCase("EMoney")) Prioritarie.add(v);
                else Altre.add(v);
            }
            if (Prioritarie.isEmpty()) {
                if (Stable == null) Stable = Stablecoin();
                Altre.clear();
                for (String[] v : Righe) {
                    String Moneta = (Entrata ? v[8] : v[11]).trim().toUpperCase(Locale.ROOT);
                    if (Stable.contains(Moneta)) Prioritarie.add(v);
                    else Altre.add(v);
                }
            }
            if (Prioritarie.isEmpty() || Altre.isEmpty()) continue;
            List<String[]> Voluto = new ArrayList<>();
            if (Entrata) { Voluto.addAll(Altre); Voluto.addAll(Prioritarie); }
            else { Voluto.addAll(Prioritarie); Voluto.addAll(Altre); }
            if (Voluto.equals(Righe)) continue;
            Spostate += Scambia(mappa, Righe, Voluto);
        }
        return Spostate;
    }

    /** Simboli delle stablecoin, in maiuscolo: E-Money noti al programma, stablecoin dubbie e le altre. */
    private static Set<String> Stablecoin() {
        Set<String> s = new java.util.HashSet<>();
        EmoneyToken.Elenco e = EmoneyToken.Carica();
        if (e != null) for (String x : e.simboli()) s.add(x.trim().toUpperCase(Locale.ROOT));
        for (String x : ListeSimboli.StablecoinDubbie()) s.add(x.trim().toUpperCase(Locale.ROOT));
        for (String x : ListeSimboli.StablecoinAltre()) s.add(x.trim().toUpperCase(Locale.ROOT));
        return s;
    }

    /**
     * Mette le righe di {@code Voluto} negli ID di {@code Attuale} (stesso insieme, in ordine di ID) e aggiorna i {@code [20]} delle
     * righe spostate e dei loro collegati.
     */
    private static int Scambia(Map<String, String[]> mappa, List<String[]> Attuale, List<String[]> Voluto) {
        Map<String, String> Nuovo = new HashMap<>();
        for (int i = 0; i < Voluto.size(); i++) {
            String Vecchio = Voluto.get(i)[0];
            String Id = Attuale.get(i)[0];
            if (!Vecchio.equals(Id)) Nuovo.put(Vecchio, Id);
        }
        if (Nuovo.isEmpty()) return 0;
        //Righe i cui [20] possono citare gli ID scambiati: quelle della transazione e i loro collegati, raccolti prima di spostare
        java.util.Set<String[]> DaCorreggere = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        DaCorreggere.addAll(Voluto);
        for (String[] v : Voluto) {
            if (v.length <= 20 || v[20] == null || v[20].isBlank()) continue;
            for (String id : v[20].split(",")) {
                String[] r = mappa.get(id.trim());
                if (r != null) DaCorreggere.add(r);
            }
        }
        String[] Ids = new String[Voluto.size()];
        for (int i = 0; i < Voluto.size(); i++) Ids[i] = Attuale.get(i)[0];
        for (int i = 0; i < Voluto.size(); i++) {
            String[] v = Voluto.get(i);
            v[0] = Ids[i];
            mappa.put(Ids[i], v);
        }
        for (String[] r : DaCorreggere) {
            if (r.length <= 20 || r[20] == null || r[20].isBlank()) continue;
            String[] voci = r[20].split(",");
            boolean Cambiato = false;
            for (int i = 0; i < voci.length; i++) {
                String n = Nuovo.get(voci[i].trim());
                if (n != null) { voci[i] = n; Cambiato = true; }
            }
            if (Cambiato) r[20] = String.join(",", voci);
        }
        LoggerGC.logInfo("Posizioni di liquidità: gambe della transazione riordinate (E-Money o stablecoin ultime in entrata, prime in uscita) "
                + String.join(", ", Nuovo.keySet()));
        return Nuovo.size();
    }

    // ------------------------------------------------------------------------------------------------------ opzione «come cripto»

    /**
     * Opzione personale (default {@code NO}, decisione del 09/12/2026 che sostituisce l'opzione «token di pool non rilevanti»): negli
     * scambi l'NFT di una posizione conta come una cripto-attività, cioè come i token LP, gli aToken e i GM, che sono già {@code Crypto}.
     * Lo scambio con una cripto-attività non è rilevante e il costo passa, quello con un E-Money token o con FIAT è rilevante, e
     * valgono le opzioni sugli scambi di sempre (prima del 2023, scambi sempre rilevanti). Non esiste di proposito la scelta «mai
     * rilevante»: cripto → posizione → E-Money diventerebbe una conversione in E-Money senza nessun evento rilevante.
     * <p>Una sola regola, {@link #TipoNelloScambio}, letta dal motore, da {@code Funzioni.MovimentoRilevante} e da
     * {@code Calcoli_RW.ScambioRilevante}. Il tipo scritto nella riga resta {@code NFT}: riconoscimento, quantità e valore delle
     * posizioni lo leggono da lì.</p>
     */
    static final String OPZIONE_COME_CRIPTO = "Plusvalenze_PosizioniLiquiditaComeCripto";

    /** Nome dell'opzione nel manifest delle dichiarazioni e nelle opzioni stampate. */
    static final String NOME_OPZIONE = "NFT delle posizioni di liquidità";
    /** Valore dell'opzione attiva nel manifest e nelle opzioni stampate. */
    static final String DESCRIZIONE_OPZIONE = "trattati come cripto-attività negli scambi (lo scambio con una cripto-attività non è "
            + "rilevante e il costo di carico passa, lo scambio con un E-Money token o con FIAT è rilevante)";

    /** @return vero se l'utente ha scelto di trattare gli NFT delle posizioni come cripto-attività negli scambi */
    static boolean ComeCripto() {
        return "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_COME_CRIPTO, "NO"));
    }

    /**
     * Tipo fiscale di una gamba di uno scambio: quello di {@link Funzioni#RitornaTipoCrypto}, salvo l'NFT di una posizione con
     * l'opzione attiva, che è {@code Crypto}.
     * @param simbolo moneta della gamba ({@code [8]} o {@code [11]})
     * @param nome nome esteso della gamba ({@code [25]} o {@code [27]}), serve per le posizioni EVM
     * @param tipo tipo scritto nella riga ({@code [9]} o {@code [12]})
     * @param data data del movimento
     * @param comeCripto opzione attiva e movimento con tutte e due le gambe (uno scambio)
     */
    static String TipoNelloScambio(String simbolo, String nome, String tipo, String data, boolean comeCripto) {
        if (comeCripto && IsNFTPosizione(simbolo, nome, tipo)) return "Crypto";
        return Funzioni.RitornaTipoCrypto(simbolo, data, tipo);
    }

    /**
     * @return vero per un'aggiunta o un ritiro parziale: la gamba dell'NFT di una posizione ha quantità zero (si muove solo il costo).
     *         Il W/RW non ha lotti di solo costo e li tratta sempre come scambi che chiudono e aprono il periodo
     */
    static boolean SoloCosto(String[] v) {
        return (Gamba(v, true) && Zero(v[10])) || (Gamba(v, false) && Zero(v[13]));
    }

    private static boolean Zero(String Qta) {
        try {
            return Qta != null && !Qta.isBlank() && new BigDecimal(Qta.trim()).signum() == 0;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    /** @return vero per uno scambio fra l'NFT di una posizione e una moneta che non è FIAT: quelli che l'opzione può cambiare */
    static boolean ScambioConPosizione(String[] v) {
        if (v == null || v.length < 28 || v[8] == null || v[11] == null || v[8].isBlank() || v[11].isBlank()) return false;
        boolean U = Gamba(v, true), E = Gamba(v, false);
        if (U == E) return false;
        String Altro = U ? v[12] : v[9];
        return Altro != null && !Altro.trim().equalsIgnoreCase("FIAT");
    }

    /**
     * @param anno anno della dichiarazione ({@code yyyy})
     * @return vero se l'opzione è attiva e fino a quell'anno c'è uno scambio con una posizione: solo allora l'opzione entra fra
     *         quelle delle dichiarazioni (un costo passato da uno scambio non rilevante cambia anche gli anni successivi). Scritta
     *         sempre, farebbe risultare diversa ogni dichiarazione archiviata prima
     */
    static boolean InfluisceFinoAllAnno(String anno) {
        if (anno == null || anno.isBlank() || !ComeCripto() || Principale.MappaCryptoWallet == null) return false;
        String fine = anno.trim() + "-12-31 23:59";
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (v == null || v[1] == null || v[1].compareTo(fine) > 0) continue;
            if (ScambioConPosizione(v)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------------------ ricalcolo

    /**
     * Ricalcola le quantità dell'NFT e le quote della posizione in tutte le righe delle posizioni, in ordine di ID (lo stesso del motore).
     * Le righe di una stessa transazione (stesso {@code [24]} e {@code [3]}) che muovono lo stesso NFT sono una sola operazione.
     * <p>
     * <b>Quantità dell'NFT</b> (quella della catena, resta 1 finché la posizione è aperta):
     * <ul>
     * <li>entrata con l'NFT a zero nei libri: apertura o riapertura, entra la quantità importata (la riapertura sempre 1, anche se
     *     le gambe scritte dalla classificazione portano 1 ciascuna); un rientro da un wallet proprio porta quello che era uscito;</li>
     * <li>entrata con l'NFT già nei libri: aggiunta, gambe a {@code 0};</li>
     * <li>uscita con un ingresso minore del 100% (liquidità ritirata su liquidità presente, o quota a mano): ritiro parziale, gambe a
     *     {@code -0};</li>
     * <li>ogni altra uscita: chiude, esce il residuo.</li>
     * </ul>
     * <b>Quote della posizione</b> ({@link #CHIAVE_QUOTE}, decisione dell'utente del 09/12/2026): la pila dell'NFT si scarica in LIFO come
     * ogni altra, ma sulle quote e non sulla quantità. L'apertura vale 1 quota, divisa fra le gambe come la quantità (per valore).
     * Un'aggiunta vale {@code quote presenti × valore versato / valore della posizione subito prima} ({@link #RapportoAggiunta}), divisa
     * fra le gambe per valore. Un ritiro parziale toglie {@code quote presenti × quota ritirata}, divise fra le gambe per valore, una
     * chiusura tutte le quote, divise come la quantità. Le quote si scrivono solo dove sono diverse dalla quantità della gamba: su una
     * posizione aperta e chiusa per intero le righe non cambiano. Arrotondate a {@link #DECIMALI} e sommate così come sono scritte, quindi
     * la chiusura svuota la pila esattamente.
     *
     * @param movimenti tutte le righe dell'archivio
     * @return righe cambiate
     */
    static int RicalcolaQuantita(Collection<String[]> movimenti) {
        //NFT → transazione → righe con quell'NFT, in ordine di ID
        Map<String, LinkedHashMap<String, List<String[]>>> PerNFT = new HashMap<>();
        TreeMap<String, String[]> Ordinate = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : movimenti) {
            if (v != null && v.length > Derivati.CAMPO_DATI && (Gamba(v, true) || Gamba(v, false))) Ordinate.put(v[0], v);
        }
        if (Ordinate.isEmpty()) return 0;
        for (String[] v : Ordinate.values()) {
            String nft = Gamba(v, true) ? v[8].trim() : v[11].trim();
            String tx = (v[24] == null ? "" : v[24].trim()) + "|" + v[3] + "|" + (v[24] == null || v[24].isBlank() ? v[0] : "");
            PerNFT.computeIfAbsent(nft, k -> new LinkedHashMap<>()).computeIfAbsent(tx, k -> new ArrayList<>()).add(v);
        }
        int Cambiate = 0;
        for (Map.Entry<String, LinkedHashMap<String, List<String[]>>> e : PerNFT.entrySet()) {
            String nft = e.getKey();
            //Quantità dell'NFT nei libri, quote della posizione e valore versato netto (stima di riserva del valore della posizione)
            BigDecimal Q = BigDecimal.ZERO, U = BigDecimal.ZERO, V = BigDecimal.ZERO;
            BigDecimal UltimaUscita = BigDecimal.ZERO, UltimeQuote = BigDecimal.ZERO, UltimoValore = BigDecimal.ZERO;
            boolean Entrato = false;
            //I lotti della pila in quote, dal più recente, come li carica il motore: servono ad agganciare le uscite ai lotti interi
            java.util.ArrayDeque<BigDecimal> Lotti = new java.util.ArrayDeque<>(), LottiUsciti = new java.util.ArrayDeque<>();
            Map<String[], String> Quote = new java.util.IdentityHashMap<>();
            Map<String[], String> QuotePosizione = new java.util.IdentityHashMap<>();
            Map<String[], String> QuoteRitiro = new java.util.IdentityHashMap<>();
            Map<String[], String> QuoteDa = new java.util.IdentityHashMap<>();
            for (List<String[]> Righe : e.getValue().values()) {
                List<String[]> Uscite = new ArrayList<>(), Entrate = new ArrayList<>();
                for (String[] v : Righe) {
                    if (Gamba(v, true) && v[8].trim().equals(nft)) Uscite.add(v);
                    if (Gamba(v, false) && v[11].trim().equals(nft)) Entrate.add(v);
                }
                //Un giroconto (stessa riga in uscita e in entrata) sposta tutto il residuo
                boolean Giroconto = false;
                for (String[] v : Uscite) if (Entrate.contains(v)) Giroconto = true;
                Map<String, String> In = Ingressi(Righe);
                //Uscita di una posizione già vuota (chiusura Orca o burn Uniswap dopo il ritiro di tutto): esce zero, non 1.
                //Di un NFT mai entrato nei libri (archivio che parte a metà) la riga resta com'è e il motore la segnala
                if (!Uscite.isEmpty() && Q.signum() == 0 && Entrato) {
                    Cambiate += Distribuisci(Uscite, true, BigDecimal.ZERO);
                    UltimaUscita = BigDecimal.ZERO;
                    UltimeQuote = BigDecimal.ZERO;
                    UltimoValore = BigDecimal.ZERO;
                }
                if (!Uscite.isEmpty() && Q.signum() > 0) {
                    BigDecimal Ratio = Rapporto(In);
                    boolean Parziale = !Giroconto && !In.containsKey(CHIAVE_CHIUDE) && Ratio != null && Ratio.compareTo(BigDecimal.ONE) < 0;
                    if (Parziale) {
                        //Ritiro parziale: l'NFT resta, escono le quote Ratio × U, divise fra le gambe per valore
                        Cambiate += Distribuisci(Uscite, true, BigDecimal.ZERO);
                        List<BigDecimal> Pesi = PesiPerValore(Uscite);
                        BigDecimal Totale = U.multiply(Ratio, MC).setScale(DECIMALI, RoundingMode.DOWN);
                        List<BigDecimal> Parti = Aggancia(Dividi(Totale, Pesi), Lotti, null);
                        Totale = BigDecimal.ZERO;
                        for (int i = 0; i < Uscite.size(); i++) {
                            Quote.put(Uscite.get(i), TestoQuote(Parti.get(i)));
                            QuotePosizione.put(Uscite.get(i), TestoPercentuale(Ratio.multiply(Pesi.get(i), MC)));
                            QuoteRitiro.put(Uscite.get(i), TestoPercentuale(Ratio));
                            Totale = Totale.add(Parti.get(i));
                        }
                        U = U.subtract(Totale);
                        V = V.multiply(BigDecimal.ONE.subtract(Ratio), MC);
                    } else {
                        //Chiusura, burn, invio a un wallet proprio: escono l'NFT e tutte le quote, divise come la quantità
                        Cambiate += Distribuisci(Uscite, true, Q);
                        if (U.compareTo(Q) != 0) {
                            List<BigDecimal> Parti = Aggancia(Dividi(U, PesiPerQuantita(Uscite, true)), new java.util.ArrayDeque<>(Lotti), U);
                            for (int i = 0; i < Uscite.size(); i++) Quote.put(Uscite.get(i), TestoQuote(Parti.get(i)));
                        }
                        LottiUsciti = new java.util.ArrayDeque<>(Lotti);
                        Lotti.clear();
                        UltimaUscita = Q;
                        UltimeQuote = U;
                        UltimoValore = V;
                        Q = BigDecimal.ZERO;
                        U = BigDecimal.ZERO;
                        V = BigDecimal.ZERO;
                    }
                }
                if (!Entrate.isEmpty()) {
                    BigDecimal Importata = Somma(Entrate, false);
                    if (Q.signum() > 0 && !Giroconto && !Trasferimento(Entrate)) {
                        //Aggiunta: la quantità non cambia, entrano le quote del valore versato
                        Cambiate += Distribuisci(Entrate, false, BigDecimal.ZERO);
                        BigDecimal Versato = ValoreGambe(Entrate);
                        BigDecimal Aggiunte = U.multiply(RapportoAggiunta(In, Versato, V), MC).setScale(DECIMALI, RoundingMode.DOWN);
                        List<BigDecimal> Parti = Dividi(Aggiunte, PesiPerValore(Entrate));
                        String Da = OrigineRapporto(In, Versato);
                        for (int i = 0; i < Entrate.size(); i++) {
                            Quote.put(Entrate.get(i), TestoQuote(Parti.get(i)));
                            Lotti.push(Parti.get(i));
                            QuoteDa.put(Entrate.get(i), Da);
                            //Di quanto cresce la posizione: la parte della riga e quella di tutta la transazione
                            if (U.signum() > 0) {
                                QuotePosizione.put(Entrate.get(i), TestoPercentuale(Parti.get(i).divide(U, MC)));
                                QuoteRitiro.put(Entrate.get(i), TestoPercentuale(Aggiunte.divide(U, MC)));
                            }
                        }
                        U = U.add(Aggiunte);
                        V = V.add(Versato);
                    } else {
                        BigDecimal Delta = Importata;
                        boolean Rientro = false;
                        if (Q.signum() == 0 && UltimaUscita.signum() > 0 && Trasferimento(Entrate)) {
                            //Rientro da un altro wallet proprio: arriva quello che era uscito, con le sue quote
                            Delta = UltimaUscita;
                            Rientro = true;
                        } else if (Q.signum() == 0 && Entrato) {
                            //Riapertura dello stesso NFT dopo il ritiro di tutto: rientra intero
                            Delta = BigDecimal.ONE;
                        }
                        if (Delta.signum() > 0) {
                            Cambiate += Distribuisci(Entrate, false, Delta);
                            BigDecimal Unita = Rientro ? UltimeQuote : Delta;
                            if (Rientro) {
                                //Il motore sposta il costo: la pila che arriva è quella uscita
                                Lotti = new java.util.ArrayDeque<>(LottiUsciti);
                            }
                            if (Unita.compareTo(Delta) != 0) {
                                List<BigDecimal> Parti = Dividi(Unita, PesiPerQuantita(Entrate, false));
                                for (int i = 0; i < Entrate.size(); i++) Quote.put(Entrate.get(i), TestoQuote(Parti.get(i)));
                            } else if (!Rientro) {
                                for (String[] v : Entrate) Lotti.push(Quantita(v, false).abs());
                            }
                            Q = Q.add(Delta);
                            U = U.add(Unita);
                            V = V.add(Rientro ? UltimoValore : ValoreGambe(Entrate));
                            Entrato = true;
                        }
                    }
                }
            }
            //Quote: scritte solo dove servono, tolte dalle altre righe dell'NFT (un ritiro diventato chiusura, una riga riclassificata).
            //La vecchia quota di costo (posQuotaCosto, fino al 09/12/2026) sparisce dalle righe
            for (List<String[]> Righe : e.getValue().values()) {
                for (String[] v : Righe) {
                    boolean c0 = ScriviDato(v, CHIAVE_QUOTA_COSTO_VECCHIA, null);
                    boolean c1 = ScriviDato(v, CHIAVE_QUOTE, Quote.get(v));
                    boolean c2 = ScriviDato(v, CHIAVE_QUOTA_POSIZIONE, QuotePosizione.get(v));
                    boolean c3 = ScriviDato(v, CHIAVE_QUOTA_RITIRO, QuoteRitiro.get(v));
                    boolean c4 = ScriviDato(v, CHIAVE_QUOTE_DA, QuoteDa.get(v));
                    if (c0 || c1 || c2 || c3 || c4) Cambiate++;
                }
            }
        }
        return Cambiate;
    }

    /**
     * Il rapporto fra le quote che un'aggiunta porta e quelle presenti, cioè fra il valore versato e il valore della posizione subito
     * prima. In ordine: {@code ΔL/L} dagli eventi del protocollo (esatto), il valore della posizione prima scritto nella riga
     * ({@link #CHIAVE_VALORE_PRIMA}: valutazione automatica, costo nei libri o scritto a mano, {@link #ValorePrimaProposto}), e per
     * ultimo il valore versato netto della posizione ({@code VersatoNetto}: aperture e aggiunte al valore del giorno, meno la parte
     * ritirata). Senza nessun valore l'aggiunta vale quanto la posizione presente.
     */
    static BigDecimal RapportoAggiunta(Map<String, String> In, BigDecimal Versato, BigDecimal VersatoNetto) {
        BigDecimal dL = Numero(In.get(CHIAVE_DELTA_L)), L = Numero(In.get(CHIAVE_L_PRIMA));
        if (dL != null && L != null && L.signum() > 0) return dL.abs().divide(L, MC);
        BigDecimal Prima = Numero(In.get(CHIAVE_VALORE_PRIMA));
        if (Prima != null && Prima.signum() > 0 && Versato.signum() > 0) return Versato.divide(Prima, MC);
        if (VersatoNetto.signum() > 0 && Versato.signum() > 0) return Versato.divide(VersatoNetto, MC);
        return BigDecimal.ONE;
    }

    /** Sotto questa differenza la parte di una gamba coincide con lotti interi: è il resto degli arrotondamenti a 18 decimali. */
    private static final BigDecimal TOLLERANZA_LOTTI = new BigDecimal("1E-12");

    /**
     * Aggancia le parti delle gambe in uscita ai lotti interi della pila in quote, in LIFO e nell'ordine delle gambe: una parte che
     * differisce di meno di {@link #TOLLERANZA_LOTTI} dalla somma dei lotti più recenti diventa quella somma. Senza, un lotto diviso in
     * terzi lasciava in pila un resto di 10^-18 quote, che il dettaglio LIFO mostrava come un lotto a sé. Toglie le parti da
     * {@code Lotti}.
     *
     * @param Resto se non {@code null} l'ultima parte è il resto ({@code Resto} meno le altre), come nella chiusura, che svuota la pila
     */
    private static List<BigDecimal> Aggancia(List<BigDecimal> Parti, java.util.ArrayDeque<BigDecimal> Lotti, BigDecimal Resto) {
        List<BigDecimal> Pila = new ArrayList<>(Lotti);
        List<BigDecimal> r = new ArrayList<>();
        BigDecimal Assegnato = BigDecimal.ZERO;
        for (int i = 0; i < Parti.size(); i++) {
            BigDecimal p = Parti.get(i);
            if (Resto != null && i == Parti.size() - 1) {
                p = Resto.subtract(Assegnato).max(BigDecimal.ZERO);
            } else {
                BigDecimal c = BigDecimal.ZERO;
                for (BigDecimal l : Pila) {
                    c = c.add(l);
                    if (c.subtract(p).abs().compareTo(TOLLERANZA_LOTTI) < 0) {
                        p = c;
                        break;
                    }
                    if (c.compareTo(p) > 0) break;
                }
            }
            BigDecimal x = p;
            while (x.signum() > 0 && !Pila.isEmpty()) {
                BigDecimal l = Pila.get(0);
                if (l.compareTo(x) <= 0) {
                    x = x.subtract(l);
                    Pila.remove(0);
                } else {
                    Pila.set(0, l.subtract(x));
                    x = BigDecimal.ZERO;
                }
            }
            Assegnato = Assegnato.add(p);
            r.add(p);
        }
        Lotti.clear();
        Lotti.addAll(Pila);
        return r;
    }

    /** Quale dato ha deciso {@link #RapportoAggiunta}, nel formato di {@link #CHIAVE_QUOTE_DA}. */
    private static String OrigineRapporto(Map<String, String> In, BigDecimal Versato) {
        BigDecimal dL = Numero(In.get(CHIAVE_DELTA_L)), L = Numero(In.get(CHIAVE_L_PRIMA));
        if (dL != null && L != null && L.signum() > 0) return "eventi";
        BigDecimal Prima = Numero(In.get(CHIAVE_VALORE_PRIMA));
        if (Prima != null && Prima.signum() > 0 && Versato.signum() > 0) {
            String f = In.getOrDefault(CHIAVE_VALORE_PRIMA_FONTE, FONTE_MANO);
            return "valore " + Prima.stripTrailingZeros().toPlainString() + " " + (f.isBlank() ? FONTE_MANO : f);
        }
        return "stima";
    }

    /** Divide {@code Totale} con i pesi (somma 1): le parti per difetto, l'ultima il resto, così la somma è esatta. */
    private static List<BigDecimal> Dividi(BigDecimal Totale, List<BigDecimal> Pesi) {
        List<BigDecimal> r = new ArrayList<>();
        BigDecimal Assegnato = BigDecimal.ZERO;
        for (int i = 0; i < Pesi.size(); i++) {
            BigDecimal p = i == Pesi.size() - 1 ? Totale.subtract(Assegnato)
                    : Totale.multiply(Pesi.get(i), MC).setScale(DECIMALI, RoundingMode.DOWN);
            p = p.max(BigDecimal.ZERO);
            Assegnato = Assegnato.add(p);
            r.add(p);
        }
        return r;
    }

    /** Pesi delle gambe per quantità dell'NFT (somma 1); a pesi uguali se la somma è zero. */
    private static List<BigDecimal> PesiPerQuantita(List<String[]> Gambe, boolean Uscita) {
        BigDecimal Tot = Somma(Gambe, Uscita);
        List<BigDecimal> Pesi = new ArrayList<>();
        for (String[] v : Gambe) {
            Pesi.add(Tot.signum() > 0 ? Quantita(v, Uscita).abs().divide(Tot, MC) : BigDecimal.ONE.divide(new BigDecimal(Gambe.size()), MC));
        }
        return Pesi;
    }

    /** Somma dei valori {@code [15]} delle gambe (senza segno). */
    private static BigDecimal ValoreGambe(List<String[]> Gambe) {
        BigDecimal s = BigDecimal.ZERO;
        for (String[] v : Gambe) {
            BigDecimal x = Numero(v[15]);
            if (x != null) s = s.add(x.abs());
        }
        return s;
    }

    /** Le quote come si scrivono nel campo dati. */
    private static String TestoQuote(BigDecimal q) {
        return q.signum() == 0 ? "0" : q.stripTrailingZeros().toPlainString();
    }

    /** Una frazione (0,375) come percentuale in testo per i dati della riga ("37.5"). */
    private static String TestoPercentuale(BigDecimal Frazione) {
        return Frazione.multiply(new BigDecimal(100)).round(new MathContext(20, RoundingMode.HALF_EVEN)).stripTrailingZeros().toPlainString();
    }

    /** Pesi delle gambe per valore {@code [15]} (somma 1); a pesi uguali se un valore manca o la somma è zero. */
    private static List<BigDecimal> PesiPerValore(List<String[]> Gambe) {
        List<BigDecimal> Pesi = new ArrayList<>();
        BigDecimal Tot = BigDecimal.ZERO;
        boolean Mancante = false;
        for (String[] v : Gambe) {
            BigDecimal x = Numero(v[15]);
            if (x == null || x.signum() == 0) Mancante = true;
            else Tot = Tot.add(x.abs());
        }
        for (String[] v : Gambe) {
            if (Mancante || Tot.signum() == 0) Pesi.add(BigDecimal.ONE.divide(new BigDecimal(Gambe.size()), MC));
            else Pesi.add(Numero(v[15]).abs().divide(Tot, MC));
        }
        return Pesi;
    }

    /** Scrive (o toglie, con {@code null}) una chiave calcolata nel campo dati. @return vero se la riga è cambiata */
    private static boolean ScriviDato(String[] v, String Chiave, String Valore) {
        if (Valore == null && (v[Derivati.CAMPO_DATI] == null || !v[Derivati.CAMPO_DATI].contains(Chiave))) return false;
        Map<String, String> d = Derivati.Dati(v);
        String Vecchio = d.get(Chiave);
        if (Valore == null ? Vecchio == null : Valore.equals(Vecchio)) return false;
        if (Valore == null) d.remove(Chiave);
        else d.put(Chiave, Valore);
        Derivati.ImpostaDati(v, d);
        return true;
    }

    // ------------------------------------------------------------------------------------------------------ come si mostra

    /**
     * Il testo della cella della quantità dell'NFT di una posizione quando la quantità è zero ma la riga muove il costo (decisione
     * dell'08/12): «quota 37,5%» sul ritiro parziale (la parte della posizione che porta quella gamba: con un ritiro del 50% su due token
     * di valore 30 e 10, 37,5% e 12,5%), «quota +16,67%» sull'aggiunta (di quanto la gamba fa crescere le quote della posizione, richiesta
     * dell'utente del 09/12/2026; «solo costo +30,00 EUR» se le quote non ci sono ancora). Solo resa: i dati della riga restano {@code -0} e
     * {@code 0}. {@code null} per ogni altra cella.
     *
     * @param Uscita vero per la gamba in uscita ({@code [10]}), falso per quella in entrata ({@code [13]})
     */
    static String TestoQuantita(String[] v, boolean Uscita) {
        if (v == null || v.length <= Derivati.CAMPO_DATI || !Gamba(v, Uscita)) return null;
        BigDecimal q = Quantita(v, Uscita);
        if (q.signum() != 0) return null;
        if (Uscita) {
            String p = Derivati.Dati(v).get(CHIAVE_QUOTA_POSIZIONE);
            BigDecimal x = Numero(p);
            return x == null ? null : "quota " + Percentuale(x) + "%";
        }
        BigDecimal x = Numero(Derivati.Dati(v).get(CHIAVE_QUOTA_POSIZIONE));
        if (x != null) return "quota +" + Percentuale(x) + "%";
        BigDecimal c = CostoVersato(v);
        return c == null ? null : "solo costo +" + TestoEuro(c) + " EUR";
    }

    /** Il tooltip della stessa cella ({@link #TestoQuantita}), in HTML con una frase per riga; {@code null} se la cella è normale. */
    static String SpiegazioneQuantita(String[] v, boolean Uscita) {
        if (v == null || v.length <= Derivati.CAMPO_DATI || !Gamba(v, Uscita)) return null;
        BigDecimal q = Quantita(v, Uscita);
        if (Uscita && q.signum() == 0) {
            BigDecimal x = Numero(Derivati.Dati(v).get(CHIAVE_QUOTA_POSIZIONE));
            if (x == null) return null;
            BigDecimal t = QuotaRitiro(v, x);
            String Testo = "<html>Ritiro parziale da una posizione di liquidità.<br>L'NFT resta in giacenza, non esce nessuna quantità.<br>";
            String Lifo = "Le sue quote della posizione" + (Quote(v, v[8], true) == null ? "" : " (" + Testo(Quote(v, v[8], true)) + ")")
                    + " escono in LIFO, dai lotti più recenti.</html>";
            if (t.compareTo(x) == 0) return Testo + "Esce il " + Percentuale(x) + "% della posizione.<br>" + Lifo;
            return Testo + "Questa riga porta fuori il " + Percentuale(x) + "% della posizione.<br>"
                    + "Con le altre righe della stessa transazione esce il " + Percentuale(t) + "%.<br>" + Lifo;
        }
        if (Uscita && Quote(v, v[8], true) != null) {
            return "<html>Chiusura di una posizione di liquidità con aggiunte o ritiri.<br>"
                    + "Esce l'NFT con il costo che resta.<br>"
                    + "Ogni gamba scarica in LIFO le sue quote della posizione (" + Testo(Quote(v, v[8], true)) + ").</html>";
        }
        if (!Uscita && q.signum() == 0) {
            BigDecimal c = CostoVersato(v);
            if (c == null) return null;
            BigDecimal u = Quote(v, v[11], false);
            BigDecimal x = Numero(Derivati.Dati(v).get(CHIAVE_QUOTA_POSIZIONE));
            String Aumento = "";
            if (x != null) {
                BigDecimal t = QuotaRitiro(v, x);
                Aumento = t.compareTo(x) == 0 ? "La posizione cresce del " + Percentuale(x) + "%.<br>"
                        : "Questa riga fa crescere la posizione del " + Percentuale(x) + "%.<br>"
                        + "Con le altre righe della stessa transazione cresce del " + Percentuale(t) + "%.<br>";
            }
            return "<html>Aggiunta a una posizione di liquidità aperta.<br>L'NFT resta in giacenza con la stessa quantità.<br>"
                    + "Il costo di carico dei token versati (" + TestoEuro(c) + " EUR) si somma al suo costo.<br>" + Aumento
                    + (u == null ? "</html>" : "Entrano " + Testo(u) + " quote della posizione" + OrigineQuote(v) + ".</html>");
        }
        return null;
    }

    /**
     * La riga di una posizione di liquidità raccontata in una frase, per <i>Giro di un movimento</i> ({@code Principale_GiroMovimento}):
     * apertura, aggiunta, ritiro parziale, chiusura, uscita di una posizione già vuota. {@code null} se la riga non muove un NFT di
     * posizione. Dice l'effetto, mai cosa fare.
     */
    static String SpiegaGiro(String[] v) {
        if (v == null || v.length <= Derivati.CAMPO_DATI) return null;
        boolean U = Gamba(v, true), E = Gamba(v, false);
        if (!U && !E) return null;
        if (U && E) return "Trasferimento dell'NFT della posizione di liquidità: il costo lo segue";
        BigDecimal q = Quantita(v, U);
        BigDecimal Costo = Numero(v[16]);
        String TestoCosto = Costo == null ? "" : " (" + TestoEuro(Costo.abs()) + " euro)";
        if (E) {
            BigDecimal c = CostoVersato(v);
            BigDecimal x = Numero(Derivati.Dati(v).get(CHIAVE_QUOTA_POSIZIONE));
            String Aumento = x == null ? "" : ", la posizione cresce del " + Percentuale(x) + "%"
                    + (QuotaRitiro(v, x).compareTo(x) == 0 ? "" : " (con le altre righe della transazione del " + Percentuale(QuotaRitiro(v, x)) + "%)");
            if (q.signum() == 0) return c == null ? "Aggiunta alla posizione di liquidità: l'NFT resta 1" + Aumento
                    : "Aggiunta alla posizione di liquidità: l'NFT resta 1 e il costo di carico dei token versati (" + TestoEuro(c) + " euro) si somma al suo costo" + Aumento;
            return "Apertura della posizione di liquidità: entra l'NFT, con il valore dei token versati come costo";
        }
        if (q.signum() == 0) {
            BigDecimal x = Numero(Derivati.Dati(v).get(CHIAVE_QUOTA_POSIZIONE));
            if (x == null) return "Uscita dell'NFT di una posizione già vuota: nessun effetto sul costo";
            BigDecimal t = QuotaRitiro(v, x);
            return "Ritiro parziale dalla posizione di liquidità: l'NFT resta, esce il " + Percentuale(x) + "% della posizione"
                    + (Costo == null ? "" : " (costo " + TestoEuro(Costo.abs()) + " euro, in LIFO)")
                    + (t.compareTo(x) == 0 ? "" : ", con le altre righe della transazione il " + Percentuale(t) + "%");
        }
        return "Chiusura della posizione di liquidità: esce l'NFT con il costo che resta" + TestoCosto;
    }

    /** Le quote come si mostrano: fino a 6 decimali, all'italiana. */
    private static String Testo(BigDecimal q) {
        java.text.DecimalFormat f = new java.text.DecimalFormat("#,##0.######", java.text.DecimalFormatSymbols.getInstance(Locale.ITALY));
        return f.format(q);
    }

    /** Da dove vengono le quote di un'aggiunta, per il tooltip ({@link #CHIAVE_QUOTE_DA}). */
    private static String OrigineQuote(String[] v) {
        String d = Derivati.Dati(v).getOrDefault(CHIAVE_QUOTE_DA, "");
        if (d.equals("eventi")) return ", dalla liquidità aggiunta";
        if (d.startsWith("valore ")) {
            String[] p = d.split(" ");
            BigDecimal x = p.length > 1 ? Numero(p[1]) : null;
            String f = p.length > 2 ? p[2] : FONTE_MANO;
            String Da = FONTE_VALUTAZIONE.equals(f) ? "valutazione automatica" : FONTE_COSTO.equals(f) ? "costo nei libri" : "scritto a mano";
            return x == null ? "" : ", con la posizione che valeva " + TestoEuro(x) + " EUR prima (" + Da + ")";
        }
        return ", stimate dal valore versato nella posizione";
    }

    /** La percentuale ritirata da tutta la transazione; quella della riga se manca (righe scritte prima della chiave). */
    private static BigDecimal QuotaRitiro(String[] v, BigDecimal DellaRiga) {
        BigDecimal t = Numero(Derivati.Dati(v).get(CHIAVE_QUOTA_RITIRO));
        return t == null ? DellaRiga : t;
    }

    /** Costo caricato da un'aggiunta: quello scritto dal motore, o il valore della riga prima del calcolo. */
    private static BigDecimal CostoVersato(String[] v) {
        BigDecimal c = Numero(v[17]);
        if (c == null) c = Numero(v[15]);
        return c == null || c.signum() == 0 ? null : c.abs();
    }

    private static String Percentuale(BigDecimal x) {
        java.text.DecimalFormat f = new java.text.DecimalFormat("#,##0.##", java.text.DecimalFormatSymbols.getInstance(Locale.ITALY));
        return f.format(x);
    }

    private static String TestoEuro(BigDecimal x) {
        java.text.DecimalFormat f = new java.text.DecimalFormat("#,##0.00", java.text.DecimalFormatSymbols.getInstance(Locale.ITALY));
        return f.format(x.setScale(2, RoundingMode.HALF_UP));
    }

    /**
     * Le quote della posizione che la riga muove nella pila di {@code Moneta}, se la riga è una gamba di un NFT di posizione che le porta
     * ({@link #CHIAVE_QUOTE}); {@code null} altrimenti, e la pila usa la quantità della riga.
     *
     * @param Moneta la chiave della pila: deve essere l'NFT della gamba, mai le commissioni o la controparte
     * @param Uscita vero per la gamba in uscita ({@code [8]}), falso per quella in entrata ({@code [11]})
     */
    static BigDecimal Quote(String[] v, String Moneta, boolean Uscita) {
        if (v == null || Moneta == null || v.length <= Derivati.CAMPO_DATI || v[Derivati.CAMPO_DATI] == null
                || !v[Derivati.CAMPO_DATI].contains(CHIAVE_QUOTE)) return null;
        if (!Gamba(v, Uscita) || !(Uscita ? v[8] : v[11]).trim().equals(Moneta.trim())) return null;
        BigDecimal q = Numero(Derivati.Dati(v).get(CHIAVE_QUOTE));
        return q == null ? null : q.abs();
    }

    /**
     * La quantità con cui la gamba entra nella pila o ne esce: le quote della posizione se la riga le porta ({@link #Quote}), altrimenti
     * {@code Qta}. Unica regola per chi tiene la pila: motore delle plusvalenze, quadro RT (parte 2), Giacenze a data.
     */
    static String QtaPila(String[] v, String Moneta, boolean Uscita, String Qta) {
        BigDecimal q = Quote(v, Moneta, Uscita);
        return q == null ? Qta : q.toPlainString();
    }

    /**
     * Vero se nella pila di {@code Moneta} c'è un lotto caricato da una riga con le quote della posizione ({@link #Quote}): la pila è in
     * quote e la sua quantità non è quella dell'NFT (1,48 dopo un'aggiunta). Chi legge le rimanenze con la quantità delle righe (fine anno
     * del quadro RT) deve allora prendere tutta la pila. Solo una pila con un lotto d'aggiunta può superare la quantità dell'NFT.
     *
     * @param ColonnaID la posizione dell'ID della riga d'origine nel lotto
     */
    static boolean PilaAQuote(Collection<String[]> Lotti, int ColonnaID, String Moneta) {
        if (Lotti == null) return false;
        for (String[] l : Lotti) {
            if (l == null || l.length <= ColonnaID || l[ColonnaID] == null) continue;
            if (Quote(Principale.MappaCryptoWallet.get(l[ColonnaID]), Moneta, false) != null) return true;
        }
        return false;
    }

    /** Il testo delle quote della riga per l'impronta del ricalcolo incrementale (vuoto se non ci sono). */
    static String DatiImpronta(String[] v) {
        if (v == null || v.length <= Derivati.CAMPO_DATI || v[Derivati.CAMPO_DATI] == null
                || !v[Derivati.CAMPO_DATI].contains(CHIAVE_QUOTE)) return "";
        String q = Derivati.Dati(v).get(CHIAVE_QUOTE);
        return q == null ? "" : q;
    }

    /** Ingressi delle righe della transazione (il primo valore trovato per ogni chiave). */
    private static Map<String, String> Ingressi(List<String[]> Righe) {
        Map<String, String> r = new HashMap<>();
        for (String[] v : Righe) {
            Map<String, String> d = Derivati.Dati(v);
            for (String k : CHIAVI_INGRESSI) {
                String x = d.get(k);
                if (x != null && !x.isBlank()) r.putIfAbsent(k, x.trim());
            }
        }
        return r;
    }

    /** Frazione della posizione che la riga muove: ΔL/L dagli eventi, o la percentuale a mano. {@code null} se non c'è. */
    private static BigDecimal Rapporto(Map<String, String> In) {
        BigDecimal dL = Numero(In.get(CHIAVE_DELTA_L)), L = Numero(In.get(CHIAVE_L_PRIMA));
        if (dL != null && L != null && L.signum() > 0) return dL.abs().divide(L, MC);
        BigDecimal Quota = Numero(In.get(CHIAVE_QUOTA));
        if (Quota != null && Quota.signum() >= 0) return Quota.min(new BigDecimal(100)).divide(new BigDecimal(100), MC);
        return null;
    }

    /** Uscite verso un wallet proprio: prelievo classificato come trasferimento ({@code PTW}) o movimento interno ({@code TI}). */
    private static boolean VersoWalletProprio(List<String[]> Righe) {
        for (String[] v : Righe) {
            if (v[18] != null && v[18].contains("PTW")) return true;
            String[] p = v[0].split("_");
            if (p.length > 4 && p[p.length - 1].equalsIgnoreCase("TI")) return true;
        }
        return false;
    }

    private static boolean Trasferimento(List<String[]> Righe) {
        for (String[] v : Righe) {
            if (v[18] != null && v[18].contains("DTW")) return true;
            String[] p = v[0].split("_");
            if (p.length > 4 && p[p.length - 1].equalsIgnoreCase("TI")) return true;
        }
        return false;
    }

    /**
     * Scrive la variazione {@code Delta} (positiva) sulle gambe, in proporzione alle quantità che hanno; l'ultima gamba prende il
     * resto, così la somma è esatta e la pila si svuota senza residui. Le altre si arrotondano per difetto: arrotondate per eccesso
     * il resto poteva scendere sotto zero (di 10^-18) e dare all'ultima gamba il segno sbagliato.
     * @return righe cambiate
     */
    static int Distribuisci(List<String[]> Gambe, boolean Uscita, BigDecimal Delta) {
        BigDecimal Tot = Somma(Gambe, Uscita);
        //Le gambe portano già la variazione giusta: nessuna riscrittura (l'arrotondamento cambierebbe righe esistenti)
        if (Tot.compareTo(Delta) == 0) return 0;
        int Cambiate = 0;
        BigDecimal Assegnato = BigDecimal.ZERO;
        for (int i = 0; i < Gambe.size(); i++) {
            String[] v = Gambe.get(i);
            BigDecimal q;
            if (i == Gambe.size() - 1) {
                q = Delta.subtract(Assegnato);
            } else if (Tot.signum() > 0) {
                q = Delta.multiply(Quantita(v, Uscita).abs(), MC).divide(Tot, MC).setScale(DECIMALI, RoundingMode.DOWN);
            } else {
                q = Delta.divide(new BigDecimal(Gambe.size()), MC).setScale(DECIMALI, RoundingMode.DOWN);
            }
            Assegnato = Assegnato.add(q);
            String Nuova = (Uscita ? q.negate() : q).stripTrailingZeros().toPlainString();
            int c = Uscita ? 10 : 13;
            if (q.signum() == 0) Nuova = Uscita ? "-0" : "0";
            BigDecimal Vecchia = Numero(v[c]);
            if (Vecchia == null || Vecchia.compareTo(new BigDecimal(Nuova)) != 0) {
                v[c] = Nuova;
                Cambiate++;
            }
        }
        return Cambiate;
    }

    private static BigDecimal Somma(List<String[]> Gambe, boolean Uscita) {
        BigDecimal s = BigDecimal.ZERO;
        for (String[] v : Gambe) s = s.add(Quantita(v, Uscita).abs());
        return s;
    }

    private static BigDecimal Quantita(String[] v, boolean Uscita) {
        BigDecimal q = Numero(Uscita ? v[10] : v[13]);
        return q == null ? BigDecimal.ZERO : q;
    }

    static BigDecimal Numero(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return new BigDecimal(s.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    // ------------------------------------------------------------------------------------------------------ classificazione EVM

    /** Righe originali della transazione, codificate nel campo dati della prima riga nuova (annullamento come {@link AaveAutomatico}). */
    static final String CHIAVE_ORIGINALI = "posizioneOriginali";
    /** Campo 5 della reward delle commissioni della pool (D-P4): contiene REWARD, quindi segue la casella <i>Reward</i>. */
    static final String CAMPO5_REWARD = "REWARD POOL DI LIQUIDITA'";
    static final String CAMPO5_VERSAMENTO = "VERSAMENTO IN POSIZIONE DI LIQUIDITA'";
    static final String CAMPO5_RITIRO = "RITIRO DA POSIZIONE DI LIQUIDITA'";
    static final String CAMPO18_REWARD = AaveAutomatico.CAMPO18_REWARD;

    /** Eventi del position manager Uniswap V3 (identici nei fork): {@code tokenId} indicizzato in topic1. */
    static final String TOPIC_INCREASE = "0x3067048beee31b25b2f1681f88dac838c8bba36af25bfb2b7cf7473a5847e35f";
    static final String TOPIC_DECREASE = "0x26f6a048ee9138f2c0ce266f322cb99228e8d619ae2bff30c67f8dcf9d2377b4";
    static final String TOPIC_COLLECT = "0x40d0efd1a53d60ecbf40971b9daf7dc90178c3aadc7aab1765632738fa8b8f01";

    /** Metodi ({@code [7]}) delle transazioni che possono toccare una posizione anche fuori dalla sua pool. */
    private static final Set<String> METODI_POSIZIONE = Set.of("multicall", "collect", "decreaseliquidity", "increaseliquidity", "burn", "mint");

    /** Fonte delle ricevute, sostituibile nei test; {@code null} = i nodi di {@link AaveInteressi#Nodi}. */
    static AaveInteressi.Fonte Fonte = null;

    private static final java.util.regex.Pattern NOME_NFT_EVM = java.util.regex.Pattern.compile("^#(\\d+) \\(([^:()]+):(0x[0-9a-fA-F]{40})\\)$");

    /** Una posizione EVM conosciuta dall'archivio. */
    record Posizione(String nft, String nomeEsteso, String indirizzo, String wallet, String rete, java.math.BigInteger tokenId, String manager) {
    }

    /** Un evento del position manager per una posizione: tipo, liquidità e quantità (unità minime). */
    record Evento(String tipo, java.math.BigInteger tokenId, java.math.BigInteger liquidita, java.math.BigInteger q0, java.math.BigInteger q1) {
    }

    /** Esito di una passata. */
    static final class Esito {
        int Transazioni;
        int Righe;
        int InAnniDichiarati;
        int Lette;
        /** Transazioni lette senza eventi delle posizioni del wallet (segnate, non si rileggono). */
        int SenzaEventi;
    }

    /** Segno su una riga da classificare la cui ricevuta è stata letta e non ha eventi delle posizioni del wallet. */
    static final String CHIAVE_SENZA_EVENTI = "posNessunEvento";

    private static boolean HaEventi(com.google.gson.JsonObject ric, List<Posizione> Posizioni) {
        for (Posizione p : Posizioni) {
            for (Evento e : Eventi(ric, p.manager())) if (e.tokenId().equals(p.tokenId())) return true;
        }
        return false;
    }

    /** Le posizioni EVM dell'archivio (dai nomi degli NFT {@code #id (RETE:manager)}), per wallet. */
    static Map<String, List<Posizione>> PosizioniEvm(Collection<String[]> righe) {
        Map<String, Posizione> Viste = new LinkedHashMap<>();
        for (String[] v : righe) {
            if (v == null || v.length <= Derivati.CAMPO_DATI) continue;
            for (boolean u : new boolean[]{true, false}) {
                if (!Gamba(v, u)) continue;
                String nft = (u ? v[8] : v[11]).trim();
                java.util.regex.Matcher m = NOME_NFT_EVM.matcher(nft);
                if (!m.matches()) continue;
                Viste.putIfAbsent(v[3] + "|" + nft, new Posizione(nft, u ? v[25] : v[27], u ? v[26] : v[28], v[3], m.group(2),
                        new java.math.BigInteger(m.group(1)), m.group(3).toLowerCase(Locale.ROOT)));
            }
        }
        Map<String, List<Posizione>> PerWallet = new HashMap<>();
        for (Posizione p : Viste.values()) PerWallet.computeIfAbsent(p.wallet(), k -> new ArrayList<>()).add(p);
        return PerWallet;
    }

    private static String Categoria(String[] v) {
        String[] p = v[0].split("_");
        return p.length > 4 ? p[p.length - 1] : "";
    }

    private static boolean Commissione(String[] v) {
        return Categoria(v).equalsIgnoreCase("CM") || MovimentiCrypto.IsCampo5Commissione(v[5]);
    }

    private static String T(String s) {
        return s == null ? "" : s.trim();
    }

    private static boolean Vuoto(String s) {
        return s == null || s.isBlank();
    }

    /**
     * Le transazioni da guardare: righe da classificare (DC/PC, campo 18 e 20 vuoti) di un wallet EVM con posizioni, sulla pool di una
     * delle sue posizioni (campo 30 di una riga che muove l'NFT) o con un metodo da posizione; e le aperture senza la liquidità.
     * @return chiave della transazione (hash|wallet) → righe, in ordine di ID
     */
    static LinkedHashMap<String, List<String[]>> Candidate(Collection<String> id, Map<String, String[]> mappa) {
        Map<String, List<Posizione>> Posizioni = PosizioniEvm(mappa.values());
        LinkedHashMap<String, List<String[]>> r = new LinkedHashMap<>();
        if (Posizioni.isEmpty()) return r;
        Map<String, Set<String>> Pool = new HashMap<>();
        for (String[] v : mappa.values()) {
            if (v != null && v.length > Derivati.CAMPO_DATI && (Gamba(v, true) || Gamba(v, false)) && !Vuoto(v[30])) {
                Pool.computeIfAbsent(v[3], k -> new java.util.HashSet<>()).add(v[30].trim().toLowerCase(Locale.ROOT));
            }
        }
        //Transazioni che hanno già la liquidità (scritta sulla prima gamba)
        Set<String> ConIngresso = new java.util.HashSet<>();
        for (String[] v : mappa.values()) {
            if (v != null && v.length > Derivati.CAMPO_DATI && !Vuoto(v[24]) && Derivati.Dati(v).containsKey(CHIAVE_DELTA_L)) {
                ConIngresso.add(v[24].trim().toLowerCase(Locale.ROOT) + "|" + v[3]);
            }
        }
        Set<String> Chiavi = new java.util.HashSet<>();
        Set<String> WalletConCandidate = new java.util.HashSet<>();
        for (String x : id) {
            String[] v = mappa.get(x);
            if (v == null || v.length <= Derivati.CAMPO_DATI || Vuoto(v[24]) || !Posizioni.containsKey(v[3]) || Commissione(v)) continue;
            String cat = Categoria(v).toUpperCase(Locale.ROOT);
            boolean Apertura = cat.equals("SC") && Gamba(v, false) && !ConIngresso.contains(v[24].trim().toLowerCase(Locale.ROOT) + "|" + v[3]);
            boolean DaClassificare = (cat.equals("DC") || cat.equals("PC")) && Vuoto(v[18]) && Vuoto(v[20])
                    && !Derivati.Dati(v).containsKey(CHIAVE_SENZA_EVENTI)
                    && ((!Vuoto(v[30]) && Pool.getOrDefault(v[3], Set.of()).contains(v[30].trim().toLowerCase(Locale.ROOT)))
                        || (v[7] != null && METODI_POSIZIONE.contains(v[7].trim().toLowerCase(Locale.ROOT))));
            if (Apertura || DaClassificare) Chiavi.add(v[24].trim().toLowerCase(Locale.ROOT) + "|" + v[3]);
            if (DaClassificare) WalletConCandidate.add(v[3]);
        }
        if (Chiavi.isEmpty()) return r;
        //Le aperture senza liquidità dello stesso wallet anche se non sono fra gli ID (importate da una versione precedente, o non
        //selezionate): senza la liquidità iniziale un ritiro non sa che parte della posizione toglie
        for (String[] v : mappa.values()) {
            if (v != null && v.length > Derivati.CAMPO_DATI && !Vuoto(v[24]) && WalletConCandidate.contains(v[3]) && !Commissione(v)
                    && Categoria(v).equalsIgnoreCase("SC") && Gamba(v, false) && NOME_NFT_EVM.matcher(v[11].trim()).matches()
                    && !ConIngresso.contains(v[24].trim().toLowerCase(Locale.ROOT) + "|" + v[3])) {
                Chiavi.add(v[24].trim().toLowerCase(Locale.ROOT) + "|" + v[3]);
            }
        }
        TreeMap<String, String[]> Ordinate = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : mappa.values()) {
            if (v != null && !Vuoto(v[24]) && Chiavi.contains(v[24].trim().toLowerCase(Locale.ROOT) + "|" + v[3])) Ordinate.put(v[0], v);
        }
        for (String[] v : Ordinate.values()) r.computeIfAbsent(v[24].trim().toLowerCase(Locale.ROOT) + "|" + v[3], k -> new ArrayList<>()).add(v);
        return r;
    }

    /**
     * Legge le ricevute delle transazioni candidate (una chiamata per transazione, ai nodi di {@code nodiStorico}). Una
     * transazione senza risposta resta da classificare.
     * @param progress finestra di avanzamento (messaggio e Interrompi), {@code null} se non c'è
     * @return hash → ricevuta
     */
    static Map<String, com.google.gson.JsonObject> LeggiRicevute(Map<String, List<String[]>> Candidate, Download progress) {
        AaveInteressi.Fonte f = Fonte != null ? Fonte : AaveInteressi.Nodi;
        Map<String, com.google.gson.JsonObject> r = new HashMap<>();
        int n = 0;
        for (List<String[]> g : Candidate.values()) {
            if (progress != null && progress.FineThread()) break;
            n++;
            if (progress != null) progress.SetMessaggioAvanzamento("Posizioni di liquidità: transazione " + n + " di " + Candidate.size());
            String[] v = g.get(0);
            String hash = v[24].trim().toLowerCase(Locale.ROOT);
            if (r.containsKey(hash)) continue;
            try {
                String rete = v[34] == null ? "" : v[34].trim();
                com.google.gson.JsonObject ric = f.Ricevuta(rete, hash);
                //Reti senza nodiStorico (BASE): una ricevuta non chiede uno stato storico, bastano i nodi pubblici dell'importazione
                if (ric == null && Fonte == null) ric = RicevutaNodiPubblici(rete, hash);
                if (ric != null) r.put(hash, ric);
            } catch (Exception ex) {
                LoggerGC.ScriviErrore("Posizioni di liquidità: ricevuta non letta per la transazione " + hash + " (" + ex.getMessage() + ")");
            }
        }
        return r;
    }

    /** {@code eth_getTransactionReceipt} ai nodi pubblici della rete ({@code nodoPubblico} di {@code Reti.json}), {@code null} se nessuno risponde. */
    private static com.google.gson.JsonObject RicevutaNodiPubblici(String rete, String hash) {
        Reti.Rete r = Reti.Get(rete);
        if (r == null || r.nodoPubblico() == null) return null;
        List<String> Nodi = new ArrayList<>();
        if (r.nodoPubblico().nodiLog() != null) Nodi.addAll(r.nodoPubblico().nodiLog());
        if (r.nodoPubblico().nodiStato() != null) Nodi.addAll(r.nodoPubblico().nodiStato());
        com.google.gson.JsonArray p = new com.google.gson.JsonArray();
        p.add(hash);
        for (String url : Nodi) {
            try {
                com.google.gson.JsonElement e = OKX_WalletCarta.RpcNodo(url).chiama("eth_getTransactionReceipt", p);
                if (e != null && e.isJsonObject()) return e.getAsJsonObject();
            } catch (Exception ex) {
                //prossimo nodo
            }
        }
        return null;
    }

    /** Eventi del position manager indicato nella ricevuta. */
    static List<Evento> Eventi(com.google.gson.JsonObject ricevuta, String manager) {
        List<Evento> r = new ArrayList<>();
        com.google.gson.JsonElement logs = ricevuta == null ? null : ricevuta.get("logs");
        if (logs == null || !logs.isJsonArray()) return r;
        for (com.google.gson.JsonElement el : logs.getAsJsonArray()) {
            com.google.gson.JsonObject lg = el.getAsJsonObject();
            if (!lg.has("address") || !manager.equalsIgnoreCase(lg.get("address").getAsString())) continue;
            com.google.gson.JsonArray t = lg.getAsJsonArray("topics");
            if (t == null || t.size() < 2) continue;
            String t0 = t.get(0).getAsString().toLowerCase(Locale.ROOT);
            String tipo = t0.equals(TOPIC_INCREASE) ? "Increase" : t0.equals(TOPIC_DECREASE) ? "Decrease" : t0.equals(TOPIC_COLLECT) ? "Collect" : null;
            if (tipo == null) continue;
            java.math.BigInteger tid = new java.math.BigInteger(t.get(1).getAsString().replace("0x", ""), 16);
            String d = lg.get("data").getAsString().replace("0x", "");
            if (tipo.equals("Collect")) {
                //Collect(tokenId, recipient, amount0, amount1): recipient nel primo campo dei dati
                if (d.length() < 192) continue;
                r.add(new Evento(tipo, tid, java.math.BigInteger.ZERO, new java.math.BigInteger(d.substring(64, 128), 16),
                        new java.math.BigInteger(d.substring(128, 192), 16)));
            } else {
                if (d.length() < 192) continue;
                r.add(new Evento(tipo, tid, new java.math.BigInteger(d.substring(0, 64), 16), new java.math.BigInteger(d.substring(64, 128), 16),
                        new java.math.BigInteger(d.substring(128, 192), 16)));
            }
        }
        return r;
    }

    /**
     * Classifica le transazioni sulle posizioni EVM con gli eventi delle ricevute: raccolta di commissioni → reward (D-P4), ritiro →
     * scambio della frazione dell'NFT contro i token più reward per le commissioni raccolte insieme, aggiunta → scambio dei token
     * contro l'NFT, apertura → solo la liquidità iniziale. Tutto o niente per transazione, mai negli anni con una definitiva.
     * @param ricevute le ricevute lette ({@link #LeggiRicevute})
     */
    static Esito Classifica(LinkedHashMap<String, List<String[]>> Candidate, Map<String, com.google.gson.JsonObject> ricevute,
            Map<String, String[]> mappa, Principale_DepositiPrelievi.Esito esito) {
        Esito r = new Esito();
        r.Lette = ricevute.size();
        if (Candidate.isEmpty()) return r;
        Map<String, List<Posizione>> Posizioni = PosizioniEvm(mappa.values());
        Set<String> Dichiarati = AaveAutomatico.AnniConDefinitiva.get();
        for (List<String[]> Gruppo : Candidate.values()) {
            String[] v0 = Gruppo.get(0);
            com.google.gson.JsonObject ric = ricevute.get(v0[24].trim().toLowerCase(Locale.ROOT));
            if (ric == null) continue;
            boolean Dichiarato = false;
            for (String[] v : Gruppo) if (v[1] != null && v[1].length() >= 4 && Dichiarati.contains(v[1].substring(0, 4))) Dichiarato = true;
            if (Dichiarato) {
                r.InAnniDichiarati++;
                continue;
            }
            //Ricevuta senza eventi delle posizioni del wallet: le righe si segnano, così non si rilegge a ogni Assegnazione automatica
            if (!HaEventi(ric, Posizioni.getOrDefault(v0[3], List.of()))) {
                for (String[] v : Gruppo) {
                    String cat = Categoria(v).toUpperCase(Locale.ROOT);
                    if (Commissione(v) || !(cat.equals("DC") || cat.equals("PC")) || !Vuoto(v[18]) || !Vuoto(v[20])) continue;
                    Map<String, String> d = Derivati.Dati(v);
                    d.put(CHIAVE_SENZA_EVENTI, "1");
                    Derivati.ImpostaDati(v, d);
                }
                r.SenzaEventi++;
                continue;
            }
            Integer Righe = esito.atomico("Posizione di liquidità, transazione del " + v0[1],
                    () -> Applica(Gruppo, ric, Posizioni.getOrDefault(v0[3], List.of()), mappa), 0);
            if (Righe != null && Righe > 0) {
                r.Transazioni++;
                r.Righe += Righe;
            }
        }
        return r;
    }

    /** Liquidità della posizione prima della riga con ID {@code primaDi}, dagli ingressi delle righe precedenti. */
    static java.math.BigInteger LiquiditaPrima(String nft, String primaDi, Map<String, String[]> mappa) {
        java.math.BigInteger L = java.math.BigInteger.ZERO;
        TreeMap<String, String[]> Ordinate = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : mappa.values()) {
            if (v != null && v.length > Derivati.CAMPO_DATI && ((Gamba(v, true) && v[8].trim().equals(nft)) || (Gamba(v, false) && v[11].trim().equals(nft)))) {
                Ordinate.put(v[0], v);
            }
        }
        Set<String> Fatte = new java.util.HashSet<>();
        for (String[] v : Ordinate.headMap(primaDi, false).values()) {
            String tx = (v[24] == null ? v[0] : v[24].trim().toLowerCase(Locale.ROOT)) + "|" + v[3];
            String dL = Derivati.Dati(v).get(CHIAVE_DELTA_L);
            if (dL == null || !Fatte.add(tx)) continue;
            java.math.BigInteger d = new BigDecimal(dL).toBigInteger();
            L = Gamba(v, true) && v[8].trim().equals(nft) ? L.subtract(d) : L.add(d);
        }
        return L.max(java.math.BigInteger.ZERO);
    }

    /** Trasforma una transazione e la scrive nella mappa. @return righe scritte (0 se la transazione resta com'è) */
    private static int Applica(List<String[]> Gruppo, com.google.gson.JsonObject ric, List<Posizione> Posizioni, Map<String, String[]> mappa) {
        //Eventi delle posizioni di questo wallet
        Posizione P = null;
        List<Evento> Ev = new ArrayList<>();
        for (Posizione p : Posizioni) {
            for (Evento e : Eventi(ric, p.manager())) {
                if (e.tokenId().equals(p.tokenId())) {
                    if (P != null && P != p) return 0;   //due posizioni nella stessa transazione: a mano
                    P = p;
                    Ev.add(e);
                }
            }
        }
        if (P == null) return 0;
        Evento Inc = null, Dec = null, Col = null;
        for (Evento e : Ev) {
            switch (e.tipo()) {
                case "Increase" -> { if (Inc != null) return 0; Inc = e; }
                case "Decrease" -> { if (Dec != null) return 0; Dec = e; }
                default -> { if (Col != null) return 0; Col = e; }
            }
        }
        //Apertura: l'importazione ha già scritto lo scambio, manca solo la liquidità iniziale. Le altre righe della transazione
        //(un rimborso dell'ETH in eccesso) restano come sono
        List<String[]> Ape = new ArrayList<>();
        for (String[] v : Gruppo) {
            if (!Commissione(v) && Categoria(v).equalsIgnoreCase("SC") && Gamba(v, false) && v[11].trim().equals(P.nft())) Ape.add(v);
        }
        if (!Ape.isEmpty()) {
            if (Inc == null || Dec != null || Derivati.Dati(Ape.get(0)).containsKey(CHIAVE_DELTA_L)) return 0;
            Ingresso(Ape.get(0), Inc.liquidita(), java.math.BigInteger.ZERO);
            return Ape.size();
        }
        List<String[]> Dep = new ArrayList<>(), Pre = new ArrayList<>();
        for (String[] v : Gruppo) {
            if (Commissione(v)) continue;
            String cat = Categoria(v).toUpperCase(Locale.ROOT);
            if (cat.equals("DC") && Vuoto(v[18]) && Vuoto(v[20])) Dep.add(v);
            else if (cat.equals("PC") && Vuoto(v[18]) && Vuoto(v[20]) && !Gamba(v, true)) Pre.add(v);
            else return 0;   //altre righe nella transazione (già classificate, uscita dell'NFT...): a mano
        }
        String Primo = Gruppo.get(0)[0];
        java.math.BigInteger LPrima = LiquiditaPrima(P.nft(), Primo, mappa);
        List<String[]> Nuove = new ArrayList<>();
        List<String[]> Originali = new ArrayList<>();
        if (Inc != null && Dec == null && Col == null && Dep.isEmpty() && !Pre.isEmpty()) {
            //Aggiunta: i token versati diventano uno scambio contro l'NFT. Con la posizione svuotata (liquidità zero) è il riuso dello
            //stesso NFT, che il ricalcolo tratta come riapertura (rientra 1, D-P5-bis): la decide la quantità nei libri, non LPrima
            for (String[] v : Pre) {
                Originali.add(v);
                Nuove.add(Versamento(v, P));
            }
            Ingresso(Nuove.get(0), Inc.liquidita(), LPrima);
        } else if (Col != null && Inc == null && Pre.isEmpty() && !Dep.isEmpty()) {
            //Raccolta (con o senza ritiro): ogni deposito è capitale e commissioni, divise con le quantità degli eventi
            if (Dec != null && LPrima.signum() == 0) return 0;
            int k = 0;
            for (String[] v : Dep) {
                BigDecimal Qta = Numero(v[13]);
                if (Qta == null || Qta.signum() <= 0) return 0;
                BigDecimal Capitale = BigDecimal.ZERO;
                if (Dec != null) {
                    Capitale = Capitale(Qta, Col, Dec);
                    if (Capitale == null) return 0;
                }
                BigDecimal Fee = Qta.subtract(Capitale);
                Originali.add(v);
                if (Capitale.signum() > 0) Nuove.add(Ritiro(v, P, Capitale, Qta));
                if (Fee.signum() > 0) Nuove.add(Reward(v, Fee, Qta, Capitale.signum() > 0 ? ++k : 0));
            }
            if (Dec != null) {
                String[] PrimoRitiro = null;
                for (String[] n : Nuove) if (Gamba(n, true)) { PrimoRitiro = n; break; }
                if (PrimoRitiro == null) return 0;
                Ingresso(PrimoRitiro, Dec.liquidita(), LPrima);
            }
        } else {
            return 0;
        }
        return Scrivi(Originali, Nuove, mappa);
    }

    /**
     * Sostituisce nella mappa le righe originali con le nuove, che si citano tutte in {@code [20]}; la prima porta gli originali
     * codificati per l'annullamento.
     * @return righe scritte
     */
    private static int Scrivi(List<String[]> Originali, List<String[]> Nuove, Map<String, String[]> mappa) {
        if (Nuove.isEmpty()) return 0;
        String Codifica = AaveAutomatico.Codifica(Originali);
        for (String[] o : Originali) mappa.remove(o[0]);
        List<String> Messe = new ArrayList<>();
        for (String[] v : Nuove) {
            String id = MovimentiCrypto.getIDUnivoco(mappa, v[0]);
            if (id == null) {
                //Niente a metà: la mappa torna com'era (la classificazione a mano non ha l'Esito.atomico di quella automatica)
                for (String m : Messe) mappa.remove(m);
                for (String[] o : Originali) mappa.put(o[0], o);
                throw new IllegalStateException("ID non disponibile per " + v[0]);
            }
            v[0] = id;
            mappa.put(v[0], v);
            Messe.add(id);
        }
        for (String[] v : Nuove) {
            StringBuilder sb = new StringBuilder();
            for (String[] a : Nuove) {
                if (a == v) continue;
                if (sb.length() > 0) sb.append(',');
                sb.append(a[0]);
            }
            v[20] = sb.toString();
        }
        Map<String, String> d = Derivati.Dati(Nuove.get(0));
        d.put(CHIAVE_ORIGINALI, Codifica);
        Derivati.ImpostaDati(Nuove.get(0), d);
        //Le righe nuove nascono nell'ordine delle gambe (E-Money o stablecoin ultime in entrata e prime in uscita): solo qui e
        //all'importazione, mai nel motore (OrdinaGambe)
        OrdinaGambe(mappa, Messe);
        return Nuove.size();
    }

    /**
     * La parte di capitale del deposito: il deposito è la quantità raccolta ({@code Collect}) di uno dei due token della pool, a meno
     * di un'unità minima (Uniswap a volte ne trasferisce una in meno di quelle raccolte, visto su dati veri),
     * con i decimali che rendono intera la quantità; il capitale è la quantità del {@code DecreaseLiquidity} dello stesso token, esatta,
     * al più quanto è arrivato.
     * @return il capitale, {@code null} se il deposito non corrisponde a nessuno dei due token o a tutti e due
     */
    static BigDecimal Capitale(BigDecimal Qta, Evento Col, Evento Dec) {
        java.math.BigInteger[][] Coppie = {{Col.q0(), Dec.q0()}, {Col.q1(), Dec.q1()}};
        BigDecimal Trovato = null;
        int Trovate = 0;
        for (java.math.BigInteger[] c : Coppie) {
            for (int d = 0; d <= 36; d++) {
                BigDecimal x = Qta.movePointRight(d);
                if (x.signum() <= 0 || x.stripTrailingZeros().scale() > 0) continue;
                java.math.BigInteger Arrivate = x.toBigIntegerExact();
                if (Arrivate.subtract(c[0]).abs().compareTo(java.math.BigInteger.ONE) > 0) continue;
                Trovato = new BigDecimal(c[1].min(Arrivate)).movePointLeft(d);
                Trovate++;
                break;
            }
        }
        return Trovate == 1 ? Trovato : null;
    }

    private static void Ingresso(String[] v, java.math.BigInteger DeltaL, java.math.BigInteger LPrima) {
        Map<String, String> d = Derivati.Dati(v);
        d.put(CHIAVE_DELTA_L, DeltaL.toString());
        d.put(CHIAVE_L_PRIMA, LPrima.toString());
        Derivati.ImpostaDati(v, d);
    }

    private static String NuovoID(String[] v, String cat, int k) {
        String[] p = v[0].split("_");
        if (p.length < 5) return v[0];
        StringBuilder sb = new StringBuilder(p[0]);
        for (int i = 1; i < p.length - 2; i++) sb.append('_').append(p[i]);
        sb.append('_').append(k > 0 ? "0000" + k : p[p.length - 2]).append('_').append(cat);
        return sb.toString();
    }

    private static String Euro(BigDecimal Valore, BigDecimal Parte, BigDecimal Tutto) {
        if (Valore == null || Tutto.signum() == 0) return "0.00";
        return Valore.multiply(Parte, MC).divide(Tutto, MC).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** Prelievo dei token versati in una posizione aperta → scambio token → NFT (quantità dell'NFT dal ricalcolo). */
    private static String[] Versamento(String[] v, Posizione P) {
        String[] r = v.clone();
        r[0] = NuovoID(v, "SC", 0);
        r[5] = CAMPO5_VERSAMENTO;
        r[11] = P.nft();
        r[12] = "NFT";
        r[13] = "1";
        r[27] = P.nomeEsteso();
        r[28] = P.indirizzo();
        r[16] = "";
        r[17] = "";
        r[18] = "";
        r[19] = "";
        return r;
    }

    /** Parte di capitale di un deposito → scambio NFT → token. */
    private static String[] Ritiro(String[] v, Posizione P, BigDecimal Capitale, BigDecimal Qta) {
        String[] r = v.clone();
        r[0] = NuovoID(v, "SC", 0);
        r[5] = CAMPO5_RITIRO;
        r[8] = P.nft();
        r[9] = "NFT";
        r[10] = "-1";
        r[25] = P.nomeEsteso();
        r[26] = P.indirizzo();
        r[13] = Capitale.stripTrailingZeros().toPlainString();
        r[15] = Euro(Numero(v[15]), Capitale, Qta);
        r[16] = "";
        r[17] = "";
        r[18] = "";
        r[19] = "";
        return r;
    }

    /** Parte di commissioni di un deposito → reward (D-P4). */
    private static String[] Reward(String[] v, BigDecimal Fee, BigDecimal Qta, int k) {
        String[] r = v.clone();
        r[0] = NuovoID(v, "DC", k);
        r[5] = CAMPO5_REWARD;
        r[13] = Fee.stripTrailingZeros().toPlainString();
        r[15] = Euro(Numero(v[15]), Fee, Qta);
        r[16] = "";
        r[17] = "";
        r[18] = CAMPO18_REWARD;
        r[19] = "";
        r[21] = "Commissioni raccolte dalla posizione di liquidità";
        return r;
    }

    // ------------------------------------------------------------------------------------------------------ commissioni Orca

    /** La nota dei movimenti delle commissioni raccolte da una posizione di Orca. */
    static final String NOTA_COMMISSIONI_ORCA = "Commissioni raccolte dalla posizione di liquidità (lette dalla transazione)";

    /**
     * Divide, nelle transazioni appena importate, le commissioni raccolte da una posizione Orca dal capitale ritirato (decisione
     * dell'utente del 13/12/2026: la divisione solo da qui in avanti, il pregresso si legge senza scriverlo, vedi
     * {@link Principale_PoolLiquidita}). Su Solana la chiusura di una posizione porta al wallet capitale e commissioni insieme:
     * i movimenti importati hanno una sola quantità per token. Le quantità delle commissioni si leggono dalla transazione
     * ({@link CommissioniOrca}); ciascuna esce dallo {@code SC} dell'NFT contro quel token e diventa una {@code DC} nuova, campo 5
     * {@code REWARD POOL DI LIQUIDITA'} e campo 18 reward, come per le posizioni EVM ({@link #Classifica}). Il resto resta
     * capitale: quantità e valore in proporzione, l'NFT diviso fra le gambe in proporzione ai valori nuovi. Una raccolta senza
     * ritiro (nessun NFT nelle righe) trasforma la {@code DC} che porta esattamente quelle commissioni.
     * <p>
     * Tutto o niente per transazione: senza chiave Helius o rete, con una riga già classificata o che non torna con la transazione,
     * con una gamba che resterebbe a zero, in un anno con una dichiarazione definitiva, le righe restano come sono e la sezione
     * le mostra dividendole solo a video. Mai sul pregresso: solo le righe di {@code IDScritti}.
     *
     * @param IDScritti gli ID appena scritti dall'importazione
     * @param firme le firme delle transazioni con una raccolta di commissioni Orca ({@code Trans_Solana})
     * @return le transazioni divise
     */
    static int ClassificaOrca(Collection<String> IDScritti, Map<String, String[]> mappa, Set<String> firme) {
        if (firme == null || firme.isEmpty()) return 0;
        Set<String> Dichiarati = AaveAutomatico.AnniConDefinitiva.get();
        Map<String, List<String[]>> Gruppi = new LinkedHashMap<>();
        for (String id : IDScritti) {
            String[] v = mappa.get(id);
            if (v == null || v.length <= Derivati.CAMPO_DATI || Vuoto(v[24]) || !firme.contains(v[24].trim())) continue;
            if (Commissione(v) || !"SOL".equalsIgnoreCase(Vuoto(v[34]) ? "" : v[34].trim())) continue;
            Gruppi.computeIfAbsent(v[24].trim() + "|" + v[3], k -> new ArrayList<>()).add(v);
        }
        int Fatte = 0;
        for (List<String[]> Gruppo : Gruppi.values()) {
            String[] v0 = Gruppo.get(0);
            if (v0[1] != null && v0[1].length() >= 4 && Dichiarati.contains(v0[1].substring(0, 4))) continue;
            boolean Classificato = false;
            for (String[] v : Gruppo) if (!Vuoto(v[20]) || !Vuoto(v[18])) Classificato = true;
            if (Classificato) continue;
            List<CommissioniOrca.Commissione> Fee = CommissioniOrca.DaFirma(v0[24]);
            if (Fee == null || Fee.isEmpty()) continue;
            try {
                if (DividiCommissioniOrca(Gruppo, Fee, mappa)) Fatte++;
            } catch (RuntimeException ex) {
                LoggerGC.ScriviErrore(ex);
            }
        }
        return Fatte;
    }

    /** La divisione di una transazione: vero se ha scritto. Tutto o niente. */
    private static boolean DividiCommissioniOrca(List<String[]> Gruppo, List<CommissioniOrca.Commissione> Fee, Map<String, String[]> mappa) {
        List<String[]> Uscite = new ArrayList<>();
        for (String[] v : Gruppo) if (Gamba(v, true) && !Gamba(v, false)) Uscite.add(v);
        List<String[]> Originali = new ArrayList<>(), Nuove = new ArrayList<>();
        if (Uscite.isEmpty()) {
            //Raccolta senza ritiro: ogni DC porta esattamente le commissioni di un token, e non c'è altro nella transazione
            List<String[]> Resto = new ArrayList<>(Gruppo);
            for (CommissioniOrca.Commissione f : Fee) {
                String[] r = null;
                for (String[] v : Resto) {
                    if (!Categoria(v).equalsIgnoreCase("DC") || Gamba(v, false) || !StessoToken(v, f)) continue;
                    BigDecimal q = Numero(v[13]);
                    if (q == null || q.subtract(f.Qta()).abs().compareTo(ToleranzaRaccolta(f)) > 0) continue;
                    if (r != null) return false;
                    r = v;
                }
                if (r == null) return false;
                Resto.remove(r);
                Originali.add(r);
                String[] n = r.clone();
                n[5] = CAMPO5_REWARD;
                n[16] = "";
                n[17] = "";
                n[18] = CAMPO18_REWARD;
                n[19] = "";
                n[21] = NOTA_COMMISSIONI_ORCA;
                Nuove.add(n);
            }
            if (!Resto.isEmpty()) return false;
            return Scrivi(Originali, Nuove, mappa) > 0;
        }
        //Ritiro: le commissioni escono dal capitale dell'NFT a cui appartengono, uno per volta
        Map<String, List<String[]>> PerNft = new LinkedHashMap<>();
        for (String[] v : Uscite) PerNft.computeIfAbsent(T(v[26]), k -> new ArrayList<>()).add(v);
        for (CommissioniOrca.Commissione f : Fee) if (!PerNft.containsKey(f.nft())) return false;
        //Altre righe nella transazione (un'entrata non collegata all'NFT): non si sa a chi appartengono, a mano
        if (Uscite.size() != Gruppo.size()) return false;
        int k = 0;
        for (Map.Entry<String, List<String[]>> e : PerNft.entrySet()) {
            List<CommissioniOrca.Commissione> Sue = new ArrayList<>();
            for (CommissioniOrca.Commissione f : Fee) if (f.nft().equals(e.getKey())) Sue.add(f);
            if (Sue.isEmpty()) continue;
            Map<String[], BigDecimal> Resti = new java.util.IdentityHashMap<>();
            List<String[]> Rewards = new ArrayList<>();
            for (CommissioniOrca.Commissione f : Sue) {
                String[] r = null;
                for (String[] v : e.getValue()) {
                    if (!StessoToken(v, f)) continue;
                    if (r != null) return false;
                    r = v;
                }
                if (r == null) return false;
                BigDecimal q = Numero(r[13]);
                if (q == null || q.signum() <= 0 || f.Qta().signum() <= 0) return false;
                BigDecimal Resto = q.subtract(f.Qta());
                //Una gamba che resterebbe a zero (o con meno delle commissioni) non si divide: la riga porta l'NFT, non la si svuota
                if (Resto.signum() <= 0) return false;
                Resti.put(r, Resto);
                String[] n = r.clone();
                n[0] = NuovoID(r, "DC", ++k);
                n[5] = CAMPO5_REWARD;
                n[6] = "-> " + T(r[11]);
                n[8] = "";
                n[9] = "";
                n[10] = "";
                n[25] = "";
                n[26] = "";
                n[13] = f.Qta().stripTrailingZeros().toPlainString();
                n[15] = Euro(Numero(r[15]), f.Qta(), q);
                n[16] = "";
                n[17] = "";
                n[18] = CAMPO18_REWARD;
                n[19] = "";
                n[21] = NOTA_COMMISSIONI_ORCA;
                Rewards.add(n);
            }
            //Capitale: quantità e valore di ogni gamba al netto delle commissioni, e l'NFT diviso in proporzione ai valori nuovi
            BigDecimal NftTotale = BigDecimal.ZERO, ValoreNuovo = BigDecimal.ZERO;
            Map<String[], BigDecimal> Valori = new java.util.IdentityHashMap<>();
            for (String[] v : e.getValue()) {
                NftTotale = NftTotale.add(Numero(v[10]) == null ? BigDecimal.ZERO : Numero(v[10]).abs());
                BigDecimal q = Numero(v[13]), Val = Numero(v[15]);
                BigDecimal Nuovo = Resti.containsKey(v) && q != null && q.signum() > 0 && Val != null
                        ? Val.multiply(Resti.get(v), MC).divide(q, MC) : Val == null ? BigDecimal.ZERO : Val;
                Valori.put(v, Nuovo);
                ValoreNuovo = ValoreNuovo.add(Nuovo);
            }
            for (String[] v : e.getValue()) {
                Originali.add(v);
                String[] n = v.clone();
                n[0] = NuovoID(v, "SC", 0);
                if (Resti.containsKey(v)) {
                    BigDecimal q = Numero(v[13]);
                    n[13] = Resti.get(v).stripTrailingZeros().toPlainString();
                    n[15] = Euro(Numero(v[15]), Resti.get(v), q);
                }
                if (ValoreNuovo.signum() > 0 && NftTotale.signum() > 0) {
                    BigDecimal Parte = NftTotale.multiply(Valori.get(v), MC).divide(ValoreNuovo, MC);
                    n[10] = "-" + Parte.stripTrailingZeros().toPlainString();
                }
                n[16] = "";
                n[17] = "";
                n[19] = "";
                Nuove.add(n);
            }
            Nuove.addAll(0, Rewards);
        }
        return Scrivi(Originali, Nuove, mappa) > 0;
    }

    /** Vero se la gamba in entrata della riga è il token delle commissioni (il SOL avvolto è il SOL che il wallet vede). */
    private static boolean StessoToken(String[] v, CommissioniOrca.Commissione f) {
        if (f.EOSol()) return T(v[11]).equalsIgnoreCase("SOL") && (Vuoto(v[28]) || T(v[28]).equalsIgnoreCase("SOL"));
        return T(v[28]).equals(f.mint());
    }

    /** Quanto può differire la quantità di una DC dalle commissioni: il SOL ha il resto di conti di servizio, gli altri un'unità minima. */
    private static BigDecimal ToleranzaRaccolta(CommissioniOrca.Commissione f) {
        return f.EOSol() ? new BigDecimal("0.00001") : BigDecimal.ONE.movePointLeft(f.decimali());
    }

    // ------------------------------------------------------------------------------------------------------ classificazione a mano

    /**
     * Una posizione aperta nei libri in un certo punto dell'archivio, per la scelta a mano.
     * @param quantita quantità dell'NFT nei libri prima della riga
     * @param apertura data della prima entrata dell'NFT
     * @param valoreApertura valore in euro delle righe dell'apertura (proposto come valore della posizione prima di un'aggiunta)
     * @param stessaPool vero se l'apertura ha la stessa controparte ({@code [30]}) della riga da classificare
     */
    record PosizioneAperta(String nft, String nomeEsteso, String indirizzo, String rete, BigDecimal quantita, String apertura,
            BigDecimal valoreApertura, boolean stessaPool) {
    }

    /**
     * Le posizioni aperte nei libri del wallet della riga, prima della riga: prima quelle sulla stessa pool, poi le più recenti.
     * Le quantità sono quelle dell'ultimo ricalcolo ({@link #RicalcolaQuantita}, in testa a ogni ricalcolo delle plusvalenze).
     */
    static List<PosizioneAperta> Aperte(String[] riga, Map<String, String[]> mappa) {
        return Posizioni(riga, mappa, false);
    }

    /**
     * Le posizioni a cui si può versare: le aperte come {@link #Aperte} e, dopo, quelle svuotate (quantità zero nei libri), perché lo
     * stesso NFT si può riusare sulla stessa pool e nello stesso intervallo di prezzo: il versamento la riapre (D-P5-bis).
     */
    static List<PosizioneAperta> PerVersamento(String[] riga, Map<String, String[]> mappa) {
        return Posizioni(riga, mappa, true);
    }

    private static List<PosizioneAperta> Posizioni(String[] riga, Map<String, String[]> mappa, boolean AncheSvuotate) {
        TreeMap<String, String[]> Ordinate = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : mappa.values()) {
            if (v != null && v.length > Derivati.CAMPO_DATI && riga[3].equals(v[3]) && (Gamba(v, true) || Gamba(v, false))) Ordinate.put(v[0], v);
        }
        Map<String, BigDecimal> Q = new LinkedHashMap<>();
        Map<String, String[]> Prima = new HashMap<>();
        Map<String, BigDecimal> Valore = new HashMap<>();
        Map<String, String> PrimaTx = new HashMap<>();
        for (String[] v : Ordinate.headMap(riga[0], false).values()) {
            if (Gamba(v, true)) Q.merge(v[8].trim(), Numero(v[10]) == null ? BigDecimal.ZERO : Numero(v[10]), BigDecimal::add);
            if (Gamba(v, false)) {
                String nft = v[11].trim();
                Q.merge(nft, Numero(v[13]) == null ? BigDecimal.ZERO : Numero(v[13]), BigDecimal::add);
                String tx = (v[24] == null ? v[0] : v[24].trim()) + "|" + v[3];
                if (!Prima.containsKey(nft)) {
                    Prima.put(nft, v);
                    PrimaTx.put(nft, tx);
                }
                if (tx.equals(PrimaTx.get(nft))) Valore.merge(nft, Numero(v[15]) == null ? BigDecimal.ZERO : Numero(v[15]).abs(), BigDecimal::add);
            }
        }
        String Pool = riga[30] == null ? "" : riga[30].trim();
        List<PosizioneAperta> r = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : Q.entrySet()) {
            String[] a = Prima.get(e.getKey());
            if (a == null || e.getValue().signum() < 0 || (e.getValue().signum() == 0 && !AncheSvuotate)) continue;
            boolean Stessa = !Pool.isEmpty() && Pool.equalsIgnoreCase(a[30] == null ? "" : a[30].trim());
            r.add(new PosizioneAperta(e.getKey(), a[27], a[28], a[34], e.getValue(), a[1], Valore.getOrDefault(e.getKey(), BigDecimal.ZERO), Stessa));
        }
        //Prima le aperte, poi le svuotate; in ciascun gruppo prima la stessa pool, poi le più recenti
        r.sort((x, y) -> x.quantita().signum() != y.quantita().signum() ? (x.quantita().signum() > 0 ? -1 : 1)
                : x.stessaPool() != y.stessaPool() ? (x.stessaPool() ? -1 : 1) : y.apertura().compareTo(x.apertura()));
        return r;
    }

    /**
     * Le righe da classificare della transazione della riga (stesso {@code [24]} e {@code [3]}, la sola riga se non c'è l'hash),
     * della stessa categoria ({@code DC} o {@code PC}), commissioni escluse.
     */
    static List<String[]> RigheTransazione(String[] riga, Map<String, String[]> mappa) {
        String cat = Categoria(riga);
        List<String[]> r = new ArrayList<>();
        if (Vuoto(riga[24])) {
            r.add(riga);
            return r;
        }
        TreeMap<String, String[]> Ordinate = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : mappa.values()) {
            if (v != null && v.length > Derivati.CAMPO_DATI && riga[3].equals(v[3]) && riga[24].trim().equalsIgnoreCase(v[24] == null ? "" : v[24].trim())
                    && Categoria(v).equalsIgnoreCase(cat) && !Commissione(v) && Vuoto(v[18]) && Vuoto(v[20])) {
                Ordinate.put(v[0], v);
            }
        }
        if (!Ordinate.containsKey(riga[0])) Ordinate.put(riga[0], riga);
        r.addAll(Ordinate.values());
        return r;
    }

    /** Come {@link #ClassificaAMano(String, PosizioneAperta, BigDecimal, String, String, Map)}, con il valore prima scritto a mano. */
    static int ClassificaAMano(String ID, PosizioneAperta p, BigDecimal valore, String note, Map<String, String[]> mappa) {
        return ClassificaAMano(ID, p, valore, FONTE_MANO, note, mappa);
    }

    /**
     * Classifica a mano un ritiro (depositi della transazione → scambio dell'NFT contro i token, quota in percentuale: sotto il 100%
     * esce solo quella parte della posizione, D-P5-bis) o un'aggiunta (prelievi → scambio dei token contro l'NFT, con le sue quote della
     * posizione). Le commissioni raccolte insieme restano dentro il capitale (D-P7). Annullabile come la classificazione automatica.
     * @param ID la riga scelta (un deposito per il ritiro, un prelievo per l'aggiunta)
     * @param p la posizione scelta
     * @param valore per il ritiro la quota ritirata (0-100), per l'aggiunta il valore in euro della posizione subito prima ({@code null}
     *        se non si conosce: le quote si stimano dal valore versato, {@link #RapportoAggiunta})
     * @param fonte da dove viene il valore prima dell'aggiunta ({@link #FONTE_VALUTAZIONE}, {@link #FONTE_COSTO}, {@link #FONTE_MANO})
     * @param note la nota scritta dall'utente, sulla prima riga nuova (vuota = nessuna)
     * @return righe scritte, 0 se non si è potuto
     */
    static int ClassificaAMano(String ID, PosizioneAperta p, BigDecimal valore, String fonte, String note, Map<String, String[]> mappa) {
        String[] riga = mappa.get(ID);
        if (riga == null || p == null) return 0;
        boolean Ritiro = Categoria(riga).equalsIgnoreCase("DC");
        if (!Ritiro && !Categoria(riga).equalsIgnoreCase("PC")) return 0;
        if (Ritiro && (valore == null || valore.signum() <= 0 || valore.compareTo(new BigDecimal(100)) > 0)) return 0;
        Posizione P = new Posizione(p.nft(), p.nomeEsteso(), p.indirizzo(), riga[3], p.rete(), null, null);
        List<String[]> Originali = RigheTransazione(riga, mappa);
        List<String[]> Nuove = new ArrayList<>();
        for (String[] v : Originali) {
            if (Ritiro) {
                BigDecimal Qta = Numero(v[13]);
                if (Qta == null || Qta.signum() <= 0) return 0;
                Nuove.add(Ritiro(v, P, Qta, Qta));
            } else {
                if (Gamba(v, true)) return 0;
                Nuove.add(Versamento(v, P));
            }
        }
        if (Ritiro) {
            Map<String, String> d = Derivati.Dati(Nuove.get(0));
            d.put(CHIAVE_QUOTA, valore.stripTrailingZeros().toPlainString());
            Derivati.ImpostaDati(Nuove.get(0), d);
        } else if (valore != null && valore.signum() > 0) {
            ScriviValorePrima(Nuove.get(0), valore, fonte);
        }
        if (note != null && !note.isBlank()) Nuove.get(0)[21] = note;
        int n = Scrivi(Originali, Nuove, mappa);
        RicalcolaQuantita(mappa.values());
        return n;
    }

    /** Scrive nella riga il valore della posizione prima dell'aggiunta e da dove viene. */
    private static void ScriviValorePrima(String[] v, BigDecimal valore, String fonte) {
        Map<String, String> d = Derivati.Dati(v);
        d.put(CHIAVE_VALORE_PRIMA, valore.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString());
        d.put(CHIAVE_VALORE_PRIMA_FONTE, fonte == null || fonte.isBlank() ? FONTE_MANO : fonte);
        Derivati.ImpostaDati(v, d);
    }

    /** Il valore della posizione prima di un'aggiunta proposto dal programma, e da dove viene. */
    record ValorePrima(BigDecimal valore, String fonte) {
    }

    /**
     * Il valore della posizione {@code nft} subito prima della riga {@code riga} (un'aggiunta), come lo propone il programma (decisione
     * dell'utente del 09/12/2026): la valutazione automatica della posizione ({@link ValorePosizioniLiquidita}, eventi Orca o stato del
     * blocco EVM, può usare la rete) un istante prima della riga, e se non riesce il costo che la posizione ha nei libri
     * ({@link #CostoNeiLibri}). {@code null} se non c'è né l'uno né l'altro. Mai durante il ricalcolo delle plusvalenze.
     */
    static ValorePrima ValorePrimaProposto(String nft, String[] riga, Map<String, String[]> mappa) {
        if (nft == null || riga == null) return null;
        try {
            Moneta m = new Moneta();
            m.Moneta = nft;
            m.Tipo = "NFT";
            m.Qta = "1";
            Prezzi.InfoPrezzo ip = ValorePosizioniLiquidita.Valore(m, FunzioniDate.ConvertiDataIDinLong(riga[0]) - 1);
            if (ip != null && ip.prezzoQta != null && ip.prezzoQta.signum() > 0) return new ValorePrima(ip.prezzoQta.abs(), FONTE_VALUTAZIONE);
        } catch (RuntimeException ex) {
            LoggerGC.ScriviErrore("Valore della posizione prima dell'aggiunta non calcolato: " + ex.getClass().getSimpleName());
        }
        BigDecimal c = CostoNeiLibri(nft, riga[0], mappa);
        return c == null || c.signum() <= 0 ? null : new ValorePrima(c, FONTE_COSTO);
    }

    /**
     * Il costo della posizione {@code nft} nei libri prima della riga {@code primaDi}: costi caricati dalle gambe in entrata ({@code [17]})
     * meno quelli scaricati dalle gambe in uscita ({@code [16]}), come li ha scritti l'ultimo ricalcolo delle plusvalenze.
     */
    static BigDecimal CostoNeiLibri(String nft, String primaDi, Map<String, String[]> mappa) {
        TreeMap<String, String[]> Ordinate = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : mappa.values()) {
            if (v != null && v.length > Derivati.CAMPO_DATI && ((Gamba(v, true) && v[8].trim().equals(nft)) || (Gamba(v, false) && v[11].trim().equals(nft)))) {
                Ordinate.put(v[0], v);
            }
        }
        BigDecimal c = null;
        for (String[] v : Ordinate.headMap(primaDi, false).values()) {
            //Un trasferimento fra wallet propri (stessa riga, o PTW/DTW) sposta il costo senza cambiarlo
            if ((Gamba(v, true) && Gamba(v, false)) || (v[18] != null && (v[18].contains("PTW") || v[18].contains("DTW")))) continue;
            BigDecimal x = Numero(Gamba(v, false) ? v[17] : v[16]);
            if (x == null) continue;
            c = (c == null ? BigDecimal.ZERO : c).add(Gamba(v, false) ? x.abs() : x.abs().negate());
        }
        return c;
    }

    /**
     * Completa le aggiunte che non hanno né la liquidità degli eventi né il valore della posizione prima: per ognuna scrive nella prima
     * gamba il valore proposto ({@link #ValorePrimaProposto}). Si chiama dopo la classificazione delle posizioni, dove la rete è già in
     * uso (importazione DeFi, pulsante di classificazione), mai durante il ricalcolo delle plusvalenze.
     * @return transazioni completate
     */
    static int CompletaValoriPrima(Map<String, String[]> mappa) {
        //Le righe appena classificate non sono ancora nell'indice delle posizioni (si rifà a ogni Funzioni_AggiornaTutto)
        ValorePosizioniLiquidita.Dimentica();
        RicalcolaQuantita(mappa.values());
        //Aggiunte: gambe NFT in entrata a quantità zero con le quote, raggruppate per transazione
        Map<String, List<String[]>> PerTx = new LinkedHashMap<>();
        TreeMap<String, String[]> Ordinate = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : mappa.values()) {
            if (v != null && v.length > Derivati.CAMPO_DATI && Gamba(v, false) && !Gamba(v, true) && Quantita(v, false).signum() == 0
                    && Quote(v, v[11], false) != null) Ordinate.put(v[0], v);
        }
        for (String[] v : Ordinate.values()) {
            String tx = (Vuoto(v[24]) ? v[0] : v[24].trim().toLowerCase(Locale.ROOT)) + "|" + v[3] + "|" + v[11].trim();
            PerTx.computeIfAbsent(tx, k -> new ArrayList<>()).add(v);
        }
        int n = 0;
        for (List<String[]> Gambe : PerTx.values()) {
            Map<String, String> In = Ingressi(Gambe);
            BigDecimal dL = Numero(In.get(CHIAVE_DELTA_L)), L = Numero(In.get(CHIAVE_L_PRIMA));
            if ((dL != null && L != null && L.signum() > 0) || Numero(In.get(CHIAVE_VALORE_PRIMA)) != null) continue;
            ValorePrima vp = ValorePrimaProposto(Gambe.get(0)[11].trim(), Gambe.get(0), mappa);
            if (vp == null) continue;
            ScriviValorePrima(Gambe.get(0), vp.valore(), vp.fonte());
            n++;
        }
        if (n > 0) RicalcolaQuantita(mappa.values());
        return n;
    }

    /** Riga nata dalla classificazione delle posizioni (non c'era all'importazione). */
    static boolean RigaNuova(String[] v, Map<String, String[]> mappa) {
        return AaveAutomatico.RigaNuova(CHIAVE_ORIGINALI, v, mappa);
    }

    /** Annulla la classificazione di una transazione sulle posizioni; {@code null} se le righe non vengono da qui. */
    static String Ripristina(String[] IDParti, String IDOri, Map<String, String[]> mappa) {
        return AaveAutomatico.Ripristina(CHIAVE_ORIGINALI, IDParti, IDOri, mappa);
    }

    /** Righe della transazione classificata qui a cui appartiene la riga, {@code null} se non viene da qui. */
    static List<String> Gruppo(String[] v, Map<String, String[]> mappa) {
        return AaveAutomatico.Gruppo(CHIAVE_ORIGINALI, v, mappa);
    }
}
