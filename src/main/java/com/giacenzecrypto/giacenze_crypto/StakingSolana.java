package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Lo staking nativo di Solana: il SOL che il wallet delega a un validatore sta in un <i>conto di staking</i> (stake account) che
 * il wallet controlla, e lascia il wallet. Prima di questa classe usciva come un prelievo da classificare e, ritirato, rientrava
 * come un deposito nuovo senza costo di carico, con le ricompense dentro.
 * <p>
 * L'importazione ora sposta il SOL con due giroconti ({@code TI}) dal wallet al sottowallet {@value #SOTTOWALLET} alla delega e
 * indietro al prelievo, e scrive come ricompensa ({@code STAKING REWARD}) quello che ritorna in più del capitale versato. Un
 * giroconto fra sottowallet dello stesso wallet non ha effetti fiscali (stesso gruppo, stessa pila del LiFo), il saldo del wallet
 * resta uguale a quello della blockchain e il SOL in staking si vede con un nome che dice cos'è.
 * <p>
 * <b>Per cassa</b> (decisione dell'utente del 13/12/2026): la ricompensa matura dentro il conto senza nessuna transazione del
 * wallet, e si registra solo quando esce. <b>Prima il capitale</b> (stessa data): un prelievo restituisce capitale finché ce n'è,
 * il di più è ricompensa. Un prelievo parziale da un conto ancora attivo conta quindi come capitale e la ricompensa compare alla
 * chiusura, con lo stesso totale. Serve solo ciò che Helius dà (le variazioni, non i saldi assoluti).
 * <p>
 * <b>Il capitale si tiene per conto di staking</b>, non per wallet: con due conti, chiuderne uno non deve consumare il capitale
 * dell'altro. Il libro si ricostruisce dalle righe del sottowallet che portano {@code stakeAccount=<indirizzo>} nel campo {@code [47]}
 * ({@link #Libro}).
 * <p>
 * <b>Tutto o niente per transazione</b>, solo dalle importazioni da adesso in poi: si riconosce una transazione che il wallet paga e
 * che contiene soltanto istruzioni di sistema (crea conto), di staking (inizializza, delega, disattiva, preleva) e di compute
 * budget, dove il wallet è il {@code withdrawer} dei conti creati e la destinazione dei prelievi, e dove i conti tornano:
 * variazione del wallet più commissione = prelevato meno versato. Tutto il resto (divisione, unione, cambio di autorità, pool di
 * staking liquido come Jito o Marinade, che chiamano il programma da dentro il proprio) resta com'è. Un prelievo da un conto
 * delegato prima (capitale non nel libro) resta il deposito di prima.
 */
final class StakingSolana {

    private StakingSolana() {}

    /** Nome del sottowallet in cui sta il SOL in staking (scelta dell'utente, 13/12/2026). */
    static final String SOTTOWALLET = "Staking SOL";
    /** Chiave del campo {@code [47]} con l'indirizzo del conto di staking. */
    static final String CHIAVE_CONTO = "stakeAccount";
    static final String PROGRAMMA_STAKE = "Stake11111111111111111111111111111111111111";
    static final String PROGRAMMA_SISTEMA = "11111111111111111111111111111111";
    static final String PROGRAMMA_COMPUTE = "ComputeBudget111111111111111111111111111111";
    static final String NOTA_TI = "SOL in staking nativo. Resta del wallet e torna al prelievo del conto di staking. Non è una spesa.";
    static final String NOTA_REWARD = "Ricompense dello staking nativo, registrate al prelievo dal conto di staking.";
    /** Primo numero d'ordine delle righe nell'ID: dopo quelle della transazione (001, 002...) e dopo l'affitto Orca (900). */
    static final int NUMERO_TI = 910;
    static final int NUMERO_REWARD = 950;

    private static final BigDecimal LAMPORT_PER_SOL = new BigDecimal(1_000_000_000);

    // Codici delle istruzioni (u32 little endian), verificati su transazioni vere il 13/12/2026
    private static final int STAKE_INIZIALIZZA = 0;
    private static final int STAKE_DELEGA = 2;
    private static final int STAKE_PRELEVA = 4;
    private static final int STAKE_DISATTIVA = 5;
    private static final int STAKE_INIZIALIZZA_CONTROLLATA = 9;
    private static final int SISTEMA_CREA_CONTO = 0;
    private static final int SISTEMA_CREA_CONTO_CON_SEED = 3;

    /**
     * Una parte della transazione sul conto di staking.
     *
     * @param conto indirizzo del conto di staking
     * @param versato SOL che il wallet ha versato al conto (delega), zero se non è una delega
     * @param capitale SOL del prelievo che sono capitale
     * @param reward SOL del prelievo che sono ricompensa
     */
    record Operazione(String conto, BigDecimal versato, BigDecimal capitale, BigDecimal reward) {

        /** Il SOL che esce dal wallet e non va nella gamba SOL: versato meno quello che ritorna. */
        BigDecimal Netto() {
            return versato.subtract(capitale).subtract(reward);
        }
    }

    // ------------------------------------------------------------------------------------------------ libro

    /**
     * Il capitale che ogni conto di staking ha adesso nel sottowallet: entrate meno uscite delle righe in SOL che portano il conto.
     *
     * @param archivio movimenti già in archivio
     * @param indirizzo indirizzo del wallet (gli indirizzi Solana distinguono maiuscole e minuscole)
     * @return conto → capitale (solo i conti con capitale positivo)
     */
    static Map<String, BigDecimal> Libro(Collection<String[]> archivio, String indirizzo) {
        Map<String, BigDecimal> libro = new HashMap<>();
        if (indirizzo == null) return libro;
        for (String[] v : archivio) {
            if (v.length <= 13 || v[3] == null || v[4] == null || !SOTTOWALLET.equalsIgnoreCase(v[4].trim())) continue;
            if (!v[3].split("\\(")[0].trim().equals(indirizzo.trim())) continue;
            String conto = Derivati.Dati(v).get(CHIAVE_CONTO);
            if (conto == null || conto.isBlank()) continue;
            BigDecimal q = BigDecimal.ZERO;
            if ("SOL".equalsIgnoreCase(Testo(v[8]))) q = q.add(Numero(v[10]));
            if ("SOL".equalsIgnoreCase(Testo(v[11]))) q = q.add(Numero(v[13]));
            if (q.signum() != 0) libro.merge(conto, q, BigDecimal::add);
        }
        libro.values().removeIf(q -> q.signum() <= 0);
        return libro;
    }

    // ------------------------------------------------------------------------------------------------ riconoscimento

    /** Vero se la transazione ha un'istruzione del programma di staking al primo livello: serve a leggere il libro solo allora. */
    static boolean HaIstruzioniStake(JSONObject tx) {
        JSONArray istruzioni = tx.optJSONArray("instructions");
        if (istruzioni == null) return false;
        for (int i = 0; i < istruzioni.length(); i++) {
            if (PROGRAMMA_STAKE.equals(istruzioni.getJSONObject(i).optString("programId", ""))) return true;
        }
        return false;
    }

    /**
     * Riconosce le operazioni di staking di una transazione Helius. Tutto o niente: se qualcosa non è una forma riconosciuta, o
     * i conti non tornano, restituisce vuoto e il libro resta com'era. Altrimenti il libro è aggiornato.
     *
     * @param tx transazione nel formato "enhanced" di Helius
     * @param wallet indirizzo del wallet
     * @param libro capitale per conto di staking ({@link #Libro}), aggiornato solo in caso di successo
     */
    static List<Operazione> Riconosci(JSONObject tx, String wallet, Map<String, BigDecimal> libro) {
        List<Operazione> nessuna = List.of();
        JSONArray istruzioni = tx.optJSONArray("instructions");
        byte[] walletBytes = Trans_Solana.DecodificaBase58(wallet);
        if (istruzioni == null || walletBytes == null || walletBytes.length != 32) return nessuna;
        //Una transazione che non paga il wallet (un servizio che la manda per lui) non si tocca
        if (!wallet.equals(tx.optString("feePayer", ""))) return nessuna;

        Map<String, BigDecimal> variazioni = Variazioni(tx);
        Map<String, BigDecimal> copia = new HashMap<>(libro);
        List<Operazione> ops = new ArrayList<>();
        boolean stake = false;
        for (int i = 0; i < istruzioni.length(); i++) {
            JSONObject ix = istruzioni.getJSONObject(i);
            String programma = ix.optString("programId", "");
            if (!ProgrammaAmmesso(ix)) return nessuna;
            if (programma.equals(PROGRAMMA_COMPUTE)) continue;
            byte[] dati = Trans_Solana.DecodificaBase58(ix.optString("data", ""));
            if (dati == null || dati.length < 4) return nessuna;
            int codice = Codice(dati);
            JSONArray conti = ix.optJSONArray("accounts");
            if (conti == null) return nessuna;
            if (programma.equals(PROGRAMMA_SISTEMA)) {
                //Il conto si crea e si finanzia: l'importo lo dà la variazione del conto, che vale per createAccount e per la forma con seed
                if (codice != SISTEMA_CREA_CONTO && codice != SISTEMA_CREA_CONTO_CON_SEED) return nessuna;
                continue;
            }
            stake = true;
            switch (codice) {
                case STAKE_INIZIALIZZA, STAKE_INIZIALIZZA_CONTROLLATA -> {
                    if (conti.length() < 1) return nessuna;
                    String conto = conti.getString(0);
                    byte[] withdrawer = codice == STAKE_INIZIALIZZA
                            ? (dati.length >= 68 ? Arrays.copyOfRange(dati, 36, 68) : null)
                            : (conti.length() > 3 ? Trans_Solana.DecodificaBase58(conti.getString(3)) : null);
                    //Solo i conti che il wallet controlla: gli altri sono di un servizio o di un altro
                    if (!Arrays.equals(withdrawer, walletBytes)) return nessuna;
                    BigDecimal versato = variazioni.getOrDefault(conto, BigDecimal.ZERO);
                    if (versato.signum() <= 0 || copia.containsKey(conto)) return nessuna;
                    copia.put(conto, versato);
                    ops.add(new Operazione(conto, versato, BigDecimal.ZERO, BigDecimal.ZERO));
                }
                case STAKE_DELEGA, STAKE_DISATTIVA -> { } //nessun movimento di SOL
                case STAKE_PRELEVA -> {
                    if (conti.length() < 5 || dati.length < 12) return nessuna;
                    String conto = conti.getString(0);
                    if (!wallet.equals(conti.getString(1)) || !wallet.equals(conti.getString(4))) return nessuna;
                    BigDecimal disponibile = copia.get(conto);
                    //Capitale non nel libro (delega di un'importazione precedente, conto nato da una divisione): resta com'è
                    if (disponibile == null || disponibile.signum() <= 0) return nessuna;
                    BigDecimal prelevato = Lamport(dati, 4).divide(LAMPORT_PER_SOL);
                    if (prelevato.signum() <= 0) return nessuna;
                    BigDecimal capitale = prelevato.min(disponibile);
                    copia.put(conto, disponibile.subtract(capitale));
                    ops.add(new Operazione(conto, BigDecimal.ZERO, capitale, prelevato.subtract(capitale)));
                }
                default -> {
                    return nessuna; //divisione, unione, cambio di autorità, blocco, ridelega...
                }
            }
        }
        if (!stake || ops.isEmpty()) return nessuna;
        //I conti devono tornare: il wallet ha ricevuto il prelevato, ha versato il versato e ha pagato la commissione
        BigDecimal netto = BigDecimal.ZERO;
        for (Operazione o : ops) netto = netto.add(o.Netto());
        BigDecimal commissione = tx.optBigDecimal("fee", BigDecimal.ZERO).divide(LAMPORT_PER_SOL);
        BigDecimal variazioneWallet = variazioni.getOrDefault(wallet, BigDecimal.ZERO);
        if (variazioneWallet.add(commissione).add(netto).signum() != 0) return nessuna;
        libro.clear();
        libro.putAll(copia);
        libro.values().removeIf(q -> q.signum() <= 0);
        return ops;
    }

    /** Il SOL che esce dalla gamba SOL del wallet per le operazioni di staking: tolto dalla gamba, scrivono righe a parte. */
    static BigDecimal NettoSol(List<Operazione> ops) {
        BigDecimal n = BigDecimal.ZERO;
        for (Operazione o : ops) n = n.add(o.Netto());
        return n;
    }

    /** Solo programmi che una transazione di staking del wallet usa: sistema, staking, compute budget (anche negli interni). */
    private static boolean ProgrammaAmmesso(JSONObject ix) {
        if (!ProgrammaAmmesso(ix.optString("programId", ""))) return false;
        JSONArray interne = ix.optJSONArray("innerInstructions");
        if (interne == null) return true;
        for (int k = 0; k < interne.length(); k++) {
            if (!ProgrammaAmmesso(interne.getJSONObject(k).optString("programId", ""))) return false;
        }
        return true;
    }

    private static boolean ProgrammaAmmesso(String programma) {
        return programma.equals(PROGRAMMA_STAKE) || programma.equals(PROGRAMMA_SISTEMA) || programma.equals(PROGRAMMA_COMPUTE);
    }

    /** Variazione di SOL di ogni conto della transazione ({@code accountData[].nativeBalanceChange}), in SOL. */
    private static Map<String, BigDecimal> Variazioni(JSONObject tx) {
        Map<String, BigDecimal> m = new HashMap<>();
        JSONArray dati = tx.optJSONArray("accountData");
        if (dati == null) return m;
        for (int i = 0; i < dati.length(); i++) {
            JSONObject d = dati.getJSONObject(i);
            String conto = d.optString("account", "");
            if (conto.isEmpty()) continue;
            m.merge(conto, d.optBigDecimal("nativeBalanceChange", BigDecimal.ZERO).divide(LAMPORT_PER_SOL), BigDecimal::add);
        }
        return m;
    }

    private static int Codice(byte[] d) {
        return (d[0] & 0xFF) | (d[1] & 0xFF) << 8 | (d[2] & 0xFF) << 16 | (d[3] & 0xFF) << 24;
    }

    private static BigDecimal Lamport(byte[] d, int da) {
        java.math.BigInteger v = java.math.BigInteger.ZERO;
        for (int k = 7; k >= 0; k--) v = v.shiftLeft(8).or(java.math.BigInteger.valueOf(d[da + k] & 0xFF));
        return new BigDecimal(v);
    }

    // ------------------------------------------------------------------------------------------------ scrittura

    /**
     * Scrive nell'archivio le righe delle transazioni importate che hanno operazioni di staking. Da chiamare dopo le altre
     * classificazioni della transazione.
     *
     * @param transazioni transazioni appena importate
     * @param IDScritti ID dell'importazione, a cui si aggiungono quelli delle righe nuove
     * @param mappa archivio
     * @param idDocumento documento di origine delle righe (0 se nessuno)
     * @return le righe scritte
     */
    static int Scrivi(Map<String, TransazioneDefi> transazioni, List<String> IDScritti, Map<String, String[]> mappa, int idDocumento) {
        int scritte = 0;
        for (TransazioneDefi t : transazioni.values()) {
            if (t.Staking == null || t.Staking.isEmpty() || t.HashTransazione == null) continue;
            int k = 0;
            for (Operazione o : t.Staking) {
                for (List<String[]> gruppo : Gruppi(t, o, k++)) {
                    //Una riga alla volta: l'ID univoco della seconda deve tener conto della prima, già in archivio
                    for (String[] st : gruppo) {
                        Principale.Funzione_AggiornaMappaWallets(st);
                        st[0] = MovimentiCrypto.getIDUnivoco(mappa, st[0]);
                        if (idDocumento > 0 && st.length > 41 && DocumentiFonte.IdDaCampo41(st[41]) <= 0) {
                            st[41] = DocumentiFonte.ConOrigine(st[41], String.valueOf(idDocumento));
                        }
                        mappa.put(st[0], st);
                        IDScritti.add(st[0]);
                        scritte++;
                    }
                    //I due giroconti si collegano fra loro con gli ID definitivi, come ogni giroconto
                    if (gruppo.size() == 2) {
                        gruppo.get(0)[20] = gruppo.get(1)[0];
                        gruppo.get(1)[20] = gruppo.get(0)[0];
                    }
                }
                System.out.println("Staking SOL: " + (o.versato().signum() > 0 ? o.versato().stripTrailingZeros().toPlainString() + " SOL versati"
                        : o.capitale().stripTrailingZeros().toPlainString() + " SOL di capitale e " + o.reward().stripTrailingZeros().toPlainString()
                        + " di ricompensa") + " (transazione " + t.HashTransazione.substring(0, Math.min(8, t.HashTransazione.length())) + "...)");
            }
        }
        return scritte;
    }

    /**
     * Le righe di una operazione, a gruppi: il giroconto (uscita ed entrata, in quest'ordine) e, se c'è, la ricompensa.
     *
     * @param indice numero dell'operazione nella transazione, per l'ordine delle righe nell'ID
     * @return gruppi vuoti se le righe non si possono costruire
     */
    static List<List<String[]>> Gruppi(TransazioneDefi t, Operazione o, int indice) {
        List<List<String[]>> gruppi = new ArrayList<>();
        long istante = FunzioniDate.ConvertiDatainLongSecondo(t.DataOra);
        String wallet = t.Wallet + " (" + t.Rete + ")";
        String identificazione = "BC." + t.Rete + "." + t.Wallet + "." + t.HashTransazione;
        boolean versa = o.versato().signum() > 0;
        BigDecimal importo = versa ? o.versato() : o.capitale();
        if (importo.signum() > 0) {
            String da = versa ? "Wallet" : SOTTOWALLET;
            String a = versa ? SOTTOWALLET : "Wallet";
            String[] uscita = MovimentiCrypto.creaMovimento(Sol(importo.negate(), t.Rete), null, wallet, da, istante, null, null,
                    NUMERO_TI + indice, 1, null, NOTA_TI, "A", t.HashTransazione, "TRASFERIMENTO INTERNO", identificazione);
            String[] entrata = MovimentiCrypto.creaMovimento(null, Sol(importo, t.Rete), wallet, a, istante, null, null,
                    NUMERO_TI + indice, 2, null, NOTA_TI, "A", t.HashTransazione, "TRASFERIMENTO INTERNO", identificazione);
            if (uscita == null || entrata == null) return new ArrayList<>();
            gruppi.add(Completa(List.of(uscita, entrata), t, o));
        }
        if (o.reward().signum() > 0) {
            String[] reward = MovimentiCrypto.creaMovimento(null, Sol(o.reward(), t.Rete), wallet, "Wallet", istante, null, null,
                    NUMERO_REWARD + indice, 1, null, NOTA_REWARD, "A", t.HashTransazione, "STAKING REWARD", identificazione);
            if (reward == null) return new ArrayList<>();
            gruppi.add(Completa(List.<String[]>of(reward), t, o));
        }
        return gruppi;
    }

    private static List<String[]> Completa(List<String[]> righe, TransazioneDefi t, Operazione o) {
        List<String[]> r = new ArrayList<>(righe);
        for (String[] riga : r) {
            riga[23] = t.Blocco == null ? "" : t.Blocco;
            Map<String, String> dati = new LinkedHashMap<>(Derivati.Dati(riga));
            dati.put(CHIAVE_CONTO, o.conto());
            Derivati.ImpostaDati(riga, dati);
        }
        return r;
    }

    private static Moneta Sol(BigDecimal qta, String rete) {
        Moneta m = new Moneta();
        m.SetNome("SOL");
        m.Tipo = "Crypto";
        m.Qta = qta.toPlainString();
        m.MonetaAddress = "SOL";
        m.SetNomeEsteso("SOL");
        m.SetRete(rete);
        return m;
    }

    private static String Testo(String s) {
        return s == null ? "" : s.trim();
    }

    private static BigDecimal Numero(String s) {
        try {
            return s == null || s.isBlank() ? BigDecimal.ZERO : new BigDecimal(s.trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }
}
