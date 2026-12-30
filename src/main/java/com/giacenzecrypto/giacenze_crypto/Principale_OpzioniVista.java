package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Dichiarazione;
import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Famiglia;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Che cosa dicono le pagine <i>Opzioni di calcolo</i>, <i>Rewards</i> e <i>Calcolo W/RW</i> (26/12/2026): le voci con i loro testi, il valore di norma, da
 * che cosa dipendono e come sono scritte nelle dichiarazioni archiviate. Niente Swing e nessuna regola fiscale: le regole stanno nei motori.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li><b>Il valore di una voce si legge dal database</b> ({@link #Valore}), mai da una casella: una casella che all'avvio non riprendeva la scelta salvata
 * ha fatto scrivere nelle dichiarazioni un'opzione diversa da quella usata nei calcoli (B24, B25).</li>
 * <li>I testi dicono che cosa succede, mai come conviene dichiarare.</li>
 * <li>Un'opzione nuova va aggiunta qui, in {@code Principale.Opzioni_Scegli} e, se la legge il motore, in {@code OpzioniRicalcolo.Epoca()}.</li>
 * </ul>
 */
final class Principale_OpzioniVista {

    private Principale_OpzioniVista() {
    }

    enum Pagina {
        CALCOLO("Opzioni di calcolo", "Come il programma calcola le plusvalenze. Una scelta vale subito e per tutti gli anni."),
        PREMI("Rewards", "Quando un premio genera plusvalenza: quando arriva o quando lo vendi."),
        RW("Calcolo W/RW", "Come si formano i righi del quadro e il bollo. Dopo un cambiamento l'anno va ricalcolato in Valori e bollo.");

        final String titolo, sotto;

        Pagina(String titolo, String sotto) {
            this.titolo = titolo;
            this.sotto = sotto;
        }
    }

    enum Comando {
        /** Una riga con un interruttore, valori {@link #SI} e {@link #NO}. */
        INTERRUTTORE,
        /** Una riga per ogni scelta, una sola accesa. */
        UNA_FRA_TANTE,
        /** Una riga con le scelte una accanto all'altra. */
        PREMIO
    }

    /** Su che cosa si vede il cambiamento. */
    enum Effetto {
        PLUSVALENZE("Plusvalenze"), PLUSVALENZE_E_RW("Plusvalenze e W/RW"), QUADRO_RT("Solo quadro T/RT"), RW(""), PREZZI("Prezzi nuovi"), NESSUNO("Nessun numero");

        final String nome;

        Effetto(String nome) {
            this.nome = nome;
        }

        /** {@code true} se cambia le plusvalenze scritte nei movimenti, e quindi si può provare prima di scegliere. */
        boolean SiProva() {
            return this == PLUSVALENZE || this == PLUSVALENZE_E_RW;
        }
    }

    static final String SI = "SI", NO = "NO";
    /** Le tre scelte di un premio: l'ultima c'è solo per il cashback. */
    static final String SUBITO = "SUBITO", ZERO = "ZERO", EURO = "EURO";
    /** Le tre scelte sui trasferimenti fra i propri wallet nel W/RW. */
    static final String CHIUDE = "CHIUDE", NON_CONTA = "NON_CONTA", ORIGINE = "ORIGINE";
    /** Le due sulla liquidità. */
    static final String IVAFE = "IVAFE", MONITORAGGIO = "MONITORAGGIO";

    /** Le voci che non hanno il nome di un'opzione del database, o che ne raccolgono più di una. */
    static final String PER_GRUPPO = "PlusXWallet", SCAMBI = "Plusvalenze_ScambiSempreRilevanti", NON_CLASSIFICATI = "SenzaNonClassificati", COMMISSIONI = "Plusvalenze_NoPlusvalenzeCommissioni",
            SCAMBI_2022 = "Plusvalenze_Pre2023ScambiRilevanti", PREMI_2022 = "Plusvalenze_Pre2023EarnCostoZero", MANUALE = "PlusManuali", CASHBACK = "PDD_CashBack",
            MODO_RW = Principale_ConfrontoRw.OPZIONE, TRASFERIMENTI = "RW_Trasferimenti", LIFO_COMPLESSIVO = "RW_LiFoComplessivo", LIFO_SUB = "RW_LiFoSubMovimenti",
            PREMI_A_ZERO_RW = "RW_StakingZero", BOLLO_PAGATO = "RW_MostraGiacenzeSePagaBollo", FIAT = "RW_FiatInRW", REGIME_FIAT = "RW_LiquiditaRegime";

    record Scelta(String valore, String nome, String sotto, String spiega) { }

    /** Una tabellina: la prima riga sono i titoli, la prima colonna i nomi. */
    record Esempio(String testo, List<String[]> righe) { }

    /**
     * Una voce di una pagina.
     *
     * @param norma  il valore di chi non ha mai scelto. Per la deduzione delle commissioni è quello di un archivio nuovo ({@link #DaPrima})
     * @param spiega che cosa succede nei due casi, una frase per riga
     * @param soglia l'opzione con l'importo da scrivere accanto, {@code null} se non ce n'è
     * @param parole altre parole con cui la si cerca
     */
    record Voce(String id, Pagina pagina, String sezione, String nome, String sotto, Comando comando, Effetto effetto, String norma, List<Scelta> scelte, String spiega, Esempio esempio,
            String soglia, String parole) {

        Scelta Scelta(String valore) {
            return scelte.stream().filter(s -> s.valore.equals(valore)).findFirst().orElse(scelte.get(0));
        }

        boolean Cambiata() {
            return !norma.equals(Valore(id)) && !DaPrima();
        }

        /** @return vero se il valore non è quello di norma perché l'archivio c'era già prima di questa voce, non perché l'utente l'ha cambiato */
        boolean DaPrima() {
            return id.equals(DeduzioneCommissioni.OPZIONE) && DeduzioneCommissioni.MaiScelta();
        }
    }

    // ------------------------------------------------------------------------------------------------ le voci

    private static final List<Scelta> ACCESA_SPENTA = List.of(new Scelta(SI, "Accesa", "", ""), new Scelta(NO, "Spenta", "", ""));

    private static Voce Interruttore(String id, Pagina p, String sezione, String nome, String sotto, Effetto e, boolean norma, String spiega, Esempio esempio, String parole) {
        return new Voce(id, p, sezione, nome, sotto, Comando.INTERRUTTORE, e, norma ? SI : NO, ACCESA_SPENTA, spiega, esempio, null, parole);
    }

    private static Esempio Esempio(String testo, String[]... righe) {
        return new Esempio(testo, List.of(righe));
    }

    private static final String ALTRI_PREMI = "La Circolare 30/E non parla di questi premi.\nA pagina 51, fra i proventi della detenzione, fa l'esempio dello staking.";

    static final String S_SCAMBI = "Scambi e movimenti", S_2022 = "Anni fino al 2022", S_PREZZI = "Prezzi", S_VELOCITA = "Velocità", S_COMMISSIONI = "Deduzione delle commissioni", S_PREMI = "Quando ricevi un premio", S_MODO = "Quando si chiude un rigo",
            S_TRASFERIMENTI = "Un trasferimento fra i tuoi wallet", S_COSTI = "Costi e giacenze", S_LIQUIDITA = "Liquidità e derivati";

    /** Una riga piccola accanto al titolo di una sezione. */
    static String NotaSezione(String sezione) {
        return switch (sezione) {
            case S_PREZZI -> "valgono per i prezzi scaricati da adesso in poi";
            case S_VELOCITA -> "non cambiano nessun numero";
            case S_COMMISSIONI -> "di norma solo fino al 2022";
            default -> "";
        };
    }

    private static final String MEDIA = "\nPoi il programma unisce i righi di ogni gruppo con la media ponderata dei giorni.";
    private static final String FINE_ANNO = "\nI valori di fine anno già calcolati nel W/RW possono cambiare.";

    private static final List<Voce> TUTTE = Crea();

    private static List<Voce> Crea() {
        List<Voce> l = new ArrayList<>();
        Pagina c = Pagina.CALCOLO, r = Pagina.RW;
        l.add(Interruttore(PER_GRUPPO, c, S_SCAMBI, "Costo di carico separato per gruppo wallet", "Quello che compri in un gruppo vale solo per le vendite di quel gruppo", Effetto.PLUSVALENZE, false,
                "Spenta: tutti i wallet sono un portafoglio solo, e una vendita usa l'ultimo acquisto ovunque sia stato fatto.\nAccesa: una vendita usa solo quello che è stato comprato nel suo gruppo, o che ci è arrivato con un trasferimento.",
                Esempio("Compri 1 BTC a 20.000 € nel gruppo A e poi 1 BTC a 30.000 € nel gruppo B.\nVendi quello del gruppo A a 40.000 €.", new String[] {"", "Spenta", "Accesa"}, new String[] {"Costo usato", "30.000 €", "20.000 €"},
                        new String[] {"Plusvalenza", "10.000 €", "20.000 €"}), "lifo plusvalenze per wallet"));
        l.add(Interruttore(SCAMBI, c, S_SCAMBI, "Ogni scambio fra cripto genera plusvalenza", "Anche fra monete con le stesse caratteristiche e funzioni", Effetto.PLUSVALENZE, false,
                "Spenta: uno scambio fra due cripto con le stesse caratteristiche e funzioni non genera plusvalenza, il costo di carico passa alla moneta ricevuta.\nAccesa: ogni scambio genera la sua plusvalenza e la moneta ricevuta riparte dal valore di quel momento.",
                Esempio("1 ETH comprato a 1.000 € e scambiato con BTC quando ne vale 1.500.", new String[] {"", "Spenta", "Accesa"}, new String[] {"Plusvalenza", "0 €", "500 €"}, new String[] {"Costo dei BTC", "1.000 €", "1.500 €"}),
                "scambi cripto-cripto rilevanti permuta stablecoin"));
        l.add(Interruttore(ScambiMultipli.OPZIONE, c, S_SCAMBI, "Costo unico negli scambi con più monete", "Ogni unità che cedi o ricevi ha lo stesso costo", Effetto.PLUSVALENZE, false,
                "Riguarda gli scambi in cui cedi o ricevi più monete insieme, che il programma divide in più righe.\nSpenta: ogni riga porta il costo della sua moneta, e quale costo esce per primo dipende dall'ordine delle righe.\n"
                        + "Accesa: il costo di tutto lo scambio si divide in base alla quantità.\nIl totale non cambia. Cambia in quale vendita si vede, quindi può cambiare l'anno.\nLe fonti parlano solo dello scambio di una moneta con un'altra.",
                Esempio("Cedi insieme BTC che ti sono costati 500 € e ETH che ti sono costati 300 €, e ricevi 10 SOL: 7,5 per i BTC e 2,5 per gli ETH. Poi vendi 2,5 SOL a 500 €.", new String[] {"", "Spenta", "Accesa"},
                        new String[] {"Costo di 2,5 SOL", "300 €", "200 €"}, new String[] {"Plusvalenza", "200 €", "300 €"}, new String[] {"Costo di 7,5 SOL", "500 €", "600 €"}), "scambi multipli piccoli saldi dust pool liquidità lotto"));
        l.add(Interruttore(PosizioniLiquidita.OPZIONE_COME_CRIPTO, c, S_SCAMBI, "NFT delle posizioni di liquidità come cripto", "Negli scambi contano come i token delle pool", Effetto.PLUSVALENZE_E_RW, false,
                "Riguarda Orca, Uniswap V3 e simili, dove la posizione è un NFT.\nSpenta: lo scambio fra una cripto e la posizione è rilevante, come ogni scambio con un NFT.\nAccesa: non è rilevante e il costo di carico passa, come per i token delle pool.\n"
                        + "Con un E-Money token o con euro resta rilevante in tutti e due i casi, altrimenti si potrebbe passare da una cripto a un E-Money token senza nessun evento rilevante.",
                null, "pool uniswap orca nft"));
        l.add(Interruttore(NON_CLASSIFICATI, c, S_SCAMBI, "Lascia fuori i movimenti non classificati", "Depositi e prelievi entrano nel calcolo solo dopo la classificazione", Effetto.PLUSVALENZE, false,
                "Spenta: un deposito da classificare entra a costo zero, un prelievo da classificare conta come una vendita.\nAccesa: restano tutti e due fuori dal calcolo finché non li classifichi.", null, "depositi prelievi classificazione"));
        l.add(Interruttore(COMMISSIONI, c, S_SCAMBI, "Le commissioni non generano plusvalenza", "Pagare una commissione in cripto non conta come una vendita", Effetto.PLUSVALENZE, false,
                "Spenta: pagare una commissione in cripto conta come venderla.\nAccesa: la commissione esce con il suo costo di carico, senza plusvalenza.\nSe scegli anche di dedurle, si toglie quel costo e non il valore.",
                Esempio("Una commissione in ETH comprati a 10 €, che quando la paghi ne valgono 25.", new String[] {"", "Spenta", "Accesa"}, new String[] {"Plusvalenza", "15 €", "0 €"}), "fee gas"));
        String collegate = "Contano le commissioni collegate alla loro operazione. Quelle dei trasferimenti hanno una scelta a parte, qui sotto.\n"
                + "Se hai scelto che le commissioni non generano plusvalenza si toglie il costo della moneta usata per pagarle, altrimenti il suo valore.\nI costi di carico non cambiano.";
        String dove = "\nVendita in euro: la commissione si toglie dalla plusvalenza di quella vendita.\nAcquisto in euro: si toglie quando vendi quello che hai comprato.\n"
                + "Scambio che genera plusvalenza: si toglie dalla plusvalenza dello scambio. Quella di un exchange pagata nella moneta che cedi si toglie quando vendi la moneta ricevuta.\n" + collegate;
        l.add(new Voce(DeduzioneCommissioni.OPZIONE, c, S_COMMISSIONI, "Deduzione delle commissioni", "", Comando.UNA_FRA_TANTE, Effetto.PLUSVALENZE, DeduzioneCommissioni.DI_NORMA, List.of(
                new Scelta(DeduzioneCommissioni.MAI, "Mai", "La plusvalenza è il ricavo meno il costo di carico", "Le commissioni non riducono la plusvalenza delle operazioni.\nPagarne una in cripto resta una vendita di quella cripto."),
                new Scelta(DeduzioneCommissioni.FINO_2022, "Fino al 2022", "Dal 2023 non si deducono, nemmeno quelle pagate prima per comprare",
                        "Le commissioni si deducono nelle operazioni fino al 31/12/2022.\nUna moneta comprata prima e venduta dal 2023 torna al costo senza commissione." + dove),
                new Scelta(DeduzioneCommissioni.PAGATE_FINO_2022, "Fino al 2022, anche se vendi dopo", "Quelle pagate per comprare restano con la moneta",
                        "Si deducono le commissioni pagate fino al 31/12/2022.\nQuella di un acquisto si toglie quando vendi, anche dal 2023.\nLe commissioni pagate dal 2023 non si deducono." + dove),
                new Scelta(DeduzioneCommissioni.SEMPRE, "Sempre", "In tutti gli anni", "Le commissioni si deducono nelle operazioni di tutti gli anni." + dove),
                new Scelta(DeduzioneCommissioni.SCAMBI, "Solo scambi senza plusvalenza", "In tutti gli anni, mai per acquisti e vendite",
                        "Si deducono solo le commissioni degli scambi che non generano plusvalenza, in tutti gli anni.\nLa commissione segue la moneta ricevuta e si toglie quando la vendi.\n"
                                + "Quelle di acquisti, vendite e scambi che generano plusvalenza non si deducono, nemmeno fino al 2022.\n" + collegate)),
                "", null, null, "fee gas deducibili dedurre costi inerenti"));
        l.add(Interruttore(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI, c, S_COMMISSIONI, "Anche le commissioni dei trasferimenti", "Quelle pagate per spostare le monete fra i tuoi wallet", Effetto.PLUSVALENZE, false,
                "Vale per gli anni scelti qui sopra.\nSpenta: quello che paghi per spostare una moneta non riduce nessuna plusvalenza.\nAccesa: la commissione segue le monete spostate e si toglie quando le vendi.\n"
                        + "Se ne sposti solo una parte, vale per quella parte, contando dagli ultimi acquisti come fa il LiFo.",
                Esempio("Compri 1 ETH a 1.000 €, lo sposti su un altro wallet pagando 8 € e lo vendi a 1.500 €.", new String[] {"", "Spenta", "Accesa"}, new String[] {"Costo di carico", "1.000 €", "1.000 €"},
                        new String[] {"Commissione", "0 €", "8 €"}, new String[] {"Plusvalenza", "500 €", "492 €"}), "fee gas prelievo deposito spostamento deducibili"));
        l.add(Interruttore(SCAMBI_2022, c, S_2022, "Ogni scambio fra cripto genera plusvalenza, fino al 2022", "Calcola plusvalenza e nuovo costo di carico", Effetto.PLUSVALENZE, true,
                "Vale per i movimenti fino al 31/12/2022.\nAccesa: ogni scambio genera la sua plusvalenza e la moneta ricevuta riparte dal valore di quel momento.\nSpenta: vale la stessa regola degli anni dopo.\nPuò cambiare anche gli anni dal 2023, che ereditano il costo di carico.",
                null, "scambi crypto-crypto rilevanti 2022"));
        l.add(Interruttore(PREMI_2022, c, S_2022, "Premi a costo di carico zero, fino al 2022", "Earn, cashback, staking e airdrop", Effetto.PLUSVALENZE, false,
                "Vale per i premi ricevuti fino al 31/12/2022.\nSpenta: seguono le scelte della pagina Rewards.\nAccesa: entrano tutti a costo zero e contano quando li vendi, tranne il cashback trattato come euro.", null, "reward earn cashback staking airdrop 2022"));
        l.add(Interruttore(Principale_RT_Soglia.OPZIONE, c, S_2022, "Verifica della soglia dei 51.645,69 euro", "Se non è superata per sette giorni lavorativi di fila, l'anno nel quadro vale zero", Effetto.QUADRO_RT, true,
                "Vale per gli anni fino al 2022, solo nel quadro T/RT.\nAccesa: se la giacenza di tutti i wallet non ha superato 51.645,69 euro per sette giorni lavorativi di fila, nel quadro costi, corrispettivi e plusvalenza dell'anno valgono zero.\nSpenta: il quadro riporta i valori calcolati.",
                null, "51645 giacenza sette giorni"));
        l.add(Interruttore(Principale_RT_Soglia.OPZIONE_CONTO_DERIVATI, c, S_2022, "La soglia conta anche il conto derivati", "Margine e saldo del sotto-wallet Derivati", Effetto.QUADRO_RT, true,
                "Accesa: nella giacenza da confrontare con la soglia ci sono anche margine e saldo del sotto-wallet Derivati.\nSpenta: ci sono solo gli altri wallet.", null, "futures margine"));
        if (ContoDerivati.P1Disponibile) l.add(Interruttore(ContoDerivati.OPZIONE, c, S_SCAMBI, "Il conto derivati è parte del derivato", "Il margine che ci passa conta come una cessione", Effetto.PLUSVALENZE_E_RW, true,
                "Accesa: il margine che passa dallo spot al conto derivati è una cessione, e quando rientra è un reddito da derivati.\nSpenta: il margine resta una cripto-attività.", null, "futures margine"));
        l.add(Interruttore(ServizioPrezziClient.OPZIONE_ABILITATO, c, S_PREZZI, "Prezzi condivisi di giacenzecrypto.it", "Chiesti prima degli exchange, letti dalle pool DEX", Effetto.PREZZI, false,
                "Accesa: il prezzo si chiede prima a giacenzecrypto.it, che lo ricava dalle pool DEX senza usare dati degli exchange.\nSe non ce l'ha, il programma lo cerca come sempre.\nMonete e pool usate sono elencate su giacenzecrypto.it/v1/monete.", null, "on-chain servizio cache"));
        l.add(Interruttore(Prezzi.OPZIONE_DEFI_SOLO_DEFILLAMA_COINGECKO, c, S_PREZZI, "Token DeFi solo da DefiLlama e CoinGecko", "Mai dagli exchange, dove un'altra moneta può avere lo stesso nome", Effetto.PREZZI, false,
                "Spenta: un token con un indirizzo che DefiLlama non quota si cerca anche negli exchange, con il suo nome.\nAccesa: lì non si cerca, quindi un token più vecchio di un anno che DefiLlama non quota resta senza prezzo.\n"
                        + "I token uguali a una moneta degli exchange, come WETH e USDC, si cercano in tutti e due i casi." + FINE_ANNO, null, "coingecko defillama"));
        l.add(Interruttore(PrezziPoolDex.OPZIONE, c, S_PREZZI, "Prezzi anche dalle pool DEX", "Per i token che nessun'altra fonte quota", Effetto.PREZZI, false,
                "Accesa: un token con un indirizzo che nessun'altra fonte quota prende il prezzo dalle pool dei DEX principali della sua rete, se hanno almeno 10.000 euro di liquidità.\nUn token oggi senza prezzo può ricevere un valore." + FINE_ANNO
                        + "\n«Riscarica tutti i prezzi dalle fonti», nella finestra dei prezzi, legge le pool anche con l'opzione spenta.", null, "uniswap liquidità"));
        l.add(Interruttore(Calcoli_PlusvalenzeNew.OPZIONE_INCREMENTALE, c, S_VELOCITA, "Ricalcola solo da dove è cambiato", "Parte dal movimento modificato più vecchio", Effetto.NESSUNO, true,
                "Accesa: dopo una modifica il programma rifà i calcoli dal movimento cambiato più vecchio in poi.\nSpenta: li rifà sempre dall'inizio.\nI risultati sono gli stessi: spegnerla serve a controllare un numero che sembra sbagliato.", null, "ricalcolo incrementale"));
        l.add(Interruttore(MANUALE, c, S_VELOCITA, "Ricalcola solo quando lo chiedi", "Con un pulsante, per gli archivi con decine di migliaia di movimenti", Effetto.NESSUNO, false,
                "Spenta: dopo ogni modifica le plusvalenze si ricalcolano da sole.\nAccesa: restano quelle di prima finché non premi «Ricalcola Plusvalenze» in Transazioni, o non salvi.", null, "plusvalenze manuali automaticamente"));

        List<Scelta> due = List.of(new Scelta(SUBITO, "Conta subito", "", ""), new Scelta(ZERO, "A costo zero", "", "")),
                tre = List.of(due.get(0), due.get(1), new Scelta(EURO, "Come euro", "", ""));
        String spiega = "Conta subito: il valore del premio è plusvalenza quando arriva, e diventa il suo costo di carico.\nA costo zero: non conta quando arriva, conta tutto quando lo vendi.";
        l.add(new Voce(CASHBACK, Pagina.PREMI, S_PREMI, "Cashback", "", Comando.PREMIO, Effetto.PLUSVALENZE, SUBITO, tre,
                spiega + "\nCome euro: non conta quando arriva e il suo costo di carico è il valore di quel giorno.", null, null, "carta rimborso fiat"));
        for (String[] x : new String[][] {{"PDD_Staking", "Staking", ""}, {"PDD_Airdrop", "Airdrop", ""}, {"PDD_Earn", "Earn", ""}, {"PDD_Interessi", "Interessi", "anche quelli degli aToken di AAVE"},
                {"PDD_Reward", "Altri premi", "le reward che non dicono di che tipo sono"}})
            l.add(new Voce(x[0], Pagina.PREMI, S_PREMI, x[1], x[2], Comando.PREMIO, Effetto.PLUSVALENZE, SUBITO, due, spiega, null, null, "reward reddito di capitale"));

        l.add(new Voce(MODO_RW, r, S_MODO, "Quando si chiude un rigo", "", Comando.UNA_FRA_TANTE, Effetto.RW, "C", List.of(
                new Scelta("A", "A. Solo inizio e fine anno", "Un rigo per gruppo wallet, con la giacenza dei due giorni",
                        "Il valore iniziale è la giacenza del 1° gennaio, quello finale la giacenza del 31 dicembre.\nVendite e scambi in mezzo non contano."),
                new Scelta("B", "B. Quando torni in euro", "Vendite e spese chiudono il rigo, gli scambi no", "Il rigo si chiude quando le cripto diventano euro o le spendi.\nUno scambio fra cripto non lo chiude, nemmeno con un E-Money token o un NFT." + MEDIA),
                new Scelta("C", "C. A ogni operazione fiscalmente rilevante", "Anche gli scambi con un E-Money token o un NFT",
                        "Il rigo si chiude quando un'operazione è fiscalmente rilevante, per esempio una vendita o uno scambio con un E-Money token." + MEDIA),
                new Scelta("D", "D. A ogni operazione", "Ogni scambio chiude un rigo e ne apre un altro", "Ogni scambio chiude il rigo di quello che esce e ne apre uno per quello che entra." + MEDIA)),
                "", null, null, "rilevanza modalità di calcolo media ponderata cashout"));
        l.add(new Voce(TRASFERIMENTI, r, S_TRASFERIMENTI, "Un trasferimento fra i tuoi wallet", "", Comando.UNA_FRA_TANTE, Effetto.RW, NON_CONTA, List.of(
                new Scelta(CHIUDE, "Chiude il rigo e ne apre uno nel wallet di arrivo", "Con il valore del giorno del trasferimento",
                        "Nel gruppo di partenza il rigo finisce il giorno del trasferimento, in quello di arrivo ne comincia uno nuovo.\nIl valore è quello di quel giorno."),
                new Scelta(NON_CONTA, "Non conta", "Valori e giorni vanno al wallet che ha le cripto alla fine",
                        "Le cripto passano al gruppo di arrivo con tutta la loro storia.\nValore iniziale, finale e giorni sono nel gruppo che le ha a fine anno, o quando il rigo si chiude."),
                new Scelta(ORIGINE, "Il valore iniziale resta nel wallet di partenza", "In quello di arrivo vanno valore finale e giorni",
                        "Il gruppo di partenza tiene il valore iniziale.\nAl gruppo di arrivo vanno il valore finale e i giorni di detenzione.")),
                "", null, null, "giroconto trasferimenti di proprietà"));
        l.add(Interruttore(LIFO_COMPLESSIVO, r, S_COSTI, "LiFo su tutti i wallet insieme", "Il BTC venduto in un gruppo può essere quello comprato in un altro", Effetto.RW, false,
                "Spenta: una vendita chiude il rigo dell'ultimo acquisto fatto nello stesso gruppo.\nAccesa: chiude quello dell'ultimo acquisto fatto in qualunque gruppo, e valori e giorni di un gruppo possono venire da un altro.", null, "totalità dei wallet"));
        l.add(Interruttore(LIFO_SUB, r, S_COSTI, "LiFo anche sui movimenti che compongono uno scambio", "Un dettaglio in più, con esempi nella guida", Effetto.RW, false,
                "Spenta: il LiFo si applica ai movimenti dell'archivio, e chi riceve prende le origini nell'ordine in cui escono.\nAccesa: ogni scambio si divide nelle parti da cui nasce, e il LiFo si applica anche a loro.\nCambiano valori e giorni dei righi, la guida ha un esempio con tutti i passaggi.",
                null, "sub-movimenti submovimenti"));
        l.add(Interruttore(PREMI_A_ZERO_RW, r, S_COSTI, "I premi non aumentano il valore iniziale", "Entrano a zero quando li ricevi", Effetto.RW, false,
                "Spenta: un premio che in Rewards conta subito entra nel quadro con il suo valore, uno a costo zero entra a zero.\nAccesa: entrano tutti a zero.", null, "earn airdrop staking"));
        l.add(Interruttore(BOLLO_PAGATO, r, S_COSTI, "Se il bollo lo paga l'exchange, solo inizio e fine anno", "Per i gruppi segnati così in Gruppi wallet", Effetto.RW, true,
                "Accesa: per i gruppi che hanno il bollo pagato dall'intermediario il rigo ha la giacenza di inizio e di fine anno, come nel modo A.\nSpenta: anche per loro valgono i righi calcolati.\nIn tutti e due i casi il loro bollo non entra nel totale.",
                null, "intermediario giacenza inizio fine anno"));
        l.add(Interruttore(FIAT, r, S_LIQUIDITA, "Metti nel quadro anche euro e valute", "La liquidità presso intermediari esteri, codice 14", Effetto.RW, false,
                "Accesa: il quadro ha un rigo in più per ogni gruppo con euro o dollari presso un intermediario estero.\nI dati dell'intermediario si scrivono nei periodi di detenzione, in Gruppi wallet.\nQui sotto compaiono le altre scelte sulla liquidità.", null, "fiat liquidità dollari"));
        l.add(new Voce(REGIME_FIAT, r, S_LIQUIDITA, "Imposta sulla liquidità", "", Comando.UNA_FRA_TANTE, Effetto.RW, IVAFE, List.of(
                new Scelta(IVAFE, "IVAFE ordinaria dello 0,20%", "Come gli altri prodotti finanziari esteri diversi dai conti correnti", "Sulla liquidità si calcola l'IVAFE dello 0,20%, rapportata ai giorni.\nUn conto corrente estero ha la sua misura fissa e non dipende da questa scelta."),
                new Scelta(MONITORAGGIO, "Solo monitoraggio", "Colonna 16 barrata, senza IVAFE", "Il rigo ha la colonna 16 barrata e nessuna imposta.\nLe due scelte sui depositi e sui prelievi grandi non servono.")), "", null, null, "ivafe codice 14"));
        l.add(Interruttore(Calcoli_RW_Fiat.OPZIONE_VALORE_FINALE_MAX_MEDIA, r, S_LIQUIDITA, "Valore finale: il più alto fra saldo e giacenza media", "Per la liquidità che non è su un conto corrente", Effetto.RW, false,
                "Spenta: il valore finale è il saldo dell'ultimo giorno.\nAccesa: è il più alto fra quel saldo e la giacenza media del periodo, e l'IVAFE si calcola su quello.\nI conti correnti hanno sempre la giacenza media.", null, "giacenza media"));
        l.add(new Voce(Calcoli_RW_Fiat.OPZIONE_SPEZZA_SU_APPORTI, r, S_LIQUIDITA, "Un deposito grande apre un rigo nuovo", "Circolare 12/E del 2016, paragrafo 14.1", Comando.INTERRUTTORE, Effetto.RW, NO, ACCESA_SPENTA,
                "Accesa: un deposito in euro o valuta sopra la soglia chiude il rigo il giorno prima e ne apre uno nuovo.\nContano solo i depositi: gli euro di una vendita non lo aprono.", null, Calcoli_RW_Fiat.OPZIONE_SOGLIA_APPORTI, "apporto soglia fiat"));
        l.add(new Voce(Calcoli_RW_Fiat.OPZIONE_SPEZZA_SU_PRELIEVI, r, S_LIQUIDITA, "Un prelievo grande apre un rigo nuovo", "La circolare non lo chiede, alza la base dell'IVAFE", Comando.INTERRUTTORE, Effetto.RW, NO, ACCESA_SPENTA,
                "Accesa: un prelievo di euro o valuta sopra la soglia chiude il rigo il giorno prima e ne apre uno nuovo.\nLa circolare parla solo dei depositi, e con il rigo diviso la base dell'IVAFE è più alta.", null, Calcoli_RW_Fiat.OPZIONE_SOGLIA_PRELIEVI, "soglia fiat"));
        l.add(Interruttore(Calcoli_RW_Derivati.OPZIONE_PERIODO_UNICO, r, S_LIQUIDITA, "Conto derivati in un periodo solo", "Dal primo ingresso all'ultimo giorno con un saldo, codice 9", Effetto.RW, false,
                "Spenta: c'è un periodo per ogni tratto in cui il conto derivati ha un saldo.\nAccesa: ce n'è uno solo, e contano anche i giorni in cui il conto resta vuoto.", null, "futures margine codice 9"));
        return List.copyOf(l);
    }

    static List<Voce> Voci(Pagina p) {
        return TUTTE.stream().filter(v -> v.pagina == p).toList();
    }

    static Voce Voce(String id) {
        return TUTTE.stream().filter(v -> v.id.equals(id)).findFirst().orElseThrow(() -> new IllegalArgumentException("Opzione sconosciuta: " + id));
    }

    // ------------------------------------------------------------------------------------------------ che cosa è scelto

    private static boolean Accesa(String opzione, String norma) {
        return SI.equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi(opzione, norma));
    }

    /** Il valore salvato di una voce, quello che usano i calcoli. */
    static String Valore(String id) {
        switch (id) {
            case NON_CLASSIFICATI -> {
                return NO.equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi("PL_CosiderareMovimentiNC", SI)) ? SI : NO;
            }
            case MODO_RW -> {
                return DatabaseH2.Pers_Opzioni_Leggi(MODO_RW, "C").toUpperCase();
            }
            case TRASFERIMENTI -> {
                return Trasferimenti(DatabaseH2.Pers_Opzioni_Leggi("RW_ChiudiRWsuTrasferimento"), DatabaseH2.Pers_Opzioni_Leggi("RW_InizioSuWOriginale"));
            }
            case DeduzioneCommissioni.OPZIONE -> {
                return DeduzioneCommissioni.Scelta();
            }
            case REGIME_FIAT -> {
                return Accesa(Calcoli_RW_Fiat.OPZIONE_LIQUIDITA_SOLO_MONITORAGGIO, Calcoli_RW_Fiat.LIQUIDITA_SOLO_MONITORAGGIO_DEFAULT) ? MONITORAGGIO : IVAFE;
            }
            default -> {
            }
        }
        Voce v = Voce(id);
        if (v.comando == Comando.PREMIO) return id.equals(CASHBACK) && Accesa("CashBackComeFIAT", NO) ? EURO : Accesa(id, SI) ? SUBITO : ZERO;
        return Accesa(id, v.norma) ? SI : NO;
    }

    /** I due sì e no del database: il motore guarda prima se il trasferimento chiude il rigo. */
    static String Trasferimenti(String chiudi, String inizioSuOrigine) {
        return SI.equalsIgnoreCase(chiudi) ? CHIUDE : SI.equalsIgnoreCase(inizioSuOrigine) ? ORIGINE : NON_CONTA;
    }

    /** L'anno da cui il cashback vale come euro: senza una scelta tutti, come nel motore. */
    static int AnnoCashback() {
        String a = DatabaseH2.Pers_Opzioni_Leggi("CashBackComeFIATAnno");
        return a != null && a.trim().matches("\\d{4}") ? Integer.parseInt(a.trim()) : 2010;
    }

    /** Le opzioni del database che realizzano una scelta, per provarla senza scriverla. Solo per le voci con {@link Effetto#SiProva}. */
    static Map<String, String> Database(String id, String valore) {
        if (id.equals(NON_CLASSIFICATI)) return Map.of("PL_CosiderareMovimentiNC", valore.equals(SI) ? NO : SI);
        if (id.equals(CASHBACK) && valore.equals(EURO)) return Map.of("CashBackComeFIAT", SI, "CashBackComeFIATAnno", "" + AnnoCashback());
        if (id.equals(CASHBACK)) return Map.of("CashBackComeFIAT", NO, CASHBACK, valore.equals(SUBITO) ? SI : NO);
        if (Voce(id).comando == Comando.PREMIO) return Map.of(id, valore.equals(SUBITO) ? SI : NO);
        return Map.of(id, valore);
    }

    /** Con il modo A trasferimenti e costi non entrano nel calcolo, senza la soglia non serve sapere che cosa ci va dentro. */
    static boolean Attiva(Voce v) {
        if (v.id.equals(Principale_RT_Soglia.OPZIONE_CONTO_DERIVATI)) return Valore(Principale_RT_Soglia.OPZIONE).equals(SI);
        if (v.id.equals(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI)) return DeduzioneCommissioni.Attiva();
        if (v.id.equals(TRASFERIMENTI) || v.sezione.equals(S_COSTI)) return !Valore(MODO_RW).equals("A");
        if (v.soglia != null) return Valore(REGIME_FIAT).equals(IVAFE);
        return true;
    }

    /** Le scelte sulla liquidità ci sono solo se la liquidità è nel quadro. */
    static boolean Visibile(Voce v) {
        return !DellaLiquidita(v) || Valore(FIAT).equals(SI);
    }

    private static boolean DellaLiquidita(Voce v) {
        return v.id.equals(REGIME_FIAT) || v.soglia != null || v.id.equals(Calcoli_RW_Fiat.OPZIONE_VALORE_FINALE_MAX_MEDIA);
    }

    /** @return vero se nel {@code .form} non c'è una sua casella: la leggono tutti dal database */
    static boolean SenzaCasella(String id) {
        return id.equals(DeduzioneCommissioni.OPZIONE) || id.equals(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI) || id.equals(ScambiMultipli.OPZIONE);
    }

    /** Una voce che dipende da quella sopra sta un po' più a destra. */
    static boolean Rientrata(Voce v) {
        return DellaLiquidita(v) || v.id.equals(Principale_RT_Soglia.OPZIONE_CONTO_DERIVATI) || v.id.equals(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI);
    }

    /** {@code Accesa, cambiata da te} e simili. */
    static String Stato(Voce v, String valore) {
        String di = v.comando == Comando.INTERRUTTORE ? valore.equals(SI) ? "Accesa" : "Spenta" : v.comando == Comando.PREMIO ? v.Scelta(valore).nome : "Scelta";
        return di + (valore.equals(v.norma) ? ", come di norma" : v.DaPrima() ? ", mai cambiata" : ", cambiata da te");
    }

    // ------------------------------------------------------------------------------------------------ ricerca e filtro

    /** @param cerca le parole da trovare, tutte, senza badare a maiuscole e accenti */
    static List<Voce> Filtra(List<Voce> voci, boolean soloCambiate, String cerca) {
        String[] parole = Principale_Menu.Normalizza(cerca).split(" ");
        List<Voce> l = new ArrayList<>();
        for (Voce v : voci) {
            if (!Visibile(v) || soloCambiate && !v.Cambiata()) continue;
            StringBuilder dove = new StringBuilder(" ").append(Principale_Menu.Normalizza(v.nome + " " + v.sotto + " " + v.sezione + " " + v.parole + " " + v.spiega));
            for (Scelta s : v.scelte) if (v.comando != Comando.INTERRUTTORE) dove.append(' ').append(Principale_Menu.Normalizza(s.nome + " " + s.sotto));
            boolean trovata = true;
            for (String p : parole) trovata &= dove.toString().contains(" " + p);
            if (trovata) l.add(v);
        }
        return l;
    }

    static long Cambiate(List<Voce> voci) {
        return voci.stream().filter(v -> Visibile(v) && v.Cambiata()).count();
    }

    // ------------------------------------------------------------------------------------------------ i premi dell'archivio

    record Premi(int quanti, BigDecimal valore, String[] ultimo) { }

    /** Quanti premi di ogni tipo ci sono, con la stessa regola del motore ({@code Funzioni.RewardRilevante}). Solo quelli ricevuti. */
    static Map<String, Premi> Premi(Collection<String[]> movimenti) {
        Map<String, Premi> m = new LinkedHashMap<>();
        for (String[] v : movimenti) {
            if (v == null || v.length <= 18 || v[11] == null || v[11].isBlank()) continue;
            String[] id = v[0].split("_");
            if (!(id.length > 4 && id[4].equals("RW")) && !v[18].split("-")[0].trim().equals("DAI")) continue;
            String o = Funzioni.OpzioneReward(v[5]);
            if (o == null) continue;
            Premi p = m.getOrDefault(o, new Premi(0, BigDecimal.ZERO, null));
            boolean dopo = p.ultimo == null || v[1].compareTo(p.ultimo[1]) >= 0;
            m.put(o, new Premi(p.quanti + 1, p.valore.add(Numero(v[15])), dopo ? v : p.ultimo));
        }
        return m;
    }

    static BigDecimal Numero(String s) {
        return s != null && Funzioni.isNumeric(s, false) ? new BigDecimal(s) : BigDecimal.ZERO;
    }

    static String TestoPremi(Premi p, String sotto) {
        String t = p == null || p.quanti == 0 ? "Nessuno nei tuoi movimenti" : Movimenti(p.quanti) + ", " + SezioniUI.ConSimbolo(p.valore) + " in tutto";
        return sotto.isEmpty() ? t : t + ", " + sotto;
    }

    /** Il nome di una scelta per il titolo di una colonna stretta, dove due nomi che cominciano uguale si leggerebbero uguali. */
    static String NomeBreve(Voce v, String valore) {
        if (!v.id.equals(DeduzioneCommissioni.OPZIONE)) return v.Scelta(valore).nome;
        return valore.equals(DeduzioneCommissioni.PAGATE_FINO_2022) ? "Anche dopo" : valore.equals(DeduzioneCommissioni.SCAMBI) ? "Solo scambi" : v.Scelta(valore).nome;
    }

    // ------------------------------------------------------------------------------------------------ che cosa dicono le fonti

    /**
     * Che cosa dicono di una scelta le fonti in {@code Normativa/} (chiesto dall'utente il 29/12/2026).
     *
     * <p><b>{@code contraria} solo quando è certo</b> (decisione dell'utente): la fonte dice il contrario, con una pagina da leggere. Allora c'è il riquadro. Se le fonti non
     * ne parlano, o parlano di un caso vicino, basta una riga: con troppi riquadri nessuno li leggerebbe più. La scelta di norma non è mai contraria.</p>
     *
     * @param testo una frase per riga, dice solo che cosa c'è scritto, mai che cosa fare
     */
    record Fonte(boolean contraria, String testo) { }

    /** Il titolo del riquadro. Sta su una riga sola anche con i caratteri grandi: deve restare corto. */
    static final String NON_CONFORME = "Non conforme alla Circolare 30/E";

    private static final Map<String, Fonte> FONTI = Map.ofEntries(
            Contraria(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.SEMPRE, "Nella circolare del 2023, a pagina 50, l'Agenzia delle Entrate dice che per le operazioni dal 2023 i costi inerenti l'acquisto e la cessione non si considerano.\n"
                    + "Gli anni fino al 2022 hanno gli stessi numeri della scelta «Fino al 2022»."),
            Contraria(SCAMBI, SI, "Nella circolare del 2023, a pagina 47, l'Agenzia delle Entrate dice che dal 2023 lo scambio di una cripto-valuta con un'altra non è un realizzo."),
            Contraria(SCAMBI_2022, NO, "Nella circolare del 2023, a pagina 33, l'Agenzia delle Entrate tratta la conversione di una cripto-valuta con un'altra come quella in euro: fino al 2022 conta per la tassazione, se è superata la soglia dei 51.645,69 euro."),
            Contraria(Principale_RT_Soglia.OPZIONE, NO, "Nella circolare del 2023, alle pagine 32 e 33, l'Agenzia delle Entrate dice che sotto la soglia le cessioni a pronti di norma non danno redditi imponibili, e le minusvalenze non si deducono."),
            Contraria("PDD_Staking", ZERO, "Nella circolare del 2023, a pagina 51, l'Agenzia delle Entrate dice che dal 2023 lo staking si tassa per intero, nell'anno in cui si riceve."),
            Riga(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.SCAMBI, "La Circolare 30/E non parla delle commissioni di questi scambi.\nA pagina 50 dice che per le operazioni dal 2023 i costi inerenti l'acquisto e la cessione non si considerano."),
            Riga(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.PAGATE_FINO_2022, "Nessuna fonte parla di chi compra fino al 2022 e vende dopo."),
            Riga(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI, "", "Nessuna fonte parla di queste commissioni.\nPer i titoli la Circolare 165/E del 1998 lascia fuori gli oneri non strettamente inerenti, come quelli di custodia."),
            Riga(COMMISSIONI, "", "Nessuna fonte dice se pagare una commissione in cripto è una vendita."),
            Riga(PER_GRUPPO, "", "La Circolare 30/E, a pagina 54, chiede il LIFO fra le cripto con lo stesso nome.\nNon dice se tenere separati i wallet."),
            Riga(PosizioniLiquidita.OPZIONE_COME_CRIPTO, "", "La Circolare 30/E, a pagina 47, dice che lo scambio fra una cripto e un NFT è rilevante.\nDegli NFT delle posizioni di liquidità non parla."),
            Riga(CASHBACK, "", ALTRI_PREMI), Riga("PDD_Airdrop", "", ALTRI_PREMI), Riga("PDD_Earn", "", ALTRI_PREMI), Riga("PDD_Interessi", "", ALTRI_PREMI), Riga("PDD_Reward", "", ALTRI_PREMI));

    private static Map.Entry<String, Fonte> Contraria(String id, String valore, String testo) {
        return Map.entry(id + "=" + valore, new Fonte(true, testo));
    }

    /** @param valore vuoto se vale con qualunque scelta */
    private static Map.Entry<String, Fonte> Riga(String id, String valore, String testo) {
        return Map.entry(id + "=" + valore, new Fonte(false, testo));
    }

    /**
     * Quello che c'è da dire guardando una voce con un valore, {@code null} se niente. Di un interruttore o di un premio non si può guardare l'altra scelta prima di farla: se
     * quella è contraria lo dice una riga.
     */
    static Fonte Fonte(Voce v, String valore) {
        Fonte f = FONTI.getOrDefault(v.id + "=" + valore, FONTI.get(v.id + "="));
        if (f != null || v.comando == Comando.UNA_FRA_TANTE) return f;
        for (Scelta s : v.scelte) {
            Fonte altra = FONTI.get(v.id + "=" + s.valore);
            if (altra != null && altra.contraria) return new Fonte(false, s.nome + " non è conforme alla Circolare 30/E.\n" + altra.testo);
        }
        return null;
    }

    /** I premi di staking ricevuti fino al 2022, che la Circolare 30/E mette in un altro quadro. */
    static Premi StakingFinoAl2022(Collection<String[]> movimenti) {
        return Premi(movimenti.stream().filter(v -> v != null && v[1] != null && v[1].compareTo("2023") < 0).toList()).getOrDefault("PDD_Staking", new Premi(0, BigDecimal.ZERO, null));
    }

    /** Quante commissioni entrano nella deduzione, e quante no. */
    static String CommissioniDedotte(DeduzioneCommissioni.Quadro q) {
        //quelle dei trasferimenti, se sono fuori, si dicono a parte: basta accendere l'opzione
        boolean spostate = q.trasferimenti() > 0 && !DeduzioneCommissioni.ConTrasferimenti();
        int n = q.usate().size(), escluse = q.operazioni().size() - n, fuori = q.fuori() - (spostate ? q.trasferimenti() : 0);
        if (n + escluse + q.fuori() == 0) return "Nei tuoi movimenti non ci sono commissioni di quegli anni.";
        String t = n == 0 ? "Nei tuoi movimenti nessuna commissione è " + (q.scelta().equals(DeduzioneCommissioni.SCAMBI) ? "di uno scambio senza plusvalenza." : "collegata a un acquisto, una vendita o uno scambio.")
                : n == 1 ? "Nei tuoi movimenti se ne deduce 1." : "Nei tuoi movimenti se ne deducono " + Principale_SituazioneImport.Numero(n) + ".";
        if (spostate) t += "\n" + (q.trasferimenti() == 1 ? "1 è di un trasferimento: la scelta è qui sotto." : Principale_SituazioneImport.Numero(q.trasferimenti()) + " sono di trasferimenti: la scelta è qui sotto.");
        if (escluse > 0) t += "\n" + (escluse == 1 ? "1 non si deduce: è di un acquisto, una vendita o uno scambio con plusvalenza."
                : Principale_SituazioneImport.Numero(escluse) + " non si deducono: sono di acquisti, vendite o scambi con plusvalenza.");
        if (fuori == 0) return t;
        return t + "\n" + (fuori == 1 ? "1 resta fuori: è di un prelievo, o non è collegata a niente." : Principale_SituazioneImport.Numero(fuori)
                + " restano fuori: sono di prelievi, o non sono collegate a niente.") + "\nSi collegano da Pulizie, o in Transazioni con il tasto destro.";
    }

    /** Quante sono le commissioni dei trasferimenti negli anni scelti, e quanto valgono. */
    static String CommissioniDeiTrasferimenti(String scelta) {
        DeduzioneCommissioni.Quadro q = DeduzioneCommissioni.Calcola(Principale.MappaCryptoWallet.values(), scelta, true);
        if (q.trasferimenti() == 0) return "Nei tuoi movimenti non ci sono commissioni di trasferimenti di quegli anni.";
        BigDecimal euro = q.parti().stream().filter(p -> DeduzioneCommissioni.Trasferimento(Principale.MappaCryptoWallet.get(p.operazione()))).map(DeduzioneCommissioni.Parte::euro).reduce(BigDecimal.ZERO, BigDecimal::add);
        return "Nei tuoi movimenti " + (q.trasferimenti() == 1 ? "ce n'è 1, che vale " : "ce ne sono " + Principale_SituazioneImport.Numero(q.trasferimenti()) + ", che valgono ") + SezioniUI.ConSimbolo(euro.setScale(2, RoundingMode.HALF_UP)) + ".";
    }

    static String Movimenti(int n) {
        return n == 1 ? "1 movimento" : Principale_SituazioneImport.Numero(n) + " movimenti";
    }

    // ------------------------------------------------------------------------------------------------ l'effetto sugli anni

    /** La plusvalenza cripto di ogni anno, dal più recente, sommata come nei riquadri di <i>Transazioni</i>. */
    static TreeMap<String, BigDecimal> PerAnno(Collection<String[]> movimenti) {
        TreeMap<String, BigDecimal> r = new TreeMap<>(Comparator.reverseOrder());
        movimenti.stream().filter(v -> v != null && v[1] != null && v[1].length() >= 4).collect(Collectors.groupingBy(v -> v[1].substring(0, 4)))
                .forEach((a, l) -> r.put(a, Principale_PlusvalenzeAliquote.Totali(l).plusvalenza.setScale(2, RoundingMode.HALF_UP)));
        return r;
    }

    /** Gli anni in cui almeno un risultato è diverso dal primo. */
    static List<String> AnniCambiati(List<? extends Map<String, BigDecimal>> risultati) {
        List<String> l = new ArrayList<>();
        for (String a : risultati.get(0).keySet()) {
            BigDecimal prima = risultati.get(0).get(a);
            if (risultati.stream().anyMatch(r -> r.getOrDefault(a, BigDecimal.ZERO).compareTo(prima) != 0)) l.add(a);
        }
        return l;
    }

    /** {@code Non cambiano 2022, 2023 e 2024.}, o vuoto se cambiano tutti. */
    static String AnniUguali(List<? extends Map<String, BigDecimal>> risultati) {
        List<String> cambiati = AnniCambiati(risultati), l = risultati.get(0).keySet().stream().filter(a -> !cambiati.contains(a)).sorted().toList();
        if (l.isEmpty()) return "";
        if (cambiati.isEmpty()) return "Non cambia nessun anno.";
        //molti anni di fila si dicono con il primo e l'ultimo
        int primo = Integer.parseInt(l.get(0)), ultimo = Integer.parseInt(l.get(l.size() - 1));
        if (l.size() == 1) return "Il " + l.get(0) + " non cambia.";
        if (l.size() > 3 && ultimo - primo == l.size() - 1) return "Dal " + primo + " al " + ultimo + " non cambia niente.";
        return "Non cambiano " + String.join(", ", l.subList(0, l.size() - 1)) + " e " + l.get(l.size() - 1) + ".";
    }

    /** Che cosa è successo dopo una scelta, per la striscia in alto. */
    static String Successo(Voce v, Map<String, BigDecimal> prima, Map<String, BigDecimal> dopo, boolean manuale) {
        if (v.effetto == Effetto.PREZZI) return "Vale per i prezzi scaricati da adesso in poi.";
        if (v.effetto == Effetto.NESSUNO) return "I numeri non cambiano.";
        if (v.effetto == Effetto.QUADRO_RT) return "Si vede nel quadro T/RT al prossimo calcolo.";
        if (v.effetto == Effetto.RW) return "Si vede in Valori e bollo al prossimo calcolo dell'anno.";
        if (manuale) return "Le plusvalenze cambiano quando premi «Ricalcola Plusvalenze» in Transazioni.";
        return Differenza(prima, dopo) + (v.effetto == Effetto.PLUSVALENZE_E_RW ? "\nIl W/RW cambia al prossimo calcolo dell'anno." : "");
    }

    /** {@code Plusvalenza 2026: prima 12.850,45 €, adesso 13.142,42 €. Cambia anche il 2025.} */
    static String Differenza(Map<String, BigDecimal> prima, Map<String, BigDecimal> dopo) {
        List<String> l = AnniCambiati(List.of(prima, dopo));
        if (l.isEmpty()) return "Con i tuoi movimenti non cambia nessun anno.";
        String a = l.get(0);
        return "Plusvalenza " + a + ": prima " + SezioniUI.ConSimbolo(prima.get(a)) + ", adesso " + SezioniUI.ConSimbolo(dopo.getOrDefault(a, BigDecimal.ZERO)) + "."
                + (l.size() == 1 ? "" : l.size() == 2 ? " Cambia anche il " + l.get(1) + "." : " Cambiano anche altri " + (l.size() - 1) + " anni.");
    }

    // ------------------------------------------------------------------------------------------------ le dichiarazioni presentate

    /** Il testo non dice niente: la voce non è scritta nel manifest, o c'è solo quando ha un effetto. */
    static final String NON_SCRITTA = "la scelta non è scritta in archivio";

    /**
     * Con quale scelta è stata preparata una dichiarazione, secondo il suo manifest.
     *
     * @return {@code null} se la voce non riguarda quel quadro
     */
    static String Archiviata(String id, Dichiarazione d) {
        boolean rt = d.Fam == Famiglia.RT, rw = d.Fam == Famiglia.RW;
        if (!rt && !rw) return null;
        Map<String, String> o = d.Opzioni;
        return switch (id) {
            case PER_GRUPPO -> rt ? SiONo(o.get("LiFo"), "per gruppo wallet", "sulla totalità dei wallet") : null;
            //fino al 2022 quella voce dice anche l'altra scelta, e nelle versioni prima della 1.0.68 diceva la regola sbagliata
            case SCAMBI -> !rt ? null : d.Anno.trim().compareTo("2023") < 0 ? NON_SCRITTA : SiONo(o.get(Principale_RT_Opzioni.SCAMBI), Principale_RT_Opzioni.RILEVANTI, Principale_RT_Opzioni.NON_RILEVANTI);
            case SCAMBI_2022 -> rt ? SiONo(o.get(Principale_RT_Opzioni.SCAMBI_2022), Principale_RT_Opzioni.RILEVANTI, Principale_RT_Opzioni.NON_RILEVANTI) : null;
            case PREMI_2022 -> !rt ? null : o.containsKey(Principale_RT_Opzioni.REWARD_2022) ? "accesa" : NON_SCRITTA;
            case NON_CLASSIFICATI -> !rt ? null : o.containsKey(Principale_RT_Opzioni.NON_CLASSIFICATI) ? "accesa" : NON_SCRITTA;
            case COMMISSIONI -> !rt ? null : o.containsKey(Principale_RT_Opzioni.COMMISSIONI) ? "accesa" : NON_SCRITTA;
            case ScambiMultipli.OPZIONE -> !rt ? null : o.containsKey(Principale_RT_Opzioni.SCAMBI_MULTIPLI) ? "accesa" : NON_SCRITTA;
            case PosizioniLiquidita.OPZIONE_COME_CRIPTO -> o.containsKey(PosizioniLiquidita.NOME_OPZIONE) ? "accesa" : NON_SCRITTA;
            case DeduzioneCommissioni.OPZIONE -> rt ? o.getOrDefault(DeduzioneCommissioni.NOME_OPZIONE, NON_SCRITTA).replace(DeduzioneCommissioni.COMPRESI_TRASFERIMENTI, "") : null;
            case DeduzioneCommissioni.OPZIONE_TRASFERIMENTI -> rt && o.containsKey(DeduzioneCommissioni.NOME_OPZIONE)
                    ? o.get(DeduzioneCommissioni.NOME_OPZIONE).endsWith(DeduzioneCommissioni.COMPRESI_TRASFERIMENTI) ? "accesa" : "spenta" : rt ? NON_SCRITTA : null;
            case Prezzi.OPZIONE_DEFI_SOLO_DEFILLAMA_COINGECKO -> SiONo(o.get("Token DeFi prezzati solo da DefiLlama e CoinGecko"), "Sì", "No");
            case PrezziPoolDex.OPZIONE -> o.containsKey(Principale.NOME_OPZIONE_POOL_DEX) ? "accesa" : NON_SCRITTA;
            case CASHBACK -> {
                String c = o.getOrDefault(Dichiarazioni.OPZIONE_CASHBACK_FIAT, "");
                if (c.startsWith("dal ")) yield "come euro " + (c.equals("dal 2010") ? "da sempre" : c) + Dubbio(d, Dichiarazioni.OPZIONE_CASHBACK_FIAT);
                yield Premio(o, "Cashback");
            }
            case "PDD_Staking" -> Premio(o, "Staking");
            case "PDD_Airdrop" -> Premio(o, "Airdrop");
            case "PDD_Earn" -> Premio(o, "Earn");
            case "PDD_Reward" -> Premio(o, "Altre reward");
            case "PDD_Interessi" -> "No".equals(o.get("Interessi fiscalmente rilevanti")) ? "a costo zero" : NON_SCRITTA;
            case MODO_RW -> rw ? Modo(o.get(Dichiarazioni.OPZIONE_METODO_RW)) : null;
            case TRASFERIMENTI -> !rw ? null : Trasferimenti(o.get(Dichiarazioni.OPZIONE_TRASFERIMENTI)) + Dubbio(d, Dichiarazioni.OPZIONE_TRASFERIMENTI);
            case LIFO_COMPLESSIVO -> rw ? SiONo(o.get("LiFo"), "sulla totalità dei wallet", "per gruppo wallet") : null;
            case LIFO_SUB -> rw ? SiONo(o.get("LiFo sui sub-movimenti"), "Sì", "No") : null;
            case PREMI_A_ZERO_RW -> rw ? SiONo(o.get("Reward nel valore iniziale solo se rilevanti"), "Sì", "No") : null;
            case BOLLO_PAGATO -> rw ? SiONo(o.get("Giacenze di inizio e fine anno se il bollo è pagato"), "Sì", "No") : null;
            case FIAT -> rw ? SiONo(o.get("Liquidità FIAT nel quadro"), "Sì", "No") : null;
            case REGIME_FIAT -> !rw || !o.containsKey("Liquidità codice 14") ? null : "solo monitoraggio".equals(o.get("Liquidità codice 14")) ? "solo monitoraggio" : "con l'IVAFE";
            default -> null;
        };
    }

    private static String SiONo(String testo, String accesa, String spenta) {
        return accesa.equals(testo) ? "accesa" : spenta.equals(testo) ? "spenta" : NON_SCRITTA;
    }

    private static String Premio(Map<String, String> o, String nome) {
        String r = o.get("Reward fiscalmente rilevanti");
        return r == null ? NON_SCRITTA : List.of(r.split(", ")).contains(nome) ? "conta subito" : "a costo zero";
    }

    private static String Modo(String metodo) {
        if (metodo == null || metodo.isBlank()) return NON_SCRITTA;
        if (metodo.equals(Dichiarazioni.METODO_RW_SOLO_VALORI_INIZIO_FINE)) return "modo A";
        return metodo.contains("conversioni in FIAT") ? "modo B" : metodo.contains("fiscalmente rilevanti") ? "modo C" : metodo.contains("ogni scambio") ? "modo D" : NON_SCRITTA;
    }

    private static String Trasferimenti(String testo) {
        if (testo == null) return NON_SCRITTA;
        return testo.equals(Dichiarazioni.TRASFERIMENTI_CHIUDONO) ? "chiudono il rigo" : testo.equals(Dichiarazioni.TRASFERIMENTI_ORIGINE) ? "valore iniziale nel wallet di partenza" : "non contano";
    }

    private static String Dubbio(Dichiarazione d, String voce) {
        return Dichiarazioni.OpzioneDubbia(d, voce) ? "*" : "";
    }

    /** La spiegazione dell'asterisco di {@link #Archiviata}. */
    static final String NOTA_DUBBIO = "* Fino alla versione " + Dichiarazioni.ULTIMA_CON_OPZIONI_SCRITTE_MALE + " il programma poteva scrivere in archivio una scelta diversa da quella usata nel calcolo.";

    /**
     * Le dichiarazioni presentate e la loro scelta, una riga per anno dalla più recente: {@code 2024, T/RT e W/RW: spenta}. I quadri dello stesso anno con la
     * stessa scelta stanno insieme.
     *
     * @return vuoto se nessuna dichiarazione presentata riguarda la voce
     */
    static List<String> Presentate(String id, Collection<Dichiarazione> tutte) {
        Map<String, List<String>> m = new TreeMap<>(Comparator.reverseOrder());
        Map<String, String> testi = new LinkedHashMap<>();
        for (Dichiarazione d : tutte.stream().filter(x -> x.Definitiva).sorted(Comparator.comparing((Dichiarazione x) -> x.Fam)).toList()) {
            String t = Archiviata(id, d);
            if (t == null) continue;
            String chiave = d.Anno + "|" + t;
            m.computeIfAbsent(chiave, k -> new ArrayList<>());
            String quadro = d.Fam == Famiglia.RT ? "T/RT" : "W/RW";
            if (!m.get(chiave).contains(quadro)) m.get(chiave).add(quadro);
            testi.put(chiave, t);
        }
        List<String> l = new ArrayList<>();
        m.forEach((k, q) -> l.add(k.substring(0, 4) + ", " + String.join(" e ", q.stream().sorted().toList()) + ": " + testi.get(k)));
        return l;
    }
}
