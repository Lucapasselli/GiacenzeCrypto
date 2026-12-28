package com.giacenzecrypto.giacenze_crypto;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Uno dei due conti in euro dell'app Crypto.com, la carta prepagata o il Fiat Wallet (26/12/2026): le righe lette dai CSV, la giacenza iniziale scritta
 * dall'utente e quello che la pagina mostra. Nessun Swing: la pagina è {@link GUI_ContoCryptoCom_Pannello}, il PDF {@link RapportoCryptoCom}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li><b>Lettura, segni e giacenza media sono quelli di {@link CDC_FiatECardWallet}</b>, gli stessi del W/RW, dell'ISEE e di <i>Tutte le carte</i>.
 * Una copia qui farebbe divergere numeri che l'utente confronta.</li>
 * <li><b>Una riga che non si può contare non sparisce</b>: resta nell'elenco senza importo ({@link Tipo#SCONOSCIUTO}, {@link Tipo#SENZA_EURO}) e la pagina
 * dice quante sono.</li>
 * <li><b>La giacenza iniziale vale prima della prima riga.</b> Se la prima riga cambia giorno quel numero non vale più: torna a zero, e chi mostra il conto lo
 * dice ({@link #Azzerata}).</li>
 * <li>Il saldo sotto zero si guarda a <b>fine giornata</b>, come nell'ISEE: dentro il giorno un pagamento può venire prima della ricarica.</li>
 * </ul>
 */
final class ContoCryptoCom {

    enum Quale {
        CARTA("Carta Crypto.com", "della carta"),
        FIAT("Fiat Wallet Crypto.com", "del Fiat Wallet");

        final String nome, di;

        Quale(String nome, String di) {
            this.nome = nome;
            this.di = di;
        }
    }

    /** Che cosa è una riga. I primi sei sono della carta e corrispondono a {@link Principale_Carte.Tipo}. */
    enum Tipo {
        SPESA("Spesa"), RIMBORSO("Rimborso"), CONTANTI("Prelievo di contanti"), COMMISSIONE("Commissione"), RICARICA("Ricarica"), ALTRO("Altro movimento"),
        BONIFICO_RICEVUTO("Bonifico ricevuto"), VENDITA("Vendita di cripto"), RICARICA_CARTA("Ricarica della carta"), ACQUISTO("Acquisto di cripto"),
        BONIFICO_INVIATO("Bonifico inviato"),
        /** Un tipo del Fiat Wallet che il programma non conosce e di cui l'utente ha detto se entra o esce. */
        SCELTO("Altro movimento"),
        /** Un tipo del Fiat Wallet che il programma non conosce: fuori dal saldo e dal W/RW. */
        SCONOSCIUTO("Non riconosciuto"),
        /** Nessuna colonna della riga è in euro: fuori dal saldo. */
        SENZA_EURO("Senza importo in euro");

        final String nome;

        Tipo(String nome) {
            this.nome = nome;
        }

        boolean Contato() {
            return this != SCONOSCIUTO && this != SENZA_EURO;
        }
    }

    /** I riquadri in alto: ognuno somma un gruppo di tipi e fa da filtro. */
    enum Voce {
        RICARICHE(Quale.CARTA, "Ricariche", Tipo.RICARICA), RIMBORSI(Quale.CARTA, "Rimborsi", Tipo.RIMBORSO), SPESE(Quale.CARTA, "Spese", Tipo.SPESA),
        CONTANTI(Quale.CARTA, "Contanti", Tipo.CONTANTI, Tipo.COMMISSIONE), ALTRI_CARTA(Quale.CARTA, "Altri movimenti", Tipo.ALTRO),
        BONIFICI_RICEVUTI(Quale.FIAT, "Bonifici ricevuti", Tipo.BONIFICO_RICEVUTO), VENDITE(Quale.FIAT, "Vendite di cripto", Tipo.VENDITA),
        RICARICHE_CARTA(Quale.FIAT, "Ricariche carta", Tipo.RICARICA_CARTA), ACQUISTI(Quale.FIAT, "Acquisti di cripto", Tipo.ACQUISTO),
        BONIFICI_INVIATI(Quale.FIAT, "Bonifici inviati", Tipo.BONIFICO_INVIATO), ALTRI_FIAT(Quale.FIAT, "Altri movimenti", Tipo.SCELTO);

        final Quale quale;
        final String nome;
        final Set<Tipo> tipi;

        Voce(Quale quale, String nome, Tipo... tipi) {
            this.quale = quale;
            this.nome = nome;
            this.tipi = Set.of(tipi);
        }

        /** I riquadri che si vedono anche senza righe: quelli che ogni conto di solito ha. */
        boolean Sempre() {
            return this == RICARICHE || this == RIMBORSI || this == SPESE || this == CONTANTI || this == BONIFICI_RICEVUTI || this == RICARICHE_CARTA;
        }
    }

    /**
     * @param chiave quella della mappa, unica anche per due righe uguali
     * @param istante {@code yyyy-MM-dd HH:mm:ss}, UTC come nel CSV
     * @param causale la descrizione di Crypto.com
     * @param codice il tipo di Crypto.com, solo per il Fiat Wallet
     * @param importo euro con il segno visto dal conto, {@code null} se la riga non si può contare
     * @param quanto l'importo senza segno come lo dice il file, anche in un'altra moneta
     * @param saldo il saldo del conto dopo la riga
     * @param voce la riga come la legge <i>Tutte le carte</i>, {@code null} per il Fiat Wallet
     */
    record Riga(String chiave, String istante, Tipo tipo, String causale, String codice, BigDecimal importo, String quanto, BigDecimal saldo, Principale_Carte.Voce voce) {
        String Giorno() {
            return istante.substring(0, 10);
        }

        LocalDate Data() {
            return LocalDate.parse(Giorno());
        }

        /** L'esercente o la causale per la carta, che cosa è per il Fiat Wallet. */
        String Nome() {
            if (voce == null && codice.isEmpty()) return causale;
            if (voce == null) return tipo != Tipo.SCELTO ? tipo.nome : importo.signum() < 0 ? "Altra uscita" : "Altra entrata";
            //Crv* è il circuito della carta, non un pezzo del nome: per intero la causale si legge a destra
            return tipo == Tipo.RICARICA ? "Ricarica dal Fiat Wallet" : causale.replaceFirst("(?i)\\bcrv\\*\\s*", "");
        }

        /** Il nome con cui si raggruppa: un rimborso sta con la spesa del suo esercente. */
        String Esercente() {
            String e = Principale_CarteCategorie.Categorizzabile(voce) ? Principale_CarteCategorie.Esercente(voce) : "";
            return e.isEmpty() ? Nome() : e;
        }
    }

    /** La giacenza iniziale che non vale più perché la prima riga ha cambiato giorno. */
    record Azzerata(BigDecimal era, String prima, String adesso) {
        String Testo() {
            return "Valeva " + SezioniUI.ConSimbolo(era) + " prima del " + FunzioniDate.DataItaliana(prima) + ", ma adesso la prima riga è del " + FunzioniDate.DataItaliana(adesso)
                    + ".\nSe prima di quel giorno c'era qualcosa, si scrive di nuovo con Modifica.";
        }
    }

    final Quale quale;
    /** Le righe del file, nell'ordine in cui il saldo le conta. */
    final Map<String, String> righe = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    /** Come stanno in {@code crypto.com.dati.db}, con il punto decimale. */
    String saldoIniziale = "0", dataSaldoIniziale = "";
    /** Per la giacenza media conta il saldo più alto di ogni giorno invece di quello della sera. */
    boolean massimoDelGiorno;
    /** {@code null} se la giacenza iniziale non è stata azzerata in questa sessione. */
    Azzerata azzerata;
    private List<Riga> lette;

    ContoCryptoCom(Quale quale) {
        this.quale = quale;
    }

    // ------------------------------------------------------------------------------------------------ file

    private String File() {
        return quale == Quale.CARTA ? VarStatiche.getFile_CDCCardWallet() : VarStatiche.getFile_CDCFiatWallet();
    }

    private void Aggiungi(String percorso) {
        righe.putAll(quale == Quale.CARTA ? CDC_FiatECardWallet.LeggiRigheCarta(percorso) : CDC_FiatECardWallet.LeggiRigheFiatWallet(percorso));
        lette = null;
    }

    /** Rilegge il conto dal suo file, buttando le righe in memoria: dopo un ripristino o una pulizia non devono restare quelle di prima. */
    void Rileggi() {
        righe.clear();
        if (quale == Quale.FIAT) CDC_FiatECardWallet.CaricaTipiMovimento();
        if (new java.io.File(File()).exists()) Aggiungi(File());
        lette = null;
    }

    /**
     * Aggiunge le righe di uno o più CSV e riscrive il file. Quelle già presenti hanno la stessa chiave e non si duplicano.
     *
     * @return righe nuove entrate e righe totali dopo il caricamento
     * @throws UncheckedIOException se il file non si può scrivere: le righe restano solo in memoria
     */
    int[] Carica(List<String> percorsi) {
        int prima = righe.size();
        for (String p : percorsi) Aggiungi(p);
        try (BufferedWriter b = new BufferedWriter(new FileWriter(File()))) {
            for (String r : righe.values()) b.write(r + "\n");
        } catch (IOException e) {
            LoggerGC.ScriviErrore(e);
            throw new UncheckedIOException(e);
        }
        return new int[] {righe.size() - prima, righe.size()};
    }

    /** Da chiamare quando cambiano i tipi di movimento scelti dall'utente. */
    void DaRileggere() {
        lette = null;
    }

    // ------------------------------------------------------------------------------------------------ giacenza iniziale

    BigDecimal SaldoIniziale() {
        try {
            return new BigDecimal(saldoIniziale.trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    void ScriviSaldoIniziale(BigDecimal euro) {
        saldoIniziale = euro.signum() == 0 ? "0" : euro.toPlainString();
        azzerata = null;
        lette = null;
    }

    /** @return {@code true} se la prima riga ha cambiato giorno: data e giacenza iniziale vanno salvate */
    boolean ControllaSaldoIniziale() {
        if (righe.isEmpty()) return false;
        String prima = righe.values().iterator().next().substring(0, 10);
        if (prima.equals(dataSaldoIniziale)) return false;
        if (SaldoIniziale().signum() != 0) azzerata = new Azzerata(SaldoIniziale(), dataSaldoIniziale, prima);
        saldoIniziale = "0";
        dataSaldoIniziale = prima;
        lette = null;
        return true;
    }

    // ------------------------------------------------------------------------------------------------ righe

    private static final Map<String, Tipo> TIPI_FIAT = Map.of("viban_deposit", Tipo.BONIFICO_RICEVUTO, "crypto_viban", Tipo.VENDITA, "trading.limit_order.fiat_wallet.sell_commit", Tipo.VENDITA,
            "viban_card_top_up", Tipo.RICARICA_CARTA, "viban_purchase", Tipo.ACQUISTO, "recurring_buy_order", Tipo.ACQUISTO, "trading.limit_order.fiat_wallet.purchase_commit", Tipo.ACQUISTO,
            "viban_withdrawal", Tipo.BONIFICO_INVIATO);

    /** La lettura del CSV accetta anche un giorno che non esiste ({@code 2025-02-30}): una riga così non sta in nessun periodo. */
    private static boolean GiornoValido(String istante) {
        try {
            return istante.length() >= 10 && LocalDate.parse(istante.substring(0, 10)) != null;
        } catch (java.time.format.DateTimeParseException e) {
            LoggerGC.ScriviErrore("Crypto.com: riga saltata, la data non esiste: " + istante);
            return false;
        }
    }

    /** Tutte le righe dalla più vecchia, ognuna con il saldo dopo. */
    List<Riga> Righe() {
        if (lette != null) return lette;
        List<Riga> l = new ArrayList<>(righe.size());
        BigDecimal saldo = SaldoIniziale();
        for (Map.Entry<String, String> e : righe.entrySet()) {
            String[] s = e.getValue().split(",");
            if (!GiornoValido(s[0])) continue;
            int colonna = CDC_FiatECardWallet.ColonnaEuro(e.getValue());
            BigDecimal letto = null;
            try {
                if (colonna != CDC_FiatECardWallet.COLONNA_EURO_ASSENTE) letto = new BigDecimal(s[colonna].trim());
            } catch (NumberFormatException ex) {
                //un importo illeggibile vale come una riga senza euro, come nel W/RW
            }
            String codice = quale == Quale.FIAT && s.length > 9 ? s[9].trim() : "", causale = s[1].trim();
            Principale_Carte.Voce voce = null;
            Tipo tipo = Tipo.SENZA_EURO;
            BigDecimal importo = null;
            if (letto != null && quale == Quale.CARTA) {
                voce = Principale_Carte.VoceCryptoCom(s[0].trim(), causale, letto);
                tipo = Tipo.valueOf(voce.tipo().name());
                importo = letto;
            } else if (letto != null) {
                //il segno viene solo dal tipo, la colonna può averlo o no
                String segno = CDC_FiatECardWallet.SegnoTipoMovimento(codice);
                tipo = segno == null ? Tipo.SCONOSCIUTO : TIPI_FIAT.getOrDefault(codice.toLowerCase(java.util.Locale.ROOT), Tipo.SCELTO);
                if (segno != null) importo = "+".equals(segno) ? letto.abs() : letto.abs().negate();
            }
            if (importo != null) saldo = saldo.add(importo);
            String quanto = letto != null ? SezioniUI.ConSimbolo(letto.abs()) : (s[3].trim().replaceFirst("^-", "").replace('.', ',') + " " + s[2].trim()).trim();
            l.add(new Riga(e.getKey(), s[0].trim(), tipo, causale, codice, importo, quanto, saldo, voce));
        }
        lette = Collections.unmodifiableList(l);
        return lette;
    }

    // ------------------------------------------------------------------------------------------------ periodo

    /**
     * Il conto in un periodo.
     *
     * @param righe quelle del periodo, dalla più vecchia
     * @param giorni quelli che dividono la giacenza media: tutti quelli del periodo, anche se devono ancora venire
     */
    record Periodo(LocalDate dal, LocalDate al, List<Riga> righe, BigDecimal inizio, BigDecimal fine, BigDecimal media, int giorni) {
        BigDecimal Somma(Predicate<Riga> quali) {
            return ContoCryptoCom.Somma(righe.stream().filter(quali).toList());
        }

        BigDecimal Somma(Voce v) {
            return Somma(r -> v.tipi.contains(r.tipo()));
        }

        long Quante(Voce v) {
            return righe.stream().filter(r -> v.tipi.contains(r.tipo())).count();
        }
    }

    Periodo Del(LocalDate dal, LocalDate al) {
        String[] s = CDC_FiatECardWallet.calcolaSaldiEMedia(SaldiDelGiorno(Righe()), dal.toString(), al.toString(), SaldoIniziale().toPlainString(), massimoDelGiorno);
        String a = dal.toString(), b = al.toString();
        return new Periodo(dal, al, Righe().stream().filter(r -> r.Giorno().compareTo(a) >= 0 && r.Giorno().compareTo(b) <= 0).toList(), new BigDecimal(s[0]), new BigDecimal(s[1]), new BigDecimal(s[2]),
                Integer.parseInt(s[3]));
    }

    /**
     * Le due liste {@code data,saldo} di {@link CDC_FiatECardWallet#calcolaSaldiEMedia}, senza la giacenza iniziale che quella funzione somma da sé: in 0 il saldo a
     * fine giornata, in 1 il più alto del giorno (e il giorno dopo quello della sera, se quel giorno non ha righe sue). Una riga non contata non cambia il saldo.
     */
    static Map<Integer, List<String>> SaldiDelGiorno(List<Riga> righe) {
        List<String> sera = new ArrayList<>(), massimo = new ArrayList<>();
        BigDecimal totale = BigDecimal.ZERO, picco = BigDecimal.ZERO;
        String giorno = null;
        for (Riga r : righe) {
            if (giorno != null && !giorno.equals(r.Giorno())) {
                Chiudi(sera, massimo, giorno, r.Giorno(), totale, picco);
                picco = totale;
            }
            giorno = r.Giorno();
            if (r.importo() == null) continue;
            totale = totale.add(r.importo());
            picco = picco.max(totale);
        }
        if (giorno != null) Chiudi(sera, massimo, giorno, null, totale, picco);
        return Map.of(0, sera, 1, massimo);
    }

    private static void Chiudi(List<String> sera, List<String> massimo, String giorno, String dopo, BigDecimal totale, BigDecimal picco) {
        String domani = LocalDate.parse(giorno).plusDays(1).toString();
        sera.add(giorno + "," + totale);
        massimo.add(giorno + "," + picco);
        if (!domani.equals(dopo)) massimo.add(domani + "," + totale);
    }

    static BigDecimal Somma(Collection<Riga> righe) {
        return righe.stream().map(Riga::importo).filter(x -> x != null).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Il saldo a fine giornata dei soli giorni in cui cambia, con la giacenza iniziale. */
    TreeMap<LocalDate, BigDecimal> SaldiSerali() {
        TreeMap<LocalDate, BigDecimal> m = new TreeMap<>();
        for (Riga r : Righe()) m.put(r.Data(), r.saldo());
        return m;
    }

    /** I saldi che fanno la giacenza media, con la giacenza iniziale: quelli della sera, o i più alti di ogni giorno se è quello che l'utente ha scelto. */
    TreeMap<LocalDate, BigDecimal> SaldiDellaMedia() {
        if (!massimoDelGiorno) return SaldiSerali();
        TreeMap<LocalDate, BigDecimal> m = new TreeMap<>();
        for (String x : SaldiDelGiorno(Righe()).get(1)) m.put(LocalDate.parse(x.split(",")[0]), new BigDecimal(x.split(",")[1]).add(SaldoIniziale()));
        return m;
    }

    /**
     * Il giorno in cui il saldo di fine giornata va sotto zero e ci resta fino a dentro il periodo. Può essere prima del periodo.
     *
     * @return {@code null} se nel periodo non è mai negativo
     */
    LocalDate SottoZeroDal(LocalDate dal, LocalDate al) {
        LocalDate da = null;
        for (Map.Entry<LocalDate, BigDecimal> e : SaldiSerali().entrySet()) {
            boolean dentro = !e.getKey().isBefore(dal);
            //il tratto negativo di prima arriva fino al giorno prima di questo
            if (da != null && dentro && dal.isBefore(e.getKey())) return da;
            if (e.getKey().isAfter(al)) return null;
            if (e.getValue().signum() >= 0) da = null;
            else if (da == null) da = e.getKey();
            if (da != null && dentro) return da;
        }
        return da;
    }

    // ------------------------------------------------------------------------------------------------ ricariche: la stessa riga nei due conti

    /** Fino a quanti giorni prima di un saldo sotto zero si cerca la ricarica che manca: più indietro non spiegherebbe niente. */
    static final int GIORNI_RICARICA_MANCANTE = 60;

    /** Le ricariche nei due conti, dalla carta al Fiat Wallet: stesso giorno e stesso importo, ognuna una volta sola, come in {@link Principale_Carte#AbbinaRicariche}. */
    static Map<String, String> Ricariche(ContoCryptoCom carta, ContoCryptoCom fiat) {
        Map<String, List<Riga>> libere = new HashMap<>();
        for (Riga f : fiat.Righe()) if (f.tipo() == Tipo.RICARICA_CARTA) libere.computeIfAbsent(Principale_Carte.Chiave(f.istante(), f.importo().abs()), k -> new ArrayList<>()).add(f);
        Map<String, String> m = new LinkedHashMap<>();
        for (Riga c : carta.Righe()) {
            List<Riga> l = c.tipo() != Tipo.RICARICA ? null : libere.get(Principale_Carte.Chiave(c.istante(), c.importo().abs()));
            if (l != null && !l.isEmpty()) m.put(c.chiave(), l.remove(0).chiave());
        }
        return m;
    }

    /**
     * L'ultima ricarica del Fiat Wallet, prima che la carta vada sotto zero, che nella carta non c'è. Si guarda solo qui, dove serve a spiegare: altrimenti
     * risulterebbero mancanti tutte quelle di una carta vecchia mai caricata.
     *
     * @return {@code null} se non ce n'è nessuna
     */
    static Riga RicaricaMancante(ContoCryptoCom carta, ContoCryptoCom fiat, LocalDate sottoZero) {
        if (carta.Righe().isEmpty()) return null;
        Set<String> trovate = Set.copyOf(Ricariche(carta, fiat).values());
        LocalDate prima = carta.Righe().get(0).Data();
        Riga ultima = null;
        for (Riga f : fiat.Righe()) {
            LocalDate g = f.Data();
            if (f.tipo() != Tipo.RICARICA_CARTA || trovate.contains(f.chiave()) || g.isBefore(prima) || g.isAfter(sottoZero) || ChronoUnit.DAYS.between(g, sottoZero) > GIORNI_RICARICA_MANCANTE) continue;
            ultima = f;
        }
        return ultima;
    }

    // ------------------------------------------------------------------------------------------------ gruppi

    /**
     * Le righe con lo stesso nome.
     *
     * @param righe dalla più vecchia
     * @param quota la parte sul totale delle uscite dell'elenco, {@code null} per chi non ha speso niente
     */
    record Gruppo(String nome, String categoria, List<Riga> righe, BigDecimal totale, Integer quota) {
        BigDecimal Media() {
            return totale.divide(BigDecimal.valueOf(righe.size()), 2, RoundingMode.HALF_UP);
        }

        Riga Ultima() {
            return righe.get(righe.size() - 1);
        }
    }

    /** Dal gruppo che è costato di più. Le righe non contate non hanno un importo da sommare e restano fuori. */
    static List<Gruppo> Gruppi(List<Riga> righe, Function<Riga, String> nome, Function<Riga, String> categoria) {
        Map<String, List<Riga>> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Riga r : righe) if (r.importo() != null) m.computeIfAbsent(nome.apply(r), k -> new ArrayList<>()).add(r);
        BigDecimal uscite = m.values().stream().map(ContoCryptoCom::Somma).filter(x -> x.signum() < 0).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<Gruppo> l = new ArrayList<>();
        m.forEach((k, v) -> {
            BigDecimal t = Somma(v);
            l.add(new Gruppo(k, categoria.apply(v.get(v.size() - 1)), v, t, t.signum() >= 0 ? null : t.multiply(BigDecimal.valueOf(100)).divide(uscite, 0, RoundingMode.HALF_UP).intValue()));
        });
        l.sort(java.util.Comparator.comparing(Gruppo::totale));
        return l;
    }

    record Mese(YearMonth mese, List<Riga> righe, BigDecimal entrate, BigDecimal uscite, BigDecimal saldo) {
    }

    /** Un mese dopo l'altro dalla prima all'ultima riga del conto che cade nel periodo, anche quelli senza righe: un vuoto è una cosa da vedere. Dal più recente. */
    List<Mese> Mesi(LocalDate dal, LocalDate al, Predicate<Riga> quali) {
        if (Righe().isEmpty()) return List.of();
        LocalDate prima = Righe().get(0).Data(), ultima = Righe().get(Righe().size() - 1).Data();
        YearMonth da = YearMonth.from(dal.isAfter(prima) ? dal : prima), a = YearMonth.from(al.isBefore(ultima) ? al : ultima);
        TreeMap<LocalDate, BigDecimal> saldi = SaldiSerali();
        List<Mese> l = new ArrayList<>();
        for (YearMonth m = a; !m.isBefore(da); m = m.minusMonths(1)) {
            YearMonth x = m;
            List<Riga> r = Righe().stream().filter(y -> !y.Data().isBefore(dal) && !y.Data().isAfter(al) && YearMonth.from(y.Data()).equals(x) && quali.test(y)).toList();
            LocalDate fine = m.atEndOfMonth().isAfter(al) ? al : m.atEndOfMonth();
            Map.Entry<LocalDate, BigDecimal> s = saldi.floorEntry(fine);
            l.add(new Mese(m, r, Somma(r.stream().filter(y -> y.importo() != null && y.importo().signum() > 0).toList()), Somma(r.stream().filter(y -> y.importo() != null && y.importo().signum() < 0).toList()),
                    s == null ? SaldoIniziale() : s.getValue()));
        }
        return l;
    }
}
