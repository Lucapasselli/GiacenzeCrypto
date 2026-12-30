package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_Prestiti.Origine;
import com.giacenzecrypto.giacenze_crypto.Principale_Prestiti.RigaChiusura;
import com.giacenzecrypto.giacenze_crypto.Principale_Prestiti.RigaPrestito;
import com.giacenzecrypto.giacenze_crypto.Principale_Prestiti.RigaProblema;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * Che cosa racconta la scheda <i>Prestiti</i> ({@link GUI_Prestiti_Pannello}) di quello che calcola {@link Principale_Prestiti}: la storia di ogni
 * prestito, come si arriva al corrispettivo di una chiusura e quali lotti scarica il LiFo, che cosa manca a una chiusura senza prestito, il
 * collaterale ancora bloccato. Senza Swing. <b>Nessuna regola propria</b>: i numeri vengono dal registro e dal motore, qui si leggono soltanto. I
 * testi dicono fatti ed effetti sul calcolo, mai come trattare un caso.
 */
final class Principale_PrestitiVista {

    private Principale_PrestitiVista() {
    }

    // ------------------------------------------------------------------------------------------------ dati

    /**
     * Un passo della storia di un prestito.
     *
     * @param chiusura {@code null} per l'arrivo dei fondi
     * @param valore quanto valeva al prestito il capitale del passo
     * @param resta il capitale ancora aperto dopo
     */
    record Passo(String id, String data, String cosa, Chiusura chiusura, BigDecimal capitale, BigDecimal valore, BigDecimal resta) {
    }

    static final class Prestito {
        final RigaPrestito riga;
        final List<Passo> storia = new ArrayList<>();
        /** L'exchange, o il nome del gruppo wallet e la rete. */
        String nome;
        /** I prestiti ancora aperti che si chiudono prima, dal più vecchio. Vuota per uno chiuso. */
        final List<Prestito> prima = new ArrayList<>();
        /** Gli interessi maturati e non pagati della sua fila, zero se non ce ne sono. */
        BigDecimal interessi = BigDecimal.ZERO;

        Prestito(RigaPrestito riga) {
            this.riga = riga;
        }

        boolean Automatico() {
            return riga.Origine() != Origine.A_MANO;
        }

        /** Quanto valeva al prestito il capitale ancora aperto: il corrispettivo di chi lo chiude. */
        BigDecimal ValoreAperto() {
            return riga.Qta().signum() == 0 ? BigDecimal.ZERO : riga.Valore().multiply(riga.Residuo(), MathContext.DECIMAL128).divide(riga.Qta(), 2, RoundingMode.HALF_UP);
        }

        /** Le chiusure, dalla prima. */
        List<Chiusura> Chiusure() {
            return storia.stream().map(Passo::chiusura).filter(c -> c != null).toList();
        }

        /** L'ultima chiusura, {@code null} se non ce n'è. */
        Chiusura Ultima() {
            return storia.get(storia.size() - 1).chiusura();
        }

        /** Quanta parte è chiusa: mai 0 se qualcosa lo è, mai 100 se qualcosa resta. */
        int Percento() {
            if (!riga.Aperto() || riga.Qta().signum() == 0) return 100;
            BigDecimal chiuso = riga.Qta().subtract(riga.Residuo());
            if (chiuso.signum() <= 0) return 0;
            return Math.max(1, Math.min(99, chiuso.multiply(new BigDecimal(100)).divide(riga.Qta(), 0, RoundingMode.HALF_UP).intValue()));
        }
    }

    static final class Chiusura {
        final RigaChiusura riga;
        String nome;
        /** Che cosa non torna, dal problema più serio. */
        final List<RigaProblema> problemi = new ArrayList<>();
        /** I prestiti che non hanno più niente di aperto dopo questa chiusura. */
        final List<Prestito> chiusi = new ArrayList<>();
        /** Il capitale aperto subito prima, nel suo gruppo. */
        final Map<Prestito, BigDecimal> apertiPrima = new LinkedHashMap<>();
        /** Si corregge con la finestra di chiusura: no per quelle riconosciute dai token di debito di AAVE. */
        boolean correggibile;
        /** Classificata dalla regola della Credit Line di Nexo. */
        boolean nexo;

        Chiusura(RigaChiusura riga) {
            this.riga = riga;
        }

        boolean DaCorreggere() {
            return problemi.stream().anyMatch(x -> !x.Avviso());
        }

        boolean Rinnovo() {
            return riga.Tipo().equals(Principale_Prestiti.RINNOVO);
        }

        /** Non chiude nessun prestito, e avrebbe dovuto. */
        boolean SenzaPrestito() {
            return riga.Esito().SenzaDebito || !Rinnovo() && riga.Esito().SenzaAbbinamento();
        }

        String Anno() {
            return riga.Data().length() < 4 ? "" : riga.Data().substring(0, 4);
        }
    }

    record PassoGaranzia(String id, String data, String cosa, BigDecimal quantita, BigDecimal resta) {
    }

    /** Una moneta messa a garanzia su un exchange o wallet (sotto-wallet {@link GUI_ClassificazioneMovimento#WALLET_COLLATERALE}). */
    static final class Garanzia {
        final String wallet, moneta;
        String nome;
        BigDecimal messo = BigDecimal.ZERO, tornato = BigDecimal.ZERO, liquidato = BigDecimal.ZERO;
        final List<PassoGaranzia> passi = new ArrayList<>();
        /** I prestiti ancora aperti sullo stesso wallet. */
        final List<Prestito> aperti = new ArrayList<>();
        /** L'ultimo prestito chiuso sullo stesso wallet, {@code null} se non ce ne sono. */
        Prestito ultimoChiuso;

