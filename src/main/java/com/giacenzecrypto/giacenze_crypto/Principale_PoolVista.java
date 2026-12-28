package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.Genere;
import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.Operazione;
import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.Posizione;
import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.Problema;
import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.Quadro;
import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.Tipo;
import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.TipoOperazione;
import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.Token;
import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.TokenVisto;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Che cosa racconta la scheda <i>Pool di liquidità</i> ({@link GUI_PoolLiquidita_Pannello}) di quello che calcola {@link Principale_PoolLiquidita}: com'è
 * andata ogni posizione, il confronto col tenere ferme le monete, la plusvalenza a parte, che cosa non torna, e che cosa cambia segnando un token di una
 * pool. Senza Swing. <b>Nessuna regola propria</b>: i numeri vengono dal quadro e dal motore, qui si leggono soltanto. I testi dicono fatti ed effetti, mai
 * come trattare un caso.
 */
final class Principale_PoolVista {

    private Principale_PoolVista() {
    }

    // ------------------------------------------------------------------------------------------------ dati

    /** Quello che la scheda può fare per un problema. */
    enum Azione {
        CLASSIFICA, SCRIVI_PREZZO, GUARDA
    }

    /**
     * Una cosa da controllare.
     *
     * @param che che cosa non torna, in poche parole
     * @param effetto che cosa comporta per i numeri della scheda
     */
    record Controllo(Problema problema, String che, String effetto, List<Fatto> fatti, Azione azione) {
        /** Una riga può avere due problemi: l'ID da solo non basta a ritrovarla. */
        String Chiave() {
            return problema.Id() + "|" + problema.Genere();
        }
    }

    /**
     * @param nomi l'exchange o il nome del gruppo wallet e la rete, per ogni {@code [3]}
     * @param rilevanti gli ID delle righe che il motore ha contato come cessioni
     */
    record Vista(Quadro quadro, List<Controllo> controlli, Map<String, String> nomi, Set<String> rilevanti) {

        boolean Vuota() {
            return quadro.Posizioni().isEmpty() && quadro.Problemi().isEmpty() && quadro.Token().isEmpty();
        }

        /** Le aperte dall'ultima aperta, le chiuse dall'ultima chiusa. */
        List<Posizione> Posizioni(boolean aperte) {
            List<Posizione> l = new ArrayList<>(quadro.Posizioni().stream().filter(p -> p.Aperta == aperte).toList());
            l.sort(Comparator.comparing((Posizione p) -> aperte ? p.PrimoId : p.IdChiusura, String.CASE_INSENSITIVE_ORDER).reversed());
            return l;
        }

        Posizione Posizione(String chiave) {
            return quadro.Posizioni().stream().filter(p -> p.Chiave().equals(chiave)).findFirst().orElse(null);
        }

        /** Il primo problema di questo genere della posizione, {@code null} se non c'è. */
        Problema Problema(Posizione p, Genere g) {
            return quadro.Problemi().stream().filter(x -> x.Posizione() == p && x.Genere() == g).findFirst().orElse(null);
        }

        /** Gli anni in cui si è chiusa almeno una posizione, dal più recente. */
        List<String> Anni() {
            return Posizioni(false).stream().map(Principale_PoolVista::AnnoChiusura).distinct().sorted(Comparator.reverseOrder()).toList();
        }

        /** Dove sta la posizione: il primo wallet e quanti altri ne ha attraversati. */
        String Dove(Posizione p) {
            List<String> w = new ArrayList<>(p.Wallet);
            if (w.isEmpty()) return "";
            String primo = nomi.getOrDefault(w.get(0), w.get(0));
            return w.size() == 1 ? primo : primo + (w.size() == 2 ? " e un altro" : " e altri " + (w.size() - 1));
        }

        /** Tutti i wallet della posizione, per il suggerimento. */
        String DoveTutti(Posizione p) {
            return p.Wallet.stream().map(w -> nomi.getOrDefault(w, w)).collect(Collectors.joining(", "));
        }

