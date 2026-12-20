package com.giacenzecrypto.giacenze_crypto;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * L'estratto conto mensile della carta OKX (il PDF «OKX Card Statement» dell'app) come documento di supporto dei movimenti di
 * spesa già scaricati dal wallet della carta su X Layer ({@link Trans_XLayer}). Stessa idea di {@link EtherFi_SpeseCarta} e
 * {@link MiniPay_SpeseCarta}: il valore in euro del movimento, calcolato al prezzo di mercato del token speso, si sostituisce con
 * quello che la carta ha davvero addebitato, e nelle note finiscono esercente, addebito e spread (valore salvato meno valore
 * reale). L'istante del movimento non cambia: resta il regolamento sulla catena (decisione dell'utente del 09/10/2026).
 *
 * <p><b>Cosa c'è nell'estratto.</b> Per ogni spesa il giorno (senza ora), un identificativo di 24 cifre, l'esercente e l'importo
 * in euro. Il giorno è quello del regolamento: verificato su spese vere, autorizzate il giorno prima o la sera prima e regolate
 * sulla catena nel giorno scritto. L'identificativo contiene l'istante dell'autorizzazione all'ora di Pechino
 * ({@code 1} + {@code yyMMddHHmmss} + progressivo): verificato su una spesa la cui ora di autorizzazione era nota da
 * un'osservazione indipendente. Nome del titolare, indirizzo e numero della carta non si leggono: non servono e sono dati
 * personali.</p>
 *
 * <p><b>Come si abbina.</b> Una spesa può essere uscita dal wallet in <b>due gambe</b>: prima l'USDG libero (cashback, Earn),
 * poi l'aXlrUSDG depositato su Aave, a pochi minuti di distanza, e la somma delle due è l'addebito. Per ogni spesa si cercano
 * quindi una gamba sola o due gambe vicine ({@link #DISTANZA_PARTI_MS}), regolate dal giorno prima al giorno dopo quello
 * dell'estratto e non prima dell'autorizzazione, la cui somma dei valori salvati sta entro la tolleranza dall'addebito. Fra le
 * combinazioni possibili vince quella più vicina all'addebito, ma solo se le altre ne distano almeno {@link #MARGINE_SCELTA}, con
 * un'eccezione strutturale ({@link #Preferita}): una gamba USDG seguita da una gamba aXlrUSDG che insieme stanno nella tolleranza
 * vincono sulla sola gamba aXlrUSDG, perché la carta spende per primo l'USDG libero e lo scarto fra valore salvato e addebito
 * può essere dello stesso ordine della gamba USDG. Una gamba può spiegare una spesa sola: se due spese se la contendono non si sceglie. Le gambe di
 * polvere (valore salvato sotto un centesimo) non entrano nelle combinazioni e si aggregano alla spesa abbinata più vicina nel
 * tempo. Ciò che non quadra resta com'è e finisce nell'elenco dei non abbinati.</p>
 *
 * <p>Le righe positive dell'estratto (rimborsi) e quelle non in euro non si abbinano: si contano e si mostrano. Il totale
 * «Rewards earned» è solo un confronto con i cashback del wallet nel periodo e non si scrive da nessuna parte. Un pagamento già
 * abbinato si riconosce dal suo identificativo ({@code rif. <id>}) nelle note, quindi rileggere lo stesso estratto non cambia
 * niente.</p>
 *
 * <p>Nessuna Swing qui: la finestra sta in {@code Importazioni_Gestione}.</p>
 */
public class OKX_SpeseCarta {

    /** Inizio di ogni riga di note scritta qui. */
    static final String MARCATORE = "Carta OKX";
    static final String FONTE_PREZZO = "|||Personalizzato";
    /** Cifre dell'identificativo di una spesa nell'estratto. */
    static final int LUNGHEZZA_ID = 24;
    /** Tolleranza in rapporto all'addebito fra la somma dei valori salvati e l'addebito. */
    static final BigDecimal TOLLERANZA = new BigDecimal("0.03");
    /** Tolleranza minima in euro, per le spese piccole. */
    static final BigDecimal TOLLERANZA_MINIMA = new BigDecimal("0.03");
    /** Di quanto la seconda combinazione deve essere più lontana dall'addebito della prima perché si scelga la prima. */
    static final BigDecimal MARGINE_SCELTA = new BigDecimal("0.01");
    /** Sotto questo valore salvato una gamba è polvere. */
    static final BigDecimal POLVERE = new BigDecimal("0.01");
    /** Distanza massima fra le due gambe di una spesa. */
    static final long DISTANZA_PARTI_MS = 3 * 3600_000L;
    /** Distanza massima fra una gamba di polvere e la spesa a cui si aggrega. */
    static final long DISTANZA_POLVERE_MS = 3600_000L;
    /** Anticipo tollerato del regolamento sull'autorizzazione letta dall'identificativo (orologi diversi). */
    static final long ANTICIPO_AUTORIZZAZIONE_MS = 3600_000L;
    /** Ritardo massimo del regolamento sull'autorizzazione. */
    static final long RITARDO_AUTORIZZAZIONE_MS = 7L * 24 * 3600_000L;

    private static final ZoneId FUSO = ZoneId.of("Europe/Rome");
    private static final ZoneOffset FUSO_ID = ZoneOffset.ofHours(8);
    private static final DateTimeFormatter PERIODO = DateTimeFormatter.ofPattern("MMMM d, uuuu", Locale.ENGLISH);
    private static final DateTimeFormatter GIORNO = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    private static final DateTimeFormatter ISTANTE = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss");
    private static final List<String> MESI = List.of("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec");
    private static final Pattern RIGA_PERIODO = Pattern.compile("([A-Z][a-z]+ \\d{1,2}, \\d{4})\\s*-\\s*([A-Z][a-z]+ \\d{1,2}, \\d{4})");
    /** Mese abbreviato, cifre di giorno e identificativo (attaccate o no), resto della riga. */
    private static final Pattern RIGA_SPESA = Pattern.compile("^([A-Z][a-z]{2})\\s*(\\d[\\d ]*\\d)(.*)$");
    /** In fondo alla riga: importo con segno e valuta. */
    private static final Pattern IMPORTO_FINALE = Pattern.compile("^(.*?)\\s*([+-]\\s?[\\d,]+(?:\\.\\d+)?)\\s*([A-Z]{3})$");
    private static final Pattern PREMI = Pattern.compile("Rewards earned\\s*([+-]?[\\d,]+(?:\\.\\d+)?)\\s*EUR");
    private static final Pattern TOTALE_SPESE = Pattern.compile("Total spend\\s*([+-]?[\\d,]+(?:\\.\\d+)?)\\s*EUR");
    private static final Pattern RIFERIMENTO = Pattern.compile("rif\\. (\\d{" + LUNGHEZZA_ID + "})");

    /**
     * Una riga dell'estratto.
     * @param file indice del file da cui viene, per collegare il documento giusto
     * @param importo con segno, come nell'estratto: negativo per una spesa
     */
    record Riga(int file, LocalDate giorno, String id, String descrizione, BigDecimal importo, String valuta) {

        boolean isSpesa() {
            return importo.signum() < 0 && "EUR".equalsIgnoreCase(valuta);
        }

        BigDecimal addebito() {
            return importo.negate();
        }

        /** L'istante dell'autorizzazione letto dall'identificativo, {@code null} se l'identificativo non lo contiene. */
        Long autorizzazioneMs() {
            return AutorizzazioneDaId(id);
        }
    }

    /** Un estratto letto. */
    record Estratto(LocalDate dal, LocalDate al, List<Riga> righe, List<String> nonLette, BigDecimal premi, BigDecimal totaleSpese) {

        /** Somma delle spese lette, positiva. */
        BigDecimal speseLette() {
            BigDecimal t = BigDecimal.ZERO;
            for (Riga r : righe) {
                if (r.importo().signum() < 0) t = t.add(r.addebito());
            }
            return t;
        }
    }

    /** Una spesa dell'estratto con le gambe della catena che la spiegano. */
    static final class Abbinamento {
        final Riga pagamento;
        final List<String[]> movimenti = new ArrayList<>();
        final List<BigDecimal> salvati = new ArrayList<>();
        final List<BigDecimal> reali = new ArrayList<>();

        Abbinamento(Riga pagamento) {
            this.pagamento = pagamento;
        }

        BigDecimal salvato() {
            BigDecimal t = BigDecimal.ZERO;
            for (BigDecimal b : salvati) t = t.add(b);
            return t;
        }

        BigDecimal reale() {
            return pagamento.addebito().setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal spread() {
            return salvato().subtract(reale());
        }
    }

    /** Il risultato dell'analisi, prima di scrivere qualsiasi cosa. */
    static final class Piano {
        int spese = 0;
        int rimborsi = 0;
        int altreRighe = 0;
        int pagamentiGiaAbbinati = 0;
        int movimentiGiaAbbinati = 0;
        final List<Abbinamento> abbinamenti = new ArrayList<>();
        final List<String> nonAbbinati = new ArrayList<>();
        final List<String> avvisi = new ArrayList<>();
        BigDecimal premiDichiarati = null;
        BigDecimal cashbackCatena = BigDecimal.ZERO;

        BigDecimal totaleSalvato() {
            BigDecimal t = BigDecimal.ZERO;
            for (Abbinamento a : abbinamenti) t = t.add(a.salvato());
            return t;
        }

        BigDecimal totaleReale() {
            BigDecimal t = BigDecimal.ZERO;
            for (Abbinamento a : abbinamenti) t = t.add(a.reale());
            return t;
        }

        BigDecimal spreadPercentuale() {
            return MiniPay_SpeseCarta.Percentuale(totaleSalvato().subtract(totaleReale()), totaleReale());
        }

        int movimentiCorretti() {
            int n = 0;
            for (Abbinamento a : abbinamenti) n += a.movimenti.size();
            return n;
        }
    }

    //=====================================================================================================
    //=== LETTURA DEL FILE
    //=====================================================================================================

    /**
     * Il testo del PDF, pagina per pagina. Il lettore riceve i byte e non il percorso: OpenPDF mappa in memoria il file e su
     * Windows lo terrebbe bloccato (vedi CLAUDE.md, archivio delle dichiarazioni).
     */
    static String TestoDaPdf(byte[] pdf) throws IOException {
        StringBuilder s = new StringBuilder();
        try (PdfReader reader = new PdfReader(pdf)) {
            PdfTextExtractor estrattore = new PdfTextExtractor(reader);
            for (int i = 1; i <= reader.getNumberOfPages(); i++) {
                s.append(estrattore.getTextFromPage(i)).append('\n');
            }
        }
        return s.toString();
    }

    /**
     * Legge il testo di un estratto.
     * @param file indice del file, riportato in ogni riga
     * @throws IllegalArgumentException se il testo non è quello di un estratto della carta OKX
     */
    static Estratto Leggi(String testo, int file) {
        if (testo == null || !testo.contains("OKX Card Statement")) {
            throw new IllegalArgumentException("Il file non e' un estratto conto della carta OKX (manca \"OKX Card Statement\").");
        }
        Matcher mp = RIGA_PERIODO.matcher(testo);
        if (!mp.find()) throw new IllegalArgumentException("Non trovo il periodo dell'estratto (STATEMENT PERIOD).");
        LocalDate dal, al;
        try {
            dal = LocalDate.parse(mp.group(1), PERIODO);
            al = LocalDate.parse(mp.group(2), PERIODO);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Periodo dell'estratto non leggibile: " + mp.group());
        }
        List<Riga> righe = new ArrayList<>();
        List<String> nonLette = new ArrayList<>();
        for (String r : testo.replace("\r", "").split("\n")) {
            String riga = r.trim();
            Matcher m = RIGA_SPESA.matcher(riga);
            if (!m.matches() || MESI.indexOf(m.group(1).toLowerCase(Locale.ROOT)) < 0) continue;
            Riga letta = LeggiRiga(m, dal, al, file);
            if (letta == null) nonLette.add(riga);
            else righe.add(letta);
        }
        return new Estratto(dal, al, righe, nonLette, Importo(PREMI, testo), Importo(TOTALE_SPESE, testo));
    }

    /** Una riga di spesa, {@code null} se giorno e identificativo non si separano in un modo solo. */
    private static Riga LeggiRiga(Matcher m, LocalDate dal, LocalDate al, int file) {
        int mese = MESI.indexOf(m.group(1).toLowerCase(Locale.ROOT)) + 1;
        String cifre = m.group(2).replace(" ", "");
        String resto = m.group(3);
        Matcher mi = IMPORTO_FINALE.matcher(resto);
        if (!mi.matches()) return null;
        BigDecimal importo = MiniPay_SpeseCarta.Numero(mi.group(2).replace(" ", "").replace(",", ""));
        if (importo == null) return null;
        Riga trovata = null;
        //Il giorno ha una o due cifre e l'identificativo 24: le cifre in piu' sono l'inizio dell'esercente ("7-ELEVEN")
        for (int lg = 1; lg <= 2; lg++) {
            if (cifre.length() < lg + LUNGHEZZA_ID) continue;
            int giorno = Integer.parseInt(cifre.substring(0, lg));
            String id = cifre.substring(lg, lg + LUNGHEZZA_ID);
            LocalDate data = DataNelPeriodo(mese, giorno, dal, al);
            if (data == null || AutorizzazioneDaId(id) == null) continue;
            String descrizione = MiniPay_SpeseCarta.Spazi(cifre.substring(lg + LUNGHEZZA_ID) + mi.group(1));
            if (trovata != null) return null;
            trovata = new Riga(file, data, id, descrizione, importo, mi.group(3));
        }
        return trovata;
    }

    /** Il giorno nel periodo dell'estratto (che può stare a cavallo d'anno), {@code null} se non ci cade. */
    private static LocalDate DataNelPeriodo(int mese, int giorno, LocalDate dal, LocalDate al) {
        for (int anno = dal.getYear(); anno <= al.getYear(); anno++) {
            try {
                LocalDate d = LocalDate.of(anno, mese, giorno);
                if (!d.isBefore(dal) && !d.isAfter(al)) return d;
            } catch (java.time.DateTimeException e) {
                return null;
            }
        }
        return null;
    }

    /** L'autorizzazione dall'identificativo ({@code 1} + {@code yyMMddHHmmss} all'ora di Pechino), {@code null} se non torna. */
    static Long AutorizzazioneDaId(String id) {
        if (id == null || id.length() != LUNGHEZZA_ID || id.charAt(0) != '1') return null;
        try {
            LocalDateTime t = LocalDateTime.of(2000 + Integer.parseInt(id.substring(1, 3)), Integer.parseInt(id.substring(3, 5)),
                    Integer.parseInt(id.substring(5, 7)), Integer.parseInt(id.substring(7, 9)), Integer.parseInt(id.substring(9, 11)),
                    Integer.parseInt(id.substring(11, 13)));
            return t.toInstant(FUSO_ID).toEpochMilli();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static BigDecimal Importo(Pattern p, String testo) {
        Matcher m = p.matcher(testo);
        return m.find() ? MiniPay_SpeseCarta.Numero(m.group(1).replace(",", "")) : null;
    }

    /** Il nome del wallet della carta nei movimenti. */
    static String NomeWallet(String wallet) {
        return wallet.trim() + " (" + Trans_XLayer.RETE + ")";
    }

    /** Il momento del movimento più recente del wallet, 0 se non ce ne sono. */
    static long UltimoMovimentoMs(Map<String, String[]> archivio, String wallet) {
        String nome = NomeWallet(wallet);
        long massimo = 0;
        for (String[] v : archivio.values()) {
            if (v == null || v.length <= 3 || v[3] == null || !nome.equalsIgnoreCase(v[3].trim())) continue;
            massimo = Math.max(massimo, MiniPay_SpeseCarta.Istante(v));
        }
        return massimo;
    }

    /** L'ultimo giorno coperto dagli estratti. */
    static LocalDate UltimoGiorno(List<Estratto> estratti) {
        LocalDate massimo = null;
        for (Estratto e : estratti) {
            if (massimo == null || e.al().isAfter(massimo)) massimo = e.al();
        }
        return massimo;
    }

    //=====================================================================================================
    //=== ANALISI
    //=====================================================================================================

    /** Una combinazione di gambe che spiega una spesa, con la distanza della sua somma dall'addebito. */
    private record Opzione(List<String[]> gambe, BigDecimal distanza) {}

    /**
     * Cerca per ogni spesa degli estratti le gambe della catena che la spiegano. Non modifica niente.
     *
     * @param estratti gli estratti letti con {@link #Leggi}
     * @param archivio i movimenti ({@code Principale.MappaCryptoWallet})
     * @param wallet l'indirizzo del wallet della carta
     */
    static Piano Pianifica(List<Estratto> estratti, Map<String, String[]> archivio, String wallet) {
        Piano piano = new Piano();
        Set<String> giaScritti = RiferimentiGiaScritti(archivio.values());
        String nome = NomeWallet(wallet);

        //1. Le spese da abbinare, senza doppioni fra estratti che si sovrappongono
        List<Riga> pagamenti = new ArrayList<>();
        Set<String> visti = new HashSet<>();
        for (Estratto e : estratti) {
            if (piano.premiDichiarati == null) piano.premiDichiarati = e.premi();
            else if (e.premi() != null) piano.premiDichiarati = piano.premiDichiarati.add(e.premi());
            if (e.totaleSpese() != null && e.totaleSpese().abs().compareTo(e.speseLette()) != 0) {
                piano.avvisi.add("Estratto dal " + e.dal().format(GIORNO) + " al " + e.al().format(GIORNO) + ": le spese lette sommano "
                        + MiniPay_SpeseCarta.Importo(e.speseLette()) + " EUR, il totale dell'estratto e' "
                        + MiniPay_SpeseCarta.Importo(e.totaleSpese().abs()) + " EUR: qualche riga non e' stata letta.");
            }
            for (String s : e.nonLette()) piano.nonAbbinati.add("Riga non leggibile dell'estratto: " + s);
            for (Riga r : e.righe()) {
                if (!visti.add(r.id())) continue;
                if (!r.isSpesa()) {
                    if (r.importo().signum() > 0) piano.rimborsi++;
                    else piano.altreRighe++;
                    piano.nonAbbinati.add("Riga " + Descrivi(r) + ": " + (r.importo().signum() > 0 ? "rimborso" : "riga non in euro")
                            + ", non abbinata");
                    continue;
                }
                piano.spese++;
                if (giaScritti.contains(r.id())) piano.pagamentiGiaAbbinati++;
                else pagamenti.add(r);
            }
        }

        //2. Le gambe di spesa del wallet ancora libere, e il cashback del periodo per il confronto
        List<String[]> gambe = new ArrayList<>();
        List<String[]> polvere = new ArrayList<>();
        for (String[] v : archivio.values()) {
            if (v == null || v.length <= 21 || v[3] == null || !nome.equalsIgnoreCase(v[3].trim())) continue;
            if (isCashback(v) && NelPeriodo(MiniPay_SpeseCarta.Istante(v), estratti)) {
                BigDecimal c = MiniPay_SpeseCarta.Numero(v[15]);
                if (c != null) piano.cashbackCatena = piano.cashbackCatena.add(c);
            }
            if (!isSpesaCarta(v)) continue;
            if (v[21] != null && v[21].contains(MARCATORE)) {
                piano.movimentiGiaAbbinati++;
                continue;
            }
            if (MiniPay_SpeseCarta.Istante(v) == 0) continue;
            if (Salvato(v).compareTo(POLVERE) < 0) polvere.add(v);
            else gambe.add(v);
        }
        gambe.sort((a, b) -> Long.compare(MiniPay_SpeseCarta.Istante(a), MiniPay_SpeseCarta.Istante(b)));

        //3. Le combinazioni possibili di ogni spesa
        Map<Riga, List<Opzione>> opzioni = new HashMap<>();
        for (Riga p : pagamenti) opzioni.put(p, Opzioni(p, gambe));

        //4. Si assegna solo cio' che e' univoco: la migliore combinazione distinta dalle altre, con gambe che nessun'altra spesa
        //ancora aperta puo' usare. Si ripete finche' qualcosa si assegna, perche' un'assegnazione libera le altre.
        Set<String[]> usate = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        List<Riga> aperte = new ArrayList<>(pagamenti);
        Map<Riga, String> motivo = new HashMap<>();
        boolean progresso = true;
        while (progresso) {
            progresso = false;
            for (Riga p : new ArrayList<>(aperte)) {
                List<Opzione> libere = Libere(opzioni.get(p), usate);
                if (libere.isEmpty()) {
                    motivo.put(p, "nessun movimento della catena dal giorno prima al giorno dopo, non anteriore all'autorizzazione,"
                            + " con un valore coerente (catena non ancora scaricata?)");
                    aperte.remove(p);
                    continue;
                }
                Opzione scelta = Preferita(libere);
                if (scelta == null) {
                    motivo.put(p, "piu' combinazioni di movimenti ugualmente plausibili, non scelgo");
                    continue;
                }
                if (Contesa(scelta, p, aperte, opzioni, usate)) {
                    motivo.put(p, "i suoi movimenti potrebbero spiegare anche un'altra spesa, non scelgo");
                    continue;
                }
                Abbinamento a = new Abbinamento(p);
                for (String[] g : scelta.gambe()) {
                    a.movimenti.add(g);
                    usate.add(g);
                }
                piano.abbinamenti.add(a);
                aperte.remove(p);
                motivo.remove(p);
                progresso = true;
            }
        }
        for (Riga p : pagamenti) {
            String m = motivo.get(p);
            if (m != null) piano.nonAbbinati.add("Spesa " + Descrivi(p) + ": " + m);
        }

        //5. La polvere va con la spesa abbinata piu' vicina nel tempo, se ce n'e' una sola abbastanza vicina
        for (String[] d : polvere) {
            long t = MiniPay_SpeseCarta.Istante(d);
            Abbinamento migliore = null;
            long distanzaMigliore = Long.MAX_VALUE;
            boolean pari = false;
            for (Abbinamento a : piano.abbinamenti) {
                for (String[] g : a.movimenti) {
                    long dist = Math.abs(MiniPay_SpeseCarta.Istante(g) - t);
                    if (dist > DISTANZA_POLVERE_MS) continue;
                    if (dist < distanzaMigliore) {
                        distanzaMigliore = dist;
                        pari = false;
                        migliore = a;
                    } else if (dist == distanzaMigliore && migliore != a) {
                        pari = true;
                    }
                }
            }
            if (migliore != null && !pari) migliore.movimenti.add(d);
        }

        //6. Valori: il reale si divide fra le gambe in proporzione al salvato, il resto dell'arrotondamento sulla gamba maggiore
        for (Abbinamento a : piano.abbinamenti) {
            a.movimenti.sort((x, y) -> Long.compare(MiniPay_SpeseCarta.Istante(x), MiniPay_SpeseCarta.Istante(y)));
            Ripartisci(a);
        }
        piano.abbinamenti.sort((x, y) -> Long.compare(MiniPay_SpeseCarta.Istante(x.movimenti.get(0)),
                MiniPay_SpeseCarta.Istante(y.movimenti.get(0))));

        //7. Le gambe del periodo rimaste senza spesa
        for (String[] g : gambe) {
            if (!usate.contains(g) && NelPeriodo(MiniPay_SpeseCarta.Istante(g), estratti)) {
                piano.nonAbbinati.add("Movimento " + g[1] + " " + g[10] + " " + g[8] + " (" + MiniPay_SpeseCarta.Importo(Salvato(g))
                        + " EUR): nessuna spesa dell'estratto lo spiega");
            }
        }
        return piano;
    }

    /** Le combinazioni di una o due gambe che spiegano la spesa, dalla più vicina all'addebito. */
    private static List<Opzione> Opzioni(Riga p, List<String[]> gambe) {
        List<String[]> candidate = new ArrayList<>();
        Long autorizzazione = p.autorizzazioneMs();
        for (String[] g : gambe) {
            long t = MiniPay_SpeseCarta.Istante(g);
            LocalDate giorno = Instant.ofEpochMilli(t).atZone(FUSO).toLocalDate();
            if (giorno.isBefore(p.giorno().minusDays(1)) || giorno.isAfter(p.giorno().plusDays(1))) continue;
            if (autorizzazione != null && (t < autorizzazione - ANTICIPO_AUTORIZZAZIONE_MS
                    || t > autorizzazione + RITARDO_AUTORIZZAZIONE_MS)) continue;
            candidate.add(g);
        }
        BigDecimal addebito = p.addebito();
        BigDecimal tolleranza = addebito.multiply(TOLLERANZA).max(TOLLERANZA_MINIMA);
        List<Opzione> opzioni = new ArrayList<>();
        for (int i = 0; i < candidate.size(); i++) {
            AggiungiSeCoerente(opzioni, List.<String[]>of(candidate.get(i)), addebito, tolleranza);
            for (int j = i + 1; j < candidate.size(); j++) {
                long distanza = Math.abs(MiniPay_SpeseCarta.Istante(candidate.get(j)) - MiniPay_SpeseCarta.Istante(candidate.get(i)));
                if (distanza <= DISTANZA_PARTI_MS) {
                    AggiungiSeCoerente(opzioni, List.<String[]>of(candidate.get(i), candidate.get(j)), addebito, tolleranza);
                }
            }
        }
        opzioni.sort((a, b) -> a.distanza().compareTo(b.distanza()));
        return opzioni;
    }

    private static void AggiungiSeCoerente(List<Opzione> opzioni, List<String[]> gambe, BigDecimal addebito, BigDecimal tolleranza) {
        BigDecimal somma = BigDecimal.ZERO;
        for (String[] g : gambe) somma = somma.add(Salvato(g));
        BigDecimal distanza = somma.subtract(addebito).abs();
        if (distanza.compareTo(tolleranza) <= 0) opzioni.add(new Opzione(gambe, distanza));
    }

    /**
     * La combinazione da scegliere fra quelle libere (ordinate dalla più vicina all'addebito), {@code null} se ambigua.
     * <p>La più vicina vince se nessun'altra ne dista meno di {@link #MARGINE_SCELTA} in più. Eccezione: la coppia di una gamba
     * USDG seguita da una gamba aXlrUSDG e la sola gamba aXlrUSDG della stessa coppia non si fanno concorrenza, e vince la coppia
     * (la carta spende per primo l'USDG libero). Le altre combinazioni restano in gara con la coppia.</p>
     */
    private static Opzione Preferita(List<Opzione> libere) {
        if (libere.isEmpty()) return null;
        Opzione scelta = libere.get(0);
        Opzione gemella = null;
        for (Opzione o : libere) {
            if (o == scelta) continue;
            if (CoppiaUsdgPoiAToken(o) && o.gambe().size() == 2 && scelta.gambe().size() == 1 && o.gambe().get(1) == scelta.gambe().get(0)) {
                gemella = scelta;
                scelta = o;
                break;
            }
            if (CoppiaUsdgPoiAToken(scelta) && o.gambe().size() == 1 && o.gambe().get(0) == scelta.gambe().get(1)) {
                gemella = o;
                break;
            }
        }
        for (Opzione o : libere) {
            if (o == scelta || o == gemella) continue;
            if (o.distanza().subtract(scelta.distanza()).compareTo(MARGINE_SCELTA) < 0) return null;
        }
        return scelta;
    }

    /** Due gambe: la prima in USDG, la seconda (non anteriore) in aXlrUSDG. */
    private static boolean CoppiaUsdgPoiAToken(Opzione o) {
        if (o.gambe().size() != 2) return false;
        String[] a = o.gambe().get(0), b = o.gambe().get(1);
        if (MiniPay_SpeseCarta.Istante(a) > MiniPay_SpeseCarta.Istante(b)) return false;
        return "USDG".equalsIgnoreCase(a[8].trim()) && "aXlrUSDG".equalsIgnoreCase(b[8].trim());
    }

    private static List<Opzione> Libere(List<Opzione> opzioni, Set<String[]> usate) {
        List<Opzione> libere = new ArrayList<>();
        for (Opzione o : opzioni) {
            boolean libera = true;
            for (String[] g : o.gambe()) {
                if (usate.contains(g)) libera = false;
            }
            if (libera) libere.add(o);
        }
        return libere;
    }

    /** Una gamba della scelta compare fra le combinazioni ancora libere di un'altra spesa aperta. */
    private static boolean Contesa(Opzione scelta, Riga p, List<Riga> aperte, Map<Riga, List<Opzione>> opzioni, Set<String[]> usate) {
        for (Riga altra : aperte) {
            if (altra == p) continue;
            for (Opzione o : Libere(opzioni.get(altra), usate)) {
                for (String[] g : o.gambe()) {
                    for (String[] s : scelta.gambe()) {
                        if (g == s) return true;
                    }
                }
            }
        }
        return false;
    }

    /** Divide l'addebito fra le gambe in proporzione al valore salvato; il resto dell'arrotondamento va sulla gamba maggiore. */
    static void Ripartisci(Abbinamento a) {
        a.salvati.clear();
        a.reali.clear();
        BigDecimal totaleSalvato = BigDecimal.ZERO;
        int maggiore = 0;
        for (int i = 0; i < a.movimenti.size(); i++) {
            BigDecimal s = Salvato(a.movimenti.get(i)).setScale(2, RoundingMode.HALF_UP);
            a.salvati.add(s);
            totaleSalvato = totaleSalvato.add(s);
            if (s.compareTo(a.salvati.get(maggiore)) > 0) maggiore = i;
        }
        BigDecimal reale = a.reale();
        BigDecimal assegnato = BigDecimal.ZERO;
        for (int i = 0; i < a.movimenti.size(); i++) {
            BigDecimal quota = totaleSalvato.signum() == 0
                    ? (i == maggiore ? reale : BigDecimal.ZERO)
                    : reale.multiply(a.salvati.get(i)).divide(totaleSalvato, 2, RoundingMode.HALF_UP);
            a.reali.add(quota);
            assegnato = assegnato.add(quota);
        }
        a.reali.set(maggiore, a.reali.get(maggiore).add(reale.subtract(assegnato)));
    }

    //=====================================================================================================
    //=== SCRITTURA
    //=====================================================================================================

    /**
     * Applica il piano: valore e note di ogni gamba (con lo storico delle modifiche) e collegamento dell'estratto da cui viene la
     * spesa a tutto il gruppo della gamba.
     * @param idDocumenti per ogni file (stesso indice di {@link Riga#file()}) il documento di supporto registrato, {@code 0} se
     *                    la registrazione non è riuscita
     * @return quanti movimenti sono stati modificati
     */
    static int Applica(Piano piano, int[] idDocumenti) {
        int n = 0;
        for (Abbinamento a : piano.abbinamenti) {
            int idDocumento = a.pagamento.file() < idDocumenti.length ? idDocumenti[a.pagamento.file()] : 0;
            for (int i = 0; i < a.movimenti.size(); i++) {
                String[] v = a.movimenti.get(i);
                String note = v[21] == null ? "" : v[21];
                String nuove = Note(a, i);
                GUI_ModificaMovimento.ScriviSoloPrezzoENote(v, a.reali.get(i).toPlainString(),
                        note.isBlank() ? nuove : note + "<br>" + nuove, true, FONTE_PREZZO);
                if (idDocumento > 0) DocumentiFonte.CollegaAlGruppo(v, idDocumento);
                n++;
            }
        }
        return n;
    }

    /** Il testo da aggiungere alle note della gamba {@code i}. Niente ';' (il file dei movimenti li cancella). */
    static String Note(Abbinamento a, int i) {
        Riga p = a.pagamento;
        String etichetta = MARCATORE + (a.movimenti.size() > 1 ? " " + (i + 1) + "/" + a.movimenti.size() : "");
        StringBuilder s = new StringBuilder(etichetta).append(": ").append(p.descrizione().isBlank() ? "-" : p.descrizione())
                .append(", spesa del ").append(p.giorno().format(GIORNO));
        Long aut = p.autorizzazioneMs();
        if (aut != null) s.append(", autorizzata il ").append(Instant.ofEpochMilli(aut).atZone(FUSO).format(ISTANTE));
        s.append(", addebito ").append(MiniPay_SpeseCarta.Importo(p.addebito())).append(" EUR");
        if (a.movimenti.size() > 1) s.append(", quota di questo movimento ").append(MiniPay_SpeseCarta.Importo(a.reali.get(i))).append(" EUR");
        s.append(", rif. ").append(p.id());
        BigDecimal salvato = a.salvati.get(i);
        BigDecimal reale = a.reali.get(i);
        BigDecimal spread = salvato.subtract(reale);
        s.append("<br>").append(etichetta).append(": valore salvato ").append(MiniPay_SpeseCarta.Importo(salvato))
                .append(" EUR, valore reale ").append(MiniPay_SpeseCarta.Importo(reale)).append(" EUR, spread ")
                .append(MiniPay_SpeseCarta.Segno(spread)).append(" EUR (")
                .append(MiniPay_SpeseCarta.Segno(MiniPay_SpeseCarta.Percentuale(spread, reale))).append("%)");
        return s.toString().replace(";", ",");
    }

    //=====================================================================================================
    //=== RIEPILOGO
    //=====================================================================================================

    /**
     * Il riepilogo per l'utente (HTML): una riga per gamba con valore salvato, reale e spread, totali, conteggi e diagnosi.
     * @param massimoNonAbbinati quante righe di diagnosi mostrare al massimo
     */
    static String RiepilogoHtml(Piano p, int massimoNonAbbinati) {
        StringBuilder h = new StringBuilder("<div style='width:760px'>");
        for (String a : p.avvisi) h.append("<b>").append(MiniPay_SpeseCarta.Html(a)).append("</b><br>");
        if (!p.avvisi.isEmpty()) h.append("<br>");
        if (!p.abbinamenti.isEmpty()) {
            h.append("<table border='1' cellspacing='0' cellpadding='3'><tr><th>Movimento</th><th>Token</th><th>Spesa</th>")
                    .append("<th>Esercente</th><th>Addebito</th><th>Salvato EUR</th><th>Reale EUR</th><th>Spread EUR</th></tr>");
            for (Abbinamento a : p.abbinamenti) {
                for (int i = 0; i < a.movimenti.size(); i++) {
                    String[] v = a.movimenti.get(i);
                    h.append("<tr><td>").append(MiniPay_SpeseCarta.Html(v[1])).append("</td><td>").append(MiniPay_SpeseCarta.Html(v[8]))
                            .append("</td><td>").append(i == 0 ? a.pagamento.giorno().format(GIORNO) : "").append("</td><td>")
                            .append(i == 0 ? MiniPay_SpeseCarta.Html(a.pagamento.descrizione()) : "(" + (i + 1) + "/" + a.movimenti.size() + ")")
                            .append("</td><td align='right'>").append(i == 0 ? MiniPay_SpeseCarta.Importo(a.pagamento.addebito()) : "")
                            .append("</td><td align='right'>").append(MiniPay_SpeseCarta.Importo(a.salvati.get(i)))
                            .append("</td><td align='right'>").append(MiniPay_SpeseCarta.Importo(a.reali.get(i)))
                            .append("</td><td align='right'>").append(MiniPay_SpeseCarta.Segno(a.salvati.get(i).subtract(a.reali.get(i))))
                            .append("</td></tr>");
                }
            }
            BigDecimal diff = p.totaleSalvato().subtract(p.totaleReale());
            h.append("<tr><td colspan='5'><b>Totale</b></td><td align='right'><b>").append(MiniPay_SpeseCarta.Importo(p.totaleSalvato()))
                    .append("</b></td><td align='right'><b>").append(MiniPay_SpeseCarta.Importo(p.totaleReale()))
                    .append("</b></td><td align='right'><b>").append(MiniPay_SpeseCarta.Segno(diff)).append("</b></td></tr></table><br>");
            h.append("Spread complessivo: <b>").append(MiniPay_SpeseCarta.Segno(diff)).append(" EUR (")
                    .append(MiniPay_SpeseCarta.Segno(p.spreadPercentuale())).append("%)</b> su ").append(p.abbinamenti.size())
                    .append(p.abbinamenti.size() == 1 ? " spesa" : " spese").append(" e ").append(p.movimentiCorretti())
                    .append(" movimenti.<br>");
            h.append("<i>Spread = valore salvato sul movimento meno valore reale della spesa: positivo vuol dire che il movimento"
                    + " era valorizzato piu' della spesa.<br>Una spesa pagata in due movimenti (prima l'USDG libero, poi"
                    + " l'aXlrUSDG) divide l'addebito in proporzione al valore salvato.<br>L'orario dei movimenti non cambia: resta"
                    + " quello del regolamento sulla catena.</i><br>");
        }
        h.append("<br>Spese lette: <b>").append(p.spese).append("</b>. Gia' abbinate in passato: <b>").append(p.pagamentiGiaAbbinati)
                .append("</b>. Rimborsi: <b>").append(p.rimborsi).append("</b>. Righe non in euro: <b>").append(p.altreRighe)
                .append("</b>.<br>");
        if (p.premiDichiarati != null) {
            h.append("Rewards earned dell'estratto: <b>").append(MiniPay_SpeseCarta.Importo(p.premiDichiarati))
                    .append(" EUR</b>, cashback del wallet della carta nello stesso periodo: <b>")
                    .append(MiniPay_SpeseCarta.Importo(p.cashbackCatena)).append(" EUR</b> (solo un confronto, non si scrive).<br>");
        }
        if (!p.nonAbbinati.isEmpty()) {
            h.append("<br><b>Non abbinati (").append(p.nonAbbinati.size()).append("), non vengono toccati:</b><br>");
            int n = 0;
            for (String s : p.nonAbbinati) {
                if (n++ >= massimoNonAbbinati) {
                    h.append("... e altri ").append(p.nonAbbinati.size() - massimoNonAbbinati).append(".<br>");
                    break;
                }
                h.append("&bull; ").append(MiniPay_SpeseCarta.Html(s)).append("<br>");
            }
        }
        return h.append("</div>").toString();
    }

    //=====================================================================================================
    //=== UTILITA'
    //=====================================================================================================

    /** Gli identificativi delle spese già scritti nelle note di qualche movimento. */
    static Set<String> RiferimentiGiaScritti(Collection<String[]> movimenti) {
        Set<String> rif = new HashSet<>();
        for (String[] v : movimenti) {
            if (v == null || v.length <= 21 || v[21] == null || !v[21].contains(MARCATORE)) continue;
            Matcher m = RIFERIMENTO.matcher(v[21]);
            while (m.find()) rif.add(m.group(1));
        }
        return rif;
    }

    /**
     * Una gamba di spesa con la carta: uscita con la causale scritta da {@link Trans_XLayer}. Il campo 5 non conta: le spese
     * importate prima di {@link MovimentiCrypto#MarcaSpesaConCarta} hanno ancora {@code CASHOUT O SIMILARE}.
     */
    static boolean isSpesaCarta(String[] v) {
        if (v == null || v.length <= 21 || v[0] == null || v[3] == null || v[7] == null) return false;
        if (!v[7].startsWith(Trans_XLayer.CAUSALE_CARTA)) return false;
        String[] parti = v[0].split("_");
        return "PC".equalsIgnoreCase(parti[parti.length - 1]);
    }

    private static boolean isCashback(String[] v) {
        if (v[5] == null || !v[5].trim().equalsIgnoreCase("CASHBACK")) return false;
        String[] parti = v[0].split("_");
        return "DC".equalsIgnoreCase(parti[parti.length - 1]);
    }

    private static boolean NelPeriodo(long ms, List<Estratto> estratti) {
        if (ms == 0) return false;
        LocalDate g = Instant.ofEpochMilli(ms).atZone(FUSO).toLocalDate();
        for (Estratto e : estratti) {
            if (!g.isBefore(e.dal()) && !g.isAfter(e.al())) return true;
        }
        return false;
    }

    private static BigDecimal Salvato(String[] v) {
        BigDecimal s = MiniPay_SpeseCarta.Numero(v[15]);
        return s == null ? BigDecimal.ZERO : s.abs();
    }

    private static String Descrivi(Riga r) {
        return r.giorno().format(GIORNO) + " " + r.descrizione() + " " + MiniPay_SpeseCarta.Importo(r.importo()) + " " + r.valuta();
    }
}