        Garanzia(String wallet, String moneta) {
            this.wallet = wallet;
            this.moneta = moneta;
        }

        String Chiave() {
            return wallet + "|" + moneta;
        }

        BigDecimal Resta() {
            return messo.subtract(tornato).subtract(liquidato);
        }
    }

    /** @param perGruppo con le plusvalenze per gruppo wallet un prestito lo chiudono solo i movimenti dello stesso gruppo */
    record Vista(List<Prestito> prestiti, List<Chiusura> chiusure, List<Garanzia> garanzie, boolean perGruppo, Function<String, String> nomeGruppo) {

        boolean Vuota() {
            return prestiti.isEmpty() && chiusure.isEmpty() && garanzie.isEmpty();
        }

        List<Prestito> Prestiti(boolean aperti) {
            return prestiti.stream().filter(p -> p.riga.Aperto() == aperti).toList();
        }

        /** Quelle con un problema, avvisi compresi. */
        List<Chiusura> Problemi() {
            return chiusure.stream().filter(c -> !c.problemi.isEmpty()).toList();
        }

        /** Gli anni con almeno una chiusura, dal più recente. */
        List<String> Anni() {
            Set<String> a = new TreeSet<>(Comparator.reverseOrder());
            for (Chiusura c : chiusure) a.add(c.Anno());
            return new ArrayList<>(a);
        }

        Prestito Prestito(String id) {
            return prestiti.stream().filter(p -> p.riga.Id().equalsIgnoreCase(id)).findFirst().orElse(null);
        }
    }

    static BigDecimal Plusvalenza(Collection<Chiusura> l) {
        BigDecimal t = BigDecimal.ZERO;
        for (Chiusura c : l) if (c.riga.Plusvalenza() != null) t = t.add(c.riga.Plusvalenza());
        return t;
    }

    // ------------------------------------------------------------------------------------------------ calcolo

    /** La vista dell'archivio aperto. */
    static Vista Calcola() {
        String perGruppo = DatabaseH2.Pers_Opzioni_Leggi("PlusXWallet");
        return Calcola(Principale_Prestiti.Calcola(), Principale.MappaCryptoWallet.values(), Principale.MappaCryptoWallet, perGruppo != null && perGruppo.equalsIgnoreCase("SI"),
                w -> DatabaseH2.Pers_GruppoWallet_Leggi(w, true), Calcoli_ISEE::aliasDi);
    }

    /**
     * @param movimenti tutte le righe, in ordine di mappa
     * @param gruppoDi il gruppo wallet di un wallet
     * @param aliasDi il nome che l'utente ha dato a un gruppo wallet
     * @return prestiti, chiusure e garanzie, dai più recenti
     */
    static Vista Calcola(Principale_Prestiti.Quadro q, Collection<String[]> movimenti, Map<String, String[]> perId, boolean perGruppo, Function<String, String> gruppoDi,
            Function<String, String> aliasDi) {
        Map<String, Prestito> prestiti = new LinkedHashMap<>();
        for (RigaPrestito r : q.Prestiti()) {
            Prestito p = new Prestito(r);
            p.storia.add(new Passo(r.Id(), r.Data(), r.Origine() == Origine.RINNOVO ? "Nasce da un rinnovo" : "Fondi ricevuti", null, r.Qta(), r.Valore(), r.Qta()));
            prestiti.put(r.Id(), p);
        }
        List<Chiusura> chiusure = new ArrayList<>();
        Map<Prestito, BigDecimal> aperti = new HashMap<>();
        for (Prestito p : prestiti.values()) aperti.put(p, p.riga.Qta());
        for (RigaChiusura r : q.Chiusure()) {
            Chiusura c = new Chiusura(r);
            for (Prestito p : prestiti.values()) {
                if (String.CASE_INSENSITIVE_ORDER.compare(p.riga.Id(), r.Id()) < 0 && p.riga.Gruppo().equals(r.Gruppo()) && aperti.get(p).signum() > 0) c.apertiPrima.put(p, aperti.get(p));
            }
            for (Prestiti.Quota x : r.Quote()) {
                Prestito p = prestiti.get(x.IdPrestito());
                if (p == null) continue;
                BigDecimal resta = aperti.get(p).subtract(x.Qta());
                aperti.put(p, resta);
                p.storia.add(new Passo(r.Id(), r.Data(), r.Esito().InValuta ? r.Tipo() + " in euro" : r.Tipo(), c, x.Qta(), x.Valore(), resta));
                if (resta.signum() <= 0) c.chiusi.add(p);
            }
            for (RigaProblema x : q.Problemi()) if (x.Id().equals(r.Id())) c.problemi.add(x);
            c.problemi.sort(Comparator.comparing(RigaProblema::Avviso));
            String[] v = perId.get(r.Id());
            c.correggibile = GUI_ChiusuraPrestito.DaChiedere(v);
            c.nexo = v != null && Derivati.Dati(v).containsKey(Prestiti.CHIAVE_AUTOMATICA_NEXO);
            chiusure.add(c);
        }
        Map<String, List<Prestito>> file = new HashMap<>();
        for (Prestito p : prestiti.values()) {
            p.interessi = q.InteressiAperti().getOrDefault(p.riga.Fila(), BigDecimal.ZERO);
            if (!p.riga.Aperto()) continue;
            List<Prestito> fila = file.computeIfAbsent(p.riga.Fila(), k -> new ArrayList<>());
            p.prima.addAll(fila);
            fila.add(p);
        }
        List<Garanzia> garanzie = Garanzie(movimenti, perId, prestiti.values());

        Set<String> wallet = new LinkedHashSet<>();
        for (Prestito p : prestiti.values()) wallet.add(p.riga.Piattaforma());
        for (Chiusura c : chiusure) wallet.add(c.riga.Piattaforma());
        for (Garanzia g : garanzie) wallet.add(g.wallet);
        Map<String, String> nomi = Principale_SituazioneImport.NomiDi(wallet, gruppoDi, aliasDi);
        for (Prestito p : prestiti.values()) p.nome = nomi.get(p.riga.Piattaforma());
        for (Chiusura c : chiusure) c.nome = nomi.get(c.riga.Piattaforma());
        for (Garanzia g : garanzie) g.nome = nomi.get(g.wallet);
        garanzie.sort(Comparator.comparing((Garanzia g) -> g.Resta().signum() == 0).thenComparing(g -> g.nome, String.CASE_INSENSITIVE_ORDER).thenComparing(g -> g.moneta));
        return new Vista(new ArrayList<>(prestiti.values()).reversed(), chiusure.reversed(), garanzie, perGruppo, aliasDi);
    }

