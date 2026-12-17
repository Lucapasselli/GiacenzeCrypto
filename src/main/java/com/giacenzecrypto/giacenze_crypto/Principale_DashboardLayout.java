package com.giacenzecrypto.giacenze_crypto;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cosa mostra la Dashboard e in che ordine: i riquadri informativi dell'anno scelto e, sotto, la tabella e i grafici. Solo
 * presentazione: nessun calcolo legge questa scelta.
 *
 * <p>Ogni elemento ha un identificativo fisso ({@link Riquadro}, {@link Grafico}), mai il titolo, che cambia con l'anno. Si salva in
 * {@code personale.mv.db} una stringa per gruppo, gli identificativi nell'ordine scelto separati da virgola, con un {@code -} davanti a
 * quelli nascosti. La lettura è tollerante: stringa vuota = predefinito, identificativi sconosciuti o ripetuti ignorati, e un elemento
 * che una versione successiva aggiunge (assente dalla stringa salvata) compare visibile al suo posto predefinito, cioè dopo
 * l'elemento che lo precede nell'ordine predefinito.</p>
 */
final class Principale_DashboardLayout {

    static final String OPZIONE_RIQUADRI = "Dashboard_Riquadri";
    static final String OPZIONE_GRAFICI = "Dashboard_Grafici";

    /** I riquadri informativi dell'anno scelto, nell'ordine predefinito. */
    enum Riquadro {
        COSTI("Costi di carico"),
        CORRISPETTIVI("Corrispettivi"),
        NETTO("Plusvalenza netta cripto"),
        DERIVATI("Redditi da derivati"),
        PLUSVALENZE("Plusvalenze"),
        MINUSVALENZE("Minusvalenze"),
        VALORE_INIZIO("Valore a inizio anno"),
        VALORE_FINE("Valore a fine anno"),
        INVESTITO("Capitale investito"),
        CASHOUT("Cashout e spese"),
        RISCHIO("Capitale a rischio"),
        MOVIMENTI("Movimenti"),
        WALLET("Wallet"),
        DOCUMENTI("Documenti"),
        DICHIARAZIONI("Dichiarazioni archiviate"),
        ERRORI("Errori del registro"),
        ANNI("Anni nel registro");

        final String nome;

        Riquadro(String nome) {
            this.nome = nome;
        }
    }

    /**
     * La tabella e i grafici sotto i riquadri, nell'ordine predefinito. Vanno a coppie su ogni riga (vedi {@link #Righe}): la tabella
     * prende la parte larga della sua riga, due grafici si dividono la riga a metà.
     */
    enum Grafico {
        TABELLA_ANNI("Tabella di tutti gli anni"),
        BARRE_ANNI("Grafico delle plusvalenze e minusvalenze per anno"),
        CAPITALE_MESI("Grafico del capitale nel tempo"),
        PLUSVALENZA_MESI("Grafico della plusvalenza mese per mese"),
        TORTA_POSSEDIMENTI("Grafico a torta dei possedimenti a fine periodo"),
        TORTA_GRUPPI("Grafico a torta dei possedimenti per gruppo wallet");

        final String nome;

        Grafico(String nome) {
            this.nome = nome;
        }
    }

    /** Un elemento e se si vede. */
    record Voce<E extends Enum<E>>(E elemento, boolean visibile) {
    }

    private Principale_DashboardLayout() {
    }

    /** L'ordine predefinito: tutti visibili, nell'ordine dell'enum. */
    static <E extends Enum<E>> List<Voce<E>> Predefinito(Class<E> tipo) {
        List<Voce<E>> l = new ArrayList<>();
        for (E e : tipo.getEnumConstants()) l.add(new Voce<>(e, true));
        return l;
    }