        /**
         * Le altre volte nella stessa pool, compresa questa, dalla prima: lo stesso token, o per gli NFT (che sono uno per posizione) la stessa pool. Vuota se
         * questa è l'unica.
         */
        List<Posizione> StessaPool(Posizione p) {
            List<Posizione> l = new ArrayList<>();
            for (Posizione x : quadro.Posizioni()) {
                boolean stessa = x == p || x.Identita.equals(p.Identita) || p.Tipo == Tipo.NFT && x.Tipo == Tipo.NFT && x.Nome.equals(p.Nome) && !Collections.disjoint(x.Pool, p.Pool);
                if (stessa) l.add(x);
            }
            if (l.size() < 2) return List.of();
            l.sort(Comparator.comparing((Posizione x) -> x.PrimoId, String.CASE_INSENSITIVE_ORDER));
            return l;
        }
    }

    static String AnnoChiusura(Posizione p) {
        return p.Chiusura.length() < 4 ? "" : p.Chiusura.substring(0, 4);
    }

    static BigDecimal Centesimi(BigDecimal b) {
        return b == null ? null : b.setScale(2, RoundingMode.HALF_UP);
    }

    /** La somma dei valori che ci sono, ognuno al centesimo come si legge: chi non ce l'ha non conta. */
    static BigDecimal Somma(Collection<Posizione> l, Function<Posizione, BigDecimal> che) {
        BigDecimal t = BigDecimal.ZERO;
        for (Posizione p : l) {
            BigDecimal b = Centesimi(che.apply(p));
            if (b != null) t = t.add(b);
        }
        return t;
    }

    /** Quello che è già tornato: i token ritirati e le commissioni raccolte. */
    static BigDecimal Ripreso(Posizione p) {
        return p.Ritirato.add(p.Commissioni);
    }

    // ------------------------------------------------------------------------------------------------ calcolo

    /** La vista dell'archivio aperto. */
    static Vista Calcola() {
        return Calcola(Principale_PoolLiquidita.Calcola(), Principale.MappaCryptoWallet, w -> DatabaseH2.Pers_GruppoWallet_Leggi(w, true), Calcoli_ISEE::aliasDi);
    }

    /**
     * @param perId le righe dei movimenti
     * @param gruppoDi il gruppo wallet di un wallet
     * @param aliasDi il nome che l'utente ha dato a un gruppo wallet
     */
    static Vista Calcola(Quadro q, Map<String, String[]> perId, Function<String, String> gruppoDi, Function<String, String> aliasDi) {
        Set<String> wallet = new LinkedHashSet<>(), rilevanti = new HashSet<>();
        for (Posizione p : q.Posizioni()) {
            wallet.addAll(p.Wallet);
            for (Operazione o : p.Operazioni) {
                for (String id : o.Ids) {
                    String[] v = perId.get(id);
                    if (v != null && v.length > 33 && "S".equals(v[33])) rilevanti.add(id);
                }
            }
        }
        for (Problema x : q.Problemi()) {
            String[] v = perId.get(x.Id());
            if (v != null) wallet.add(Principale_PoolLiquidita.T(v[3]));
        }
        List<Controllo> controlli = new ArrayList<>();
        for (Problema x : q.Problemi()) controlli.add(Controllo(x));
        controlli.sort(Comparator.comparing((Controllo c) -> c.problema().Id(), String.CASE_INSENSITIVE_ORDER).reversed());
        return new Vista(q, controlli, Principale_SituazioneImport.NomiDi(wallet, gruppoDi, aliasDi), rilevanti);
    }

    // ------------------------------------------------------------------------------------------------ come si scrive

    static String Euro(BigDecimal b) {
        return b == null ? "n.d." : SezioniUI.ConSimbolo(b);
    }

    /** L'importo con il segno anche quando è positivo. */
    static String ConSegno(BigDecimal b) {
        return b == null ? "n.d." : (b.setScale(2, RoundingMode.HALF_UP).signum() > 0 ? "+" : "") + SezioniUI.ConSimbolo(b);
    }

    static String Giorno(String data) {
        return FunzioniDate.DataItaliana(data.length() > 10 ? data.substring(0, 10) : data);
    }

    /** Il token come si legge: senza l'indirizzo, e un NFT solo con il suo numero. */
    static String NomeToken(String simbolo) {
        String s = TokenPool.SimboloBase(simbolo);
        int i = s.indexOf(" (");
        return s.startsWith("#") && i > 0 ? s.substring(0, i) : s;
    }

    private static String Monete(Map<String, Token> m) {
        return m.values().stream().filter(t -> !"NFT".equalsIgnoreCase(t.Tipo)).map(t -> Principale_PrestitiVista.QtaBreve(t.Qta, NomeToken(t.Simbolo))).collect(Collectors.joining(" + "));
    }

