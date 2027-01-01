package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Che cosa racconta la pagina <i>Token scam</i> ({@link GUI_TokenScam_Pannello}, 27/12/2026): i token segnati, quelli che forse lo sono e perché, che cosa cambia togliendo il segno o i
 * movimenti. Senza Swing. I token nascono dai <b>movimenti</b> e non dalla tabella dei nomi, o ne mancherebbero (B56). Il segno lo scrive {@link Principale_TokenScam}.
 */
final class Principale_TokenScamVista {

    /** L'indirizzo di un sito nel nome. */
    private static final Pattern LINK = Pattern.compile("https?://|www\\.|\\.(com|net|org|io|xyz|app|site|online|click|top|win|vip|gg|to|me|finance|gift|fun|live)\\b", Pattern.CASE_INSENSITIVE);
    /** Le parole con cui invitano a visitare il sito. */
    private static final Pattern ESCA = Pattern.compile("\\b(claim|airdrop|reward|bonus|voucher|redeem|visit|access)\\b", Pattern.CASE_INSENSITIVE);

    private Principale_TokenScamVista() {
    }

    /** Il nome è di quelli dei token mandati a tutti per far visitare un sito. */
    static boolean NomeDaSpam(String nome) {
        return nome != null && (LINK.matcher(nome).find() || ESCA.matcher(nome).find());
    }

    enum Vede {
        COMPRATO("L'hai comprato", Colore.ARANCIO), VENDUTO("L'hai venduto", Colore.ARANCIO), VALORE("Ha un valore", Colore.ARANCIO), SOSIA("Imita un altro", Colore.ROSSO),
        OMONIMO("Imita un altro", Colore.ROSSO), LINK("Link nel nome", Colore.ROSSO), ESCA("Nome da esca", Colore.ROSSO), MAI_ENTRATO("Mai entrato", Colore.ROSSO), RICEVUTO("Solo ricevuto", Colore.GRIGIO);

        final String testo;
        final Colore colore;

        Vede(String testo, Colore colore) {
            this.testo = testo;
            this.colore = colore;
        }
    }

    /** Un movimento di un token, e in quale colonna sta il suo nome ({@code [8]} se esce, {@code [11]} se entra). */
    record Gamba(String[] v, int colonna) {
        BigDecimal Quantita() {
            return Numero(v[colonna + 2]);
        }

        /** L'altra parte di uno scambio, 0 se è una moneta SCAM o non c'è. */
        int Altra() {
            int a = colonna == 8 ? 11 : 8;
            return Funzioni.noData(v[a]) || Funzioni.isSCAM(v[a]) ? 0 : a;
        }
    }

    /**
     * Da quando vale il segno messo o tolto. Con un indirizzo sta in una tabella sua, senza sta solo nei movimenti e segue il loro Salva.
     *
     * @param segnati {@code true} se si è messo, {@code false} se si è tolto
     */
    static String Quando(Collection<Token> token, boolean segnati) {
        long senza = token.stream().filter(t -> !t.ConIndirizzo()).count();
        String subito = segnati ? "Vale subito, senza il Salva, e anche per i movimenti che importerai." : "Vale subito, senza il Salva.";
        if (senza == 0) return subito;
        String dopo = "resta solo se salvi i movimenti" + (segnati ? ", e quelli che importerai non lo avranno" : "") + ".";
        if (senza == token.size()) return (segnati ? "Senza un indirizzo il segno " : "Senza un indirizzo il cambio ") + dopo;
        return subito + " Per i token senza un indirizzo " + dopo;
    }

    /**
     * @param chiave   che cosa lo distingue dagli altri: indirizzo e rete, o wallet e nome se l'indirizzo non c'è
     * @param nomeRiga il nome com'è nei movimenti, con il segno se c'è
     * @param imita    il nome del token che imita, vuoto se non ne imita nessuno
     */
    record Token(String chiave, String nome, String nomeRiga, String indirizzo, String rete, boolean segnato, boolean nft, int pezzi, List<Gamba> gambe, Vede vede, String imita) {