    /** Il margine dei derivati della 1.0.66 sta sullo stesso sotto-wallet, ma non è la garanzia di un prestito. */
    private static List<Garanzia> Garanzie(Collection<String[]> movimenti, Map<String, String[]> perId, Collection<Prestito> prestiti) {
        Map<String, Garanzia> m = new TreeMap<>();
        for (String[] v : movimenti) {
            if (v == null || v.length <= 22 || !GUI_ClassificazioneMovimento.WALLET_COLLATERALE.equals(v[4])) continue;
            if (Principale_RientroMargine.IsRigaAbbinamento(v, perId)) continue;
            for (int c = 8; c <= 11; c += 3) {
                BigDecimal q = v[c].isBlank() ? null : Funzioni.NumeroONull(v[c + 2].trim());
                if (q == null || q.signum() == 0) continue;
                Garanzia g = m.computeIfAbsent(v[3] + "|" + v[c], k -> new Garanzia(v[3], v[11].isBlank() ? v[8] : v[11]));
                String cosa;
                if (q.signum() > 0) {
                    g.messo = g.messo.add(q);
                    cosa = "Messa a garanzia";
                } else if (GUI_ClassificazioneMovimento.CAMPO5_SBLOCCO_PER_LIQUIDAZIONE.equals(v[5]) || Prestiti.IsLiquidazione(v)) {
                    g.liquidato = g.liquidato.subtract(q);
                    cosa = "Presa dalla liquidazione";
                } else {
                    g.tornato = g.tornato.subtract(q);
                    cosa = "Tornata nel wallet";
                }
                g.passi.add(new PassoGaranzia(v[0], v[1], cosa, q, g.Resta()));
            }
        }
        for (Garanzia g : m.values()) {
            for (Prestito p : prestiti) {
                if (!p.riga.Piattaforma().equalsIgnoreCase(g.wallet)) continue;
                if (p.riga.Aperto()) g.aperti.add(p);
                else if (p.Ultima() != null && (g.ultimoChiuso == null || p.Ultima().riga.Data().compareTo(g.ultimoChiuso.Ultima().riga.Data()) > 0)) g.ultimoChiuso = p;
            }
        }
        return new ArrayList<>(m.values());
    }

    // ------------------------------------------------------------------------------------------------ come si scrive

    /** La quantità in formato italiano con la sua moneta, gli euro con il loro simbolo. */
    static String Qta(BigDecimal q, String moneta) {
        if (q != null && moneta.equalsIgnoreCase("EUR")) return Euro(q);
        return q == null ? "" : Principale_RW_Vista.Quantita(q) + (moneta.isBlank() ? "" : " " + moneta);
    }

    /**
     * La quantità per una colonna stretta: su una blockchain ha fino a diciotto decimali, e per intero nasconderebbe la moneta. Quella esatta sta
     * nel suggerimento e a destra. Una quantità piccola tiene quattro cifre significative, quindi non diventa mai zero.
     */
    static String QtaBreve(BigDecimal q, String moneta) {
        if (q == null) return "";
        BigDecimal a = q.abs();
        return Qta(a.compareTo(BigDecimal.ONE) < 0 ? q.round(new MathContext(4, RoundingMode.HALF_UP)) : q.setScale(Math.min(Math.max(0, q.scale()), a.compareTo(new BigDecimal(1000)) < 0 ? 4 : 2), RoundingMode.HALF_UP), moneta);
    }

    static String Euro(BigDecimal b) {
        return b == null ? "" : SezioniUI.ConSimbolo(b);
    }

    /** Il giorno di un istante, in italiano. */
    static String Giorno(String data) {
        return FunzioniDate.DataItaliana(data.length() > 10 ? data.substring(0, 10) : data);
    }

