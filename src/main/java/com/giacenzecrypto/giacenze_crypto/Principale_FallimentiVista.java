package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.FallimentiPiattaforme.TokenCredito;
import com.giacenzecrypto.giacenze_crypto.Principale_Fallimenti.RimborsoRegistrato;
import com.giacenzecrypto.giacenze_crypto.Principale_Fallimenti.RisultatoValuta;
import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.Effetto;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Che cosa racconta la pagina <i>Fallimenti piattaforme</i> ({@link GUI_FallimentiPiattaforme_Pannello}, 27/12/2026): le tappe di una procedura, com'è andata, che cosa resta e che cosa cambia prima
 * di fare qualcosa. Senza Swing e senza regole proprie: i movimenti li scrive {@link Principale_Fallimenti}, i risultati sono quelli del motore.
 */
final class Principale_FallimentiVista {

    static final BigDecimal CENTO = new BigDecimal(100);
    private static final long SEMPRE = Long.MAX_VALUE;

    /** Le date delle domande di fallimento che stanno nel manuale, da non dover cercare. */
    private static final Map<String, String> DOMANDE_NOTE = Map.of("CELSIUS", "2022-07-13", "VOYAGER", "2022-07-05", "FTX", "2022-11-11");

    private Principale_FallimentiVista() {
    }

    // ------------------------------------------------------------------------------------------------ una procedura

    enum Stato {
        APERTA("Aperta", Colore.BLU), FINITO("Credito finito", Colore.VERDE), CHIUSA("Chiusa", Colore.GRIGIO);

        final String testo;
        final Colore colore;

        Stato(String testo, Colore colore) {
            this.testo = testo;
            this.colore = colore;
        }
    }

    /**
     * @param piano    i dati scritti dall'utente, ricavati dai movimenti se si sono persi ({@code senzaPiano})
     * @param chiusa   quando è stata chiusa, {@code null} se non lo è
     */
    record Procedura(FallimentiPiattaforme.Procedura piano, boolean senzaPiano, List<TokenCredito> crediti, List<RimborsoRegistrato> rimborsi, String chiusa, List<String> movimenti) {

        String Id() {
            return piano.Id;
        }

        String Nome() {
            return piano.Exchange;
        }

        BigDecimal Resta() {
            return Percentuale(crediti, SEMPRE);
        }

        Stato Stato() {
            return chiusa != null ? Stato.CHIUSA : Resta().signum() > 0 ? Stato.APERTA : Stato.FINITO;
        }

        BigDecimal Ricevuto() {
            return rimborsi.stream().map(r -> r.ValoreEUR).filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        /** Plusvalenze e minusvalenze dei rimborsi, come le ha scritte il motore. */
        BigDecimal Risultato() {
            return rimborsi.stream().map(r -> r.Risultato).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        /** Il costo delle cripto che i rimborsi non hanno ancora usato. */
        BigDecimal CostoCheResta() {
            BigDecimal s = BigDecimal.ZERO;
            for (TokenCredito t : crediti) if (!t.Fiat) s = s.add(Parte(t.Costo, t, SEMPRE));
            return s;
        }

        boolean InEuro() {
            return crediti.stream().anyMatch(t -> t.Fiat);
        }

        boolean HaRimborsi() {
            return rimborsi.stream().anyMatch(r -> !r.Data.equals(chiusa));
        }

        TreeMap<String, BigDecimal> PerAnno() {
            TreeMap<String, BigDecimal> m = new TreeMap<>();
            for (RimborsoRegistrato r : rimborsi) if (!r.Data.equals(chiusa)) m.merge(r.Data.substring(0, 4), r.Risultato, BigDecimal::add);
            return m;
        }
    }

    private static BigDecimal Parte(BigDecimal di, TokenCredito t, long quando) {
        if (di == null || t.Qta == null || t.Qta.signum() == 0) return BigDecimal.ZERO;
        return di.multiply(t.QtaAl(quando).max(BigDecimal.ZERO)).divide(t.Qta, 2, RoundingMode.HALF_UP);
    }

    /** Quanto credito resta a un istante, sul totale alla domanda. */
    static BigDecimal Percentuale(List<TokenCredito> crediti, long quando) {
        BigDecimal tutto = BigDecimal.ZERO, resta = BigDecimal.ZERO;
        for (TokenCredito t : crediti) {
            if (t.Qta.signum() <= 0) continue;
            tutto = tutto.add(t.ValoreEUR);
            resta = resta.add(t.ValoreEUR.multiply(t.QtaAl(quando).max(BigDecimal.ZERO)).divide(t.Qta, 18, RoundingMode.HALF_UP));
        }
        return tutto.signum() == 0 ? BigDecimal.ZERO : resta.multiply(CENTO).divide(tutto, 4, RoundingMode.HALF_UP);
    }

    /** Le procedure che hanno dei movimenti, dalla domanda più recente. */
    static List<Procedura> Leggi() {
        Map<String, FallimentiPiattaforme.Procedura> piani = FallimentiPiattaforme.LeggiProcedure();
        Map<String, List<String>> righe = new TreeMap<>();
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            String k = GruppoOperazione.Chiave(v);
            if (k.startsWith(FallimentiPiattaforme.PREFISSO_CHIAVE)) righe.computeIfAbsent(k.substring(FallimentiPiattaforme.PREFISSO_CHIAVE.length()), x -> new ArrayList<>()).add(v[0]);
        }
        List<Procedura> l = new ArrayList<>();
        righe.forEach((id, ids) -> {
            FallimentiPiattaforme.Procedura p = piani.get(id);
            l.add(new Procedura(p == null ? DaiMovimenti(id, ids) : p, p == null, Principale_Fallimenti.TokenDellaProcedura(id), Principale_Fallimenti.RimborsiRegistrati(id),
                    FallimentiPiattaforme.DataChiusura(id), ids));
        });
        l.sort(Comparator.comparing((Procedura p) -> p.piano.DataDomanda).reversed().thenComparing(Procedura::Id));
        return l;
    }

