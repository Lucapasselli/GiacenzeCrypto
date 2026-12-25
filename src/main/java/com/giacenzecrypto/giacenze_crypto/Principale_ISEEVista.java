package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_ArchivioVista.Maiuscola;

import com.giacenzecrypto.giacenze_crypto.Calcoli_ISEE.Rapporto;
import com.giacenzecrypto.giacenze_crypto.Calcoli_ISEE.TipoAvviso;
import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Dichiarazione;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Testi, stati e righe della scheda <i>ISEE</i> ({@link GUI_ISEE_Pannello}), senza Swing. I valori li calcola {@link Calcoli_ISEE} e qui non
 * se ne cambia nessuno: si decide solo che cosa manca a un rapporto, guardando il {@linkplain TipoAvviso tipo} dei suoi avvisi e mai il testo.
 */
final class Principale_ISEEVista {

    private Principale_ISEEVista() {
    }

    // ------------------------------------------------------------------------------------------------ che cosa manca

    /** Con che cosa si sistema quello che manca. */
    enum Azione {
        /** Un prezzo al 31/12. */
        PREZZO,
        /** I dati del rapporto scritti dall'utente. */
        DATI,
        /** I giorni senza prezzo della giacenza media. */
        PREZZI_MEDIA,
        /** Non si sistema da questa scheda. */
        NESSUNA
    }

    /** Una cosa che manca a un rapporto: che cosa, l'effetto, e come si sistema. */
    record Manca(String titolo, String testo, Azione azione) {
    }

    /**
     * Un wallet senza intermediario: il gruppo non ha un periodo FIAT, non contiene un exchange noto e nessuno ha scritto un codice operatore.
     * Il codice {@code END} e il nome del gruppo sono allora quelli del prospetto, non dati che mancano.
     *
     * @param conExchange dice se un gruppo contiene un exchange noto ({@link #GruppiConExchange})
     */
    static boolean Autocustodia(Rapporto r, Predicate<String> conExchange) {
        return r.senzaPeriodo && !r.diCarta() && Calcoli_ISEE.OPERATORE_END.equals(r.operatore) && !conExchange.test(r.gruppo);
    }

    /** I gruppi wallet con un exchange noto: quelli preconfigurati e quelli in cui l'utente ne ha spostato uno. */
    static Predicate<String> GruppiConExchange(Collection<String[]> movimenti) {
        Set<String> visti = new HashSet<>(), gruppi = new HashSet<>();
        for (String[] v : movimenti) {
            if (visti.add(v[3]) && !Principale_GruppiWalletRW.exchangeIdDaSorgente(v[3]).isEmpty()) gruppi.add(Calcoli_ISEE.gruppoWalletDi(v));
        }
        return g -> gruppi.contains(g) || Principale_GruppiWalletRW.gruppoEPredefinito(g);
    }

    /** Che cosa manca a un rapporto, prima quello che ne cambia il valore. Vuoto se è a posto. */
    static List<Manca> DaFare(Rapporto r, Predicate<String> conExchange) {
        List<Manca> l = new ArrayList<>();
        if (r.valoreIncompleto) {
            List<String> monete = SenzaPrezzo(r);
            l.add(new Manca(monete.size() == 1 ? monete.get(0) + " non ha un prezzo al 31/12" : monete.size() + " monete non hanno un prezzo al 31/12",
                    (monete.size() > 1 ? Elenco(monete, 6) + ".\n" : "") + "Il valore del rapporto è incompleto.", Azione.PREZZO));
        }
        Aggiungi(l, r, TipoAvviso.MOVIMENTO, "Manca un movimento", Azione.NESSUNA);
        Aggiungi(l, r, TipoAvviso.VALUTA, "Valuta senza cambio", Azione.NESSUNA);
        Aggiungi(l, r, TipoAvviso.SALDO_CARTA, "Saldo della carta da controllare", Azione.DATI);
        Aggiungi(l, r, TipoAvviso.CHIUSURA, r.diCarta() ? "La carta è chiusa ma ha un saldo" : "Il rapporto è chiuso ma ha un saldo", Azione.DATI);
        if (!Autocustodia(r, conExchange)) {
            if (!r.avvisi(TipoAvviso.OPERATORE).isEmpty()) {
                l.add(new Manca("Manca il codice dell'operatore", "Nel prospetto compare END, cioè non disponibile.", Azione.DATI));
            }
            if (!r.avvisi(TipoAvviso.CODICE_LUNGO).isEmpty()) {
                l.add(new Manca("Codice dell'operatore troppo lungo", "Dopo la E ha più di " + Calcoli_ISEE.MAX_CODICE_ESTERO + " caratteri.", Azione.DATI));
            }
            if (!r.avvisi(TipoAvviso.IDENTIFICATIVO).isEmpty()) {
                l.add(new Manca("Manca l'identificativo del rapporto", r.diCarta() ? "Nel prospetto compare il nome della carta." : "Nel prospetto compare il nome del gruppo.", Azione.DATI));
            }
        }
        if (r.mediaIncompleta) {
            l.add(new Manca(r.giorniSenzaPrezzo + (r.giorniSenzaPrezzo == 1 ? " giorno senza prezzo" : " giorni senza prezzo"),
                    "La giacenza media li lascia fuori ed è incompleta.", Azione.PREZZI_MEDIA));
        }
        return l;
    }

