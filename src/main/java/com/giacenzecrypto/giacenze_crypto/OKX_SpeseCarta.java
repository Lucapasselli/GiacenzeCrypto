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
 * poi l'aXlrUSDG depositato su Aave, a pochi minuti di distanza, e la somma delle due è l'addebito. E <b>più spese possono uscire
 * insieme</b>, anche in tre gambe. Il cambio applicato è lo stesso per tutte, quindi la
 * loro somma torna come per una spesa sola. Per questo si guarda prima la <b>giornata intera</b> ({@link #SpiegaGiornate}): le
 * gambe di quel giorno, divise in gruppi di gambe vicine, devono spiegare <b>tutte</b> le spese dell'estratto dello stesso giorno, con una
 * tolleranza stretta ({@link #TOLLERANZA}) e con lo stesso scarto fra gruppi vicini nel tempo ({@link #TOLLERANZA_FRA_GRUPPI}). Se le divisioni
 * plausibili sono più di una si abbina solo ciò su cui concordano ({@link #ScegliGiornata}): una spesa finita sull'uscita di un'altra non si
 * corregge rileggendo l'estratto, perché risulta già abbinata. Le regole si misurano con {@code SimulaCartaOKX}, su mesi inventati di cui si sa la
 * risposta.</p>
 *
 * <p><b>Più spese in una gamba</b>: il movimento della catena si <b>divide</b> in uno per spesa, come per la carta MiniPay
 * ({@link MiniPay_SpeseCarta}), con la quantità in proporzione all'addebito. Le spese prendono le gambe in ordine, la prima
 * autorizzata dalla prima gamba. Resta all'istante del regolamento, e tiene blocco, hash e lignaggio: il blocco è ciò che impedisce a
 * un nuovo scaricamento di ricreare il movimento. Un movimento legato ad altri non si divide, riceve valore e note di tutte le sue
 * spese.</p>
 *
 * <p>Per le spese rimaste si cercano una gamba sola o due gambe vicine ({@link #DISTANZA_PARTI_MS}), regolate dal giorno prima al giorno dopo quello
 * dell'estratto e non prima dell'autorizzazione, la cui somma dei valori salvati sta entro la tolleranza dall'addebito (molto più stretta se il
 * giorno è un altro, {@link #INCERTEZZA}), a meno che le stesse gambe non tornino anche con altre spese insieme. Fra le
 * combinazioni possibili vince quella più vicina all'addebito, ma solo se le altre ne distano almeno {@link #MARGINE_SCELTA}, con
 * un'eccezione strutturale ({@link #Preferita}): una gamba USDG seguita da una gamba aXlrUSDG che insieme stanno nella tolleranza
 * vincono sulla sola gamba aXlrUSDG, perché la carta spende per primo l'USDG libero e lo scarto fra valore salvato e addebito
 * può essere dello stesso ordine della gamba USDG. Una gamba può spiegare una spesa sola: se due spese se la contendono non si sceglie. Le gambe di
 * polvere (valore salvato sotto un centesimo) non entrano nelle combinazioni e si aggregano alla spesa abbinata più vicina nel
 * tempo. Ciò che non quadra resta com'è e finisce nell'elenco dei non abbinati.</p>
 *
 * <p>Le righe positive dell'estratto (rimborsi) e quelle non in euro non si abbinano: si contano e si mostrano. Il totale
 * «Rewards earned» è solo un confronto con i cashback del wallet nel periodo e non si scrive da nessuna parte. Un pagamento già
 * abbinato si riconosce dal suo identificativo ({@code rif. <id>}) nelle note. <b>Rileggere un estratto rifà il ragionamento da capo</b>, con le uscite già abbinate
 * ricostruite com'erano ({@link #Ricostruite}), e tiene solo ciò che è tutto nuovo: guardando solo quello che avanza, i modi alternativi sparirebbero e una spesa
 * lasciata in dubbio la prima volta verrebbe abbinata la seconda.</p>
 *
 * <p>Nessuna Swing qui: la finestra sta in {@code Importazioni_Gestione}.</p>
 */
public class OKX_SpeseCarta {

    /** Inizio di ogni riga di note scritta qui. */
    static final String MARCATORE = "Carta OKX";
    static final String FONTE_PREZZO = "|||Personalizzato";
    /** Cifre dell'identificativo di una spesa nell'estratto. */
    static final int LUNGHEZZA_ID = 24;
    /** Tolleranza in rapporto all'addebito fra la somma dei valori salvati e l'addebito: lo spread vero è intorno allo 0,1%. */
    static final BigDecimal TOLLERANZA = new BigDecimal("0.01");
    /** Quanto può scostarsi un gruppo dallo scarto medio dei gruppi vicini nel tempo, che hanno lo stesso cambio. */
    static final BigDecimal TOLLERANZA_FRA_GRUPPI = new BigDecimal("0.003");
    /**
     * Due spiegazioni delle stesse uscite i cui scarti distano meno di così, in rapporto all'importo, sono ugualmente plausibili: è quanto varia
     * lo scarto vero da un regolamento all'altro.
     */
    static final BigDecimal INCERTEZZA = new BigDecimal("0.0025");
    /** Oltre queste spese aperte in un giorno la giornata intera non si cerca. */
    static final int MASSIMO_SPESE_GIORNO = 14;
    /** Oltre questi passi la ricerca della giornata si abbandona. */
    private static final int MASSIMO_PASSI = 200_000;
    /** Sotto questa quantità il confine fra due spese coincide con quello fra due gambe: niente pezzi di pochi millesimi. */
    private static final BigDecimal QUANTITA_MINIMA = new BigDecimal("0.005");
    /** I decimali di USDG e aXlrUSDG sulla catena. */
    private static final int DECIMALI_USDG = 6;
    /** Tolleranza minima in euro, per le spese piccole. */
    static final BigDecimal TOLLERANZA_MINIMA = new BigDecimal("0.02");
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

    /** I campi che il motore ricalcola: un pezzo di un movimento diviso non tiene quelli dell'intero. */
    private static final int[] CAMPI_MOTORE = {16, 17, 19, 31, 33, 38};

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

    /**
     * La parte di una spesa pagata da una gamba.
     * @param quantita i token usciti, positiva
     * @param indice la posizione fra le parti della stessa spesa, da 1
     */
    record Parte(Riga pagamento, String[] gamba, BigDecimal quantita, BigDecimal salvato, BigDecimal reale, int indice, int totale) {
    }

    /** Una spesa dell'estratto, o più spese regolate insieme, con le gambe della catena che le spiegano. */
    static final class Abbinamento {
        final List<Riga> pagamenti = new ArrayList<>();
        final List<String[]> movimenti = new ArrayList<>();
        /** Le spese sono state scelte in ordine fra altre di pari importo. */
        boolean perOrdine = false;
        /** Chi paga che cosa, nell'ordine delle spese: le compila {@link #Ripartisci}. */
        final List<Parte> parti = new ArrayList<>();

        Abbinamento(List<Riga> pagamenti) {
            this.pagamenti.addAll(pagamenti);
        }

        List<Parte> PartiDi(String[] gamba) {
            return parti.stream().filter(p -> p.gamba() == gamba).toList();
        }

        /** Le gambe che pagano più di una spesa. */
        List<String[]> DaDividere() {
            return movimenti.stream().filter(v -> PartiDi(v).size() > 1).toList();
        }

        BigDecimal salvato() {
            BigDecimal t = BigDecimal.ZERO;
            for (Parte p : parti) t = t.add(p.salvato());
            return t;
        }

        BigDecimal reale() {
            BigDecimal t = BigDecimal.ZERO;
            for (Riga p : pagamenti) t = t.add(p.addebito());
            return t.setScale(2, RoundingMode.HALF_UP);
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
        /** L'archivio analizzato: la divisione di un movimento ci mette i pezzi. */
        Map<String, String[]> archivio = new HashMap<>();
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

        int speseAbbinate() {
            int n = 0;
            for (Abbinamento a : abbinamenti) n += a.pagamenti.size();
            return n;
        }

        int movimentiCorretti() {
            int n = 0;
            for (Abbinamento a : abbinamenti) n += a.movimenti.size();
            return n;
        }

        /** I movimenti che pagano più di una spesa, e che diventano uno per spesa. */
        int movimentiDaDividere() {
            int n = 0;
            for (Abbinamento a : abbinamenti) for (String[] v : a.DaDividere()) if (NonDivisibile(v) == null) n++;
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
        piano.archivio = archivio;
        Set<String> giaScritti = RiferimentiGiaScritti(archivio.values());
        String nome = NomeWallet(wallet);

        //1. Le spese da abbinare, senza doppioni fra estratti che si sovrappongono
        List<Riga> lette = new ArrayList<>();
        Map<String, Riga> gia = new HashMap<>();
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
                lette.add(r);
                if (!giaScritti.contains(r.id())) continue;
                piano.pagamentiGiaAbbinati++;
                gia.put(r.id(), r);
            }
        }
        Set<Riga> nuove = new HashSet<>(lette);
        nuove.removeAll(gia.values());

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
            if (MiniPay_SpeseCarta.Istante(v) == 0 || Quantita(v).signum() == 0) continue;
            if (Salvato(v).compareTo(POLVERE) < 0) polvere.add(v);
            else gambe.add(v);
        }
        //Le uscite gia' abbinate e le loro spese partecipano al ragionamento, e alla fine si scartano
        Set<String[]> ricostruite = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (String[] v : Ricostruite(archivio.values(), nome, gia)) {
            ricostruite.add(v);
            (Salvato(v).compareTo(POLVERE) < 0 ? polvere : gambe).add(v);
        }
        //Nello stesso ordine della prima lettura, che cosi' da' lo stesso risultato
        List<Riga> pagamenti = lette.stream().filter(p -> nuove.contains(p) || gia.containsKey(p.id())).toList();
        gambe.sort(java.util.Comparator.comparingLong(MiniPay_SpeseCarta::Istante).thenComparing(v -> v[0]));

        //3. Le giornate che tornano per intero, anche con piu' spese regolate insieme
        Set<String[]> usate = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        List<Riga> aperte = new ArrayList<>(pagamenti);
        Set<Riga> incerte = new HashSet<>();
        //Le uscite di una giornata incerta sono di quelle spese, anche se non si sa di quale: nessun'altra le prende
        Set<String[]> contese = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        SpiegaGiornate(piano, aperte, gambe, usate, incerte, contese);
        usate.addAll(contese);
        aperte.removeAll(incerte);

        //Le combinazioni possibili di ogni spesa rimasta
        Map<Riga, List<Opzione>> opzioni = new HashMap<>();
        for (Riga p : aperte) opzioni.put(p, Opzioni(p, gambe));

        //4. Si assegna solo cio' che e' univoco: la migliore combinazione distinta dalle altre, con gambe che nessun'altra spesa
        //ancora aperta puo' usare. Si ripete finche' qualcosa si assegna, perche' un'assegnazione libera le altre.
        Map<Riga, String> motivo = new HashMap<>();
        //Una spesa senza un'uscita sua puo' pagarne una insieme ad altre: resta nel confronto finche' non e' abbinata
        List<Riga> daSpiegare = new ArrayList<>(aperte);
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
                if (SpiegataAncheDaAltre(scelta, p, daSpiegare)) {
                    motivo.put(p, "piu' spese dello stesso giorno insieme danno quasi la stessa somma, non scelgo");
                    continue;
                }
                if (Contesa(scelta, p, aperte, opzioni, usate)) {
                    motivo.put(p, "i suoi movimenti potrebbero spiegare anche un'altra spesa, non scelgo");
                    continue;
                }
                Abbinamento a = new Abbinamento(List.of(p));
                for (String[] g : scelta.gambe()) {
                    a.movimenti.add(g);
                    usate.add(g);
                }
                piano.abbinamenti.add(a);
                aperte.remove(p);
                daSpiegare.remove(p);
                motivo.remove(p);
                progresso = true;
            }
        }
        //Tolte quelle che stavano da sole, una giornata puo' tornare per intero: una spesa regolata dopo la mezzanotte la teneva aperta
        List<Riga> rimaste = new ArrayList<>(pagamenti);
        for (Abbinamento a : piano.abbinamenti) rimaste.removeAll(a.pagamenti);
        rimaste.removeAll(incerte);
        SpiegaGiornate(piano, rimaste, gambe, usate, incerte, contese);
        for (Riga p : incerte) motivo.put(p, "le uscite di quel giorno si possono dividere fra le spese in piu' modi che tornano ugualmente, non scelgo");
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

        //Resta solo cio' che e' tutto nuovo: spese non ancora abbinate su uscite non ancora abbinate
        Set<String[]> spiegate = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (Abbinamento a : new ArrayList<>(piano.abbinamenti)) {
            boolean nuovo = nuove.containsAll(a.pagamenti) && a.movimenti.stream().noneMatch(v -> ricostruite.contains(v) && Salvato(v).compareTo(POLVERE) >= 0);
            if (nuovo) {
                a.movimenti.removeIf(ricostruite::contains);
                spiegate.addAll(a.movimenti);
                continue;
            }
            piano.abbinamenti.remove(a);
            for (Riga p : a.pagamenti) {
                rimaste.add(p);
                motivo.put(p, "i suoi movimenti risultano gia' abbinati ad altre spese");
            }
        }
        for (Riga p : pagamenti) {
            String m = nuove.contains(p) && (rimaste.contains(p) || incerte.contains(p)) ? motivo.get(p) : null;
            if (m != null) piano.nonAbbinati.add("Spesa " + Descrivi(p) + ": " + m);
        }

        //6. Chi paga che cosa: le quantita' in proporzione agli addebiti, i valori in proporzione alle quantita'
        for (Abbinamento a : piano.abbinamenti) {
            a.movimenti.sort((x, y) -> Long.compare(MiniPay_SpeseCarta.Istante(x), MiniPay_SpeseCarta.Istante(y)));
            Ripartisci(a);
        }
        piano.abbinamenti.sort((x, y) -> Long.compare(MiniPay_SpeseCarta.Istante(x.movimenti.get(0)),
                MiniPay_SpeseCarta.Istante(y.movimenti.get(0))));

        //7. Le gambe del periodo rimaste senza spesa
        for (String[] g : gambe) {
            if (!spiegate.contains(g) && !ricostruite.contains(g) && NelPeriodo(MiniPay_SpeseCarta.Istante(g), estratti)) {
                piano.nonAbbinati.add("Movimento " + g[1] + " " + g[10] + " " + g[8] + " (" + MiniPay_SpeseCarta.Importo(Salvato(g))
                        + " EUR): " + (contese.contains(g) ? "puo' pagare piu' spese di quel giorno, non scelgo" : "nessuna spesa dell'estratto lo spiega"));
            }
        }
        return piano;
    }

    /**
     * Le uscite già abbinate alle spese di questi estratti com'erano prima dell'abbinamento: i pezzi di un movimento diviso tornano uno, e il valore
     * è quello salvato che le note riportano (la quantità è di un pezzo solo: non serve a niente, queste righe non si scrivono). Sono copie. Un'uscita che paga anche spese di un altro estratto non si può
     * mettere a confronto: resta fuori, con tutte le sue spese.
     * @param gia le spese già abbinate per identificativo: vi restano solo quelle che tornano in gioco
     */
    private static List<String[]> Ricostruite(Collection<String[]> movimenti, String nome, Map<String, Riga> gia) {
        Map<String, List<String[]>> uscite = new java.util.LinkedHashMap<>();
        for (String[] v : movimenti) {
            if (!isSpesaCarta(v) || v[21] == null || !v[21].contains(MARCATORE) || !nome.equalsIgnoreCase(v[3].trim()) || MiniPay_SpeseCarta.Istante(v) == 0) continue;
            //I pezzi di un movimento diviso hanno lo stesso hash, e se manca lo stesso lignaggio
            String origine = v.length > 24 && !Funzioni.noData(v[24]) ? v[24].trim().toLowerCase(Locale.ROOT) : v.length > 42 && !Funzioni.noData(v[42]) ? v[42] : v[0];
            uscite.computeIfAbsent(origine + "|" + v[8].trim() + "|" + v[0].split("_")[0], k -> new ArrayList<>()).add(v);
        }
        Map<List<String[]>, Set<String>> riferimenti = new IdentityHashMap<>();
        for (List<String[]> u : uscite.values()) riferimenti.put(u, RiferimentiGiaScritti(u));
        List<List<String[]>> buone = new ArrayList<>(uscite.values());
        while (true) {
            List<List<String[]>> fuori = buone.stream().filter(u -> !gia.keySet().containsAll(riferimenti.get(u))).toList();
            if (fuori.isEmpty()) break;
            buone.removeAll(fuori);
            fuori.forEach(u -> gia.keySet().removeAll(riferimenti.get(u)));
        }
        Set<String> conUscita = new HashSet<>();
        List<String[]> r = new ArrayList<>();
        for (List<String[]> u : buone) {
            String[] v = u.get(0).clone();
            BigDecimal salvato = BigDecimal.ZERO;
            for (String[] x : u) {
                BigDecimal s = MiniPay_SpeseCarta.SalvatoDaNota(x[21].substring(x[21].indexOf(MARCATORE)));
                salvato = salvato.add(s == null ? Salvato(x) : s);
            }
            v[15] = salvato.toPlainString();
            conUscita.addAll(riferimenti.get(u));
            r.add(v);
        }
        gia.keySet().retainAll(conUscita);
        return r;
    }

    /** Un gruppo di gambe consecutive e le spese che paga insieme: le gambe da {@code da} ad {@code a} comprese, le spese come maschera di bit. */
    private record Gruppo(int da, int a, int spese, long salvato, long addebito) {
        long scarto() {
            return Math.abs(salvato - addebito);
        }

        /**
         * Non hanno niente in comune, o uno sta tutto dentro l'altro. Un residuo di un centesimo può stare con una spesa o con l'altra, e non mette in
         * dubbio nessuna delle due.
         */
        boolean Compatibile(Gruppo g, List<String[]> gambe) {
            long residuo = Centesimi(TOLLERANZA_MINIMA);
            int insieme = spese & g.spese;
            if (insieme == 0) return Valore(gambe, Math.max(da, g.da), Math.min(a, g.a)) <= residuo;
            return insieme == spese && Fuori(g, gambe) <= residuo || insieme == g.spese && g.Fuori(this, gambe) <= residuo;
        }

        /** In centesimi, quanto valgono le gambe di questo gruppo che non sono nell'altro. */
        private long Fuori(Gruppo g, List<String[]> gambe) {
            return Valore(gambe, da, Math.min(a, g.da - 1)) + Valore(gambe, Math.max(da, g.a + 1), a);
        }

        /** In centesimi, quanto valgono le gambe da {@code i} a {@code j} comprese. */
        private static long Valore(List<String[]> gambe, int i, int j) {
            long v = 0;
            for (int k = i; k <= j; k++) v += Centesimi(Salvato(gambe.get(k)));
            return v;
        }
    }

    /**
     * @param gruppi quelli su cui tutte le spiegazioni plausibili della giornata sono d'accordo
     * @param perOrdine di questi, quelli le cui spese sono state scelte in ordine fra altre di pari importo
     * @param intera c'è almeno una spiegazione di tutta la giornata: le spese fuori dai gruppi sono incerte, non senza movimenti
     */
    private record Giornata(List<Gruppo> gruppi, Set<Gruppo> perOrdine, boolean intera) {
        static final Giornata NIENTE = new Giornata(List.of(), Set.of(), false);
    }

    /**
     * Le giornate dell'estratto che tornano per intero. Per ogni giorno si cercano i modi di dividere le gambe di quel giorno in gruppi
     * di gambe vicine ({@link #DISTANZA_PARTI_MS}), ognuno con le spese che paga. <b>Vale solo un modo che spiega tutte le spese aperte del
     * giorno</b>: se ne manca una, perché è uscita dopo la mezzanotte o la catena non è ancora scaricata, le altre potrebbero prendere il suo
     * posto con una somma vicina per caso, e la giornata resta alla ricerca spesa per spesa. Se i modi plausibili sono più di uno si abbinano solo i
     * gruppi su cui sono d'accordo ({@link #ScegliGiornata}).
     *
     * @param incerte vi aggiunge le spese che i modi plausibili mettono su uscite diverse: nessuna ricerca successiva deve sceglierle
     * @param contese vi aggiunge le uscite di quelle spese
     */
    private static void SpiegaGiornate(Piano piano, List<Riga> aperte, List<String[]> gambe, Set<String[]> usate, Set<Riga> incerte, Set<String[]> contese) {
        Map<LocalDate, List<Riga>> giorni = new java.util.TreeMap<>();
        for (Riga p : aperte) giorni.computeIfAbsent(p.giorno(), g -> new ArrayList<>()).add(p);
        for (Map.Entry<LocalDate, List<Riga>> g : giorni.entrySet()) {
            List<Riga> spese = g.getValue();
            spese.sort(java.util.Comparator.comparing(Riga::id));
            List<String[]> sue = gambe.stream()
                    .filter(v -> !usate.contains(v) && Instant.ofEpochMilli(MiniPay_SpeseCarta.Istante(v)).atZone(FUSO).toLocalDate().equals(g.getKey())).toList();
            if (sue.isEmpty() || spese.size() > MASSIMO_SPESE_GIORNO) continue;
            List<Riga> tutte = List.copyOf(spese);
            Giornata giornata = ScegliGiornata(tutte, sue);
            for (Gruppo x : giornata.gruppi()) {
                List<Riga> pagate = new ArrayList<>();
                for (int i = 0; i < tutte.size(); i++) if ((x.spese() >> i & 1) == 1) pagate.add(tutte.get(i));
                Abbinamento a = new Abbinamento(pagate);
                a.movimenti.addAll(sue.subList(x.da(), x.a() + 1));
                a.perOrdine = giornata.perOrdine().contains(x);
                usate.addAll(a.movimenti);
                aperte.removeAll(pagate);
                spese.removeAll(pagate);
                piano.abbinamenti.add(a);
            }
            if (!giornata.intera() || spese.isEmpty()) continue;
            incerte.addAll(spese);
            for (String[] v : sue) if (!usate.contains(v)) contese.add(v);
        }
    }

    /**
     * I gruppi certi della giornata. Sono plausibili i modi che spiegano tutte le spese, con uno scarto vicino al migliore ({@link #INCERTEZZA}). Un gruppo è certo se ogni modo plausibile lo ha uguale, lo divide in parti o lo contiene intero: se invece qualcuno paga
     * una sua spesa con altre gambe non si può dire, e nemmeno se una delle sue spese è troppo piccola per vedersi nella somma ({@link #Dubbio}). Fra i modi si prende quello con più spese certe, poi con più gambe, poi con più gruppi, che dice di più.
     * Due modi che si scambiano solo spese di pari importo sono lo stesso modo: si va in ordine, la prima autorizzata dalla prima gamba, come per la
     * carta MiniPay, e nessun valore cambia.
     */
    private static Giornata ScegliGiornata(List<Riga> spese, List<String[]> gambe) {
        List<List<Gruppo>> modi = new ArrayList<>();
        if (!Cerca(GruppiPossibili(spese, gambe), gambe, 0, 0, new ArrayList<>(), modi, new int[1])) return Giornata.NIENTE;
        modi.removeIf(m -> Spese(m) < spese.size());
        if (modi.isEmpty()) return Giornata.NIENTE;
        long incertezza = modi.stream().mapToLong(OKX_SpeseCarta::Scarto).min().getAsLong() + Incertezza(spese.stream().mapToLong(p -> Centesimi(p.addebito())).sum());
        modi.removeIf(m -> Scarto(m) > incertezza);

        Map<String, List<Gruppo>> forme = new java.util.LinkedHashMap<>();
        for (List<Gruppo> m : modi) forme.merge(Forma(m, spese), m, (a, b) -> Prima(b, a) ? b : a);
        Set<Gruppo> perOrdine = new HashSet<>(), tutti = new java.util.LinkedHashSet<>();
        for (List<Gruppo> m : modi) {
            List<Gruppo> primo = forme.get(Forma(m, spese));
            for (int k = 0; k < m.size(); k++) if (m.get(k).spese() != primo.get(k).spese()) perOrdine.add(primo.get(k));
        }
        forme.values().forEach(tutti::addAll);
        Set<Gruppo> certi = new HashSet<>();
        for (Gruppo x : tutti) if (!Dubbio(spese, x) && tutti.stream().allMatch(y -> x.Compatibile(y, gambe))) certi.add(x);
        List<Gruppo> scelti = forme.values().stream().map(m -> m.stream().filter(certi::contains).toList())
                .max(java.util.Comparator.<List<Gruppo>>comparingInt(OKX_SpeseCarta::Spese).thenComparingInt(OKX_SpeseCarta::Gambe).thenComparingInt(List::size)).orElse(List.of());
        return new Giornata(scelti, perOrdine, true);
    }

    /** In centesimi, quanto possono distare gli scarti di due spiegazioni ugualmente plausibili di quell'importo. */
    private static long Incertezza(long centesimi) {
        return 2 + Math.round(INCERTEZZA.doubleValue() * centesimi);
    }

    private static long Scarto(List<Gruppo> modo) {
        return modo.stream().mapToLong(Gruppo::scarto).sum();
    }

    /** Le gambe di ogni gruppo con gli importi che paga: due modi con la stessa forma si scambiano solo spese di pari importo. */
    private static String Forma(List<Gruppo> modo, List<Riga> spese) {
        StringBuilder s = new StringBuilder();
        for (Gruppo x : modo) {
            List<Long> importi = new ArrayList<>();
            for (int i = 0; i < spese.size(); i++) if ((x.spese() >> i & 1) == 1) importi.add(Centesimi(spese.get(i).addebito()));
            java.util.Collections.sort(importi);
            s.append(x.da()).append('-').append(x.a()).append(importi);
        }
        return s.toString();
    }

    /** Il primo gruppo diverso paga spese autorizzate prima. */
    private static boolean Prima(List<Gruppo> m, List<Gruppo> di) {
        for (int k = 0; k < m.size(); k++) if (m.get(k).spese() != di.get(k).spese()) return m.get(k).spese() < di.get(k).spese();
        return false;
    }

    private static int Spese(List<Gruppo> modo) {
        return modo.stream().mapToInt(x -> Integer.bitCount(x.spese())).sum();
    }

    private static int Gambe(List<Gruppo> modo) {
        return modo.stream().mapToInt(x -> x.a() - x.da() + 1).sum();
    }

    /** Per ogni gamba di partenza, i gruppi di gambe vicine e di spese già autorizzate la cui somma torna. */
    private static List<List<Gruppo>> GruppiPossibili(List<Riga> spese, List<String[]> gambe) {
        int n = spese.size();
        long[] somme = Somme(spese);
        List<List<Gruppo>> tutti = new ArrayList<>();
        for (int da = 0; da < gambe.size(); da++) {
            List<Gruppo> suoi = new ArrayList<>();
            long salvato = 0;
            int ammesse = somme.length - 1;
            for (int a = da; a < gambe.size(); a++) {
                long t = MiniPay_SpeseCarta.Istante(gambe.get(a));
                if (a > da && t - MiniPay_SpeseCarta.Istante(gambe.get(a - 1)) > DISTANZA_PARTI_MS) break;
                //L'USDG libero esce sempre per primo: uno che arriva dopo l'aXlrUSDG e' un'altra uscita
                if (a > da && isUsdg(gambe.get(a)) && !isUsdg(gambe.get(a - 1))) break;
                for (int i = 0; i < n; i++) if (!NeiTempi(spese.get(i), t)) ammesse &= ~(1 << i);
                salvato += Centesimi(Salvato(gambe.get(a)));
                for (int m = ammesse; m > 0; m = (m - 1) & ammesse) {
                    if (Math.abs(salvato - somme[m]) <= Math.max(Centesimi(TOLLERANZA_MINIMA), TOLLERANZA.doubleValue() * somme[m]) && !SpesaDiTroppo(spese, m, somme[m], somme[m] - salvato)) suoi.add(new Gruppo(da, a, m, salvato, somme[m]));
                }
            }
            tutti.add(suoi);
        }
        return tutti;
    }

    /**
     * Senza una delle spese la somma tornerebbe nettamente meglio: una spesa piccola sta nella tolleranza di una grande, e non è uscita con lei.
     * @param eccesso di quanto gli addebiti superano il valore delle gambe
     */
    private static boolean SpesaDiTroppo(List<Riga> spese, int maschera, long addebiti, long eccesso) {
        return Integer.bitCount(maschera) > 1 && SpesaMinima(spese, maschera) < 2 * eccesso - Incertezza(addebiti);
    }

    /** Una spesa del gruppo è così piccola che la somma torna altrettanto bene senza: non si può dire se è uscita con le altre. */
    private static boolean Dubbio(List<Riga> spese, Gruppo g) {
        return Integer.bitCount(g.spese()) > 1 && SpesaMinima(spese, g.spese()) <= 2 * Math.max(0, g.addebito() - g.salvato()) + Incertezza(g.addebito());
    }

    private static long SpesaMinima(List<Riga> spese, int maschera) {
        long minima = Long.MAX_VALUE;
        for (int i = 0; i < spese.size(); i++) if ((maschera >> i & 1) == 1) minima = Math.min(minima, Centesimi(spese.get(i).addebito()));
        return minima;
    }

    /** Tutti i modi di spiegare le gambe da {@code i} in poi, falso se sono troppi. */
    private static boolean Cerca(List<List<Gruppo>> possibili, List<String[]> gambe, int i, int prese, List<Gruppo> finora, List<List<Gruppo>> modi, int[] passi) {
        if (++passi[0] > MASSIMO_PASSI) return false;
        if (i == possibili.size()) {
            if (!finora.isEmpty() && StessoScarto(finora, gambe)) modi.add(List.copyOf(finora));
            return true;
        }
        for (Gruppo x : possibili.get(i)) {
            if ((x.spese() & prese) != 0) continue;
            finora.add(x);
            boolean ok = Cerca(possibili, gambe, x.a() + 1, prese | x.spese(), finora, modi, passi);
            finora.remove(finora.size() - 1);
            if (!ok) return false;
        }
        return Cerca(possibili, gambe, i + 1, prese, finora, modi, passi);
    }

    /**
     * I gruppi a meno di {@link #DISTANZA_PARTI_MS} l'uno dall'altro hanno lo stesso cambio, quindi lo stesso scarto fra valore salvato e
     * addebito: senza questo controllo una somma vicina per caso dividerebbe in due un regolamento unico.
     */
    private static boolean StessoScarto(List<Gruppo> modo, List<String[]> gambe) {
        int inizio = 0;
        for (int k = 1; k <= modo.size(); k++) {
            if (k < modo.size() && MiniPay_SpeseCarta.Istante(gambe.get(modo.get(k).da())) - MiniPay_SpeseCarta.Istante(gambe.get(modo.get(k - 1).a())) <= DISTANZA_PARTI_MS) continue;
            List<Gruppo> vicini = modo.subList(inizio, k);
            inizio = k;
            if (vicini.size() < 2) continue;
            long salvati = 0;
            double addebiti = 0;
            for (Gruppo x : vicini) {
                salvati += x.salvato();
                addebiti += x.addebito();
            }
            for (Gruppo x : vicini) {
                if (Math.abs(x.salvato() - x.addebito() * salvati / addebiti) > Math.max(Centesimi(TOLLERANZA_MINIMA), TOLLERANZA_FRA_GRUPPI.doubleValue() * x.addebito())) return false;
            }
        }
        return true;
    }

    private static boolean isUsdg(String[] v) {
        return "USDG".equalsIgnoreCase(v[8].trim());
    }

    private static long Centesimi(BigDecimal euro) {
        return euro.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValue();
    }

    /** Una gamba regolata a {@code t} può pagare la spesa: non prima dell'autorizzazione e non troppo dopo. */
    private static boolean NeiTempi(Riga p, long t) {
        Long autorizzazione = p.autorizzazioneMs();
        return autorizzazione == null || t >= autorizzazione - ANTICIPO_AUTORIZZAZIONE_MS && t <= autorizzazione + RITARDO_AUTORIZZAZIONE_MS;
    }

    /** Le combinazioni di una o due gambe che spiegano la spesa, dalla più vicina all'addebito. */
    private static List<Opzione> Opzioni(Riga p, List<String[]> gambe) {
        List<String[]> candidate = new ArrayList<>();
        for (String[] g : gambe) {
            long t = MiniPay_SpeseCarta.Istante(g);
            LocalDate giorno = Instant.ofEpochMilli(t).atZone(FUSO).toLocalDate();
            if (giorno.isBefore(p.giorno().minusDays(1)) || giorno.isAfter(p.giorno().plusDays(1))) continue;
            if (NeiTempi(p, t)) candidate.add(g);
        }
        List<Opzione> opzioni = new ArrayList<>();
        for (int i = 0; i < candidate.size(); i++) {
            AggiungiSeCoerente(opzioni, List.<String[]>of(candidate.get(i)), p);
            //Due gambe della stessa spesa escono una dopo l'altra, prima l'USDG
            if (i == 0 || isUsdg(candidate.get(i)) && !isUsdg(candidate.get(i - 1))) continue;
            if (MiniPay_SpeseCarta.Istante(candidate.get(i)) - MiniPay_SpeseCarta.Istante(candidate.get(i - 1)) <= DISTANZA_PARTI_MS) {
                AggiungiSeCoerente(opzioni, List.<String[]>of(candidate.get(i - 1), candidate.get(i)), p);
            }
        }
        opzioni.sort((a, b) -> a.distanza().compareTo(b.distanza()));
        return opzioni;
    }

    /** Il giorno dell'estratto è quello del regolamento: una gamba di un altro giorno deve tornare molto meglio. */
    private static void AggiungiSeCoerente(List<Opzione> opzioni, List<String[]> gambe, Riga p) {
        BigDecimal addebito = p.addebito(), somma = BigDecimal.ZERO;
        boolean suoGiorno = gambe.stream().allMatch(g -> Instant.ofEpochMilli(MiniPay_SpeseCarta.Istante(g)).atZone(FUSO).toLocalDate().equals(p.giorno()));
        BigDecimal tolleranza = suoGiorno ? addebito.multiply(TOLLERANZA).max(TOLLERANZA_MINIMA) : BigDecimal.valueOf(Incertezza(Centesimi(addebito)), 2);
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
        return isUsdg(a) && "aXlrUSDG".equalsIgnoreCase(b[8].trim());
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

    /**
     * Le stesse gambe tornano altrettanto bene, o meglio, con altre spese aperte di quel giorno: la ricerca di una spesa alla volta non se ne
     * accorgerebbe.
     */
    private static boolean SpiegataAncheDaAltre(Opzione scelta, Riga p, List<Riga> daSpiegare) {
        List<Riga> altre = daSpiegare.stream().filter(x -> x.giorno().equals(p.giorno()) && scelta.gambe().stream().allMatch(g -> NeiTempi(x, MiniPay_SpeseCarta.Istante(g)))).toList();
        long salvato = scelta.gambe().stream().mapToLong(g -> Centesimi(Salvato(g))).sum(), limite = Centesimi(scelta.distanza()) + Incertezza(salvato);
        if (altre.size() > MASSIMO_SPESE_GIORNO) return PiuDiUnInsieme(altre, salvato - limite, salvato + limite);
        long[] somme = Somme(altre);
        for (int m = 1; m < somme.length; m++) {
            boolean lei = Integer.bitCount(m) == 1 && altre.get(Integer.numberOfTrailingZeros(m)) == p;
            if (!lei && Math.abs(salvato - somme[m]) <= limite && !SpesaDiTroppo(altre, m, somme[m], somme[m] - salvato)) return true;
        }
        return false;
    }

    /** Con molte spese gli insiemi sono troppi per guardarli uno per uno: si conta solo se più di uno ha la somma, in centesimi, fra i due estremi. */
    private static boolean PiuDiUnInsieme(List<Riga> spese, long da, long a) {
        int[] modi = new int[(int) a + 1];
        modi[0] = 1;
        for (Riga p : spese) {
            int c = (int) Centesimi(p.addebito());
            for (int s = (int) a; s >= c; s--) modi[s] = Math.min(2, modi[s] + modi[s - c]);
        }
        int quanti = 0;
        for (int s = (int) Math.max(1, da); s <= a; s++) quanti += modi[s];
        return quanti > 1;
    }

    /** La somma in centesimi di ogni insieme di spese, per maschera di bit. */
    private static long[] Somme(List<Riga> spese) {
        long[] somme = new long[1 << spese.size()];
        for (int m = 1; m < somme.length; m++) somme[m] = somme[m & (m - 1)] + Centesimi(spese.get(Integer.numberOfTrailingZeros(m)).addebito());
        return somme;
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

    /**
     * Divide le gambe fra le spese. Il cambio è uno solo, quindi a ogni spesa va una quantità in proporzione al suo addebito: le spese,
     * nell'ordine di autorizzazione, prendono le gambe nell'ordine in cui sono uscite. Il valore salvato di una gamba e l'addebito di una
     * spesa si dividono in proporzione alle quantità, il resto dell'arrotondamento va sulla parte maggiore. Una gamba di polvere resta
     * intera, con la spesa che le è più vicina.
     */
    static void Ripartisci(Abbinamento a) {
        a.parti.clear();
        List<String[]> gambe = new ArrayList<>(a.movimenti), polvere = new ArrayList<>();
        for (String[] v : a.movimenti) if (Salvato(v).compareTo(POLVERE) < 0) polvere.add(v);
        if (polvere.size() < gambe.size()) gambe.removeAll(polvere);
        else polvere.clear();
        BigDecimal totale = BigDecimal.ZERO, addebiti = BigDecimal.ZERO, finora = BigDecimal.ZERO;
        int decimali = DECIMALI_USDG;
        for (String[] v : gambe) {
            totale = totale.add(Quantita(v));
            decimali = Math.max(decimali, Quantita(v).scale());
        }
        for (Riga p : a.pagamenti) addebiti = addebiti.add(p.addebito());

        //I tratti di ogni spesa: {spesa, gamba, quantita'}
        List<Object[]> tratti = new ArrayList<>();
        int g = 0;
        BigDecimal inizio = BigDecimal.ZERO, fineGamba = Quantita(gambe.get(0));
        for (int s = 0; s < a.pagamenti.size(); s++) {
            finora = finora.add(a.pagamenti.get(s).addebito());
            BigDecimal fine = s == a.pagamenti.size() - 1 ? totale : totale.multiply(finora).divide(addebiti, decimali, RoundingMode.HALF_UP);
            while (true) {
                //Un confine fra due spese a pochi millesimi da quello fra due gambe e' lo stesso confine
                if (s < a.pagamenti.size() - 1 && fine.subtract(fineGamba).abs().compareTo(QUANTITA_MINIMA) < 0) fine = fineGamba;
                BigDecimal finoA = fine.min(fineGamba);
                if (finoA.compareTo(inizio) > 0) tratti.add(new Object[] {s, gambe.get(g), finoA.subtract(inizio)});
                inizio = finoA;
                if (fineGamba.compareTo(finoA) == 0 && g < gambe.size() - 1) fineGamba = fineGamba.add(Quantita(gambe.get(++g)));
                if (finoA.compareTo(fine) == 0) break;
            }
        }
        for (String[] v : polvere) {
            int vicina = a.pagamenti.size() - 1;
            long distanza = Long.MAX_VALUE;
            for (Object[] t : tratti) {
                long d = Math.abs(MiniPay_SpeseCarta.Istante((String[]) t[1]) - MiniPay_SpeseCarta.Istante(v));
                if (d <= distanza) {
                    distanza = d;
                    vicina = (int) t[0];
                }
            }
            tratti.add(new Object[] {vicina, v, Quantita(v)});
        }

        Map<Integer, BigDecimal> salvati = new HashMap<>(), reali = new HashMap<>();
        for (String[] v : a.movimenti) Dividi(Salvato(v).setScale(2, RoundingMode.HALF_UP), tratti, t -> t[1] == v, salvati);
        for (int s = 0; s < a.pagamenti.size(); s++) {
            int spesa = s;
            Dividi(a.pagamenti.get(s).addebito().setScale(2, RoundingMode.HALF_UP), tratti, t -> (int) t[0] == spesa, reali);
        }
        for (int s = 0; s < a.pagamenti.size(); s++) {
            List<Integer> suoi = new ArrayList<>();
            for (int i = 0; i < tratti.size(); i++) if ((int) tratti.get(i)[0] == s) suoi.add(i);
            suoi.sort(java.util.Comparator.comparingLong(i -> MiniPay_SpeseCarta.Istante((String[]) tratti.get(i)[1])));
            for (int k = 0; k < suoi.size(); k++) {
                Object[] t = tratti.get(suoi.get(k));
                a.parti.add(new Parte(a.pagamenti.get(s), (String[]) t[1], (BigDecimal) t[2], salvati.get(suoi.get(k)), reali.get(suoi.get(k)), k + 1, suoi.size()));
            }
        }
    }

    /** Divide {@code importo} fra i tratti scelti in proporzione alla quantità; il resto dell'arrotondamento va sul tratto maggiore. */
    private static void Dividi(BigDecimal importo, List<Object[]> tratti, java.util.function.Predicate<Object[]> quali, Map<Integer, BigDecimal> risultato) {
        BigDecimal quantita = BigDecimal.ZERO, resto = importo;
        int maggiore = -1;
        for (int i = 0; i < tratti.size(); i++) {
            if (!quali.test(tratti.get(i))) continue;
            BigDecimal q = (BigDecimal) tratti.get(i)[2];
            quantita = quantita.add(q);
            if (maggiore < 0 || q.compareTo((BigDecimal) tratti.get(maggiore)[2]) > 0) maggiore = i;
        }
        for (int i = 0; i < tratti.size(); i++) {
            if (!quali.test(tratti.get(i))) continue;
            BigDecimal quota = importo.multiply((BigDecimal) tratti.get(i)[2]).divide(quantita, 2, RoundingMode.HALF_UP);
            risultato.put(i, quota);
            resto = resto.subtract(quota);
        }
        if (maggiore >= 0) risultato.merge(maggiore, resto, BigDecimal::add);
    }

    //=====================================================================================================
    //=== SCRITTURA
    //=====================================================================================================

    /**
     * Applica il piano: valore e note di ogni gamba (con lo storico delle modifiche), una gamba che paga più spese divisa in un movimento
     * per spesa, e il collegamento dell'estratto da cui viene la spesa a tutto il gruppo del movimento.
     * @param idDocumenti per ogni file (stesso indice di {@link Riga#file()}) il documento di supporto registrato, {@code 0} se
     *                    la registrazione non è riuscita
     * @return quanti movimenti sono stati modificati
     */
    static int Applica(Piano piano, int[] idDocumenti) {
        int n = 0;
        for (Abbinamento a : piano.abbinamenti) {
            for (String[] v : a.movimenti) {
                List<Parte> parti = a.PartiDi(v);
                n++;
                if (parti.size() > 1 && Dividi(piano.archivio, a, v, parti, idDocumenti)) continue;
                String note = v[21] == null ? "" : v[21];
                String nuove = Note(a, v);
                BigDecimal reale = BigDecimal.ZERO;
                for (Parte p : parti) reale = reale.add(p.reale());
                GUI_ModificaMovimento.ScriviSoloPrezzoENote(v, reale.toPlainString(),
                        note.isBlank() ? nuove : note + "<br>" + nuove, true, FONTE_PREZZO);
                for (Parte p : parti) Collega(v, p.pagamento(), idDocumenti);
            }
        }
        return n;
    }

    private static void Collega(String[] v, Riga pagamento, int[] idDocumenti) {
        int id = pagamento.file() < idDocumenti.length ? idDocumenti[pagamento.file()] : 0;
        if (id > 0) DocumentiFonte.CollegaAlGruppo(v, id);
    }

    /** Perché una gamba che paga più spese non si può dividere, {@code null} se si può. */
    static String NonDivisibile(String[] v) {
        if (v.length > 22 && "AU".equalsIgnoreCase(v[22])) return "e' una riga generata da una classificazione";
        if (!Funzioni.noData(v[20]) || v.length > 43 && !Funzioni.noData(v[43]) || v.length > 45 && !Funzioni.noData(v[45])) {
            return "e' collegato ad altri movimenti (classificazione, commissione o operazione)";
        }
        if (v[0].split("_").length < 5) return "l'ID non e' nella forma attesa";
        return Funzioni.noData(v[13]) ? null : "non e' un'uscita semplice di un solo token";
    }

    /**
     * Divide una gamba in un movimento per spesa, allo stesso istante. Ogni pezzo è una copia con la sua quantità, il valore reale e le note
     * della sua spesa; il primo tiene l'ID, gli altri il primo libero dopo. Blocco, hash, lignaggio e documenti restano quelli della gamba, e lo
     * storico ne conserva la riga in una voce sola ({@link MiniPay_SpeseCarta#OP_DIVISIONE}).
     * @return {@code false} se non è stato possibile (nessun movimento toccato)
     */
    private static boolean Dividi(Map<String, String[]> archivio, Abbinamento a, String[] v, List<Parte> parti, int[] idDocumenti) {
        if (NonDivisibile(v) != null || archivio.get(v[0]) != v) return false;
        String prima = Importazioni.SerializzaRiga(v);
        String lignaggio = MovimentiStorico.AssicuraLignaggio(v);
        List<String[]> pezzi = new ArrayList<>();
        archivio.remove(v[0]);
        for (Parte p : parti) {
            String id = MovimentiCrypto.getIDUnivoco(archivio, v[0]);
            if (id == null) {
                for (String[] x : pezzi) archivio.remove(x[0]);
                archivio.put(v[0], v);
                return false;
            }
            String[] r = v.clone();
            r[0] = id;
            r[10] = "-" + p.quantita().stripTrailingZeros().toPlainString();
            r[15] = p.reale().toPlainString();
            r[32] = "SI";
            r[40] = FONTE_PREZZO;
            for (int c : CAMPI_MOTORE) if (c < r.length) r[c] = "";
            String note = v[21] == null ? "" : v[21], nuove = NoteParte(a, p, parti.size());
            r[21] = note.isBlank() ? nuove : note + "<br>" + nuove;
            //Il pezzo entra subito: il successivo cerca il suo ID anche contro di lui
            archivio.put(id, r);
            pezzi.add(r);
        }
        MovimentiStorico.AccodaModifica(lignaggio, pezzi.get(0)[0], v[0], prima, MiniPay_SpeseCarta.OP_DIVISIONE);
        for (int i = 0; i < pezzi.size(); i++) Collega(pezzi.get(i), parti.get(i).pagamento(), idDocumenti);
        return true;
    }

    private static String Etichetta(Parte p) {
        return MARCATORE + (p.totale() > 1 ? " " + p.indice() + "/" + p.totale() : "");
    }

    /** Le note di una gamba: la sua spesa, o tutte le sue spese se non si divide. Niente ';' (il file dei movimenti li cancella). */
    static String Note(Abbinamento a, String[] v) {
        List<Parte> parti = a.PartiDi(v);
        if (parti.size() == 1) return NoteParte(a, parti.get(0), 1);
        List<String> righe = new ArrayList<>();
        BigDecimal salvato = BigDecimal.ZERO, reale = BigDecimal.ZERO;
        for (Parte p : parti) {
            righe.add(RigaSpesa(p));
            salvato = salvato.add(p.salvato());
            reale = reale.add(p.reale());
        }
        righe.add(MARCATORE + ": " + Valori(salvato, reale) + ", " + parti.size() + " spese in un movimento");
        return String.join("<br>", righe).replace(";", ",");
    }

    /** @param spese quante spese paga la gamba: più di una se questa parte nasce da una divisione */
    private static String NoteParte(Abbinamento a, Parte p, int spese) {
        StringBuilder s = new StringBuilder(RigaSpesa(p)).append("<br>").append(Etichetta(p)).append(": ").append(Valori(p.salvato(), p.reale()));
        if (spese > 1) {
            s.append("<br>").append(Etichetta(p)).append(": valore salvato in proporzione, il movimento della catena era di ")
                    .append(Quantita(p.gamba()).stripTrailingZeros().toPlainString().replace('.', ',')).append(" ").append(p.gamba()[8].trim()).append(" per ")
                    .append(spese).append(" spese regolate insieme");
        }
        if (a.perOrdine) s.append(", spesa scelta in ordine fra altre di pari importo");
        return s.toString().replace(";", ",");
    }

    private static String RigaSpesa(Parte parte) {
        Riga p = parte.pagamento();
        StringBuilder s = new StringBuilder(Etichetta(parte)).append(": ").append(p.descrizione().isBlank() ? "-" : p.descrizione())
                .append(", spesa del ").append(p.giorno().format(GIORNO));
        Long aut = p.autorizzazioneMs();
        if (aut != null) s.append(", autorizzata il ").append(Instant.ofEpochMilli(aut).atZone(FUSO).format(ISTANTE));
        s.append(", addebito ").append(MiniPay_SpeseCarta.Importo(p.addebito())).append(" EUR");
        if (parte.totale() > 1) s.append(", quota di questo movimento ").append(MiniPay_SpeseCarta.Importo(parte.reale())).append(" EUR");
        return s.append(", rif. ").append(p.id()).toString();
    }

    private static String Valori(BigDecimal salvato, BigDecimal reale) {
        BigDecimal spread = salvato.subtract(reale);
        return "valore salvato " + MiniPay_SpeseCarta.Importo(salvato) + " EUR, valore reale " + MiniPay_SpeseCarta.Importo(reale) + " EUR, spread "
                + MiniPay_SpeseCarta.Segno(spread) + " EUR (" + MiniPay_SpeseCarta.Segno(MiniPay_SpeseCarta.Percentuale(spread, reale)) + "%)";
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
                for (Parte x : a.parti) {
                    boolean prima = x.indice() == 1;
                    h.append("<tr><td>").append(MiniPay_SpeseCarta.Html(x.gamba()[1])).append("</td><td>").append(MiniPay_SpeseCarta.Html(x.gamba()[8]))
                            .append("</td><td>").append(prima ? x.pagamento().giorno().format(GIORNO) : "").append("</td><td>")
                            .append(prima ? MiniPay_SpeseCarta.Html(x.pagamento().descrizione()) : "(" + x.indice() + "/" + x.totale() + ")")
                            .append("</td><td align='right'>").append(prima ? MiniPay_SpeseCarta.Importo(x.pagamento().addebito()) : "")
                            .append("</td><td align='right'>").append(MiniPay_SpeseCarta.Importo(x.salvato()))
                            .append("</td><td align='right'>").append(MiniPay_SpeseCarta.Importo(x.reale()))
                            .append("</td><td align='right'>").append(MiniPay_SpeseCarta.Segno(x.salvato().subtract(x.reale())))
                            .append("</td></tr>");
                }
            }
            BigDecimal diff = p.totaleSalvato().subtract(p.totaleReale());
            h.append("<tr><td colspan='5'><b>Totale</b></td><td align='right'><b>").append(MiniPay_SpeseCarta.Importo(p.totaleSalvato()))
                    .append("</b></td><td align='right'><b>").append(MiniPay_SpeseCarta.Importo(p.totaleReale()))
                    .append("</b></td><td align='right'><b>").append(MiniPay_SpeseCarta.Segno(diff)).append("</b></td></tr></table><br>");
            h.append("Spread complessivo: <b>").append(MiniPay_SpeseCarta.Segno(diff)).append(" EUR (")
                    .append(MiniPay_SpeseCarta.Segno(p.spreadPercentuale())).append("%)</b> su ").append(p.speseAbbinate())
                    .append(p.speseAbbinate() == 1 ? " spesa" : " spese").append(" e ").append(p.movimentiCorretti())
                    .append(" movimenti.<br>");
            int divisi = p.movimentiDaDividere();
            if (divisi > 0) {
                h.append("<b>").append(divisi).append(divisi == 1 ? " movimento paga" : " movimenti pagano").append("</b> pi&ugrave; spese regolate insieme: ")
                        .append(divisi == 1 ? "viene diviso" : "vengono divisi").append(" in un movimento per spesa.<br>");
            }
            h.append("<i>Spread = valore salvato sul movimento meno valore reale della spesa: positivo vuol dire che il movimento"
                    + " era valorizzato piu' della spesa.<br>Una spesa pagata in due movimenti (prima l'USDG libero, poi"
                    + " l'aXlrUSDG) divide l'addebito in proporzione alla quantit&agrave;.<br>L'orario dei movimenti non cambia: resta"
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
     * L'identificativo della spesa scritto nelle note di un movimento abbinato: i movimenti che hanno lo stesso sono le parti di una spesa sola.
     * @return {@code null} se le note non ne hanno, o ne hanno di più spese (un movimento che non si è potuto dividere)
     */
    static String RiferimentoUnico(String note) {
        if (note == null || !note.contains(MARCATORE)) return null;
        String trovato = null;
        Matcher m = RIFERIMENTO.matcher(note);
        while (m.find()) {
            if (trovato != null && !trovato.equals(m.group(1))) return null;
            trovato = m.group(1);
        }
        return trovato;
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

    /** I token usciti, positivi. */
    private static BigDecimal Quantita(String[] v) {
        BigDecimal q = MiniPay_SpeseCarta.Numero(v[10]);
        return q == null ? BigDecimal.ZERO : q.abs();
    }

    private static BigDecimal Salvato(String[] v) {
        BigDecimal s = MiniPay_SpeseCarta.Numero(v[15]);
        return s == null ? BigDecimal.ZERO : s.abs();
    }

    private static String Descrivi(Riga r) {
        return r.giorno().format(GIORNO) + " " + r.descrizione() + " " + MiniPay_SpeseCarta.Importo(r.importo()) + " " + r.valuta();
    }
}
