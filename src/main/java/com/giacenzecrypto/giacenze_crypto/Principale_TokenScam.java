package com.giacenzecrypto.giacenze_crypto;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Il segno SCAM di un token: come si mette, come si toglie e dove è scritto (27/12/2026). Un token con indirizzo e rete ha la sua riga in {@code RINOMINATOKEN}, e il segno
 * ({@code " **"} in fondo al nome) arriva sui movimenti al caricamento della tabella, anche su quelli importati dopo. Senza indirizzo il segno sta solo nel nome, sui movimenti di quel wallet.
 *
 * <p>Con un indirizzo il segno vale subito: non aspetta il Salva dei movimenti, e Annulla non lo toglie. Senza, è una modifica dei movimenti come le altre: resta con il Salva, e
 * quelli importati dopo arrivano senza ({@link Principale_TokenScamVista#Quando}).</p>
 */
final class Principale_TokenScam {

    static final String SEGNO = " **";

    private Principale_TokenScam() {
    }

    static String SenzaSegno(String nome) {
        return nome != null && Funzioni.isSCAM(nome) ? nome.substring(0, nome.length() - SEGNO.length()).trim() : nome;
    }

    /** Come è scritta in tabella la chiave di questo token: un indirizzo può esserci già con altre maiuscole. */
    static String Chiave(Map<String, String> nomi, String indirizzo, String rete) {
        String k = indirizzo + "_" + rete;
        if (nomi instanceof TreeMap<String, String> t) {
            String scritta = t.ceilingKey(k);
            if (scritta != null && scritta.equalsIgnoreCase(k)) return scritta;
        }
        return k;
    }

    /**
     * Segna un token con indirizzo e rete. Il nome che gli ha dato l'utente resta, con il segno in fondo: togliendolo torna quello, non il nome della prima importazione (B58).
     *
     * @param nome come si chiama adesso nei movimenti
     * @return il nome con il segno
     */
    static String Segna(String nome, String indirizzo, String rete) {
        String chiave = Chiave(DatabaseH2.RinominaToken_LeggiTabella(), indirizzo, rete);
        String[] era = DatabaseH2.RinominaToken_Leggi(chiave);
        String nuovo = SenzaSegno(era == null || Funzioni.noData(era[1]) ? nome : era[1]) + SEGNO;
        DatabaseH2.RinominaToken_Scrivi(chiave, SenzaSegno(nome), nuovo);
        return nuovo;
    }

    /** Toglie il segno a un token con indirizzo e rete. @return il nome senza il segno */
    static String Togli(String nome, String indirizzo, String rete) {
        String chiave = Chiave(DatabaseH2.RinominaToken_LeggiTabella(), indirizzo, rete);
        String[] era = DatabaseH2.RinominaToken_Leggi(chiave);
        String nuovo = SenzaSegno(era == null || Funzioni.noData(era[1]) ? nome : era[1]);
        DatabaseH2.RinominaToken_Scrivi(chiave, nuovo, nuovo);
        return nuovo;
    }

    /** Segna i token scelti nella pagina. I nomi nei movimenti cambiano al caricamento della tabella, che spetta a chi chiama. */
    static void Segna(Collection<Principale_TokenScamVista.Token> token) {
        for (Principale_TokenScamVista.Token t : token) {
            if (t.ConIndirizzo()) Segna(t.nomeRiga(), t.indirizzo(), t.rete());
            else Rinomina(t, SenzaSegno(t.nomeRiga()), SenzaSegno(t.nomeRiga()) + SEGNO);
        }
    }

    /** Toglie il segno, e il programma torna a cercare il prezzo di quei movimenti. */
    static void Togli(Collection<Principale_TokenScamVista.Token> token) {
        for (Principale_TokenScamVista.Token t : token) {
            if (t.ConIndirizzo()) Togli(t.nomeRiga(), t.indirizzo(), t.rete());
            else Rinomina(t, SenzaSegno(t.nomeRiga()) + SEGNO, SenzaSegno(t.nomeRiga()));
            for (String[] v : t.movimenti()) v[32] = "";
        }
    }

    private static void Rinomina(Principale_TokenScamVista.Token t, String da, String a) {
        for (String[] v : t.movimenti()) {
            if (da.equals(v[8])) v[8] = a;
            if (da.equals(v[11])) v[11] = a;
        }
    }

    /** È un token vero: la riga in tabella senza segno lo toglie dai sospetti, qui e nelle importazioni. */
    static void Vero(Principale_TokenScamVista.Token t) {
        Togli(t.nomeRiga(), t.indirizzo(), t.rete());
    }

    /** Il token torna fra i sospetti, com'era prima di {@link #Vero} o di {@link #Segna}. Senza la sua riga in tabella nessuno toglierebbe il segno ai movimenti: si toglie qui. */
    static void NonPiuVero(Principale_TokenScamVista.Token t) {
        for (Principale_TokenScamVista.Gamba g : t.gambe()) g.v()[g.colonna()] = SenzaSegno(g.v()[g.colonna()]);
        DatabaseH2.RinominaToken_Cancella(Chiave(DatabaseH2.RinominaToken_LeggiTabella(), t.indirizzo(), t.rete()));
    }

    /**
     * Rimette in tabella i token che hanno il segno nei movimenti ma non più la loro riga (B56): senza, una nuova importazione li scriverebbe senza segno, con un altro nome. Solo se tutte le
     * righe del token hanno il segno: la rinomina vale per ogni riga del contratto, e non deve cambiarne nessuna.
     *
     * @return quanti ne ha rimessi
     */
    static int RimettiInTabella(Collection<String[]> movimenti) {
        Map<String, String> nomi = DatabaseH2.RinominaToken_LeggiTabella();
        Map<String, String[]> mancano = new HashMap<>();
        Set<String> anche = new HashSet<>();
        for (String[] v : movimenti) {
            for (int c : new int[] {8, 11}) {
                String indirizzo = v[c == 8 ? 26 : 28];
                if (Funzioni.noData(v[c]) || Funzioni.noData(indirizzo)) continue;
                boolean segnato = Funzioni.isSCAM(v[c]);
                String rete = Funzioni.TrovaReteDaIMovimento(v);
                if (Funzioni.noData(rete) || nomi.containsKey(indirizzo + "_" + rete)) continue;
                String k = Principale_TokenScamVista.Chiave(indirizzo, rete);
                String[] primo = mancano.get(k);
                if (!segnato || primo != null && !primo[0].equals(v[c]) && !IdentitaNFT.IsNomeNFT(v[c])) anche.add(k);
                else if (primo == null) mancano.put(k, new String[] {v[c], indirizzo, rete});
            }
        }
        mancano.keySet().removeAll(anche);
        for (String[] t : mancano.values()) DatabaseH2.RinominaToken_Scrivi(t[1] + "_" + t[2], SenzaSegno(t[0]), t[0]);
        if (!mancano.isEmpty()) LoggerGC.logInfo("Token SCAM segnati solo nei movimenti, rimessi in tabella: " + mancano.size());
        return mancano.size();
    }
}
