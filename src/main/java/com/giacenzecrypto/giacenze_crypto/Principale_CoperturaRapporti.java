package com.giacenzecrypto.giacenze_crypto;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * Copertura per rapporto (18/12/2026): per ogni rapporto bancario che l'utente ha indicato sugli estratti conto, quali giorni di un
 * anno sono coperti dai periodi degli estratti e quali no. Solo logica, senza Swing: la finestra è {@link GUI_CoperturaRapporti}.
 *
 * <p>L'idea viene da Tax Rebirth (MIT, vedi {@code THIRD-PARTY-LICENSES.md}), riscritta sulle strutture di questo programma:
 * il periodo di un estratto è quello che l'utente ha scritto sul documento ({@code PeriodoDal}/{@code PeriodoAl} di
 * {@link DocumentiFonte.Documento}), mai dedotto dai movimenti, e il rapporto è il testo che l'utente ha indicato.</p>
 *
 * <p><b>Informativa</b>: niente motore, niente {@code Epoca()}, niente archivio delle dichiarazioni. Il periodo atteso è l'anno
 * intero, o fino a oggi per l'anno in corso. Un estratto senza periodo (anche a metà) non copre niente: il programma non sa
 * quali giorni attesti. Una nota non conta mai, e nemmeno un documento di importazione.</p>
 */
public final class Principale_CoperturaRapporti {

    private Principale_CoperturaRapporti() {
    }

    /** Primo anno proposto: prima di questo non ha senso chiedere la copertura. */
    static final int ANNO_MINIMO = 2009;

    /** Un intervallo di giorni, estremi compresi. */
    public record Intervallo(LocalDate dal, LocalDate al) {

        public Intervallo {
            if (dal == null || al == null || dal.isAfter(al)) throw new IllegalArgumentException("Intervallo non valido");
        }

        /** @return i giorni dell'intervallo, estremi compresi */
        public long giorni() {
            return ChronoUnit.DAYS.between(dal, al) + 1;
        }

        @Override
        public String toString() {
            return dal + " / " + al;
        }
    }

    /** Come si presenta un rapporto in un anno. */
    public enum Stato {
        COPERTO("Coperto"),
        CON_LACUNE("Con lacune"),
        NESSUN_ESTRATTO("Nessun estratto nell'anno"),
        SENZA_PERIODO("Estratti senza periodo");

        public final String etichetta;

        Stato(String etichetta) {
            this.etichetta = etichetta;
        }
    }

    /**
     * Il quadro di un rapporto in un anno.
     *
     * @param nome il rapporto come lo ha scritto l'utente la prima volta
     * @param atteso i giorni che si vorrebbero coperti
     * @param estrattiNellAnno gli estratti il cui periodo tocca l'anno
     * @param senzaPeriodo gli estratti del rapporto con il periodo mancante o a metà: non coprono niente
     * @param coperti i tratti coperti dentro il periodo atteso, uniti fra loro
     * @param lacune i tratti scoperti dentro il periodo atteso
     */
    public record Riga(String nome, int anno, Intervallo atteso, int estrattiNellAnno, int senzaPeriodo,
            List<Intervallo> coperti, List<Intervallo> lacune, Stato stato) {

        /** @return i giorni attesi */
        public long giorniAttesi() {
            return atteso.giorni();
        }

        /** @return i giorni coperti */
        public long giorniCoperti() {
            long n = 0;
            for (Intervallo i : coperti) n += i.giorni();
            return n;
        }

        /** @return i giorni scoperti */
        public long giorniScoperti() {
            return giorniAttesi() - giorniCoperti();
        }

        /** @return le lacune in testo, un tratto dopo l'altro, per la tabella */
        public String testoLacune() {
            return TestoLacune(lacune);
        }
    }

