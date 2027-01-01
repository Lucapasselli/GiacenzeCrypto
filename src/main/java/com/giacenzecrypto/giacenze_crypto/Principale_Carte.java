package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Logica della scheda <i>Carte</i>: un elenco unico delle spese di tutte le carte, con i totali per carta, anno e mese.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li><b>È informativo e sta fuori dal motore</b>: non scrive nessuna riga del registro, non entra in {@code Epoca()}, nel golden
 * master né nelle dichiarazioni. Legge e basta.</li>
 * <li><b>Due fonti, due nature.</b> La carta Crypto.com è una prepagata in euro: il CSV è un conto in euro (bonifico, Fiat Wallet,
 * carta, spesa o bancomat) e l'evento fiscale è avvenuto a monte, quindi <b>non</b> è nei movimenti e le sue spese <b>non</b>
 * entrano nel «Cashout e spese» della Dashboard. Le altre carte (Binance, ether.fi, MiniPay, OKX e quelle classificate a mano)
 * spendono cripto: le righe vengono dai movimenti {@code SPESA CON CARTA}, già nel registro.</li>
 * <li><b>Il CSV Crypto.com si legge come lo legge la pagina <i>Carta Crypto.com</i></b> ({@link CDC_FiatECardWallet#LeggiRigheCarta},
 * {@link CDC_FiatECardWallet#ColonnaEuro}): un parser nuovo farebbe divergere i totali. Una riga senza colonna in euro non si
 * scarta in silenzio, si conta ({@link Esito#righeSenzaEuro}) come fa la scheda.</li>
 * <li><b>Si classifica prima per descrizione, poi per segno</b>: un {@code Refund reversal} è negativo ma è un rimborso annullato,
 * un {@code ATM Fee} è una commissione e non un prelievo.</li>
 * <li><b>Le ricariche si abbinano solo dalla carta al Fiat Wallet</b>, per giorno e importo esatto, ciascun {@code Top Up Card}
 * una volta sola. L'inverso segnalerebbe come orfane le ricariche della vecchia carta. Il Fiat Wallet caricato può non coprire
 * tutto il periodo: l'assenza di un abbinamento è un fatto, non una diagnosi.</li>
 * <li>Gli orari del CSV Crypto.com sono UTC e si usano com'è, come fa la pagina <i>Carta Crypto.com</i>.</li>
 * </ul>
 * Solo logica: nessun Swing, quello che serve arriva dai parametri. Il pannello è {@link GUI_Carte}.
 */
final class Principale_Carte {

    private Principale_Carte() {}

    /** Nome della carta Crypto.com nell'elenco. */
    static final String CARTA_CRYPTOCOM = "Crypto.com";

    /** Il campo 5 del rimborso di una carta (Binance). Altre due copie: {@code Importazioni} e {@code Principale_Dashboard}. */
    static final String CAMPO5_RIMBORSO_SU_CARTA = "RIMBORSO SU CARTA";

    static final String DETTAGLIO_RICARICA_ABBINATA = "Top Up Card del Fiat Wallet";
    static final String DETTAGLIO_RICARICA_NON_ABBINATA = "Nessun Top Up Card corrispondente nel Fiat Wallet caricato";
    /** Una ricarica di prima della prima riga del Fiat Wallet, o senza nessun file: non si può dire se manca (B34). */
    static final String DETTAGLIO_RICARICA_FUORI_DAL_FILE = "Il file del Fiat Wallet non arriva a quel giorno";

    private static final Pattern ATM_COMMISSIONE = Pattern.compile("^atm\\s+fee.*");
    private static final Pattern ATM = Pattern.compile("^atm(\\s.*)?$");

    /** Che cosa è una riga, dal punto di vista di chi legge. */
    enum Tipo {
        SPESA("Spesa"),
        RIMBORSO("Rimborso"),
        CONTANTI("Prelievo di contanti"),
        COMMISSIONE("Commissione"),
        RICARICA("Ricarica"),
        ALTRO("Altro movimento");

        private final String etichetta;

        Tipo(String etichetta) {
            this.etichetta = etichetta;
        }

        String Etichetta() {
            return etichetta;
        }
    }

    /**
     * Una riga dell'elenco.
     *
     * @param carta il nome della carta
     * @param data {@code yyyy-MM-dd HH:mm} o {@code yyyy-MM-dd HH:mm:ss}, come sta nella fonte
     * @param tipo che cosa è
     * @param descrizione l'esercente o la causale, come la dice la fonte
     * @param importo euro <b>con il segno visto dalla carta</b>: negativo se i soldi escono (spesa, contanti, commissione), positivo se
     *        entrano (ricarica, rimborso). Un rimborso annullato è negativo
     * @param dettaglio il testo in più (note del movimento, abbinamento della ricarica), vuoto se non c'è
     * @param idMovimento l'ID del movimento nel registro, {@code null} per le righe del CSV Crypto.com
     * @param senzaPrezzo il movimento non ha un valore in euro: l'importo è zero e la riga è fuori dai totali (B33). Uno zero confermato è un prezzo
     * @param parti i movimenti di una spesa uscita dal wallet in più volte ({@link #Unisci}), in ordine di tempo. Vuoto se il movimento è uno
     */
    record Voce(String carta, String data, Tipo tipo, String descrizione, BigDecimal importo, String dettaglio, String idMovimento, boolean senzaPrezzo, List<Voce> parti) {

        Voce(String carta, String data, Tipo tipo, String descrizione, BigDecimal importo, String dettaglio, String idMovimento, boolean senzaPrezzo) {
            this(carta, data, tipo, descrizione, importo, dettaglio, idMovimento, senzaPrezzo, List.of());
        }

        Voce(String carta, String data, Tipo tipo, String descrizione, BigDecimal importo, String dettaglio, String idMovimento) {
            this(carta, data, tipo, descrizione, importo, dettaglio, idMovimento, false);
        }

        /** @return il giorno, o {@code null} se la data non si legge */
        LocalDate Giorno() {
            if (data == null || data.length() < 10) return null;
            try {
                return LocalDate.parse(data.substring(0, 10));
            } catch (java.time.format.DateTimeParseException ex) {
                return null;
            }
        }

        /** @return l'anno, 0 se la data non si legge */
        int Anno() {
            LocalDate g = Giorno();
            return g == null ? 0 : g.getYear();
        }

        /** @return {@code yyyy-MM}, vuoto se la data non si legge */
        String Mese() {
            return Giorno() == null ? "" : data.substring(0, 7);
        }

        Voce ConDettaglio(String nuovo) {
            return new Voce(carta, data, tipo, descrizione, importo, nuovo, idMovimento, senzaPrezzo, parti);
        }
    }

    /**
     * Le righe lette da una fonte.
     *
     * @param voci le righe riconosciute, in ordine di data
     * @param righeSenzaEuro righe del CSV senza una colonna in euro leggibile: non contano nei totali, la scheda le dichiara
     */
    record Esito(List<Voce> voci, int righeSenzaEuro) {}

    /**
     * I totali di un insieme di righe. Tutti gli importi sono <b>positivi come somme</b> ({@code spese} è quanto è uscito per spese),
     * tranne {@code altro} e {@code flusso} che tengono il segno.
     *
     * @param spese quanto è uscito per spese (le spese annullate dai {@code Refund reversal} non cambiano questa cifra)
     * @param rimborsi rimborsi ricevuti, al netto di quelli annullati
     * @param contanti prelievi di contanti
     * @param commissioni commissioni (bancomat e simili)
     * @param ricariche soldi entrati sulla carta
     * @param altro altri movimenti, con il segno
     * @param flusso somma di tutte le righe con il segno: entrato meno uscito
     * @param numeroSpese quante righe di spesa
     * @param numeroVoci quante righe in tutto
     */
    record Totali(BigDecimal spese, BigDecimal rimborsi, BigDecimal contanti, BigDecimal commissioni, BigDecimal ricariche,
            BigDecimal altro, BigDecimal flusso, int numeroSpese, int numeroVoci) {

        /** Quanto è costata davvero la carta: spese, contanti e commissioni meno i rimborsi. */
        BigDecimal UscitaNetta() {
            return spese.add(contanti).add(commissioni).subtract(rimborsi);
        }
    }

    // ===================================================================================================================
    // Carta Crypto.com (CSV)
    // ===================================================================================================================

    /**
     * Che cosa è una riga della carta Crypto.com. Decide la descrizione, il segno solo per il resto.
     *
     * @param descrizione la descrizione della riga
     * @param importo l'importo in euro con il suo segno
     */
    static Tipo ClassificaRigaCryptoCom(String descrizione, BigDecimal importo) {
        String d = descrizione == null ? "" : descrizione.trim().toLowerCase(java.util.Locale.ROOT);
        if (d.startsWith("refund")) return Tipo.RIMBORSO; // anche "Refund reversal": segno negativo, stesso tipo
        if (ATM_COMMISSIONE.matcher(d).matches()) return Tipo.COMMISSIONE;
        if (ATM.matcher(d).matches()) return Tipo.CONTANTI;
        if (d.startsWith("eur deposit")) return Tipo.RICARICA;
        if (d.startsWith("dne funds transfer")) return Tipo.ALTRO; // passaggio dalla vecchia carta, non una ricarica dal Fiat Wallet
        return importo.signum() < 0 ? Tipo.SPESA : Tipo.ALTRO;
    }

    /** Una riga della carta Crypto.com che ha un importo in euro. */
    static Voce VoceCryptoCom(String data, String descrizione, BigDecimal importo) {
        return new Voce(CARTA_CRYPTOCOM, data, ClassificaRigaCryptoCom(descrizione, importo), descrizione, importo, "", null);
    }

    /**
     * Le righe della carta Crypto.com.
     *
     * @param righeCarta le righe come le rende {@link CDC_FiatECardWallet#LeggiRigheCarta}
     */
    static Esito DaCartaCryptoCom(Map<String, String> righeCarta) {
        List<Voce> voci = new ArrayList<>();
        int senzaEuro = 0;
        if (righeCarta != null) {
            for (String riga : righeCarta.values()) {
                int colonna = CDC_FiatECardWallet.ColonnaEuro(riga);
                if (colonna == CDC_FiatECardWallet.COLONNA_EURO_ASSENTE) {
                    senzaEuro++;
                    continue;
                }
                String[] s = riga.split(",");
                BigDecimal importo;
                try {
                    importo = new BigDecimal(s[colonna].trim());
                } catch (NumberFormatException ex) {
                    senzaEuro++;
                    continue;
                }
                voci.add(VoceCryptoCom(s[0].trim(), s[1].trim(), importo));
            }
        }
        voci.sort(Comparator.comparing(Voce::data));
        return new Esito(voci, senzaEuro);
    }

    /**
     * Dice per ogni ricarica della carta Crypto.com se c'è il {@code Top Up Card} corrispondente nel Fiat Wallet caricato: stesso
     * giorno e stesso importo, ciascun {@code Top Up Card} usato una volta sola. Solo in questo verso (vedi la descrizione della classe). Di quelle fuori
     * dai giorni che il file del Fiat Wallet copre non si può dire niente: un file che comincia dopo le farebbe sembrare tutte mancanti.
     *
     * @param voci le righe della carta Crypto.com
     * @param righeFiatWallet le righe come le rende {@link CDC_FiatECardWallet#LeggiRigheFiatWallet}
     * @return le stesse righe, con il dettaglio scritto sulle ricariche
     */
    static List<Voce> AbbinaRicariche(List<Voce> voci, Map<String, String> righeFiatWallet) {
        Map<String, Integer> disponibili = new HashMap<>();
        String primo = null, ultimo = null;
        if (righeFiatWallet != null) {
            for (String riga : righeFiatWallet.values()) {
                String[] s = riga.split(",");
                if (s[0].trim().length() >= 10) {
                    String giorno = s[0].trim().substring(0, 10);
                    if (primo == null || giorno.compareTo(primo) < 0) primo = giorno;
                    if (ultimo == null || giorno.compareTo(ultimo) > 0) ultimo = giorno;
                }
                if (s.length < CDC_FiatECardWallet.CAMPI_RIGA_FIATWALLET || !"viban_card_top_up".equalsIgnoreCase(s[9].trim())) continue;
                try {
                    disponibili.merge(Chiave(s[0], new BigDecimal(s[3].trim()).abs()), 1, Integer::sum);
                } catch (NumberFormatException ex) {
                    // riga illeggibile: non abbina niente
                }
            }
        }
        List<Voce> risultato = new ArrayList<>(voci.size());
        for (Voce v : voci) {
            if (v.tipo() != Tipo.RICARICA || !CARTA_CRYPTOCOM.equals(v.carta())) {
                risultato.add(v);
                continue;
            }
            String chiave = Chiave(v.data(), v.importo().abs());
            Integer n = disponibili.get(chiave);
            if (n != null && n > 0) {
                disponibili.put(chiave, n - 1);
                risultato.add(v.ConDettaglio(DETTAGLIO_RICARICA_ABBINATA));
            } else {
                String giorno = v.data().length() < 10 ? "" : v.data().substring(0, 10);
                boolean coperto = primo != null && giorno.compareTo(primo) >= 0 && giorno.compareTo(ultimo) <= 0;
                risultato.add(v.ConDettaglio(coperto ? DETTAGLIO_RICARICA_NON_ABBINATA : DETTAGLIO_RICARICA_FUORI_DAL_FILE));
            }
        }
        return risultato;
    }

    /** Giorno e importo: la ricarica della carta e quella del Fiat Wallet si riconoscono così ({@link ContoCryptoCom#Ricariche}). */
    static String Chiave(String data, BigDecimal importo) {
        String giorno = data == null || data.length() < 10 ? "" : data.substring(0, 10);
        return giorno + "|" + importo.stripTrailingZeros().toPlainString();
    }

    // ===================================================================================================================
    // Carte che spendono cripto (movimenti del registro)
    // ===================================================================================================================

    /**
     * Le spese e i rimborsi delle carte che spendono cripto, dai movimenti del registro.
     * <ul>
     * <li>Spesa: campo 5 {@code SPESA CON CARTA}, in qualunque categoria (le righe Binance sono {@code PF}, le altre {@code PC}).</li>
     * <li>Rimborso: {@code DF} con campo 5 {@code RIMBORSO SU CARTA}, oppure {@code DC} con campo 18 «Annullo spesa carta».</li>
     * <li>L'importo è il valore in euro della riga ({@code v[15]}): dove un CSV della carta è stato abbinato è già l'addebito reale.</li>
     * </ul>
     * Il nome della carta viene dalla causale (ether.fi, MiniPay, OKX) o dall'exchange (Binance). Una spesa classificata a mano
     * tiene la causale originale e non lo dice: allora vale la carta già riconosciuta sullo stesso wallet, altrimenti «Altra carta».
     *
     * <p>Una spesa che la carta OKX ha preso in più volte (prima l'USDG libero, poi l'aXlrUSDG) è <b>una riga sola</b>, se l'estratto conto l'ha
     * riconosciuta: i movimenti restano separati nel registro, perché sono monete diverse, e stanno in {@link Voce#parti}.</p>
     *
     * @param movimenti le righe del registro (una copia: il chiamante gestisce la concorrenza)
     */
    static List<Voce> DaMovimenti(Collection<String[]> movimenti) {
        Map<String, String> cartaDelWallet = new HashMap<>();
        List<String[]> righe = new ArrayList<>();
        for (String[] v : movimenti) {
            if (!RigaDiCarta(v)) continue;
            righe.add(v);
            String nome = NomeDaCausale(v);
            if (nome != null) cartaDelWallet.putIfAbsent(ChiaveWallet(v), nome);
        }
        List<Voce> voci = new ArrayList<>(righe.size());
        Map<String, List<Voce>> spese = new java.util.LinkedHashMap<>();
        for (String[] v : righe) {
            String nome = NomeDaCausale(v);
            if (nome == null) nome = cartaDelWallet.get(ChiaveWallet(v));
            if (nome == null) nome = "Altra carta (" + WalletBreve(v[3]) + ")";
            boolean rimborso = !Spesa(v);
            BigDecimal valore = NumeroOZero(v[15]).abs();
            Voce voce = new Voce(nome, v[1] == null ? "" : v[1].trim(), rimborso ? Tipo.RIMBORSO : Tipo.SPESA,
                    v[7] == null ? "" : v[7].trim(), rimborso ? valore : valore.negate(), PulisciNote(v.length > 21 ? v[21] : ""), v[0],
                    valore.signum() == 0 && (v.length <= 32 || v[32] == null || !v[32].trim().equalsIgnoreCase("SI")));
            //Una parte senza prezzo resta una riga: unita alle altre nasconderebbe che il totale della spesa non è intero
            String spesa = rimborso || voce.senzaPrezzo() || v.length <= 21 ? null : OKX_SpeseCarta.RiferimentoUnico(v[21]);
            if (spesa == null) voci.add(voce);
            else spese.computeIfAbsent(nome + "|" + spesa, k -> new ArrayList<>()).add(voce);
        }
        for (List<Voce> parti : spese.values()) voci.add(parti.size() == 1 ? parti.get(0) : Unisci(parti));
        voci.sort(Comparator.comparing(Voce::data));
        return voci;
    }

    /** Le parti di una spesa in una riga: la somma degli importi, con la data e l'ID della parte maggiore e le note di tutte, senza ripetizioni. */
    private static Voce Unisci(List<Voce> parti) {
        List<Voce> l = new ArrayList<>(parti);
        l.sort(Comparator.comparing(Voce::data));
        Voce maggiore = l.stream().max(Comparator.comparing(v -> v.importo().abs())).orElseThrow();
        BigDecimal importo = BigDecimal.ZERO;
        java.util.LinkedHashSet<String> note = new java.util.LinkedHashSet<>();
        for (Voce v : l) {
            importo = importo.add(v.importo());
            note.addAll(List.of(v.dettaglio().split(" \\| ")));
        }
        return new Voce(maggiore.carta(), maggiore.data(), maggiore.tipo(), maggiore.descrizione(), importo, String.join(" | ", note), maggiore.idMovimento(), false, List.copyOf(l));
    }

    // ===================================================================================================================
    // Nexo Card (CSV di Nexo conservati fra i documenti di origine)
    // ===================================================================================================================

    /** Nome della carta Nexo nell'elenco. */
    static final String CARTA_NEXO = "Nexo";

    /**
     * Le righe della Nexo Card, dai CSV di Nexo ({@link NexoCreditLine#LeggiCsv}). In modalità credito le spese non sono movimenti
     * (il debito del fido resta fuori dall'app, gli euro escono al saldo), quindi si leggono da qui, come la carta Crypto.com.
     * <ul>
     * <li>{@code Nexo Card Purchase}: spesa, importo in euro dalla colonna di uscita ({@code Output Amount} in EUR).</li>
     * <li>{@code Nexo Card Refund}: rimborso dell'esercente, in euro.</li>
     * <li>{@code Nexo Card Cashback Reversal}: storno del cashback, in euro, come «altro movimento». Gli storni a zero non si mostrano.</li>
     * <li>{@code Nexo Card Transaction Fee}: commissione di cambio, che Nexo dà solo in dollari. Si converte con il cambio della spesa più
     * vicina nel tempo (quella riga ha dollari ed euro). Senza nessuna spesa con il cambio si conta fra le righe senza euro.</li>
     * <li>Le righe rifiutate ({@code rejected}) non sono avvenute, le righe ripetute (stesso id) contano una volta. Una riga che è già un
     * movimento {@code SPESA CON CARTA} (stesso id in {@code [24]}) non si ripete.</li>
     * </ul>
     * Le date sono nel fuso del programma (Europe/Rome), come i movimenti.
     *
     * @param righe le righe dei CSV di Nexo
     * @param giaNeiMovimenti gli id delle righe già nei movimenti come spese o rimborsi di carta
     */
    static Esito DaNexo(Collection<NexoCreditLine.Riga> righe, java.util.Set<String> giaNeiMovimenti) {
        Map<String, NexoCreditLine.Riga> perId = new java.util.LinkedHashMap<>();
        for (NexoCreditLine.Riga r : righe) {
            if (r.Dettagli().toLowerCase(java.util.Locale.ROOT).contains("rejected")) continue;
            if (giaNeiMovimenti != null && giaNeiMovimenti.contains(r.Id())) continue;
            perId.putIfAbsent(r.Id(), r);
        }
        //Cambio euro per dollaro delle spese, per le commissioni che Nexo dà solo in dollari
        TreeMap<Long, BigDecimal> cambi = new TreeMap<>();
        for (NexoCreditLine.Riga r : perId.values()) {
            if (r.Tipo().equalsIgnoreCase("Nexo Card Purchase") && "EUR".equalsIgnoreCase(r.MonetaOut()) && r.QtaIn().signum() != 0
                    && r.QtaOut().signum() != 0 && r.MonetaIn().toUpperCase(java.util.Locale.ROOT).matches("USDX|XUSD|USD")) {
                cambi.put(r.Istante(), r.QtaOut().abs().divide(r.QtaIn().abs(), java.math.MathContext.DECIMAL64));
            }
        }
        List<Voce> voci = new ArrayList<>();
        int senzaEuro = 0;
        java.time.format.DateTimeFormatter formato = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        for (NexoCreditLine.Riga r : perId.values()) {
            String tipo = r.Tipo();
            Tipo t;
            BigDecimal importo;
            if (tipo.equalsIgnoreCase("Nexo Card Purchase") || tipo.equalsIgnoreCase("Nexo Card Refund")
                    || tipo.equalsIgnoreCase("Nexo Card Cashback Reversal")) {
                if (!"EUR".equalsIgnoreCase(r.MonetaOut())) {
                    senzaEuro++;
                    continue;
                }
                BigDecimal euro = r.QtaOut().abs().setScale(2, java.math.RoundingMode.HALF_UP);
                if (tipo.equalsIgnoreCase("Nexo Card Purchase")) {
                    t = Tipo.SPESA;
                    importo = euro.negate();
                } else if (tipo.equalsIgnoreCase("Nexo Card Refund")) {
                    t = Tipo.RIMBORSO;
                    importo = euro;
                } else {
                    if (euro.signum() == 0) continue;
                    t = Tipo.ALTRO;
                    importo = euro.negate();
                }
            } else if (tipo.equalsIgnoreCase("Nexo Card Transaction Fee")) {
                Map.Entry<Long, BigDecimal> prima = cambi.floorEntry(r.Istante()), dopo = cambi.ceilingEntry(r.Istante());
                Map.Entry<Long, BigDecimal> vicino = prima == null ? dopo : dopo == null ? prima
                        : r.Istante() - prima.getKey() <= dopo.getKey() - r.Istante() ? prima : dopo;
                if (vicino == null) {
                    senzaEuro++;
                    continue;
                }
                t = Tipo.COMMISSIONE;
                importo = r.QtaIn().abs().multiply(vicino.getValue()).setScale(2, java.math.RoundingMode.HALF_UP).negate();
            } else {
                continue;
            }
            String[] d = DescrizioneNexo(r.Dettagli());
            if (t == Tipo.ALTRO) d = new String[]{"Storno del cashback", d[1]};
            if (t == Tipo.COMMISSIONE) d = new String[]{"Commissione di cambio " + d[0], "addebitata in dollari: " + r.QtaIn().abs().stripTrailingZeros().toPlainString()
                    + " " + r.MonetaIn() + ", in euro al cambio della spesa più vicina"};
            String data = java.time.LocalDateTime.ofEpochSecond(r.Istante(), 0, java.time.ZoneOffset.UTC).atZone(java.time.ZoneOffset.UTC)
                    .withZoneSameInstant(java.time.ZoneId.systemDefault()).format(formato);
            voci.add(new Voce(CARTA_NEXO, data, t, d[0], importo, d[1], null));
        }
        voci.sort(Comparator.comparing(Voce::data));
        return new Esito(voci, senzaEuro);
    }

    /** I dettagli di Nexo ({@code approved / ESERCENTE | Città | Paese}): l'esercente e il resto, senza lo stato. */
    static String[] DescrizioneNexo(String dettagli) {
        String d = dettagli == null ? "" : dettagli.trim();
        int barra = d.indexOf(" / ");
        if (barra >= 0 && d.substring(0, barra).trim().matches("(?i)approved|pending|completed")) d = d.substring(barra + 3).trim();
        else if (d.equalsIgnoreCase("approved")) d = "";
        int sep = d.indexOf(" | ");
        return sep < 0 ? new String[]{d, ""} : new String[]{d.substring(0, sep).trim(), d.substring(sep + 3).trim()};
    }

    /** Gli id del CSV ({@code [24]}) delle righe Nexo che sono già nei movimenti come spese o rimborsi di carta. */
    static java.util.Set<String> IdNexoNeiMovimenti(Collection<String[]> movimenti) {
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (String[] v : movimenti) {
            if (RigaDiCarta(v) && v.length > 24 && v[24] != null && !v[24].isBlank() && v[3] != null
                    && NexoCreditLine.EXCHANGE.equalsIgnoreCase(v[3].trim())) ids.add(v[24].trim());
        }
        return ids;
    }

    /** @return {@code true} se la riga è una spesa o un rimborso di carta */
    static boolean RigaDiCarta(String[] v) {
        return v != null && v.length > 18 && v[0] != null && (Spesa(v) || Rimborso(v));
    }

    private static boolean Spesa(String[] v) {
        return v[5] != null && MovimentiCrypto.CAMPO5_SPESA_CON_CARTA.equalsIgnoreCase(v[5].trim());
    }

    private static boolean Rimborso(String[] v) {
        String categoria = v[0].substring(v[0].lastIndexOf('_') + 1).trim().toUpperCase();
        String campo5 = v[5] == null ? "" : v[5].trim();
        String campo18 = v[18] == null ? "" : v[18].trim();
        if (categoria.equals("DF")) return CAMPO5_RIMBORSO_SU_CARTA.equalsIgnoreCase(campo5);
        if (categoria.equals("DC")) return GUI_ClassificazioneMovimento.CAMPO18_ANNULLO_SPESA_CARTA.equalsIgnoreCase(campo18);
        return false;
    }

    /** @return la carta che dice la causale (o l'exchange), {@code null} se la riga non la dice */
    private static String NomeDaCausale(String[] v) {
        String causale = v[7] == null ? "" : v[7].trim();
        if (causale.startsWith(Trans_EtherFi.CAUSALE_CARTA)) return "ether.fi";
        if (causale.startsWith(Trans_MiniPay.CAUSALE_CARTA)) return "MiniPay";
        if (causale.startsWith(Trans_XLayer.CAUSALE_CARTA)) return "OKX";
        if (v[3] != null && "Binance".equalsIgnoreCase(v[3].trim())) return "Binance";
        return null;
    }

    private static String ChiaveWallet(String[] v) {
        return (v[3] == null ? "" : v[3].trim()) + "|" + (v[4] == null ? "" : v[4].trim());
    }

    /** Il wallet come si mostra: la rete fra parentesi se c'è (così un indirizzo non occupa la tabella), altrimenti abbreviato. */
    static String WalletBreve(String wallet) {
        String w = wallet == null ? "" : wallet.trim();
        int a = w.lastIndexOf('(');
        int c = w.lastIndexOf(')');
        if (a >= 0 && c > a) return w.substring(a + 1, c);
        if (w.length() > 14) return w.substring(0, 6) + "..." + w.substring(w.length() - 4);
        return w.isEmpty() ? "?" : w;
    }

    /** Le note dei movimenti sono HTML con {@code <br>}: per la tabella una riga sola, senza tag. */
    static String PulisciNote(String note) {
        if (note == null) return "";
        return note.replaceAll("(?i)<br\\s*/?>", " | ").replaceAll("<[^>]*>", "").replaceAll("\\s+", " ").trim();
    }

    /**
     * Quello che il registro sa di un movimento di carta oltre alla riga dell'elenco: wallet, classificazione, la cripto spesa o
     * rimborsata con il suo prezzo unitario, il valore in euro scritto nel registro (che può differire dall'addebito: la differenza è lo
     * spread), le commissioni collegate e l'identificativo esterno. Lo spread e l'addebito reale di ether.fi e MiniPay stanno già nelle
     * note, che il dettaglio mostra a parte.
     *
     * @param v il movimento
     * @param cerca restituisce un movimento dal suo ID ({@code null} se non c'è): serve per le commissioni collegate
     * @return coppie {etichetta, valore}, solo quelle con un valore
     */
    static List<String[]> DettagliMovimento(String[] v, java.util.function.Function<String, String[]> cerca) {
        List<String[]> r = new ArrayList<>();
        if (v == null || v.length < 25) return r;
        Aggiungi(r, "ID del movimento", v[0]);
        String wallet = Pieno(v[3]) ? v[3].trim() : "";
        if (Pieno(v[4])) wallet += (wallet.isEmpty() ? "" : " - ") + v[4].trim();
        Aggiungi(r, "Wallet", wallet);
        String classificazione = Pieno(v[5]) ? v[5].trim() : "";
        if (Pieno(v[18])) classificazione += (classificazione.isEmpty() ? "" : " / ") + v[18].trim();
        Aggiungi(r, "Classificazione", classificazione);
        boolean uscita = Pieno(v[8]) && NumeroOZero(v[10]).signum() != 0;
        String moneta = uscita ? v[8].trim() : Pieno(v[11]) ? v[11].trim() : "";
        BigDecimal qta = NumeroOZero(uscita ? v[10] : v[13]).abs();
        if (!moneta.isEmpty() && qta.signum() != 0) {
            Aggiungi(r, uscita ? "Cripto spesa" : "Cripto ricevuta", qta.stripTrailingZeros().toPlainString() + " " + moneta);
            BigDecimal valore = NumeroOZero(v[15]).abs();
            if (valore.signum() != 0) {
                Aggiungi(r, "Prezzo unitario nel registro (euro)",
                        valore.divide(qta, 8, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString());
            }
        }
        if (Pieno(v[15])) Aggiungi(r, "Valore in euro nel registro", Funzioni.formattaBigDecimal(NumeroOZero(v[15]).abs(), true));
        String chiave = CommissioniCollegate.Chiave(v);
        if (!chiave.isEmpty() && cerca != null) {
            StringBuilder fee = new StringBuilder();
            for (String id : CommissioniCollegate.Membri(chiave)) {
                if (id.equalsIgnoreCase(v[0])) continue;
                String[] w = cerca.apply(id);
                if (w == null || !CommissioniCollegate.isCommissione(w)) continue;
                if (fee.length() > 0) fee.append(" | ");
                fee.append(Principale_CommissioniCollegate.Descrizione(w));
            }
            Aggiungi(r, "Commissioni collegate", fee.toString());
        }
        Aggiungi(r, "Identificativo esterno", v[24]);
        return r;
    }

    /**
     * {@link #DettagliMovimento} di una riga dell'elenco. Di una spesa in più parti una voce uguale per tutte c'è una volta sola, le altre sono numerate
     * nell'ordine in cui le parti sono uscite: in fila gli ID allargherebbero la finestra fino a nascondere l'importo.
     */
    static List<String[]> DettagliVoce(Voce v, java.util.function.Function<String, String[]> cerca) {
        if (v.parti().isEmpty()) return DettagliMovimento(v.idMovimento() == null ? null : cerca.apply(v.idMovimento()), cerca);
        Map<String, String[]> m = new java.util.LinkedHashMap<>();
        for (int i = 0; i < v.parti().size(); i++) {
            for (String[] x : DettagliMovimento(cerca.apply(v.parti().get(i).idMovimento()), cerca)) m.computeIfAbsent(x[0], k -> new String[v.parti().size()])[i] = x[1];
        }
        List<String[]> r = new ArrayList<>();
        m.forEach((k, valori) -> {
            if (java.util.Arrays.stream(valori).distinct().count() == 1) r.add(new String[] {k, valori[0]});
            else for (int i = 0; i < valori.length; i++) if (valori[i] != null) r.add(new String[] {k + " " + (i + 1), valori[i]});
        });
        return r;
    }

    private static boolean Pieno(String s) {
        return s != null && !s.isBlank() && !"null".equalsIgnoreCase(s.trim());
    }

    private static void Aggiungi(List<String[]> r, String etichetta, String valore) {
        if (Pieno(valore)) r.add(new String[]{etichetta, valore.trim()});
    }

    private static BigDecimal NumeroOZero(String s) {
        if (s == null || s.isBlank()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s.trim());
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    // ===================================================================================================================
    // Filtri e totali
    // ===================================================================================================================

    /** Le carte presenti, Crypto.com per prima e le altre in ordine alfabetico. */
    static List<String> Carte(Collection<Voce> voci) {
        TreeSet<String> nomi = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        boolean cryptoCom = false;
        for (Voce v : voci) {
            if (CARTA_CRYPTOCOM.equals(v.carta())) cryptoCom = true;
            else nomi.add(v.carta());
        }
        List<String> r = new ArrayList<>();
        if (cryptoCom) r.add(CARTA_CRYPTOCOM);
        r.addAll(nomi);
        return r;
    }

    /** Gli anni presenti, dal più recente (le righe senza data non hanno anno e non compaiono). */
    static List<Integer> Anni(Collection<Voce> voci) {
        TreeSet<Integer> anni = new TreeSet<>(Comparator.reverseOrder());
        for (Voce v : voci) if (v.Anno() > 0) anni.add(v.Anno());
        return new ArrayList<>(anni);
    }

    /**
     * @param carta il nome della carta, {@code null} per tutte
     * @param anno l'anno, 0 per tutti (con un anno scelto le righe senza data non passano)
     */
    static List<Voce> Filtra(Collection<Voce> voci, String carta, int anno) {
        List<Voce> r = new ArrayList<>();
        for (Voce v : voci) {
            if (carta != null && !carta.equals(v.carta())) continue;
            if (anno != 0 && v.Anno() != anno) continue;
            r.add(v);
        }
        return r;
    }

    /** I totali di un insieme di righe: ogni riga entra in uno e un solo tipo, e {@code flusso} è la somma con il segno di tutte. */
    static Totali Somma(Collection<Voce> voci) {
        EnumMap<Tipo, BigDecimal> somme = new EnumMap<>(Tipo.class);
        for (Tipo t : Tipo.values()) somme.put(t, BigDecimal.ZERO);
        BigDecimal flusso = BigDecimal.ZERO;
        int numeroSpese = 0;
        for (Voce v : voci) {
            somme.merge(v.tipo(), v.importo(), BigDecimal::add);
            flusso = flusso.add(v.importo());
            if (v.tipo() == Tipo.SPESA) numeroSpese++;
        }
        return new Totali(somme.get(Tipo.SPESA).negate(), somme.get(Tipo.RIMBORSO), somme.get(Tipo.CONTANTI).negate(),
                somme.get(Tipo.COMMISSIONE).negate(), somme.get(Tipo.RICARICA), somme.get(Tipo.ALTRO), flusso, numeroSpese,
                voci.size());
    }

    /**
     * I totali per periodo, in ordine di data.
     *
     * @param perMese {@code true} per mese ({@code yyyy-MM}), {@code false} per anno ({@code yyyy})
     */
    static TreeMap<String, Totali> Raggruppa(Collection<Voce> voci, boolean perMese) {
        Map<String, List<Voce>> gruppi = new TreeMap<>();
        for (Voce v : voci) {
            String chiave = perMese ? v.Mese() : (v.Anno() == 0 ? "" : Integer.toString(v.Anno()));
            gruppi.computeIfAbsent(chiave.isEmpty() ? "senza data" : chiave, k -> new ArrayList<>()).add(v);
        }
        TreeMap<String, Totali> r = new TreeMap<>();
        for (Map.Entry<String, List<Voce>> e : gruppi.entrySet()) r.put(e.getKey(), Somma(e.getValue()));
        return r;
    }
}
