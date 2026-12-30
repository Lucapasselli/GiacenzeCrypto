package com.giacenzecrypto.giacenze_crypto;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Una lettura dalla blockchain chiesta ai nodi pubblici di una rete, uno dopo l'altro finché uno risponde. La usano il valore delle
 * posizioni di liquidità ({@link ValorePosizioniLiquidita}) e i prezzi dalle pool DEX ({@link PrezziPoolDex}), che fanno molte letture di fila.
 *
 * <ul>
 * <li><b>Un nodo che limita le richieste non si aspetta finché ce n'è un altro.</b> Si lascia da parte per {@link #PAUSA_MS} e si passa al
 *     successivo. Il 30/12/2026 il primo nodo di Arbitrum rispondeva sempre 429 e ogni lettura aspettava 36 secondi prima di cambiare nodo.</li>
 * <li>Solo se nessun altro nodo ha risposto si torna a quelli lasciati da parte, con le attese di {@link OKX_WalletCarta#RpcNodo(String)}. Uno che
 *     limita anche così non si chiede più per {@link #PAUSA_MS}: chi chiama riceve un errore, che non vuol dire «nessun dato».</li>
 * <li><b>Un revert è la risposta del contratto</b>, non un guasto del nodo: gli altri nodi darebbero la stessa, quindi ci si ferma (come in
 *     {@link NodoPubblicoDefi}).</li>
 * </ul>
 */
final class GiroNodi {

    /** Per quanto si lascia da parte un nodo che limita le richieste. */
    static final long PAUSA_MS = 5 * 60_000L;

    /** Il lavoro da fare tutto sullo stesso nodo: una chiamata, o la ricerca di un blocco. */
    interface Lavoro<T> {
        T Esegui(OKX_WalletCarta.Rpc nodo) throws Exception;
    }

    /** Come si parla con un nodo: indirizzo e tentativi quando limita le richieste. */
    interface Fabbrica {
        OKX_WalletCarta.Rpc Nodo(String url, int tentativi);
    }

    private final Fabbrica fabbrica;
    private final LongSupplier orologio;
    /** Nodo lasciato da parte → istante in cui torna in gioco. Gli indirizzi possono contenere una chiave: mai scriverli. */
    private final Map<String, Long> daParte = new ConcurrentHashMap<>();
    /** Nodo che ha limitato anche dopo tutte le attese → istante in cui si può richiedere. */
    private final Map<String, Long> esauriti = new ConcurrentHashMap<>();

    GiroNodi(Fabbrica fabbrica, LongSupplier orologio) {
        this.fabbrica = fabbrica;
        this.orologio = orologio;
    }

    <T> T Esegui(List<String> nodi, Lavoro<T> lavoro) throws Exception {
        Exception ultimo = null;
        List<String> limitati = new ArrayList<>();
        for (String url : nodi) {
            if (Attivo(daParte, url)) {
                limitati.add(url);
                continue;
            }
            try {
                return lavoro.Esegui(fabbrica.Nodo(url, 1));
            } catch (OKX_WalletCarta.LimiteRichieste ex) {
                daParte.put(url, orologio.getAsLong() + PAUSA_MS);
                limitati.add(url);
                ultimo = ex;
            } catch (Exception ex) {
                if (ex instanceof InterruptedException || Revert(ex)) throw ex;
                ultimo = ex;
            }
        }
        for (String url : limitati) {
            if (Attivo(esauriti, url)) continue;
            try {
                T r = lavoro.Esegui(fabbrica.Nodo(url, OKX_WalletCarta.TENTATIVI_LIMITE));
                daParte.remove(url);
                return r;
            } catch (OKX_WalletCarta.LimiteRichieste ex) {
                esauriti.put(url, orologio.getAsLong() + PAUSA_MS);
                daParte.put(url, orologio.getAsLong() + PAUSA_MS);
                ultimo = ex;
            } catch (Exception ex) {
                if (ex instanceof InterruptedException || Revert(ex)) throw ex;
                ultimo = ex;
            }
        }
        if (ultimo != null) throw ultimo;
        throw new java.io.IOException(nodi.isEmpty() ? "nessun nodo per la rete" : "i nodi pubblici limitano le richieste");
    }

    private boolean Attivo(Map<String, Long> mappa, String url) {
        Long fine = mappa.get(url);
        if (fine == null) return false;
        if (orologio.getAsLong() < fine) return true;
        mappa.remove(url, fine);
        return false;
    }

    /** Il contratto ha rifiutato la chiamata. */
    static boolean Revert(Exception ex) {
        return ex != null && !(ex instanceof java.io.IOException) && String.valueOf(ex.getMessage()).toLowerCase(Locale.ROOT).contains("revert");
    }
}
