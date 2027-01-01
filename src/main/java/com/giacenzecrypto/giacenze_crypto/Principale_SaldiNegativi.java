package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.Function;

/**
 * La scheda <i>Verifica Saldi Negativi</i> senza Swing: per ogni token di cui un conto ha speso più di quanto aveva ricevuto, i movimenti con il
 * saldo dopo ognuno, il momento in cui va sotto zero, quanto manca, e quello che i movimenti dicono da soli. <b>Informativa</b>: non classifica
 * niente e non cambia nessun movimento.
 *
 * <p>Quali token elencare lo decide solo {@link Funzioni#ControllaSaldiNegativi}, che è anche il conteggio del pulsante <i>Errori</i>: qui si
 * aggiunge il dettaglio, e nascondere un arrotondamento o un token SCAM è una scelta della scheda che quel conteggio non vede.</p>
 */
final class Principale_SaldiNegativi {

    private Principale_SaldiNegativi() {
    }

    /** Senza un prezzo il valore non dice niente: sotto questa quantità quello che manca è comunque un arrotondamento. */
    static final BigDecimal QTA_INFINITESIMA = new BigDecimal("0.000001");
    /** Entro quante ore un'entrata successiva fa pensare a due movimenti registrati nell'ordine sbagliato. */
    static final int ORE_ORDINE = 24;

    // ------------------------------------------------------------------------------------------------ calcolo

    /**
     * Un movimento del conto con il saldo che lascia.
     *
     * @param ora data e ora dall'ID, {@code aaaa-mm-gg hh:mm:ss}
     * @param negativoPrima il saldo era già andato sotto zero prima di questo movimento
     * @param nelWallet quanta moneta ha tutto l'exchange o wallet dopo il movimento, {@code nelGruppo} e {@code inTutto} lo stesso per il gruppo
     *                  wallet e per l'archivio
     */
    record Passo(String id, String ora, String tipo, String categoria, BigDecimal qta, BigDecimal saldo, BigDecimal euro, boolean negativoPrima,
            BigDecimal nelWallet, BigDecimal nelGruppo, BigDecimal inTutto) {
    }

    /** Un altro conto che aveva della stessa moneta. */
    record Conto(String exchange, String sotto, BigDecimal qta) {
    }

    /** Un token andato sotto zero in un conto (exchange o wallet, e sotto-wallet). */
    static final class Serie {
        final String exchange, sotto, moneta, gruppo;
        final List<Passo> passi = new ArrayList<>();
        /** Gli altri conti con della moneta subito prima del movimento che porta sotto zero, prima quelli dello stesso wallet. */
        final List<Conto> altrove = new ArrayList<>();
        /** Il movimento che porta sotto zero. */
        int primo = -1;
        BigDecimal minimo = BigDecimal.ZERO;

        Serie(String exchange, String sotto, String moneta, String gruppo) {
            this.exchange = exchange;
            this.sotto = sotto;
            this.moneta = moneta;
            this.gruppo = gruppo;
        }

        String Chiave() {
            return exchange + ";" + sotto + ";" + moneta;
        }

        Passo Sotto() {
            return passi.get(primo);
        }

        BigDecimal Prima() {
            return Sotto().saldo().subtract(Sotto().qta());
        }

        BigDecimal Oggi() {
            return passi.get(passi.size() - 1).saldo();
        }

        boolean AncoraSotto() {
            return Oggi().signum() < 0;
        }

        BigDecimal Mancante() {
            return minimo.abs();
        }

        /** Il valore di quello che manca, al prezzo del movimento che porta sotto zero. {@code null} se quel movimento non ha un valore. */
        BigDecimal Valore() {
            Passo p = Sotto();
            return p.euro() == null || p.euro().signum() == 0 || p.qta().signum() == 0 ? null
                    : p.euro().abs().multiply(Mancante()).divide(p.qta().abs(), 2, RoundingMode.HALF_UP);
        }