    /** Quello che dà l'operazione. L'NFT della posizione non si scrive: c'è già nel titolo. */
    static String Dato(Operazione o) {
        return Monete(o.Dati);
    }

    static String Ricevuto(Operazione o) {
        return Monete(o.Ricevuti);
    }

    static String Cosa(Operazione o) {
        return switch (o.Tipo) {
            case APERTURA -> "Apri la posizione";
            case VERSAMENTO -> "Versi ancora";
            case RITIRO -> "Ritiri una parte";
            case CHIUSURA -> "Chiudi la posizione";
            case COMMISSIONI -> "Incassi le commissioni";
            case RICOMPENSA -> "Ricevi un premio";
            case ENTRATA -> "Entra il token della pool";
            case USCITA -> "Esce il token della pool";
            case SCAMBIO_POOL -> "La pool scambia";
        };
    }

    /** Da quale protocollo viene, quando si sa. */
    static String Famiglia(Posizione p) {
        if (p.Tipo == Tipo.INTERNA) return "Pool interna";
        if (p.Tipo == Tipo.LP) return "Token LP o vault";
        String n = p.NomeEsteso.toLowerCase(Locale.ROOT);
        if (p.Token.startsWith("OWP") || n.startsWith("orca")) return "Orca";
        for (String x : new String[] {"Uniswap V3", "Pancake V3", "SushiSwap V3", "Slipstream"}) if (n.startsWith(x.toLowerCase(Locale.ROOT))) return x;
        return "Posizione NFT";
    }

    /** La pool in breve, per i titoli: senza il token fra parentesi. */
    static String NomeBreve(Posizione p) {
        String t = " (" + TokenPool.SimboloBase(p.Token) + ")";
        return p.Nome.endsWith(t) ? p.Nome.substring(0, p.Nome.length() - t.length()) : NomeToken(p.Nome);
    }

    private static LocalDate Del(String data) {
        return LocalDate.parse(data.substring(0, 10));
    }

    static long Giorni(Posizione p, LocalDate oggi) {
        return Math.max(0, ChronoUnit.DAYS.between(Del(p.Apertura), p.Aperta ? oggi : Del(p.Chiusura)));
    }

    /** Per quanto è stata aperta, in giorni, mesi o anni. */
    static String Durata(Posizione p, LocalDate oggi) {
        long g = Giorni(p, oggi);
        if (g == 0) return "un giorno";
        if (g < 60) return g == 1 ? "un giorno" : g + " giorni";
        return g < 730 ? Math.round(g / 30.44) + " mesi" : Math.round(g / 365.25) + " anni";
    }

    /** Il risultato in percentuale del versato, vuoto se non si può dire. */
    static String Percento(Posizione p) {
        BigDecimal x = PercentoDi(p);
        return x == null ? "" : (x.signum() > 0 ? "+" : "") + x.toPlainString().replace('.', ',') + "%";
    }

    /** Con un decimale, {@code null} se non si può dire. */
    static BigDecimal PercentoDi(Posizione p) {
        BigDecimal r = p.Risultato();
        return r == null || p.Versato.signum() <= 0 ? null : r.multiply(new BigDecimal(100)).divide(p.Versato, 1, RoundingMode.HALF_UP);
    }

    private static String Elenco(Collection<String> l) {
        return l.stream().map(Principale_PoolVista::NomeToken).distinct().collect(Collectors.joining(", "));
    }

    // ------------------------------------------------------------------------------------------------ lo stato

    static StatoAnno Stato(Vista vista, Posizione p) {
        if (vista.Problema(p, Genere.USCITA_DA_CLASSIFICARE) != null) return new StatoAnno("Da classificare", Colore.ARANCIO, "Il token della pool è uscito con un prelievo da classificare");
        if (p.ValoriMancanti) return new StatoAnno("Manca un prezzo", Colore.ARANCIO, "Una riga della posizione non ha un prezzo");
        if (vista.Problema(p, Genere.TROPPO_RITIRATO) != null) return new StatoAnno("Manca una parte", Colore.ARANCIO, "Esce più token della pool di quanto ne è entrato");
        if (p.Aperta) return p.Valutata && p.ValoreAttuale == null ? new StatoAnno("Senza prezzo di oggi", Colore.GRIGIO, "Il token della pool non ha un prezzo di oggi") : new StatoAnno("Aperta", Colore.BLU, "");
        int segno = p.Risultato().setScale(2, RoundingMode.HALF_UP).signum();
        return segno > 0 ? new StatoAnno("Chiusa in guadagno", Colore.VERDE, "") : segno < 0 ? new StatoAnno("Chiusa in perdita", Colore.ROSSO, "") : new StatoAnno("Chiusa in pari", Colore.GRIGIO, "");
    }

