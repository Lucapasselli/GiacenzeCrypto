package com.giacenzecrypto.giacenze_crypto;

import java.awt.FontMetrics;
import java.text.Collator;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Come si <b>mostra</b> un NFT: il nome della collezione davanti a numero e contratto.
 *
 * <p>Il nome della moneta ({@code v[8]}, {@code v[11]}) è la chiave della pila LIFO e di un NFT dice solo numero e contratto
 * ({@link IdentitaNFT}). Il nome che la blockchain dà alla collezione sta in {@code v[25]} e {@code v[27]}: qui si mettono insieme
 * <b>solo per il disegno</b>, e non si scrive mai in una riga, in un prezzo o in una chiave. Chi cerca, filtra o somma lavora sempre
 * sul nome vero.
 *
 * <p>Un nome arriva da chi ha creato il contratto, quindi può essere un'esca con un collegamento o lungo più di cento caratteri: si
 * mostra come testo, mai come HTML, e quando non c'è posto si accorcia lui, mai il numero.
 */
final class NomiNFT {

    static final String SENZA_NOME = "Senza nome";
    /** In mezzo a un testo un nome più lungo di così si accorcia, per intero sta nei suggerimenti e nelle celle a due righe. */
    private static final int MASSIMO_IN_RIGA = 40;
    /** Se per far posto al contratto del nome restano meno lettere di così, esce il contratto. */
    private static final int MINIMO_NOME = 12;

    /** Fuori da EVM il nome è {@code simbolo (indirizzo)}, e solo il tipo della riga dice che è un NFT. */
    private static final Pattern FUORI_DA_EVM = Pattern.compile("^(.*?)\\s*\\(([^()\\s]{20,})\\)$");
    /** Solo cifre e punteggiatura: l'id messo al posto del nome, non dice che cos'è. */
    private static final Pattern SENZA_LETTERE = Pattern.compile("[\\p{N}\\p{P}\\s]*");
    private static final Pattern INVISIBILI = Pattern.compile("[\\p{Cntrl}\\u200e\\u200f\\u202a-\\u202e\\u2066-\\u2069]+");

    private NomiNFT() {
    }

    /**
     * Un NFT pronto da scrivere.
     *
     * @param nome il nome della collezione, con davanti quello scelto dall'utente se è un altro, vuoto se non c'è
     * @param numero {@code #1234}, vuoto se non c'è (un contratto per contratto, o una rete dove ogni NFT ha il suo indirizzo)
     * @param dove rete e indirizzo per intero, {@code ARB:0x…}
     */
    record Nft(String nome, String numero, String dove, boolean scam) {

        String NumeroCorto() {
            return numero.length() <= 13 ? numero : numero.substring(0, 5) + "…" + numero.substring(numero.length() - 4);
        }

        private String DoveCorto() {
            int due = dove.indexOf(':') + 1;
            String a = dove.substring(due);
            int testa = a.startsWith("0x") ? 6 : 4;
            return a.length() <= testa + 5 ? dove : dove.substring(0, due) + a.substring(0, testa) + "…" + a.substring(a.length() - 4);
        }

        private String Segno() {
            return scam ? IdentitaNFT.SUFFISSO_SCAM : "";
        }

        String NomeCorto() {
            return nome.length() <= MASSIMO_IN_RIGA ? nome : Taglia(nome, MASSIMO_IN_RIGA - 1) + "…";
        }

        /** La prima delle due righe di una cella. */
        String Sopra() {
            return nome.isEmpty() ? SENZA_NOME : nome;
        }

        /** La seconda riga: {@code #1234 · ARB:0x3b60…a7e8}. */
        String Sotto() {
            return (numero.isEmpty() ? "" : NumeroCorto() + " · ") + DoveCorto() + Segno();
        }

        /**
         * La seconda riga in una colonna stretta. Esce prima la rete, che si legge accanto al wallet, poi l'inizio dell'indirizzo: il numero e il segno dello SCAM restano
         * sempre.
         */
        String Sotto(String davanti, FontMetrics m, int spazio) {
            String corto = DoveCorto().substring(dove.indexOf(':') + 1), n = numero.isEmpty() ? "" : NumeroCorto() + " · ", fine = "…" + corto.substring(Math.max(0, corto.length() - 4));
            String poco = (numero.isEmpty() ? fine : NumeroCorto()) + Segno();
            for (String t : new String[] {davanti + Sotto(), davanti + n + corto + Segno(), n + corto + Segno(), davanti + n + fine + Segno(), davanti + poco}) if (m.stringWidth(t) <= spazio) return t;
            return poco;
        }