    private static String Uno(int n, String uno, String tanti) {
        return n == 1 ? uno : n + " " + tanti;
    }

    /** La frase con la maiuscola in testa, il punto in fondo e ogni frase interna su una riga sua. */
    static String Frase(String t) {
        if (t == null || t.isBlank()) return "";
        String s = t.trim();
        s = Character.toUpperCase(s.charAt(0)) + s.substring(1);
        //una frase per riga: il punto dopo una lettera seguito da una maiuscola, mai il punto decimale di un numero
        s = s.replaceAll("(?<=[\\p{L})])\\. (?=\\p{Lu})", ".\n");
        return FunzioniDate.DataItaliana(s.endsWith(".") ? s : s + ".");
    }

    // ------------------------------------------------------------------------------------------------ stati

    static StatoAnno Stato(Prestito p) {
        List<Chiusura> l = p.Chiusure();
        if (!p.riga.Aperto()) {
            if (!l.isEmpty() && p.Ultima().Rinnovo()) return new StatoAnno("Rinnovato", Colore.VERDE, "Il debito è passato in un'altra moneta, e con lui il valore del prestito");
            return new StatoAnno("Chiuso", Colore.VERDE, "Tutto il capitale è stato restituito o liquidato");
        }
        if (l.isEmpty()) return new StatoAnno("Aperto per intero", Colore.BLU, "Nessuna restituzione o liquidazione l'ha chiuso, nemmeno in parte");
        boolean soloRestituzioni = l.stream().allMatch(c -> c.riga.Tipo().equals(Principale_Prestiti.RESTITUZIONE));
        return new StatoAnno((soloRestituzioni ? "Restituito al " : "Chiuso al ") + p.Percento() + "%", Colore.BLU, "Restano aperti " + Qta(p.riga.Residuo(), p.riga.Moneta()));
    }

    static StatoAnno Stato(Chiusura c) {
        Prestiti.Esito e = c.riga.Esito();
        if (c.DaCorreggere()) {
            if (e.SenzaDebito) return new StatoAnno("Manca il debito", Colore.ARANCIO, "Il debito estinto non è indicato");
            if (c.SenzaPrestito()) return new StatoAnno("Senza prestito", Colore.ARANCIO, "Prima di questo movimento non c'è un prestito da chiudere");
            return new StatoAnno("Scelta non valida", Colore.ARANCIO, Frase(c.problemi.get(0).Testo()));
        }
        if (!c.problemi.isEmpty()) return new StatoAnno("Da controllare", Colore.ARANCIO, Frase(c.problemi.get(0).Testo()));
        if (c.Rinnovo()) return new StatoAnno("Rinnovo", Colore.BLU, "Il debito è passato in un'altra moneta");
        if (!c.chiusi.isEmpty()) return new StatoAnno(c.chiusi.size() == 1 ? "Chiude il prestito" : "Chiude " + c.chiusi.size() + " prestiti", Colore.VERDE, "");
        if (c.riga.Quote().isEmpty()) return new StatoAnno("Solo interessi", Colore.BLU, "Il capitale resta com'era");
        return new StatoAnno("Una parte", Colore.BLU, "Dopo questo movimento il prestito resta aperto");
    }

    static StatoAnno Stato(Garanzia g) {
        int resta = g.Resta().signum();
        if (resta < 0) return new StatoAnno("Tornata più del messo", Colore.ROSSO, "È uscita dalla garanzia una quantità più grande di quella entrata");
        if (resta == 0) return g.tornato.signum() == 0 ? new StatoAnno("Liquidata", Colore.GRIGIO, "Presa per intero dalle liquidazioni") : new StatoAnno("Tornata", Colore.VERDE, "Niente è più bloccato");
        if (g.aperti.isEmpty()) return new StatoAnno("Nessun prestito aperto", Colore.ARANCIO, "Una parte è ancora bloccata, ma su questo wallet non ci sono prestiti aperti");
        return new StatoAnno(Uno(g.aperti.size(), "Un prestito aperto", "prestiti aperti"), Colore.BLU, "");
    }

    // ------------------------------------------------------------------------------------------------ come si arriva al corrispettivo

    /**
     * Una parte di quello che una chiusura paga.
     *
     * @param euro {@code null} se escono euro: nessun corrispettivo
     * @param prestito il prestito di cui è capitale, {@code null} per interessi ed eccedenza
     */
    record Parte(String cosa, BigDecimal quantita, String moneta, BigDecimal euro, Prestito prestito) {
    }

    /** Gli interessi di una chiusura, già aperti nel registro o nuovi. */
    private static BigDecimal Interessi(Prestiti.Esito e) {
        return e.InteressiPrima ? e.Interessi.add(e.InteressiNuovi) : e.Interessi;
    }

    /** Il valore di mercato della parte indicata del debito estinto, in proporzione. */
    private static BigDecimal AlMercato(RigaChiusura c, BigDecimal parte) {
        if (c.Esito().InValuta) return null;
        return c.Debito().signum() <= 0 ? BigDecimal.ZERO : c.Mercato().multiply(parte, MathContext.DECIMAL128).divide(c.Debito(), MathContext.DECIMAL128);
    }