    // ------------------------------------------------------------------------------------------------ com'è andata

    /**
     * Una riga di un conto che si legge dall'alto in basso.
     *
     * @param importo {@code null} per n.d.
     */
    record Voce(String nome, BigDecimal importo) {
    }

    /** Il conto che porta al risultato, che è la somma delle altre voci: chi non c'entra non compare. L'ultima voce è il risultato. */
    static List<Voce> Conto(Posizione p) {
        List<Voce> l = new ArrayList<>();
        l.add(new Voce("Hai versato", p.Versato.negate()));
        if (p.Ritirato.signum() != 0) l.add(new Voce("Hai ritirato", p.Ritirato));
        if (p.Commissioni.signum() != 0) l.add(new Voce("Commissioni incassate", p.Commissioni));
        if (p.Aperta) l.add(new Voce("Vale oggi", p.ValoreAttuale));
        if (p.CostiRete.signum() != 0) l.add(new Voce("Costi di rete", p.CostiRete.negate()));
        l.add(new Voce("Risultato", p.Risultato()));
        return l;
    }

    /** Che cosa sapere del conto, vuoto se si legge da solo. Una frase per riga. */
    static String NotaConto(Posizione p) {
        List<String> l = new ArrayList<>();
        if (p.ValoriMancanti) {
            l.add("Una riga non ha un prezzo e qui conta zero.");
            l.add("Finché manca il risultato non si può dire.");
        } else if (p.Aperta && !p.Valutata) {
            l.add("Lettura dei prezzi in corso.");
        } else if (p.Aperta && p.ValoreAttuale == null) {
            l.add(p.Tipo == Tipo.INTERNA ? "Senza un prezzo di oggi per " + Elenco(p.MoneteSenzaPrezzo) + "." : "Il token di questa pool non ha un prezzo di oggi.");
        }
        if (p.Aperta && p.Tipo == Tipo.INTERNA && p.ValoreAttuale != null) l.add("Vale oggi è una stima: le monete versate e non ritirate, senza gli scambi che la pool ha fatto intanto.");
        if (p.Ricompense.signum() != 0) l.add("Hai anche ricevuto premi nel token della pool per " + Euro(p.Ricompense) + ": contano quando escono.");
        if (p.CommissioniLette.signum() > 0) {
            l.add("Le commissioni sono lette dalla blockchain per " + Euro(p.CommissioniLette) + ".");
            l.add("Nei movimenti sono ancora dentro l'importo ritirato, il risultato è lo stesso.");
        }
        if (!p.NotaCommissioniLette.isEmpty()) l.add(p.NotaCommissioniLette);
        return FunzioniDate.DataItaliana(String.join("\n", l));
    }

    /** Con che prezzi è valutata una posizione aperta, vuoto se non c'è un valore. */
    static String Prezzi(Posizione p) {
        return !p.Aperta || p.ValoreAttuale == null ? "" : p.PrezziUsati.isEmpty() ? "Con l'ultimo prezzo salvato." : p.PrezziUsati;
    }

    // ------------------------------------------------------------------------------------------------ il confronto col tenere

    /**
     * La pool contro le stesse monete tenute ferme, tutto ai prezzi dello stesso giorno.
     *
     * @param pool ritirato, valore di oggi e commissioni, meno i costi di rete
     */
    record Confronto(BigDecimal pool, BigDecimal ferme, BigDecimal differenza) {
        /** La frase da leggere al posto dei numeri. */
        String Esito() {
            int segno = differenza.setScale(2, RoundingMode.HALF_UP).signum();
            return segno == 0 ? "Sarebbe stato lo stesso." : "La pool ha reso " + Euro(differenza.abs()) + (segno > 0 ? " in più." : " in meno.");
        }
    }

    /** {@code null} se non si può fare: il motivo lo dice {@link #SenzaConfronto}. */
    static Confronto Confronto(Posizione p) {
        BigDecimal d = p.RispettoAlTenere();
        return d == null ? null : new Confronto(p.ValoreConLaPool(), p.ValoreTenuti, d);
    }