        /** Il primo movimento che riporta il saldo a zero o sopra, {@code null} se non succede. */
        Passo Rientro() {
            for (int i = primo; i < passi.size(); i++) if (passi.get(i).saldo().signum() >= 0) return passi.get(i);
            return null;
        }

        long Uscite() {
            return passi.stream().filter(p -> p.saldo().signum() < 0 && p.qta().signum() < 0).count();
        }

        boolean SoloGiroconti() {
            return passi.stream().allMatch(p -> p.categoria().equals("TI"));
        }

        BigDecimal Somma(int segno) {
            return passi.stream().map(Passo::qta).filter(q -> q.signum() == segno).reduce(BigDecimal.ZERO, BigDecimal::add).abs();
        }

        boolean Scam() {
            return Funzioni.isSCAM(moneta);
        }

        boolean Pool() {
            return PoolInterne.IsSottoWalletPool(exchange, sotto);
        }

        /** Quello che manca è un arrotondamento: vale meno della soglia dei microsaldi, o senza un prezzo è una quantità infinitesima. */
        boolean Infinitesimo(Principale_GiacenzeaData_Microsaldi.Soglie soglie) {
            BigDecimal v = Valore();
            return soglie.IsMicro(Mancante().toPlainString(), v) || v == null && Mancante().compareTo(QTA_INFINITESIMA) < 0;
        }
    }

    private static BigDecimal Numero(String s) {
        BigDecimal v = s == null ? null : Funzioni.NumeroONull(s.trim());
        return v == null ? BigDecimal.ZERO : v;
    }

    private static String ContoDi(String exchange, String sotto) {
        return exchange.toLowerCase() + ";" + sotto.toLowerCase();
    }

    /**
     * I movimenti e i saldi dei token segnalati, in una passata sola. Come {@link Funzioni#ControllaSaldiNegativi} legge solo campi che il motore
     * delle plusvalenze non scrive, quindi si può chiamare fuori dall'EDT su una copia della collezione.
     *
     * @param movimenti tutti i movimenti, in ordine di ID
     * @param segnalati le chiavi {@code exchange;wallet;token} di {@link Funzioni#ControllaSaldiNegativi}
     * @param gruppoDi il gruppo wallet di un exchange
     */
    static List<Serie> Calcola(Collection<String[]> movimenti, List<String> segnalati, Function<String, String> gruppoDi) {
        Map<String, Serie> serie = new LinkedHashMap<>();
        Set<String> monete = new HashSet<>();
        Map<String, String> gruppi = new HashMap<>();
        for (String k : segnalati) {
            String[] x = k.split(";", 3);
            if (x.length < 3) continue;
            //come nel controllo, exchange e sotto-wallet non distinguono le maiuscole e il token sì
            serie.putIfAbsent(ContoDi(x[0], x[1]) + ";" + x[2], new Serie(x[0], x[1], x[2], gruppi.computeIfAbsent(x[0], gruppoDi)));
            monete.add(x[2]);
        }
        if (serie.isEmpty()) return new ArrayList<>();
        //moneta -> conto -> saldo, e il nome del conto come è scritto
        Map<String, Map<String, BigDecimal>> saldi = new HashMap<>();
        Map<String, String[]> nomi = new HashMap<>();
        Map<String, BigDecimal> nelWallet = new HashMap<>(), nelGruppo = new HashMap<>(), inTutto = new HashMap<>();
        for (String[] v : movimenti) {
            for (int g = 8; g <= 11; g += 3) {
                String moneta = v[g];
                if (moneta.isEmpty() || !monete.contains(moneta)) continue;
                BigDecimal q = Numero(v[g + 2]);
                String conto = ContoDi(v[3], v[4]);
                nomi.putIfAbsent(conto, new String[] {v[3], v[4]});
                BigDecimal saldo = saldi.computeIfAbsent(moneta, x -> new HashMap<>()).merge(conto, q, BigDecimal::add);
                BigDecimal w = nelWallet.merge(v[3].toLowerCase() + ";" + moneta, q, BigDecimal::add);
                BigDecimal gr = v[3].isEmpty() ? w : nelGruppo.merge(gruppi.computeIfAbsent(v[3], gruppoDi) + ";" + moneta, q, BigDecimal::add);
                BigDecimal t = inTutto.merge(moneta, q, BigDecimal::add);
                Serie s = serie.get(conto + ";" + moneta);
                if (s == null) continue;
                s.passi.add(new Passo(v[0], Ora(v), v[5], v[0].substring(v[0].lastIndexOf('_') + 1), q, saldo, Funzioni.NumeroONull(v[15]), s.minimo.signum() < 0, w, gr, t));
                if (saldo.signum() >= 0) continue;
                //l'elenco segnala solo le uscite: un'entrata che lascia il saldo sotto zero non è il momento in cui ci va
                if (s.primo < 0 && g == 8) {
                    s.primo = s.passi.size() - 1;
                    for (Map.Entry<String, BigDecimal> e : saldi.get(moneta).entrySet()) {
                        if (e.getValue().signum() > 0 && !e.getKey().equals(conto)) s.altrove.add(new Conto(nomi.get(e.getKey())[0], nomi.get(e.getKey())[1], e.getValue()));
                    }
                    s.altrove.sort(Comparator.comparing((Conto c) -> !c.exchange().equalsIgnoreCase(s.exchange)).thenComparing(Comparator.comparing(Conto::qta).reversed()));
                }
                s.minimo = s.minimo.min(saldo);
            }
        }
        List<Serie> l = new ArrayList<>(serie.values());
        l.removeIf(s -> s.primo < 0);
        l.sort(ORDINE);
        return l;
    }