        private String Coda() {
            return (numero.isEmpty() ? "" : NumeroCorto() + " ") + "(" + DoveCorto() + ")" + Segno();
        }

        /** Tutto su una riga, in mezzo a un testo: {@code Nome #1234 (ARB:0x3b60…a7e8)}. */
        String InRiga() {
            return nome.isEmpty() ? Coda() : NomeCorto() + " " + Coda();
        }

        /** Nome e numero, dove il contratto si legge già lì vicino. */
        String Breve() {
            if (numero.isEmpty()) return nome.isEmpty() ? Coda() : NomeCorto() + Segno();
            return (nome.isEmpty() ? "NFT" : NomeCorto()) + " " + NumeroCorto() + Segno();
        }

        /** Niente di accorciato, per i suggerimenti e per la ricerca. */
        String Intero() {
            return (nome.isEmpty() ? "" : nome + " ") + (numero.isEmpty() ? "" : numero + " ") + "(" + dove + ")" + Segno();
        }

        /** Quello che ci sta in una riga: si accorcia il nome, e se non basta esce il contratto. Il numero resta sempre. */
        String CheCiSta(String davanti, FontMetrics m, int spazio) {
            String tutto = davanti + (nome.isEmpty() ? "" : nome + " ") + Coda();
            if (m.stringWidth(tutto) <= spazio) return tutto;
            if (nome.isEmpty()) return numero.isEmpty() ? tutto : davanti + NumeroCorto() + Segno();
            int lettere = Lettere(davanti, " " + Coda(), m, spazio);
            if (lettere >= MINIMO_NOME) return davanti + Taglia(nome, lettere) + "… " + Coda();
            String coda = numero.isEmpty() ? Segno() : " " + NumeroCorto() + Segno();
            if (m.stringWidth(davanti + nome + coda) <= spazio) return davanti + nome + coda;
            return davanti + Taglia(nome, Math.max(1, Lettere(davanti, coda, m, spazio))) + "…" + coda;
        }

        private int Lettere(String davanti, String coda, FontMetrics m, int spazio) {
            int n = nome.length() - 1;
            while (n > 0 && m.stringWidth(davanti + Taglia(nome, n) + "…" + coda) > spazio) n--;
            return n;
        }
    }

    /** I primi {@code n} caratteri, senza dividere a metà una emoji e senza uno spazio in fondo. */
    private static String Taglia(String s, int n) {
        int fine = Math.min(n, s.length());
        if (fine > 0 && fine < s.length() && Character.isHighSurrogate(s.charAt(fine - 1))) fine--;
        return s.substring(0, fine).stripTrailing();
    }

    // ------------------------------------------------------------------------------------------------ dal nome della moneta

    /** L'NFT che ha questo nome nei movimenti, {@code null} se non è un NFT. Solo per il nome di una moneta: il testo di una cella passa da {@link #InCella}. */
    static Nft Di(String moneta) {
        if (Scartato(moneta)) return null;
        IdentitaNFT.Identita i = IdentitaNFT.Leggi(moneta);
        Indice x = Attuale();
        if (i == null) {
            //Il segno di SCAM si mette e si toglie prima che arrivi ai movimenti
            Nft n = x.altri.get(SenzaSegno(moneta));
            return n == null || !Funzioni.isSCAM(moneta) ? n : new Nft(n.nome(), n.numero(), n.dove(), true);
        }
        String nome = x.perToken.get(SenzaEtichetta(i));
        if (nome == null) nome = x.perContratto.getOrDefault(Contratto(i), "");
        return new Nft(Insieme(i.etichetta(), nome), i.tokenId() == null ? "" : "#" + i.tokenId(), Contratto(i), i.scam());
    }

    /** Lo chiama ogni cella di ogni tabella: quasi tutti i testi si fermano qui. */
    private static boolean Scartato(String testo) {
        return testo == null || testo.length() < 22 || !testo.contains("(");
    }

    /** L'NFT scritto in una cella. @param quantita quella che ha davanti, con il suo spazio ({@code "12 "}), vuota se la cella è solo la moneta */
    record Cella(String quantita, Nft nft) {
        String InRiga() {
            return quantita + nft.InRiga();
        }