    static String QuandoConfronto(Posizione p) {
        return "Ai prezzi " + (p.Aperta ? "di oggi" : "del " + Giorno(p.Chiusura)) + (p.CostiRete.signum() == 0 ? ", commissioni comprese." : ", commissioni e costi di rete compresi.");
    }

    static String SenzaConfronto(Vista vista, Posizione p) {
        if (p.SenzaContropartita) {
            Problema x = vista.Problema(p, Genere.USCITA_DA_CLASSIFICARE);
            return x != null ? "Il confronto si può fare quando il prelievo del " + Giorno(x.Data()) + " è classificato."
                    : "Il token della pool è entrato o uscito da solo, senza le monete.\nNon si sa quali avresti tenuto ferme.";
        }
        if (!p.Valutata) return "Lettura dei prezzi in corso.";
        return "Per il confronto serve il prezzo " + (p.Aperta ? "di oggi" : "del " + Giorno(p.Chiusura)) + " di " + Elenco(p.MoneteSenzaPrezzo) + ".";
    }

    // ------------------------------------------------------------------------------------------------ per il fisco

    /** Le plusvalenze scritte dal calcolo sulle righe della posizione, per anno. Vuota se non ce ne sono. */
    static TreeMap<String, BigDecimal> Plusvalenze(Posizione p) {
        TreeMap<String, BigDecimal> m = new TreeMap<>();
        for (Operazione o : p.Operazioni) if (o.Plusvalenza.signum() != 0) m.merge(o.Data.substring(0, 4), o.Plusvalenza, BigDecimal::add);
        return m;
    }

    static String SpiegaPlusvalenza(Vista vista, Posizione p) {
        if (!Plusvalenze(p).isEmpty()) return "Parte dal costo di carico delle monete, non da quanto valevano quando le hai versate.\nPer questo è diversa dal risultato, e i due numeri non si sommano.";
        String niente = "Nessuna plusvalenza dai movimenti di questa posizione.";
        boolean passa = p.Tipo == Tipo.LP && !p.SenzaContropartita && p.Operazioni.stream().allMatch(o -> o.Ids.stream().noneMatch(vista.rilevanti()::contains));
        return passa ? niente + "\nIl costo di carico passa dalle monete versate al token della pool" + (p.Aperta ? "." : ", e poi a quelle ritirate.") : niente;
    }

    // ------------------------------------------------------------------------------------------------ che cosa non torna

    private static Controllo Controllo(Problema x) {
        String pool = x.Posizione() == null ? "" : x.Posizione().Nome;
        return switch (x.Genere()) {
            case USCITA_DA_CLASSIFICARE -> new Controllo(x, "Prelievo da classificare", "Conta come ritiro, il confronto non si può fare", List.of(
                    new Fatto("Non si sa dove è andato il token", "Può essere un ritiro delle monete, o un trasferimento in un altro wallet tuo.\nPer adesso conta come un ritiro, al valore di quel giorno.")), Azione.CLASSIFICA);
            case ENTRATA_SENZA_MONETE -> new Controllo(x, "Token entrato da solo", "Conta al valore di quel giorno, il confronto non si può fare", List.of(
                    new Fatto("Non si sa da dove arriva il token", "Non c'è il movimento con le monete versate.\nPer adesso conta come versato quanto valeva quel giorno.")), Azione.CLASSIFICA);
            case DA_CLASSIFICARE -> new Controllo(x, x.Id().endsWith("_DC") ? "Deposito da classificare" : "Prelievo da classificare", "Manca dal risultato della posizione", List.of(
                    new Fatto("Arriva dalla pool di " + pool, x.Id().endsWith("_DC") ? "Può essere un ritiro o una raccolta di commissioni." : "Può essere un versamento nella posizione.")), Azione.CLASSIFICA);
            case COMMISSIONI_SENZA_POSIZIONE -> new Controllo(x, "Commissioni senza posizione", "Restano fuori dal risultato delle pool", List.of(
                    new Fatto("Non si sa di quale posizione sono", "Su quella pool non risulta nessuna tua posizione aperta quel giorno, o ce n'è più di una."),
                    new Fatto("Le plusvalenze non cambiano", "Il movimento è già contato come premio. Manca solo da questa scheda.")), Azione.GUARDA);
            case MONETE_INTERNA -> new Controllo(x, "Operazione non riconosciuta", "Resta fuori dal risultato delle pool", List.of(
                    new Fatto("Non ha due monete", "Una pool interna si riconosce da due monete mosse nello stesso secondo.\nQui non sono due.")), Azione.GUARDA);
            case RITIRO_SENZA_VERSAMENTI -> new Controllo(x, "Ritiro senza versamenti", "Resta fuori dal risultato delle pool", List.of(
                    new Fatto("I versamenti non risultano", "Nei movimenti importati non c'è quando le monete sono entrate in questa pool.")), Azione.GUARDA);
            case TROPPO_RITIRATO -> new Controllo(x, "Ritirato più di quanto versato", "Il risultato conta solo i movimenti che ci sono", List.of(
                    new Fatto("Manca una parte della storia", "Dalla posizione esce più token di quanto ne risulta entrato.\nUn'importazione o un movimento non c'è.")), Azione.GUARDA);
            case SENZA_PREZZO -> new Controllo(x, "Riga senza prezzo", "Il risultato non si può dire", List.of(
                    new Fatto("Il movimento non ha un valore", "Il programma non ha trovato un prezzo, e finché manca conterebbe zero."),
                    new Fatto("Scrivere il prezzo cambia il movimento", "Può cambiare anche le plusvalenze.")), Azione.SCRIVI_PREZZO);
        };
    }