    /** I passi fino al corrispettivo: interessi, capitale di ogni prestito, quello che va oltre. La loro somma è il corrispettivo. */
    static List<Parte> Parti(Vista vista, Chiusura c) {
        RigaChiusura r = c.riga;
        Prestiti.Esito e = r.Esito();
        List<Parte> l = new ArrayList<>();
        if (c.SenzaPrestito()) {
            l.add(new Parte(e.InValuta ? "Nessun prestito" : "Tutto al mercato", r.QtaEsce(), r.MonetaEsce(), e.InValuta ? null : r.Mercato(), null));
            return l;
        }
        BigDecimal interessi = Interessi(e), somma = BigDecimal.ZERO;
        if (e.InteressiPrima && e.Interessi.signum() > 0 && e.InteressiNuovi.signum() > 0) {
            l.add(new Parte("Interessi già aperti, al mercato", e.Interessi, r.Moneta(), AlMercato(r, e.Interessi), null));
            l.add(new Parte("Altri interessi, al mercato", e.InteressiNuovi, r.Moneta(), AlMercato(r, e.InteressiNuovi), null));
        } else if (interessi.signum() > 0) {
            l.add(new Parte("Interessi, al mercato", interessi, r.Moneta(), AlMercato(r, interessi), null));
        }
        for (Prestiti.Quota x : r.Quote()) {
            Prestito p = vista.Prestito(x.IdPrestito());
            l.add(new Parte(p == null ? "Prestito non più in archivio" : "Prestito del " + Giorno(p.riga.Data()), x.Qta(), r.Moneta(), e.InValuta ? null : x.Valore(), p));
        }
        BigDecimal oltre = e.Eccedenza().subtract(interessi).max(BigDecimal.ZERO);
        if (oltre.signum() > 0) l.add(new Parte("Oltre il capitale, al mercato", oltre, r.Moneta(), AlMercato(r, oltre), null));
        //un rimborso di AAVE più piccolo degli interessi maturati non brucia niente: il debito estinto non si conosce, ma paga solo quelli
        if (l.isEmpty()) l.add(new Parte("Interessi, al mercato", r.QtaEsce(), r.MonetaEsce(), e.InValuta ? null : r.Mercato(), null));
        if (c.Rinnovo()) {
            for (Parte p : l) somma = somma.add(p.euro());
            BigDecimal resti = r.Corrispettivo().subtract(somma);
            //i piccoli resti dello scambio che arrivano nel wallet sono fondi del prestito nuovo
            if (resti.compareTo(new BigDecimal("0.005")) >= 0) l.add(new Parte("Resti dello scambio arrivati nel wallet", null, "", resti, null));
        }
        return l;
    }

    /**
     * Un lotto scaricato dal LiFo.
     *
     * @param id il movimento da cui arriva, vuoto se nel LiFo mancava
     * @param prestito vero se sono i fondi di un prestito
     */
    record Lotto(String id, String daDove, BigDecimal quantita, String moneta, BigDecimal costo, boolean prestito) {
    }

    /** I lotti nell'ordine in cui il motore li ha scaricati, vuota se la chiusura non passa dal LiFo o il motore non l'ha ancora calcolata. */
    static List<Lotto> Lotti(Chiusura c, Map<String, String[]> perId) {
        List<Lotto> l = new ArrayList<>();
        Calcoli_PlusvalenzeNew.LifoXID lifo = c.riga.CostoCarico() == null ? null : Calcoli_PlusvalenzeNew.getIDLiFo(c.riga.Id());
        if (lifo == null) return l;
        for (String[] x : lifo.Get_CryptoStackUscito()) {
            String id = x[3] == null ? "" : x[3].trim();
            String[] o = id.isEmpty() ? null : perId.get(id);
            boolean prestito = Prestiti.IsPrestito(o) || Prestiti.IsRinnovo(o);
            l.add(new Lotto(id, id.isEmpty() ? "Manca nel LiFo, costo zero" : o == null ? "Movimento non più in archivio" : (prestito ? "Prestito" : CheCosE(o)) + " del " + Giorno(o[1]),
                    Principale_RT_Vista.Numero(x[1]), x[0], Principale_RT_Vista.Numero(x[2]), prestito));
        }
        return l;
    }

    private static String CheCosE(String[] v) {
        return switch (v[0].substring(v[0].lastIndexOf('_') + 1).toUpperCase(java.util.Locale.ROOT)) {
            case "AC" -> "Acquisto";
            case "SC" -> "Scambio";
            case "RW" -> "Reward";
            case "DC" -> "Deposito";
            default -> "Movimento";
        };
    }

    // ------------------------------------------------------------------------------------------------ fatti: un prestito

    /** Quando toccherà a un prestito aperto. */
    static List<Fatto> Quando(Vista vista, Prestito p) {
        List<Fatto> l = new ArrayList<>();
        String moneta = p.riga.Moneta();
        if (p.prima.isEmpty()) {
            l.add(new Fatto("È il primo della fila", p.Automatico() ? "Il prossimo rimborso di questo debito su AAVE chiude questo." : "La prossima restituzione in " + moneta + " chiude questo, se non ne scegli un altro."));
        } else {
            l.add(new Fatto(p.prima.size() == 1 ? "Prima c'è un altro prestito" : "Prima ci sono altri " + p.prima.size() + " prestiti",
                    (p.Automatico() ? "I rimborsi su AAVE" : "Le restituzioni in " + moneta) + " partono dal più vecchio, quello del " + Giorno(p.prima.get(0).riga.Data()) + "."
                    + (p.Automatico() ? "" : "\nPuoi sceglierne un altro quando classifichi la restituzione.")));
        }
        if (vista.perGruppo()) {
            l.add(new Fatto("Solo dallo stesso gruppo wallet", "Lo chiudono i movimenti di " + vista.nomeGruppo().apply(p.riga.Gruppo()) + ", perché le plusvalenze sono calcolate per gruppo wallet."));
        }
        if (p.interessi.signum() > 0) {
            l.add(new Fatto("Interessi da pagare: " + Principale_RW_Vista.Quantita(p.interessi) + " " + moneta,
                    "Sono maturati su questo debito e non ancora pagati.\n" + (p.Automatico() ? "Il prossimo rimborso li paga per primi." : "La finestra della prossima restituzione li propone.")));
        }
        return l;
    }

