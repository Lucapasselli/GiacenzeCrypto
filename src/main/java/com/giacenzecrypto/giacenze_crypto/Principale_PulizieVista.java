package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Quale;
import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Wallet;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Che cosa racconta la pagina <i>Pulizie</i> ({@link GUI_Pulizie_Pannello}, 27/12/2026): che cosa c'è nell'archivio, che cosa si toglierebbe e che cosa cambierebbe, prima di farlo. Senza Swing e
 * senza regole proprie: un movimento lo toglie {@link Funzioni#RimuoviMovimenti}, e l'effetto è quello del motore con la cancellazione in prova
 * ({@link Calcoli_PlusvalenzeNew#ProvaEliminazione}).
 */
final class Principale_PulizieVista {

    private Principale_PulizieVista() {
    }

    // ------------------------------------------------------------------------------------------------ periodo

    /**
     * Gli estremi sono compresi. {@code null} vuol dire senza limite.
     */
    record Periodo(LocalDate dal, LocalDate al) {
        static final Periodo TUTTO = new Periodo(null, null);

        static Periodo Anno(int anno) {
            return new Periodo(LocalDate.of(anno, 1, 1), LocalDate.of(anno, 12, 31));
        }

        boolean Tutto() {
            return dal == null && al == null;
        }

        /** Le date sono al contrario: non c'è nessun giorno. */
        boolean Vuoto() {
            return dal != null && al != null && al.isBefore(dal);
        }

        /** @param data comincia con {@code yyyy-MM-dd} */
        boolean Contiene(String data) {
            if (data == null || data.length() < 10) return Tutto();
            String g = data.substring(0, 10);
            return (dal == null || g.compareTo(dal.toString()) >= 0) && (al == null || g.compareTo(al.toString()) <= 0);
        }

        /** L'anno intero, 0 se è un altro periodo. */
        int DiAnno() {
            return dal != null && al != null && equals(Anno(dal.getYear())) ? dal.getYear() : 0;
        }

        /** {@code tutto}, {@code 2025}, {@code dal 10/01/2025 al 20/01/2025}. */
        String Testo() {
            if (Tutto()) return "tutto";
            if (DiAnno() > 0) return String.valueOf(DiAnno());
            if (al == null) return "dal " + FunzioniDate.DataItaliana(dal.toString());
            if (dal == null) return "fino al " + FunzioniDate.DataItaliana(al.toString());
            return "dal " + FunzioniDate.DataItaliana(dal.toString()) + " al " + FunzioniDate.DataItaliana(al.toString());
        }

        /** Il titolo della colonna che conta solo questo periodo. */
        String Colonna() {
            return DiAnno() > 0 ? "Nel " + DiAnno() : "Nel periodo";
        }
    }

    // ------------------------------------------------------------------------------------------------ movimenti

    /** @param nel quanti sono nel periodo scelto */
    record Riga(Wallet wallet, int nel) {
    }

    /** I wallet dell'archivio, prima quelli con più movimenti nel periodo. */
    static List<Riga> Wallet(Collection<String[]> movimenti, Periodo p) {
        Map<String, List<String[]>> m = new TreeMap<>();
        for (String[] v : movimenti) m.computeIfAbsent(CopieMovimenti.Wallet(v), k -> new ArrayList<>()).add(v);
        List<Riga> l = new ArrayList<>();
        m.forEach((nome, righe) -> {
            CopieMovimenti.Riassunto r = CopieMovimenti.Riassumi(righe);
            l.add(new Riga(new Wallet(nome, r.movimenti(), r.primo(), r.ultimo()), (int) righe.stream().filter(v -> p.Contiene(v[1])).count()));
        });
        l.sort(Comparator.comparing(Riga::nel).thenComparing(r -> r.wallet.movimenti()).reversed().thenComparing(r -> r.wallet.nome()));
        return l;
    }

    /** Gli ID dei movimenti di questi wallet nel periodo, compresi quelli creati dal programma che ci stanno dentro. */
    static List<String> DaTogliere(Collection<String[]> movimenti, Collection<String> wallet, Periodo p) {
        Set<String> quali = new HashSet<>(wallet);
        List<String> l = new ArrayList<>();
        for (String[] v : movimenti) if (quali.contains(CopieMovimenti.Wallet(v)) && p.Contiene(v[1])) l.add(v[0]);
        return l;
    }

    /**
     * Che cosa cambierebbe togliendo dei movimenti.
     *
     * @param tolti    quanti ne sparirebbero in tutto
     * @param inPiu    di questi, quelli fuori dalla scelta: li ha creati il programma classificando
     * @param sciolti  quanti ne resterebbero senza la loro classificazione
     * @param dove     i wallet di quelli sciolti
     * @param primo    il primo anno toccato, da lì in avanti i calcoli possono cambiare
     */
    record Effetto(int tolti, int inPiu, int sciolti, List<String> dove, TreeMap<String, BigDecimal> prima, TreeMap<String, BigDecimal> dopo, int primo) {
        List<String> Presentati(Collection<String> anni) {
            return anni.stream().filter(a -> Integer.parseInt(a) >= primo).distinct().sorted().toList();
        }
    }

    /** Prova a togliere questi movimenti e rimette tutto. Solo sull'EDT. */
    static Effetto Prova(Collection<String> ids) {
        int quanti = Principale.MappaCryptoWallet.size();
        Effetto e = Calcoli_PlusvalenzeNew.ProvaEliminazione(ids, copie -> {
            int restano = 0, sciolti = 0, primo = Integer.MAX_VALUE;
            Set<String> dove = new TreeSet<>();
            for (Map.Entry<String[], String[]> x : copie.entrySet()) {
                String[] v = x.getKey(), era = x.getValue();
                boolean resta = Principale.MappaCryptoWallet.get(v[0]) == v;
                boolean cambia = resta && !Funzioni.noData(era[18]) && Funzioni.noData(v[18]);
                if (resta) restano++;
                if (cambia) {
                    sciolti++;
                    dove.add(PulizieUI.Nome(new Wallet(CopieMovimenti.Wallet(v), 0, "", "")));
                }
                if ((!resta || cambia) && era[1] != null && era[1].length() >= 4) primo = Math.min(primo, Integer.parseInt(era[1].substring(0, 4)));
            }
            //righe che non c'erano: quelle dell'importazione, tornate al posto di una classificazione automatica tolta in parte
            int tornate = Principale.MappaCryptoWallet.size() - restano, tolti = quanti - Principale.MappaCryptoWallet.size();
            return new Effetto(tolti, Math.max(0, tolti - ids.size()), sciolti + tornate, new ArrayList<>(dove), null, Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values()), primo);
        });
        //per ultimi i numeri di adesso: la prova rifà anche i calcoli rimasti indietro
        return new Effetto(e.tolti, e.inPiu, e.sciolti, e.dove, Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values()), e.dopo, e.primo);
    }

    /** Quello che non sta nella tabellina dei numeri. */
    static List<Fatto> Fatti(Effetto e, Collection<String> presentati) {
        List<Fatto> l = new ArrayList<>();
        if (Principale_OpzioniVista.AnniCambiati(List.of(e.prima, e.dopo)).isEmpty()) l.add(new Fatto("Le plusvalenze non cambiano", ""));
        if (e.inPiu > 0) l.add(new Fatto(e.inPiu == 1 ? "Uno l'aveva creato il programma" : e.inPiu + " li aveva creati il programma",
                "Classificando dei trasferimenti. " + (e.inPiu == 1 ? "Sparisce insieme al suo." : "Spariscono insieme ai loro.")));
        if (e.sciolti > 0) {
            String dove = e.dove.size() > 3 ? e.dove.size() + " wallet" : Congiungi(e.dove);
            l.add(new Fatto(e.sciolti == 1 ? "1 movimento torna da classificare" : Numero(e.sciolti) + " movimenti tornano da classificare",
                    (e.sciolti == 1 ? "È l'altra parte di un trasferimento" : "Sono l'altra parte di un trasferimento") + (dove.isEmpty() ? "" : ", su " + dove)
                    + ".\nSenza la sua coppia un trasferimento non si riconosce più."));
        }
        List<String> anni = e.Presentati(presentati);
        if (!anni.isEmpty()) l.add(new Fatto("Hai già presentato " + Principale_GruppiVista.Elenco(anni), "I numeri in archivio non cambiano. I quadri di " + (anni.size() == 1 ? "quell'anno" : "quegli anni")
                + ", rifatti dopo, possono essere diversi."));
        return l;
    }

    /** Quanto dura più o meno la prova, in millisecondi: due passate intere, più le copie delle righe. */
    static long Durata() {
        return Calcoli_PlusvalenzeNew.DurataUltimaCompleta * 2 + Principale.MappaCryptoWallet.size() / 100;
    }

    /** Oltre questo tempo la prova non parte da sola. */
    static final long DA_SOLA = 1200;

    // ------------------------------------------------------------------------------------------------ Crypto.com

    /**
     * Che cosa cambia togliendo le righe di un periodo da un conto Crypto.com.
     *
     * @param conto letto adesso
     */
    static List<Fatto> Fatti(ContoCryptoCom conto, Periodo p) {
        List<ContoCryptoCom.Riga> via = conto.Righe().stream().filter(r -> p.Contiene(r.istante())).toList();
        List<Fatto> l = new ArrayList<>();
        if (via.isEmpty()) return l;
        BigDecimal entra = BigDecimal.ZERO, esce = BigDecimal.ZERO;
        for (ContoCryptoCom.Riga r : via) {
            if (r.importo() == null) continue;
            if (r.importo().signum() > 0) entra = entra.add(r.importo());
            else esce = esce.subtract(r.importo());
        }
        boolean carta = conto.quale == Quale.CARTA;
        l.add(new Fatto("Spariscono " + SezioniUI.ConSimbolo(esce) + " di uscite e " + SezioniUI.ConSimbolo(entra) + " di entrate", (carta ? "Anche da Tutte le carte.\n" : "") + "Le plusvalenze non cambiano."));
        boolean niente = via.size() == conto.Righe().size();
        l.add(new Fatto(niente ? "Il conto resta vuoto" : "Cambia il saldo " + conto.quale.di, (carta ? "Lo usa l'ISEE." : "Lo usano il W/RW e l'ISEE.")));
        if (conto.SaldoIniziale().signum() != 0 && !niente && !conto.Righe().isEmpty() && p.Contiene(conto.Righe().get(0).istante())) {
            ContoCryptoCom.Riga resta = conto.Righe().stream().filter(r -> !p.Contiene(r.istante())).findFirst().orElseThrow();
            if (!resta.Giorno().equals(conto.Righe().get(0).Giorno())) l.add(new Fatto("La giacenza iniziale torna a zero", "Valeva " + SezioniUI.ConSimbolo(conto.SaldoIniziale())
                    + " prima della prima riga, che cambia giorno."));
        }
        l.add(new Fatto("Puoi rimetterle", "Il programma tiene da parte le righe tolte, finché non ne togli altre."));
        return l;
    }

    // ------------------------------------------------------------------------------------------------ da sistemare

    enum Genere {
        BONUS("Bonus Binance importati due volte", "Reddito in più", SezioniUI.Colore.ARANCIO),
        COMMISSIONI("Commissioni da collegare", "Solo informativo", SezioniUI.Colore.GRIGIO),
        PREZZI("Prezzi non trovati", "Si può riprovare", SezioniUI.Colore.BLU);

        final String nome, stato;
        final SezioniUI.Colore colore;

        Genere(String nome, String stato, SezioniUI.Colore colore) {
            this.nome = nome;
            this.stato = stato;
            this.colore = colore;
        }

        /** Quello che si legge nella tabella: collegare le commissioni cambia i calcoli solo se si deducono. */
        String Stato() {
            return this == COMMISSIONI && DeduzioneCommissioni.Attiva() ? "Da collegare" : stato;
        }
    }

    /** @param prezzi per moneta: quante volte il prezzo non si è trovato, dalla data alla data */
    record DaSistemare(List<String[]> bonus, Principale_CommissioniCollegate.Esito commissioni, List<String[]> collegabili, List<Mancante> prezzi) {
        int Quanti(Genere g) {
            return switch (g) {
                case BONUS -> bonus.size();
                case COMMISSIONI -> collegabili.size();
                case PREZZI -> prezzi.stream().mapToInt(Mancante::volte).sum();
            };
        }

        /** Quante cose diverse ci sono. */
        int Voci() {
            int n = 0;
            for (Genere g : Genere.values()) if (Quanti(g) > 0) n++;
            return n;
        }

        String Effetto(Genere g) {
            return switch (g) {
                case BONUS -> bonus.isEmpty() ? "Non ce ne sono" : SezioniUI.ConSimbolo(RicompenseEarnDoppie.Valore(bonus)) + " contati due volte";
                case COMMISSIONI -> collegabili.isEmpty() ? "Non ce ne sono" : DeduzioneCommissioni.Attiva() ? "Può cambiare la plusvalenza" : "Nessun calcolo cambia";
                case PREZZI -> prezzi.isEmpty() ? "Non ce ne sono" : "Il programma non li richiede più";
            };
        }
    }

    /** @param simbolo come {@code rete} e {@code indirizzo}, com'è nella tabella */
    record Mancante(String moneta, String rete, int volte, String primo, String ultimo, String simbolo, String indirizzo) {
    }

    static DaSistemare DaSistemare() {
        List<String[]> collegabili = new ArrayList<>();
        Principale_CommissioniCollegate.Esito e = Principale_CommissioniCollegate.Prova(collegabili);
        return new DaSistemare(RicompenseEarnDoppie.Trova(Principale.MappaCryptoWallet), e, collegabili, PrezziMancanti());
    }

    /** I prezzi segnati come introvabili ({@code PrezziKO}), per moneta. */
    static List<Mancante> PrezziMancanti() {
        List<Mancante> l = new ArrayList<>();
        if (DatabaseH2.connectionPrezzi == null) return l;
        try (Statement s = DatabaseH2.connectionPrezzi.createStatement();
             ResultSet r = s.executeQuery("SELECT symbol, rete, address, COUNT(*), MIN(timestamp), MAX(timestamp) FROM PrezziKO GROUP BY symbol, rete, address ORDER BY COUNT(*) DESC, symbol")) {
            while (r.next()) {
                String nome = r.getString(1), indirizzo = r.getString(3);
                l.add(new Mancante(nome.isBlank() ? indirizzo.trim() : nome.trim(), r.getString(2), r.getInt(4), Giorno(r.getLong(5)), Giorno(r.getLong(6)), nome, indirizzo));
            }
        } catch (SQLException e) {
            LoggerGC.ScriviErrore(e);
        }
        return l;
    }

    /** Toglie il segno a questi prezzi: il programma li chiede di nuovo quando servono. @return quanti */
    static int Riprova(Collection<Mancante> quali) {
        int n = 0;
        try (PreparedStatement p = DatabaseH2.connectionPrezzi.prepareStatement(
                "DELETE FROM PrezziKO WHERE symbol = ? AND rete = ? AND address = ?")) {
            for (Mancante m : quali) {
                p.setString(1, m.simbolo);
                p.setString(2, m.rete);
                p.setString(3, m.indirizzo);
                n += p.executeUpdate();
                PrezziPoolDex.Dimentica(m.indirizzo, m.rete);
            }
        } catch (SQLException e) {
            LoggerGC.ScriviErrore(e);
        }
        return n;
    }

    private static String Giorno(long ms) {
        return LocalDate.ofInstant(java.time.Instant.ofEpochMilli(ms), java.time.ZoneId.of("Europe/Rome")).toString();
    }

    // ------------------------------------------------------------------------------------------------ spazio su disco

    record Peso(String nome, long pesa, String che) {
    }

    /** Che cosa occupa posto nella cartella di lavoro, dal più grande. Conta tutti i file: va chiamata fuori dall'EDT. */
    static List<Peso> Spazio() {
        String comune = VarStatiche.getCartellaComune(), profilo = VarStatiche.getCartellaProfilo();
        List<Peso> l = new ArrayList<>();
        l.add(new Peso("Prezzi in archivio", Pesa(comune + "prezzi.mv.db"), "Servono ai calcoli, e a non riscaricarli."));
        l.add(new Peso("Backup", Pesa(VarStatiche.getCartella_ArchivioBackup()), "Restano finché non li elimini tu, dalla pagina Backup e ripristino."));
        l.add(new Peso("Copie dei movimenti", Pesa(VarStatiche.getCartella_Backup()), "Il programma toglie da solo quelle più vecchie di sei mesi."));
        l.add(new Peso("Movimenti e impostazioni", Pesa(VarStatiche.getFile_CryptoWallet()) + Pesa(profilo + "movimenti.crypto.backup") + Pesa(profilo + "personale.mv.db") + Pesa(profilo + "database.mv.db"),
                "L'archivio vero e proprio."));
        l.add(new Peso("Dichiarazioni e documenti", Pesa(profilo + "Dichiarazioni") + Pesa(VarStatiche.getCartella_DocumentiFonte()), "I quadri preparati, e una copia dei file importati."));
        l.add(new Peso("Programmi per leggere gli exchange", Pesa(comune + "tools"), "Node e CCXT. Il programma li scarica da solo quando servono."));
        l.add(new Peso("Testi delle norme", Pesa(comune + "Normativa"), "Quelli della pagina Normative."));
        l.removeIf(p -> p.pesa == 0);
        l.sort(Comparator.comparing(Peso::pesa).reversed());
        return l;
    }

    private static long Pesa(String percorso) {
        Path p = Path.of(percorso);
        long[] n = {0};
        if (!Files.exists(p)) return 0;
        try {
            Files.walkFileTree(p, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                    n[0] += a.size();
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path f, IOException e) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            LoggerGC.ScriviErrore(e);
        }
        return n[0];
    }

    /** I due database che si compattano. */
    record Compattabile(DatabaseH2.StatoCompattazione prezzi, DatabaseH2.StatoCompattazione principale) {
        static Compattabile Leggi() {
            return new Compattabile(DatabaseH2.LeggiStatoCompattazione(DatabaseH2.connectionPrezzi), DatabaseH2.LeggiStatoCompattazione(DatabaseH2.connection));
        }

        long SiLibera() {
            return prezzi.SpazioRecuperabile() + principale.SpazioRecuperabile();
        }

        long Adesso() {
            return Math.max(0, prezzi.DimensioneFile) + Math.max(0, principale.DimensioneFile);
        }

        /** Sotto mezzo megabyte, o un ventesimo del totale, non vale l'attesa. */
        boolean Conviene() {
            return SiLibera() > Math.max(1 << 19, Adesso() / 20);
        }
    }

    // ------------------------------------------------------------------------------------------------ testi

    static String Numero(long n) {
        return Principale_SituazioneImport.Numero(n);
    }

    static String Righe(int n) {
        return n == 1 ? "1 riga" : Numero(n) + " righe";
    }

    /** {@code Kraken}, {@code Kraken e OKX}, {@code 5 wallet}, {@code tutti i wallet}. */
    static String Nomi(List<Wallet> scelti, int tutti) {
        if (scelti.size() == tutti && tutti > 1) return "Tutti i wallet";
        return scelti.size() > 2 ? scelti.size() + " wallet" : Congiungi(scelti.stream().map(PulizieUI::Nome).toList());
    }

    static String Congiungi(List<String> l) {
        return l.size() < 2 ? String.join("", l) : String.join(", ", l.subList(0, l.size() - 1)) + " e " + l.get(l.size() - 1);
    }

    /** Gli anni con almeno un movimento, dal più vecchio. */
    static List<Integer> Anni(Collection<String> date) {
        Set<Integer> s = new TreeSet<>();
        for (String d : date) if (d != null && d.length() >= 4 && d.substring(0, 4).chars().allMatch(Character::isDigit)) s.add(Integer.parseInt(d.substring(0, 4)));
        return new ArrayList<>(s);
    }

    /** Le voci che si trovano con <i>Vai a</i>. */
    static Map<String, String> Voci() {
        Map<String, String> m = new java.util.LinkedHashMap<>();
        m.put("Eliminare i movimenti di un wallet o di un periodo", "cancella transazioni crypto pulizia");
        m.put("Eliminare le righe della carta o del Fiat Wallet Crypto.com", "cancella card wallet cdc");
        m.put("Togliere i bonus Binance importati due volte", "ricompense earn doppie");
        m.put("Collegare le commissioni ai loro movimenti", "abbina fee");
        m.put("Riprovare i prezzi non trovati", "PrezziKO irrecuperabili");
        m.put("Compattare i database", "spazio su disco compattazione");
        m.put("Eliminare i movimenti di un elenco CSV", "cancella movimenti da un elenco csv id file");
        return m;
    }
}