    /** I problemi di una posizione, da mostrare nella sua scheda. */
    static List<Controllo> Di(Vista vista, Posizione p) {
        return vista.controlli().stream().filter(c -> c.problema().Posizione() == p).toList();
    }

    // ------------------------------------------------------------------------------------------------ i token

    /** Chi dice se un token è di una pool. */
    static String ChiLoDice(TokenVisto t) {
        return t.AMano() ? "Tu" : t.Motivo().startsWith("Nome che") ? "Il nome" + t.Motivo().substring(8) : t.Motivo().startsWith("Simbolo che") ? "Il simbolo" + t.Motivo().substring(11) : t.Motivo();
    }

    static int PosizioniDi(Quadro q, String chiave) {
        return (int) q.Posizioni().stream().filter(p -> p.Identita.equals("LP|" + chiave)).count();
    }

    /** Un token dei movimenti che né le regole né l'utente hanno detto di una pool. */
    record AltroToken(String chiave, String simbolo, String nome, String rete, String indirizzo, int movimenti) {
    }

    /** I token fra cui sceglierne uno da segnare: niente NFT e FIAT, che una pool fungibile non può essere, né quelli già riconosciuti. */
    static List<AltroToken> AltriToken(Collection<String[]> movimenti, Quadro q) {
        Set<String> gia = q.Token().stream().map(TokenVisto::Chiave).collect(Collectors.toSet());
        Map<String, AltroToken> m = new HashMap<>();
        for (String[] v : movimenti) {
            if (v == null || v.length <= 34) continue;
            for (int g = 0; g < 2; g++) {
                String s = Principale_PoolLiquidita.T(g == 0 ? v[8] : v[11]);
                if (s.isEmpty() || !Principale_PoolLiquidita.T(g == 0 ? v[9] : v[12]).equalsIgnoreCase("Crypto")) continue;
                String a = Principale_PoolLiquidita.T(g == 0 ? v[26] : v[28]), n = Principale_PoolLiquidita.T(g == 0 ? v[25] : v[27]), r = Principale_PoolLiquidita.Rete(v), k = TokenPool.Chiave(s, a, "");
                if (gia.contains(k)) continue;
                AltroToken x = m.get(k);
                m.put(k, x == null ? new AltroToken(k, s, n, r, a, 1) : new AltroToken(k, x.simbolo, x.nome.isEmpty() ? n : x.nome, x.rete.isEmpty() ? r : x.rete, x.indirizzo.isEmpty() ? a : x.indirizzo, x.movimenti + 1));
            }
        }
        List<AltroToken> l = new ArrayList<>(m.values());
        l.sort(Comparator.comparing(AltroToken::simbolo, String.CASE_INSENSITIVE_ORDER).thenComparing(AltroToken::chiave));
        return l;
    }

    /** Che cosa comparirebbe e che cosa sparirebbe con una scelta diversa su un token. */
    record Prova(List<Posizione> compaiono, List<Posizione> spariscono) {
    }

