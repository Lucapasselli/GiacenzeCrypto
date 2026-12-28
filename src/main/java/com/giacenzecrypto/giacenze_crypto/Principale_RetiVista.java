package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Servizio;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Stato;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Che cosa mostra la pagina <i>Reti e chiavi</i> di Opzioni (27/12/2026): chi legge ogni blockchain, se la chiave c'è e va, e che cosa cambia aggiungendola o togliendola. Senza Swing.
 *
 * <p>Chi legge una rete lo decide solo {@link Importazioni} ({@code DeFi_ProviderScelto}, {@code DeFi_ProviderSenzaPreferenza}): qui non ci sono regole proprie. Di una chiave si dice se c'è e
 * se va, mai com'è.</p>
 */
final class Principale_RetiVista {

    private Principale_RetiVista() {
    }

    static final String NODI = NodoPubblicoDefi.PROVIDER;

    enum StatoChiave {
        NON_SERVE("Non serve", Colore.GRIGIO),
        VALIDA("C'è", Colore.VERDE),
        NON_PROVATA("Mai provata", Colore.ARANCIO),
        RIFIUTATA("Rifiutata", Colore.ROSSO),
        MANCA("Manca", Colore.ROSSO),
        SENZA_INDIRIZZO("Manca l'indirizzo", Colore.ROSSO);

        final String nome;
        final Colore colore;

        StatoChiave(String nome, Colore colore) {
            this.nome = nome;
            this.colore = colore;
        }

        /** Con uno stato così la rete non si legge. */
        boolean Ferma() {
            return colore == Colore.ROSSO;
        }
    }

    /**
     * @param wallet    gli indirizzi dell'utente su questa rete, dai movimenti e da Gestione portafogli
     * @param scelta    il servizio l'ha scelto l'utente
     * @param chiave    la chiave che il servizio vuole, {@code null} se non ne vuole
     * @param indirizzo l'istanza Blockscout scritta dall'utente, vuoto se non c'è
     */
    record Rete(String id, String nome, Set<String> wallet, int movimenti, String provider, boolean scelta, Servizio chiave, StatoChiave stato, String indirizzo) {
        boolean Tua() {
            return !wallet.isEmpty();
        }

        boolean Ferma() {
            return Tua() && stato.Ferma();
        }

        String Servizio() {
            return Nome(provider, id);
        }
    }

    // ------------------------------------------------------------------------------------------------ lettura

    static List<Rete> Leggi() {
        return Leggi(Principale.MappaCryptoWallet.values(), DatabaseH2.Pers_Wallets_LeggiTabella().values());
    }

    /** @param portafogli {@code indirizzo;rete}, come in {@link DatabaseH2#Pers_Wallets_LeggiTabella} */
    static List<Rete> Leggi(Collection<String[]> movimenti, Collection<String> portafogli) {
        Map<String, Set<String>> wallet = new LinkedHashMap<>();
        Map<String, Integer> quanti = new LinkedHashMap<>();
        for (String id : Principale.Mappa_ChainExplorer.keySet()) {
            wallet.put(id, new TreeSet<>(String.CASE_INSENSITIVE_ORDER));
            quanti.put(id, 0);
        }
        for (String[] v : movimenti) {
            String w = v[3], rete = w.endsWith(")") && w.contains(" (") ? w.substring(w.lastIndexOf(" (") + 2, w.length() - 1) : "";
            if (!wallet.containsKey(rete)) continue;
            wallet.get(rete).add(w.substring(0, w.lastIndexOf(" (")).trim());
            quanti.merge(rete, 1, Integer::sum);
        }
        for (String p : portafogli) {
            int i = p.lastIndexOf(';');
            if (i > 0 && wallet.containsKey(p.substring(i + 1).trim())) wallet.get(p.substring(i + 1).trim()).add(p.substring(0, i).trim());
        }
        List<Rete> l = new ArrayList<>();
        for (String id : wallet.keySet()) {
            String scelto = Importazioni.DeFi_ProviderScelto(id), provider = scelto != null ? scelto : Importazioni.DeFi_ProviderSenzaPreferenza(id, Importazioni.DeFi_ChiaveAssente());
            Servizio s = Chiave(provider, id);
            l.add(new Rete(id, NomeRete(id), wallet.get(id), quanti.get(id), provider, scelto != null, s, Stato(provider, id, s), Funzioni.TrasformaNullinBlanc(Importazioni.DeFi_ProviderUrlCustom(id))));
        }
        l.sort(Comparator.comparing((Rete r) -> !r.Tua()).thenComparing(r -> -r.movimenti()).thenComparing(Rete::nome, String.CASE_INSENSITIVE_ORDER));
        return l;
    }

