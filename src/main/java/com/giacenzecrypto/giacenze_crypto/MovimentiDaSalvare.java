package com.giacenzecrypto.giacenze_crypto;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Che cosa cambia salvando (25/12/2026): i movimenti in memoria confrontati con quelli dell'ultimo salvataggio o caricamento, riga per riga.
 *
 * <p>Il segnale {@code TransazioniCrypto_DaSalvare} dice solo che c'è qualcosa da salvare, e si accende anche per un'opzione che rifà i
 * calcoli. Qui si contano i movimenti nuovi, modificati ed eliminati, <b>senza i campi che scrive il motore</b> ({@link #CALCOLATI}): un
 * ricalcolo da solo non dà nessuna differenza.</p>
 *
 * <p>La fotografia si rifà dove i movimenti diventano quelli del file: a fine caricamento e in {@code Importazioni.Scrivi_Movimenti_Crypto}.</p>
 */
final class MovimentiDaSalvare {

    /**
     * I campi che il programma ricalcola da solo: costi, plusvalenza, realizzo, errori del LiFo, risultato dei derivati, durata del trasferimento
     * e segno del prezzo trovato. Il costo di chi entra ({@code [17]}) conta solo per una donazione, dove lo scrive l'utente.
     */
    static final Set<Integer> CALCOLATI = Set.of(16, 17, 19, 31, 32, 33, 35, 38, 46);

    /** @param nuovi e modificati gli ID di adesso, eliminati solo quanti sono: non ci sono più */
    record Differenze(Set<String> nuovi, Set<String> modificati, int eliminati) {

        boolean Nessuna() {
            return nuovi.isEmpty() && modificati.isEmpty() && eliminati == 0;
        }

        int Quante() {
            return nuovi.size() + modificati.size() + eliminati;
        }

        /** Quelli che si possono mostrare. */
        Set<String> DaVedere() {
            Set<String> s = new LinkedHashSet<>(nuovi);
            s.addAll(modificati);
            return s;
        }

        /** {@code 6 movimenti nuovi, 1 modificato e 2 eliminati}, vuoto se non c'è niente. */
        String Testo() {
            java.util.List<String> l = new java.util.ArrayList<>();
            Aggiungi(l, nuovi.size(), "nuovo", "nuovi");
            Aggiungi(l, modificati.size(), "modificato", "modificati");
            Aggiungi(l, eliminati, "eliminato", "eliminati");
            if (l.size() < 2) return String.join("", l);
            return String.join(", ", l.subList(0, l.size() - 1)) + " e " + l.get(l.size() - 1);
        }

        private static void Aggiungi(java.util.List<String> l, int n, String uno, String tanti) {
            if (n > 0) l.add(Principale_SituazioneImport.Numero(n) + (l.isEmpty() ? n == 1 ? " movimento " : " movimenti " : " ") + (n == 1 ? uno : tanti));
        }
    }

    private static Map<String, Long> salvati = new HashMap<>();

    private MovimentiDaSalvare() {
    }

    /** I movimenti di adesso sono quelli del file. */
    static void Fotografa(Collection<String[]> movimenti) {
        Map<String, Long> m = new HashMap<>(movimenti.size() * 2);
        for (String[] v : movimenti) m.put(Chiave(v[0]), Impronta(v));
        salvati = m;
    }

    static Differenze Confronta(Collection<String[]> movimenti) {
        Map<String, Long> prima = salvati;
        Map<String, String> eraPrima = new HashMap<>();
        MovimentiStorico.IdCambiati().forEach((nuovo, vecchio) -> eraPrima.put(Chiave(nuovo), Chiave(vecchio)));
        Set<String> nuovi = new LinkedHashSet<>(), modificati = new LinkedHashSet<>(), ritrovati = new HashSet<>();
        for (String[] v : movimenti) {
            String k = Chiave(v[0]);
            Long impronta = prima.get(k);
            if (impronta != null) {
                ritrovati.add(k);
                if (impronta != Impronta(v)) modificati.add(v[0]);
                continue;
            }
            //una modifica della data cambia l'ID: è lo stesso movimento, anche dopo più modifiche di fila
            String vecchio = eraPrima.get(k);
            for (int i = 0; i < 50 && vecchio != null && !prima.containsKey(vecchio); i++) vecchio = eraPrima.get(vecchio);
            if (vecchio != null && prima.containsKey(vecchio) && ritrovati.add(vecchio)) modificati.add(v[0]);
            else nuovi.add(v[0]);
        }
        return new Differenze(nuovi, modificati, prima.size() - ritrovati.size());
    }

    /**
     * Che cosa cambierebbe tornando ad altri movimenti, per esempio quelli di un backup: nell'ordine quelli che ci sono solo adesso, quelli che ci sono solo là e
     * quelli diversi. Un movimento che ha cambiato data conta come due.
     */
    static int[] Rispetto(Collection<String[]> adesso, Collection<String[]> altri) {
        Map<String, Long> la = new HashMap<>(altri.size() * 2);
        for (String[] v : altri) la.put(Chiave(v[0]), Impronta(v));
        int solo = 0, diversi = 0, trovati = 0;
        for (String[] v : adesso) {
            Long impronta = la.get(Chiave(v[0]));
            if (impronta == null) {
                solo++;
                continue;
            }
            trovati++;
            if (impronta != Impronta(v)) diversi++;
        }
        return new int[] {solo, la.size() - trovati, diversi};
    }

    /**
     * L'ordine dei trasferimenti nello stesso secondo mette una tilde davanti al nome del wallet nell'ID ({@link OrdineTrasferimenti}): non è una
     * modifica dell'utente. Solo quella: altrove la tilde distingue due movimenti veri.
     */
    private static String Chiave(String id) {
        int i = id.indexOf('_');
        return i >= 0 && id.startsWith(OrdineTrasferimenti.MARCATORE, i + 1) ? id.substring(0, i + 1) + id.substring(i + 1 + OrdineTrasferimenti.MARCATORE.length()) : id;
    }

    private static String Chiavi(String campo20) {
        if (campo20.indexOf('~') < 0) return campo20;
        return java.util.Arrays.stream(campo20.split(",", -1)).map(MovimentiDaSalvare::Chiave).collect(java.util.stream.Collectors.joining(","));
    }

    private static long Impronta(String[] v) {
        long h = 1469598103934665603L;
        for (int i = 1; i < v.length; i++) {
            if (CALCOLATI.contains(i) && !(i == 17 && v[18] != null && v[18].startsWith("DDO"))) continue;
            String s = v[i] == null ? "" : i == 20 ? Chiavi(v[i]) : v[i];
            h = (h ^ s.length()) * 1099511628211L;
            for (int k = 0; k < s.length(); k++) h = (h ^ s.charAt(k)) * 1099511628211L;
        }
        return h;
    }
}
