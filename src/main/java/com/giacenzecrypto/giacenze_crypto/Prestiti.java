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
 * quel dato resta al valore di mercato come prima (decisione D2).
 * <p>
 * Il registro si ricava sempre dai movimenti, mai da una tabella. L'abbinamento di una riga dipende solo dalle righe che la
 * precedono nell'ordine della mappa, quindi il ricalcolo incrementale resta corretto: cambiare un prestito sporca una chiave
 * precedente alla restituzione. L'unico dato che il motore legge fuori dai campi già nell'impronta è il debito estinto, che
 * entra nell'impronta con {@link #DatiImpronta}.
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

    /** Tutte le chiavi del campo dati che il registro legge (impronta, annullamento). */
    static final List<String> CHIAVI_REGISTRO = List.of(CHIAVE_DEBITO_MONETA, CHIAVE_DEBITO_QTA, CHIAVE_PRESTITO_DEBITO,
            CHIAVE_PRESTITO_QTA, CHIAVE_DEBITO_INTERESSE, CHIAVE_CHIUDE_DEBITO, CHIAVE_CHIUDE_QTA, CHIAVE_RINNOVO_VALORE, CHIAVE_RINNOVO_FONDI);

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
        /** Quantità che la riga doveva consumare dal registro e non ha trovato (né prestiti né interessi). */
        BigDecimal NonTrovata = BigDecimal.ZERO;
        /** Quantità di interessi già maturati (conii oltre i fondi) consumata: vale il mercato come l'eccedenza. */
        BigDecimal Interessi = BigDecimal.ZERO;
        /** Vero se la riga chiude un token di debito ({@link #CHIAVE_CHIUDE_DEBITO}). */
        boolean DaTokenDebito;

        /** @return vero se la riga va fra quelle senza prestito: non chiude niente e non è solo interesse */
        boolean SenzaAbbinamento() {
            if (Abbinata()) return false;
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
     * moneta {@code [8]} o da liquidazioni con {@link #CHIAVE_DEBITO_MONETA}. Prestiti riconosciuti dai token di debito AAVE v3:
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
        Registro r = new Registro();
        Map<String, Pila> Pile = new HashMap<>();
        Map<String, String> Conii = ConiiPerTransazione(Movimenti);
        //gruppo|token di debito → gruppo|moneta, per i token collegati a un prestito classificato a mano
        Map<String, String> Collegati = new HashMap<>();
        Function<String, String> K = k -> Collegati.getOrDefault(k, k);
        for (String[] v : Movimenti) {
            if (v == null || v.length <= 18) continue;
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
                p.Coda.addLast(a);
                p.Ultimo = a;
                p.UltimoHash = Hash(v);
                r.Residui.put(v[0], Qta);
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
                Consuma(r, e, Da, Bruciato);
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
                    //Base: la quantità pagata se esce la moneta dei fondi (trasferimento vero, pagato >= bruciato), altrimenti
                    //il bruciato (l'uscita di un aToken è al netto dei suoi interessi e può essere minore)
                    e.Base = IsRestituzione(v) && p != null && p.MonetaFondi != null && p.MonetaFondi.equalsIgnoreCase(Trim(v[8]))
                            && Uscita.compareTo(DaConsumare) >= 0 ? Uscita : DaConsumare;
                } else {
                    if (IsRestituzione(v)) {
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
                if (DaConsumare.signum() > 0 && (e.DaTokenDebito || !e.Moneta.isEmpty())) Consuma(r, e, p, DaConsumare);
            }
        }
        for (Map.Entry<String, Pila> x : Pile.entrySet()) r.Aperto.put(x.getKey(), x.getValue().Totale());
        return r;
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

    /** Consuma dalla pila, in ordine, la quantità indicata: i prestiti danno quote di valore, gli interessi vanno al mercato. */
    private static void Consuma(Registro r, Esito e, Pila p, BigDecimal Quantita) {
        BigDecimal DaChiudere = Quantita;
        while (p != null && !p.Coda.isEmpty() && DaChiudere.signum() > 0) {
            Aperto a = p.Coda.peekFirst();
            BigDecimal Presa = a.Residuo.min(DaChiudere);
            if (a.Valore != null) {
                BigDecimal Valore = a.Valore.multiply(Presa, MC).divide(a.Qta, MC);
                e.Quote.add(new Quota(a.Id, Presa, Valore));
                e.Chiusa = e.Chiusa.add(Presa);
                e.ValorePrestiti = e.ValorePrestiti.add(Valore);
            } else {
                e.Interessi = e.Interessi.add(Presa);
            }
            a.Residuo = a.Residuo.subtract(Presa);
            DaChiudere = DaChiudere.subtract(Presa);
            if (a.Valore != null) r.Residui.put(a.Id, a.Residuo);
            if (a.Residuo.signum() <= 0) p.Coda.pollFirst();
        }
        e.NonTrovata = DaChiudere.max(BigDecimal.ZERO);
    }

    /** La parte al mercato di un valore per una chiusura (eccedenza sulla base), non arrotondata. */
    private static BigDecimal Mercato(Esito e, BigDecimal valoreMercato) {
        if (e.Base.signum() <= 0 || e.Eccedenza().signum() <= 0) return e.Base.signum() <= 0 ? valoreMercato : BigDecimal.ZERO;
        return valoreMercato.multiply(e.Eccedenza(), MC).divide(e.Base, MC);
    }

    static String Hash(String[] v) {
        return v.length > 24 && v[24] != null && !v[24].isBlank() ? v[24].trim() + "|" + v[3] : null;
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
        return Numero(v[16]).add(new BigDecimal(v[19].trim())).toPlainString();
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

    /** Scrive (o toglie, con moneta vuota) il debito estinto da una liquidazione nel campo dati della riga. */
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
        List<String> Righe = new ArrayList<>();
        String[] v = ID == null ? null : Principale.MappaCryptoWallet.get(ID);
        Esito e = Abbinamento(ID);
        if (v == null || e == null) return Righe;
        boolean Liq = IsLiquidazione(v);
        if (Liq && e.SenzaDebito) {
            Righe.add("Debito estinto non indicato: il corrispettivo è il valore di mercato del movimento.");
            return Righe;
        }
        if (!e.Abbinata() && !e.SenzaAbbinamento()) {
            Righe.add("Paga solo interessi maturati sul debito in " + e.Moneta + ": il corrispettivo è il valore di mercato del movimento.");
            return Righe;
        }
        if (!e.Abbinata()) {
            Righe.add("Nessun prestito aperto in " + e.Moneta + " nello stesso gruppo wallet: il corrispettivo è il valore di mercato del movimento.");
            return Righe;
        }
        Righe.add((Liq ? "Debito estinto: " : "Quantità restituita: ") + e.Base.stripTrailingZeros().toPlainString() + " " + e.Moneta);
        if (e.Interessi.signum() > 0) {
            Righe.add("Interessi maturati sul debito e aggiunti ai conii precedenti: " + e.Interessi.stripTrailingZeros().toPlainString()
                    + " " + e.Moneta + ", al valore di mercato");
        }
        for (Quota q : e.Quote) {
            String[] p = Principale.MappaCryptoWallet.get(q.IdPrestito());
            String Data = p == null ? q.IdPrestito() : p[1];
            Righe.add("Prestito del " + Data + ": " + q.Qta().stripTrailingZeros().toPlainString() + " " + e.Moneta
                    + " chiusi, valore al prestito " + Euro(q.Valore()) + " €");
        }
        BigDecimal Mercato = Numero(v[15]);
        if (e.Eccedenza().signum() > 0) {
            BigDecimal ValEcc = e.Corrispettivo(Mercato).subtract(e.ValorePrestiti.setScale(2, RoundingMode.HALF_UP));
            Righe.add("Oltre i prestiti aperti (interessi): " + e.Eccedenza().stripTrailingZeros().toPlainString() + " " + e.Moneta
                    + ", al valore di mercato " + Euro(ValEcc) + " €");
        }
        Righe.add("Corrispettivo fiscale: " + Euro(e.Corrispettivo(Mercato)) + " € (valore di mercato del movimento " + Euro(Mercato) + " €)");
        return Righe;
    }

    private static String Euro(BigDecimal b) {
        return b.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
