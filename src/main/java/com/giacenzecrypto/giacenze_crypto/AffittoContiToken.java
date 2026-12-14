package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Il SOL che un conto token di un wallet Solana trattiene (l'«affitto», e il SOL incartato dei wSOL) e che l'importazione lascia fuori
 * dalle gambe SOL ({@link Trans_Solana#VariazioneSolContiTokenPropri}, bug M13): all'apertura non esce dal SOL del programma, alla
 * chiusura non vi rientra. Il saldo del programma resta quindi più alto di {@code getBalance} per l'affitto dei conti aperti dal
 * wallet ({@link GiacenzeSolana}).
 * <p>
 * <b>Il caso che M13 non vedeva</b>: un conto che rende lamport senza chiudersi (l'istruzione {@code withdrawExcessLamports} del
 * programma token, tag 38, usata dai conti Token-2022 quando l'affitto minimo scende). Il SOL rientrava come deposito, e quello
 * lasciato fuori all'apertura restava fuori: contato due volte. Non si può togliere dal deposito qualunque rimborso, perché non tutti
 * i conti sono stati aperti con l'affitto lasciato fuori (alcuni, aperti da altre istruzioni, l'hanno avuto come uscita).
 * <p>
 * <b>Un libro per conto</b>, come per lo staking ({@link StakingSolana}): ogni apertura registra quanto è stato lasciato fuori, ogni
 * rimborso ne toglie al massimo altrettanto. Si scrive nel campo {@code [47]} della prima riga della transazione
 * ({@code affittiConti=<conto>:<SOL>,...}, positivo all'apertura e negativo al rimborso) e si ricostruisce dall'archivio. Un
 * singolo libro per wallet toglierebbe dal deposito più del dovuto quando un conto rende solo una parte.
 * <p>
 * <b>Solo dalle importazioni da adesso in poi.</b> Un conto non nel libro (aperto prima) si comporta come sempre: la chiusura
 * toglie tutto il rimborso dal deposito, e l'eccesso resta un deposito. Logica senza Swing.
 */
final class AffittoContiToken {

    private AffittoContiToken() {}

    /** Chiave del campo {@code [47]} con i conti e quanto affitto è stato lasciato fuori (positivo) o reso (negativo). */
    static final String CHIAVE = "affittiConti";

    /**
     * Esito di una transazione.
     *
     * @param escluso SOL da non contare nella gamba SOL: come la somma delle variazioni dei conti, positivo se il wallet ha versato
     *        affitto, negativo se gli viene restituito
     * @param segnati per conto, quanto va nel libro ({@link #CHIAVE}); vuoto se il libro non cambia
     */
    record Esito(BigDecimal escluso, Map<String, BigDecimal> segnati) {}

    /**
     * Quanto affitto lasciato fuori ogni conto ha ancora, ricostruito dall'archivio.
     *
     * @param archivio movimenti già in archivio
     * @param indirizzo indirizzo del wallet (gli indirizzi Solana distinguono maiuscole e minuscole)
     * @return conto → SOL (solo positivi)
     */
    static Map<String, BigDecimal> Libro(Collection<String[]> archivio, String indirizzo) {
        return Libro(archivio, indirizzo, CHIAVE);
    }

    /** Come {@link #Libro(Collection, String)} per un'altra chiave del campo {@code [47]} (il deposito delle posizioni, {@link CauzionePosizioni}). */
    static Map<String, BigDecimal> Libro(Collection<String[]> archivio, String indirizzo, String chiave) {
        Map<String, BigDecimal> libro = new HashMap<>();
        if (indirizzo == null) return libro;
        for (String[] v : archivio) {
            if (v.length <= 47 || v[3] == null || !v[3].split("\\(")[0].trim().equals(indirizzo.trim())) continue;
            String dati = Derivati.Dati(v).get(chiave);
            if (dati == null || dati.isBlank()) continue;
            for (Map.Entry<String, BigDecimal> e : Leggi(dati).entrySet()) libro.merge(e.getKey(), e.getValue(), BigDecimal::add);
        }
        libro.values().removeIf(q -> q.signum() <= 0);
        return libro;
    }

    /**
     * Applica le variazioni dei conti di una transazione al libro e dice quanto lasciare fuori dalla gamba SOL.
     *
     * @param variazioni conto → variazione di SOL del conto nella transazione (positiva se il wallet ha versato)
     * @param soloSeNelLibro conti riconosciuti solo da un'istruzione che rende lamport senza chiudere il conto: contano solo se il libro
     *        li ha, altrimenti il rimborso resta un deposito
     * @param libro aggiornato
     */
    static Esito Applica(Map<String, BigDecimal> variazioni, Set<String> soloSeNelLibro, Map<String, BigDecimal> libro) {
        BigDecimal escluso = BigDecimal.ZERO;
        Map<String, BigDecimal> segnati = new LinkedHashMap<>();
        for (Map.Entry<String, BigDecimal> e : variazioni.entrySet()) {
            String conto = e.getKey();
            BigDecimal d = e.getValue();
            BigDecimal nelLibro = libro.getOrDefault(conto, BigDecimal.ZERO);
            if (d.signum() > 0) {
                if (soloSeNelLibro.contains(conto)) continue;
                escluso = escluso.add(d);
                segnati.put(conto, d);
                libro.put(conto, nelLibro.add(d));
            } else if (d.signum() < 0) {
                BigDecimal reso = d.negate();
                if (nelLibro.signum() > 0) {
                    BigDecimal tolto = reso.min(nelLibro);
                    escluso = escluso.subtract(tolto);
                    segnati.put(conto, tolto.negate());
                    libro.put(conto, nelLibro.subtract(tolto));
                } else if (!soloSeNelLibro.contains(conto)) {
                    //Conto aperto prima: la chiusura toglie tutto il rimborso, come ha sempre fatto l'importazione
                    escluso = escluso.subtract(reso);
                }
            }
        }
        libro.values().removeIf(q -> q.signum() <= 0);
        return new Esito(escluso, segnati);
    }

    /** Il testo del campo dati: {@code conto:SOL,conto:SOL}. */
    static String Scrivi(Map<String, BigDecimal> segnati) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, BigDecimal> e : segnati.entrySet()) {
            if (sb.length() > 0) sb.append(',');
            sb.append(e.getKey()).append(':').append(e.getValue().stripTrailingZeros().toPlainString());
        }
        return sb.toString();
    }

    /** Il contrario di {@link #Scrivi}: un elemento non valido si salta. */
    static Map<String, BigDecimal> Leggi(String testo) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        if (testo == null || testo.isBlank()) return m;
        for (String coppia : testo.split(",")) {
            int due = coppia.indexOf(':');
            if (due <= 0) continue;
            try {
                m.merge(coppia.substring(0, due).trim(), new BigDecimal(coppia.substring(due + 1).trim()), BigDecimal::add);
            } catch (NumberFormatException ex) {
                //saltato
            }
        }
        return m;
    }

    /**
     * Scrive nel campo {@code [47]} della prima riga di una transazione quello che il libro ha ricevuto. Una sola riga basta: il libro
     * somma tutte quelle del wallet.
     *
     * @param righe righe della transazione, nell'ordine in cui si scrivono
     * @param segnati per conto, quanto va nel libro
     * @return vero se si è scritto
     */
    static boolean Segna(List<String[]> righe, Map<String, BigDecimal> segnati) {
        return Segna(righe, segnati, CHIAVE);
    }

    /** Come {@link #Segna(List, Map)} per un'altra chiave del campo {@code [47]}. */
    static boolean Segna(List<String[]> righe, Map<String, BigDecimal> segnati, String chiave) {
        if (segnati == null || segnati.isEmpty() || righe.isEmpty()) return false;
        String[] riga = righe.get(0);
        if (riga.length <= 47) return false;
        Map<String, String> dati = new LinkedHashMap<>(Derivati.Dati(riga));
        dati.put(chiave, Scrivi(segnati));
        Derivati.ImpostaDati(riga, dati);
        return true;
    }
}