    /** Come si è chiuso un prestito. */
    static List<Fatto> ComeSiEChiuso(Vista vista, Prestito p) {
        List<Chiusura> chiusure = p.Chiusure();
        if (chiusure.isEmpty()) return List.of();
        List<Fatto> l = new ArrayList<>();
        Chiusura ultima = p.Ultima();
        List<String> come = new ArrayList<>();
        Conta(come, chiusure, Principale_Prestiti.RESTITUZIONE, "una restituzione", "restituzioni");
        Conta(come, chiusure, Principale_Prestiti.LIQUIDAZIONE, "una liquidazione", "liquidazioni");
        Conta(come, chiusure, Principale_Prestiti.RINNOVO, "un rinnovo", "rinnovi");
        String elenco = come.size() == 1 ? come.get(0) : String.join(", ", come.subList(0, come.size() - 1)) + " e " + come.get(come.size() - 1);
        l.add(new Fatto("Con " + elenco, chiusure.size() == 1 ? "Il " + Giorno(ultima.riga.Data()) + "." : "L'ultima volta il " + Giorno(ultima.riga.Data()) + "."));
        if (ultima.Rinnovo()) l.add(new Fatto("Il debito è passato in un'altra moneta", "Il prestito nuovo ha preso il valore del capitale che restava."));
        BigDecimal interessi = BigDecimal.ZERO;
        for (Chiusura c : chiusure) {
            BigDecimal x = Interessi(c.riga.Esito());
            if (x.signum() > 0 && !c.riga.Esito().InValuta && !c.Rinnovo()) interessi = interessi.add(AlMercato(c.riga, x));
        }
        if (interessi.compareTo(new BigDecimal("0.005")) >= 0) {
            boolean altri = chiusure.stream().anyMatch(c -> c.riga.Quote().size() > 1);
            l.add(new Fatto("Interessi pagati insieme: " + Euro(interessi), "Al valore di mercato di ogni giorno." + (altri ? "\nCompresi quelli di altri prestiti chiusi con le stesse restituzioni." : "")));
        }
        return l;
    }

    private static void Conta(List<String> dove, List<Chiusura> l, String tipo, String uno, String tanti) {
        int n = (int) l.stream().filter(c -> c.riga.Tipo().equals(tipo)).count();
        if (n > 0) dove.add(Uno(n, uno, tanti));
    }

    // ------------------------------------------------------------------------------------------------ fatti: una chiusura

    /** Da dove viene la differenza fra corrispettivo e costo, con le commissioni dedotte dette a parte. Vuota per una chiusura da correggere. */
    static List<Fatto> Differenza(Vista vista, Chiusura c, List<Lotto> lotti) {
        List<Fatto> l = new ArrayList<>(DaiLotti(c, lotti));
        if (!l.isEmpty() && c.riga.Plusvalenza() != null && c.riga.Dedotte().signum() != 0)
            l.add(new Fatto("Ci sono commissioni dedotte", "Riducono la plusvalenza di " + Euro(c.riga.Dedotte()) + ".\nIl costo dei lotti non le comprende."));
        return l;
    }

    private static List<Fatto> DaiLotti(Chiusura c, List<Lotto> lotti) {
        RigaChiusura r = c.riga;
        if (c.SenzaPrestito()) return List.of();
        if (c.Rinnovo()) return List.of(new Fatto("Nessuna plusvalenza", "Il prestito nuovo prende il valore del capitale chiuso, " + Euro(r.Corrispettivo()) + "."));
        if (r.Esito().InValuta) return List.of(new Fatto("Nessuna plusvalenza", "Escono euro, e su un prelievo di euro non si calcola."));
        if (r.Plusvalenza() == null) return List.of(new Fatto("Il costo non è ancora calcolato", "Compare dopo il ricalcolo delle plusvalenze."));
        if (r.Quote().isEmpty()) return List.of(new Fatto("Paga solo interessi", "Il corrispettivo è il valore di mercato, il costo è quello dei lotti usciti."));
        if (!r.MonetaEsce().equalsIgnoreCase(r.Moneta())) {
            return List.of(new Fatto("Escono " + r.MonetaEsce() + ", si chiude un debito in " + r.Moneta(), "Il costo è quello dei " + r.MonetaEsce() + " usciti.\nIl corrispettivo è il valore del prestito che chiudono"
                    + (r.Esito().Eccedenza().signum() > 0 ? ", più gli interessi al mercato." : ".")));
        }
        Set<String> chiusi = new HashSet<>();
        for (Prestiti.Quota x : r.Quote()) chiusi.add(x.IdPrestito());
        List<Lotto> altri = lotti.stream().filter(x -> !chiusi.contains(x.id())).toList();
        boolean pari = r.Plusvalenza().add(r.Dedotte()).abs().compareTo(new BigDecimal("0.005")) < 0;
        if (altri.isEmpty() && !lotti.isEmpty()) {
            return List.of(new Fatto(chiusi.size() == 1 ? "Escono proprio i fondi del prestito" : "Escono proprio i fondi dei prestiti che chiude", pari ? "Costo e corrispettivo sono uguali."
                    : chiusi.size() == 1 ? "La differenza viene dagli interessi, che valgono il prezzo del giorno." : "La differenza viene dagli interessi e da quanto è uscito di ogni prestito."));
        }
        if (pari) return List.of(new Fatto("Costo e corrispettivo sono uguali", "I lotti usciti dal LiFo valgono quanto il prestito che la riga chiude."));
        List<String> dove = altri.stream().map(Lotto::daDove).distinct().toList();
        String quali = dove.isEmpty() ? "" : dove.size() <= 2 ? ".\nQui: " + String.join(", ", dove) : ".\nQui: " + String.join(", ", dove.subList(0, 2)) + " e altri " + (dove.size() - 2);
        return List.of(new Fatto("Il LiFo scarica i lotti più recenti", "Il costo è il loro, il corrispettivo è quello del prestito che la riga chiude" + quali + "."));
    }