    /** I dati che si possono ricavare dalle righe quando quelli scritti dall'utente non ci sono più: mancano il credito in dollari e il recupero atteso. */
    static FallimentiPiattaforme.Procedura DaiMovimenti(String id, Collection<String> ids) {
        FallimentiPiattaforme.Procedura p = new FallimentiPiattaforme.Procedura();
        p.Id = p.NomeBreve = id;
        for (String i : ids) {
            String[] v = Principale.MappaCryptoWallet.get(i);
            if (p.Exchange.isEmpty()) p.Exchange = v[3];
            if (p.DataDomanda.isEmpty() || v[1].compareTo(p.DataDomanda) < 0) p.DataDomanda = v[1].substring(0, 10);
        }
        for (TokenCredito t : Principale_Fallimenti.TokenDellaProcedura(id)) if (t.Fiat) p.FiatEUR = p.FiatEUR.add(t.ValoreEUR);
        return p;
    }

    // ------------------------------------------------------------------------------------------------ le tappe

    /**
     * @param pagato   quanto ha pagato la procedura, {@code null} se non è scritto
     * @param plus     {@code null} dove non c'è niente da realizzare
     * @param resta    il credito dopo, in percentuale
     * @param ids      i movimenti
     */
    record Tappa(String quando, String che, String monete, String dove, BigDecimal pagato, BigDecimal valore, BigDecimal plus, BigDecimal resta, List<String> ids) {
        String Giorno() {
            return quando.substring(0, 10);
        }
    }

    static List<Tappa> Tappe(Procedura p) {
        List<Tappa> l = new ArrayList<>();
        List<String> monete = new ArrayList<>(), blocco = new ArrayList<>(p.movimenti);
        BigDecimal valore = BigDecimal.ZERO;
        for (TokenCredito t : p.crediti) {
            monete.add(Quantita(t.Qta) + " " + t.MonetaOriginale);
            valore = valore.add(t.ValoreEUR);
        }
        for (RimborsoRegistrato r : p.rimborsi) blocco.removeAll(r.ID);
        l.add(new Tappa(p.piano.DataDomanda + " 00:00", "Domanda di fallimento", String.join(", ", monete), "bloccate", null, valore, null, CENTO, blocco));
        for (RimborsoRegistrato r : p.rimborsi) {
            boolean fine = r.Data.equals(p.chiusa);
            List<String> m = new ArrayList<>();
            for (String x : r.Ricevute.isEmpty() ? new String[0] : r.Ricevute.split(", ")) {
                int s = x.indexOf(' ');
                m.add(Quantita(new BigDecimal(x.substring(0, s))) + x.substring(s));
            }
            l.add(new Tappa(r.Data, fine ? "Chiusura" : r.Tipo, fine ? "il credito rimasto esce" : String.join(", ", m), fine ? "senza valore" : r.Arrivo.replace(" / ", ", "), r.Percentuale, r.ValoreEUR,
                    fine ? null : r.Risultato, Percentuale(p.crediti, FunzioniDate.ConvertiDatainLongMinuto(r.Data) + 59_999), r.ID));
        }
        return l;
    }