    /** Prima quelli ancora sotto zero, poi dal valore più alto. Chi non ha un valore viene dopo gli altri. */
    static final Comparator<Serie> ORDINE = Comparator.comparing((Serie s) -> !s.AncoraSotto())
            .thenComparing(Serie::Valore, Comparator.nullsLast(Collections.reverseOrder())).thenComparing(Serie::Chiave);

    /** Data e ora al secondo dall'ID, quella del movimento se l'ID non ne ha una valida (vecchie rettifiche con 99 secondi). */
    private static String Ora(String[] v) {
        LocalDateTime t = Istante(v[0].split("_")[0]);
        return t == null ? v[1] + ":00" : t.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    private static LocalDateTime Istante(String cifre) {
        try {
            return LocalDateTime.parse(cifre, DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------------------------------------ che cosa dicono i movimenti

    /** Con che cosa si comincia, secondo il caso. */
    enum Azione {
        /** Il ripiego guidato delle pool interne: una rettifica non descriverebbe quello che la pool ha fatto. */
        POOL,
        /** L'uscita è registrata prima dell'entrata: si guarda la data del movimento. */
        MODIFICA,
        /** Una rettifica di giacenza. */
        CORREGGI
    }

    /** Minuti fra il movimento che porta sotto zero e quello che riporta su, {@code -1} se il saldo non è rientrato. */
    static long MinutiSotto(Serie s) {
        Passo r = s.Rientro();
        if (r == null) return -1;
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        try {
            return Math.max(0, Duration.between(LocalDateTime.parse(s.Sotto().ora(), f), LocalDateTime.parse(r.ora(), f)).toMinutes());
        } catch (DateTimeParseException e) {
            return -1;
        }
    }

    static boolean OrdineInvertito(Serie s) {
        long m = MinutiSotto(s);
        return m >= 0 && m < ORE_ORDINE * 60L;
    }

    static Azione DaDoveCominciare(Serie s) {
        return s.Pool() ? Azione.POOL : OrdineInvertito(s) ? Azione.MODIFICA : Azione.CORREGGI;
    }

    /** Una cosa che si vede nei movimenti: titolo e testo. */
    record Indizio(String titolo, String testo) {
    }

    private static final int CONTI_MOSTRATI = 4;

    /** Quello che i movimenti dicono da soli. Solo fatti, mai come classificare. */
    static List<Indizio> Indizi(Serie s) {
        List<Indizio> l = new ArrayList<>();
        Passo r = s.Rientro();
        long minuti = MinutiSotto(s);
        if (r != null && minuti >= 0) {
            l.add(new Indizio((r.saldo().signum() == 0 ? "Torna a zero " : "Torna sopra zero ") + Dopo(minuti), "Il " + Momento(r.ora()) + " entrano " + Quantita(r.qta()) + " " + NomiNFT.InRiga(s.moneta)
                    + " (" + Tipo(r.tipo()).toLowerCase(Locale.ROOT) + ")." + (OrdineInvertito(s) ? "\nL'uscita è registrata prima dell'entrata." : "")));
        }
        if (s.Pool()) l.add(new Indizio("È una pool interna dell'exchange", "La pool restituisce le monete in proporzioni diverse da quelle versate, perché ne scambia una parte.\n"
                + "Correggi la giacenza aggiunge una rettifica, che non corrisponde a quello che la pool ha fatto."));
        if (s.SoloGiroconti()) l.add(new Indizio("In questo conto ci sono solo giroconti", "Entrati " + Quantita(s.Somma(1)) + " " + NomiNFT.InRiga(s.moneta) + ", usciti " + Quantita(s.Somma(-1))
                + ".\nLa differenza non ha un movimento suo."));
        Conti(l, s, true);
        //gli altri wallet solo se non c'è altro da dire: una moneta diffusa sta quasi sempre anche altrove
        if (l.isEmpty()) Conti(l, s, false);
        if (l.isEmpty()) l.add(new Indizio("Nessun altro wallet ne aveva", "In quel momento nell'archivio non c'era altro " + NomiNFT.InRiga(s.moneta) + "."));
        return l;
    }

    private static void Conti(List<Indizio> l, Serie s, boolean stessoWallet) {
        List<Conto> c = s.altrove.stream().filter(x -> x.exchange().equalsIgnoreCase(s.exchange) == stessoWallet).toList();
        if (c.isEmpty()) return;
        StringJoiner t = new StringJoiner("\n");
        for (Conto x : c.subList(0, Math.min(CONTI_MOSTRATI, c.size()))) t.add(NomeConto(x.exchange(), x.sotto()) + ": " + Quantita(x.qta()) + " " + NomiNFT.InRiga(s.moneta));
        if (c.size() > CONTI_MOSTRATI) t.add("e altri " + (c.size() - CONTI_MOSTRATI) + " conti");
        String chi = stessoWallet ? "conto dello stesso wallet" : "wallet";
        l.add(new Indizio(c.size() == 1 ? "Un altro " + chi + " ne aveva" : "Altri " + (stessoWallet ? "conti dello stesso wallet" : "wallet") + " ne avevano", t.toString()));
    }

    private static String Dopo(long minuti) {
        return minuti == 0 ? "nello stesso minuto" : "dopo " + (minuti < 60 ? Quanti(minuti, "minuto", "minuti") : minuti < 2880 ? Quanti(minuti / 60, "ora", "ore") : Quanti(minuti / 1440, "giorno", "giorni"));
    }

    // ------------------------------------------------------------------------------------------------ testi

    static String Quanti(long n, String uno, String tanti) {
        return n + " " + (n == 1 ? uno : tanti);
    }

    static String Quantita(BigDecimal q) {
        return Principale_RW_Vista.Quantita(q.toPlainString());
    }

    /** Euro interi, con i centesimi sotto un euro. */
    static String Euro(BigDecimal b) {
        return b == null ? "n.d." : b.compareTo(BigDecimal.ONE) < 0 ? SezioniUI.ConSimbolo(b) : Principale_ISEE.euro(b) + " €";
    }

    /** {@code VENDITA CRYPTO} come si legge: {@code Vendita crypto}. */
    static String Tipo(String campo5) {
        String t = campo5 == null ? "" : campo5.trim();
        return t.length() > 1 && t.equals(t.toUpperCase(Locale.ROOT)) ? t.charAt(0) + t.substring(1).toLowerCase(Locale.ROOT) : t;
    }

    /** {@code 04/11/2025 10:00} da {@code 2025-11-04 10:00:00}. */
    static String Momento(String ora) {
        return FunzioniDate.DataItaliana(ora.length() > 16 ? ora.substring(0, 16) : ora);
    }

    static String Giorno(String ora) {
        return FunzioniDate.DataItaliana(ora.substring(0, Math.min(10, ora.length())));
    }

    private static boolean OnChain(String exchange) {
        return !Principale_DepositiPrelievi_Vista.WalletCorto(exchange).equals(exchange);
    }

    /** I sotto-wallet che non aggiungono niente al nome del wallet. */
    private static boolean SottoPrincipale(String sotto) {
        return sotto.isBlank() || sotto.equalsIgnoreCase("Wallet") || sotto.equalsIgnoreCase("Principale");
    }

    /**
     * L'exchange com'è, per un indirizzo on-chain il nome del suo gruppo wallet.
     *
     * @param aliasDi il nome che l'utente ha dato a un gruppo wallet
     */
    static String Wallet(Serie s, Function<String, String> aliasDi) {
        return OnChain(s.exchange) && s.gruppo != null ? aliasDi.apply(s.gruppo) : s.exchange;
    }

    /** Il sotto-wallet, per un indirizzo on-chain anche l'indirizzo accorciato. */
    static String Conto(Serie s) {
        if (!OnChain(s.exchange)) return s.sotto;
        return Principale_DepositiPrelievi_Vista.WalletCorto(s.exchange) + (SottoPrincipale(s.sotto) ? "" : ", " + s.sotto);
    }

    private static String NomeConto(String exchange, String sotto) {
        return Principale_DepositiPrelievi_Vista.WalletCorto(exchange) + (SottoPrincipale(sotto) ? "" : ", " + sotto);
    }

    static Principale_RT_Vista.StatoAnno Stato(Serie s) {
        return s.AncoraSotto() ? new Principale_RT_Vista.StatoAnno("Ancora sotto zero", SezioniUI.Colore.ROSSO, "")
                : new Principale_RT_Vista.StatoAnno("Rientrato", SezioniUI.Colore.ARANCIO, "Il saldo è tornato a zero o sopra");
    }

    static final String VA_SOTTO = "Va sotto zero", SOTTO = "Sotto zero";

    static String Segnalazione(Serie s, int passo) {
        return passo == s.primo ? VA_SOTTO : s.passi.get(passo).saldo().signum() < 0 ? SOTTO : "";
    }

    static String NotaMovimenti(Serie s) {
        return Quanti(s.passi.size(), "movimento", "movimenti") + ", " + Quanti(s.Uscite(), "uscita", "uscite") + " sotto zero, saldo di oggi " + Quantita(s.Oggi());
    }

    /**
     * La riga della tabella dei movimenti. Le prime tredici colonne sono quelle che
     * {@link Principale_GiacenzeaData#GiacenzeaData_Funzione_SistemaQta} legge per posizione (moneta 2, quantità 5, giacenza 7, ID 8, saldi
     * negativi prima 9): non si spostano.
     */
    static Object[] Riga(Serie s, int passo) {
        Passo p = s.passi.get(passo);
        return new Object[] {p.ora(), s.exchange + " (" + s.sotto + ")", s.moneta, "", p.tipo(), p.qta().toPlainString(), p.euro() == null ? "" : p.euro().toPlainString(),
            p.saldo().stripTrailingZeros().toPlainString(), p.id(), p.negativoPrima() ? "S" : "", p.nelWallet().stripTrailingZeros().toPlainString(),
            p.nelGruppo().stripTrailingZeros().toPlainString(), p.inTutto().stripTrailingZeros().toPlainString(), Segnalazione(s, passo)};
    }
}