    private static void Aggiungi(List<Manca> l, Rapporto r, TipoAvviso t, String titolo, Azione azione) {
        List<String> testi = r.avvisi(t).stream().map(x -> Maiuscola(x) + ".").toList();
        if (!testi.isEmpty()) l.add(new Manca(titolo, String.join("\n", testi), azione));
    }

    /** I nomi delle monete in giacenza senza un prezzo al 31/12. */
    static List<String> SenzaPrezzo(Rapporto r) {
        return r.posizioni.stream().filter(p -> p.valoreFine == null && !p.negativa()).map(p -> p.moneta).toList();
    }

    private static String Elenco(List<String> nomi, int massimo) {
        return nomi.size() <= massimo ? String.join(", ", nomi) : String.join(", ", nomi.subList(0, massimo)) + " e altre " + (nomi.size() - massimo);
    }

    static StatoAnno Stato(Rapporto r, Predicate<String> conExchange) {
        List<Manca> da = DaFare(r, conExchange);
        String inPiu = String.join("\n", da.stream().map(Manca::titolo).toList());
        return r.valoreIncompleto ? new StatoAnno("Incompleto", SezioniUI.Colore.ARANCIO, inPiu)
                : da.isEmpty() ? new StatoAnno("A posto", SezioniUI.Colore.VERDE, "") : new StatoAnno("Da completare", SezioniUI.Colore.ARANCIO, inPiu);
    }

    // ------------------------------------------------------------------------------------------------ righe

    static String Tipo(Rapporto r) {
        return r.contoCorrente() ? "01 Conto corrente" : "99 Altri strumenti";
    }

    /** L'identificativo nell'elenco: quello scritto, il nome del wallet in autocustodia, vuoto se manca. */
    static String Identificativo(Rapporto r, Predicate<String> conExchange) {
        return !r.identificativoScritto.isEmpty() ? r.identificativoScritto : Autocustodia(r, conExchange) ? r.identificativo : "";
    }

    private static String Iso(LocalDate d) {
        return d == null ? "" : d.toString();
    }

    /** Una riga dell'elenco dei rapporti. Le date restano ISO e gli importi numeri: il formato è solo disegno. */
    static Object[] Riga(Rapporto r, Predicate<String> conExchange) {
        return new Object[] {Calcoli_ISEE.nome(r), Tipo(r), Identificativo(r, conExchange), r.operatore, Iso(r.dataInizio), Iso(r.dataFine),
            Calcoli_ISEE.euro(r.valore), r.giacenzaMedia == null ? null : Calcoli_ISEE.euro(r.giacenzaMedia), Stato(r, conExchange).testo(), r.chiave};
    }

    static final String SENZA_PREZZO = "Senza prezzo", MANCA_MOVIMENTO = "Manca un movimento";

    /** Le monete di un rapporto al 31/12, poi la liquidità se sta qui. Il valore {@code null} è un prezzo che manca. */
    static List<Object[]> Monete(Rapporto r) {
        List<Object[]> l = new ArrayList<>();
        if (r.contoCorrente()) {
            if (r.copreFineAnno) l.add(new Object[] {"Saldo del conto in valuta", "", r.valore, ""});
            return l;
        }
        if (r.diCarta()) {
            l.add(new Object[] {"Saldo della carta", "", r.valore, ""});
            return l;
        }
        for (Calcoli_ISEE.Posizione p : r.posizioni) {
            l.add(new Object[] {p.moneta, p.qtaFine.stripTrailingZeros().toPlainString(), p.valoreFine, p.negativa() ? MANCA_MOVIMENTO : p.valoreFine == null ? SENZA_PREZZO : ""});
        }
        if (r.conLiquidita && r.liquidita.signum() != 0) l.add(new Object[] {"Liquidità in valuta", "", r.liquidita, ""});
        return l;
    }

    /** Che cosa c'è nella tabella sotto l'elenco. */
    static String NotaMonete(Rapporto r) {
        String al = "al 31/12/" + r.a.getYear();
        if (!r.copreFineAnno) return "chiuso il " + Principale_ISEE.data(r.a) + ", il valore sta sul rapporto successivo";
        if (r.contoCorrente()) return "il saldo del conto " + al;
        if (r.diCarta()) return "il saldo " + al + (r.valoreManuale != null ? ", scritto a mano" : ", dalle righe della carta");
        return "le monete " + al + ", in tutto " + Principale_ISEE.euro2(r.valore) + " €";
    }