        boolean ConIndirizzo() {
            return !indirizzo.isEmpty();
        }

        /** Le righe, ognuna una volta sola. */
        List<String[]> movimenti() {
            Set<String[]> s = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            List<String[]> l = new ArrayList<>();
            for (Gamba g : gambe) if (s.add(g.v)) l.add(g.v);
            return l;
        }

        BigDecimal Quantita() {
            return gambe.stream().map(Gamba::Quantita).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        BigDecimal Valore() {
            return movimenti().stream().map(v -> Numero(v[15]).abs()).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        String Primo() {
            return gambe.get(0).v[1];
        }

        String Ultimo() {
            return gambe.get(gambe.size() - 1).v[1];
        }

        /** Mai scambiato con una moneta vera e senza un valore: togliendolo non cambia niente. */
        boolean SoloRicevuto() {
            return vede != Vede.COMPRATO && vede != Vede.VENDUTO && vede != Vede.VALORE;
        }

        /** Gli scambi con una moneta vera: eliminandoli tornerebbe o sparirebbe anche quella (B54). */
        List<String> Scambi() {
            return gambe.stream().filter(g -> g.Altra() != 0).map(g -> g.v[0]).distinct().toList();
        }

        List<String> SenzaScambi() {
            List<String> via = Scambi();
            return movimenti().stream().map(v -> v[0]).filter(i -> !via.contains(i)).toList();
        }

        /** Quanti tornerebbero fra i movimenti da classificare togliendo il segno. */
        int DaClassificare() {
            return (int) movimenti().stream().filter(Principale_TokenScamVista::DaClassificare).count();
        }

        String Dove() {
            Set<String> s = new LinkedHashSet<>();
            for (String[] v : movimenti()) s.add(PulizieUI.Nome(new Principale_GruppiVista.Wallet(CopieMovimenti.Wallet(v), 0, "", "")));
            return s.size() > 2 ? s.size() + " wallet" : String.join(", ", s);
        }

        String Stato() {
            return vede == Vede.SOSIA || vede == Vede.OMONIMO ? "Imita " + imita : vede == Vede.RICEVUTO && !segnato ? "Senza prezzo" : vede.testo;
        }

        /** La pagina del token nell'explorer della sua rete, {@code null} se non c'è. */
        String Pagina() {
            Reti.Rete r = ConIndirizzo() ? Reti.Get(rete) : null;
            if (r == null) return null;
            String w = CopieMovimenti.Wallet(gambe.get(0).v);
            return Reti.Url(r.urlTokenWallet(), null, w.endsWith(")") ? w.substring(0, Math.max(0, w.indexOf(' '))) : "", indirizzo);
        }
    }

    /** @param forse non segnati, mai pagati, da classificare e senza prezzo */
    record Elenco(List<Token> segnati, List<Token> forse) {
        List<Token> SoloRicevuti() {
            return segnati.stream().filter(Token::SoloRicevuto).toList();
        }

        List<Token> DaGuardare() {
            return segnati.stream().filter(t -> !t.SoloRicevuto()).toList();
        }
    }

    /** Dice se un token ha già un posto suo (CoinGecko, un alias di prezzo, E-Money): non è fra i sospetti. */
    interface Conosciuti {
        boolean Contiene(String indirizzo, String rete, String nome);

        /** Il motivo per cui imita un token conosciuto con lo stesso nome, {@code null} se no. */
        String Omonimo(String nome, String indirizzo, String rete);
    }

    static Conosciuti DelProgramma() {
        TokenTruffa.Esclusioni e = TokenTruffa.EsclusioniDelProgramma();
        return new Conosciuti() {
            @Override
            public boolean Contiene(String indirizzo, String rete, String nome) {
                return e.Esclude(indirizzo, rete, nome);
            }

            @Override
            public String Omonimo(String nome, String indirizzo, String rete) {
                return AliasPrezziToken.MotivoImpersonazioneEsclusiCensiti(nome, indirizzo, rete);
            }
        };
    }

    static String Chiave(String indirizzo, String rete) {
        //gli indirizzi EVM si scrivono con maiuscole diverse e sono gli stessi, altrove no
        return (indirizzo.regionMatches(true, 0, "0x", 0, 2) ? indirizzo.toLowerCase(Locale.ROOT) : indirizzo) + "_" + rete.toUpperCase(Locale.ROOT);
    }

    private static final class Raccolta {
        String nomeRiga, indirizzo, rete;
        boolean segnato, nft;
        final List<Gamba> gambe = new ArrayList<>();
        final Set<String> nomi = new LinkedHashSet<>();
    }

    static Elenco Leggi() {
        return Leggi(Principale.MappaCryptoWallet.values(), TokenTruffa.Configurazione(), DelProgramma());
    }

    /**
     * @param movimenti in ordine di ID
     * @param cfg       {@code null} se la configurazione dei sosia non si legge
     */
    static Elenco Leggi(Collection<String[]> movimenti, TokenTruffa.Config cfg, Conosciuti conosciuti) {
        Map<String, Raccolta> m = new LinkedHashMap<>();
        for (String[] v : movimenti) {
            for (int c : new int[] {8, 11}) {
                if (Funzioni.noData(v[c]) || "FIAT".equalsIgnoreCase(v[c + 1])) continue;
                boolean segnato = Funzioni.isSCAM(v[c]);
                String indirizzo = v[c == 8 ? 26 : 28], rete = Funzioni.TrovaReteDaIMovimento(v);
                IdentitaNFT.Identita nft = IdentitaNFT.Leggi(v[c]);
                if (nft != null && Funzioni.noData(indirizzo)) indirizzo = nft.address();
                boolean con = !Funzioni.noData(indirizzo) && !Funzioni.noData(rete);
                if (!con && !segnato) continue;
                Raccolta r = m.computeIfAbsent(con ? Chiave(indirizzo, rete) : CopieMovimenti.Wallet(v) + "|" + v[c], k -> new Raccolta());
                if (r.nomeRiga == null) {
                    r.nomeRiga = v[c];
                    r.indirizzo = con ? indirizzo : "";
                    r.rete = con ? rete : "";
                }
                //basta una riga: le altre possono essere arrivate dopo, senza il segno (B56)
                if (segnato && !r.segnato) r.nomeRiga = v[c];
                r.segnato |= segnato;
                r.nft |= nft != null || "NFT".equalsIgnoreCase(v[c + 1]);
                r.nomi.add(v[c]);
                r.gambe.add(new Gamba(v, c));
            }
        }
        List<Token> segnati = new ArrayList<>(), forse = new ArrayList<>();
        m.forEach((k, r) -> {
            if (r.segnato) segnati.add(Token(k, r, cfg, conosciuti));
            else if (r.gambe.stream().allMatch(g -> DaClassificare(g.v) && Numero(g.v[15]).signum() == 0)
                    && !conosciuti.Contiene(r.indirizzo, r.rete, r.nomeRiga)) forse.add(Token(k, r, cfg, conosciuti));
        });
        Comparator<Token> ultimi = Comparator.comparing(Token::Ultimo).reversed().thenComparing(Token::nome);
        segnati.sort(ultimi);
        forse.sort(ultimi);
        return new Elenco(segnati, forse);
    }

    private static Token Token(String chiave, Raccolta r, TokenTruffa.Config cfg, Conosciuti conosciuti) {
        String nome = Principale_TokenScam.SenzaSegno(r.nomeRiga);
        if (r.nft && IdentitaNFT.IsNomeNFT(r.nomeRiga)) {
            NomiNFT.Nft n = NomiNFT.Di(r.nomeRiga);
            nome = "NFT " + (n.nome().isEmpty() ? Corto(r.indirizzo) : n.NomeCorto()) + (r.nomi.size() > 1 ? ", " + r.nomi.size() + " pezzi" : "");
        }
        String solo = r.nft ? "" : nome, sosia = cfg == null || r.nft ? null : TokenTruffa.TickerImitato(nome, cfg);
        Vede vede;
        if (r.gambe.stream().anyMatch(g -> g.Altra() != 0 && g.colonna == 11)) vede = Vede.COMPRATO;
        else if (r.gambe.stream().anyMatch(g -> g.Altra() != 0)) vede = Vede.VENDUTO;
        else if (r.gambe.stream().anyMatch(g -> Numero(g.v[15]).signum() != 0)) vede = Vede.VALORE;
        else if (sosia != null) vede = Vede.SOSIA;
        else if (LINK.matcher(nome).find()) vede = Vede.LINK;
        else if (r.gambe.get(0).Quantita().signum() < 0) vede = Vede.MAI_ENTRATO;
        else if (!solo.isEmpty() && !r.indirizzo.isEmpty() && conosciuti.Omonimo(solo, r.indirizzo, r.rete) != null) vede = Vede.OMONIMO;
        else if (ESCA.matcher(nome).find()) vede = Vede.ESCA;
        else vede = Vede.RICEVUTO;
        return new Token(chiave, nome, r.nomeRiga, r.indirizzo, r.rete, r.segnato, r.nft, r.nomi.size(), r.gambe, vede, sosia != null ? sosia : vede == Vede.OMONIMO ? solo : "");
    }

    static String Corto(String indirizzo) {
        return indirizzo.length() < 16 ? indirizzo : indirizzo.substring(0, 6) + "..." + indirizzo.substring(indirizzo.length() - 4);
    }

    private static boolean DaClassificare(String[] v) {
        return (v[0].endsWith("_DC") || v[0].endsWith("_PC")) && Funzioni.noData(v[18]);
    }

    private static BigDecimal Numero(String s) {
        try {
            return Funzioni.noData(s) ? BigDecimal.ZERO : new BigDecimal(s.trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    // ------------------------------------------------------------------------------------------------ testi

    static String Quanti(int n) {
        return n == 1 ? "1 token" : Principale_SituazioneImport.Numero(n) + " token";
    }

    static String Di(BigDecimal quantita, String moneta) {
        return FormatoNumeri.Formatta(quantita.abs().stripTrailingZeros().toPlainString(), FormatoNumeri.Tipo.QUANTITA) + " " + moneta;
    }

    /** Perché un token è sospetto, o perché va guardato prima di toglierlo. */
    static List<Fatto> CheCosaSiVede(Token t) {
        List<Fatto> l = new ArrayList<>();
        switch (t.vede) {
            case COMPRATO, VENDUTO -> {
                BigDecimal s = BigDecimal.ZERO;
                String quando = "";
                int n = 0;
                for (Gamba g : t.gambe) {
                    if (g.Altra() == 0 || (g.colonna == 11) != (t.vede == Vede.COMPRATO)) continue;
                    s = s.add(Numero(g.v[15]).abs());
                    if (n++ == 0) quando = FunzioniDate.DataItaliana(g.v[1].substring(0, 10));
                }
                l.add(new Fatto((t.vede == Vede.COMPRATO ? "Ci hai speso " : "Ci hai preso ") + SezioniUI.ConSimbolo(s),
                        (n == 1 ? "Nello scambio del " + quando + "." : "In " + n + " scambi, il primo del " + quando + ".") + "\nUn token mandato a caso non ha uno scambio."));
            }
            case VALORE -> l.add(new Fatto("Nei movimenti c'è un valore di " + SezioniUI.ConSimbolo(t.Valore()), "Di solito un token SCAM non ha prezzo.\nIl valore resta scritto anche se il token è segnato."));
            case SOSIA -> l.add(new Fatto("Il nome sembra quello di " + t.imita, "Una lettera è di un altro alfabeto, quindi non è " + t.imita + "."));
            case OMONIMO -> l.add(new Fatto("Si chiama come " + t.imita + ", ma non lo è", "Quello vero su " + t.rete + " ha un altro indirizzo."));
            case LINK -> l.add(new Fatto("Nel nome c'è l'indirizzo di un sito", "Serve a portarti lì. Il programma non lo apre mai."));
            case ESCA -> l.add(new Fatto("Il nome invita a ritirare un premio", "È tipico dei token mandati a tutti."));
            case MAI_ENTRATO -> l.add(new Fatto("È uscito senza essere mai entrato", "Chi manda questi token finge un trasferimento dal tuo wallet."));
            case RICEVUTO -> l.add(new Fatto("Non l'hai mai pagato", "È arrivato da solo, e non ha un prezzo."));
        }
        if (!t.ConIndirizzo()) l.add(new Fatto("Non ha un indirizzo", "Il segno vale solo per i movimenti che ci sono già su " + t.Dove() + "."));
        return l;
    }

    static Fatto SeNonFosseScam(Collection<Token> token) {
        int n = token.stream().mapToInt(Token::DaClassificare).sum();
        return new Fatto("Se dici che non " + (token.size() == 1 ? "è" : "sono") + " SCAM",
                (n == 0 ? "" : (n == 1 ? "Un movimento torna" : Principale_SituazioneImport.Numero(n) + " movimenti tornano") + " da classificare.\n") + "Il programma ne cerca il prezzo.");
    }

    /**
     * Che cosa succede eliminando questi movimenti, oltre alle plusvalenze.
     *
     * @param scambi compresi quelli con una moneta vera
     */
    static List<Fatto> SeElimini(Collection<Token> token, boolean scambi) {
        List<Fatto> l = new ArrayList<>();
        Map<String, BigDecimal> tornano = new TreeMap<>();
        int fuori = 0;
        for (Token t : token) {
            for (Gamba g : t.gambe) {
                int a = g.Altra();
                if (a == 0) continue;
                fuori++;
                tornano.merge(g.v[a], Numero(g.v[a + 2]).negate(), BigDecimal::add);
            }
        }
        if (fuori > 0) {
            List<String> piu = new ArrayList<>(), meno = new ArrayList<>();
            tornano.forEach((moneta, q) -> (q.signum() > 0 ? piu : meno).add(Di(q, moneta)));
            StringBuilder s = new StringBuilder();
            if (!piu.isEmpty()) s.append(scambi ? "Tornano" : "Tornerebbero").append(" nella giacenza ").append(Principale_PulizieVista.Congiungi(piu)).append(" che hai speso. ");
            if (!meno.isEmpty()) s.append(scambi ? "Spariscono" : "Sparirebbero").append(" dalla giacenza ").append(Principale_PulizieVista.Congiungi(meno)).append(" che hai ricevuto. ");
            s.append(scambi ? "\nLa giacenza non è più quella vera." : "\nLa giacenza non sarebbe più quella vera.");
            l.add(new Fatto(scambi ? "Elimini anche " + (fuori == 1 ? "uno scambio" : fuori + " scambi") : (fuori == 1 ? "Lo scambio resta fuori" : "I " + fuori + " scambi restano fuori"), s.toString()));
        } else {
            l.add(new Fatto("Le giacenze delle altre monete restano uguali", ""));
        }
        l.add(new Fatto("Se riscarichi il wallet da capo", token.stream().allMatch(Token::ConIndirizzo) ? "Questi movimenti tornano, già segnati." : "Questi movimenti tornano. Quelli dei token senza indirizzo, senza segno."));
        return l;
    }
}
