package com.giacenzecrypto.giacenze_crypto;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Il nome che un contratto ha già nell'archivio, perché un'importazione nuova non gliene dia un secondo.
 * <p>Il nome della moneta è la chiave della pila LIFO. Se un wallet passa dall'explorer ai nodi pubblici, o da un explorer
 * all'altro, lo stesso contratto può arrivare con un nome diverso, di solito solo nelle maiuscole ({@code USDC.E} di
 * Blockscout contro {@code USDC.e} letto dal contratto, {@code abe} di Etherscan contro {@code ABE}): le righe nuove
 * finirebbero in una seconda pila. Decisione dell'utente dell'11/12/2026: si riusa il nome già in archivio.
 * <p>Solo contratti EVM (indirizzo {@code 0x} di 40 cifre): su XRPL, Algorand, Solana e Tron l'indirizzo della riga non e' sempre
 * quello di una moneta sola (su XRPL e' l'emittente, che puo' averne piu' d'una), e un nome preso da un'altra moneta unirebbe due
 * pile. Restano fuori anche gli NFT (il nome lo fa {@link IdentitaNFT}), i contratti rinominati dall'utente o marcati SCAM
 * ({@code RINOMINATOKEN}: la rinomina si applica già a ogni riga al caricamento della tabella) e i contratti che in archivio hanno
 * già più di un nome (non se ne sceglie uno a caso).
 * <p>Vale solo per le righe che nascono da adesso: l'archivio non si tocca.
 */
final class NomiTokenArchivio {

    private NomiTokenArchivio() {
    }

    /** Segnaposto di un contratto con più nomi in archivio. */
    private static final String AMBIGUO = "\u0000";

    private static final java.util.regex.Pattern INDIRIZZO_EVM = java.util.regex.Pattern.compile("0x[0-9a-fA-F]{40}");

    private static Map<String, String> IndiceCorrente;
    private static Object IndiceDi;
    private static long IndiceVersione = -1;

    /**
     * Il nome del contratto nell'archivio, {@code null} se non c'è, se ne ha più di uno o se è fuori dalla regola.
     * @param rete la rete del token ({@code BASE}, {@code ETH}...)
     * @param indirizzo l'indirizzo del contratto
     */
    static String Nome(String rete, String indirizzo) {
        if (rete == null || rete.isBlank() || !Evm(indirizzo)) return null;
        Map<String, String> i = IndiceAttuale();
        if (i == null) return null;
        String nome = i.get(Chiave(indirizzo, rete));
        return nome == null || nome.equals(AMBIGUO) ? null : nome;
    }

    /** Dimentica l'indice. Nel programma si rifà da solo quando cambiano i movimenti, serve ai test. */
    static synchronized void Dimentica() {
        IndiceCorrente = null;
    }

    /**
     * L'indice dell'archivio, rifatto quando cambiano i movimenti ({@link Principale#VersioneMovimenti}, a ogni
     * {@code Funzioni_AggiornaTutto}). Non segue la dimensione della mappa: un importatore che scrive le righe una transazione
     * alla volta lo rifarebbe a ogni transazione, e le righe della stessa importazione vengono comunque dalla stessa fonte.
     */
    private static synchronized Map<String, String> IndiceAttuale() {
        Map<String, String[]> m = Principale.MappaCryptoWallet;
        if (m == null) return null;
        if (IndiceCorrente != null && IndiceDi == m && IndiceVersione == Principale.VersioneMovimenti) {
            return IndiceCorrente;
        }
        Map<String, String> nuovo;
        try {
            nuovo = Indice(m.values(), Rinominati());
        } catch (RuntimeException e) {
            //Righe cambiate mentre le leggo (un aggiornamento della tabella durante l'importazione): nessuna sostituzione, si riprova
            LoggerGC.ScriviErrore(e);
            return null;
        }
        IndiceCorrente = nuovo;
        IndiceDi = m;
        IndiceVersione = Principale.VersioneMovimenti;
        return nuovo;
    }

    /** I contratti di {@code RINOMINATOKEN}, nella forma di {@link #Chiave}. Senza database nessuno. */
    private static Set<String> Rinominati() {
        Set<String> r = new HashSet<>();
        if (DatabaseH2.connection == null) return r;
        try {
            for (String k : DatabaseH2.RinominaToken_LeggiTabella().keySet()) {
                int sep = k.lastIndexOf('_');
                if (sep > 0) r.add(Chiave(k.substring(0, sep), k.substring(sep + 1)));
            }
        } catch (RuntimeException e) {
            LoggerGC.ScriviErrore(e);
        }
        return r;
    }

    /**
     * Indirizzo e rete → nome, dalle righe dei movimenti. Un contratto con due nomi diversi vale {@link #AMBIGUO}.
     * @param movimenti le righe dell'archivio
     * @param esclusi chiavi ({@link #Chiave}) dei contratti rinominati, che restano fuori
     */
    static Map<String, String> Indice(Collection<String[]> movimenti, Set<String> esclusi) {
        Map<String, String> indice = new HashMap<>();
        for (String[] v : movimenti) {
            if (v == null || v.length < 35) continue;
            String rete = Funzioni.TrovaReteDaIMovimento(v);
            if (rete == null || rete.isBlank()) continue;
            Aggiungi(indice, esclusi, rete, v[26], v[8], v[9]);
            Aggiungi(indice, esclusi, rete, v[28], v[11], v[12]);
        }
        return indice;
    }

    private static void Aggiungi(Map<String, String> indice, Set<String> esclusi, String rete, String indirizzo, String nome, String tipo) {
        if (!Evm(indirizzo) || nome == null || nome.isBlank()) return;
        if (tipo != null && tipo.trim().equalsIgnoreCase("NFT")) return;
        String k = Chiave(indirizzo, rete);
        if (esclusi.contains(k)) return;
        String n = nome.trim();
        if (Funzioni.isSCAM(n)) return;
        indice.merge(k, n, (vecchio, nuovo) -> vecchio.equals(nuovo) ? vecchio : AMBIGUO);
    }

    private static boolean Evm(String indirizzo) {
        return indirizzo != null && INDIRIZZO_EVM.matcher(indirizzo.trim()).matches();
    }

    static String Chiave(String indirizzo, String rete) {
        return indirizzo.trim().toLowerCase(Locale.ROOT) + "_" + rete.trim().toUpperCase(Locale.ROOT);
    }
}