    static String NomeRete(String id) {
        Reti.Rete r = Reti.Get(id);
        return r == null ? id : r.nome();
    }

    private static StatoChiave Stato(String provider, String rete, Servizio s) {
        if ("BLOCKSCOUT".equals(provider) && !"CRO".equals(rete) && Funzioni.noData(Importazioni.DeFi_ProviderBlockscoutUrl(rete))) return StatoChiave.SENZA_INDIRIZZO;
        if (s == null) return StatoChiave.NON_SERVE;
        if (s.Chiave().isEmpty()) return StatoChiave.MANCA;
        return switch (VerificaChiaviReti.Ultima(s).stato()) {
            case VALIDA -> StatoChiave.VALIDA;
            case RIFIUTATA -> StatoChiave.RIFIUTATA;
            case NON_PROVATA -> StatoChiave.NON_PROVATA;
        };
    }

    /** La chiave senza la quale un servizio non legge questa rete. */
    static Servizio Chiave(String provider, String rete) {
        return switch (provider) {
            case "ETHERSCAN" -> Servizio.ETHERSCAN;
            case "HELIUS" -> Servizio.HELIUS;
            case "MORALIS" -> Servizio.MORALIS;
            case NodeRealDefi.PROVIDER -> Servizio.NODEREAL;
            case "CRONOSCAN" -> Servizio.CRONOS;
            //per Cronos «Blockscout» è l'explorer di Cronos, che vuole la sua chiave
            case "BLOCKSCOUT" -> "CRO".equals(rete) ? Servizio.CRONOS : null;
            default -> null;
        };
    }

    /** Il servizio come si chiama davvero: «BLOCKSCOUT» nel programma vuol dire anche altri explorer con le stesse richieste. */
    static String Nome(String provider, String rete) {
        return switch (provider) {
            case NodoPubblicoDefi.PROVIDER -> "Nodi pubblici";
            case "ETHERSCAN" -> "Etherscan";
            case "HELIUS" -> "Helius";
            case "MORALIS" -> "Moralis";
            case NodeRealDefi.PROVIDER -> "NodeReal";
            case "BITCOIN" -> "mempool.space";
            case "CRONOSCAN" -> "Cronoscan";
            case "BLOCKSCOUT" -> "AVAX".equals(rete) ? "Routescan" : "CRO".equals(rete) ? "Cronos Explorer" : "Blockscout";
            default -> switch (rete) {
                case "ALGO" -> "Nodely";
                case "XRP" -> "Nodo pubblico XRPL";
                case "TRX" -> "TronGrid";
                case "CELO" -> "Tenderly";
                default -> provider;
            };
        };
    }

    // ------------------------------------------------------------------------------------------------ una rete

    /** Che cosa dire della rete scelta, sotto il nome. */
    static String Perche(Rete r) {
        String s = r.chiave() == null ? "" : r.chiave().nome;
        switch (r.stato()) {
            case MANCA: return r.nome() + " si legge da " + r.Servizio() + ", e la chiave " + s + " manca.\nFinché manca, i movimenti nuovi non arrivano.";
            case RIFIUTATA: return s + " ha rifiutato la chiave.\nFinché resta quella, l'importazione dei wallet " + r.nome() + " si ferma.";
            case SENZA_INDIRIZZO: return "Su questa rete non c'è un Blockscout pubblico conosciuto.\nScrivi l'indirizzo del tuo, o scegli un altro servizio.";
            default: break;
        }
        if (r.scelta()) return "Hai scelto tu " + (r.provider().equals(NODI) ? "i nodi pubblici" : r.Servizio()) + ".\nCon Automatica decide il programma.";
        if (r.provider().equals(NODI)) return "Si legge dai nodi pubblici, senza chiave.\nLa prima lettura di un wallet può essere lenta.";
        if (r.chiave() == null) return r.Servizio() + " non vuole nessuna chiave.";
        String senza = SeManca(r.id(), r.chiave());
        return "C'è la chiave " + s + ", quindi si usa quella."
                + (senza.equals(r.provider()) ? "" : "\nSe la togli, il programma passa da solo " + A(Nome(senza, r.id())) + ".");
    }