        String Intero() {
            return quantita + nft.Intero();
        }
    }

    private static final Pattern CON_QUANTITA = Pattern.compile("([-+]?\\d[\\d.,]*(?:[eE][-+]?\\d+)?\\s+)(\\S.*)");

    /**
     * L'NFT scritto nel testo di una cella, {@code null} se non c'è. Una cella può avere una quantità davanti alla moneta, o essere una nota che finisce con il nome di
     * un NFT: «1 #3 (ARB:0x…)» ha la forma di un NFT che l'utente ha chiamato «1». Quello che sta davanti a numero e contratto è un nome scelto dall'utente solo se i
     * movimenti lo conoscono.
     */
    static Cella InCella(String testo) {
        if (Scartato(testo)) return null;
        if (EUnaMoneta(testo)) return new Cella("", Di(testo));
        Matcher m = CON_QUANTITA.matcher(testo);
        return m.matches() && EUnaMoneta(m.group(2)) ? new Cella(m.group(1), Di(m.group(2))) : null;
    }

    /** L'NFT in una cella di una colonna che ha solo nomi di monete: lo è anche con un nome appena scelto, che nei movimenti non c'è ancora. */
    static Cella InMoneta(String moneta) {
        Nft n = Di(moneta);
        return n == null ? null : new Cella("", n);
    }

    private static boolean EUnaMoneta(String testo) {
        IdentitaNFT.Identita i = IdentitaNFT.Leggi(testo);
        if (i == null) return Attuale().altri.containsKey(SenzaSegno(testo));
        return i.etichetta().isEmpty() || Attuale().etichette.contains(ConEtichetta(i));
    }

    /** Il testo di una cella senza niente di accorciato, per i suggerimenti e per l'ordine. */
    static String Esteso(String testo) {
        Cella c = InCella(testo);
        return c == null ? testo : c.Intero();
    }

    /** Il nome di una moneta su una riga, com'è se non è un NFT. */
    static String InRiga(String moneta) {
        Nft n = Di(moneta);
        return n == null ? moneta : n.InRiga();
    }

    /** Il nome di una moneta senza il contratto se è un NFT, altrimenti quello di sempre. */
    static String Breve(String moneta) {
        Nft n = Di(moneta);
        return n == null ? GUI_LiFoTransazione.MonetaCorta(moneta) : n.Breve();
    }

    /** Per «1 ETH», «Prezzo di 1 ETH»: di un NFT basta dire che è un NFT, il nome sta già nella finestra. */
    static String Uno(String moneta) {
        return Di(moneta) == null ? GUI_LiFoTransazione.MonetaCorta(moneta) : "NFT";
    }

    /** Il nome di una moneta per intero, con quello della collezione se è un NFT. */
    static String Intero(String moneta) {
        Nft n = Di(moneta);
        return n == null ? moneta : n.Intero();
    }

    /** Se il testo di una cella, come si legge, contiene quello che si cerca. @param cercato in minuscolo */
    static boolean Contiene(String testo, String cercato) {
        Cella c = InCella(testo);
        return c != null && c.Intero().toLowerCase().contains(cercato);
    }

    private static final Collator ALFABETO = Collator.getInstance();

    /** L'ordine di una colonna di monete: un NFT sta dove dice il nome che si legge. Le altre come farebbe la tabella da sola. */
    static final Comparator<Object> ORDINE = (a, b) -> ALFABETO.compare(Intero(String.valueOf(a)), Intero(String.valueOf(b)));

    /** Il nome scelto dall'utente e quello della collezione: tutti e due solo se uno non dice già l'altro. */
    private static String Insieme(String etichetta, String collezione) {
        if (etichetta.isEmpty()) return collezione;
        etichetta = Innocuo(etichetta);
        String e = etichetta.toLowerCase(Locale.ROOT), c = collezione.toLowerCase(Locale.ROOT);
        return e.contains(c) ? etichetta : c.contains(e) ? collezione : etichetta + " · " + collezione;
    }

    private static String SenzaSegno(String moneta) {
        return Funzioni.isSCAM(moneta) ? moneta.substring(0, moneta.length() - IdentitaNFT.SUFFISSO_SCAM.length()).trim() : moneta;
    }

    private static String Contratto(IdentitaNFT.Identita i) {
        return i.rete() + ":" + i.address();
    }