    /** @return i tratti scritti uno dopo l'altro, separati da virgola, vuoto se non ce ne sono */
    static String TestoLacune(List<Intervallo> lacune) {
        StringBuilder sb = new StringBuilder();
        for (Intervallo i : lacune) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(i.dal().equals(i.al()) ? i.dal().toString() : i.dal() + " / " + i.al());
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------------------------------------ rapporti

    /** @return la chiave con cui due scritture dello stesso rapporto coincidono: senza distinzione di maiuscole e di spazi doppi */
    public static String Chiave(String rapporto) {
        return DocumentiFonte.NormalizzaRapporto(rapporto).toLowerCase(Locale.ROOT);
    }

    /** @return {@code true} se il documento è un estratto che partecipa alla copertura: un giustificativo con un rapporto */
    static boolean Partecipa(DocumentiFonte.Documento d) {
        return d != null && d.EGiustificativo() && !Funzioni.noData(DocumentiFonte.NormalizzaRapporto(d.Rapporto));
    }

    /**
     * I rapporti indicati sugli estratti, ciascuno con la scrittura del documento più vecchio (a parità di chiave), nell'ordine
     * alfabetico.
     *
     * @return chiave, nome da mostrare
     */
    public static Map<String, String> Rapporti(Collection<DocumentiFonte.Documento> documenti) {
        List<DocumentiFonte.Documento> ordinati = new ArrayList<>();
        for (DocumentiFonte.Documento d : documenti) if (Partecipa(d)) ordinati.add(d);
        ordinati.sort(Comparator.comparingInt(d -> d.Id));
        Map<String, String> nomi = new LinkedHashMap<>();
        for (DocumentiFonte.Documento d : ordinati) {
            nomi.putIfAbsent(Chiave(d.Rapporto), DocumentiFonte.NormalizzaRapporto(d.Rapporto));
        }
        List<Map.Entry<String, String>> voci = new ArrayList<>(nomi.entrySet());
        voci.sort(Map.Entry.comparingByKey());
        Map<String, String> risultato = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : voci) risultato.put(e.getKey(), e.getValue());
        return risultato;
    }

    // ------------------------------------------------------------------------------------------------ periodi