    private static String SeManca(String rete, Servizio s) {
        Predicate<String> assente = Importazioni.DeFi_ChiaveAssente();
        return Importazioni.DeFi_ProviderSenzaPreferenza(rete, k -> k.equals(s.opzione) || assente.test(k));
    }

    static String A(String servizio) {
        return servizio.equals("Nodi pubblici") ? "ai nodi pubblici" : "a " + servizio;
    }

    /**
     * Una scelta di chi legge la rete.
     *
     * @param provider  {@code null} per lasciar decidere il programma
     * @param indirizzo vuole l'indirizzo di un'istanza dell'utente
     */
    record Scelta(String provider, boolean indirizzo, String nome, String spiega, boolean accesa) {
    }

    /** Una sola quando la rete ha un servizio solo: allora non c'è niente da scegliere. */
    static List<Scelta> Scelte(Rete r) {
        String automatico = Importazioni.DeFi_ProviderSenzaPreferenza(r.id(), Importazioni.DeFi_ChiaveAssente());
        List<Scelta> l = new ArrayList<>();
        l.add(new Scelta(null, false, "Automatica", "Adesso " + Nome(automatico, r.id()) + ". Cambia da sola se aggiungi o togli una chiave.", !r.scelta()));
        String[] tutti = Importazioni.DeFi_ProviderDisponibili(r.id());
        for (String p : tutti) {
            boolean blockscout = p.equals("BLOCKSCOUT") && !r.id().equals("CRO"), mia = r.scelta() && p.equals(r.provider());
            String nome = Nome(p, r.id());
            //senza un'istanza pubblica «Sempre Blockscout» non leggerebbe niente
            if (!blockscout || !Funzioni.noData(Importazioni.DeFi_ProviderBlockscoutUrlIstanza(r.id()))) {
                l.add(new Scelta(p, false, "Sempre " + (p.equals(NODI) ? "i nodi pubblici" : nome), Spiega(p, r.id()), mia && r.indirizzo().isEmpty()));
            }
            if (blockscout) l.add(new Scelta(p, true, "Un tuo Blockscout", "Un'istanza tua o di qualcuno di cui ti fidi.", mia && !r.indirizzo().isEmpty()));
        }
        return tutti.length < 2 && !r.scelta() && l.size() < 3 ? l.subList(0, 1) : l;
    }

    private static String Spiega(String p, String rete) {
        if (p.equals(NODI)) return "Senza chiave. La prima lettura di un wallet può essere lenta.";
        if (p.equals("ETHERSCAN") && Importazioni.ETHERSCAN_A_PAGAMENTO.contains(rete.toUpperCase())) return "Su questa rete vuole un piano a pagamento.";
        if (p.equals("MORALIS")) return "Vuole un abbonamento a pagamento.";
        Servizio s = Chiave(p, rete);
        if (s != null) return "Vuole la chiave " + s.nome + (s.Chiave().isEmpty() ? ", che non c'è." : ", che c'è.");
        return p.equals("BLOCKSCOUT") && !rete.equals("AVAX") ? "La chiave è facoltativa: senza concede poche richieste." : "Senza chiave.";
    }

    /** @return che cosa non va nell'indirizzo di un'istanza Blockscout, vuoto se si può usare */
    static String IndirizzoNonVa(String testo) {
        String t = testo.trim();
        if (t.isEmpty()) return "Scrivi l'indirizzo delle API, per esempio https://blockscout.example.org/api.";
        try {
            java.net.URI u = java.net.URI.create(t);
            if (u.getHost() == null || !"https".equalsIgnoreCase(u.getScheme()) && !"http".equalsIgnoreCase(u.getScheme())) return "L'indirizzo comincia con https:// e il nome del sito.";
        } catch (IllegalArgumentException e) {
            return "Questo indirizzo non è scritto bene.";
        }
        return "";
    }

    // ------------------------------------------------------------------------------------------------ le chiavi

    record Chiave(Servizio servizio, boolean presente, Stato stato, String quando) {
        String Nome() {
            return !presente ? "Non c'è" : switch (stato) {
                case VALIDA -> "Valida";
                case RIFIUTATA -> "Rifiutata";
                case NON_PROVATA -> "Mai provata";
            };
        }

        Colore Colore() {
            return !presente ? SezioniUI.Colore.GRIGIO : switch (stato) {
                case VALIDA -> SezioniUI.Colore.VERDE;
                case RIFIUTATA -> SezioniUI.Colore.ROSSO;
                case NON_PROVATA -> SezioniUI.Colore.ARANCIO;
            };
        }
    }