    // ------------------------------------------------------------------------------------------------ com'è andata

    /**
     * Il conto dei rimborsi: {@code ricevuto} meno {@code usato} è {@link Procedura#Risultato()}.
     *
     * @param passato il costo che i rimborsi hanno trasferito alle monete ricevute, senza realizzare niente
     * @param trasferito il valore di quelle monete
     */
    record Conto(BigDecimal ricevuto, BigDecimal usato, BigDecimal passato, BigDecimal trasferito) {
        BigDecimal Risultato() {
            return ricevuto.subtract(usato);
        }
    }

    static Conto Conto(Procedura p) {
        BigDecimal ricevuto = BigDecimal.ZERO, usato = BigDecimal.ZERO, passato = BigDecimal.ZERO, trasferito = BigDecimal.ZERO;
        for (RimborsoRegistrato r : p.rimborsi) {
            if (r.Data.equals(p.chiusa)) continue;
            for (String id : r.ID) {
                String[] v = Principale.MappaCryptoWallet.get(id);
                if (v == null || !GruppoOperazione.Chiave(v).equals(FallimentiPiattaforme.PREFISSO_CHIAVE + p.Id())) continue;
                BigDecimal valore = Numero(v[15]).abs(), costo = Numero(v[16]).abs();
                if ("S".equals(v[33])) {
                    //quello che il motore ha realizzato: il costo è la differenza, anche dove [16] è vuoto
                    ricevuto = ricevuto.add(valore);
                    usato = usato.add(valore.subtract(Numero(v[19])));
                } else if (FallimentiPiattaforme.TrasferisceCosto(v[18]) || FallimentiPiattaforme.Realizza(v[18])) {
                    passato = passato.add(costo);
                    trasferito = trasferito.add(valore);
                }
            }
        }
        return new Conto(ricevuto, usato, passato, trasferito);
    }

    /** La differenza della parte in euro, che non sta in nessun quadro. */
    static BigDecimal DifferenzaInEuro(String id) {
        return Principale_Fallimenti.RisultatiValuta(id).stream().map(RisultatoValuta::Differenza).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ------------------------------------------------------------------------------------------------ come si calcola

    /** La plusvalenza di ogni anno se i rimborsi in cripto fossero realizzi ({@code false}) o scambi fra cripto. Solo sull'EDT. */
    static TreeMap<String, BigDecimal> PerAnno(boolean permuta) {
        return Calcoli_PlusvalenzeNew.Prova(Map.of(FallimentiPiattaforme.OPZIONE_RIMBORSO_PERMUTA, permuta ? "SI" : "NO"), null,
                () -> Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values()));
    }

    /** Gli ultimi anni chiusi con del credito in giacenza a fine anno, dal più vecchio. */
    static List<String> AnniConCredito(List<Procedura> procedure, int adesso) {
        TreeSet<String> s = new TreeSet<>();
        for (Procedura p : procedure) {
            for (int a = Integer.parseInt(p.piano.DataDomanda.substring(0, 4)); a < adesso; a++) {
                if (Percentuale(p.crediti, FineAnno(String.valueOf(a))).signum() > 0) s.add(String.valueOf(a));
            }
        }
        List<String> l = new ArrayList<>(s);
        return l.subList(Math.max(0, l.size() - 3), l.size());
    }

    private static long FineAnno(String anno) {
        return FunzioniDate.ConvertiDatainLongMinuto(anno + "-12-31 23:59");
    }

    /**
     * Quanto varrebbero tutti i crediti a fine anno con questa scelta. Senza rete: un prezzo che non è già in archivio non si cerca.
     *
     * @return {@code null} se manca un prezzo
     */
    static BigDecimal ValoreDeiCrediti(List<Procedura> procedure, String scelta, String anno) {
        long i = FineAnno(anno);
        return Funzioni.SenzaRete(() -> DatabaseH2.ConOpzioni(Map.of(FallimentiPiattaforme.OPZIONE_VALORE, scelta), () -> {
            BigDecimal s = BigDecimal.ZERO;
            for (Procedura p : procedure) {
                for (TokenCredito t : p.crediti) {
                    BigDecimal q = t.QtaAl(i);
                    if (q.signum() <= 0) continue;
                    Moneta m = new Moneta();
                    m.Moneta = t.Simbolo;
                    m.MonetaAddress = "";
                    m.Rete = "";
                    m.Tipo = t.Fiat ? "FIAT" : "Crypto";
                    m.Qta = q.toPlainString();
                    Prezzi.InfoPrezzo v = FallimentiPiattaforme.PrezzoCredito(m, i);
                    if (v == null || v.prezzoQta == null) return null;
                    s = s.add(v.prezzoQta);
                }
            }
            return s.setScale(2, RoundingMode.HALF_UP);
        }));
    }