    /** Come sono stati scelti i prestiti, e che cosa resta. Vuota per una chiusura da correggere. */
    static List<Fatto> QualiPrestiti(Chiusura c) {
        List<Fatto> l = new ArrayList<>();
        Prestiti.Esito e = c.riga.Esito();
        if (c.SenzaPrestito()) return l;
        if (e.DaTokenDebito) l.add(new Fatto("Li ha riconosciuti il programma", (c.Rinnovo() ? "È un cambio del debito su AAVE." : "È un rimborso di AAVE.") + "\nPer cambiarlo si annulla la classificazione della transazione."));
        else if (c.nexo) l.add(new Fatto("Li ha riconosciuti il programma", "È la Credit Line di Nexo.\nSe correggi la chiusura, il programma non la riscrive più."));
        else if (e.Scelta) l.add(new Fatto("Li hai scelti tu", "Restano questi anche se cambiano gli altri prestiti."));
        else if (!c.riga.Quote().isEmpty()) l.add(new Fatto("Dal più vecchio", "Se cambiano i prestiti precedenti, il conto si rifà da solo."));
        if (e.InteressiRimasti.signum() > 0) l.add(new Fatto("Restano interessi da pagare: " + Qta(e.InteressiRimasti, c.riga.Moneta()), "Il pagamento non li copriva.\nLa finestra della prossima restituzione li propone."));
        return l;
    }

    /** Che cosa manca, o che cosa c'è da controllare. Vuota se è tutto a posto. */
    static List<Fatto> CheCosaManca(Chiusura c) {
        List<Fatto> l = new ArrayList<>();
        RigaChiusura r = c.riga;
        Prestiti.Esito e = r.Esito();
        if (c.DaCorreggere() && e.SenzaDebito) {
            l.add(new Fatto("Quanto debito ha estinto", "Si vede uscire " + Qta(r.QtaEsce(), r.MonetaEsce()) + ", ma non quanto debito ha pagato e in quale moneta."));
        } else if (c.DaCorreggere() && c.SenzaPrestito()) {
            l.add(e.DaTokenDebito ? new Fatto("I fondi di questo debito", "Il debito è in " + r.Moneta() + ".\nIl deposito dei fondi non è classificato come prestito, o non è stato importato.")
                    : new Fatto("Un prestito in " + r.Moneta() + " aperto prima", "Se i fondi ricevuti non sono ancora classificati, il prestito non risulta."
                            + (e.InValuta ? "" : "\nSe il prestito era in un'altra moneta, nella correzione si indica quale e quanto debito è stato estinto.")));
        }
        for (RigaProblema x : c.problemi) {
            if (x.Avviso()) l.add(new Fatto("Da controllare", Frase(x.Testo())));
            else if (!c.SenzaPrestito()) l.add(new Fatto("Una scelta non vale più", Frase(x.Testo())));
        }
        return l;
    }

    /** L'effetto sul calcolo di una chiusura da correggere. Vuota per le altre. */
    static List<Fatto> CheEffettoHa(Chiusura c) {
        List<Fatto> l = new ArrayList<>();
        RigaChiusura r = c.riga;
        if (!c.DaCorreggere()) return l;
        if (!c.SenzaPrestito()) {
            l.add(new Fatto("La parte non chiusa vale il mercato", "Il corrispettivo è " + Euro(r.Corrispettivo()) + "."));
            return l;
        }
        l.add(r.Esito().InValuta ? new Fatto("Non chiude niente", "Escono euro, quindi la plusvalenza è zero in ogni caso.") : new Fatto("Vale il valore di mercato", "Il corrispettivo è " + Euro(r.Corrispettivo()) + "."));
        List<Map.Entry<Prestito, BigDecimal>> aperti = new ArrayList<>(c.apertiPrima.entrySet());
        if (aperti.isEmpty()) {
            l.add(new Fatto("Quel giorno non c'erano prestiti aperti", "Prima di questo movimento non ne risultano."));
        } else {
            StringBuilder s = new StringBuilder();
            for (Map.Entry<Prestito, BigDecimal> x : aperti.subList(0, Math.min(3, aperti.size()))) {
                s.append(s.isEmpty() ? "" : "\n").append(Qta(x.getValue(), x.getKey().riga.Moneta())).append(" del ").append(Giorno(x.getKey().riga.Data())).append(", ").append(x.getKey().nome);
            }
            if (aperti.size() > 3) s.append("\ne altri ").append(aperti.size() - 3);
            l.add(new Fatto(aperti.size() == 1 ? "Quel giorno era aperto un prestito, e resta com'era" : "Quel giorno erano aperti " + aperti.size() + " prestiti, e restano com'erano", s.toString()));
        }
        return l;
    }