    /** Quello che c'è da sapere su un rapporto e non chiede niente. Ogni frase su una riga. */
    static String DaSapere(Rapporto r, Predicate<String> conExchange, Calcoli_ISEE.DatiUtente scritti) {
        List<String> l = new ArrayList<>();
        if (r.diCarta()) {
            l.add("È una carta prepagata senza IBAN, quindi il codice del rapporto è 99.");
            if (r.valoreManuale != null) l.add("Dalle righe della carta risultano " + Principale_ISEE.euro2(r.valoreCalcolato) + " €.");
        } else if (r.contoCorrente()) {
            l.add("Per il conto corrente la giacenza media è obbligatoria.");
            l.add("È la somma dei saldi di fine giornata divisa per 365.");
        } else if (!r.copreFineAnno) {
            l.add("Il rapporto si è chiuso prima del 31/12, quindi il suo valore è zero.");
        } else if (Autocustodia(r, conExchange)) {
            l.add("Per questo gruppo non è indicato un intermediario, come per un wallet in autocustodia.");
            l.add("Nel prospetto compaiono END, cioè non disponibile" + (r.identificativoScritto.isEmpty() ? ", e il nome del gruppo." : ", e l'identificativo scritto."));
            l.add("Se è un exchange, i suoi dati si scrivono con Modifica i dati del rapporto.");
        } else {
            l.add("Il valore delle cripto è quello del quadro W/RW al 31/12.");
        }
        if (!r.contoCorrente()) l.add("La giacenza media di un 99 è solo informativa.");
        if (!r.statoEstero.isEmpty()) l.add("Stato estero: " + StatiEsteri.etichetta(r.statoEstero) + ".");
        int anno = r.a.getYear();
        if (!r.da.equals(LocalDate.of(anno, 1, 1)) || !r.a.equals(LocalDate.of(anno, 12, 31))) {
            l.add("Giorni contati: dal " + Principale_ISEE.data(r.da) + " al " + Principale_ISEE.data(r.a) + ".");
        }
        for (String x : r.avvisi(TipoAvviso.ALTRO)) l.add(Maiuscola(x) + ".");
        if (scritti != null) l.add("Scritti a mano: " + Principale_ISEE.DescriviDati(scritti) + ".");
        return String.join("\n", l);
    }

    // ------------------------------------------------------------------------------------------------ totali e prospetto

    /** I totali dell'anno, in euro arrotondati come nel modulo. {@code conti}: c'è almeno un rapporto 01. */
    record Totali(boolean conti, BigDecimal saldi, BigDecimal medie, BigDecimal altri, boolean incompleto, int aPosto, int rapporti) {
    }

    static Totali Totali(Calcoli_ISEE.Risultato ris, Predicate<String> conExchange) {
        boolean conti = false, incompleto = false;
        BigDecimal saldi = BigDecimal.ZERO, medie = BigDecimal.ZERO, altri = BigDecimal.ZERO;
        int aPosto = 0;
        for (Rapporto r : ris.rapporti) {
            if (r.contoCorrente()) {
                conti = true;
                saldi = saldi.add(Calcoli_ISEE.euro(r.valore));
                if (r.giacenzaMedia != null) medie = medie.add(Calcoli_ISEE.euro(r.giacenzaMedia));
            } else altri = altri.add(Calcoli_ISEE.euro(r.valore));
            incompleto |= r.valoreIncompleto;
            if (DaFare(r, conExchange).isEmpty()) aPosto++;
        }
        return new Totali(conti, saldi, medie, altri, incompleto, aPosto, ris.rapporti.size());
    }

    /** I prospetti DSU di un anno nell'archivio: l'ultimo preparato e quello presentato, {@code null} se non ci sono. */
    record Prospetti(Dichiarazione ultimo, Dichiarazione presentato) {
    }

    static Prospetti Prospetti(Collection<Dichiarazione> archivio, int anno) {
        List<Dichiarazione> l = archivio.stream().filter(d -> d.Fam == Dichiarazioni.Famiglia.ISEE && d.Anno.equals(String.valueOf(anno)))
                .sorted(Comparator.comparing((Dichiarazione d) -> d.Creata)).toList();
        return new Prospetti(l.isEmpty() ? null : l.get(l.size() - 1), l.stream().filter(d -> d.Definitiva).findFirst().orElse(null));
    }

    static String TestoProspetto(Prospetti p, int anno) {
        if (p.ultimo() == null) return "Per la DSU " + (anno + 2) + " non è ancora preparato.\nSono un PDF con le tabelle del Quadro FC2 e un Excel con i dettagli, e restano in Archivio dichiarazioni.";
        String t = "DSU " + (anno + 2) + ", preparato il " + Principale_ArchivioVista.Istante(p.ultimo().Creata) + (p.ultimo().Definitiva ? " e presentato." : ".");
        return p.presentato() == null || p.presentato() == p.ultimo() ? t : t + "\nQuello presentato è del " + Principale_ArchivioVista.Istante(p.presentato().Creata) + ".";
    }

    static String Calcolato(LocalDateTime quando, LocalDate oggi) {
        return "Calcolato " + (quando.toLocalDate().equals(oggi) ? "oggi" : "il " + Principale_ISEE.data(quando.toLocalDate())) + " alle " + quando.format(DateTimeFormatter.ofPattern("HH:mm")) + ".";
    }
}