    // ------------------------------------------------------------------------------------------------ prima di fare qualcosa

    /** La data della domanda di una piattaforma conosciuta, {@code gg/mm/aaaa}, o vuoto. */
    static String DomandaNota(String piattaforma) {
        String n = Principale_Fallimenti.NomeBreveProposto(piattaforma);
        for (Map.Entry<String, String> e : DOMANDE_NOTE.entrySet()) if (n.startsWith(e.getKey())) return FunzioniDate.DataItaliana(e.getValue());
        return "";
    }

    /** Un conto da cui le monete tornano nella stessa quantità, non un credito. */
    static boolean Custodia(String sottoWallet) {
        return sottoWallet != null && sottoWallet.toLowerCase(java.util.Locale.ROOT).contains("custod");
    }

    /** Un importo in un campo (B59). Chi conferma chiede prima quale numero è, se si può leggere in due modi ({@link NumeroDubbio}). @return {@code null} se è vuoto, negativo o non si capisce */
    static BigDecimal Importo(String testo) {
        return FormatoNumeri.LeggiNonNegativo(testo == null ? null : testo.replace("$", ""));
    }

    /** Una percentuale, con quanti decimali servono: qui il punto non separa le migliaia. */
    static BigDecimal LeggiPercentuale(String testo) {
        String t = testo == null ? "" : testo.replace("%", "").trim().replace(',', '.');
        return t.matches("\\d+(\\.\\d+)?") ? new BigDecimal(t) : null;
    }

    static String PerCampo(BigDecimal percentuale) {
        return percentuale == null ? "" : percentuale.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    /** {@code Plusvalenza 2024: da -27.017,99 € a 0,00 €.} per gli anni che cambiano. */
    static List<String> Differenze(Effetto e) {
        List<String> l = new ArrayList<>();
        for (String a : Principale_OpzioniVista.AnniCambiati(List.of(e.prima(), e.dopo()))) {
            l.add("Plusvalenza " + a + ": da " + SezioniUI.ConSimbolo(e.prima().get(a)) + " a " + SezioniUI.ConSimbolo(e.dopo().getOrDefault(a, BigDecimal.ZERO)) + ".");
        }
        return l;
    }

    /** Gli anni già presentati da {@code anno} in poi. */
    static List<Fatto> Presentati(Collection<String> presentati, int anno) {
        List<String> l = presentati.stream().filter(a -> Integer.parseInt(a) >= anno).sorted().toList();
        if (l.isEmpty()) return List.of();
        return List.of(new Fatto("Hai già presentato " + Principale_GruppiVista.Elenco(l), l.size() == 1 ? "Il suo quadro, rifatto dopo, può essere diverso." : "I loro quadri, rifatti dopo, possono essere diversi."));
    }

    // ------------------------------------------------------------------------------------------------ testi

    static BigDecimal Numero(String s) {
        BigDecimal n = FallimentiPiattaforme.Numero(s);
        return n == null ? BigDecimal.ZERO : n;
    }

    static String Quantita(BigDecimal q) {
        return FormatoNumeri.Formatta(q.setScale(8, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString(), FormatoNumeri.Tipo.QUANTITA);
    }

    static String Per(BigDecimal percentuale) {
        return percentuale.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ',') + "%";
    }

    static String Dollari(BigDecimal d) {
        return d == null ? "non indicato" : FormatoNumeri.Formatta(d.setScale(2, RoundingMode.HALF_UP).toPlainString(), FormatoNumeri.Tipo.EURO) + " USD";
    }

    /** {@code CELSIUS.CREDITO.BTC} si legge {@code credito BTC}. Il nome non si interpreta: viene dal registro. */
    static String Moneta(String simbolo) {
        TokenCredito t = simbolo == null ? null : FallimentiPiattaforme.Registro().Token.get(simbolo);
        return t == null ? simbolo : "credito " + t.MonetaOriginale;
    }

    /** {@code RIMBORSO DA FALLIMENTO (FIAT)} in minuscolo, com'è in una frase. */
    static String Tipo(String campo5) {
        if (Funzioni.noData(campo5)) return "";
        String t = campo5.toLowerCase(java.util.Locale.ITALIAN).replace("(fiat)", "in euro").replace("fiat", "in euro");
        return OpzioniUI.Maiuscola(t);
    }
}