    /**
     * Rifà il quadro con la scelta sul token, senza scrivere niente, e lo confronta con quello di adesso.
     *
     * @param scelta {@link TokenPool#SI}, {@link TokenPool#NO} o {@code null} per le sole regole
     */
    static Prova Prova(Quadro adesso, String chiave, String scelta) {
        Map<String, String> scelte = new HashMap<>(TokenPool.Scelte.get());
        if (scelta == null) scelte.remove(chiave);
        else scelte.put(chiave, scelta);
        return Confronta(adesso, Principale_PoolLiquidita.Calcola(new TokenPool.Riconoscitore(scelte, TokenPool.Regole())));
    }

    static Prova Confronta(Quadro prima, Quadro dopo) {
        Set<String> a = prima.Posizioni().stream().map(Posizione::Chiave).collect(Collectors.toSet()), b = dopo.Posizioni().stream().map(Posizione::Chiave).collect(Collectors.toSet());
        return new Prova(dopo.Posizioni().stream().filter(p -> !a.contains(p.Chiave())).toList(), prima.Posizioni().stream().filter(p -> !b.contains(p.Chiave())).toList());
    }

    static List<Fatto> Fatti(Prova x) {
        List<Fatto> l = new ArrayList<>();
        if (!x.compaiono().isEmpty()) l.add(new Fatto(x.compaiono().size() == 1 ? "Compare una posizione" : "Compaiono " + x.compaiono().size() + " posizioni", Quali(x.compaiono())));
        if (!x.spariscono().isEmpty()) l.add(new Fatto(x.spariscono().size() == 1 ? "Sparisce una posizione" : "Spariscono " + x.spariscono().size() + " posizioni", Quali(x.spariscono())));
        if (l.isEmpty()) l.add(new Fatto("Le posizioni restano le stesse", "Nei movimenti questo token non apre nessuna posizione."));
        l.add(new Fatto("Le plusvalenze non cambiano", "La scelta vale solo per questa scheda."));
        return l;
    }

    private static String Quali(List<Posizione> l) {
        List<String> r = new ArrayList<>();
        for (Posizione p : l.subList(0, Math.min(3, l.size()))) {
            r.add(p.Nome + ", dal " + Giorno(p.Apertura) + (p.Aperta ? ", ancora aperta" : " al " + Giorno(p.Chiusura)) + ", versato " + Euro(p.Versato)
                    + (p.Risultato() == null ? "." : ", risultato " + ConSegno(p.Risultato()) + "."));
        }
        if (l.size() > 3) r.add("E altre " + (l.size() - 3) + ".");
        return String.join("\n", r);
    }

    // ------------------------------------------------------------------------------------------------ i filtri

    /** La posizione risponde alla ricerca: pool, token, wallet, rete o monete. */
    static boolean Trova(Vista vista, Posizione p, String cerca) {
        if (cerca == null || cerca.isBlank()) return true;
        String dove = String.join(" ", p.Nome, p.Token, p.NomeEsteso, p.Rete, vista.DoveTutti(p), Famiglia(p), p.TokenVersati.values().stream().map(t -> t.Simbolo).collect(Collectors.joining(" ")),
                p.TokenRitirati.values().stream().map(t -> t.Simbolo).collect(Collectors.joining(" "))).toLowerCase(Locale.ROOT);
        for (String x : cerca.trim().toLowerCase(Locale.ROOT).split("\\s+")) if (!dove.contains(x)) return false;
        return true;
    }

    /** Il token con cui trovare le righe della posizione in Transazioni, {@code null} se le righe lo scrivono in modi diversi o non ce l'hanno. */
    static String TokenDeiMovimenti(Posizione p) {
        if (p.Tipo == Tipo.INTERNA) return null;
        Set<String> s = new HashSet<>();
        for (Operazione o : p.Operazioni) {
            if (o.Tipo == TipoOperazione.COMMISSIONI) continue;
            for (Map<String, Token> m : List.of(o.Dati, o.Ricevuti)) for (Token t : m.values()) if (Stesso(p, t)) s.add(t.Simbolo);
        }
        return s.size() == 1 ? s.iterator().next() : null;
    }

    private static boolean Stesso(Posizione p, Token t) {
        return p.Tipo == Tipo.NFT ? t.Simbolo.equals(p.Token) : ("LP|" + TokenPool.Chiave(t.Simbolo, t.Address, "")).equals(p.Identita);
    }
}