    /** @return il periodo scritto sul documento, {@code null} se manca, è a metà, non è una data o ha le date invertite */
    public static Intervallo Periodo(DocumentiFonte.Documento d) {
        if (d == null || Funzioni.noData(d.PeriodoDal) || Funzioni.noData(d.PeriodoAl)) return null;
        try {
            LocalDate dal = LocalDate.parse(d.PeriodoDal.trim());
            LocalDate al = LocalDate.parse(d.PeriodoAl.trim());
            return dal.isAfter(al) ? null : new Intervallo(dal, al);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * Il periodo atteso di un anno: dal 1° gennaio al 31 dicembre, o fino a oggi per l'anno in corso.
     *
     * @return {@code null} per un anno futuro o precedente a {@link #ANNO_MINIMO}
     */
    public static Intervallo Atteso(int anno, LocalDate oggi) {
        if (anno < ANNO_MINIMO || anno > oggi.getYear()) return null;
        LocalDate fine = LocalDate.of(anno, 12, 31);
        return new Intervallo(LocalDate.of(anno, 1, 1), fine.isAfter(oggi) ? oggi : fine);
    }

    /** @return gli intervalli ordinati e uniti: quelli che si sovrappongono o si toccano (il giorno dopo) diventano uno solo */
    static List<Intervallo> Unisci(List<Intervallo> intervalli) {
        List<Intervallo> ordinati = new ArrayList<>(intervalli);
        ordinati.sort(Comparator.comparing(Intervallo::dal).thenComparing(Intervallo::al));
        List<Intervallo> uniti = new ArrayList<>();
        for (Intervallo i : ordinati) {
            if (uniti.isEmpty()) {
                uniti.add(i);
                continue;
            }
            Intervallo ultimo = uniti.get(uniti.size() - 1);
            if (!i.dal().isAfter(ultimo.al().plusDays(1))) {
                if (i.al().isAfter(ultimo.al())) uniti.set(uniti.size() - 1, new Intervallo(ultimo.dal(), i.al()));
            } else {
                uniti.add(i);
            }
        }
        return uniti;
    }

    /** @return i tratti di {@code atteso} che {@code coperti} (già uniti e dentro {@code atteso}) non toccano */
    static List<Intervallo> Lacune(Intervallo atteso, List<Intervallo> coperti) {
        List<Intervallo> lacune = new ArrayList<>();
        LocalDate prossimo = atteso.dal();
        for (Intervallo c : coperti) {
            if (c.dal().isAfter(prossimo)) lacune.add(new Intervallo(prossimo, c.dal().minusDays(1)));
            prossimo = c.al().plusDays(1);
        }
        if (!prossimo.isAfter(atteso.al())) lacune.add(new Intervallo(prossimo, atteso.al()));
        return lacune;
    }

    /** @return la parte di {@code i} che sta dentro {@code atteso}, {@code null} se non si toccano */
    private static Intervallo Taglia(Intervallo i, Intervallo atteso) {
        LocalDate dal = i.dal().isBefore(atteso.dal()) ? atteso.dal() : i.dal();
        LocalDate al = i.al().isAfter(atteso.al()) ? atteso.al() : i.al();
        return dal.isAfter(al) ? null : new Intervallo(dal, al);
    }

    // ------------------------------------------------------------------------------------------------ calcolo

    /**
     * La copertura di ogni rapporto in un anno.
     *
     * @param documenti i documenti del registro (quelli che non sono estratti con un rapporto si ignorano)
     * @return una riga per rapporto, in ordine alfabetico; vuoto se l'anno non si può valutare o non ci sono rapporti
     */
    public static List<Riga> Calcola(int anno, Collection<DocumentiFonte.Documento> documenti, LocalDate oggi) {
        Intervallo atteso = Atteso(anno, oggi);
        List<Riga> righe = new ArrayList<>();
        if (atteso == null) return righe;
        Map<String, String> rapporti = Rapporti(documenti);
        for (Map.Entry<String, String> r : rapporti.entrySet()) {
            List<Intervallo> dentro = new ArrayList<>();
            int nellAnno = 0, senzaPeriodo = 0;
            for (DocumentiFonte.Documento d : documenti) {
                if (!Partecipa(d) || !Chiave(d.Rapporto).equals(r.getKey())) continue;
                Intervallo p = Periodo(d);
                if (p == null) {
                    senzaPeriodo++;
                    continue;
                }
                Intervallo t = Taglia(p, atteso);
                if (t != null) {
                    nellAnno++;
                    dentro.add(t);
                }
            }
            List<Intervallo> coperti = Unisci(dentro);
            List<Intervallo> lacune = Lacune(atteso, coperti);
            Stato stato = nellAnno == 0 ? (senzaPeriodo > 0 ? Stato.SENZA_PERIODO : Stato.NESSUN_ESTRATTO)
                    : lacune.isEmpty() ? Stato.COPERTO : Stato.CON_LACUNE;
            righe.add(new Riga(r.getValue(), anno, atteso, nellAnno, senzaPeriodo, List.copyOf(coperti), List.copyOf(lacune), stato));
        }
        return righe;
    }

    /**
     * Gli anni da proporre, dal più recente: l'anno in corso e quelli toccati dal periodo di un estratto con rapporto.
     *
     * @param altri anni in più (per esempio quelli degli acquisti da giustificare), ignorati se non valutabili
     */
    public static List<Integer> Anni(Collection<DocumentiFonte.Documento> documenti, LocalDate oggi, Collection<Integer> altri) {
        TreeSet<Integer> anni = new TreeSet<>(Comparator.reverseOrder());
        anni.add(oggi.getYear());
        for (DocumentiFonte.Documento d : documenti) {
            if (!Partecipa(d)) continue;
            Intervallo p = Periodo(d);
            if (p == null) continue;
            for (int a = Math.max(p.dal().getYear(), ANNO_MINIMO); a <= Math.min(p.al().getYear(), oggi.getYear()); a++) anni.add(a);
        }
        if (altri != null) {
            for (Integer a : altri) if (a != null && a >= ANNO_MINIMO && a <= oggi.getYear()) anni.add(a);
        }
        return new ArrayList<>(anni);
    }

    /** @return i giustificativi dell'archivio: gli estratti che l'utente può assegnare a un rapporto, con o senza */
    public static List<DocumentiFonte.Documento> Estratti(Collection<DocumentiFonte.Documento> documenti) {
        List<DocumentiFonte.Documento> r = new ArrayList<>();
        for (DocumentiFonte.Documento d : documenti) if (d.EGiustificativo()) r.add(d);
        r.sort(Comparator.comparing((DocumentiFonte.Documento d) -> Chiave(d.Rapporto))
                .thenComparing(d -> d.PeriodoDal).thenComparingInt(d -> d.Id));
        return r;
    }
}