    static List<Chiave> Chiavi() {
        List<Chiave> l = new ArrayList<>();
        for (Servizio s : Servizio.values()) {
            VerificaChiaviReti.Provata p = VerificaChiaviReti.Ultima(s);
            l.add(new Chiave(s, !s.Chiave().isEmpty(), p.stato(), p.quando()));
        }
        return l;
    }

    /** Sotto il numero delle chiavi. */
    static String Riassunto(List<Chiave> chiavi) {
        long no = chiavi.stream().filter(c -> c.presente() && c.stato() == Stato.RIFIUTATA).count(), mai = chiavi.stream().filter(c -> c.presente() && c.stato() == Stato.NON_PROVATA).count();
        List<String> l = new ArrayList<>();
        if (no > 0) l.add(no + (no == 1 ? " rifiutata" : " rifiutate"));
        if (mai > 0) l.add(mai + (mai == 1 ? " mai provata" : " mai provate"));
        return l.isEmpty() ? chiavi.stream().anyMatch(Chiave::presente) ? "tutte valide" : "nessuna, per ora" : String.join(", ", l);
    }

    /** Che cosa succede alle reti aggiungendo una chiave, o togliendola se c'è già. Le reti in cui il servizio l'ha scelto l'utente non cambiano servizio. */
    static List<Fatto> CheCosaCambia(Servizio s, List<Rete> reti) {
        boolean togli = !s.Chiave().isEmpty();
        Predicate<String> assente = Importazioni.DeFi_ChiaveAssente();
        Map<String, List<Rete>> passano = new LinkedHashMap<>();
        List<Rete> dipendono = new ArrayList<>(), toccate = new ArrayList<>();
        for (Rete r : reti) {
            String con = r.scelta() ? r.provider() : Importazioni.DeFi_ProviderSenzaPreferenza(r.id(), k -> !k.equals(s.opzione) && assente.test(k));
            String senza = r.scelta() ? r.provider() : SeManca(r.id(), s);
            if (!con.equals(senza)) passano.computeIfAbsent(Nome(togli ? senza : con, r.id()), k -> new ArrayList<>()).add(r);
            else if (Chiave(con, r.id()) == s) dipendono.add(r);
            else continue;
            toccate.add(r);
        }
        List<Fatto> l = new ArrayList<>();
        passano.forEach((a, quali) -> l.add(new Fatto(Quante(quali.size()) + (togli ? quali.size() == 1 ? " torna " : " tornano " : quali.size() == 1 ? " passa " : " passano ") + A(a), Nomi(quali) + ".")));
        if (!dipendono.isEmpty()) {
            boolean sola = dipendono.size() == 1;
            l.add(new Fatto(Quante(dipendono.size()) + (togli ? sola ? " non si legge più" : " non si leggono più" : sola ? " si può leggere" : " si possono leggere"),
                    Nomi(dipendono) + "."));
        }
        if (toccate.isEmpty()) {
            l.add(new Fatto("Nessuna rete cambia servizio", switch (s) {
                case BLOCKSCOUT -> "La chiave alza il numero di richieste dove si usa Blockscout.";
                case COINGECKO -> togli ? "I prezzi si chiedono senza chiave, più lentamente." : "I prezzi si chiedono più in fretta.";
                case UNISAT -> togli ? "Dei wallet Bitcoin restano i soli BTC." : "Dei wallet Bitcoin si leggono anche BRC-20 e Runes.";
                default -> "Serve solo dove scegli tu questo servizio.";
            }));
            return l;
        }
        List<Rete> tue = toccate.stream().filter(Rete::Tua).toList();
        boolean una = toccate.size() == 1;
        l.add(new Fatto(tue.isEmpty() ? una ? "Non è fra le tue" : "Nessuna di queste è tua" : una ? "È una delle tue" : tue.size() == toccate.size() ? "Sono tutte tue" : tue.size() == 1 ? "Una è tua" : tue.size() + " sono tue",
                (tue.isEmpty() || tue.size() == toccate.size() ? "" : Nomi(tue) + ".\n") + "I movimenti già importati non cambiano."));
        return l;
    }

    private static String Nomi(List<Rete> l) {
        return l.stream().map(Rete::nome).sorted(String.CASE_INSENSITIVE_ORDER).collect(Collectors.joining(", "));
    }

    static String Quante(int n) {
        return n == 1 ? "1 rete" : n + " reti";
    }

    static String Wallet(int n) {
        return n == 0 ? "nessun wallet" : n + " wallet";
    }
}