    /** Legge la stringa salvata (vedi la classe). Ogni elemento dell'enum compare esattamente una volta. */
    static <E extends Enum<E>> List<Voce<E>> Leggi(String salvato, Class<E> tipo) {
        Map<E, Boolean> letti = new LinkedHashMap<>();
        if (salvato != null) {
            for (String pezzo : salvato.split(",")) {
                String s = pezzo.trim();
                boolean nascosto = s.startsWith("-");
                if (nascosto) s = s.substring(1).trim();
                E e = Cerca(tipo, s);
                if (e != null && !letti.containsKey(e)) letti.put(e, !nascosto);
            }
        }
        if (letti.isEmpty()) return Predefinito(tipo);
        List<Voce<E>> l = new ArrayList<>();
        letti.forEach((e, v) -> l.add(new Voce<>(e, v)));
        //Gli elementi mancanti (aggiunti da una versione successiva) dopo il loro predecessore nell'ordine predefinito
        E[] tutti = tipo.getEnumConstants();
        for (int i = 0; i < tutti.length; i++) {
            if (letti.containsKey(tutti[i])) continue;
            int dove = 0;
            for (int j = i - 1; j >= 0; j--) {
                int k = Indice(l, tutti[j]);
                if (k >= 0) {
                    dove = k + 1;
                    break;
                }
            }
            l.add(dove, new Voce<>(tutti[i], true));
        }
        return l;
    }

    /** La stringa da salvare. */
    static <E extends Enum<E>> String Scrivi(List<Voce<E>> voci) {
        StringBuilder sb = new StringBuilder();
        for (Voce<E> v : voci) {
            if (sb.length() > 0) sb.append(',');
            if (!v.visibile()) sb.append('-');
            sb.append(v.elemento().name());
        }
        return sb.toString();
    }

    /** Solo gli elementi visibili, nell'ordine scelto. */
    static <E extends Enum<E>> List<E> Visibili(List<Voce<E>> voci) {
        List<E> l = new ArrayList<>();
        for (Voce<E> v : voci) if (v.visibile()) l.add(v.elemento());
        return l;
    }

    /**
     * Le righe della parte bassa: gli elementi visibili in ordine, due per riga. L'ultimo, se dispari, occupa la riga da solo: un
     * elemento nascosto non lascia buchi. Con l'ordine predefinito la disposizione è quella di sempre (tabella e grafico per anno, poi i
     * due grafici mese per mese).
     */
    static List<List<Grafico>> Righe(List<Grafico> visibili) {
        List<List<Grafico>> righe = new ArrayList<>();
        for (int i = 0; i < visibili.size(); i += 2) righe.add(List.copyOf(visibili.subList(i, Math.min(i + 2, visibili.size()))));
        return righe;
    }

    static List<Voce<Riquadro>> LeggiRiquadri() {
        return Leggi(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_RIQUADRI), Riquadro.class);
    }

    static List<Voce<Grafico>> LeggiGrafici() {
        return Leggi(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_GRAFICI), Grafico.class);
    }

    static void Salva(List<Voce<Riquadro>> riquadri, List<Voce<Grafico>> grafici) {
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_RIQUADRI, Scrivi(riquadri));
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_GRAFICI, Scrivi(grafici));
    }

    /** Mappa elemento → visibile, per chi deve solo sapere se un elemento si vede. */
    static <E extends Enum<E>> Map<E, Boolean> Mappa(List<Voce<E>> voci, Class<E> tipo) {
        Map<E, Boolean> m = new EnumMap<>(tipo);
        for (Voce<E> v : voci) m.put(v.elemento(), v.visibile());
        return m;
    }

    private static <E extends Enum<E>> E Cerca(Class<E> tipo, String nome) {
        for (E e : tipo.getEnumConstants()) if (e.name().equals(nome)) return e;
        return null;
    }

    private static <E extends Enum<E>> int Indice(List<Voce<E>> l, E e) {
        for (int i = 0; i < l.size(); i++) if (l.get(i).elemento() == e) return i;
        return -1;
    }
}