    // ------------------------------------------------------------------------------------------------ fatti: una garanzia

    static List<Fatto> Fatti(Garanzia g) {
        List<Fatto> l = new ArrayList<>();
        int resta = g.Resta().signum();
        for (Prestito p : g.aperti) l.add(new Fatto(Qta(p.riga.Residuo(), p.riga.Moneta()) + " da restituire", "Prestito del " + Giorno(p.riga.Data()) + ", valeva " + Euro(p.ValoreAperto()) + "."));
        if (g.aperti.isEmpty()) {
            l.add(new Fatto("Non ci sono prestiti aperti", g.ultimoChiuso == null ? "Su " + g.nome + " non ne risulta nessuno, nemmeno chiuso."
                    : "L'ultimo su " + g.nome + " si è chiuso il " + Giorno(g.ultimoChiuso.Ultima().riga.Data()) + "."));
            if (resta > 0) {
                l.add(new Fatto(g.tornato.signum() == 0 ? "Nessuno sblocco classificato" : "Sbloccati finora " + Qta(g.tornato, g.moneta),
                        (g.tornato.signum() == 0 ? "Se la garanzia è tornata" : "Se il resto è tornato") + " indietro, il suo deposito è ancora da classificare o non è stato importato."));
            }
        }
        if (resta < 0) l.add(new Fatto("Lo sblocco supera il bloccato", "Mancano " + Qta(g.Resta().abs(), g.moneta) + ".\nUna messa a garanzia può essere ancora da classificare."));
        return l;
    }

    // ------------------------------------------------------------------------------------------------ prezzi di adesso

    /**
     * I prezzi unitari di adesso per moneta di un prestito ({@link #ChiavePrezzo}).
     *
     * @param ora {@code null} se i prezzi di adesso non si sono potuti leggere
     */
    record PrezziOggi(Map<String, BigDecimal> unitari, String ora) {
    }

    private static Moneta MonetaDi(Prestito p, Map<String, String[]> perId) {
        Moneta m = new Moneta();
        m.Moneta = p.riga.Moneta();
        m.Tipo = "Crypto";
        m.MonetaAddress = "";
        m.Qta = "1";
        String[] v = perId.get(p.riga.Id());
        //la riga di un rinnovo porta il token di debito, non la moneta dei fondi
        if (v != null && p.riga.Origine() != Origine.RINNOVO) {
            m.Tipo = v[12];
            m.NomeEsteso = v[27];
            m.MonetaAddress = v[28];
            m.Rete = Funzioni.TrovaReteDaIMovimento(v);
        }
        return m;
    }

    private static String ChiavePrezzo(Moneta m) {
        return m.Moneta + "|" + (m.MonetaAddress == null ? "" : m.MonetaAddress) + "|" + (m.Rete == null ? "" : m.Rete);
    }

    /** Le monete dei prestiti aperti, una per volta. Si chiama dall'EDT, che possiede la mappa. */
    static Map<String, Moneta> MoneteAperte(Vista vista, Map<String, String[]> perId) {
        Map<String, Moneta> m = new LinkedHashMap<>();
        for (Prestito p : vista.Prestiti(true)) {
            Moneta x = MonetaDi(p, perId);
            m.putIfAbsent(ChiavePrezzo(x), x);
        }
        return m;
    }

    /** Il prezzo a mano o quello di adesso, solo in memoria ({@link PrezziIstantanei}): informativo, non tocca nessun calcolo. Usa la rete. */
    static PrezziOggi LeggiPrezzi(Map<String, Moneta> monete) {
        PrezziIstantanei.Istantanea i = PrezziIstantanei.Ottieni(monete.values());
        long marcatore = PrezziIstantanei.MezzanotteDiOggi();
        Principale_PoolLiquidita.Prezzatore prezzi = Principale_PoolLiquidita.PrezziDiAdesso(i, marcatore);
        Map<String, BigDecimal> m = new HashMap<>();
        for (Map.Entry<String, Moneta> x : monete.entrySet()) {
            BigDecimal p = prezzi.Valore(x.getValue(), marcatore);
            if (p != null) m.put(x.getKey(), p);
        }
        return new PrezziOggi(m, i == null ? null : i.Ora());
    }

    /** Quanto vale adesso il capitale aperto, {@code null} se il prezzo non c'è. */
    static BigDecimal ValeOggi(Prestito p, PrezziOggi prezzi, Map<String, String[]> perId) {
        BigDecimal u = prezzi == null ? null : prezzi.unitari().get(ChiavePrezzo(MonetaDi(p, perId)));
        return u == null ? null : u.multiply(p.riga.Residuo()).setScale(2, RoundingMode.HALF_UP);
    }
}
