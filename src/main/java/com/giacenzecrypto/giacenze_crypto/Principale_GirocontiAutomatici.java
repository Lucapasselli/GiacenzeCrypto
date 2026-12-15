package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Classificazione automatica, a fine importazione, dei trasferimenti fra due wallet propri (PTW/DTW) di cui il programma
 * ha una <b>prova</b> e non solo una somiglianza (decisione dell'utente del 15/12/2026: solo le regole A, B e C).
 *
 * <p>Il pulsante <i>Assegnazione Automatica</i> (FASE 1) abbina per moneta, tempo e quantità. Qui invece si abbina solo
 * se i dati del prelievo e del deposito si incontrano:</p>
 * <ul>
 *   <li><b>A</b>: due righe on-chain con lo stesso hash, la stessa moneta e gli indirizzi incrociati (la controparte
 *       del prelievo è il wallet del deposito e viceversa);</li>
 *   <li><b>B</b>: le due righe portano lo stesso hash, in {@code [24]} oppure nella nota {@code [21]} (il «Trans ID» del
 *       Crypto.com App, o quello che {@link Principale_DatiTrasferimento} scrive per OKX e Binance): la stessa
 *       transazione vista dai due lati, anche fra due exchange;</li>
 *   <li><b>C</b>: una riga on-chain e una di Binance (report fiscale) che nomina in {@code [36]} il wallet on-chain; se
 *       è un deposito su Binance deve coincidere anche l'indirizzo di destinazione {@code [37]} con la controparte
 *       del prelievo on-chain. Senza hash qui si chiedono anche la finestra di tempo delle tolleranze di
 *       {@link ParametriAbbinamento}.</li>
 * </ul>
 * <p>Regole comuni, da non allentare: la coppia deve essere <b>unica da entrambi i lati</b> (nessun altro candidato per il
 * prelievo né per il deposito), stessa moneta, wallet diversi, quantità ricevuta non superiore a quella inviata e
 * differenza sotto la tolleranza percentuale (la differenza diventa la commissione, mai un reward inventato). Le
 * coppie con una data in un anno con una dichiarazione definitiva restano da classificare. Il trasferimento fra reti
 * diverse (bridge) e il resto dei casi restano al pulsante manuale. Si agisce solo se almeno una delle due righe è nuova
 * di questa importazione. Test: {@code Principale_GirocontiAutomaticiTest}.</p>
 */
public final class Principale_GirocontiAutomatici {

    private Principale_GirocontiAutomatici() {
    }

    /** Lunghezza minima di un hash perché sia una prova: esclude gli id di operazione degli exchange (bill, ordini). */
    private static final int LUNGHEZZA_MIN_HASH = 40;

    /** Hash in chiaro dentro un testo: esadecimale a 64 cifre (con o senza 0x) oppure base58 lungo (Solana). */
    private static final Pattern HASH_NEL_TESTO = Pattern.compile("(?:0x)?[0-9a-fA-F]{64}|[1-9A-HJ-NP-Za-km-z]{80,90}");

    /** Gli abbinamenti fatti durante l'importazione corrente (testo per il resoconto), azzerati da {@link Importazioni#AzzeraContatori()}. */
    public static final List<String> Abbinati = java.util.Collections.synchronizedList(new ArrayList<>());

    /** Righe dell'elenco mostrate nel resoconto: il resto è nel log. */
    static final int NEL_RESOCONTO = 30;

    /** Sostituibile nei test: le tolleranze (finestra, differenza massima). {@code null} = niente abbinamento. */
    static java.util.function.Supplier<ParametriAbbinamento.Parametri> Parametri = ParametriAbbinamento::Carica;

    /** Ultima regola che ha provato un abbinamento (A, B, C), solo per il testo del resoconto e per i test. */
    private record Prova(String regola) {
    }

    /**
     * Classifica i trasferimenti provati che coinvolgono almeno una delle righe appena importate.
     * @param nuove le righe scritte dall'importazione (anche non classificabili: si scartano da sole)
     * @return quante coppie sono state classificate
     */
    public static int ClassificaDopoImport(Collection<String[]> nuove) {
        if (nuove == null || nuove.isEmpty()) return 0;
        Set<String> id = new LinkedHashSet<>();
        for (String[] v : nuove) {
            if (v != null && v.length > 0 && v[0] != null) id.add(v[0]);
        }
        return Classifica(Principale.MappaCryptoWallet, id, Principale_Derivati.AnniConDefinitiva.get());
    }

    /**
     * Il lavoro vero, con mappa e anni bloccati passati dal chiamante.
     * @param mappa i movimenti
     * @param idNuovi gli ID delle righe appena importate: una coppia si considera solo se ne contiene almeno uno
     * @param anniBloccati anni con una dichiarazione definitiva (le coppie con una data lì restano da classificare)
     */
    static int Classifica(Map<String, String[]> mappa, Set<String> idNuovi, Set<String> anniBloccati) {
        ParametriAbbinamento.Parametri par = Parametri.get();
        //Senza tolleranze valide nessun abbinamento (meglio nessuno che con tolleranze inventate)
        if (par == null) return 0;
        List<String[]> prelievi = new ArrayList<>();
        List<String[]> depositi = new ArrayList<>();
        for (String[] v : mappa.values()) {
            if (!Candidato(v, anniBloccati)) continue;
            String tipo = Tipo(v);
            if ("PC".equals(tipo)) prelievi.add(v);
            else if ("DC".equals(tipo)) depositi.add(v);
        }
        if (prelievi.isEmpty() || depositi.isEmpty()) return 0;
        Principale_DepositiPrelievi.Esito esito = new Principale_DepositiPrelievi.Esito(mappa);
        Set<String> usati = new LinkedHashSet<>();
        int fatte = 0;
        for (String[] p : prelievi) {
            if (usati.contains(p[0])) continue;
            //Candidati del prelievo, e il solo deposito se è unico
            String[] d = Unico(p, depositi, par, true);
            if (d == null || usati.contains(d[0])) continue;
            if (!idNuovi.contains(p[0]) && !idNuovi.contains(d[0])) continue;
            //Unico anche dal lato del deposito
            if (Unico(d, prelievi, par, false) != p) continue;
            Prova prova = Provata(p, d, par);
            if (prova == null) continue;
            String descrizione = Descrivi(p, d, prova);
            final String idP = p[0], idD = d[0];
            Boolean ok = esito.atomico("Giroconto automatico " + idP + " -> " + idD, () -> {
                GUI_ClassificazioneMovimento.CreaMovimentiTrasferimentosuWalletProprio(idP, idD);
                return true;
            }, false);
            if (Boolean.TRUE.equals(ok)) {
                usati.add(idP);
                usati.add(idD);
                fatte++;
                Abbinati.add(descrizione);
                LoggerGC.logInfo("[GirocontoAuto] " + descrizione);
            }
        }
        return fatte;
    }

    /**
     * Il solo partner provato di {@code x} fra {@code altri}, oppure {@code null} se non ce n'è nessuno o ce n'è più di uno.
     * @param xPrelievo vero se {@code x} è il prelievo (e {@code altri} i depositi)
     */
    private static String[] Unico(String[] x, List<String[]> altri, ParametriAbbinamento.Parametri par, boolean xPrelievo) {
        String[] trovato = null;
        for (String[] y : altri) {
            Prova pr = xPrelievo ? Provata(x, y, par) : Provata(y, x, par);
            if (pr == null) continue;
            if (trovato != null) return null;
            trovato = y;
        }
        return trovato;
    }

    /**
     * La regola che prova il trasferimento dal prelievo {@code p} al deposito {@code d}, o {@code null}.
     */
    private static Prova Provata(String[] p, String[] d, ParametriAbbinamento.Parametri par) {
        if (!Compatibili(p, d, par)) return null;
        boolean chainP = OnChain(p), chainD = OnChain(d);
        //A: due righe on-chain, stesso hash, stessa rete, indirizzi incrociati
        if (chainP && chainD) {
            if (!Uguali(Hash(p), Hash(d)) || Hash(p) == null) return null;
            if (p[34].isBlank() || !p[34].trim().equalsIgnoreCase(d[34].trim())) return null;
            String wp = IndirizzoWallet(p), wd = IndirizzoWallet(d);
            if (wp == null || wd == null) return null;
            if (!UgualiIndirizzi(p[30], wd) || !UgualiIndirizzi(d[30], wp)) return null;
            return new Prova("A");
        }
        //B: le due righe portano lo stesso hash (in [24] o nella nota), anche fra due exchange
        if (Intersecano(Hashes(p), Hashes(d))) return new Prova("B");
        //C: serve una riga on-chain e una di Binance che la nomina
        if (chainP == chainD) return null;
        String[] chain = chainP ? p : d;
        String[] altro = chainP ? d : p;
        String hash = Hash(chain);
        //C: l'altra riga nomina il wallet on-chain in [36], e ha già un hash che non lo smentisce
        String wc = IndirizzoWallet(chain);
        if (wc != null && !altro[36].isBlank() && UgualiIndirizzi(altro[36], wc)) {
            //Un hash diverso in [24] di entrambe le righe smentisce la coppia
            if (hash != null && Hash(altro) != null && !Uguali(hash, Hash(altro))) return null;
            //Deposito su Binance: anche la destinazione deve coincidere con la controparte del prelievo on-chain
            if (chainP) {
                if (altro[37].isBlank() || chain[30].isBlank() || !UgualiIndirizzi(altro[37], chain[30])) return null;
            }
            //Senza hash la sola prova è l'indirizzo: stretta anche la finestra di tempo
            long diff = Math.abs(FunzioniDate.ConvertiDatainLongMinuto(p[1]) - FunzioniDate.ConvertiDatainLongMinuto(d[1])) / 1000L;
            if (diff >= par.finestraPer(p[3], d[3])) return null;
            return new Prova("C");
        }
        return null;
    }

    /** Gli hash di una riga: quello di {@code [24]} (se è lungo abbastanza) e quelli scritti nella nota. */
    private static Set<String> Hashes(String[] v) {
        Set<String> s = new java.util.HashSet<>();
        String h = Hash(v);
        if (h != null) s.add(h);
        String nota = v[21];
        if (nota != null && !nota.isBlank()) {
            Matcher m = HASH_NEL_TESTO.matcher(nota);
            while (m.find()) {
                String n = NormalizzaHash(m.group());
                if (n != null) s.add(n);
            }
        }
        return s;
    }

    private static boolean Intersecano(Set<String> a, Set<String> b) {
        for (String x : a) if (b.contains(x)) return true;
        return false;
    }

    /** Condizioni comuni a tutte le regole: moneta, wallet, verso e quantità. */
    private static boolean Compatibili(String[] p, String[] d, ParametriAbbinamento.Parametri par) {
        if ((p[3] + p[4]).equalsIgnoreCase(d[3] + d[4])) return false;
        if (p[8] == null || d[11] == null || p[8].trim().isEmpty() || !p[8].trim().equals(d[11].trim())) return false;
        if (!p[26].isBlank() && !d[28].isBlank() && !p[26].trim().equalsIgnoreCase(d[28].trim())) return false;
        try {
            BigDecimal uscita = new BigDecimal(p[10].trim()).abs();
            BigDecimal entrata = new BigDecimal(d[13].trim()).abs();
            if (uscita.signum() == 0 || entrata.signum() == 0) return false;
            //Mai un deposito maggiore del prelievo: la differenza sarebbe un reward inventato dal programma
            if (entrata.compareTo(uscita) > 0) return false;
            BigDecimal percentuale = uscita.subtract(entrata).multiply(BigDecimal.valueOf(100))
                    .divide(uscita, 4, java.math.RoundingMode.HALF_UP);
            return percentuale.compareTo(par.differenzaMassimaPercentuale()) < 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** Una riga si può abbinare: PC/DC crypto non classificato, non automatico, non SCAM, e non in un anno con una definitiva. */
    private static boolean Candidato(String[] v, Set<String> anniBloccati) {
        if (v == null || v.length < Importazioni.ColonneTabella || v[0] == null) return false;
        String tipo = Tipo(v);
        if (!"PC".equals(tipo) && !"DC".equals(tipo)) return false;
        if (!v[18].isBlank()) return false;
        if (!Funzioni.isDepositoPrelievoClassificabile(v[0], v, false)) return false;
        if (v[1] != null && v[1].length() >= 4 && anniBloccati.contains(v[1].substring(0, 4))) return false;
        //Un NFT, o una riga già parte di un gruppo di movimenti collegati, non è un giroconto semplice
        return v[20].isBlank();
    }

    private static String Tipo(String[] v) {
        String[] s = v[0].split("_");
        return s.length > 4 ? s[4].trim() : "";
    }

    /** Riga di una blockchain: ha il blocco e un hash lungo. */
    private static boolean OnChain(String[] v) {
        return !v[23].isBlank() && Hash(v) != null;
    }

    /** L'hash di {@code [24]} normalizzato, o {@code null} se è troppo corto per essere una prova (id di un exchange). */
    private static String Hash(String[] v) {
        return NormalizzaHash(v[24]);
    }

    private static String NormalizzaHash(String h) {
        if (h == null) return null;
        String t = h.trim();
        if (t.length() < LUNGHEZZA_MIN_HASH) return null;
        boolean esadecimale = t.matches("(?:0x)?[0-9a-fA-F]+");
        if (esadecimale) {
            t = t.toLowerCase();
            if (t.startsWith("0x")) t = t.substring(2);
        }
        return t;
    }

    private static boolean Uguali(String a, String b) {
        return a != null && b != null && a.equals(b);
    }

    /** L'indirizzo del wallet on-chain: la prima parola del nome del wallet ({@code [3]}), se somiglia a un indirizzo. */
    private static String IndirizzoWallet(String[] v) {
        if (v[3] == null) return null;
        String t = v[3].trim();
        int spazio = t.indexOf(' ');
        if (spazio > 0) t = t.substring(0, spazio);
        return t.length() >= 20 ? t : null;
    }

    /** Uguaglianza di indirizzi: senza distinzione di maiuscole per gli esadecimali (0x…), esatta per gli altri (Solana, Bitcoin). */
    private static boolean UgualiIndirizzi(String a, String b) {
        if (a == null || b == null) return false;
        String x = a.trim(), y = b.trim();
        if (x.isEmpty() || y.isEmpty()) return false;
        return x.startsWith("0x") || x.startsWith("0X") ? x.equalsIgnoreCase(y) : x.equals(y);
    }

    private static String Descrivi(String[] p, String[] d, Prova prova) {
        String qta = new BigDecimal(d[13].trim()).abs().stripTrailingZeros().toPlainString();
        return p[1] + ": " + qta + " " + p[8].trim() + " da " + Nome(p) + " a " + Nome(d) + " (regola " + prova.regola() + ")";
    }

    private static String Nome(String[] v) {
        String n = v[3] == null ? "" : v[3].trim();
        return n.length() > 24 ? n.substring(0, 10) + "…" + n.substring(n.length() - 6) : n;
    }

    /** Paragrafo HTML per il riquadro del resoconto, o stringa vuota se non è stato abbinato nulla. */
    public static String TestoResoconto() {
        List<String> elenco;
        synchronized (Abbinati) {
            elenco = new ArrayList<>(Abbinati);
        }
        if (elenco.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("<b><center>TRASFERIMENTI FRA WALLET PROPRI CLASSIFICATI : ")
                .append(elenco.size()).append("</b><br><br>")
                .append("<center>Per queste coppie il prelievo e il deposito risultano la stessa transazione: stesso hash,")
                .append(" oppure l'indirizzo dell'altro wallet scritto nel file dell'exchange.<br>")
                .append("<center>Il programma le ha classificate come trasferimento fra wallet di proprietà.<br>")
                .append("<center>Annullando la classificazione di uno dei due movimenti la coppia torna da classificare.<br><br>");
        int n = 0;
        for (String r : elenco) {
            if (n == NEL_RESOCONTO) {
                sb.append("<center>e altri ").append(elenco.size() - n).append(", l'elenco completo è nel log<br>");
                break;
            }
            sb.append("<center>").append(r.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")).append("<br>");
            n++;
        }
        return sb.toString();
    }
}
