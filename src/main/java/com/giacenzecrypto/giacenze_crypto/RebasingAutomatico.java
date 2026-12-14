package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * I token a saldo variabile ({@link TokenRebasing}: stETH, AMPL...) cambiano quantità senza un trasferimento, quindi l'archivio resta
 * indietro rispetto alla blockchain. Come per gli aToken di AAVE (decisione dell'utente del 13/12/2026), l'interesse si registra al
 * <b>primo movimento successivo</b> del token: per ogni movimento si legge il saldo del wallet a fine del blocco prima e la differenza
 * con quello dell'archivio, prima di quel movimento, diventa una ricompensa ({@code STAKING REWARD}) che entra subito prima.
 * <p>
 * Se invece il saldo sulla blockchain è <b>più basso</b> (taglio di un validatore, rebase negativo di AMPL, ma anche un'uscita che
 * l'archivio non ha) si scrive un prelievo <b>da classificare</b> con una nota che dice da dove viene (decisione dell'utente del
 * 14/12/2026): il programma non può sapere se è una cessione o una perdita.
 * <p>
 * Come per AAVE, il maturato non ancora registrato al 31/12 non entra nel W/RW e, tra due movimenti, il programma resta più basso
 * della blockchain. Tutto o niente per movimento: un saldo non letto non scrive niente (mai una ricompensa a zero) e lo dice nel
 * resoconto. Una differenza non plausibile come interesse (più del {@value #TASSO_MASSIMO_ANNUO_PER_CENTO}% annuo del saldo, o con saldo
 * dell'archivio a zero) non si scrive: sarebbe un movimento mancante, non un interesse. Mai negli anni con una dichiarazione definitiva
 * né sulle righe già classificate. Solo sulle righe appena importate e solo dove si legge lo stato storico della rete
 * ({@link GiacenzeBlockchain#LeggiAiBlocchi}). Logica senza Swing, la lettura dei saldi è iniettabile.
 */
final class RebasingAutomatico {

    private RebasingAutomatico() {}

    /** Sotto questa differenza (nel token) è arrotondamento (stETH perde 1-2 wei a ogni trasferimento), non interesse. */
    static final BigDecimal SOGLIA = new BigDecimal("0.000001");
    /** Oltre questo interesse annuo, in percentuale del saldo, la differenza non si considera un interesse. */
    static final int TASSO_MASSIMO_ANNUO_PER_CENTO = 25;
    static final String NOTA_REWARD = "Interesse maturato dal token fino a questo movimento, letto dal saldo sulla blockchain.";
    static final String NOTA_CALO = "Il saldo del token sulla blockchain era più basso di quello del programma prima di questo movimento "
            + "(taglio di un validatore, ribasamento negativo o un'uscita non importata). Da classificare.";

    /** Anni con una dichiarazione definitiva. Sostituibile nei test. */
    static Supplier<Set<String>> AnniConDefinitiva = () -> Principale_Derivati.AnniConDefinitiva.get();

    /** Il saldo del wallet a fine di un blocco. */
    interface Fonte {
        /** @return il saldo, {@code null} se non si può leggere (rete senza storico, nodo che non risponde) */
        BigDecimal SaldoAFineBlocco(String rete, String wallet, String token, long blocco);
    }

    /** I nodi pubblici con lo stato storico, con la cache dei saldi già letti. */
    static Fonte Nodi = (rete, wallet, token, blocco) -> {
        if (!GiacenzeBlockchain.ReteSupportata(rete) || GiacenzeBlockchain.SenzaStorico(rete)) return null;
        Map<Long, String> letti = new LinkedHashMap<>();
        GiacenzeBlockchain.LeggiAiBlocchi(wallet, rete, new GiacenzeBlockchain.Richiesta(token, "", "Crypto", token), List.of(blocco), null, null,
                letti::putAll, new ArrayList<>());
        String t = letti.get(blocco);
        if (t == null || GiacenzeBlockchain.NON_DISPONIBILE.equals(t)) return null;
        try {
            return new BigDecimal(t);
        } catch (NumberFormatException ex) {
            return null;
        }
    };

    /** Cosa si è scritto e perché non si è scritto altro. */
    static final class Esito {
        int Rewards;
        int Cali;
        int InAnniDichiarati;
        final List<String> Avvisi = new ArrayList<>();
    }

    /**
     * Classifica i movimenti indicati dei token a saldo variabile.
     *
     * @param id i movimenti appena importati: sono i soli davanti a cui si scrive
     * @param mappa la mappa dei movimenti, a cui si aggiungono le righe nuove
     * @param nuovi riceve gli ID delle righe scritte
     */
    static Esito Classifica(Collection<String> id, Map<String, String[]> mappa, List<String> nuovi, Fonte fonte) {
        Esito esito = new Esito();
        if (TokenRebasing.Fonte.get().isEmpty()) return esito;
        Set<String> daVedere = new HashSet<>(id);
        //(wallet|rete|token) → i movimenti dell'archivio in ordine di ID, solo del sottowallet dell'indirizzo
        Map<String, List<String[]>> gruppi = new TreeMap<>();
        Set<String> chiaviNuove = new HashSet<>();
        Set<String> indirizzi = new HashSet<>();
        for (TokenRebasing.Token t : TokenRebasing.Fonte.get()) indirizzi.add(t.indirizzo().toLowerCase(Locale.ROOT));
        for (String[] v : mappa.values()) {
            if (v.length <= 28 || v[4] == null || !"Wallet".equalsIgnoreCase(v[4].trim())) continue;
            if (!indirizzi.contains(Minuscolo(v[26])) && !indirizzi.contains(Minuscolo(v[28]))) continue;
            String rete = Funzioni.TrovaReteDaIMovimento(v);
            if (rete == null) continue;
            for (int g = 0; g < 2; g++) {
                String address = g == 0 ? v[26] : v[28];
                if (TokenRebasing.Cerca(rete, address) == null) continue;
                String chiave = Chiave(v, rete, address);
                List<String[]> l = gruppi.computeIfAbsent(chiave, k -> new ArrayList<>());
                if (!l.contains(v)) l.add(v);
                if (daVedere.contains(v[0])) chiaviNuove.add(chiave);
            }
        }
        Set<String> dichiarati = AnniConDefinitiva.get();
        for (String chiave : chiaviNuove) {
            String[] parti = chiave.split("\\|", 3);
            Elabora(parti[0], parti[1], parti[2], gruppi.get(chiave), daVedere, mappa, nuovi, fonte, dichiarati, esito);
        }
        return esito;
    }

    private static String Minuscolo(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    private static String Chiave(String[] v, String rete, String address) {
        return v[3].split("\\(")[0].trim() + "|" + rete + "|" + address.trim().toLowerCase(Locale.ROOT);
    }

    private static void Elabora(String wallet, String rete, String token, List<String[]> righe, Set<String> daVedere, Map<String, String[]> mappa,
            List<String> nuovi, Fonte fonte, Set<String> dichiarati, Esito esito) {
        //Per blocco: i blocchi in ordine, con le loro righe in ordine di ID
        Map<Long, List<String[]>> perBlocco = new TreeMap<>();
        for (String[] v : righe) {
            long b = Blocco(v);
            if (b > 0) perBlocco.computeIfAbsent(b, k -> new ArrayList<>()).add(v);
        }
        BigDecimal saldo = BigDecimal.ZERO;
        Long precedente = null;
        long istantePrecedente = 0;
        for (Map.Entry<Long, List<String[]>> e : perBlocco.entrySet()) {
            long blocco = e.getKey();
            List<String[]> blocchiRighe = e.getValue();
            String[] primo = blocchiRighe.get(0);
            boolean nuovo = false;
            for (String[] v : blocchiRighe) if (daVedere.contains(v[0])) nuovo = true;
            long istante = FunzioniDate.ConvertiDataIDinLong(primo[0].split("_")[0]);
            if (nuovo && precedente != null) {
                boolean dichiarato = primo[1] != null && primo[1].length() >= 4 && dichiarati.contains(primo[1].substring(0, 4));
                if (dichiarato) {
                    esito.InAnniDichiarati++;
                } else {
                    BigDecimal letto = fonte.SaldoAFineBlocco(rete, wallet, token, blocco - 1);
                    if (letto == null) {
                        esito.Avvisi.add("saldo non letto al blocco " + (blocco - 1) + " (" + primo[0].substring(0, Math.min(14, primo[0].length())) + ")");
                    } else {
                        BigDecimal diff = letto.subtract(saldo);
                        if (diff.abs().compareTo(SOGLIA) >= 0) {
                            String[] riga = Scrivi(primo, wallet, rete, token, diff, saldo, istante, istantePrecedente, mappa, esito);
                            if (riga != null) {
                                nuovi.add(riga[0]);
                                saldo = saldo.add(diff);
                            }
                        }
                    }
                }
            }
            for (String[] v : blocchiRighe) saldo = saldo.add(Quantita(v, token));
            precedente = blocco;
            istantePrecedente = istante;
        }
    }

    /** La variazione del token in una riga: entrata positiva, uscita negativa. */
    private static BigDecimal Quantita(String[] v, String token) {
        BigDecimal q = BigDecimal.ZERO;
        if (v[26] != null && v[26].trim().equalsIgnoreCase(token) && !v[8].isBlank()) q = q.add(Numero(v[10]));
        if (v[28] != null && v[28].trim().equalsIgnoreCase(token) && !v[11].isBlank()) q = q.add(Numero(v[13]));
        return q;
    }

    private static long Blocco(String[] v) {
        try {
            return v.length > 23 && v[23] != null && !v[23].isBlank() ? Long.parseLong(v[23].trim()) : 0;
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    /**
     * Scrive la riga della differenza davanti al movimento.
     *
     * @return la riga, {@code null} se non si è scritto (differenza non plausibile come interesse, riga non costruibile)
     */
    private static String[] Scrivi(String[] movimento, String wallet, String rete, String token, BigDecimal diff, BigDecimal saldo, long istante,
            long istantePrecedente, Map<String, String[]> mappa, Esito esito) {
        boolean sale = diff.signum() > 0;
        if (sale && !Plausibile(diff, saldo, (istante - istantePrecedente) / 1000)) {
            esito.Avvisi.add("differenza di " + diff.stripTrailingZeros().toPlainString() + " non plausibile come interesse (" + movimento[0].substring(0,
                    Math.min(14, movimento[0].length())) + "): non scritta");
            return null;
        }
        String nome = movimento[26] != null && movimento[26].trim().equalsIgnoreCase(token) ? movimento[8] : movimento[11];
        Moneta m = new Moneta();
        m.SetNome(nome);
        m.Tipo = "Crypto";
        m.Qta = diff.stripTrailingZeros().toPlainString();
        m.MonetaAddress = token;
        m.SetNomeEsteso(nome);
        m.SetRete(rete);
        String identificazione = movimento[0].split("_").length > 1 ? movimento[0].split("_")[1] : wallet + " (" + rete + ")";
        String[] riga = MovimentiCrypto.creaMovimento(sale ? null : m, sale ? m : null, wallet + " (" + rete + ")", "Wallet", istante, null, null, 0, 1, null,
                sale ? NOTA_REWARD : NOTA_CALO, "A", movimento[24], sale ? "STAKING REWARD" : null, identificazione);
        if (riga == null) return null;
        riga[23] = movimento[23];
        riga[0] = MovimentiCrypto.getIDUnivoco(mappa, riga[0]);
        Principale.Funzione_AggiornaMappaWallets(riga);
        mappa.put(riga[0], riga);
        if (sale) esito.Rewards++;
        else esito.Cali++;
        return riga;
    }

    /** Vero se {@code diff} può essere un interesse: con un saldo, e sotto il tasso massimo sul tempo trascorso (almeno un mese). */
    static boolean Plausibile(BigDecimal diff, BigDecimal saldo, long secondiTrascorsi) {
        if (saldo.signum() <= 0) return false;
        double anni = Math.max(secondiTrascorsi / (365.0 * 24 * 3600), 1.0 / 12);
        BigDecimal massimo = saldo.multiply(BigDecimal.valueOf(TASSO_MASSIMO_ANNUO_PER_CENTO / 100.0 * anni));
        return diff.compareTo(massimo) <= 0;
    }

    private static BigDecimal Numero(String s) {
        try {
            return s == null || s.isBlank() ? BigDecimal.ZERO : new BigDecimal(s.trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }
}
