package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Registro dei prestiti aperti e corrispettivo di restituzioni e liquidazioni (piano del 03/12/2026,
 * {@code nocommit/Documentazione/Analisi_Prestiti_Restituzione_Valore.md}).
 * <p>
 * Il prestito si tratta come uno scambio differito: i fondi ricevuti ({@code DAC - Prestito}) valgono V, il valore della riga
 * all'arrivo, e chi restituisce o viene liquidato li paga con le cripto che escono. Il corrispettivo di quelle cripto è quindi V,
 * in proporzione alla quantità del prestito che si chiude, e non il valore di mercato del momento. La parte che non chiude un
 * prestito (interessi, quantità oltre il residuo) resta al valore di mercato. I lotti si scaricano con il LIFO come sempre.
 * <p>
 * Abbinamento automatico (decisione D1): una restituzione chiude i prestiti aperti dello stesso gruppo wallet (quello della pila
 * LIFO) e della stessa moneta, dal più vecchio. Una liquidazione chiude i prestiti della moneta del debito estinto, che l'utente
 * indica alla classificazione e che sta nel campo dati ({@link #CHIAVE_DEBITO_MONETA}, {@link #CHIAVE_DEBITO_QTA}): senza
 * quel dato resta al valore di mercato come prima (decisione D2). Lo stesso debito estinto si indica su una restituzione in
 * un'altra moneta (prestito di USDC restituito con BTC, dal 05/12/2026, {@link #DebitoRestituzione}): nella stessa moneta non
 * conta.
 * <p>
 * Il registro si ricava sempre dai movimenti, mai da una tabella. L'abbinamento di una riga dipende dalle righe che la
 * precedono nell'ordine della mappa e dalle scelte dei prestiti ({@link #CHIAVE_CHIUDE_PRESTITI}) di tutte le righe, anche
 * successive (regola "a": il capitale scelto è riservato prima del FIFO). Il ricalcolo incrementale resta corretto perché i dati
 * del registro della riga entrano nella sua impronta ({@link #DatiImpronta}) e le scelte che riservano un prestito entrano
 * nell'impronta del prestito ({@link #RiservaImpronta}), che viene prima di tutte le restituzioni di cui cambiano il corrispettivo.
 */
final class Prestiti {

    private Prestiti() {
    }

    /** Chiave del campo dati con la moneta del debito estinto da una liquidazione. */
    static final String CHIAVE_DEBITO_MONETA = "debitoMoneta";
    /** Chiave del campo dati con la quantità del debito estinto da una liquidazione. */
    static final String CHIAVE_DEBITO_QTA = "debitoQta";

    /*
     * Chiavi del registro dei token di debito (AAVE v3, scritte dalla classificazione automatica, AaveAutomatico): la pila del
     * prestito è quella del token di debito e non della moneta ricevuta. Distinte da debitoMoneta/debitoQta, che sono la moneta
     * del prestito scritta a mano su una liquidazione.
     */
    /** Sulla riga dei fondi ({@code DAC - Prestito}): il token di debito del prestito. */
    static final String CHIAVE_PRESTITO_DEBITO = "prestitoDebito";
    /** Sulla riga dei fondi: quantità del prestito in unità del debito, se diversa da {@code [13]} (0 per i residui di uno swapDebt). */
    static final String CHIAVE_PRESTITO_QTA = "prestitoQta";
    /** Sul conio del token di debito: la parte del conio che è interesse maturato sul debito già aperto. */
    static final String CHIAVE_DEBITO_INTERESSE = "debitoInteresse";
    /** Su restituzione, liquidazione e rinnovo: il token di debito bruciato. */
    static final String CHIAVE_CHIUDE_DEBITO = "chiudeDebito";
    /** Su restituzione, liquidazione e rinnovo: la quantità bruciata. */
    static final String CHIAVE_CHIUDE_QTA = "chiudeQta";
    /** Sul rinnovo (swapDebt): valore di mercato in euro del debito chiuso. */
    static final String CHIAVE_RINNOVO_VALORE = "rinnovoValore";
    /** Sul rinnovo: la moneta dei fondi del debito nuovo (il sottostante), se nota. */
    static final String CHIAVE_RINNOVO_FONDI = "rinnovoFondi";

    /** Campo 18 del conio del nuovo debito in uno swapDebt: il prestito nuovo eredita il valore di quello chiuso. */
    static final String CAMPO18_RINNOVO = "DCZ - Rinnovo prestito";

    /*
     * Scelte dell'utente su una restituzione o liquidazione classificata a mano (05/12/2026, Analisi_Prestiti_Scelta_Interessi_Sezione.md).
     */
    /** I prestiti scelti e il capitale chiuso di ognuno: {@code riferimento:quantità,riferimento:quantità}. Il riferimento è il
     * lignaggio {@code [42]} della riga del prestito (o il suo ID). Assente: si chiude dal più vecchio. */
    static final String CHIAVE_CHIUDE_PRESTITI = "chiudePrestiti";
    /** Interessi maturati e non pagati alla data, nella moneta del prestito, anche 0. Presente: il pagamento va prima agli interessi. */
    static final String CHIAVE_INTERESSI_MATURATI = "interessiMaturati";
    /** Sulle chiusure classificate da sole (AAVE v3): {@value #IMPUTAZIONE_INTERESSI}, il pagamento va prima agli interessi. */
    static final String CHIAVE_IMPUTAZIONE = "imputazione";
    static final String IMPUTAZIONE_INTERESSI = "interessi";
    /** Sulle chiusure AAVE: interessi maturati al momento della chiusura ({@code balanceIncrease} del Burn del token di debito). */
    static final String CHIAVE_INTERESSE_CHIUSURA = "interesseChiusura";
    /**
     * Restituzione scritta dalla classificazione automatica della Credit Line di Nexo ({@link NexoCreditLine}): solo queste righe si
     * riscrivono a ogni importazione Nexo. Qualunque chiusura scritta a mano la toglie ({@link #ImpostaChiusura}).
     */
    static final String CHIAVE_AUTOMATICA_NEXO = "nexoAuto";

    /** Tutte le chiavi del campo dati che il registro legge (impronta, annullamento). */
    static final List<String> CHIAVI_REGISTRO = List.of(CHIAVE_DEBITO_MONETA, CHIAVE_DEBITO_QTA, CHIAVE_PRESTITO_DEBITO,
            CHIAVE_PRESTITO_QTA, CHIAVE_DEBITO_INTERESSE, CHIAVE_CHIUDE_DEBITO, CHIAVE_CHIUDE_QTA, CHIAVE_RINNOVO_VALORE, CHIAVE_RINNOVO_FONDI,
            CHIAVE_CHIUDE_PRESTITI, CHIAVE_INTERESSI_MATURATI, CHIAVE_IMPUTAZIONE, CHIAVE_INTERESSE_CHIUSURA, CHIAVE_AUTOMATICA_NEXO);

    private static final MathContext MC = MathContext.DECIMAL128;

    /** @return vero per la riga che riceve i fondi di un prestito */
    static boolean IsPrestito(String[] v) {
        return v != null && v.length > 18 && v[18] != null
                && v[18].trim().equalsIgnoreCase(GUI_ClassificazioneMovimento.CAMPO18_PRESTITO);
    }

    /** @return vero per la restituzione di un prestito */
    static boolean IsRestituzione(String[] v) {
        return v != null && v.length > 18 && v[18] != null
                && v[18].trim().equalsIgnoreCase(GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO);
    }

    /** @return vero per la liquidazione di un prestito */
    static boolean IsLiquidazione(String[] v) {
        return v != null && v.length > 18 && v[18] != null
                && v[18].trim().equalsIgnoreCase(GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO);
    }

    /**
     * @return vero per la restituzione di un prestito pagata in valuta (prelievo FIAT, categoria {@code PF}): escono euro, quindi
     * nessuna plusvalenza, e il prestito si chiude solo con il debito estinto indicato ({@link #DebitoRestituzione})
     */
    static boolean IsRestituzioneInValuta(String[] v) {
        return IsRestituzione(v) && v[0] != null && v[0].trim().toUpperCase(java.util.Locale.ROOT).endsWith("_PF");
    }

    /** @return vero per una riga il cui corrispettivo può essere il valore del prestito */
    static boolean IsChiusura(String[] v) {
        return IsRestituzione(v) || IsLiquidazione(v);
    }

    /** @return vero per il conio del nuovo debito di uno swapDebt */
    static boolean IsRinnovo(String[] v) {
        return v != null && v.length > 18 && v[18] != null && v[18].trim().equalsIgnoreCase(CAMPO18_RINNOVO);
    }

    /** La parte di un prestito chiusa da una restituzione o da una liquidazione. */
    record Quota(String IdPrestito, BigDecimal Qta, BigDecimal Valore) {
    }

    /** Abbinamento di una restituzione o di una liquidazione. */
    static final class Esito {
        /** Moneta dei prestiti chiusi. */
        String Moneta = "";
        /** Quantità di riferimento: la restituita, o il debito estinto per una liquidazione. */
        BigDecimal Base = BigDecimal.ZERO;
        /** Quantità di prestito chiusa (≤ {@link #Base}). */
        BigDecimal Chiusa = BigDecimal.ZERO;
        /** Somma dei valori dei prestiti per la parte chiusa. */
        BigDecimal ValorePrestiti = BigDecimal.ZERO;
        final List<Quota> Quote = new ArrayList<>();
        /** Vero per una liquidazione senza il debito estinto indicato. */
        boolean SenzaDebito;
        /** Vero per una restituzione in un'altra moneta che chiude il debito estinto indicato ({@link #DebitoRestituzione}). */
        boolean ConDebito;
        /** Vero per una restituzione pagata in valuta ({@link #IsRestituzioneInValuta}): nessun corrispettivo, nessuna plusvalenza. */
        boolean InValuta;
        /**
         * Avviso: la riga chiude il debito indicato in un'altra moneta mentre prima di lei c'è un prestito aperto nella moneta
         * restituita (la moneta, {@code null} se no). Il debito scelto resta (decisione D-P1), la sezione Prestiti lo segnala.
         */
        String AvvisoMoneta;
        /** Vero se il pagamento va prima agli interessi ({@link #CHIAVE_INTERESSI_MATURATI} o {@link #CHIAVE_IMPUTAZIONE}). */
        boolean InteressiPrima;
        /** Vero se la riga chiude i prestiti scelti dall'utente ({@link #CHIAVE_CHIUDE_PRESTITI}). */
        boolean Scelta;
        /** Interessi pagati che non erano nel registro: dichiarati dall'utente o maturati alla chiusura (AAVE). Valgono il mercato. */
        BigDecimal InteressiNuovi = BigDecimal.ZERO;
        /** Interessi dichiarati e non coperti dal pagamento: restano aperti nel registro. */
        BigDecimal InteressiRimasti = BigDecimal.ZERO;
        /** Vero se dopo la riga la sua pila ha ancora capitale di un prestito aperto (gli interessi pagati sono di quel prestito). */
        boolean ConCapitaleAperto;
        /** Quantità che la riga doveva consumare dal registro e non ha trovato (né prestiti né interessi). */
        BigDecimal NonTrovata = BigDecimal.ZERO;
        /** Quantità di interessi già maturati (conii oltre i fondi) consumata: vale il mercato come l'eccedenza. */
        BigDecimal Interessi = BigDecimal.ZERO;
        /** Vero se la riga chiude un token di debito ({@link #CHIAVE_CHIUDE_DEBITO}). */
        boolean DaTokenDebito;

        /** @return vero se la riga va fra quelle senza prestito: non chiude niente e non è solo interesse */
        boolean SenzaAbbinamento() {
            if (Abbinata()) return false;
            //Con gli interessi prima, un pagamento di soli interessi non è un errore se gli interessi sono di un prestito: già aperti
            //nel registro, o dichiarati su una pila con capitale ancora aperto. Dichiarati senza nessun prestito, sì
            if (InteressiPrima && Interessi.add(InteressiNuovi).signum() > 0) {
                if (DaTokenDebito) return NonTrovata.signum() > 0 && !Scelta;
                return Interessi.signum() == 0 && !ConCapitaleAperto;
            }
            if (DaTokenDebito) return NonTrovata.signum() > 0;
            return true;
        }

        /** @return vero se la riga chiude almeno una parte di un prestito */
        boolean Abbinata() {
            return Chiusa.signum() > 0;
        }

        /** @return la quantità oltre i prestiti chiusi (interessi o oltre il residuo) */
        BigDecimal Eccedenza() {
            return Base.subtract(Chiusa).max(BigDecimal.ZERO);
        }

        /**
         * Corrispettivo della riga: valore dei prestiti chiusi più la parte eccedente al valore di mercato, in proporzione.
         *
         * @param valoreMercato il valore della riga ({@code [15]})
         */
        BigDecimal Corrispettivo(BigDecimal valoreMercato) {
            BigDecimal Mercato = BigDecimal.ZERO;
            if (Base.signum() > 0 && Eccedenza().signum() > 0) {
                Mercato = valoreMercato.multiply(Eccedenza(), MC).divide(Base, MC);
            }
            return ValorePrestiti.add(Mercato).setScale(2, RoundingMode.HALF_UP);
        }
    }

    /** Il registro: abbinamento per ID di restituzione o liquidazione, residui per ID di prestito. Immutabile una volta costruito. */
    static final class Registro {
        final Map<String, Esito> Chiusure = new HashMap<>();
        final Map<String, BigDecimal> Residui = new HashMap<>();
        /** Rinnovi (swapDebt): ID del conio del nuovo debito → chiusura del debito vecchio. */
        final Map<String, Esito> Rinnovi = new HashMap<>();
        /** Valore ereditato dal prestito nuovo di un rinnovo, per ID del conio. */
        final Map<String, BigDecimal> ValoriRinnovo = new HashMap<>();
        /** Quantità aperta per pila (gruppo|token di debito o moneta): prestiti più interessi, per la quadratura. */
        final Map<String, BigDecimal> Aperto = new HashMap<>();
        /** Interessi aperti per pila (gruppo|token di debito o moneta): maturati e non ancora pagati. */
        final Map<String, BigDecimal> InteressiAperti = new HashMap<>();
        /** Scelte non valide e avvisi, in ordine di movimento (sezione Prestiti). */
        final List<Incoerenza> Incoerenze = new ArrayList<>();
        /** Capitale aperto di ogni prestito tolto quello riservato alle scelte non ancora consumate, per ID (finestra di chiusura). */
        final Map<String, BigDecimal> Disponibili = new HashMap<>();
        /**
         * La fila di ogni prestito, anche chiuso (gruppo|token di debito o moneta, dopo i collegamenti): i prestiti aperti con la stessa si
         * chiudono dal più vecchio. Le stesse chiavi di {@link #InteressiAperti}. Solo per la sezione Prestiti.
         */
        final Map<String, String> Fila = new HashMap<>();
    }

    /**
     * Un problema di una restituzione o liquidazione: una scelta non valida (prestito non trovato, successivo, oltre il residuo)
     * o un avviso ({@code Avviso}, la riga è calcolata come l'utente ha scelto).
     */
    record Incoerenza(String Id, String Testo, boolean Avviso) {
    }

    private static volatile Registro registro;

    /**
     * Scarta il registro, che la prossima richiesta ricostruisce dalle righe (lo usano i test per ripartire da zero). Nel
     * programma non serve: {@link #Ricostruisci} lo rifà in testa a ogni ricalcolo delle plusvalenze, così {@link #Spiegazione}
     * descrive i valori che il motore ha scritto nelle righe. Chi deve vedere le righe come sono adesso, anche prima del
     * ricalcolo, usa {@link #SenzaPrestito(Collection)}, che costruisce un registro suo.
     */
    static void Invalida() {
        registro = null;
    }

    /** Ricostruisce subito il registro con le pile dell'opzione indicata: in testa al ricalcolo delle plusvalenze. */
    static void Ricostruisci(boolean plusXWallet) {
        registro = Costruisci(Principale.MappaCryptoWallet.values(), Gruppo(plusXWallet));
    }

    /** Il registro corrente, costruito alla prima richiesta. */
    static Registro Registro() {
        Registro r = registro;
        if (r == null) {
            try {
                String PlusXW = DatabaseH2.Pers_Opzioni_Leggi("PlusXWallet");
                r = Costruisci(Principale.MappaCryptoWallet.values(), Gruppo(PlusXW != null && PlusXW.equalsIgnoreCase("SI")));
                registro = r;
            } catch (java.util.ConcurrentModificationException ex) {
                //Un altro thread sta scrivendo la mappa: questa lettura resta senza registro e la prossima riprova
                LoggerGC.ScriviErrore("Prestiti: movimenti modificati durante la costruzione del registro");
                return new Registro();
            }
        }
        return r;
    }

    /** Il gruppo della pila LIFO di un movimento, come in {@code Calcoli_PlusvalenzeNew.ElaboraMovimento}. */
    static Function<String[], String> Gruppo(boolean plusXWallet) {
        if (!plusXWallet) return v -> "Wallet 01";
        Map<String, String> Cache = new HashMap<>();
        return v -> Cache.computeIfAbsent(v[3], w -> DatabaseH2.Pers_GruppoWallet_Leggi(w, true));
    }

    /** Una voce aperta della pila: un prestito (con valore) o interessi maturati sul debito (senza valore, {@code Valore == null}). */
    private static final class Aperto {
        final String Id;
        /** Lignaggio della riga del prestito, per le scelte dell'utente ({@code null} se manca o per gli interessi). */
        String Lignaggio;
        final BigDecimal Qta;
        BigDecimal Valore;
        BigDecimal Residuo;

        Aperto(String id, BigDecimal qta, BigDecimal valore) {
            Id = id;
            Qta = qta;
            Valore = valore;
            Residuo = qta;
        }
    }

    /** Una pila del registro: per moneta ricevuta (prestiti classificati a mano) o per token di debito. */
    private static final class Pila {
        final Deque<Aperto> Coda = new ArrayDeque<>();
        /** La moneta dei fondi del primo prestito (per un token di debito il sottostante, USDC per variableDebt...USDCn). */
        String MonetaFondi;
        /** Ultimo prestito aggiunto e hash della sua transazione: i residui di uno swapDebt ci sommano il loro valore. */
        Aperto Ultimo;
        String UltimoHash;

        BigDecimal Totale() {
            BigDecimal t = BigDecimal.ZERO;
            for (Aperto a : Coda) t = t.add(a.Residuo);
            return t;
        }
    }

    /**
     * Costruisce il registro scorrendo i movimenti nell'ordine dato (quello della mappa, lo stesso del motore).
     * <p>
     * Due generi di pila. Prestiti classificati a mano: pila per moneta ricevuta {@code [11]}, chiusa da restituzioni nella stessa
     * moneta {@code [8]}, da restituzioni in un'altra moneta o da liquidazioni con {@link #CHIAVE_DEBITO_MONETA}. Prestiti riconosciuti dai token di debito AAVE v3:
     * pila per token di debito ({@link #CHIAVE_PRESTITO_DEBITO}), che contiene anche gli interessi maturati e capitalizzati dai conii
     * ({@link #CHIAVE_DEBITO_INTERESSE}), e si consuma con la quantità bruciata ({@link #CHIAVE_CHIUDE_QTA}). La quantità aperta di
     * una pila così è il saldo del token di debito.
     * <p>
     * I due generi si incontrano. Un prestito classificato a mano nella cui transazione c'è il conio di un token di debito
     * ({@link #ConiiPerTransazione}) collega quel token alla pila della moneta: da lì in avanti, nell'ordine dei movimenti, tutto
     * quello che il registro legge per il token (prestiti automatici, interessi, chiusure, rinnovi) va nella pila della moneta, e
     * quello che il token aveva già si unisce a quella pila in ordine di ID. Così repay, repay con aToken, liquidazione e
     * swapDebt automatici chiudono anche i prestiti classificati a mano (archivi con i borrow v3 classificati prima della 1.0.67).
     * Senza collegamento, una chiusura il cui token di debito non ha pila ripiega sulla pila della moneta pagata (prestito a
     * mano, restituzione automatica), una chiusura per moneta senza pila ripiega sull'unica pila di token di debito con quella
     * moneta dei fondi (prestito automatico, restituzione o liquidazione a mano).
     *
     * @param Movimenti i movimenti in ordine
     * @param Gruppo il gruppo della pila LIFO di un movimento
     */
    static Registro Costruisci(Collection<String[]> Movimenti, Function<String[], String> Gruppo) {
        return Costruisci(Movimenti, Gruppo, null, false);
    }

    /**
     * Il registro fermato a una riga: le riserve delle scelte vengono da <b>tutte</b> le righe (regola "a"), ma l'elaborazione si
     * ferma prima della riga {@code Fino} (o subito dopo, con {@code FinoIncluso}). Così la finestra di chiusura vede il capitale
     * disponibile e l'anteprima come li vedrà il calcolo vero, che tiene conto anche delle scelte delle righe successive.
     *
     * @param Fino ID della riga a cui fermarsi, {@code null} = tutte
     */
    private static Registro Costruisci(Collection<String[]> Movimenti, Function<String[], String> Gruppo, String Fino, boolean FinoIncluso) {
        Registro r = new Registro();
        Map<String, Pila> Pile = new HashMap<>();
        Map<String, String> Conii = ConiiPerTransazione(Movimenti);
        //gruppo|token di debito → gruppo|moneta, per i token collegati a un prestito classificato a mano
        Map<String, String> Collegati = new HashMap<>();
        Function<String, String> K = k -> Collegati.getOrDefault(k, k);
        //ID delle righe di prestito: le stesse che ApertiPrima conta come prestiti aperti
        java.util.Set<String> IdPrestiti = new java.util.HashSet<>();
        //Scelte dell'utente (regola "a"): il capitale scelto si riserva prima, il FIFO delle altre righe lavora sul resto
        Riserve Ris = new Riserve();
        java.util.Set<String> RifPrestiti = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : Movimenti) {
            if (v == null || v.length <= 18) continue;
            if (IsPrestito(v)) {
                RifPrestiti.add(v[0]);
                if (!Lignaggio(v).isEmpty()) RifPrestiti.add(Lignaggio(v));
            } else if (IsChiusura(v) && v.length > Derivati.CAMPO_DATI && v[Derivati.CAMPO_DATI] != null
                    && v[Derivati.CAMPO_DATI].contains(CHIAVE_CHIUDE_PRESTITI)) {
                for (Scelta x : Scelte(Derivati.Dati(v))) Ris.PerRif.merge(x.Rif(), x.Qta(), BigDecimal::add);
            }
        }
        for (String[] v : Movimenti) {
            if (v == null || v.length <= 18) continue;
            if (Fino != null) {
                int c = String.CASE_INSENSITIVE_ORDER.compare(v[0], Fino);
                if (c > 0 || c == 0 && !FinoIncluso) break;
            }
            boolean Prestito = IsPrestito(v), Chiusura = IsChiusura(v), Rinnovo = IsRinnovo(v);
            boolean Conio = !Prestito && !Chiusura && !Rinnovo && v.length > Derivati.CAMPO_DATI && v[Derivati.CAMPO_DATI] != null
                    && v[Derivati.CAMPO_DATI].contains(CHIAVE_DEBITO_INTERESSE);
            if (!Prestito && !Chiusura && !Rinnovo && !Conio) continue;
            Map<String, String> d = Derivati.Dati(v);
            String Gr = Gruppo.apply(v);
            if (Prestito) {
                String Debito = d.getOrDefault(CHIAVE_PRESTITO_DEBITO, "").trim();
                BigDecimal Qta = d.containsKey(CHIAVE_PRESTITO_QTA) ? Numero(d.get(CHIAVE_PRESTITO_QTA)).abs() : Numero(v[13]).abs();
                BigDecimal Valore = Numero(v[15]).max(BigDecimal.ZERO);
                if (Debito.isEmpty()) {
                    String Coniato = Conii.get(Hash(v));
                    if (Coniato != null) Collega(Pile, Collegati, Chiave(Gr, Coniato), Chiave(Gr, v[11]));
                }
                Pila p = Pile.computeIfAbsent(Debito.isEmpty() ? Chiave(Gr, v[11]) : K.apply(Chiave(Gr, Debito)), k -> new Pila());
                if (p.MonetaFondi == null && Qta.signum() > 0) p.MonetaFondi = v[11] == null ? "" : v[11].trim();
                if (Qta.signum() <= 0) {
                    //Residuo di uno swapDebt: fondi in più del prestito appena rinnovato, il valore va a quello
                    if (p.Ultimo != null && p.UltimoHash != null && p.UltimoHash.equals(Hash(v)) && p.Ultimo.Valore != null) {
                        p.Ultimo.Valore = p.Ultimo.Valore.add(Valore);
                        r.ValoriRinnovo.computeIfPresent(p.Ultimo.Id, (k, x) -> x.add(Valore));
                    }
                    continue;
                }
                Aperto a = new Aperto(v[0], Qta, Valore);
                r.Fila.put(v[0], Debito.isEmpty() ? Chiave(Gr, v[11]) : Chiave(Gr, Debito));
                a.Lignaggio = Lignaggio(v).isEmpty() ? null : Lignaggio(v);
                p.Coda.addLast(a);
                p.Ultimo = a;
                p.UltimoHash = Hash(v);
                r.Residui.put(v[0], Qta);
                IdPrestiti.add(v[0]);
                Ris.Registra(a);
            } else if (Conio) {
                AggiungiInteressi(Pile, K.apply(Chiave(Gr, v[11])), v, Numero(d.get(CHIAVE_DEBITO_INTERESSE)).abs());
            } else if (Rinnovo) {
                Esito e = new Esito();
                e.DaTokenDebito = true;
                String Vecchio = d.getOrDefault(CHIAVE_CHIUDE_DEBITO, "").trim();
                BigDecimal Bruciato = Numero(d.get(CHIAVE_CHIUDE_QTA)).abs();
                e.Base = Bruciato;
                Pila Da = Pile.get(K.apply(Chiave(Gr, Vecchio)));
                e.Moneta = Da != null && Da.MonetaFondi != null ? Da.MonetaFondi : Vecchio;
                e.InteressiPrima = InteressiPrima(d);
                Consuma(r, e, Da, Bruciato, e.InteressiPrima, Ris);
                r.Rinnovi.put(v[0], e);
                BigDecimal ValoreNuovo = e.ValorePrestiti.add(Mercato(e, Numero(d.get(CHIAVE_RINNOVO_VALORE))));
                r.ValoriRinnovo.put(v[0], ValoreNuovo);
                //Il conio del debito nuovo: interessi sul debito nuovo già aperto, poi il prestito che eredita il valore
                String ChiaveNuovo = K.apply(Chiave(Gr, v[11]));
                BigDecimal Interesse = Numero(d.get(CHIAVE_DEBITO_INTERESSE)).abs();
                AggiungiInteressi(Pile, ChiaveNuovo, v, Interesse);
                BigDecimal Qta = Numero(v[13]).abs().subtract(Interesse);
                if (Qta.signum() > 0) {
                    Pila p = Pile.computeIfAbsent(ChiaveNuovo, k -> new Pila());
                    String Fondi = d.getOrDefault(CHIAVE_RINNOVO_FONDI, "").trim();
                    if (p.MonetaFondi == null && !Fondi.isEmpty()) p.MonetaFondi = Fondi;
                    Aperto a = new Aperto(v[0], Qta, ValoreNuovo);
                    r.Fila.put(v[0], ChiaveNuovo);
                    p.Coda.addLast(a);
                    p.Ultimo = a;
                    p.UltimoHash = Hash(v);
                    r.Residui.put(v[0], Qta);
                }
            } else {
                Esito e = new Esito();
                r.Chiusure.put(v[0], e);
                Pila p;
                BigDecimal DaConsumare;
                String Debito = d.getOrDefault(CHIAVE_CHIUDE_DEBITO, "").trim();
                if (!Debito.isEmpty()) {
                    e.DaTokenDebito = true;
                    DaConsumare = Numero(d.get(CHIAVE_CHIUDE_QTA)).abs();
                    p = Pile.get(K.apply(Chiave(Gr, Debito)));
                    if (p == null || p.MonetaFondi == null) {
                        //Token di debito senza prestiti automatici: il prestito, se c'è, è stato classificato a mano
                        Pila PerMoneta = IsRestituzione(v) ? Pile.get(Chiave(Gr, v[8])) : null;
                        if (PerMoneta != null && !PerMoneta.Coda.isEmpty()) p = PerMoneta;
                    }
                    e.Moneta = p != null && p.MonetaFondi != null ? p.MonetaFondi : Debito;
                    BigDecimal Uscita = Numero(v[10]).abs();
                    boolean PagaFondi = IsRestituzione(v) && p != null && p.MonetaFondi != null && p.MonetaFondi.equalsIgnoreCase(Trim(v[8]));
                    e.InteressiPrima = InteressiPrima(d);
                    if (e.InteressiPrima) {
                        //Interessi maturati alla chiusura: dall'evento del token di debito, o pagato meno bruciato se si paga con i fondi
                        BigDecimal Ic = d.containsKey(CHIAVE_INTERESSE_CHIUSURA) ? Numero(d.get(CHIAVE_INTERESSE_CHIUSURA)).abs()
                                : PagaFondi ? Uscita.subtract(DaConsumare).max(BigDecimal.ZERO) : BigDecimal.ZERO;
                        e.InteressiNuovi = Ic;
                        e.Base = DaConsumare.add(Ic);
                    } else {
                        //Base: la quantità pagata se esce la moneta dei fondi (trasferimento vero, pagato >= bruciato), altrimenti
                        //il bruciato (l'uscita di un aToken è al netto dei suoi interessi e può essere minore)
                        e.Base = PagaFondi && Uscita.compareTo(DaConsumare) >= 0 ? Uscita : DaConsumare;
                    }
                } else {
                    e.InValuta = IsRestituzioneInValuta(v);
                    String[] DebitoIndicato = IsRestituzione(v) ? DebitoRestituzione(v) : null;
                    if (DebitoIndicato != null && PrestitoAperto(Pile, IdPrestiti, Gr, v[8])) {
                        //Il debito scelto resta (D-P1): solo un avviso nella sezione Prestiti
                        e.AvvisoMoneta = Trim(v[8]);
                        r.Incoerenze.add(new Incoerenza(v[0], "Chiude il debito indicato in " + DebitoIndicato[0] + " mentre prima c'è un prestito aperto in "
                                + Trim(v[8]) + " nello stesso gruppo wallet", true));
                    }
                    if (DebitoIndicato != null) {
                        //Restituzione in un'altra moneta (prestito di USDC chiuso con BTC): chiude il debito estinto indicato, come una liquidazione
                        e.Moneta = DebitoIndicato[0];
                        e.Base = new BigDecimal(DebitoIndicato[1]);
                        e.ConDebito = true;
                    } else if (e.InValuta) {
                        //Restituzione in euro senza debito estinto: gli euro non sono la moneta di nessun prestito, non chiude niente
                        e.SenzaDebito = true;
                    } else if (IsRestituzione(v)) {
                        e.Moneta = Trim(v[8]);
                        e.Base = Numero(v[10]).abs();
                    } else {
                        e.Moneta = d.getOrDefault(CHIAVE_DEBITO_MONETA, "").trim();
                        e.Base = Numero(d.get(CHIAVE_DEBITO_QTA)).abs();
                        e.SenzaDebito = e.Moneta.isEmpty() || e.Base.signum() <= 0;
                    }
                    DaConsumare = e.Base;
                    p = e.Moneta.isEmpty() ? null : Pile.get(Chiave(Gr, e.Moneta));
                    if (p == null || p.Coda.isEmpty()) {
                        //Prestito automatico (pila del token di debito) chiuso da una riga classificata a mano
                        Pila Unica = null;
                        int Trovate = 0;
                        for (Map.Entry<String, Pila> x : Pile.entrySet()) {
                            Pila c = x.getValue();
                            if (x.getKey().startsWith(Gr + "|") && c.MonetaFondi != null && c.MonetaFondi.equalsIgnoreCase(e.Moneta)
                                    && !c.Coda.isEmpty() && !x.getKey().equalsIgnoreCase(Chiave(Gr, e.Moneta))) {
                                Unica = c;
                                Trovate++;
                            }
                        }
                        if (Trovate == 1) p = Unica;
                    }
                }
                List<Scelta> Scelte = e.DaTokenDebito ? List.of() : Scelte(d);
                if (!e.DaTokenDebito && (InteressiPrima(d) || !Scelte.isEmpty())) {
                    e.InteressiPrima = true;
                    e.Scelta = !Scelte.isEmpty();
                    if (DaConsumare.signum() > 0 && !e.Moneta.isEmpty()) {
                        //Prima gli interessi (art. 1194 c.c., D-P4): quelli già aperti nel registro, poi quelli dichiarati in più
                        BigDecimal I = Numero(d.get(CHIAVE_INTERESSI_MATURATI)).abs();
                        BigDecimal DallaPila = ConsumaInteressi(e, p, I.min(DaConsumare));
                        BigDecimal Nuovi = I.subtract(DallaPila).max(BigDecimal.ZERO);
                        BigDecimal Pagati = Nuovi.min(DaConsumare.subtract(DallaPila));
                        e.InteressiNuovi = Pagati;
                        e.InteressiRimasti = Nuovi.subtract(Pagati);
                        BigDecimal Capitale = DaConsumare.subtract(DallaPila).subtract(Pagati);
                        if (e.Scelta) {
                            ChiudiScelte(r, e, v, Scelte, Capitale, Ris, RifPrestiti);
                        } else if (Capitale.signum() > 0) {
                            e.NonTrovata = ConsumaPrestiti(r, e, p, Capitale, Ris);
                        }
                        if (e.InteressiRimasti.signum() > 0) {
                            Pila q = p != null ? p : Pile.computeIfAbsent(Chiave(Gr, e.Moneta), k -> new Pila());
                            q.Coda.addLast(new Aperto(v[0], e.InteressiRimasti, null));
                        }
                        e.ConCapitaleAperto = p != null && p.Coda.stream().anyMatch(a -> a.Valore != null && a.Residuo.signum() > 0);
                    } else if (e.Scelta) {
                        for (Scelta x : Scelte) Ris.PerRif.merge(x.Rif(), x.Qta().negate(), BigDecimal::add);
                    }
                    for (Pila c : Pile.values()) c.Coda.removeIf(a -> a.Residuo.signum() <= 0);
                } else if (DaConsumare.signum() > 0 && (e.DaTokenDebito || !e.Moneta.isEmpty())) {
                    Consuma(r, e, p, DaConsumare, e.InteressiPrima, Ris);
                }
            }
        }
        //un token di debito può essersi collegato alla moneta dopo il prestito
        r.Fila.replaceAll((id, k) -> K.apply(k));
        for (Map.Entry<String, Pila> x : Pile.entrySet()) {
            r.Aperto.put(x.getKey(), x.getValue().Totale());
            BigDecimal Int = BigDecimal.ZERO;
            for (Aperto a : x.getValue().Coda) if (a.Valore == null) Int = Int.add(a.Residuo);
            if (Int.signum() > 0) r.InteressiAperti.put(x.getKey(), Int);
            for (Aperto a : x.getValue().Coda) if (a.Valore != null) r.Disponibili.merge(a.Id, Ris.Disponibile(a), BigDecimal::add);
        }
        return r;
    }

    /** Una scelta dell'utente su una chiusura: il prestito (lignaggio o ID della riga) e il capitale da chiudere. */
    record Scelta(String Rif, BigDecimal Qta) {
    }

    /** Le scelte scritte in {@link #CHIAVE_CHIUDE_PRESTITI}, nell'ordine scritto; vuota se non ci sono. */
    static List<Scelta> Scelte(Map<String, String> d) {
        String t = d == null ? null : d.get(CHIAVE_CHIUDE_PRESTITI);
        List<Scelta> L = new ArrayList<>();
        if (t == null || t.isBlank()) return L;
        for (String parte : t.split(",")) {
            int i = parte.lastIndexOf(':');
            if (i <= 0) continue;
            String rif = parte.substring(0, i).trim();
            BigDecimal q = Numero(parte.substring(i + 1)).abs();
            if (!rif.isEmpty() && q.signum() > 0) L.add(new Scelta(rif, q));
        }
        return L;
    }

    /** Il testo di {@link #CHIAVE_CHIUDE_PRESTITI} per le scelte indicate. */
    static String TestoScelte(List<Scelta> L) {
        StringBuilder sb = new StringBuilder();
        for (Scelta x : L) {
            if (sb.length() > 0) sb.append(',');
            sb.append(x.Rif()).append(':').append(x.Qta().stripTrailingZeros().toPlainString());
        }
        return sb.toString();
    }

    /** Vero se la chiusura paga prima gli interessi (D-P4, D-P5). */
    static boolean InteressiPrima(Map<String, String> d) {
        return d.containsKey(CHIAVE_INTERESSI_MATURATI) || IMPUTAZIONE_INTERESSI.equalsIgnoreCase(d.getOrDefault(CHIAVE_IMPUTAZIONE, "").trim());
    }

    static String Lignaggio(String[] v) {
        return v == null || v.length <= MovimentiStorico.CAMPO_LIGNAGGIO || v[MovimentiStorico.CAMPO_LIGNAGGIO] == null ? ""
                : v[MovimentiStorico.CAMPO_LIGNAGGIO].trim();
    }

    /**
     * Il capitale riservato dalle scelte dell'utente non ancora consumate (regola "a"): per riferimento la quantità scelta, e i
     * prestiti con quel riferimento in ordine di ID. Su più righe con lo stesso lignaggio la riserva si distribuisce in ordine.
     */
    private static final class Riserve {
        final Map<String, BigDecimal> PerRif = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        final Map<String, List<Aperto>> Aperti = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        void Registra(Aperto a) {
            Aperti.computeIfAbsent(a.Id, k -> new ArrayList<>()).add(a);
            if (a.Lignaggio != null) Aperti.computeIfAbsent(a.Lignaggio, k -> new ArrayList<>()).add(a);
        }

        /** Quantità del prestito riservata alle scelte ancora da consumare. */
        BigDecimal Su(Aperto a) {
            BigDecimal t = BigDecimal.ZERO;
            for (String rif : new String[]{a.Id, a.Lignaggio}) {
                if (rif == null) continue;
                BigDecimal R = PerRif.get(rif);
                if (R == null || R.signum() <= 0) continue;
                for (Aperto x : Aperti.getOrDefault(rif, List.of())) {
                    BigDecimal take = x.Residuo.min(R);
                    if (x == a) {
                        t = t.add(take);
                        break;
                    }
                    R = R.subtract(take);
                    if (R.signum() <= 0) break;
                }
            }
            return t.min(a.Residuo);
        }

        BigDecimal Disponibile(Aperto a) {
            return a.Residuo.subtract(Su(a)).max(BigDecimal.ZERO);
        }
    }

    /** Chiude i prestiti scelti dall'utente con il capitale indicato; le scelte non valide vanno fra le incoerenze. */
    private static void ChiudiScelte(Registro r, Esito e, String[] v, List<Scelta> Scelte, BigDecimal Capitale, Riserve Ris,
            java.util.Set<String> RifPrestiti) {
        BigDecimal Resta = Capitale;
        for (Scelta x : Scelte) Ris.PerRif.merge(x.Rif(), x.Qta().negate(), BigDecimal::add);
        for (Scelta x : Scelte) {
            List<Aperto> L = Ris.Aperti.get(x.Rif());
            if (L == null || L.isEmpty()) {
                r.Incoerenze.add(new Incoerenza(v[0], RifPrestiti.contains(x.Rif())
                        ? "Il prestito scelto viene dopo la restituzione: non si chiude"
                        : "Il prestito scelto non c'è più fra i prestiti: non si chiude", false));
                continue;
            }
            BigDecimal Voluta = x.Qta().min(Resta.max(BigDecimal.ZERO)), Chiusa = BigDecimal.ZERO;
            for (Aperto a : L) {
                if (Voluta.subtract(Chiusa).signum() <= 0) break;
                BigDecimal t = a.Residuo.min(Voluta.subtract(Chiusa));
                if (t.signum() <= 0) continue;
                Quota(r, e, a, t);
                Chiusa = Chiusa.add(t);
            }
            Resta = Resta.subtract(Chiusa);
            if (Chiusa.compareTo(x.Qta()) < 0) {
                String[] p = Principale.MappaCryptoWallet.get(L.get(0).Id);
                r.Incoerenze.add(new Incoerenza(v[0], "Capitale scelto " + x.Qta().stripTrailingZeros().toPlainString() + " sul prestito del "
                        + (p == null ? L.get(0).Id : p[1]) + ", chiuso " + Chiusa.stripTrailingZeros().toPlainString()
                        + (Voluta.compareTo(x.Qta()) < 0 ? ": il pagamento non basta" : ": oltre il residuo del prestito")
                        + ". La parte non chiusa vale il mercato", false));
            }
        }
    }

    /** La quota di un prestito chiusa dalla riga: valore in proporzione, residuo aggiornato. */
    private static void Quota(Registro r, Esito e, Aperto a, BigDecimal Presa) {
        BigDecimal Valore = a.Valore.multiply(Presa, MC).divide(a.Qta, MC);
        e.Quote.add(new Quota(a.Id, Presa, Valore));
        e.Chiusa = e.Chiusa.add(Presa);
        e.ValorePrestiti = e.ValorePrestiti.add(Valore);
        a.Residuo = a.Residuo.subtract(Presa);
        r.Residui.put(a.Id, a.Residuo);
    }

    /** Consuma gli interessi aperti della pila fino alla quantità indicata: valgono il mercato. @return la quantità consumata */
    private static BigDecimal ConsumaInteressi(Esito e, Pila p, BigDecimal Quantita) {
        BigDecimal Presi = BigDecimal.ZERO;
        if (p == null) return Presi;
        for (Aperto a : p.Coda) {
            if (Quantita.subtract(Presi).signum() <= 0) break;
            if (a.Valore != null || a.Residuo.signum() <= 0) continue;
            BigDecimal t = a.Residuo.min(Quantita.subtract(Presi));
            a.Residuo = a.Residuo.subtract(t);
            Presi = Presi.add(t);
        }
        e.Interessi = e.Interessi.add(Presi);
        return Presi;
    }

    /** Consuma i prestiti della pila dal più vecchio, sulla parte non riservata alle scelte. @return la quantità non trovata */
    private static BigDecimal ConsumaPrestiti(Registro r, Esito e, Pila p, BigDecimal Quantita, Riserve Ris) {
        BigDecimal Resta = Quantita;
        if (p == null) return Resta;
        for (Aperto a : p.Coda) {
            if (Resta.signum() <= 0) break;
            if (a.Valore == null) continue;
            BigDecimal t = Ris.Disponibile(a).min(Resta);
            if (t.signum() <= 0) continue;
            Quota(r, e, a, t);
            Resta = Resta.subtract(t);
        }
        return Resta;
    }

    /**
     * Il token di debito coniato in ogni transazione, per collegare i prestiti classificati a mano: la riga dei fondi e il conio
     * hanno lo stesso hash e lo stesso wallet ({@link #Hash}). Il conio è un deposito marcato dall'importazione
     * ({@code DCZ - MINT TOKEN DI DEBITO}) o un deposito di un token di debito AAVE riconosciuto dal nome.
     *
     * @return hash della transazione → simbolo del token di debito (il primo, se sono più d'uno)
     */
    static Map<String, String> ConiiPerTransazione(Collection<String[]> Movimenti) {
        Map<String, String> Conii = new HashMap<>();
        for (String[] v : Movimenti) {
            if (v == null || v.length <= 27 || v[0] == null || !v[0].endsWith("_DC") || Trim(v[11]).isEmpty()) continue;
            boolean Conio = Trim(v[18]).equalsIgnoreCase(CAMPO18_CONIO) || Principale_DepositiPrelievi.IsTokenDebitoAave(v[11], v[27]);
            String h = Conio ? Hash(v) : null;
            if (h != null) Conii.putIfAbsent(h, v[11].trim());
        }
        return Conii;
    }

    /** Campo 18 del conio di un token di debito, come lo scrive l'importazione. */
    static final String CAMPO18_CONIO = "DCZ - MINT TOKEN DI DEBITO";

    /**
     * Collega la pila di un token di debito a quella della moneta di un prestito classificato a mano: le voci che il token aveva
     * già passano nella pila della moneta, unite in ordine di ID (ognuna delle due code resta nel suo ordine). Un token già
     * collegato resta alla prima moneta.
     */
    private static void Collega(Map<String, Pila> Pile, Map<String, String> Collegati, String ChiaveDebito, String ChiaveMoneta) {
        if (ChiaveDebito.equals(ChiaveMoneta) || Collegati.containsKey(ChiaveDebito)) return;
        Collegati.put(ChiaveDebito, ChiaveMoneta);
        Pila Vecchia = Pile.remove(ChiaveDebito);
        if (Vecchia == null) return;
        Pila Nuova = Pile.computeIfAbsent(ChiaveMoneta, k -> new Pila());
        Deque<Aperto> Unite = new ArrayDeque<>();
        while (!Nuova.Coda.isEmpty() || !Vecchia.Coda.isEmpty()) {
            boolean DallaNuova = Vecchia.Coda.isEmpty() || (!Nuova.Coda.isEmpty()
                    && String.CASE_INSENSITIVE_ORDER.compare(Nuova.Coda.peekFirst().Id, Vecchia.Coda.peekFirst().Id) <= 0);
            Unite.addLast(DallaNuova ? Nuova.Coda.pollFirst() : Vecchia.Coda.pollFirst());
        }
        Nuova.Coda.addAll(Unite);
        if (Nuova.MonetaFondi == null) Nuova.MonetaFondi = Vecchia.MonetaFondi;
        if (Nuova.Ultimo == null) {
            Nuova.Ultimo = Vecchia.Ultimo;
            Nuova.UltimoHash = Vecchia.UltimoHash;
        }
    }

    /**
     * Aggiunge alla pila gli interessi capitalizzati da un conio. Sono maturati prima del prestito della stessa transazione: se
     * quel prestito è già in fondo alla pila (la riga dei fondi viene prima del conio nella mappa) gli interessi gli passano davanti.
     */
    private static void AggiungiInteressi(Map<String, Pila> Pile, String Chiave, String[] v, BigDecimal Interesse) {
        if (Interesse.signum() <= 0) return;
        Pila p = Pile.computeIfAbsent(Chiave, k -> new Pila());
        Aperto i = new Aperto(v[0], Interesse, null);
        String h = Hash(v);
        if (h != null && h.equals(p.UltimoHash) && p.Ultimo != null && p.Coda.peekLast() == p.Ultimo
                && p.Ultimo.Residuo.compareTo(p.Ultimo.Qta) == 0) {
            Aperto prestito = p.Coda.pollLast();
            p.Coda.addLast(i);
            p.Coda.addLast(prestito);
        } else {
            p.Coda.addLast(i);
        }
    }

    /**
     * Consuma dalla pila la quantità indicata: i prestiti danno quote di valore, gli interessi vanno al mercato. In ordine di pila
     * (come prima del 05/12/2026), oppure prima tutti gli interessi e poi i prestiti dal più vecchio ({@code InteressiPrima}). I
     * prestiti danno solo la parte non riservata alle scelte dell'utente.
     */
    private static void Consuma(Registro r, Esito e, Pila p, BigDecimal Quantita, boolean InteressiPrima, Riserve Ris) {
        BigDecimal Resta = Quantita;
        if (InteressiPrima) {
            Resta = Resta.subtract(ConsumaInteressi(e, p, Resta));
            Resta = ConsumaPrestiti(r, e, p, Resta, Ris);
        } else if (p != null) {
            for (Aperto a : p.Coda) {
                if (Resta.signum() <= 0) break;
                BigDecimal Presa = (a.Valore == null ? a.Residuo : Ris.Disponibile(a)).min(Resta);
                if (Presa.signum() <= 0) continue;
                if (a.Valore != null) {
                    Quota(r, e, a, Presa);
                } else {
                    e.Interessi = e.Interessi.add(Presa);
                    a.Residuo = a.Residuo.subtract(Presa);
                }
                Resta = Resta.subtract(Presa);
            }
        }
        if (p != null) p.Coda.removeIf(a -> a.Residuo.signum() <= 0);
        e.NonTrovata = Resta.max(BigDecimal.ZERO);
    }

    /**
     * Se nel gruppo c'è un prestito aperto nella moneta indicata: una riga di prestito con un residuo, nella pila della moneta o
     * in una pila di token di debito con quella moneta dei fondi. È lo stesso criterio di {@link #ApertiPrima}.
     */
    private static boolean PrestitoAperto(Map<String, Pila> Pile, java.util.Set<String> IdPrestiti, String Gr, String Moneta) {
        String m = Trim(Moneta);
        for (Map.Entry<String, Pila> x : Pile.entrySet()) {
            if (!x.getKey().startsWith(Gr + "|")) continue;
            Pila c = x.getValue();
            if (!x.getKey().equalsIgnoreCase(Chiave(Gr, m)) && (c.MonetaFondi == null || !c.MonetaFondi.equalsIgnoreCase(m))) continue;
            for (Aperto a : c.Coda) {
                if (a.Valore != null && a.Residuo.signum() > 0 && IdPrestiti.contains(a.Id)) return true;
            }
        }
        return false;
    }

    /** La parte al mercato di un valore per una chiusura (eccedenza sulla base), non arrotondata. */
    private static BigDecimal Mercato(Esito e, BigDecimal valoreMercato) {
        if (e.Base.signum() <= 0 || e.Eccedenza().signum() <= 0) return e.Base.signum() <= 0 ? valoreMercato : BigDecimal.ZERO;
        return valoreMercato.multiply(e.Eccedenza(), MC).divide(e.Base, MC);
    }

    static String Hash(String[] v) {
        return v.length > 24 && v[24] != null && !v[24].isBlank() ? v[24].trim() + "|" + v[3] : null;
    }

    /**
     * Il debito estinto indicato su una restituzione in un'altra moneta ({@link #CHIAVE_DEBITO_MONETA}, {@link #CHIAVE_DEBITO_QTA}).
     * Vale solo se la moneta del debito è diversa da quella restituita: nella stessa moneta la restituzione chiude la quantità che
     * esce, e la parte oltre il prestito (interessi) vale il mercato. Un debito rimasto da una classificazione precedente con la
     * stessa moneta si ignora. Un prestito aperto nella moneta restituita non lo toglie: è una scelta dell'utente, e il registro
     * lo segnala soltanto ({@link Esito#AvvisoMoneta}, decisione D-P1 del 05/12/2026).
     *
     * @return {moneta, quantità positiva}, {@code null} se la riga non ne ha uno valido
     */
    static String[] DebitoRestituzione(String[] v) {
        if (!IsRestituzione(v) || v.length <= Derivati.CAMPO_DATI || v[Derivati.CAMPO_DATI] == null
                || !v[Derivati.CAMPO_DATI].contains(CHIAVE_DEBITO_MONETA)) return null;
        Map<String, String> d = Derivati.Dati(v);
        String Moneta = d.getOrDefault(CHIAVE_DEBITO_MONETA, "").trim();
        BigDecimal Qta = Numero(d.get(CHIAVE_DEBITO_QTA)).abs();
        if (Moneta.isEmpty() || Qta.signum() <= 0 || Moneta.equalsIgnoreCase(Trim(v[8]))) return null;
        return new String[]{Moneta, Qta.stripTrailingZeros().toPlainString()};
    }

    /**
     * Se per la restituzione indicata va chiesto il debito estinto: la moneta restituita non ha prestiti aperti nel gruppo wallet
     * prima della riga, e ce ne sono in altre monete, oppure la riga ha già un debito indicato (riclassificazione, correzione).
     * Con un prestito aperto nella moneta restituita non si chiede niente: la restituzione chiude quello.
     */
    static boolean ChiedereDebitoRestituzione(String ID) {
        String[] v = ID == null ? null : Principale.MappaCryptoWallet.get(ID);
        if (!IsRestituzione(v)) return false;
        if (IsRestituzioneInValuta(v)) return true;
        Map<String, BigDecimal> Aperti = ApertiPrima(ID);
        if (Aperti.containsKey(Trim(v[8]))) return false;
        return !Aperti.isEmpty() || DebitoRestituzione(v) != null;
    }

    // ------------------------------------------------------------- finestra di chiusura (scelta dei prestiti, D-P2 e D-P4)

    /** Un prestito aperto prima di una chiusura, come lo mostra la finestra di scelta. */
    record PrestitoProposto(String Id, String Rif, String Data, String Piattaforma, String Moneta, BigDecimal Qta, BigDecimal Valore,
            BigDecimal Disponibile) {
    }

    /** I prestiti aperti del gruppo prima di una riga, e gli interessi aperti per moneta. */
    record Situazione(List<PrestitoProposto> Prestiti, Map<String, BigDecimal> Interessi) {
        BigDecimal InteressiDi(String moneta) {
            return Interessi.getOrDefault(Trim(moneta), BigDecimal.ZERO);
        }
    }

    /** La proposta delle regole: interessi da dichiarare e capitale per prestito (ID → quantità), dal più vecchio. */
    record Proposta(BigDecimal Interessi, Map<String, BigDecimal> Capitale) {
    }

    /**
     * La situazione dei prestiti subito prima della riga, nel suo gruppo wallet. Il disponibile di ogni prestito toglie il capitale
     * che le scelte non ancora consumate riservano (regola "a"), comprese quelle delle righe successive, la riga stessa esclusa: è
     * lo stesso registro del calcolo vero, fermato alla riga ({@link #Costruisci(Collection, Function, String, boolean)}).
     */
    static Situazione SituazionePrima(String ID) {
        List<PrestitoProposto> L = new ArrayList<>();
        Map<String, BigDecimal> Int = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        String[] v = ID == null ? null : Principale.MappaCryptoWallet.get(ID);
        if (v == null) return new Situazione(L, Int);
        String PlusXW = DatabaseH2.Pers_Opzioni_Leggi("PlusXWallet");
        Function<String[], String> Gruppo = Gruppo(PlusXW != null && PlusXW.equalsIgnoreCase("SI"));
        //La riga senza le sue scelte: la finestra le propone di nuovo, non devono togliere disponibile a se stessa
        Map<String, String> Senza = Derivati.Dati(v);
        Senza.remove(CHIAVE_CHIUDE_PRESTITI);
        Registro r = Costruisci(ConRiga(ID, v, Senza), Gruppo, ID, false);
        Collection<String[]> Prima = Principale.MappaCryptoWallet.headMap(ID, false).values();
        String MioGruppo = Gruppo.apply(v);
        for (String[] p : Prima) {
            if (!IsPrestito(p) || !MioGruppo.equals(Gruppo.apply(p))) continue;
            BigDecimal Residuo = r.Residui.getOrDefault(p[0], BigDecimal.ZERO);
            if (Residuo.signum() <= 0) continue;
            String Rif = Lignaggio(p).isEmpty() ? p[0] : Lignaggio(p);
            BigDecimal Disp = r.Disponibili.getOrDefault(p[0], Residuo).min(Residuo);
            Map<String, String> d = Derivati.Dati(p);
            BigDecimal Qta = d.containsKey(CHIAVE_PRESTITO_QTA) ? Numero(d.get(CHIAVE_PRESTITO_QTA)).abs() : Numero(p[13]).abs();
            L.add(new PrestitoProposto(p[0], Rif, p[1], Trim(p[3]), Trim(p[11]), Qta, Numero(p[15]), Disp));
        }
        for (Map.Entry<String, BigDecimal> x : r.InteressiAperti.entrySet()) {
            if (x.getKey().startsWith(MioGruppo + "|")) Int.merge(x.getKey().substring(MioGruppo.length() + 1), x.getValue(), BigDecimal::add);
        }
        return new Situazione(L, Int);
    }

    /**
     * La proposta delle regole per un debito estinto {@code D} nella moneta indicata: interessi = quelli rimasti aperti nel registro
     * (al massimo {@code D}), capitale = il resto, dal prestito più vecchio. La parte di {@code D} oltre il capitale disponibile non
     * si propone come interessi: il registro la vale comunque al mercato, e scritta come interessi resterebbe tale anche dopo,
     * quando un prestito classificato più tardi (con data precedente) potrebbe chiuderla (difetto B del controllo del 05/12/2026).
     */
    static Proposta Proponi(Situazione s, String Moneta, BigDecimal D) {
        BigDecimal Interessi = s.InteressiDi(Moneta).min(D.max(BigDecimal.ZERO));
        return new Proposta(Interessi, Capitale(s, Moneta, D.subtract(Interessi).max(BigDecimal.ZERO)));
    }

    /** Il capitale indicato distribuito sui prestiti della moneta dal più vecchio (ID → quantità, solo quelli toccati). */
    static Map<String, BigDecimal> Capitale(Situazione s, String Moneta, BigDecimal Totale) {
        Map<String, BigDecimal> C = new java.util.LinkedHashMap<>();
        BigDecimal Resta = Totale;
        for (PrestitoProposto p : s.Prestiti()) {
            if (Resta.signum() <= 0) break;
            if (!p.Moneta().equalsIgnoreCase(Trim(Moneta))) continue;
            BigDecimal t = p.Disponibile().min(Resta);
            if (t.signum() <= 0) continue;
            C.put(p.Id(), t);
            Resta = Resta.subtract(t);
        }
        return C;
    }

    /**
     * L'esito della riga se avesse i dati indicati (anteprima della finestra): registro sulle righe precedenti più una copia della
     * riga con quei dati. {@code null} se la riga non c'è.
     */
    static Esito Simula(String ID, Map<String, String> Dati) {
        String[] v = ID == null ? null : Principale.MappaCryptoWallet.get(ID);
        if (v == null) return null;
        String PlusXW = DatabaseH2.Pers_Opzioni_Leggi("PlusXWallet");
        return Costruisci(ConRiga(ID, v, Dati), Gruppo(PlusXW != null && PlusXW.equalsIgnoreCase("SI")), ID, true).Chiusure.get(ID);
    }

    /** Tutte le righe in ordine, con al posto della riga indicata una sua copia con i dati dati (la mappa non si tocca). */
    private static List<String[]> ConRiga(String ID, String[] v, Map<String, String> Dati) {
        String[] c = v.clone();
        Derivati.ImpostaDati(c, Dati);
        List<String[]> L = new ArrayList<>(Principale.MappaCryptoWallet.size());
        for (String[] x : Principale.MappaCryptoWallet.values()) L.add(x == v || ID.equalsIgnoreCase(x[0]) ? c : x);
        return L;
    }

    /**
     * Scrive sulla riga le scelte della finestra: debito estinto (solo se indicato), interessi maturati, prestiti scelti (vuota =
     * dal più vecchio). Con {@code Interessi == null} toglie interessi e scelte (la riga torna alle regole).
     */
    static void ImpostaChiusura(String[] v, String DebitoMoneta, String DebitoQta, BigDecimal Interessi, List<Scelta> Scelte) {
        if (v == null || v.length <= Derivati.CAMPO_DATI) return;
        ImpostaDebito(v, DebitoMoneta, DebitoQta);
        Map<String, String> d = Derivati.Dati(v);
        d.remove(CHIAVE_INTERESSI_MATURATI);
        d.remove(CHIAVE_CHIUDE_PRESTITI);
        //Una chiusura scritta a mano non è più della classificazione automatica di Nexo, che non la riscrive (NexoCreditLine)
        d.remove(CHIAVE_AUTOMATICA_NEXO);
        if (Interessi != null) {
            d.put(CHIAVE_INTERESSI_MATURATI, Interessi.signum() == 0 ? "0" : Interessi.stripTrailingZeros().toPlainString());
            if (Scelte != null && !Scelte.isEmpty()) d.put(CHIAVE_CHIUDE_PRESTITI, TestoScelte(Scelte));
        }
        Derivati.ImpostaDati(v, d);
    }

    private static String Trim(String s) {
        return s == null ? "" : s.trim();
    }

    private static String Chiave(String gruppo, String moneta) {
        return gruppo + "|" + (moneta == null ? "" : moneta.trim());
    }

    private static BigDecimal Numero(String s) {
        if (s == null || s.isBlank()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s.trim());
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    /**
     * Corrispettivo fiscale di una restituzione o di una liquidazione abbinata a un prestito, per il motore.
     *
     * @return il corrispettivo come testo, {@code null} se la riga non chiude nessun prestito (vale il suo valore)
     */
    static String Corrispettivo(String[] v) {
        if (!IsChiusura(v)) return null;
        Esito e = Registro().Chiusure.get(v[0]);
        if (e == null || !e.Abbinata()) return null;
        return e.Corrispettivo(Numero(v[15])).toPlainString();
    }

    /**
     * Corrispettivo fiscale di una riga per chi somma i corrispettivi (quadro RT, plusvalenze per aliquota, costo netto, colonna
     * della tabella): il valore {@code [15]}, salvo per restituzioni e liquidazioni con plusvalenza calcolata, dove è costo più
     * plusvalenza ({@code [16] + [19]}), cioè il corrispettivo che il motore ha usato. Legge solo le uscite del motore, non il
     * registro. Sulle altre righe le due cose coincidono (verificato su 23.094 righe "S" il 03/12/2026), ma per loro si lascia
     * {@code [15]} così com'è scritto.
     */
    static String CorrispettivoFiscale(String[] v) {
        if (v == null || v.length <= 33) return v == null || v.length <= 15 ? "" : v[15];
        if (!IsChiusura(v) || !"S".equals(v[33])) return v[15];
        if (!Funzioni.isNumeric(v[19], false) || (v[16] != null && !v[16].isBlank() && !Funzioni.isNumeric(v[16], false))) return v[15];
        return Numero(DeduzioneCommissioni.CostoFiscale(v)).add(new BigDecimal(v[19].trim())).toPlainString();
    }

    /** Colonna «Corrispettivo fiscale» delle tabelle dei movimenti: il corrispettivo per le righe con plusvalenza calcolata, vuota per le altre. */
    static String ColonnaCorrispettivo(String[] v) {
        if (v == null || v.length <= 33 || !"S".equals(v[33])) return "";
        String c = CorrispettivoFiscale(v);
        return c == null ? "" : c;
    }

    /** @return vero se il corrispettivo fiscale della riga è diverso dal suo valore {@code [15]} */
    static boolean CorrispettivoDiverso(String[] v) {
        if (!IsChiusura(v)) return false;
        String c = CorrispettivoFiscale(v);
        return Numero(c).compareTo(Numero(v[15])) != 0;
    }

    /** L'abbinamento della riga, {@code null} se non è una restituzione o una liquidazione. */
    static Esito Abbinamento(String ID) {
        return ID == null ? null : Registro().Chiusure.get(ID);
    }

    /** Le restituzioni e le liquidazioni che non chiudono nessun prestito (voce degli errori), in ordine di ID. */
    static List<String> SenzaPrestito() {
        return SenzaPrestito(Registro());
    }

    /**
     * Come {@link #SenzaPrestito()}, su una copia dei movimenti (nell'ordine della mappa): per il thread delle tabelle secondarie,
     * che non legge la mappa viva.
     */
    static List<String> SenzaPrestito(Collection<String[]> Movimenti) {
        String PlusXW = DatabaseH2.Pers_Opzioni_Leggi("PlusXWallet");
        return SenzaPrestito(Costruisci(Movimenti, Gruppo(PlusXW != null && PlusXW.equalsIgnoreCase("SI"))));
    }

    static List<String> SenzaPrestito(Registro r) {
        List<String> ID = new ArrayList<>();
        for (Map.Entry<String, Esito> e : r.Chiusure.entrySet()) {
            if (e.getValue().SenzaAbbinamento()) ID.add(e.getKey());
        }
        Collections.sort(ID, String.CASE_INSENSITIVE_ORDER);
        return ID;
    }

    /**
     * I dati della riga che il motore legge oltre ai campi già nell'impronta: tutte le chiavi del registro
     * ({@link #CHIAVI_REGISTRO}). Vuoto se la riga non ne ha.
     */
    static String DatiImpronta(String[] v) {
        if (v == null || v.length <= Derivati.CAMPO_DATI || v[Derivati.CAMPO_DATI] == null || v[Derivati.CAMPO_DATI].isBlank()) return "";
        String Testo = v[Derivati.CAMPO_DATI];
        boolean Presente = false;
        for (String k : CHIAVI_REGISTRO) {
            if (Testo.contains(k)) {
                Presente = true;
                break;
            }
        }
        if (!Presente) return "";
        Map<String, String> d = Derivati.Dati(v);
        StringBuilder sb = new StringBuilder();
        for (String k : CHIAVI_REGISTRO) {
            String x = d.get(k);
            if (x != null) sb.append(k).append('=').append(x).append('|');
        }
        return sb.toString();
    }

    /**
     * Le scelte di tutte le righe ({@link #CHIAVE_CHIUDE_PRESTITI}) per riferimento al prestito (lignaggio o ID): per ogni riferimento
     * il testo "riga:quantità" delle chiusure che lo riservano. Serve all'impronta del motore ({@link #RiservaImpronta}): una scelta
     * riserva capitale anche alle restituzioni <b>precedenti</b> (regola "a"), quindi cambiarla deve sporcare il prestito scelto, che
     * viene prima di tutte le righe di cui cambia il corrispettivo, non solo la riga che la porta.
     */
    static Map<String, String> RiservePerRif(Collection<String[]> Movimenti) {
        Map<String, String> m = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : Movimenti) {
            if (v == null || v.length <= Derivati.CAMPO_DATI || v[Derivati.CAMPO_DATI] == null
                    || !v[Derivati.CAMPO_DATI].contains(CHIAVE_CHIUDE_PRESTITI)) continue;
            for (Scelta x : Scelte(Derivati.Dati(v)))
                m.merge(x.Rif(), v[0] + ":" + x.Qta().stripTrailingZeros().toPlainString(), (a, b) -> a + "," + b);
        }
        return m;
    }

    /** La parte dell'impronta di una riga dovuta alle scelte che la riservano come prestito (vuota per quasi tutte le righe). */
    static String RiservaImpronta(Map<String, String> Riserve, String[] v) {
        if (Riserve == null || Riserve.isEmpty() || v == null) return "";
        String a = Riserve.getOrDefault(v[0], ""), l = Lignaggio(v), b = l.isEmpty() ? "" : Riserve.getOrDefault(l, "");
        return a.isEmpty() && b.isEmpty() ? "" : a + "|" + b;
    }

    /** Toglie dal campo dati tutte le chiavi del registro, lasciando le altre: annullamento della classificazione. */
    static void TogliDatiRegistro(String[] v) {
        if (DatiImpronta(v).isEmpty()) return;
        Map<String, String> d = Derivati.Dati(v);
        for (String k : CHIAVI_REGISTRO) d.remove(k);
        Derivati.ImpostaDati(v, d);
    }

    /**
     * I prestiti aperti, moneta per moneta, nel gruppo wallet del movimento indicato e subito prima di esso.
     *
     * @return moneta → residuo, in ordine di moneta; vuota se l'ID non è in mappa
     */
    static Map<String, BigDecimal> ApertiPrima(String ID) {
        Map<String, BigDecimal> Aperti = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        String[] v = ID == null ? null : Principale.MappaCryptoWallet.get(ID);
        if (v == null) return Aperti;
        String PlusXW = DatabaseH2.Pers_Opzioni_Leggi("PlusXWallet");
        Function<String[], String> Gruppo = Gruppo(PlusXW != null && PlusXW.equalsIgnoreCase("SI"));
        Collection<String[]> Prima = Principale.MappaCryptoWallet.headMap(ID, false).values();
        Registro r = Costruisci(Prima, Gruppo);
        String MioGruppo = Gruppo.apply(v);
        for (String[] p : Prima) {
            if (!IsPrestito(p) || !MioGruppo.equals(Gruppo.apply(p))) continue;
            BigDecimal Residuo = r.Residui.getOrDefault(p[0], BigDecimal.ZERO);
            if (Residuo.signum() > 0) Aperti.merge(p[11].trim(), Residuo, BigDecimal::add);
        }
        return Aperti;
    }

    /**
     * Proposta del debito estinto da una liquidazione, per il dialogo di classificazione: dal burn del token di debito AAVE
     * nella stessa transazione e nello stesso wallet quando c'è (quantità bruciata, moneta del prestito aperto il cui nome
     * chiude il simbolo del token), altrimenti dall'unica moneta con prestiti aperti e il suo residuo.
     *
     * @return {moneta, quantità}, con testi vuoti per ciò che non si ricava
     */
    static String[] PropostaDebito(String ID) {
        String[] Proposta = {"", ""};
        String[] v = ID == null ? null : Principale.MappaCryptoWallet.get(ID);
        if (v == null) return Proposta;
        Map<String, BigDecimal> Aperti = ApertiPrima(ID);
        String SimboloBurn = null;
        BigDecimal QtaBurn = null;
        if (v.length > 24 && v[24] != null && !v[24].isBlank()) {
            for (String[] m : Principale.MappaCryptoWallet.values()) {
                if (m == v || !v[24].equals(m[24]) || !v[3].equals(m[3]) || !m[0].endsWith("_PC")) continue;
                if (Principale_DepositiPrelievi.IsTokenDebitoAave(m[8], m.length > 25 ? m[25] : "")) {
                    SimboloBurn = m[8];
                    QtaBurn = Numero(m[10]).abs();
                    break;
                }
            }
        }
        String Moneta = null;
        if (SimboloBurn != null) {
            for (String c : Aperti.keySet()) {
                if (SimboloBurn.toUpperCase(java.util.Locale.ROOT).endsWith(c.toUpperCase(java.util.Locale.ROOT))
                        && (Moneta == null || c.length() > Moneta.length())) Moneta = c;
            }
        }
        if (Moneta == null && Aperti.size() == 1) Moneta = Aperti.keySet().iterator().next();
        if (Moneta == null) return Proposta;
        Proposta[0] = Moneta;
        BigDecimal Qta = QtaBurn != null && QtaBurn.signum() > 0 ? QtaBurn : Aperti.get(Moneta);
        Proposta[1] = Qta == null ? "" : Qta.stripTrailingZeros().toPlainString();
        return Proposta;
    }

    /** Prezzo in euro di un'unità di una moneta a un istante ({@code null} se non c'è), sostituibile nei test. */
    interface PrezzoUnitario {
        BigDecimal Prezzo(String moneta, long istante);
    }

    /** La proposta della Credit Line di Nexo ({@code null} se la riga non è sua), sostituibile nei test. */
    static Function<String[], String[]> PropostaNexo = NexoCreditLine::PropostaDebito;

    static PrezzoUnitario Prezzatore = (moneta, istante) -> {
        Moneta m = new Moneta();
        m.InserisciValori(moneta, "1", null, "Crypto");
        BigDecimal b = Numero(Prezzi.DammiPrezzoTransazione(m, null, istante, "0", true, 10, "", ""));
        return b.signum() > 0 ? b : null;
    };

    /**
     * Proposta del debito estinto da una restituzione pagata in euro ({@link #IsRestituzioneInValuta}): l'unica moneta con prestiti
     * aperti prima della riga nel gruppo wallet, e gli euro pagati convertiti al prezzo di quella moneta, al massimo il residuo aperto.
     * Con più monete aperte, o senza prezzo, la parte che non si ricava resta vuota: la sceglie l'utente. Per un rimborso della Credit
     * Line di Nexo la proposta è invece quella della regola «un solo debito, il più vecchio prima» ({@link NexoCreditLine#PropostaDebito}).
     *
     * @return {moneta, quantità}, con testi vuoti per ciò che non si ricava
     */
    static String[] PropostaDebitoInValuta(String ID) {
        String[] Proposta = {"", ""};
        String[] v = ID == null ? null : Principale.MappaCryptoWallet.get(ID);
        if (!IsRestituzioneInValuta(v)) return Proposta;
        String[] Nexo = PropostaNexo.apply(v);
        if (Nexo != null) return Nexo;
        Map<String, BigDecimal> Aperti = ApertiPrima(ID);
        if (Aperti.size() != 1) return Proposta;
        Map.Entry<String, BigDecimal> x = Aperti.entrySet().iterator().next();
        Proposta[0] = x.getKey();
        BigDecimal Euro = Numero(v[15]).abs();
        long Istante = v[0].length() >= 14 ? FunzioniDate.ConvertiDataIDinLong(v[0].substring(0, 14)) : 0;
        BigDecimal Prezzo = Euro.signum() > 0 && Istante > 0 ? Prezzatore.Prezzo(x.getKey(), Istante) : null;
        if (Prezzo == null || Prezzo.signum() <= 0) return Proposta;
        BigDecimal Qta = Euro.divide(Prezzo, MC).min(x.getValue());
        Proposta[1] = Qta.setScale(8, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        return Proposta;
    }

    /**
     * Legge il debito estinto scritto dall'utente come «quantità moneta» (per esempio {@code 500 USDC}, virgola o punto
     * decimale, anche nell'ordine inverso).
     *
     * @return {moneta, quantità positiva}, {@code null} se il testo non si capisce
     */
    static String[] LeggiDebito(String testo) {
        if (testo == null) return null;
        String[] Parti = testo.trim().split("\\s+");
        if (Parti.length != 2) return null;
        for (int i = 0; i < 2; i++) {
            String q = Parti[i].replace(',', '.');
            try {
                BigDecimal b = new BigDecimal(q);
                String m = Parti[1 - i];
                if (b.signum() <= 0 || m.isBlank()) return null;
                return new String[]{m, b.stripTrailingZeros().toPlainString()};
            } catch (NumberFormatException ex) {
                //provo l'altro ordine
            }
        }
        return null;
    }

    /** Scrive (o toglie, con moneta vuota) il debito estinto da una liquidazione o da una restituzione in un'altra moneta nel campo dati della riga. */
    static void ImpostaDebito(String[] v, String moneta, String qta) {
        if (v == null || v.length <= Derivati.CAMPO_DATI) return;
        Map<String, String> d = Derivati.Dati(v);
        d.remove(CHIAVE_DEBITO_MONETA);
        d.remove(CHIAVE_DEBITO_QTA);
        if (moneta != null && !moneta.isBlank() && qta != null && !qta.isBlank()) {
            d.put(CHIAVE_DEBITO_MONETA, moneta.trim());
            d.put(CHIAVE_DEBITO_QTA, qta.trim());
        }
        Derivati.ImpostaDati(v, d);
    }

    /**
     * Spiegazione del corrispettivo di una restituzione o di una liquidazione, per il dettaglio del movimento e per il giro.
     *
     * @return le righe di testo, vuota se l'ID non è una restituzione o una liquidazione
     */
    static List<String> Spiegazione(String ID) {
        return Spiegazione(ID == null ? null : Principale.MappaCryptoWallet.get(ID), Abbinamento(ID));
    }

    /**
     * La stessa spiegazione con l'abbinamento dato: la sezione Prestiti usa quello del suo registro, costruito sulle righe di
     * adesso, che prima del ricalcolo può differire da quello corrente.
     */
    static List<String> Spiegazione(String[] v, Esito e) {
        List<String> Righe = new ArrayList<>();
        if (v == null || e == null) return Righe;
        boolean Liq = IsLiquidazione(v);
        //Restituzione pagata in euro: escono euro, il motore non calcola nessuna plusvalenza e non c'è un corrispettivo
        String Valuta = "Escono " + Qta(Numero(v[10]).abs()) + " " + Trim(v[8]) + ": nessun corrispettivo e nessuna plusvalenza.";
        if (e.InValuta && e.SenzaDebito) {
            Righe.add("Debito estinto non indicato: la restituzione non chiude nessun prestito.");
            Righe.add(Valuta);
            return Righe;
        }
        if (Liq && e.SenzaDebito) {
            Righe.add("Debito estinto non indicato: il corrispettivo è il valore di mercato del movimento.");
            return Righe;
        }
        BigDecimal Mercato = Numero(v[15]);
        BigDecimal InteressiPagati = e.Interessi.add(e.InteressiNuovi);
        if (!e.Abbinata() && !(e.InteressiPrima && InteressiPagati.signum() > 0) && !e.SenzaAbbinamento()) {
            Righe.add("Paga solo interessi maturati sul debito in " + e.Moneta + (e.InValuta ? "." : ": il corrispettivo è il valore di mercato del movimento."));
            if (e.InValuta) Righe.add(Valuta);
            return Righe;
        }
        if (!e.Abbinata() && !(e.InteressiPrima && InteressiPagati.signum() > 0)) {
            Righe.add("Nessun prestito aperto in " + e.Moneta + " nello stesso gruppo wallet: " + (e.InValuta ? "la restituzione non chiude niente."
                    : "il corrispettivo è il valore di mercato del movimento."));
            if (e.InValuta) Righe.add(Valuta);
            return Righe;
        }
        Righe.add((Liq || e.ConDebito || e.DaTokenDebito && e.InteressiPrima ? "Debito estinto: " : "Quantità restituita: ")
                + Qta(e.Base) + " " + e.Moneta
                + (e.ConDebito ? (e.InValuta ? " (pagati " : " (restituiti ") + Qta(Numero(v[10]).abs()) + " " + Trim(v[8]) + ")" : ""));
        if (e.InteressiPrima) {
            if (InteressiPagati.signum() > 0) {
                Righe.add("Interessi pagati per primi: " + Qta(InteressiPagati) + " " + e.Moneta
                        + (e.Interessi.signum() > 0 && e.InteressiNuovi.signum() > 0
                        ? " (" + Qta(e.Interessi) + " già aperti nel registro, " + Qta(e.InteressiNuovi) + (e.DaTokenDebito ? " maturati alla chiusura)" : " dichiarati in più)")
                        : e.Interessi.signum() > 0 ? " (già aperti nel registro)" : e.DaTokenDebito ? " (maturati alla chiusura)" : "")
                        + (e.InValuta ? "" : ", al valore di mercato " + Euro(ParteMercato(e, Mercato, InteressiPagati)) + " €"));
            } else {
                Righe.add("Interessi maturati: nessuno");
            }
        } else if (e.Interessi.signum() > 0) {
            Righe.add("Interessi maturati sul debito e aggiunti ai conii precedenti: " + Qta(e.Interessi) + " " + e.Moneta + (e.InValuta ? "" : ", al valore di mercato"));
        }
        for (Quota q : e.Quote) {
            String[] p = Principale.MappaCryptoWallet.get(q.IdPrestito());
            String Data = p == null ? q.IdPrestito() : p[1];
            Righe.add((e.Scelta ? "Prestito scelto del " : "Prestito del ") + Data + ": " + Qta(q.Qta()) + " " + e.Moneta
                    + " chiusi" + (e.InValuta ? "" : ", valore al prestito " + Euro(q.Valore()) + " €"));
        }
        BigDecimal Oltre = e.Eccedenza().subtract(e.InteressiPrima ? InteressiPagati : BigDecimal.ZERO).max(BigDecimal.ZERO);
        if (Oltre.signum() > 0) {
            Righe.add((e.InteressiPrima ? (e.Scelta ? "Oltre il capitale scelto: " : "Oltre i prestiti aperti: ") : "Oltre i prestiti aperti (interessi): ")
                    + Qta(Oltre) + " " + e.Moneta + (e.InValuta ? "" : ", al valore di mercato " + Euro(ParteMercato(e, Mercato, Oltre)) + " €"));
        }
        if (e.InteressiRimasti.signum() > 0) {
            Righe.add("Interessi dichiarati e non coperti dal pagamento: " + Qta(e.InteressiRimasti) + " " + e.Moneta + ", restano aperti");
        }
        if (e.AvvisoMoneta != null) {
            Righe.add("Avviso: prima di questa restituzione c'è un prestito aperto in " + e.AvvisoMoneta + ", che resta aperto.");
        }
        if (e.InValuta) Righe.add(Valuta);
        else Righe.add("Corrispettivo fiscale: " + Euro(e.Corrispettivo(Mercato)) + " € (valore di mercato del movimento " + Euro(Mercato) + " €)");
        return Righe;
    }

    /** Il valore di mercato della parte indicata del debito estinto, in proporzione. */
    private static BigDecimal ParteMercato(Esito e, BigDecimal Mercato, BigDecimal Parte) {
        return e.Base.signum() <= 0 ? BigDecimal.ZERO : Mercato.multiply(Parte, MC).divide(e.Base, MC);
    }

    private static String Qta(BigDecimal b) {
        return b.stripTrailingZeros().toPlainString();
    }

    private static String Euro(BigDecimal b) {
        return b.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