    private static String SenzaEtichetta(IdentitaNFT.Identita i) {
        return i.tokenId() + "@" + Contratto(i);
    }

    /** Il nome scelto dall'utente vale per tutti i pezzi di un contratto. */
    private static String ConEtichetta(IdentitaNFT.Identita i) {
        return i.etichetta() + "@" + Contratto(i);
    }

    /**
     * Senza caratteri invisibili, che possono rovesciare il testo che segue, e senza il minore: un'etichetta di Swing che comincia con {@code <html>}
     * verrebbe interpretata, e può caricare un'immagine da un sito.
     */
    private static String Innocuo(String s) {
        return INVISIBILI.matcher(s).replaceAll(" ").replace('<', '‹').replaceAll("\\s+", " ").trim();
    }

    /** Il nome come si può scrivere a video, vuoto se non dice niente: un numero, o l'indirizzo ripetuto. */
    static String Pulisci(String nome) {
        if (nome == null) return "";
        String n = Innocuo(nome);
        return SENZA_LETTERE.matcher(n).matches() || IdentitaNFT.IsAddressEvm(n) ? "" : n;
    }

    // ------------------------------------------------------------------------------------------------ i nomi dell'archivio

    /**
     * @param perToken id e contratto → nome, prima di quello del contratto: qualche explorer dà a ogni pezzo il suo
     * @param altri nome della moneta, senza il segno di SCAM → NFT, per le reti dove il nome da solo non dice che lo è
     * @param etichette i nomi scelti dall'utente, ognuno con il suo contratto
     */
    private record Indice(Map<String, String> perToken, Map<String, String> perContratto, Map<String, Nft> altri, Set<String> etichette) {
    }

    private static final Indice VUOTO = new Indice(Map.of(), Map.of(), Map.of(), Set.of());
    private static volatile Indice indice = VUOTO;
    private static Object indiceDi;
    private static long versione = -1;
    private static int quanti = -1;

    /** Dimentica i nomi, che si rileggono alla prossima richiesta. Si rifanno da soli quando cambiano i movimenti: serve a chi cambia il nome di una moneta dentro le righe. */
    static synchronized void Dimentica() {
        indiceDi = null;
    }

    private static synchronized Indice Attuale() {
        Map<String, String[]> m = Principale.MappaCryptoWallet;
        if (m == null) return VUOTO;
        if (indiceDi == m && versione == Principale.VersioneMovimenti && quanti == m.size()) return indice;
        try {
            int n = m.size();
            indice = Leggi(m.values());
            indiceDi = m;
            versione = Principale.VersioneMovimenti;
            quanti = n;
        } catch (RuntimeException e) {
            //Un'importazione sta scrivendo mentre una tabella si ridisegna: per ora valgono i nomi di prima, al prossimo disegno si rileggono
            return indice;
        }
        return indice;
    }

    private static Indice Leggi(Iterable<String[]> movimenti) {
        Indice x = new Indice(new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashSet<>());
        for (String[] v : movimenti) {
            if (v == null || v.length < 29) continue;
            Aggiungi(v, 8, v[25], x);
            Aggiungi(v, 11, v[27], x);
        }
        return x;
    }

    /** I movimenti sono in ordine di data: di due nomi dello stesso contratto resta il più recente. */
    private static void Aggiungi(String[] v, int c, String esteso, Indice x) {
        IdentitaNFT.Identita i = IdentitaNFT.Leggi(v[c]);
        if (i != null && !i.etichetta().isEmpty()) x.etichette.add(ConEtichetta(i));
        if (!"NFT".equalsIgnoreCase(v[c + 1]) || v[c] == null) return;
        String nome = Pulisci(esteso);
        if (i != null) {
            if (nome.isEmpty()) return;
            if (i.tokenId() != null) x.perToken.put(SenzaEtichetta(i), nome);
            x.perContratto.put(Contratto(i), nome);
            return;
        }
        String moneta = SenzaSegno(v[c]);
        Matcher m = FUORI_DA_EVM.matcher(moneta);
        if (!m.matches()) return;
        String rete = Funzioni.TrovaReteDaIMovimento(v);
        x.altri.put(moneta, new Nft(Insieme(Pulisci(m.group(1)), nome), "", (rete == null || rete.isBlank() ? "" : rete + ":") + m.group(2), false));
    }
}
