package com.giacenzecrypto.giacenze_crypto;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** Che cosa mostra la pagina <i>Esportazioni</i> di Opzioni (27/12/2026): i movimenti da mandare a Tatax ({@link EsportaTatax}) e le modifiche fatte a mano. Senza Swing. */
final class Principale_EsportazioniVista {

    private Principale_EsportazioniVista() {
    }

    // ------------------------------------------------------------------------------------------------ che cosa esportare

    /** Una voce della tendina dei wallet: tutti, un gruppo o un wallet. */
    record Dove(String nome, String wallet, String gruppo) {
        static final Dove TUTTI = new Dove("Tutti i wallet", null, null);

        @Override
        public String toString() {
            return nome;
        }
    }

    /** Tutti, poi i gruppi con più di un wallet, poi i wallet. */
    static List<Dove> Tendina(Collection<String[]> movimenti) {
        List<Dove> l = new ArrayList<>(List.of(Dove.TUTTI)), singoli = new ArrayList<>();
        for (Principale_GruppiVista.Gruppo g : Principale_GruppiVista.Leggi(movimenti)) {
            if (g.wallet().size() > 1) l.add(new Dove("Gruppo " + g.nome(), null, g.id()));
            for (Principale_GruppiVista.Wallet w : g.wallet()) if (w.movimenti() > 0) singoli.add(new Dove(w.Corto() + (w.Rete().isEmpty() ? "" : " (" + w.Rete() + ")"), w.nome(), null));
        }
        singoli.sort(Comparator.comparing(Dove::nome, String.CASE_INSENSITIVE_ORDER));
        l.addAll(singoli);
        return l;
    }

    /** Dal più recente. */
    static List<String> Anni(Collection<String[]> movimenti) {
        TreeSet<String> a = new TreeSet<>(Comparator.reverseOrder());
        for (String[] v : movimenti) if (v[1] != null && v[1].length() > 4) a.add(v[1].substring(0, 4));
        return new ArrayList<>(a);
    }

    /** @param anno {@code null} per tutti */
    static List<String[]> Scelti(Collection<String[]> movimenti, Dove dove, String anno) {
        Map<String, String> gruppi = new HashMap<>();
        List<String[]> l = new ArrayList<>();
        for (String[] v : movimenti) {
            if (anno != null && !v[1].startsWith(anno)) continue;
            String w = v[3].trim();
            if (dove.wallet() != null && !dove.wallet().equalsIgnoreCase(w)) continue;
            if (dove.gruppo() != null && !dove.gruppo().equals(gruppi.computeIfAbsent(v[3], k -> DatabaseH2.Pers_GruppoWallet_Leggi(k, true)))) continue;
            l.add(v);
        }
        return l;
    }

    /** Il nome proposto per il file. */
    static String NomeFile(Dove dove, String anno) {
        String w = dove == Dove.TUTTI ? "" : "_" + dove.nome().replaceAll("[^\\p{L}\\p{N}]+", "_").replaceAll("^_+|_+$", "");
        return "tatax" + w + (anno == null ? "" : "_" + anno) + ".csv";
    }

    // ------------------------------------------------------------------------------------------------ le modifiche fatte a mano

    enum Filtro {
        TUTTE("Tutte"), PREZZO("Prezzo"), QUANTITA("Quantità"), ORARIO("Orario"), NOTE("Note"), ALTRO("Altro");

        final String nome;

        Filtro(String nome) {
            this.nome = nome;
        }

        boolean Passa(Modifica m) {
            if (this == TUTTE) return true;
            String c = m.che().toLowerCase(java.util.Locale.ITALY);
            if (this != ALTRO) return c.contains(nome.toLowerCase(java.util.Locale.ITALY)) || this == ORARIO && c.contains("data");
            for (Filtro f : List.of(PREZZO, QUANTITA, ORARIO, NOTE)) if (f.Passa(m)) return false;
            return true;
        }
    }

    /**
     * Una modifica dello storico.
     *
     * @param id     l'ID del movimento di adesso, vuoto se non c'è più
     * @param giorno la data del movimento
     * @param quando quando è stata fatta, millisecondi
     */
    record Modifica(String id, String giorno, String wallet, String moneta, String che, String prima, String dopo, long quando) {
    }

    /** Dalla più recente. {@code versioni} è {@link MovimentiStorico#TutteLeVersioni()}. */
    static List<Modifica> Modifiche(Collection<String[]> movimenti, Map<String, List<String[]>> versioni) {
        Map<String, String[]> vivi = new HashMap<>();
        for (String[] v : movimenti) {
            String l = v.length > MovimentiStorico.CAMPO_LIGNAGGIO ? v[MovimentiStorico.CAMPO_LIGNAGGIO] : null;
            if (l != null && !l.isBlank() && versioni.containsKey(l)) vivi.putIfAbsent(l, v);
        }
        List<Modifica> l = new ArrayList<>();
        versioni.forEach((lignaggio, righe) -> {
            String[] vivo = vivi.get(lignaggio);
            for (Principale_VersioniVista.Passaggio p : Principale_VersioniVista.Leggi(righe, vivo)) {
                String[] v = vivo != null ? vivo : p.prima().get(0);
                List<Principale_VersioniVista.Diverso> d = p.Cambiati();
                l.add(new Modifica(vivo == null ? "" : vivo[0], v[1], v[3], Moneta(v), p.Titolo(), Insieme(d.stream().map(Principale_VersioniVista.Diverso::prima).toList()),
                        vivo == null && p.dopo() == null ? "Non c'è più" : Insieme(d.stream().map(Principale_VersioniVista.Diverso::dopo).toList()), p.quando()));
            }
        });
        l.sort(Comparator.comparingLong(Modifica::quando).reversed());
        return l;
    }

    private static String Moneta(String[] v) {
        String m = v[11] == null || v[11].isBlank() ? v[8] : v[11];
        return m == null ? "" : m.split("\\(0x")[0].trim();
    }

    private static String Insieme(List<String> l) {
        return l.isEmpty() ? "" : l.stream().map(x -> x.isBlank() ? "-" : x).collect(Collectors.joining(", "));
    }

    static long Movimenti(List<Modifica> l) {
        return l.stream().map(m -> m.id().isEmpty() ? m.giorno() + m.wallet() + m.moneta() : m.id()).distinct().count();
    }
}
