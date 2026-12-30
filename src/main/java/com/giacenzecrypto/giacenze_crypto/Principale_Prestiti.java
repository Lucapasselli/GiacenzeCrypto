package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * La sezione Prestiti di Analisi Crypto (05/12/2026, {@code Analisi_Prestiti_Scelta_Interessi_Sezione.md}, decisione D-P6): i
 * prestiti con il residuo, le restituzioni e le liquidazioni con capitale, interessi e corrispettivo, i problemi (chiusure senza
 * prestito, scelte non valide, avvisi). Tutto ricavato dal registro ({@link Prestiti#Costruisci}) sulle righe di adesso, niente
 * nel database. Informativa: non scrive niente, le correzioni passano dalla finestra della classificazione. Che cosa se ne racconta
 * all'utente sta in {@link Principale_PrestitiVista}.
 */
final class Principale_Prestiti {

    private Principale_Prestiti() {
    }

    /** Come è nato un prestito. */
    enum Origine {
        /** I fondi classificati a mano. */
        A_MANO,
        /** Il giro automatico di AAVE versione 3. */
        AAVE,
        /** Il cambio della moneta del debito su AAVE ({@code swapDebt}). */
        RINNOVO
    }

    /**
     * Un prestito: riga dei fondi (a mano o AAVE) o prestito nuovo di un rinnovo.
     *
     * @param Fila i prestiti aperti con la stessa fila si chiudono dal più vecchio ({@link Prestiti.Registro#Fila})
     */
    record RigaPrestito(String Id, String Data, String Gruppo, String Piattaforma, String Moneta, BigDecimal Qta, BigDecimal Valore,
            BigDecimal Residuo, Origine Origine, String Fila) {
        boolean Aperto() {
            return Residuo.signum() > 0;
        }
    }

    /** I {@link RigaChiusura#Tipo tipi} di chiusura. */
    static final String RESTITUZIONE = "Restituzione", LIQUIDAZIONE = "Liquidazione", RINNOVO = "Rinnovo";

    /**
     * Una restituzione, una liquidazione o un rinnovo, con quello che chiude.
     *
     * @param Corrispettivo {@code null} se escono euro
     * @param CostoCarico la somma dei lotti usciti, {@code null} se il motore non l'ha calcolato, o non lo calcola (euro, rinnovo). Lo stesso per la plusvalenza
     * @param Dedotte le commissioni tolte dalla plusvalenza ({@link DeduzioneCommissioni}), zero se nessuna
     */
    record RigaChiusura(String Id, String Data, String Gruppo, String Piattaforma, String Tipo, BigDecimal QtaEsce, String MonetaEsce,
            String Moneta, BigDecimal Debito, BigDecimal Capitale, BigDecimal ValorePrestiti, BigDecimal Corrispettivo, BigDecimal Mercato,
            List<Prestiti.Quota> Quote, Prestiti.Esito Esito, BigDecimal CostoCarico, BigDecimal Dedotte, BigDecimal Plusvalenza) {
        /** Il costo da mettere accanto alla plusvalenza: corrispettivo meno questo deve dare quella. */
        BigDecimal CostoFiscale() {
            return CostoCarico == null ? null : CostoCarico.add(Dedotte);
        }
    }

    /** Un problema da guardare: chiusura senza prestito, scelta non valida o avviso. */
    record RigaProblema(String Id, String Data, String Gruppo, String Tipo, String Testo, boolean Avviso) {
    }

    /**
     * Tutto quello che la sezione mostra.
     *
     * @param InteressiAperti per {@link RigaPrestito#Fila}
     */
    record Quadro(List<RigaPrestito> Prestiti, List<RigaChiusura> Chiusure, List<RigaProblema> Problemi, Map<String, BigDecimal> InteressiAperti) {
    }

    /** Il quadro sulle righe di adesso (una copia della mappa), con le pile dell'opzione delle plusvalenze per wallet. */
    static Quadro Calcola() {
        String PlusXW = DatabaseH2.Pers_Opzioni_Leggi("PlusXWallet");
        return Calcola(new ArrayList<>(Principale.MappaCryptoWallet.values()), Prestiti.Gruppo(PlusXW != null && PlusXW.equalsIgnoreCase("SI")),
                Principale.MappaCryptoWallet);
    }

    /**
     * @param Movimenti le righe in ordine di mappa
     * @param Gruppo il gruppo della pila di una riga
     * @param PerId le righe per ID (date e monete dei prestiti citati dalle chiusure)
     */
    static Quadro Calcola(Collection<String[]> Movimenti, Function<String[], String> Gruppo, Map<String, String[]> PerId) {
        Prestiti.Registro r = Prestiti.Costruisci(Movimenti, Gruppo);
        List<RigaPrestito> LP = new ArrayList<>();
        List<RigaChiusura> LC = new ArrayList<>();
        for (String[] v : Movimenti) {
            if (v == null || v.length <= 18) continue;
            String Gr = Gruppo.apply(v);
            Map<String, String> d = Derivati.Dati(v);
            if (Prestiti.IsPrestito(v) && r.Residui.containsKey(v[0])) {
                BigDecimal Qta = d.containsKey(Prestiti.CHIAVE_PRESTITO_QTA) ? Num(d.get(Prestiti.CHIAVE_PRESTITO_QTA)).abs() : Num(v[13]).abs();
                BigDecimal Res = r.Residui.get(v[0]);
                LP.add(new RigaPrestito(v[0], v[1], Gr, T(v[3]), T(v[11]), Qta, Num(v[15]), Res,
                        d.containsKey(Prestiti.CHIAVE_PRESTITO_DEBITO) ? Origine.AAVE : Origine.A_MANO, r.Fila.get(v[0])));
            }
            if (Prestiti.IsRinnovo(v)) {
                Prestiti.Esito e = r.Rinnovi.get(v[0]);
                if (r.Residui.containsKey(v[0])) {
                    BigDecimal Qta = Num(v[13]).abs().subtract(Num(d.get(Prestiti.CHIAVE_DEBITO_INTERESSE)).abs());
                    BigDecimal Res = r.Residui.get(v[0]);
                    String Fondi = d.getOrDefault(Prestiti.CHIAVE_RINNOVO_FONDI, T(v[11]));
                    LP.add(new RigaPrestito(v[0], v[1], Gr, T(v[3]), Fondi, Qta, r.ValoriRinnovo.getOrDefault(v[0], BigDecimal.ZERO), Res,
                            Origine.RINNOVO, r.Fila.get(v[0])));
                }
                if (e != null) {
                    BigDecimal Val = r.ValoriRinnovo.getOrDefault(v[0], BigDecimal.ZERO);
                    LC.add(new RigaChiusura(v[0], v[1], Gr, T(v[3]), RINNOVO, Num(d.get(Prestiti.CHIAVE_CHIUDE_QTA)).abs(),
                            d.getOrDefault(Prestiti.CHIAVE_CHIUDE_DEBITO, ""), e.Moneta, e.Base, e.Chiusa, e.ValorePrestiti,
                            Val, Num(d.get(Prestiti.CHIAVE_RINNOVO_VALORE)), e.Quote, e, null, BigDecimal.ZERO, null));
                }
            }
            Prestiti.Esito e = r.Chiusure.get(v[0]);
            if (e != null) {
                BigDecimal M = Num(v[15]);
                //Pagata in euro: nessun corrispettivo, costo e plusvalenza (il motore non scarica niente dal LiFo)
                LC.add(new RigaChiusura(v[0], v[1], Gr, T(v[3]), Prestiti.IsLiquidazione(v) ? LIQUIDAZIONE : RESTITUZIONE,
                        Num(v[10]).abs(), T(v[8]), e.Moneta, e.Base, e.Chiusa, e.ValorePrestiti,
                        e.InValuta ? null : e.Abbinata() ? e.Corrispettivo(M) : M, M, e.Quote, e,
                        !e.InValuta && v.length > 19 && !T(v[16]).isEmpty() ? Num(v[16]) : null,
                        !e.InValuta && v.length > 33 ? DeduzioneCommissioni.Dedotte(v) : BigDecimal.ZERO,
                        !e.InValuta && v.length > 19 && !T(v[19]).isEmpty() ? Num(v[19]) : null));
            }
        }

        List<RigaProblema> LPr = new ArrayList<>();
        java.util.Set<String> Senza = new java.util.HashSet<>(Prestiti.SenzaPrestito(r));
        for (String[] v : Movimenti) {
            if (v == null || !Senza.contains(v[0])) continue;
            Prestiti.Esito e = r.Chiusure.get(v[0]);
            boolean InValuta = e != null && e.InValuta;
            LPr.add(new RigaProblema(v[0], v[1], Gruppo.apply(v), Prestiti.IsLiquidazione(v) ? LIQUIDAZIONE : RESTITUZIONE,
                    e != null && e.SenzaDebito ? (InValuta ? "Pagata in euro senza debito estinto: non chiude nessun prestito"
                            : "Debito estinto non indicato: corrispettivo al valore di mercato")
                            : InValuta ? "Nessun prestito aperto da chiudere: la restituzione in euro non chiude niente"
                            : "Nessun prestito aperto da chiudere: corrispettivo al valore di mercato", false));
        }
        for (Prestiti.Incoerenza x : r.Incoerenze) {
            String[] v = PerId.get(x.Id());
            LPr.add(new RigaProblema(x.Id(), v == null ? "" : v[1], v == null ? "" : Gruppo.apply(v),
                    v != null && Prestiti.IsLiquidazione(v) ? LIQUIDAZIONE : RESTITUZIONE, x.Testo(), x.Avviso()));
        }
        LPr.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.Id(), b.Id()));

        return new Quadro(LP, LC, LPr, r.InteressiAperti);
    }

    private static String T(String s) {
        return s == null ? "" : s.trim();
    }

    private static BigDecimal Num(String s) {
        if (s == null || s.isBlank()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s.trim());
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }
}
