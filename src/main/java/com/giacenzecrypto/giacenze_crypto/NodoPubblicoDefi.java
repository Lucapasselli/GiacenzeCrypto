package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.Component;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import javax.swing.JOptionPane;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Provider DeFi senza chiavi API per le reti EVM che non hanno piu' nessun explorer gratuito: si legge dai nodi
 * pubblici. Oggi solo BASE (dal 10/10/2026 Blockscout la da' solo a pagamento, Etherscan anche, Routescan non la
 * copre: misure in {@code nocommit/Documentazione/Analisi_Provider_BSC.md}). Le reti stanno in {@code config/varie/Reti.json} ({@link #ConfigurazioneRete}): una
 * rete nuova e' una {@link Configurazione} in piu', non una classe in piu'.
 *
 * <p><b>Come {@link NodeRealDefi}, e' un adattatore</b>: {@link #Scarica} restituisce le righe di ciascuna delle
 * cinque azioni Etherscan ({@code txlist}, {@code tokentx}, {@code tokennfttx}, {@code token1155tx},
 * {@code txlistinternal}) coi nomi di campo di Etherscan, e tutto cio' che sta a valle in
 * {@code Importazioni.DeFi_RitornaTransazioni} non sa da dove vengano.
 *
 * <p><b>Come {@link Trans_XLayer}, legge lo stato e non lo storico.</b> Nessun nodo gratuito da' i log su tratti
 * lunghi (il nodo ufficiale di Base mai, Tenderly 1.000 blocchi, drpc 100, Blast 10) e la rete ha decine di
 * milioni di blocchi. Si legge invece lo stato del wallet a un blocco (nonce del conto, saldo della moneta della
 * rete, saldi dei token seguiti) con una richiesta sola, e dove lo stato e' uguale ai due estremi di un tratto non
 * e' successo nulla, altrimenti il tratto si divide a meta' fino al singolo blocco. Del blocco cambiato si leggono
 * le transazioni, i log del wallet e le ricevute.
 *
 * <p>Cosa garantisce e cosa no:
 * <ul>
 *   <li><b>ogni transazione inviata dal wallet</b> (approve e fallite comprese, commissione compresa la quota L1):
 *       il nonce cambia sempre. Per questo un wallet con codice (smart wallet, delega EIP-7702) viene rifiutato:
 *       il suo nonce non conta le operazioni;</li>
 *   <li><b>ogni cambio della moneta della rete</b>: il saldo e' nello stato. Quello che le transazioni del blocco
 *       non spiegano e' ETH interno: se nel blocco c'e' una sola transazione candidata gli si attribuisce la
 *       differenza esatta, altrimenti si chiede la traccia. Una differenza che resta senza transazione diventa un
 *       avviso, mai un movimento senza hash;</li>
 *   <li><b>i token seguiti</b>: l'elenco della rete, quelli gia' nell'archivio per quel wallet (non SCAM) e ogni
 *       token comparso nei log, che si ricerca poi da capo su tutto il tratto. <b>Resta fuori un token ricevuto
 *       senza fare nulla, fuori elenco e mai spostato</b>: e' il limite del metodo, accettato dall'utente il
 *       10/10/2026. Lo recupera {@link #CercaToken} quando l'utente ne indica il contratto
 *       ({@code GUI_CercaTokenWallet});</li>
 *   <li>un token il cui saldo cambia senza trasferimenti (interessi, ribasamento) esce dallo stato al primo cambio
 *       senza log, altrimenti la bisezione scenderebbe a ogni blocco.</li>
 * </ul>
 *
 * <p>Una scansione fallita non restituisce nulla di quel wallet (gli altri si importano lo stesso): il blocco di
 * partenza della volta dopo e' l'ultimo movimento scritto, e una parte importata lascerebbe indietro il resto per
 * sempre.
 */
public final class NodoPubblicoDefi {

    private NodoPubblicoDefi() {}

    /**
     * Reti che si leggevano gia' dai nodi pubblici prima della 1.0.67 (chiave {@code nodoPubblico} di {@code Reti.json}): BASE per
     * tutti dal 10/10/2026, ETH senza ApiKey Etherscan dal 01/11/2026. Un loro wallet puo' avere in archivio movimenti dei
     * nodi anche se oggi si legge da un explorer. Le reti di {@code nodoPubblicoV2} no: prima della 1.0.67 si leggevano solo
     * dagli explorer.
     */
    static final java.util.Set<String> RETI_DAI_NODI_PRIMA_DELLA_1067 = java.util.Set.of("BASE", "ETH");

    /** Valore del provider in {@code PROVIDERDEFI} e in {@code DeFi_ProviderEffettivo} (lo stesso di X Layer). */
    public static final String PROVIDER = "NODO PUBBLICO";

    static final String TOPIC_TRANSFER = OKX_WalletCarta.TOPIC_TRANSFER;
    /** {@code TransferSingle(address operator, address from, address to, uint256 id, uint256 value)} */
    static final String TOPIC_TRANSFER_SINGLE = "0xc3d58168c5ae7397731d063d5bbf3d657854427343f4c083240f7aacaa2d0f62";
    /** {@code TransferBatch(address operator, address from, address to, uint256[] ids, uint256[] values)} */
    static final String TOPIC_TRANSFER_BATCH = "0x4a39dc06d4c0dbc64b70af90fd698a233a518aa5d07e595d983b8c0526c8f7fb";

    /** {@code Deposit(address indexed dst, uint256 wad)} del token avvolto (WETH9): ETH avvolto, nessun Transfer */
    static final String TOPIC_DEPOSITO_AVVOLTO = "0xe1fffcc4923d04b559f4d29a8bfc6cda04eb5b0d3c460751c2402c5c5cc9109c";
    /** {@code Withdrawal(address indexed src, uint256 wad)} del token avvolto: ETH svolto, nessun Transfer */
    static final String TOPIC_PRELIEVO_AVVOLTO = "0x7fcf532c15f0a6db0bd6d0e038bea71d30d808c7d98cb3bf7268a95bf5081b65";

    static final String SEL_NAME = "06fdde03";

    /** Oltre questo numero di blocchi cambiati la scansione si ferma: un wallet cosi' non e' da nodo pubblico. */
    static final int MASSIMO_BLOCCHI = 20000;
    /** Giri di ricerca dei token scoperti nei log (ogni giro puo' scoprirne altri). */
    static final int MASSIMO_GIRI_TOKEN = 10;

    /** Campo aggiunto alle righe txlist/tokentx del saldo iniziale (D6), letto da {@code Importazioni.DeFi_RitornaTransazioni}. */
    static final String CAMPO_SALDO_INIZIALE = "saldoIniziale";

    /** A che cosa serve una richiesta: ogni nodo pubblico sa fare cose diverse. */
    enum Uso { STATO, LOG, TRACCE, SISTEMA }

    /**
     * Una rete servita dai nodi pubblici.
     *
     * @param nodiStato nodi con lo stato storico completo (archivio), per lo stato, i blocchi e le ricevute
     * @param nodiLog nodi che rispondono a {@code eth_getLogs} almeno su un blocco
     * @param nodiTracce nodi che danno {@code debug_traceTransaction}
     * @param tokenNoti token sempre seguiti nello stato (indirizzi minuscoli)
     * @param tokenAvvolti token avvolti della moneta della rete (WETH9): avvolgere e svolgere non emettono
     *        {@code Transfer} ma {@code Deposit}/{@code Withdrawal}, che si leggono solo da questi contratti, perche'
     *        altri contratti usano la stessa firma per cose che non sono token
     * @param nodiSistema nodi che danno {@code eth_getSystemTxsByBlockNumber} (HyperEVM): i trasferimenti da HyperCore
     *        sono transazioni di sistema, fuori dalle transazioni del blocco e da {@code eth_getLogs}. Vuoto sulle altre reti
     * @param bloccoIniziale il primo blocco di cui i nodi hanno lo stato: la scansione di una prima importazione parte da li'
     *        (0 sulle reti normali; su Robinhood drpc risponde "First available state is 1")
     * @param contrattiIgnorati contratti che emettono {@code Transfer} senza essere token (indirizzi minuscoli): su HyperEVM il
     *        contratto intermedio dell'USDC verso HyperCore, senza simbolo, decimali ne' saldo. I loro log non fanno righe
     * @param simboli simbolo da usare al posto di quello del contratto (indirizzo minuscolo -> simbolo): sulla catena l'USDC del
     *        ponte di Arbitrum, OP e Polygon si chiama "USDC" come quello nativo, che gli explorer chiamano "USDC.e". Senza, i due
     *        token avrebbero lo stesso nome, quindi la stessa pila LIFO. Vince comunque il nome che il contratto ha gia' in
     *        archivio ({@link NomiTokenArchivio})
     * @param zkStack rete ZK Stack (Abstract): i conti con codice mandano da se' le loro transazioni (account abstraction
     *        nativa, nonce compreso), quindi si leggono come gli altri. La commissione e l'ETH interno si leggono dai Transfer
     *        del contratto dell'ETH {@link #ETH_ZK}, che ne registra ogni spostamento: la commissione e' quello che il wallet
     *        manda al bootloader meno il rimborso (zero se paga un paymaster), l'ETH interno il resto
     */
    record Configurazione(String rete, List<String> nodiStato, List<String> nodiLog, List<String> nodiTracce,
            List<String> tokenNoti, List<String> tokenAvvolti, List<String> nodiSistema, long bloccoIniziale,
            List<String> contrattiIgnorati, Map<String, String> simboli, boolean zkStack) {

        Configurazione(String rete, List<String> nodiStato, List<String> nodiLog, List<String> nodiTracce,
                List<String> tokenNoti, List<String> tokenAvvolti, List<String> nodiSistema, long bloccoIniziale,
                List<String> contrattiIgnorati, Map<String, String> simboli) {
            this(rete, nodiStato, nodiLog, nodiTracce, tokenNoti, tokenAvvolti, nodiSistema, bloccoIniziale, contrattiIgnorati, simboli,
                    false);
        }

        Configurazione(String rete, List<String> nodiStato, List<String> nodiLog, List<String> nodiTracce,
                List<String> tokenNoti, List<String> tokenAvvolti, List<String> nodiSistema, long bloccoIniziale,
                List<String> contrattiIgnorati) {
            this(rete, nodiStato, nodiLog, nodiTracce, tokenNoti, tokenAvvolti, nodiSistema, bloccoIniziale, contrattiIgnorati, Map.of());
        }

        Configurazione(String rete, List<String> nodiStato, List<String> nodiLog, List<String> nodiTracce,
                List<String> tokenNoti, List<String> tokenAvvolti) {
            this(rete, nodiStato, nodiLog, nodiTracce, tokenNoti, tokenAvvolti, List.of(), 0, List.of());
        }

        Configurazione(String rete, List<String> nodiStato, List<String> nodiLog, List<String> nodiTracce,
                List<String> tokenNoti, List<String> tokenAvvolti, List<String> nodiSistema, long bloccoIniziale) {
            this(rete, nodiStato, nodiLog, nodiTracce, tokenNoti, tokenAvvolti, nodiSistema, bloccoIniziale, List.of());
        }
    }

    /**
     * La configurazione di una rete: {@code nodoPubblico} della voce in {@code config/varie/Reti.json}. BASE, misure del
     * 10/10/2026: stato storico su base.org, Tenderly e Blast (40 letture su 40 ciascuno), drpc limita (28 su 40) e resta
     * di riserva; {@code eth_getLogs} il nodo ufficiale non lo da' mai; le tracce solo drpc, una transazione per volta. I
     * token sono i principali della rete, simbolo e decimali letti sul nodo. Un nodo nuovo va verificato a due altezze
     * prima di metterlo nel file: questi nodi producono movimenti importati.
     *
     * @return la configurazione, o {@code null} se la rete non si scarica dai nodi pubblici
     */
    static Configurazione ConfigurazioneRete(String Rete) {
        Reti.Rete r = Reti.Get(Rete);
        return r == null ? null : r.nodoPubblico();
    }

    /** @return {@code true} se la rete si scarica dai nodi pubblici */
    public static boolean ReteSupportata(String Rete) {
        return ConfigurazioneRete(Rete) != null;
    }

    //=====================================================================================================
    //=== ADATTATORE PER DeFi_RitornaTransazioni
    //=====================================================================================================

    /** Risultato della scansione di un wallet: le cinque liste Etherscan, gli avvisi, se e' completa. */
    record Esito(JSONArray txlist, JSONArray tokentx, JSONArray tokennfttx, JSONArray token1155tx,
            JSONArray txlistinternal, List<String> avvisi, boolean completo, int letture, int blocchi) {

        JSONArray Righe(String Tipo) {
            return switch (Tipo.toLowerCase()) {
                case "txlist" -> txlist;
                case "tokentx" -> tokentx;
                case "tokennfttx" -> tokennfttx;
                case "token1155tx" -> token1155tx;
                case "txlistinternal" -> txlistinternal;
                default -> null;
            };
        }
    }

    private static String ChiaveUltima = null;
    private static Esito Ultimo = null;

    /**
     * Le righe di un'azione Etherscan per il wallet, con la stessa firma e lo stesso ritorno di
     * {@link NodeRealDefi#Scarica}. La scansione legge tutte e cinque le azioni insieme: la fa la prima chiamata
     * ({@code txlist}, che il chiamante chiede sempre per prima) e le altre quattro leggono il risultato tenuto da
     * parte per lo stesso documento, wallet e blocco.
     *
     * @return {@code [0]} numero di righe, {@code [1]} {@link JSONArray}; nessuna riga se la scansione di questo
     *         wallet non e' completa (errore dei nodi, wallet con codice), {@code null} solo se l'utente ha interrotto
     */
    public static Object[] Scarica(String Rete, String walletAddress, String Tipo, String BloccoIniziale,
            Component ccc, Download progressb) {
        long Da = 1;
        try {
            Da = Long.parseLong(BloccoIniziale.trim());
        } catch (Exception ignore) {
            //blocco non numerico: tutta la storia, il caso piu' lungo ma mai sbagliato
        }
        RicercaToken ric = Ricerca;
        boolean perToken = ric != null && ric.rete().equalsIgnoreCase(Rete) && ric.wallet().equalsIgnoreCase(walletAddress);
        String Chiave = Importazioni.DocumentoFonteCorrente + "|" + Rete.toUpperCase() + "|"
                + walletAddress.toLowerCase() + "|" + (perToken ? "token " + ric.token() + " fino al " + ric.bloccoMassimo() : Da);
        synchronized (NodoPubblicoDefi.class) {
            if ("txlist".equalsIgnoreCase(Tipo) || Ultimo == null || !Chiave.equals(ChiaveUltima)) {
                Ultimo = null;
                ChiaveUltima = null;
                if (progressb != null) progressb.setIndeterminate(true);
                BooleanSupplier interrotto = progressb == null ? null : progressb::FineThread;
                Consumer<String> avanzamento = progressb == null ? null : progressb::SetMessaggioAvanzamento;
                Esito e = perToken
                        ? CercaToken(Rete, walletAddress, ric.token(), ric.bloccoMassimo(), interrotto, avanzamento,
                                Importazioni.DocumentoFonteCorrente)
                        : Scansiona(Rete, walletAddress, Da, true, interrotto, avanzamento, Importazioni.DocumentoFonteCorrente);
                if (progressb != null) progressb.setIndeterminate(false);
                for (String a : e.avvisi()) LoggerGC.ScriviErrore("Nodo pubblico " + Rete + " " + walletAddress + ": " + a);
                if (!e.completo()) {
                    //Interrompi: si ferma tutta l'importazione, come per gli altri provider
                    if (progressb != null && progressb.FineThread()) return null;
                    //Altrimenti si salta solo questo wallet, come fa X Layer: un wallet rifiutato per sempre (smart
                    //wallet) non deve impedire l'importazione degli altri. Nulla va perso, il suo ultimo blocco
                    //importato non si sposta e la volta dopo si riparte da li'.
                    String Messaggio = "Scansione del wallet " + walletAddress + " (" + Rete + ") dai nodi pubblici "
                            + "non completata, nessun movimento importato per questo wallet.\n" + String.join("\n", e.avvisi());
                    if (ccc != null) JOptionPane.showConfirmDialog(ccc, Messaggio, "Nodo pubblico " + Rete,
                            JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                    e = new Esito(new JSONArray(), new JSONArray(), new JSONArray(), new JSONArray(), new JSONArray(),
                            e.avvisi(), false, e.letture(), 0);
                } else if (ccc != null && !e.avvisi().isEmpty()) {
                    JOptionPane.showConfirmDialog(ccc, "Wallet " + walletAddress + " (" + Rete + "):\n"
                            + String.join("\n", e.avvisi()), "Nodo pubblico " + Rete, JOptionPane.DEFAULT_OPTION,
                            JOptionPane.INFORMATION_MESSAGE, null);
                }
                Ultimo = e;
                ChiaveUltima = Chiave;
            }
            JSONArray Righe = Ultimo.Righe(Tipo);
            if (Righe == null) return null;
            return new Object[]{Righe.length(), Righe};
        }
    }

    /**
     * Scansione di un wallet coi nodi pubblici della rete.
     *
     * @param bloccoDa primo blocco da leggere ({@code <= 1}: tutta la storia)
     * @param tokenDallArchivio se seguire anche i token che l'archivio ha gia' per quel wallet
     */
    static Esito Scansiona(String Rete, String wallet, long bloccoDa, boolean tokenDallArchivio,
            BooleanSupplier interrotto, Consumer<String> avanzamento, int idDocumento) {
        Configurazione conf = ConfigurazioneRete(Rete);
        if (conf == null) {
            return new Esito(new JSONArray(), new JSONArray(), new JSONArray(), new JSONArray(), new JSONArray(),
                    List.of("Rete " + Rete + " non gestita dai nodi pubblici."), false, 0, 0);
        }
        Set<String> token = new LinkedHashSet<>(conf.tokenNoti());
        if (tokenDallArchivio) token.addAll(TokenDallArchivio(wallet, Rete));
        //Saldo iniziale (D6) solo alla prima importazione: un wallet con movimenti in archivio ha gia' i suoi saldi spiegati
        return new Scansione(conf, new NodiPubblici(conf), wallet, interrotto, avanzamento, idDocumento)
                .ConSaldoIniziale(!WalletInArchivio(wallet, Rete))
                .Esegui(bloccoDa, token);
    }

    /** Se l'archivio ha gia' almeno un movimento del wallet su questa rete (di qualunque fonte). */
    static boolean WalletInArchivio(String wallet, String Rete) {
        if (Principale.MappaCryptoWallet == null) return false;
        String w = wallet.toLowerCase();
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (v.length < 35 || v[3] == null || !v[3].toLowerCase().startsWith(w)) continue;
            String r = v[34] == null || v[34].isBlank() ? Funzioni.TrovaReteDaIMovimento(v) : v[34];
            if (Rete.equalsIgnoreCase(r)) return true;
        }
        return false;
    }

    /**
     * I token che l'archivio ha gia' per un wallet su una rete, esclusi gli SCAM: il loro {@code balanceOf} puo'
     * essere finto o cambiare da solo, e farebbe scendere la bisezione dove non succede nulla.
     */
    static Set<String> TokenDallArchivio(String wallet, String Rete) {
        return TokenNellArchivio(wallet, Rete, false);
    }

    /** I token che l'archivio ha per un wallet su una rete; con {@code conScam} anche quelli segnati SCAM. */
    static Set<String> TokenNellArchivio(String wallet, String Rete, boolean conScam) {
        Set<String> token = new LinkedHashSet<>();
        if (Principale.MappaCryptoWallet == null) return token;
        String w = wallet.toLowerCase();
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (v.length < 35 || !v[3].toLowerCase().startsWith(w) || !Rete.equalsIgnoreCase(v[34])) continue;
            AggiungiTokenArchivio(token, v[8], v[9], v[26], conScam);
            AggiungiTokenArchivio(token, v[11], v[12], v[28], conScam);
        }
        return token;
    }

    private static void AggiungiTokenArchivio(Set<String> token, String Simbolo, String Tipo, String Address, boolean conScam) {
        if (Address == null || Simbolo == null || Simbolo.isBlank()) return;
        String a = Address.trim().toLowerCase();
        if (!a.matches("0x[0-9a-f]{40}") || (!conScam && Funzioni.isSCAM(Simbolo)) || !"Crypto".equalsIgnoreCase(Tipo)) return;
        token.add(a);
    }

    /** Gli hash delle transazioni che l'archivio ha gia' per un wallet su una rete (campo 24, minuscolo). */
    static Set<String> HashNellArchivio(String wallet, String Rete) {
        Set<String> hash = new HashSet<>();
        if (Principale.MappaCryptoWallet == null) return hash;
        String w = wallet.toLowerCase();
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (v.length < 35 || !v[3].toLowerCase().startsWith(w) || !Rete.equalsIgnoreCase(v[34])) continue;
            if (v[24] != null && !v[24].isBlank()) hash.add(v[24].trim().toLowerCase());
        }
        return hash;
    }

    //=====================================================================================================
    //=== RICERCA DI TOKEN INDICATI DALL'UTENTE
    //=====================================================================================================

    /**
     * Ricerca dei movimenti di token indicati dall'utente ({@code GUI_CercaTokenWallet}): i token ricevuti senza fare
     * nulla e mai spostati, che la scansione non vede. Si fa passando dallo scaricamento normale del wallet
     * ({@code GUI_GestioneWallets.AggiornaWallets}), che la trova qui: vale solo per quel wallet e va tolta alla fine.
     *
     * @param bloccoMassimo l'ultimo blocco gia' importato del wallet ({@code 0} se mai scaricato): fin li' si cercano
     *        solo i token, dopo si fa lo scaricamento normale seguendo anche loro ({@link #CercaToken})
     */
    record RicercaToken(String rete, String wallet, List<String> token, long bloccoMassimo) {}

    private static volatile RicercaToken Ricerca;

    /** Imposta la ricerca di token per il prossimo scaricamento, {@code null} per toglierla. */
    static void ImpostaRicercaToken(RicercaToken r) {
        Ricerca = r;
    }

    /** @return {@code true} mentre e' impostata una ricerca di token */
    static boolean RicercaTokenAttiva() {
        return Ricerca != null;
    }

    /**
     * Cerca i movimenti dei token indicati, in due parti.
     * <ol>
     *   <li>Fino a {@code bloccoMassimo}, dal blocco 0, i soli token: escono solo righe di token che l'archivio non ha
     *       (le transazioni e la moneta della rete di quei blocchi, se ci sono, sono gia' importate), e nessuna di una
     *       transazione che l'archivio ha gia': questa strada non deduplica, rende univoco l'ID.</li>
     *   <li>Dopo, lo scaricamento normale, che segue anche i token indicati e quelli trovati nella prima parte. Non
     *       basta lasciarlo alla volta dopo: a un wallet fermo un token arrivato dopo l'ultimo blocco importato non
     *       cambia ne' nonce ne' moneta ne' token seguiti, e non lo vedrebbe nessuna delle due. Fermarsi invece a
     *       {@code bloccoMassimo} senza la seconda parte e scrivere oltre sposterebbe il punto di ripartenza, e quello
     *       che il wallet ha fatto nel mezzo non verrebbe mai letto.</li>
     * </ol>
     * Se una delle due parti non e' completa non esce nulla, come per lo scaricamento normale.
     */
    static Esito CercaToken(String Rete, String wallet, List<String> token, long bloccoMassimo,
            BooleanSupplier interrotto, Consumer<String> avanzamento, int idDocumento) {
        Configurazione conf = ConfigurazioneRete(Rete);
        if (conf == null) {
            return new Esito(new JSONArray(), new JSONArray(), new JSONArray(), new JSONArray(), new JSONArray(),
                    List.of("Rete " + Rete + " non gestita dai nodi pubblici."), false, 0, 0);
        }
        return CercaToken(conf, new NodiPubblici(conf), wallet, token, bloccoMassimo, interrotto, avanzamento, idDocumento,
                TokenNellArchivio(wallet, Rete, true), TokenDallArchivio(wallet, Rete), HashNellArchivio(wallet, Rete));
    }

    /**
     * @param archivio i token dell'archivio per il wallet, SCAM compresi: non si ricercano nella prima parte
     * @param seguitiArchivio quelli senza gli SCAM, seguiti nella seconda come nello scaricamento normale
     * @param hashArchivio le transazioni che l'archivio ha gia'
     */
    static Esito CercaToken(Configurazione conf, Nodo nodo, String wallet, List<String> token, long bloccoMassimo,
            BooleanSupplier interrotto, Consumer<String> avanzamento, int idDocumento, Set<String> archivio,
            Set<String> seguitiArchivio, Set<String> hashArchivio) {
        Esito prima = new Esito(new JSONArray(), new JSONArray(), new JSONArray(), new JSONArray(), new JSONArray(),
                List.of(), true, 0, 0);
        if (bloccoMassimo > 0) {
            Set<String> noti = new LinkedHashSet<>(conf.tokenNoti());
            noti.addAll(archivio);
            prima = SoloNuovi(new Scansione(conf, nodo, wallet, interrotto, avanzamento, idDocumento)
                    .EseguiToken(bloccoMassimo, token, noti), noti, hashArchivio);
            if (!prima.completo()) return prima;
        }
        Set<String> seguiti = new LinkedHashSet<>(conf.tokenNoti());
        seguiti.addAll(seguitiArchivio);
        seguiti.addAll(token);
        for (JSONArray righe : List.of(prima.tokentx(), prima.tokennfttx())) {
            for (int i = 0; i < righe.length(); i++) seguiti.add(righe.getJSONObject(i).optString("contractAddress").toLowerCase());
        }
        Esito dopo = new Scansione(conf, nodo, wallet, interrotto, avanzamento, idDocumento).Esegui(bloccoMassimo + 1, seguiti);
        return Unisci(prima, dopo);
    }

    /** Le righe, gli avvisi e i conteggi di due scansioni; completo solo se lo sono entrambe. */
    static Esito Unisci(Esito a, Esito b) {
        List<String> avvisi = new ArrayList<>(a.avvisi());
        avvisi.addAll(b.avvisi());
        return new Esito(Accoda(a.txlist(), b.txlist()), Accoda(a.tokentx(), b.tokentx()),
                Accoda(a.tokennfttx(), b.tokennfttx()), Accoda(a.token1155tx(), b.token1155tx()),
                Accoda(a.txlistinternal(), b.txlistinternal()), avvisi, a.completo() && b.completo(),
                a.letture() + b.letture(), a.blocchi() + b.blocchi());
    }

    private static JSONArray Accoda(JSONArray a, JSONArray b) {
        JSONArray r = new JSONArray();
        for (int i = 0; i < a.length(); i++) r.put(a.get(i));
        for (int i = 0; i < b.length(); i++) r.put(b.get(i));
        return r;
    }

    /** Le sole righe di token non {@code noti} e di transazioni non in {@code hashArchivio}; nessuna se incompleto. */
    static Esito SoloNuovi(Esito e, Set<String> noti, Set<String> hashArchivio) {
        if (!e.completo()) return e;
        return new Esito(new JSONArray(), Nuove(e.tokentx(), noti, hashArchivio), Nuove(e.tokennfttx(), noti, hashArchivio),
                Nuove(e.token1155tx(), noti, hashArchivio), new JSONArray(), e.avvisi(), true, e.letture(), e.blocchi());
    }

    private static JSONArray Nuove(JSONArray righe, Set<String> noti, Set<String> hashArchivio) {
        JSONArray r = new JSONArray();
        for (int i = 0; i < righe.length(); i++) {
            JSONObject o = righe.getJSONObject(i);
            if (noti.contains(o.optString("contractAddress").toLowerCase())) continue;
            if (hashArchivio.contains(o.optString("hash").toLowerCase())) continue;
            r.put(o);
        }
        return r;
    }

    /** Gli indirizzi di contratto scritti in un testo, minuscoli, senza ripetizioni, nell'ordine. */
    static List<String> IndirizziDaTesto(String testo) {
        Set<String> r = new LinkedHashSet<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("0x[0-9a-fA-F]{40}(?![0-9a-fA-F])").matcher(testo == null ? "" : testo);
        while (m.find()) r.add(m.group().toLowerCase());
        return new ArrayList<>(r);
    }

    /** Le righe non vuote di un testo che non contengono un indirizzo di contratto. */
    static List<String> RigheSenzaIndirizzo(String testo) {
        List<String> r = new ArrayList<>();
        for (String riga : (testo == null ? "" : testo).split("\\R")) {
            if (!riga.isBlank() && IndirizziDaTesto(riga).isEmpty()) r.add(riga.trim());
        }
        return r;
    }

    /**
     * Un token indicato dall'utente, letto sul nodo prima della ricerca.
     *
     * @param scarto perche' non si cerca, {@code null} se si cerca
     */
    record InfoToken(String indirizzo, String nome, String simbolo, String decimali, BigInteger saldo, String scarto) {}

    /**
     * Legge sul nodo nome, simbolo, decimali e saldo attuale dei token indicati, e scarta l'indirizzo del wallet,
     * quelli che non sono un contratto e quelli che l'importazione segue gia' (i loro movimenti ci sono).
     */
    static List<InfoToken> LeggiToken(String Rete, String wallet, List<String> indirizzi) throws Exception {
        Configurazione conf = ConfigurazioneRete(Rete);
        if (conf == null) throw new Exception("Rete " + Rete + " non gestita dai nodi pubblici.");
        return LeggiToken(conf, new NodiPubblici(conf), wallet, indirizzi, TokenNellArchivio(wallet, Rete, true));
    }

    static List<InfoToken> LeggiToken(Configurazione conf, Nodo nodo, String wallet, List<String> indirizzi,
            Set<String> archivio) throws Exception {
        Scansione s = new Scansione(conf, nodo, wallet, null, null, 0);
        Map<String, String> scarti = new LinkedHashMap<>();
        List<String> validi = new ArrayList<>();
        for (String t : indirizzi) {
            if (t.equalsIgnoreCase(wallet)) {
                scarti.put(t, "e' l'indirizzo del wallet");
            } else if (conf.tokenNoti().contains(t) || archivio.contains(t)) {
                scarti.put(t, "token gia' seguito dall'importazione, i suoi movimenti ci sono gia'");
            } else if (conf.contrattiIgnorati().contains(t.toLowerCase())) {
                //Mantle 0xdead...0000, ZK Stack 0x...800a: il saldo e' quello della moneta della rete, aggiunto la conterebbe due volte
                scarti.put(t, "contratto di sistema della rete, non un token: il suo saldo e' la moneta della rete");
            } else {
                JsonArray p = new JsonArray();
                p.add(t);
                p.add("latest");
                String codice = nodo.chiama(Uso.STATO, "eth_getCode", p).getAsString();
                if (codice == null || codice.length() <= 2) scarti.put(t, "non e' un contratto su " + conf.rete());
                else validi.add(t);
            }
        }
        Map<String, BigInteger> saldi = Map.of();
        if (!validi.isEmpty()) {
            long ultimo = Long.decode(nodo.chiama(Uso.STATO, "eth_blockNumber", new JsonArray()).getAsString());
            saldi = s.LeggiStato(ultimo, false, validi).token();
        }
        List<InfoToken> r = new ArrayList<>();
        for (String t : indirizzi) {
            if (scarti.containsKey(t)) {
                r.add(new InfoToken(t, "", "", "", BigInteger.ZERO, scarti.get(t)));
            } else {
                String[] m = s.Metadati(t);
                r.add(new InfoToken(t, m[0], m[1], m[2], saldi.getOrDefault(t, BigInteger.ZERO), null));
            }
        }
        return r;
    }

    //=====================================================================================================
    //=== ACCESSO AI NODI
    //=====================================================================================================

    /** Tutti i nodi hanno rifiutato un {@code eth_getLogs} perche' il tratto ha troppi blocchi o troppi risultati. */
    static final class TroppoGrande extends Exception {
        TroppoGrande(String m) {
            super(m);
        }
    }

    /** Accesso ai nodi, separato perche' i test lo sostituiscono. */
    interface Nodo {
        JsonElement chiama(Uso uso, String metodo, JsonArray parametri) throws Exception;

        /** Piu' chiamate in una richiesta sola; i risultati nell'ordine delle chiamate. */
        default List<JsonElement> insieme(Uso uso, List<String> metodi, List<JsonArray> parametri) throws Exception {
            List<JsonElement> r = new ArrayList<>();
            for (int i = 0; i < metodi.size(); i++) r.add(chiama(uso, metodi.get(i), parametri.get(i)));
            return r;
        }
    }

    /**
     * I nodi pubblici di una rete, scelti per uso. Una richiesta che fallisce (limite di richieste, errore, risposta
     * non JSON) passa al nodo successivo, e dopo un giro completo si aspetta e si riprova: il nodo che ha risposto
     * resta il primo per quell'uso, ma un nodo di riserva solo per {@link #RitornoAlPrimoMs}, poi si riprova il primo
     * dell'elenco. Le richieste allo stesso nodo sono distanziate di {@link #INTERVALLO_MS}.
     */
    static final class NodiPubblici implements Nodo {
        static final long INTERVALLO_MS = 120;
        static final int GIRI = 4;
        /** Attesa fra un giro e l'altro, moltiplicata per il numero del giro (i test la accorciano). */
        static long PausaGiroMs = 2000L;
        /**
         * Dopo quanto si torna al primo nodo dell'elenco: un 429 del primo e' di solito un limite di pochi secondi, e la riserva
         * puo' essere molto piu' lenta (su Polygon drpc, misurato l'11/12/2026: una risposta ogni 5 secondi in una scansione
         * lunga, che dopo un solo 429 di Tenderly restava su drpc fino alla fine). I test lo accorciano.
         */
        static long RitornoAlPrimoMs = 60_000L;
        /** Quando ogni uso e' passato a un nodo diverso dal primo. */
        private final Map<Uso, Long> passatoAllaRiserva = new EnumMap<>(Uso.class);
        private final Map<Uso, List<String>> nodi = new EnumMap<>(Uso.class);
        private final Map<Uso, Integer> preferito = new EnumMap<>(Uso.class);
        private final Map<String, Long> ultimaRichiesta = new HashMap<>();
        /** Il lotto piu' grande che un nodo ha accettato dopo averne rifiutato uno piu' grande (vedi {@link #InviaALotti}). */
        private final Map<String, Integer> lottoMassimo = new HashMap<>();
        private final OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS).readTimeout(90, TimeUnit.SECONDS).build();
        private static final MediaType JSON = MediaType.parse("application/json");

        NodiPubblici(Configurazione c) {
            nodi.put(Uso.STATO, c.nodiStato());
            nodi.put(Uso.LOG, c.nodiLog());
            nodi.put(Uso.TRACCE, c.nodiTracce());
            nodi.put(Uso.SISTEMA, c.nodiSistema());
        }

        @Override
        public JsonElement chiama(Uso uso, String metodo, JsonArray parametri) throws Exception {
            return insieme(uso, List.of(metodo), List.of(parametri)).get(0);
        }

        @Override
        public List<JsonElement> insieme(Uso uso, List<String> metodi, List<JsonArray> parametri) throws Exception {
            List<String> elenco = nodi.get(uso);
            //Nessun nodo per quest'uso (tracce su SONIC, MANTLE...): inutile fare i giri di attesa, chi chiama ne fa un avviso
            if (elenco == null || elenco.isEmpty()) {
                throw new Exception("nessun nodo pubblico configurato per " + metodi.get(0));
            }
            Exception ultimo = null;
            int inizio = preferito.getOrDefault(uso, 0);
            if (inizio != 0 && System.currentTimeMillis() - passatoAllaRiserva.getOrDefault(uso, 0L) >= RitornoAlPrimoMs) inizio = 0;
            for (int giro = 0; giro < GIRI; giro++) {
                boolean tuttiTroppoGrandi = true, tuttiSenzaMetodo = true, tuttiSenzaMetodoDichiarato = true;
                for (int k = 0; k < elenco.size(); k++) {
                    int i = (inizio + k) % elenco.size();
                    try {
                        //Un rifiuto ambiguo (429) divide il lotto solo se non c'e' un altro nodo da provare
                        List<JsonElement> r = InviaALotti(elenco.get(i), metodi, parametri, elenco.size() == 1 || giro == GIRI - 1);
                        Integer prima = preferito.put(uso, i);
                        if (i != 0 && (prima == null || prima != i || inizio == 0)) passatoAllaRiserva.put(uso, System.currentTimeMillis());
                        return r;
                    } catch (ErroreDefinitivo e) {
                        throw e;
                    } catch (Exception e) {
                        ultimo = e;
                        if (!DimensioneRifiutata(e.getMessage())) tuttiTroppoGrandi = false;
                        if (!MetodoNonDisponibile(e.getMessage())) tuttiSenzaMetodo = false;
                        if (!MetodoDichiaratoAssente(e.getMessage())) tuttiSenzaMetodoDichiarato = false;
                        LoggerGC.logInfo("Nodo pubblico " + SenzaChiave(elenco.get(i)) + " (" + metodi.get(0) + "): "
                                + SenzaChiave(e.getMessage()));
                    }
                }
                //Un tratto di log troppo lungo non passa aspettando: lo dice a chi chiama, che lo divide
                if (uso == Uso.LOG && tuttiTroppoGrandi && ultimo != null) throw new TroppoGrande(SenzaChiave(ultimo.getMessage()));
                //Un metodo che nessun nodo ha non arriva aspettando, e chi chiama ha un ripiego. Solo se lo dicono tutti i nodi del
                //giro: con un nodo che limita (429) e uno senza il metodo l'errore e' passeggero, e saltare perderebbe dati. Subito
                //solo per un errore JSON-RPC che lo dice; un HTTP 401/403/405 nudo puo' essere un limite o una verifica Cloudflare
                //(nodies sotto carico, misurato l'11/12/2026), quindi conta solo se e' ancora cosi' all'ultimo giro
                if (ultimo != null && (tuttiSenzaMetodoDichiarato || (tuttiSenzaMetodo && giro == GIRI - 1))) {
                    throw new MetodoAssente(SenzaChiave(ultimo.getMessage()));
                }
                Thread.sleep(PausaGiroMs * (giro + 1));
            }
            throw new Exception("nessun nodo pubblico ha risposto a " + metodi.get(0) + " ("
                    + (ultimo == null ? "" : SenzaChiave(ultimo.getMessage())) + ")");
        }

        /** Sotto questa dimensione un rifiuto ambiguo (429) e' un limite di frequenza vero: si cambia nodo, non si divide. */
        static final int LOTTO_SEMPRE_AMMESSO = 6;

        /**
         * Le chiamate a un nodo, divise in lotti se il nodo rifiuta quello intero. I nodi gratuiti limitano la dimensione del
         * batch (misure del 10/12/2026: drpc 3, gateway Tenderly 6, Mantle e Katana ufficiali 4, OP e Unichain ufficiali 10,
         * Cronos 10) e lo dicono in modi diversi. Il lotto si dimezza e si riprova sullo <b>stesso</b> nodo: le letture di
         * uno stato non si mescolano fra nodi diversi.
         * <ul>
         *   <li>un rifiuto esplicito ({@link #RifiutoEsplicito}: drpc, HTTP 413, -32600) divide, e il lotto riuscito si
         *       ricorda per il nodo;</li>
         *   <li>un rifiuto ambiguo (429 e limiti di frequenza: Tenderly lo da' da 8 chiamate, ma lo da' anche quando ha
         *       ricevuto troppe richieste) divide solo se {@code ancheAmbigui} (nessun altro nodo, o ultimo giro) e il lotto
         *       supera {@link #LOTTO_SEMPRE_AMMESSO}, e non insegna niente: altrimenti si passa al nodo successivo come
         *       prima, senza moltiplicare le richieste a un nodo che sta gia' limitando;</li>
         *   <li>un errore di rete ({@code IOException}) o un revert non si dividono mai.</li>
         * </ul>
         */
        List<JsonElement> InviaALotti(String url, List<String> metodi, List<JsonArray> parametri, boolean ancheAmbigui) throws Exception {
            int n = metodi.size();
            int massimo = Math.min(n, lottoMassimo.getOrDefault(url, Integer.MAX_VALUE));
            boolean esplicito = false;
            if (massimo >= n) {
                try {
                    return Invia(url, metodi, parametri);
                } catch (Exception e) {
                    if (!DaDividere(e, n, ancheAmbigui)) throw e;
                    esplicito = RifiutoEsplicito(e);
                    massimo = Math.max(1, n / 2);
                }
            }
            while (true) {
                try {
                    List<JsonElement> r = new ArrayList<>(n);
                    for (int da = 0; da < n; da += massimo) {
                        int a = Math.min(n, da + massimo);
                        r.addAll(Invia(url, metodi.subList(da, a), parametri.subList(da, a)));
                    }
                    Integer prima = lottoMassimo.get(url);
                    if (esplicito && (prima == null || massimo < prima)) {
                        lottoMassimo.put(url, massimo);
                        LoggerGC.logInfo("Nodo pubblico " + SenzaChiave(url) + ": lotti di al massimo " + massimo + " chiamate");
                    }
                    return r;
                } catch (Exception e) {
                    if (!DaDividere(e, massimo, ancheAmbigui)) throw e;
                    esplicito |= RifiutoEsplicito(e);
                    massimo = Math.max(1, massimo / 2);
                }
            }
        }

        /** Se il lotto di {@code dimensione} chiamate rifiutato con {@code e} va diviso e riprovato sullo stesso nodo. */
        static boolean DaDividere(Exception e, int dimensione, boolean ancheAmbigui) {
            if (dimensione <= 1) return false;
            if (RifiutoEsplicito(e)) return true;
            return ancheAmbigui && dimensione > LOTTO_SEMPRE_AMMESSO && RifiutoAmbiguo(e);
        }

        /** Il nodo dice che il lotto e' troppo grande: drpc "Batch of more than 3", HTTP 413, -32600 "maximum batch size". */
        static boolean RifiutoEsplicito(Exception e) {
            if (!Risposta(e)) return false;
            String m = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
            return m.contains("batch") || m.startsWith("http 413") || m.contains("-32600");
        }

        /** Limite di frequenza o errore generico, che alcuni nodi danno per un lotto grande (Tenderly 429, Mantle, Katana). */
        static boolean RifiutoAmbiguo(Exception e) {
            if (!Risposta(e)) return false;
            String m = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
            return m.startsWith("http 429") || m.startsWith("http 500") || m.contains("-32005") || m.contains("-32016")
                    || m.contains("-32017") || m.contains("rate limit") || m.contains("too many requests");
        }

        /** Il nodo ha risposto (non un errore di rete, non un revert, non un'interruzione). */
        private static boolean Risposta(Exception e) {
            return !(e instanceof java.io.IOException || e instanceof ErroreDefinitivo || e instanceof InterruptedException);
        }

        /**
         * Il nodo non ha il metodo (o non lo da' al piano gratuito): non e' un errore passeggero. Messaggi misurati il
         * 10/12/2026: -32601 "method not found" / "not whitelisted" (OP ufficiale), "does not exist/is not available"
         * (NodeReal), "Only core evm requests are allowed" (Blast), HTTP 401/403/405.
         */
        /** Come {@link #MetodoNonDisponibile}, ma solo con un errore JSON-RPC che lo dice, senza i codici HTTP nudi. */
        static boolean MetodoDichiaratoAssente(String messaggio) {
            String m = messaggio == null ? "" : messaggio.toLowerCase();
            return m.contains("-32601") || m.contains("not whitelisted") || m.contains("does not exist") || m.contains("not available")
                    || m.contains("not supported") || m.contains("method not found") || m.contains("only core evm");
        }

        static boolean MetodoNonDisponibile(String messaggio) {
            String m = messaggio == null ? "" : messaggio.toLowerCase();
            return m.contains("-32601") || m.contains("not whitelisted") || m.contains("does not exist") || m.contains("not available")
                    || m.contains("not supported") || m.contains("method not found") || m.contains("only core evm")
                    || m.contains("http 401") || m.contains("http 403") || m.contains("http 405");
        }

        /** Un indirizzo o un messaggio senza la chiave che alcuni nodi portano nel percorso (NodeReal: {@code /v1/<chiave>}). */
        static String SenzaChiave(String s) {
            return s == null ? "" : DocumentiFonte.UrlSenzaChiave(s);
        }

        private List<JsonElement> Invia(String url, List<String> metodi, List<JsonArray> parametri) throws Exception {
            synchronized (ultimaRichiesta) {
                long attesa = ultimaRichiesta.getOrDefault(url, 0L) + INTERVALLO_MS - System.currentTimeMillis();
                if (attesa > 0) Thread.sleep(attesa);
                ultimaRichiesta.put(url, System.currentTimeMillis());
            }
            JsonArray lotto = new JsonArray();
            for (int i = 0; i < metodi.size(); i++) {
                JsonObject r = new JsonObject();
                r.addProperty("jsonrpc", "2.0");
                r.addProperty("id", i);
                r.addProperty("method", metodi.get(i));
                r.add("params", parametri.get(i));
                lotto.add(r);
            }
            String corpoRichiesta = metodi.size() == 1 ? lotto.get(0).toString() : lotto.toString();
            Request req = new Request.Builder().url(url).post(RequestBody.create(corpoRichiesta, JSON)).build();
            try (Response risposta = client.newCall(req).execute()) {
                String corpo = risposta.body() != null ? risposta.body().string() : "";
                if (!risposta.isSuccessful()) throw new Exception("HTTP " + risposta.code() + " " + Breve(corpo));
                JsonElement j;
                try {
                    j = JsonParser.parseString(corpo);
                } catch (Exception e) {
                    throw new Exception("risposta non JSON: " + Breve(corpo));
                }
                JsonElement[] ris = new JsonElement[metodi.size()];
                List<JsonElement> elementi = new ArrayList<>();
                if (j.isJsonArray()) j.getAsJsonArray().forEach(elementi::add);
                else elementi.add(j);
                for (JsonElement el : elementi) {
                    if (!el.isJsonObject()) throw new Exception("risposta inattesa: " + Breve(corpo));
                    JsonObject o = el.getAsJsonObject();
                    if (o.has("error") && !o.get("error").isJsonNull()) {
                        String errore = o.get("error").toString();
                        //Un revert e' la risposta del contratto, non un guasto del nodo: un altro nodo darebbe la stessa
                        if (errore.toLowerCase().contains("revert")) throw new ErroreDefinitivo(Breve(errore));
                        throw new Exception(Breve(errore));
                    }
                    int id = o.has("id") && !o.get("id").isJsonNull() ? o.get("id").getAsInt() : 0;
                    if (id < 0 || id >= ris.length) throw new Exception("id inatteso nella risposta");
                    ris[id] = o.has("result") ? o.get("result") : JsonNull.INSTANCE;
                }
                for (JsonElement r : ris) if (r == null) throw new Exception("risposta incompleta");
                return List.of(ris);
            }
        }

        /** Il messaggio di un nodo che rifiuta il tratto per i blocchi o i risultati, non per il limite di richieste. */
        static boolean DimensioneRifiutata(String messaggio) {
            if (messaggio == null) return false;
            String m = messaggio.toLowerCase();
            if (m.contains("429") || m.contains("rate") || m.contains("too many requests")) return false;
            return m.contains("range") || m.contains("too large") || m.contains("more than") || m.contains("results")
                    || m.contains("maximum") || m.contains("exceed") || m.contains("http 400") || m.contains("block");
        }

        /** Errore che un altro nodo ripeterebbe uguale (revert): non si riprova. */
        /**
         * Nessun nodo dell'elenco ha il metodo (lo hanno detto tutti nello stesso giro, vedi {@link #MetodoNonDisponibile}):
         * non e' un errore passeggero, e chi chiama puo' usare un ripiego (le ricevute del blocco su World).
         */
        static final class MetodoAssente extends Exception {
            MetodoAssente(String m) {
                super(m);
            }
        }

        static final class ErroreDefinitivo extends Exception {
            ErroreDefinitivo(String m) {
                super(m);
            }
        }

        private static String Breve(String s) {
            return s == null ? "" : (s.length() > 200 ? s.substring(0, 200) : s);
        }
    }

    //=====================================================================================================
    //=== SCANSIONE
    //=====================================================================================================

    /** Stato del wallet dopo un blocco: nonce e moneta della rete (se letti) e i saldi dei token letti. */
    record Stato(BigInteger nonce, BigInteger moneta, Map<String, BigInteger> token) {}

    /** Una scansione: tiene i token seguiti, quelli esclusi, i blocchi gia' letti e le righe prodotte. */
    static final class Scansione {
        private final Configurazione conf;
        private final Nodo nodo;
        private final String w;
        private final String parolaW;
        private final BooleanSupplier interrotto;
        private final Consumer<String> avanzamento;
        private final int idDocumento;

        final List<String> avvisi = new ArrayList<>();
        final JSONArray txlist = new JSONArray(), tokentx = new JSONArray(), tokennfttx = new JSONArray(),
                token1155tx = new JSONArray(), txlistinternal = new JSONArray();
        final Set<String> esclusi = new HashSet<>();
        final Set<String> conosciuti = new HashSet<>();
        final Set<String> nuovi = new LinkedHashSet<>();
        /** Blocchi in cui ogni token e' comparso nei log del wallet: i punti di taglio della ricerca da capo ({@link #CercaScoperti}). */
        final Map<String, java.util.TreeSet<Long>> comparsi = new HashMap<>();
        final Set<Long> elaborati = new HashSet<>();
        final Map<String, String[]> metadati = new HashMap<>();
        int letture = 0;
        /** Ricerca dei soli token ({@link #EseguiToken}): dei blocchi si leggono i log, non transazioni e moneta della rete. */
        private boolean soloToken = false;
        /**
         * Prima importazione del wallet su questa rete (D6): i saldi gia' presenti al primo blocco letto diventano un saldo iniziale
         * da classificare, invece che un avviso. Solo quando l'archivio non ha ancora movimenti del wallet su questa rete.
         */
        private boolean saldoIniziale = false;
        /** Moneta della rete ("") e token che hanno gia' la riga del saldo iniziale. */
        private final Set<String> saldiInizialiScritti = new HashSet<>();
        private long inizio, fine;
        private int ultimaDecina = -1;
        private String fase = "";
        /** Ultimo blocco letto in cui Multicall3 non esisteva (la chiamata ha risposto 0x), -1 se non e' mai successo. */
        private long senzaMulticallFinoA = -1;

        Scansione(Configurazione conf, Nodo nodo, String wallet, BooleanSupplier interrotto,
                Consumer<String> avanzamento, int idDocumento) {
            this.conf = conf;
            this.nodo = nodo;
            this.w = wallet.toLowerCase();
            this.parolaW = "0x" + Trans_XLayer.Parola(w);
            this.interrotto = interrotto;
            this.avanzamento = avanzamento;
            this.idDocumento = idDocumento;
        }

        /** Con {@code true} i saldi al primo blocco letto diventano il saldo iniziale (D6), vedi {@link #saldoIniziale}. */
        Scansione ConSaldoIniziale(boolean attivo) {
            this.saldoIniziale = attivo;
            return this;
        }

        private boolean Fermo() {
            return interrotto != null && interrotto.getAsBoolean();
        }

        private void log(String testo) {
            System.out.println(testo);
            stato(testo);
        }

        private void stato(String testo) {
            if (avanzamento != null) avanzamento.accept(testo);
        }

        private Esito Fine(boolean completo) {
            return new Esito(txlist, tokentx, tokennfttx, token1155tx, txlistinternal, avvisi, completo, letture,
                    elaborati.size());
        }

        /** Slot EIP-1967 dell'indirizzo del beacon di un proxy. */
        static final String SLOT_BEACON = "0xa3f0ad74e5423aebfd80d3ef4346578335a9a72aeaee59ff6cb3582b35133d50";
        /** Oltre queste richieste di log la lettura a tratti si ferma: nessun nodo accetta tratti ragionevoli. */
        static final int MASSIMO_RICHIESTE_LOG = 4000;

        /**
         * Un wallet contratto di cui si sa che i trasferimenti hanno sempre il wallet fra i topic dei log e che muove la
         * moneta della rete solo di rado (oggi il TradingSafe di ether.fi): se ne leggono i log al posto degli stati.
         */
        private boolean WalletContrattoNoto() {
            try {
                JsonArray p = new JsonArray();
                p.add(w);
                p.add(SLOT_BEACON);
                p.add("latest");
                return Trans_EtherFi.IsBeaconTradingSafe(nodo.chiama(Uso.STATO, "eth_getStorageAt", p).getAsString());
            } catch (Exception e) {
                return false;
            }
        }

        /**
         * Importazione di un wallet contratto dai log dei trasferimenti: da {@code bloccoDa} all'ultimo blocco, i
         * {@code Transfer} e i trasferimenti ERC-1155 da e verso il wallet, a tratti che si dividono finche' i nodi li
         * accettano. Le righe sono quelle di {@link #RigheLog}. Non vede la moneta della rete (nessun log): se il wallet ne
         * ha, lo dice in un avviso.
         */
        Esito EseguiPerLog(long bloccoDa) {
            String r = conf.rete();
            try {
                long ultimo = Long.decode(nodo.chiama(Uso.STATO, "eth_blockNumber", new JsonArray()).getAsString()) - 3;
                //Transazione singola (ImportaTransazioneSingola): solo fino al suo blocco
                ultimo = Importazioni.DeFi_LimitaBlocco(ultimo);
                if (bloccoDa > ultimo) {
                    log(r + " " + w + ": nessun blocco nuovo dopo il " + (bloccoDa - 1) + ".");
                    return Fine(true);
                }
                long da = Math.max(1, bloccoDa);
                fase = "Lettura dei log";
                inizio = da;
                fine = ultimo;
                log(r + " " + w + ": wallet contratto riconosciuto, lettura dei log dal blocco " + da + " al " + ultimo + ".");
                Map<String, JsonObject> unici = new TreeMap<>();
                String[][] eventi = {{TOPIC_TRANSFER}, {TOPIC_TRANSFER}, {TOPIC_TRANSFER_SINGLE, TOPIC_TRANSFER_BATCH},
                    {TOPIC_TRANSFER_SINGLE, TOPIC_TRANSFER_BATCH}};
                int[] posizioni = {1, 2, 2, 3};
                for (int k = 0; k < eventi.length; k++) {
                    if (!LogATratti(da, ultimo, eventi[k], posizioni[k], unici)) return Fine(false);
                }
                Map<String, List<JsonObject>> perTx = new LinkedHashMap<>();
                for (JsonObject l : unici.values()) perTx.computeIfAbsent(Testo(l, "transactionHash").toLowerCase(), k -> new ArrayList<>()).add(l);
                Map<Long, String> tempi = new HashMap<>();
                for (Map.Entry<String, List<JsonObject>> e : perTx.entrySet()) {
                    long b = Long.decode(Testo(e.getValue().get(0), "blockNumber"));
                    String ts = tempi.get(b);
                    if (ts == null) {
                        ts = e.getValue().get(0).has("blockTimestamp") && !e.getValue().get(0).get("blockTimestamp").isJsonNull()
                                ? String.valueOf(Long.decode(Testo(e.getValue().get(0), "blockTimestamp"))) : TempoBlocco(b);
                        tempi.put(b, ts);
                    }
                    elaborati.add(b);
                    Map<String, BigInteger> netto = new HashMap<>();
                    for (JsonObject l : e.getValue()) RigheLog(l, e.getKey(), b, ts, netto);
                }
                BigInteger eth = SaldoMoneta(ultimo);
                if (eth.signum() > 0) {
                    avvisi.add("Il wallet ha " + new java.math.BigDecimal(eth, 18).stripTrailingZeros().toPlainString() + " "
                            + MonetaRete() + " nativi: i trasferimenti della moneta della rete non si leggono dai log di un wallet "
                            + "contratto e non sono importati.");
                }
                log(r + " " + w + ": lettura finita, " + letture + " richieste di log, " + perTx.size() + " transazioni.");
                return Fine(true);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return Fine(false);
            } catch (Exception ex) {
                LoggerGC.ScriviErrore(ex);
                avvisi.add("Nodi pubblici di " + r + ": " + ex.getMessage());
                return Fine(false);
            }
        }

        /** Divide ({@code da}, {@code a}) a meta' finche' i nodi accettano il tratto. @return falso se interrotta */
        private boolean LogATratti(long da, long a, String[] eventi, int posizione, Map<String, JsonObject> unici) throws Exception {
            if (Fermo()) return false;
            if (letture > MASSIMO_RICHIESTE_LOG) {
                throw new Exception("troppe richieste di log: nessun nodo pubblico accetta tratti abbastanza lunghi");
            }
            JsonArray p = FiltroLog("0x" + Long.toHexString(da), "0x" + Long.toHexString(a), eventi, posizione);
            JsonElement r;
            try {
                letture++;
                r = nodo.chiama(Uso.LOG, "eth_getLogs", p);
            } catch (TroppoGrande e) {
                if (a <= da) throw e;
                long m = (da + a) >>> 1;
                return LogATratti(da, m, eventi, posizione, unici) && LogATratti(m + 1, a, eventi, posizione, unici);
            }
            for (JsonElement el : r.getAsJsonArray()) {
                JsonObject l = el.getAsJsonObject();
                if (l.has("removed") && !l.get("removed").isJsonNull() && l.get("removed").getAsBoolean()) continue;
                unici.put(String.format("%016x", Long.decode(Testo(l, "blockNumber"))) + String.format("%08x", Long.decode(Testo(l, "logIndex")))
                        + Testo(l, "transactionHash").toLowerCase(), l);
            }
            stato(fase + ": " + (fine > inizio ? (int) ((a - inizio) * 100 / (fine - inizio)) : 100) + "%");
            return true;
        }

        private String TempoBlocco(long b) throws Exception {
            JsonArray p = new JsonArray();
            p.add("0x" + Long.toHexString(b));
            p.add(false);
            return String.valueOf(Long.decode(Testo(nodo.chiama(Uso.STATO, "eth_getBlockByNumber", p).getAsJsonObject(), "timestamp")));
        }

        Esito Esegui(long bloccoDa, Set<String> tokenIniziali) {
            String r = conf.rete();
            try {
                stato(r + ": controllo del wallet sul nodo pubblico...");
                JsonArray par = new JsonArray();
                par.add(w);
                par.add("latest");
                String codice = nodo.chiama(Uso.STATO, "eth_getCode", par).getAsString();
                if (codice != null && codice.length() > 2 && WalletContrattoNoto()) {
                    return EseguiPerLog(bloccoDa);
                }
                //ZK Stack: un conto con codice manda da se' le sue transazioni e il nonce le conta (misurato su Abstract l'11/12/2026)
                if (codice != null && codice.length() > 2 && !conf.zkStack()) {
                    //Smart wallet (ERC-4337) o EOA con delega EIP-7702: le sue operazioni non muovono il nonce del
                    //conto, quindi la bisezione non le vedrebbe. Meglio rifiutare che importare una parte.
                    avvisi.add("Il wallet ha del codice (smart wallet o delega EIP-7702): la lettura dai nodi pubblici "
                            + "vede solo i conti normali, e importerebbe una parte dei movimenti.");
                    return Fine(false);
                }
                long ultimo = Long.decode(nodo.chiama(Uso.STATO, "eth_blockNumber", new JsonArray()).getAsString()) - 3;
                //Transazione singola (ImportaTransazioneSingola): solo fino al suo blocco
                ultimo = Importazioni.DeFi_LimitaBlocco(ultimo);
                if (bloccoDa > ultimo) {
                    log(r + " " + w + ": nessun blocco nuovo dopo il " + (bloccoDa - 1) + ".");
                    return Fine(true);
                }
                long da = Math.max(conf.bloccoIniziale(), bloccoDa - 1);
                if (bloccoDa > 1 && bloccoDa - 1 < conf.bloccoIniziale()) {
                    //Archivio che finisce prima del primo blocco letto dai nodi (Arbitrum Classic, OP prima di Bedrock): il tratto
                    //in mezzo non si legge, e non deve sparire senza dirlo
                    avvisi.add("I movimenti dal blocco " + bloccoDa + " al blocco " + conf.bloccoIniziale() + " non si leggono dai nodi "
                            + "pubblici di " + r + ": non importati.");
                }
                List<String> seguiti = new ArrayList<>(tokenIniziali);
                conosciuti.addAll(seguiti);
                log(r + " " + w + ": scansione dal blocco " + (da + 1) + " al " + ultimo + " (" + (ultimo - da)
                        + " blocchi), " + seguiti.size() + " token seguiti.");
                fase = "Scansione degli stati";
                if (!Bisezione(da, ultimo, true, seguiti)) return Fine(false);
                if (!CercaScoperti(da, ultimo)) return Fine(false);
                log(r + " " + w + ": scansione finita, " + letture + " letture dello stato, " + elaborati.size()
                        + " blocchi con movimenti, " + (txlist.length() + tokentx.length() + tokennfttx.length()
                        + token1155tx.length() + txlistinternal.length()) + " righe.");
                return Fine(true);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return Fine(false);
            } catch (Exception ex) {
                LoggerGC.ScriviErrore(ex);
                avvisi.add("Nodi pubblici di " + r + ": " + ex.getMessage());
                return Fine(false);
            }
        }

        /**
         * Solo i token {@code daCercare}, dal blocco 0 a {@code bloccoMassimo}, senza nonce ne' moneta della rete
         * ({@link #CercaToken}). I {@code noti} non si ricercano se compaiono nei log: i loro movimenti ci sono gia'.
         */
        Esito EseguiToken(long bloccoMassimo, List<String> daCercare, Set<String> noti) {
            String r = conf.rete();
            soloToken = true;
            try {
                long ultimo = Math.min(bloccoMassimo,
                        Long.decode(nodo.chiama(Uso.STATO, "eth_blockNumber", new JsonArray()).getAsString()) - 3);
                conosciuti.addAll(noti);
                conosciuti.addAll(daCercare);
                log(r + " " + w + ": ricerca di " + daCercare.size() + " token indicati fino al blocco " + ultimo + ".");
                fase = "Token indicati";
                if (!Bisezione(conf.bloccoIniziale(), ultimo, false, daCercare)) return Fine(false);
                if (!CercaScoperti(conf.bloccoIniziale(), ultimo)) return Fine(false);
                log(r + " " + w + ": ricerca finita, " + letture + " letture dello stato, " + elaborati.size()
                        + " blocchi con movimenti.");
                return Fine(true);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return Fine(false);
            } catch (Exception ex) {
                LoggerGC.ScriviErrore(ex);
                avvisi.add("Nodi pubblici di " + r + ": " + ex.getMessage());
                return Fine(false);
            }
        }

        /** Ricerca da capo su ({@code da}, {@code a}] dei token scoperti nei log. @return falso se interrotta o fermata */
        private boolean CercaScoperti(long da, long a) throws Exception {
            int giro = 0;
            while (!nuovi.isEmpty()) {
                if (++giro > MASSIMO_GIRI_TOKEN) {
                    avvisi.add("Troppi token nuovi scoperti di seguito: la ricerca dei loro movimenti si e' fermata "
                            + "al giro " + MASSIMO_GIRI_TOKEN + ".");
                    break;
                }
                List<String> lotto = new ArrayList<>(nuovi);
                nuovi.clear();
                log(conf.rete() + ": ricerca dei movimenti di " + lotto.size() + " token scoperti nei log (giro " + giro + ").");
                fase = "Token scoperti, giro " + giro;
                //Tagli ai blocchi dove questi token sono gia' comparsi: senza, un token entrato da terzi e uscito dal wallet ha
                //lo stesso saldo ai due estremi e la bisezione salterebbe l'entrata (visto su Linea l'11/12/2026)
                java.util.TreeSet<Long> tagli = new java.util.TreeSet<>();
                for (String t : lotto) tagli.addAll(comparsi.getOrDefault(t, new java.util.TreeSet<>()));
                if (!Bisezione(da, a, false, lotto, tagli)) return false;
            }
            return true;
        }

        /** Una bisezione completa su ({@code da}, {@code a}]. @return falso se interrotta o fermata */
        private boolean Bisezione(long da, long a, boolean base, List<String> token) throws Exception {
            return Bisezione(da, a, base, token, new java.util.TreeSet<>());
        }

        /**
         * Come {@link #Bisezione(long, long, boolean, List)}, ma divisa prima ai blocchi {@code tagli} (gia' elaborati): ogni
         * tratto fra due tagli si confronta da solo. Serve quando lo stato confrontato non cresce sempre (solo i saldi dei
         * token, senza nonce): un saldo uguale ai due estremi di un tratto lungo non vuol dire che nel mezzo non sia successo
         * nulla.
         */
        private boolean Bisezione(long da, long a, boolean base, List<String> token, java.util.SortedSet<Long> tagli) throws Exception {
            inizio = da;
            fine = a;
            ultimaDecina = -1;
            Stato sDa = LeggiStato(da, base, token);
            if (da == conf.bloccoIniziale() && saldoIniziale && !soloToken) {
                SaldoIniziale(da, sDa, base, token);
            } else if (base && da == conf.bloccoIniziale()) {
                AvvisoSaldoAllaGenesi(sDa);
            }
            long prec = da;
            Stato sPrec = sDa;
            for (long k : tagli.subSet(da + 1, a + 1)) {
                //Tratto (prec, k-1], poi il blocco k (elaborato: le sue righe ci sono gia') fa da nuovo estremo
                if (k - 1 > prec) {
                    Stato sPrima = LeggiStato(k - 1, base, token);
                    Dividi(prec, k - 1, sPrec, sPrima, base, token);
                }
                if (Fermo()) break;
                sPrec = LeggiStato(k, base, token);
                prec = k;
            }
            if (prec < a && !Fermo()) {
                Stato sA = LeggiStato(a, base, token);
                Dividi(prec, a, sPrec, sA, base, token);
            }
            if (Fermo()) {
                log(conf.rete() + ": scansione interrotta.");
                return false;
            }
            if (elaborati.size() > MASSIMO_BLOCCHI) {
                avvisi.add("Oltre " + MASSIMO_BLOCCHI + " blocchi con movimenti: il wallet e' troppo attivo per i nodi pubblici.");
                return false;
            }
            return true;
        }

        /**
         * Divide ({@code da}, {@code a}] finche' lo stato cambia, fino al singolo blocco, che si legge subito: un
         * token escluso li' (saldo che cambia da solo) non conta piu' nei confronti dei tratti che restano.
         */
        private void Dividi(long da, long a, Stato sDa, Stato sA, boolean base, List<String> token) throws Exception {
            if (Fermo() || elaborati.size() > MASSIMO_BLOCCHI) return;
            if (Uguali(sDa, sA, base, token)) {
                Coperto(a);
                return;
            }
            if (a - da == 1) {
                if (!elaborati.contains(a)) ElaboraBlocco(a, sDa, sA, base, token);
                Coperto(a);
                return;
            }
            long m = (da + a) >>> 1;
            Stato sM = LeggiStato(m, base, token);
            Dividi(da, m, sDa, sM, base, token);
            Dividi(m, a, sM, sA, base, token);
        }

        private boolean Uguali(Stato x, Stato y, boolean base, List<String> token) {
            if (base && (!x.nonce().equals(y.nonce()) || !x.moneta().equals(y.moneta()))) return false;
            for (String t : token) {
                if (esclusi.contains(t)) continue;
                if (!x.token().getOrDefault(t, BigInteger.ZERO).equals(y.token().getOrDefault(t, BigInteger.ZERO))) return false;
            }
            return true;
        }

        private void Coperto(long blocco) {
            int perc = fine > inizio ? (int) ((blocco - inizio) * 100 / (fine - inizio)) : 100;
            String testo = fase + ": " + perc + "% (blocco " + blocco + " di " + fine + "), " + letture + " letture, "
                    + elaborati.size() + " blocchi con movimenti";
            if (perc / 10 > ultimaDecina) {
                ultimaDecina = perc / 10;
                System.out.println(conf.rete() + ": " + testo);
            }
            stato(testo);
        }

        /** Stato dopo il blocco: nonce e moneta della rete se {@code base}, poi i saldi dei token. */
        Stato LeggiStato(long blocco, boolean base, List<String> token) throws Exception {
            letture++;
            String hex = "0x" + Long.toHexString(blocco);
            List<String[]> chiamate = new ArrayList<>();
            if (base) chiamate.add(new String[]{Trans_XLayer.MULTICALL3, Trans_XLayer.SEL_GET_ETH_BALANCE + Trans_XLayer.Parola(w)});
            for (String t : token) chiamate.add(new String[]{t, Trans_XLayer.SEL_BALANCE_OF + Trans_XLayer.Parola(w)});
            JsonObject call = new JsonObject();
            call.addProperty("to", Trans_XLayer.MULTICALL3);
            call.addProperty("data", Trans_XLayer.Aggregate3(chiamate));
            JsonArray pCall = new JsonArray();
            pCall.add(call);
            pCall.add(hex);
            List<BigInteger> valori = null;
            BigInteger nonce = BigInteger.ZERO;
            if (blocco > senzaMulticallFinoA) {
                if (base) {
                    JsonArray pNonce = new JsonArray();
                    pNonce.add(w);
                    pNonce.add(hex);
                    List<JsonElement> r = nodo.insieme(Uso.STATO, List.of("eth_getTransactionCount", "eth_call"), List.of(pNonce, pCall));
                    nonce = new BigInteger(r.get(0).getAsString().substring(2), 16);
                    valori = Trans_XLayer.DecodificaAggregate3(r.get(1).getAsString());
                } else {
                    valori = Trans_XLayer.DecodificaAggregate3(nodo.chiama(Uso.STATO, "eth_call", pCall).getAsString());
                }
                //Prima che Multicall3 esistesse (Ethereum: blocco 14.353.601) la chiamata restituisce 0x. Leggerla come
                //"tutto a zero" farebbe sembrare vuoto il wallet: i trasferimenti in entrata, che non cambiano il nonce,
                //non verrebbero visti. Da qui in giu' si legge direttamente, ed e' un confine che non si rimette in
                //discussione a ogni lettura
                if (valori.isEmpty() && !chiamate.isEmpty()) {
                    senzaMulticallFinoA = Math.max(senzaMulticallFinoA, blocco);
                    valori = null;
                }
            }
            if (valori == null) {
                BigInteger[] n = new BigInteger[1];
                valori = LettureDirette(hex, base, token, n);
                if (base) nonce = n[0];
            }
            while (valori.size() < chiamate.size()) valori.add(BigInteger.ZERO);
            int i = 0;
            BigInteger moneta = base ? valori.get(i++) : BigInteger.ZERO;
            Map<String, BigInteger> saldi = new HashMap<>();
            for (String t : token) saldi.put(t, valori.get(i++));
            return new Stato(nonce, moneta, saldi);
        }

        /**
         * Lo stato di un blocco senza Multicall3: nonce, moneta della rete e saldi dei token con chiamate dirette, in una
         * richiesta sola. Un token il cui {@code balanceOf} va in revert vale zero, come in {@code aggregate3} con
         * {@code allowFailure}: se il nodo rifiuta il lotto per un revert, si rifanno le chiamate una a una.
         *
         * @param nonce uscita: il nonce, se {@code base}
         * @return moneta della rete (se {@code base}) e poi i token, nell'ordine di {@code token}
         */
        private List<BigInteger> LettureDirette(String hex, boolean base, List<String> token, BigInteger[] nonce) throws Exception {
            List<String> metodi = new ArrayList<>();
            List<JsonArray> par = new ArrayList<>();
            if (base) {
                JsonArray pNonce = new JsonArray();
                pNonce.add(w);
                pNonce.add(hex);
                metodi.add("eth_getTransactionCount");
                par.add(pNonce);
                JsonArray pSaldo = new JsonArray();
                pSaldo.add(w);
                pSaldo.add(hex);
                metodi.add("eth_getBalance");
                par.add(pSaldo);
            }
            for (String t : token) {
                metodi.add("eth_call");
                par.add(ChiamataSaldo(t, hex));
            }
            List<JsonElement> r;
            try {
                r = nodo.insieme(Uso.STATO, metodi, par);
            } catch (NodiPubblici.ErroreDefinitivo e) {
                r = new ArrayList<>();
                for (int i = 0; i < metodi.size(); i++) {
                    try {
                        r.add(nodo.chiama(Uso.STATO, metodi.get(i), par.get(i)));
                    } catch (NodiPubblici.ErroreDefinitivo ex) {
                        r.add(new com.google.gson.JsonPrimitive("0x"));
                    }
                }
            }
            List<BigInteger> valori = new ArrayList<>();
            int i = 0;
            if (base) {
                nonce[0] = ValoreDiretto(r.get(i++));
                valori.add(ValoreDiretto(r.get(i++)));
            }
            while (i < r.size()) valori.add(ValoreDiretto(r.get(i++)));
            return valori;
        }

        private JsonArray ChiamataSaldo(String token, String hex) {
            JsonObject call = new JsonObject();
            call.addProperty("to", token);
            call.addProperty("data", "0x" + Trans_XLayer.SEL_BALANCE_OF + Trans_XLayer.Parola(w));
            JsonArray p = new JsonArray();
            p.add(call);
            p.add(hex);
            return p;
        }

        /** Un numero esadecimale di risposta; {@code 0x} (contratto senza codice a quel blocco) vale zero. */
        private static BigInteger ValoreDiretto(JsonElement e) {
            String s = e == null || e.isJsonNull() ? "" : e.getAsString();
            if (s.length() <= 2) return BigInteger.ZERO;
            return new BigInteger(s.substring(2, Math.min(s.length(), 66)), 16);
        }

        //---------------------------------------------------------------------------------------------------
        //--- LETTURA DI UN BLOCCO CAMBIATO
        //---------------------------------------------------------------------------------------------------

        /** Legge il blocco in cui lo stato e' cambiato e ne scrive le righe. */
        void ElaboraBlocco(long b, Stato prima, Stato dopo, boolean base, List<String> token) throws Exception {
            elaborati.add(b);
            String hex = "0x" + Long.toHexString(b);
            stato(fase + ": lettura del blocco " + b);
            JsonArray pBlocco = new JsonArray();
            pBlocco.add(hex);
            pBlocco.add(true);
            JsonObject blk = nodo.chiama(Uso.STATO, "eth_getBlockByNumber", pBlocco).getAsJsonObject();
            long ts = Long.decode(Testo(blk, "timestamp"));
            String tsTesto = String.valueOf(ts);
            Map<String, JsonObject> txBlocco = new LinkedHashMap<>();
            List<JsonObject> rilevanti = new ArrayList<>();
            boolean conSistema = !conf.nodiSistema().isEmpty();
            for (JsonElement el : blk.getAsJsonArray("transactions")) {
                JsonObject tx = el.getAsJsonObject();
                //HyperEVM: le transazioni di sistema si leggono solo dall'elenco ufficiale (TransazioniDiSistema). Alcuni nodi le
                //mettono anche nel blocco, gas a zero e un hash diverso da quello ufficiale, e drpc a volte si' e a volte no
                //(misurato l'11/12/2026): una lettura che dipende dal nodo darebbe hash diversi a ogni importazione
                if (conSistema && DiSistema(tx)) continue;
                String hash = Testo(tx, "hash").toLowerCase();
                txBlocco.put(hash, tx);
                String da = Testo(tx, "from").toLowerCase(), a = Testo(tx, "to").toLowerCase();
                if (!soloToken && (da.equals(w) || (a.equals(w) && Esadecimale(Testo(tx, "value")).signum() > 0))) rilevanti.add(tx);
            }

            //Log del wallet nel blocco: Transfer (ERC-20 ed ERC-721) da e verso, TransferSingle/Batch da e verso
            //e Deposit/Withdrawal del token avvolto, che avvolgendo e svolgendo non emette Transfer
            List<String> metodiLog = new ArrayList<>(List.of("eth_getLogs", "eth_getLogs", "eth_getLogs", "eth_getLogs"));
            List<JsonArray> filtriLog = new ArrayList<>(List.of(FiltroLog(hex, new String[]{TOPIC_TRANSFER}, 1),
                    FiltroLog(hex, new String[]{TOPIC_TRANSFER}, 2),
                    FiltroLog(hex, new String[]{TOPIC_TRANSFER_SINGLE, TOPIC_TRANSFER_BATCH}, 2),
                    FiltroLog(hex, new String[]{TOPIC_TRANSFER_SINGLE, TOPIC_TRANSFER_BATCH}, 3)));
            if (!conf.tokenAvvolti().isEmpty()) {
                JsonArray f = FiltroLog(hex, new String[]{TOPIC_DEPOSITO_AVVOLTO, TOPIC_PRELIEVO_AVVOLTO}, 1);
                JsonArray indirizzi = new JsonArray();
                conf.tokenAvvolti().forEach(indirizzi::add);
                f.get(0).getAsJsonObject().add("address", indirizzi);
                metodiLog.add("eth_getLogs");
                filtriLog.add(f);
            }
            List<JsonElement> risLog = nodo.insieme(Uso.LOG, metodiLog, filtriLog);
            Map<String, JsonObject> logs = new TreeMap<>();
            for (JsonElement lista : risLog) {
                for (JsonElement el : lista.getAsJsonArray()) {
                    JsonObject l = el.getAsJsonObject();
                    if (l.has("removed") && l.get("removed").getAsBoolean()) continue;
                    //HyperEVM: i log delle transazioni di sistema (che non stanno fra quelle tenute del blocco) arrivano da
                    //TransazioniDiSistema, con l'hash ufficiale
                    if (conSistema && !txBlocco.containsKey(Testo(l, "transactionHash").toLowerCase())) continue;
                    long idx = Long.decode(Testo(l, "logIndex"));
                    logs.put(String.format("%08d", idx), l);
                }
            }

            //Ricevute delle transazioni del wallet e dei trasferimenti diretti verso il wallet
            Map<String, JsonObject> ricevute = new HashMap<>();
            if (!rilevanti.isEmpty()) {
                List<String> metodi = new ArrayList<>();
                List<JsonArray> par = new ArrayList<>();
                for (JsonObject tx : rilevanti) {
                    metodi.add("eth_getTransactionReceipt");
                    JsonArray p = new JsonArray();
                    p.add(Testo(tx, "hash"));
                    par.add(p);
                }
                List<JsonElement> r = nodo.insieme(Uso.STATO, metodi, par);
                for (int i = 0; i < r.size(); i++) {
                    if (r.get(i).isJsonObject()) ricevute.put(Testo(rilevanti.get(i), "hash").toLowerCase(), r.get(i).getAsJsonObject());
                }
            }

            //Righe "txlist" e conto della moneta della rete spiegata dalle transazioni
            BigInteger spiegato = BigInteger.ZERO;
            Set<String> candidati = new LinkedHashSet<>();
            for (JsonObject tx : rilevanti) {
                String hash = Testo(tx, "hash").toLowerCase();
                JsonObject ric = ricevute.get(hash);
                if (ric == null) throw new Exception("ricevuta mancante per una transazione del blocco " + b);
                boolean ok = "0x1".equals(Testo(ric, "status"));
                String da = Testo(tx, "from").toLowerCase(), a = Testo(tx, "to").toLowerCase();
                BigInteger valore = Esadecimale(Testo(tx, "value"));
                BigInteger gasUsato = Esadecimale(Testo(ric, "gasUsed"));
                BigInteger prezzoGas = Esadecimale(Testo(ric, "effectiveGasPrice"));
                BigInteger commissione = conf.zkStack() ? CommissioneZk(ric, da) : Commissione(ric);
                JSONObject riga = new JSONObject();
                riga.put("hash", hash);
                riga.put("blockNumber", String.valueOf(b));
                riga.put("timeStamp", tsTesto);
                riga.put("from", da);
                riga.put("to", a);
                riga.put("value", valore.toString());
                riga.put("isError", ok ? "0" : "1");
                riga.put("txreceipt_status", ok ? "1" : "0");
                riga.put("gasUsed", gasUsato.toString());
                riga.put("gasPrice", prezzoGas.toString());
                //Commissione intera, quota L1 compresa: sulle reti OP-stack gasUsed x gasPrice ne e' solo una parte
                riga.put("commissioneWei", commissione.toString());
                riga.put("functionName", "");
                riga.put("contractAddress", Testo(ric, "contractAddress").toLowerCase());
                txlist.put(riga);
                if (da.equals(w)) {
                    spiegato = spiegato.subtract(commissione);
                    if (ok && !a.equals(w)) spiegato = spiegato.subtract(valore);
                    if (ok) candidati.add(hash);
                } else if (ok) {
                    spiegato = spiegato.add(valore);
                }
            }

            //ZK Stack: l'ETH interno dai Transfer del contratto dell'ETH, senza tracce
            if (conf.zkStack() && !soloToken) spiegato = spiegato.add(InterneZk(b, tsTesto, logs.values(), rilevanti));

            //Righe dei token dai log, e movimento netto di ogni token nel blocco
            Map<String, BigInteger> nettoToken = new HashMap<>();
            for (JsonObject l : logs.values()) {
                String hash = Testo(l, "transactionHash").toLowerCase();
                candidati.add(hash);
                RigheLog(l, hash, b, tsTesto, nettoToken);
            }

            //HyperEVM: HYPE e token arrivati da HyperCore sono transazioni di sistema, che non stanno fra le transazioni del
            //blocco e i cui log non escono da eth_getLogs (misurato il 10/12/2026)
            List<JsonObject> sistema = new ArrayList<>();
            if (!conf.nodiSistema().isEmpty()) {
                spiegato = spiegato.add(TransazioniDiSistema(b, hex, tsTesto, nettoToken, sistema, prima, dopo, token));
            }

            //Moneta della rete: quello che le transazioni non spiegano e' ETH interno. Nella ricerca dei soli token il
            //blocco sta prima dell'ultimo importato: se la moneta e' cambiata, e' gia' nell'archivio
            if (!soloToken) {
                BigInteger delta;
                if (base) {
                    delta = dopo.moneta().subtract(prima.moneta());
                } else {
                    delta = SaldoMoneta(b).subtract(SaldoMoneta(b - 1));
                }
                BigInteger residuo = delta.subtract(spiegato);
                if (residuo.signum() != 0 && base) {
                    //Un nodo sotto carico puo' rispondere a una lettura storica con lo stato attuale (HyperEVM, misurato l'11/12/2026:
                    //un saldo che compare e sparisce in due blocchi di fila). Prima di cercare moneta interna si rileggono i due saldi
                    //con eth_getBalance, un'altra strada sul nodo: se non torna col residuo, vale la rilettura
                    BigInteger riletto = SaldoMoneta(b).subtract(SaldoMoneta(b - 1));
                    if (!riletto.equals(delta)) {
                        //Due letture diverse: una terza, di nuovo dallo stato, decide. Vale solo un valore su cui due letture
                        //concordano; se tutte e tre sono diverse il wallet non si importa (meglio niente che una riga sbagliata)
                        BigInteger terza = LeggiStato(b, true, List.of()).moneta().subtract(LeggiStato(b - 1, true, List.of()).moneta());
                        LoggerGC.logInfo("Nodo pubblico " + conf.rete() + ", blocco " + b + ": saldo della moneta riletto (" + delta + ", "
                                + riletto + ", " + terza + ")");
                        if (terza.equals(riletto)) {
                            residuo = riletto.subtract(spiegato);
                        } else if (!terza.equals(delta)) {
                            throw new Exception("blocco " + b + ": il nodo da' un saldo diverso a ogni lettura");
                        }
                    }
                }
                if (residuo.signum() != 0) Interne(b, tsTesto, residuo, candidati, txBlocco);
            }

            //Token: un saldo che cambia senza trasferimenti non si puo' seguire con la bisezione
            for (String t : token) {
                if (esclusi.contains(t)) continue;
                BigInteger d = dopo.token().getOrDefault(t, BigInteger.ZERO).subtract(prima.token().getOrDefault(t, BigInteger.ZERO));
                if (d.signum() == 0) continue;
                BigInteger n = nettoToken.get(t);
                if (n == null || !n.equals(d)) {
                    //Prima di escludere il token o di dare l'avviso, i due saldi riletti uno per uno (vedi la moneta della rete sopra)
                    BigInteger riletto = SaldoTokenDiretto(t, b).subtract(SaldoTokenDiretto(t, b - 1));
                    if (!riletto.equals(d)) {
                        LoggerGC.logInfo("Nodo pubblico " + conf.rete() + ", blocco " + b + ": saldo di " + t + " riletto (" + d + " -> " + riletto + ")");
                        d = riletto;
                        if (d.signum() == 0 && n == null) continue;
                    }
                }
                if (n == null) {
                    esclusi.add(t);
                    avvisi.add("Il saldo del token " + Simbolo(t) + " (" + t + ") cambia senza trasferimenti (interessi o "
                            + "ribasamento, blocco " + b + "): da li' in poi i suoi movimenti si leggono solo dove il wallet "
                            + "fa altre operazioni.");
                } else if (!n.equals(d)) {
                    avvisi.add("Blocco " + b + ", token " + Simbolo(t) + ": i trasferimenti (" + n + ") non spiegano il cambio "
                            + "di saldo (" + d + ").");
                }
            }
            List<JsonObject> transazioni = new ArrayList<>(rilevanti);
            transazioni.addAll(sistema);
            DocumentiFonte.AggiungiAllaSessione(idDocumento, "Nodo pubblico " + conf.rete(), "blocco " + b,
                    Documento(b, ts, transazioni, ricevute, logs.values()));
        }

        /** Una transazione di sistema di HyperEVM messa nel blocco da un nodo: gas a prezzo zero, che nessun utente paga. */
        static boolean DiSistema(JsonObject tx) {
            return tx.has("gasPrice") && !tx.get("gasPrice").isJsonNull() && Esadecimale(Testo(tx, "gasPrice")).signum() == 0;
        }

        /** Quanto del cambio di saldo del token nel blocco i trasferimenti letti finora non spiegano, {@code null} se non e' seguito. */
        private static BigInteger NonSpiegato(String t, Map<String, BigInteger> nettoToken, Stato prima, Stato dopo, List<String> token) {
            if (prima == null || dopo == null || token == null || !token.contains(t)) return null;
            BigInteger d = dopo.token().getOrDefault(t, BigInteger.ZERO).subtract(prima.token().getOrDefault(t, BigInteger.ZERO));
            return d.subtract(nettoToken.getOrDefault(t, BigInteger.ZERO));
        }

        /**
         * Il token che una transazione di sistema {@code transfer(wallet, quantita)} sul contratto {@code chiamato} ha portato al
         * wallet (vedi {@link #TransazioniDiSistema}), {@code null} se non si individua.
         */
        private String TokenDiSistema(long b, String hex, String chiamato, BigInteger quantita, Map<String, BigInteger> nettoToken,
                Stato prima, Stato dopo, List<String> token) throws Exception {
            BigInteger d = NonSpiegato(chiamato, nettoToken, prima, dopo, token);
            if (d != null) {
                if (d.equals(quantita)) return chiamato;
            } else {
                //Contratto non seguito: il suo saldo nel wallet prima e dopo il blocco (un contratto che non e' un token
                //risponde 0x o va in revert, e vale zero)
                BigInteger dopoB, primaB;
                try {
                    dopoB = ValoreDiretto(nodo.chiama(Uso.STATO, "eth_call", ChiamataSaldo(chiamato, hex)));
                    primaB = ValoreDiretto(nodo.chiama(Uso.STATO, "eth_call", ChiamataSaldo(chiamato, "0x" + Long.toHexString(b - 1))));
                } catch (NodiPubblici.ErroreDefinitivo e) {
                    dopoB = primaB = BigInteger.ZERO;
                }
                if (dopoB.subtract(primaB).equals(quantita)) return chiamato;
            }
            //Contratto intermedio: il token seguito che cresce proprio di quella quantita' senza un trasferimento che lo spieghi
            String trovato = null;
            for (String t : token == null ? List.<String>of() : token) {
                if (t.equals(chiamato) || esclusi.contains(t)) continue;
                BigInteger n = NonSpiegato(t, nettoToken, prima, dopo, token);
                if (n != null && n.equals(quantita)) {
                    if (trovato != null) return null; //due candidati: non si sceglie a caso
                    trovato = t;
                }
            }
            return trovato;
        }

        /** {@code transfer(address,uint256)}: 4 byte di selettore e due parole. */
        private static final String SEL_TRANSFER = "a9059cbb";

        /**
         * Le transazioni di sistema del blocco che portano qualcosa al wallet (HyperEVM): HYPE con un valore verso il wallet,
         * un token con una chiamata {@code transfer(wallet, quantita)}. Il mittente e' l'indirizzo di sistema di HyperCore
         * ({@code 0x2222...} per HYPE, {@code 0x20...} per i token). Nella direzione opposta il wallet manda lui una
         * transazione normale a quell'indirizzo, gia' letta fra quelle del blocco.
         * <p>Il contratto chiamato non sempre e' il token: per l'USDC il sistema chiama un contratto intermedio
         * ({@code 0x6b9e...}), che gira al wallet l'USDC vero (misurato l'11/12/2026), e i log delle transazioni di sistema non si
         * leggono con l'hash ufficiale. Il token e' quello il cui saldo nel wallet cresce davvero della quantita': il contratto
         * chiamato se il suo saldo cresce, altrimenti il token seguito che cresce di quella quantita' senza un trasferimento
         * che lo spieghi. Se nessuno torna, un avviso e nessuna riga: meglio niente che un token sbagliato.
         *
         * @return la moneta della rete entrata con le transazioni di sistema
         */
        private BigInteger TransazioniDiSistema(long b, String hex, String ts, Map<String, BigInteger> nettoToken,
                List<JsonObject> documento, Stato prima, Stato dopo, List<String> token) throws Exception {
            JsonArray p = new JsonArray();
            p.add(hex);
            JsonElement r = nodo.chiama(Uso.SISTEMA, "eth_getSystemTxsByBlockNumber", p);
            BigInteger moneta = BigInteger.ZERO;
            for (JsonElement el : r != null && r.isJsonArray() ? r.getAsJsonArray() : new JsonArray()) {
                if (!el.isJsonObject()) continue;
                JsonObject tx = el.getAsJsonObject();
                String hash = Testo(tx, "hash").toLowerCase(), da = Testo(tx, "from").toLowerCase(), a = Testo(tx, "to").toLowerCase();
                BigInteger valore = Esadecimale(Testo(tx, "value"));
                String input = Testo(tx, "input").toLowerCase();
                boolean riguarda = false;
                if (!soloToken && a.equals(w) && valore.signum() > 0) {
                    JSONObject riga = new JSONObject();
                    riga.put("hash", hash);
                    riga.put("blockNumber", String.valueOf(b));
                    riga.put("timeStamp", ts);
                    riga.put("from", da);
                    riga.put("to", a);
                    riga.put("value", valore.toString());
                    riga.put("isError", "0");
                    riga.put("txreceipt_status", "1");
                    riga.put("gasUsed", "0");
                    riga.put("gasPrice", "0");
                    riga.put("commissioneWei", "0");
                    riga.put("functionName", "");
                    riga.put("contractAddress", "");
                    txlist.put(riga);
                    moneta = moneta.add(valore);
                    riguarda = true;
                }
                if (input.startsWith("0x" + SEL_TRANSFER) && input.length() >= 10 + 128
                        && ("0x" + input.substring(10 + 24, 10 + 64)).equals(w) && a.matches("0x[0-9a-f]{40}")) {
                    BigInteger quantita = new BigInteger(input.substring(10 + 64, 10 + 128), 16);
                    riguarda = true;
                    String contratto = TokenDiSistema(b, hex, a, quantita, nettoToken, prima, dopo, token);
                    if (contratto == null) {
                        avvisi.add("Blocco " + b + ": la transazione di sistema " + hash + " porta al wallet " + quantita
                                + " unita' di un token che non si riesce a individuare (contratto chiamato " + a + "): non importata.");
                        documento.add(tx);
                        continue;
                    }
                    String[] m = Metadati(contratto);
                    Scoperto(contratto, b);
                    //Mittente: chi ha girato il token al wallet, il contratto chiamato se non e' il token stesso
                    JSONObject riga = RigaToken(hash, b, ts, contratto.equals(a) ? da : a, w, contratto, m);
                    riga.put("value", quantita.toString());
                    riga.put("tokenDecimal", m[2]);
                    tokentx.put(riga);
                    nettoToken.merge(contratto, quantita, BigInteger::add);
                }
                if (riguarda) documento.add(tx);
            }
            return moneta;
        }

        /**
         * Commissione pagata: gas L2 al prezzo effettivo, piu' la quota L1 e la quota operatore se la ricevuta le ha. Misurato
         * sul saldo del mittente (Mantle, 11/12/2026): la quota operatore e' gasUsed x scalare / 1e6 con Isthmus e gasUsed x
         * scalare x 100 con Jovian, che si riconosce dal campo {@code daFootprintGasScalar}. Mantle v2 (ricevute con
         * {@code tokenRatio} e senza quota operatore, dal 2024 al blocco 94,3M) scrive la {@code l1Fee} ma non la fa pagare a
         * parte: e' gia' nel gas. Contarla dava commissioni piu' alte fino al 30%.
         */
        static BigInteger Commissione(JsonObject ric) {
            BigInteger gas = Esadecimale(Testo(ric, "gasUsed"));
            BigInteger c = gas.multiply(Esadecimale(Testo(ric, "effectiveGasPrice")));
            boolean operatore = ric.has("operatorFeeScalar") || ric.has("operatorFeeConstant");
            if (!ric.has("tokenRatio") || operatore) c = c.add(Esadecimale(Testo(ric, "l1Fee")));
            if (operatore) {
                BigInteger scalare = Esadecimale(Testo(ric, "operatorFeeScalar"));
                BigInteger quota = ric.has("daFootprintGasScalar") ? gas.multiply(scalare).multiply(BigInteger.valueOf(100))
                        : gas.multiply(scalare).divide(BigInteger.valueOf(1_000_000));
                c = c.add(quota).add(Esadecimale(Testo(ric, "operatorFeeConstant")));
            }
            return c;
        }

        /**
         * Commissione su ZK Stack: quello che il mittente manda al bootloader nel contratto dell'ETH, meno il rimborso del gas non
         * usato. Con un paymaster il mittente non manda niente: zero, anche se la ricevuta ha gas e prezzo (misurato su Abstract
         * l'11/12/2026, una transazione su otto degli Abstract Global Wallet).
         */
        static BigInteger CommissioneZk(JsonObject ric, String mittente) {
            BigInteger pagato = BigInteger.ZERO;
            if (!ric.has("logs") || !ric.get("logs").isJsonArray()) return Commissione(ric);
            String m = mittente.toLowerCase();
            for (JsonElement el : ric.getAsJsonArray("logs")) {
                JsonObject l = el.getAsJsonObject();
                String[] t = TransferEthZk(l);
                if (t == null) continue;
                if (t[0].equals(m) && t[1].equals(BOOTLOADER_ZK)) pagato = pagato.add(new BigInteger(t[2]));
                else if (t[0].equals(BOOTLOADER_ZK) && t[1].equals(m)) pagato = pagato.subtract(new BigInteger(t[2]));
            }
            return pagato;
        }

        /** Il contratto dell'ETH e il bootloader di ZK Stack (contratti di sistema, uguali su tutte le reti ZK Stack). */
        static final String ETH_ZK = "0x000000000000000000000000000000000000800a";
        static final String BOOTLOADER_ZK = "0x0000000000000000000000000000000000008001";

        /** {da, a, valore} di un Transfer del contratto dell'ETH di ZK Stack, {@code null} per ogni altro log. */
        private static String[] TransferEthZk(JsonObject l) {
            if (!ETH_ZK.equalsIgnoreCase(Testo(l, "address"))) return null;
            JsonArray tp = l.getAsJsonArray("topics");
            if (tp == null || tp.size() < 3 || !TOPIC_TRANSFER.equalsIgnoreCase(tp.get(0).getAsString())) return null;
            return new String[]{Trans_XLayer.Indirizzo(tp.get(1).getAsString()), Trans_XLayer.Indirizzo(tp.get(2).getAsString()),
                    Esadecimale(Testo(l, "data")).toString()};
        }

        /**
         * L'ETH interno di un blocco su ZK Stack: ogni Transfer del contratto dell'ETH da o verso il wallet che non e' la commissione
         * (verso il bootloader e il suo rimborso) ne' il valore di una transazione del blocco gia' contata, diventa una riga
         * interna. Il contratto registra ogni spostamento di ETH, anche dentro le chiamate: le tracce non servono.
         *
         * @return l'ETH netto entrato nel wallet con queste righe
         */
        private BigInteger InterneZk(long b, String ts, java.util.Collection<JsonObject> logs, List<JsonObject> rilevanti) {
            //Il valore di ogni transazione del wallet o verso il wallet e' gia' contato: il suo Transfer si salta, una volta
            Map<String, String> valoreGiaContato = new HashMap<>();
            for (JsonObject tx : rilevanti) {
                BigInteger v = Esadecimale(Testo(tx, "value"));
                if (v.signum() > 0) valoreGiaContato.put(Testo(tx, "hash").toLowerCase(),
                        Testo(tx, "from").toLowerCase() + ">" + Testo(tx, "to").toLowerCase() + ">" + v);
            }
            BigInteger netto = BigInteger.ZERO;
            for (JsonObject l : logs) {
                String[] t = TransferEthZk(l);
                if (t == null || (!t[0].equals(w) && !t[1].equals(w)) || t[0].equals(t[1])) continue;
                if (t[1].equals(BOOTLOADER_ZK) || t[0].equals(BOOTLOADER_ZK)) continue;
                String hash = Testo(l, "transactionHash").toLowerCase();
                if ((t[0] + ">" + t[1] + ">" + t[2]).equals(valoreGiaContato.get(hash))) {
                    valoreGiaContato.remove(hash);
                    continue;
                }
                BigInteger v = new BigInteger(t[2]);
                txlistinternal.put(RigaInterna(hash, b, ts, t[0], t[1], v));
                netto = t[1].equals(w) ? netto.add(v) : netto.subtract(v);
            }
            return netto;
        }

        private JsonArray FiltroLog(String hex, String[] eventi, int posizioneWallet) {
            return FiltroLog(hex, hex, eventi, posizioneWallet);
        }

        private JsonArray FiltroLog(String da, String a, String[] eventi, int posizioneWallet) {
            JsonObject f = new JsonObject();
            f.addProperty("fromBlock", da);
            f.addProperty("toBlock", a);
            JsonArray topics = new JsonArray();
            JsonArray ev = new JsonArray();
            for (String e : eventi) ev.add(e);
            topics.add(ev);
            for (int i = 1; i < posizioneWallet; i++) topics.add(JsonNull.INSTANCE);
            topics.add(parolaW);
            f.add("topics", topics);
            JsonArray p = new JsonArray();
            p.add(f);
            return p;
        }

        /** Le righe di un log di trasferimento che riguarda il wallet. */
        private void RigheLog(JsonObject l, String hash, long b, String ts, Map<String, BigInteger> nettoToken) throws Exception {
            JsonArray tp = l.getAsJsonArray("topics");
            if (tp == null || tp.size() == 0) return;
            String evento = tp.get(0).getAsString().toLowerCase();
            String contratto = Testo(l, "address").toLowerCase();
            if (conf.contrattiIgnorati().contains(contratto)) return;
            String dati = Testo(l, "data");
            if (evento.equals(TOPIC_TRANSFER) && tp.size() >= 3) {
                String da = Trans_XLayer.Indirizzo(tp.get(1).getAsString()), a = Trans_XLayer.Indirizzo(tp.get(2).getAsString());
                //Un trasferimento del wallet a se stesso non sposta nulla
                if (da.equals(w) && a.equals(w)) return;
                String[] m = Metadati(contratto);
                Scoperto(contratto, b);
                JSONObject riga = RigaToken(hash, b, ts, da, a, contratto, m);
                if (tp.size() >= 4) {
                    //ERC-721: l'id e' il quarto topic, ogni trasferimento sposta un pezzo
                    riga.put("tokenID", new BigInteger(Trans_XLayer.Parola(tp.get(3).getAsString()), 16).toString());
                    riga.put("value", "1");
                    tokennfttx.put(riga);
                    nettoToken.merge(contratto, a.equals(w) ? BigInteger.ONE : BigInteger.ONE.negate(), BigInteger::add);
                } else {
                    BigInteger valore = Trans_XLayer.ParolaDati(dati, 0);
                    riga.put("value", valore.toString());
                    riga.put("tokenDecimal", m[2]);
                    tokentx.put(riga);
                    nettoToken.merge(contratto, a.equals(w) ? valore : valore.negate(), BigInteger::add);
                }
            } else if ((evento.equals(TOPIC_DEPOSITO_AVVOLTO) || evento.equals(TOPIC_PRELIEVO_AVVOLTO)) && tp.size() == 2
                    && conf.tokenAvvolti().contains(contratto) && Trans_XLayer.Indirizzo(tp.get(1).getAsString()).equals(w)) {
                //Come un Transfer fra il contratto e il wallet: e' cosi' che gli explorer lo mostravano
                boolean entrata = evento.equals(TOPIC_DEPOSITO_AVVOLTO);
                String[] m = Metadati(contratto);
                BigInteger valore = Trans_XLayer.ParolaDati(dati, 0);
                JSONObject riga = RigaToken(hash, b, ts, entrata ? contratto : w, entrata ? w : contratto, contratto, m);
                riga.put("value", valore.toString());
                riga.put("tokenDecimal", m[2]);
                tokentx.put(riga);
                nettoToken.merge(contratto, entrata ? valore : valore.negate(), BigInteger::add);
            } else if ((evento.equals(TOPIC_TRANSFER_SINGLE) || evento.equals(TOPIC_TRANSFER_BATCH)) && tp.size() >= 4) {
                String da = Trans_XLayer.Indirizzo(tp.get(2).getAsString()), a = Trans_XLayer.Indirizzo(tp.get(3).getAsString());
                if (da.equals(w) && a.equals(w)) return;
                String[] m = Metadati(contratto);
                List<BigInteger[]> pezzi = new ArrayList<>();
                if (evento.equals(TOPIC_TRANSFER_SINGLE)) {
                    pezzi.add(new BigInteger[]{Trans_XLayer.ParolaDati(dati, 0), Trans_XLayer.ParolaDati(dati, 1)});
                } else {
                    pezzi.addAll(Lotto1155(dati));
                }
                for (BigInteger[] p : pezzi) {
                    //Come Etherscan: una riga per id, quantita' in tokenValue, niente tokenDecimal
                    JSONObject riga = RigaToken(hash, b, ts, da, a, contratto, m);
                    riga.put("tokenID", p[0].toString());
                    riga.put("tokenValue", p[1].toString());
                    token1155tx.put(riga);
                }
            }
        }

        private JSONObject RigaToken(String hash, long b, String ts, String da, String a, String contratto, String[] m) {
            JSONObject riga = new JSONObject();
            riga.put("hash", hash);
            riga.put("blockNumber", String.valueOf(b));
            riga.put("timeStamp", ts);
            riga.put("from", da);
            riga.put("to", a);
            riga.put("contractAddress", contratto);
            riga.put("tokenName", m[0]);
            riga.put("tokenSymbol", m[1]);
            return riga;
        }

        /** Un token visto nei log al blocco {@code b}: se non era ancora seguito va cercato da capo su tutto il tratto. */
        private void Scoperto(String contratto, long b) {
            comparsi.computeIfAbsent(contratto, k -> new java.util.TreeSet<>()).add(b);
            if (conosciuti.add(contratto)) nuovi.add(contratto);
        }

        /** Saldo di un token dopo un blocco, con una chiamata diretta (un revert o un contratto che non c'e' valgono zero). */
        private BigInteger SaldoTokenDiretto(String token, long blocco) throws Exception {
            try {
                return ValoreDiretto(nodo.chiama(Uso.STATO, "eth_call", ChiamataSaldo(token, "0x" + Long.toHexString(blocco))));
            } catch (NodiPubblici.ErroreDefinitivo e) {
                return BigInteger.ZERO;
            }
        }

        /** Saldo della moneta della rete dopo un blocco. */
        private BigInteger SaldoMoneta(long blocco) throws Exception {
            JsonArray p = new JsonArray();
            p.add(w);
            p.add("0x" + Long.toHexString(blocco));
            return Esadecimale(nodo.chiama(Uso.STATO, "eth_getBalance", p).getAsString());
        }

        /**
         * La moneta della rete entrata o uscita nel blocco senza una transazione che la porti: ETH interno. Con una
         * sola transazione candidata la differenza e' sua, esatta. Con piu' candidate (o nessuna, e allora si cercano
         * nelle ricevute del blocco quelle che nominano il wallet) si chiede la traccia di ognuna.
         */
        private void Interne(long b, String ts, BigInteger residuo, Set<String> candidati, Map<String, JsonObject> txBlocco)
                throws Exception {
            if (candidati.isEmpty()) {
                JsonArray p = new JsonArray();
                p.add("0x" + Long.toHexString(b));
                JsonElement r;
                try {
                    r = nodo.chiama(Uso.STATO, "eth_getBlockReceipts", p);
                } catch (NodiPubblici.MetodoAssente e) {
                    //Solo se nessun nodo di stato ha il metodo (World: Alchemy pubblico) si passa alla traccia del blocco, che a
                    //sua volta diventa un avviso se manca. Un errore passeggero fa fallire il wallet come prima: meglio niente
                    //che una parte, la prossima importazione ripartirebbe dopo questo blocco e la moneta interna andrebbe persa.
                    //Il giudizio e' di tutti i nodi (NodiPubblici.insieme), non dell'ultimo errore: su ARB e OP due nodi su tre
                    //non hanno il metodo, e un 429 del terzo non deve far saltare le ricevute
                    LoggerGC.logInfo("Nodo pubblico " + conf.rete() + ", blocco " + b + ": ricevute del blocco non disponibili ("
                            + e.getMessage() + "), si passa alla traccia del blocco");
                    r = new JsonArray();
                }
                String parola = Trans_XLayer.Parola(w);
                for (JsonElement el : r.isJsonArray() ? r.getAsJsonArray() : new JsonArray()) {
                    JsonObject ric = el.getAsJsonObject();
                    //HyperEVM: le ricevute delle copie delle transazioni di sistema (hash del nodo) non sono candidate, sono gia' contate
                    if (!conf.nodiSistema().isEmpty() && !txBlocco.containsKey(Testo(ric, "transactionHash").toLowerCase())) continue;
                    for (JsonElement le : ric.getAsJsonArray("logs")) {
                        if (le.toString().toLowerCase().contains(parola)) {
                            candidati.add(Testo(ric, "transactionHash").toLowerCase());
                            break;
                        }
                    }
                }
                if (candidati.isEmpty()) {
                    //Nessun log nomina il wallet (un cashback o un rimborso mandato da un contratto con una chiamata
                    //semplice): l'unica traccia e' quella dell'intero blocco
                    List<String> errore = new ArrayList<>();
                    BigInteger tracciato = TracciaBlocco(b, ts, txBlocco, errore);
                    String unica = tracciato == null ? TransazioneUnicaArbitrum(txBlocco) : null;
                    if (unica == null) {
                        if (tracciato == null) avvisi.add("Blocco " + b + ": traccia del blocco non disponibile (" + errore.get(0) + ").");
                        BigInteger resta = tracciato == null ? residuo : residuo.subtract(tracciato);
                        if (resta.signum() != 0) AvvisoResiduo(b, resta);
                        return;
                    }
                    //Senza traccia, su Arbitrum: il blocco ha una sola transazione, quindi la differenza e' sua
                    candidati.add(unica);
                }
            }
            if (candidati.size() == 1) {
                String hash = candidati.iterator().next();
                JsonObject tx = txBlocco.get(hash);
                String controparte = tx == null ? "" : Testo(tx, "to").toLowerCase();
                if (controparte.equals(w)) controparte = tx == null ? "" : Testo(tx, "from").toLowerCase();
                txlistinternal.put(RigaInterna(hash, b, ts, residuo.signum() > 0 ? controparte : w,
                        residuo.signum() > 0 ? w : controparte, residuo.abs()));
                return;
            }
            BigInteger tracciato = BigInteger.ZERO;
            for (String hash : candidati) {
                JsonArray p = new JsonArray();
                p.add(hash);
                JsonObject opz = new JsonObject();
                opz.addProperty("tracer", "callTracer");
                p.add(opz);
                JsonObject traccia;
                try {
                    traccia = nodo.chiama(Uso.TRACCE, "debug_traceTransaction", p).getAsJsonObject();
                } catch (Exception e) {
                    avvisi.add("Blocco " + b + ": traccia della transazione " + hash + " non disponibile (" + e.getMessage() + ").");
                    continue;
                }
                DocumentiFonte.AggiungiAllaSessione(idDocumento, "Nodo pubblico " + conf.rete(), "traccia " + hash, traccia.toString());
                List<String[]> chiamate = new ArrayList<>();
                ChiamateConValore(traccia, true, chiamate);
                for (String[] c : chiamate) {
                    BigInteger v = new BigInteger(c[2]);
                    if (c[1].equals(w) && !c[0].equals(w)) tracciato = tracciato.add(v);
                    else if (c[0].equals(w) && !c[1].equals(w)) tracciato = tracciato.subtract(v);
                    else continue;
                    txlistinternal.put(RigaInterna(hash, b, ts, c[0], c[1], v));
                }
            }
            BigInteger resta = residuo.subtract(tracciato);
            if (resta.signum() != 0) AvvisoResiduo(b, resta);
        }

        /** Testo della nota delle righe del saldo iniziale (D6), con il blocco al posto di {@code %d}. */
        static final String NOTA_SALDO_INIZIALE = "Saldo al primo movimento reperibile: saldo del wallet al blocco %d, il primo che i "
                + "nodi pubblici leggono. I movimenti precedenti non sono importati.";

        /**
         * Il saldo iniziale (decisione D6 dell'utente del 10/12/2026): alla prima importazione di un wallet, i saldi che ha gia' al
         * primo blocco letto dai nodi (la genesi della rete, o l'inizio della storia leggibile: Nitro per Arbitrum, Bedrock per
         * OP) diventano depositi da classificare, uno per moneta, con la nota {@link #NOTA_SALDO_INIZIALE}. Non classificati il
         * motore li carica a costo zero; la classificazione automatica li lascia stare
         * ({@link Principale_DepositiPrelievi#SaldoIniziale}). L'hash e' quello del blocco: un identificativo vero della catena,
         * uguale a ogni lettura, quindi una seconda importazione non lo duplica.
         */
        private void SaldoIniziale(long b, Stato s, boolean base, List<String> token) throws Exception {
            List<String[]> monete = new ArrayList<>(); //{contratto o "", quantita'}
            if (base && s.moneta() != null && s.moneta().signum() > 0 && saldiInizialiScritti.add("")) {
                monete.add(new String[]{"", s.moneta().toString()});
            }
            for (String t : token) {
                BigInteger q = s.token().get(t);
                if (q != null && q.signum() > 0 && saldiInizialiScritti.add(t)) monete.add(new String[]{t, q.toString()});
            }
            if (monete.isEmpty()) return;
            JsonArray p = new JsonArray();
            p.add("0x" + Long.toHexString(b));
            p.add(false);
            JsonObject blk = nodo.chiama(Uso.STATO, "eth_getBlockByNumber", p).getAsJsonObject();
            String hash = Testo(blk, "hash").toLowerCase();
            if (!hash.matches("0x[0-9a-f]{64}")) throw new Exception("hash del blocco " + b + " non valido");
            String ts = String.valueOf(Long.decode(Testo(blk, "timestamp")));
            String zero = "0x" + "0".repeat(40);
            List<String> descritte = new ArrayList<>();
            for (String[] m : monete) {
                if (m[0].isEmpty()) {
                    JSONObject riga = new JSONObject();
                    riga.put("hash", hash);
                    riga.put("blockNumber", String.valueOf(b));
                    riga.put("timeStamp", ts);
                    riga.put("from", zero);
                    riga.put("to", w);
                    riga.put("value", m[1]);
                    riga.put("isError", "0");
                    riga.put("txreceipt_status", "1");
                    riga.put("gasUsed", "0");
                    riga.put("gasPrice", "0");
                    riga.put("commissioneWei", "0");
                    riga.put("functionName", "");
                    riga.put("contractAddress", "");
                    riga.put(CAMPO_SALDO_INIZIALE, "1");
                    txlist.put(riga);
                    descritte.add(new java.math.BigDecimal(new BigInteger(m[1]), 18).stripTrailingZeros().toPlainString() + " " + MonetaRete());
                } else {
                    String[] md = Metadati(m[0]);
                    JSONObject riga = RigaToken(hash, b, ts, zero, w, m[0], md);
                    riga.put("value", m[1]);
                    riga.put("tokenDecimal", md[2]);
                    riga.put(CAMPO_SALDO_INIZIALE, "1");
                    tokentx.put(riga);
                    int decimali = md[2] == null || md[2].isBlank() ? 0 : Integer.parseInt(md[2]);
                    descritte.add(new java.math.BigDecimal(new BigInteger(m[1]), decimali).stripTrailingZeros().toPlainString() + " " + Simbolo(m[0]));
                }
            }
            avvisi.add("Al blocco " + b + (b == 0 ? " (genesi della rete)" : " (il primo che i nodi pubblici leggono)") + " il wallet aveva gia' "
                    + String.join(", ", descritte) + ": importati come saldo iniziale, da classificare.");
        }

        /**
         * Saldi che il wallet ha gia' al blocco 0: un'allocazione alla genesi della rete (su Berachain, misurato l'11/12/2026),
         * senza nessuna transazione, quindi senza movimento. La scansione parte da quello stato e li lascerebbe fuori in
         * silenzio: l'avviso lo dice. Da completare col saldo iniziale della D6 (vedi Analisi_Nodi_Pubblici_Reti_EVM.md).
         */
        private void AvvisoSaldoAllaGenesi(Stato s) throws Exception {
            List<String> saldi = new ArrayList<>();
            if (s.moneta() != null && s.moneta().signum() > 0) {
                saldi.add(new java.math.BigDecimal(s.moneta(), 18).stripTrailingZeros().toPlainString() + " " + MonetaRete());
            }
            for (Map.Entry<String, BigInteger> e : s.token().entrySet()) {
                if (e.getValue() == null || e.getValue().signum() <= 0) continue;
                String[] m = Metadati(e.getKey());
                int decimali = m[2] == null || m[2].isBlank() ? 0 : Integer.parseInt(m[2]);
                saldi.add(new java.math.BigDecimal(e.getValue(), decimali).stripTrailingZeros().toPlainString() + " " + Simbolo(e.getKey()));
            }
            if (!saldi.isEmpty()) {
                String blocco = conf.bloccoIniziale() == 0 ? "Al blocco 0 (genesi della rete)"
                        : "Al blocco " + conf.bloccoIniziale() + " (il primo che i nodi pubblici leggono)";
                avvisi.add(blocco + " il wallet aveva gia' " + String.join(", ", saldi) + ", senza nessuna transazione: non importati.");
            }
        }

        private void AvvisoResiduo(long b, BigInteger resta) {
            avvisi.add("Blocco " + b + ": " + new java.math.BigDecimal(resta, 18).stripTrailingZeros().toPlainString() + " "
                    + MonetaRete() + " entrati o usciti senza una transazione individuata: non importati.");
        }

        /**
         * Le chiamate interne del blocco che spostano moneta da o verso il wallet, dalla traccia di tutte le sue
         * transazioni ({@code debug_traceBlockByNumber}, un nodo solo ce l'ha gratis).
         *
         * @param errore riceve il motivo se la traccia non e' disponibile
         * @return la moneta netta entrata nel wallet, {@code null} se la traccia non e' disponibile
         */
        private BigInteger TracciaBlocco(long b, String ts, Map<String, JsonObject> txBlocco, List<String> errore) {
            BigInteger tracciato = BigInteger.ZERO;
            try {
                JsonArray p = new JsonArray();
                p.add("0x" + Long.toHexString(b));
                JsonObject opz = new JsonObject();
                opz.addProperty("tracer", "callTracer");
                p.add(opz);
                JsonElement r = nodo.chiama(Uso.TRACCE, "debug_traceBlockByNumber", p);
                List<String> hashBlocco = new ArrayList<>(txBlocco.keySet());
                int i = 0;
                for (JsonElement el : r.getAsJsonArray()) {
                    JsonObject o = el.getAsJsonObject();
                    String hash = o.has("txHash") && !o.get("txHash").isJsonNull() ? Testo(o, "txHash").toLowerCase()
                            : (i < hashBlocco.size() ? hashBlocco.get(i) : "");
                    i++;
                    //HyperEVM: una transazione di sistema nella traccia e' gia' contata da TransazioniDiSistema
                    if (!conf.nodiSistema().isEmpty() && !txBlocco.containsKey(hash)) continue;
                    JsonObject frame = o.has("result") && o.get("result").isJsonObject() ? o.getAsJsonObject("result") : o;
                    List<String[]> chiamate = new ArrayList<>();
                    ChiamateConValore(frame, true, chiamate);
                    for (String[] c : chiamate) {
                        BigInteger v = new BigInteger(c[2]);
                        if (c[1].equals(w) && !c[0].equals(w)) tracciato = tracciato.add(v);
                        else if (c[0].equals(w) && !c[1].equals(w)) tracciato = tracciato.subtract(v);
                        else continue;
                        txlistinternal.put(RigaInterna(hash, b, ts, c[0], c[1], v));
                    }
                }
            } catch (Exception e) {
                errore.add(e.getMessage());
                return null;
            }
            return tracciato;
        }

        /** Mittente e tipo della transazione interna di ArbOS, la prima di ogni blocco di Arbitrum (Nitro). */
        static final String MITTENTE_ARBOS = "0x00000000000000000000000000000000000a4b05";
        static final String TIPO_INTERNA_ARBOS = "0x6a";

        /**
         * L'unica transazione di un blocco di Arbitrum, esclusa quella interna di ArbOS, {@code null} se il blocco non e' di
         * Arbitrum o ne ha piu' d'una. Su Arbitrum lo stato cambia solo con le transazioni del blocco (anche i depositi da L1 e i
         * ticket ritentabili ci sono, con i loro tipi), e un blocco ne ha quasi sempre una sola: con una sola transazione la
         * moneta entrata o uscita senza log del wallet e' sua, come per una sola candidata. Serve perche' su Arbitrum nessun nodo
         * gratuito da' le tracce (misurato l'11/12/2026: ETH ricevuto da uno scambio 1inch eseguito da un altro mittente).
         * Solo Arbitrum, riconosciuto dalla transazione di ArbOS: altrove la moneta si muove anche fuori dalle transazioni del
         * blocco (prelievi dei validatori e premio del blocco su Ethereum, ponte xDAI su Gnosis, state-sync su Polygon,
         * transazioni di sistema su HyperEVM), e la stessa regola attribuirebbe a una transazione estranea.
         */
        static String TransazioneUnicaArbitrum(Map<String, JsonObject> txBlocco) {
            boolean arbitrum = false;
            String unica = null;
            for (Map.Entry<String, JsonObject> e : txBlocco.entrySet()) {
                JsonObject tx = e.getValue();
                if (TIPO_INTERNA_ARBOS.equalsIgnoreCase(Testo(tx, "type")) && MITTENTE_ARBOS.equalsIgnoreCase(Testo(tx, "from"))) {
                    arbitrum = true;
                    continue;
                }
                if (unica != null) return null;
                unica = e.getKey();
            }
            return arbitrum ? unica : null;
        }

        /** Le chiamate interne riuscite che spostano moneta, escluso il livello principale (la transazione stessa). */
        private void ChiamateConValore(JsonObject frame, boolean principale, List<String[]> uscita) {
            if (frame.has("error") && !frame.get("error").isJsonNull()) return;
            String tipo = Testo(frame, "type").toUpperCase();
            BigInteger v = Esadecimale(Testo(frame, "value"));
            if (!principale && v.signum() > 0 && !tipo.equals("DELEGATECALL") && !tipo.equals("STATICCALL")) {
                uscita.add(new String[]{Testo(frame, "from").toLowerCase(), Testo(frame, "to").toLowerCase(), v.toString()});
            }
            if (frame.has("calls") && frame.get("calls").isJsonArray()) {
                for (JsonElement c : frame.getAsJsonArray("calls")) ChiamateConValore(c.getAsJsonObject(), false, uscita);
            }
        }

        private JSONObject RigaInterna(String hash, long b, String ts, String da, String a, BigInteger valore) {
            JSONObject riga = new JSONObject();
            riga.put("hash", hash);
            riga.put("blockNumber", String.valueOf(b));
            riga.put("timeStamp", ts);
            riga.put("from", da);
            riga.put("to", a);
            riga.put("value", valore.toString());
            riga.put("isError", "0");
            riga.put("contractAddress", "");
            return riga;
        }

        private String MonetaRete() {
            String[] e = Principale.Mappa_ChainExplorer == null ? null : Principale.Mappa_ChainExplorer.get(conf.rete());
            return e != null && e.length > 2 ? e[2] : "ETH";
        }

        /** Nome, simbolo e decimali di un token letti sul nodo; vuoti se il contratto non li espone. */
        String[] Metadati(String contratto) throws Exception {
            String[] m = metadati.get(contratto);
            if (m != null) return m;
            List<String> metodi = List.of("eth_call", "eth_call", "eth_call");
            List<JsonArray> par = new ArrayList<>();
            for (String sel : new String[]{SEL_NAME, Trans_XLayer.SEL_SYMBOL, Trans_XLayer.SEL_DECIMALS}) {
                JsonObject c = new JsonObject();
                c.addProperty("to", contratto);
                c.addProperty("data", "0x" + sel);
                JsonArray p = new JsonArray();
                p.add(c);
                p.add("latest");
                par.add(p);
            }
            String[] ris = new String[3];
            for (int i = 0; i < 3; i++) {
                //Un contratto che non implementa il metodo fa fallire la chiamata: si legge una per volta,
                //cosi' il fallimento di una non perde le altre
                try {
                    ris[i] = nodo.chiama(Uso.STATO, metodi.get(i), par.get(i)).getAsString();
                } catch (Exception e) {
                    ris[i] = "0x";
                }
            }
            String nome = Stringa(ris[0]), simbolo = Stringa(ris[1]);
            //Il simbolo degli explorer dove il contratto ne ha uno uguale a un altro token (USDC.e del ponte)
            simbolo = conf.simboli().getOrDefault(contratto.toLowerCase(), simbolo);
            String decimali = "";
            try {
                if (ris[2] != null && ris[2].length() > 2) decimali = new BigInteger(ris[2].substring(2, Math.min(ris[2].length(), 66)), 16).toString();
            } catch (Exception ignore) {
                //decimali non leggibili: vuoto, come Blockscout
            }
            m = new String[]{nome, simbolo, decimali};
            metadati.put(contratto, m);
            return m;
        }

        private String Simbolo(String contratto) {
            String[] m = metadati.get(contratto);
            return m != null && !m[1].isBlank() ? m[1] : contratto;
        }

        private String Documento(long b, long ts, List<JsonObject> rilevanti, Map<String, JsonObject> ricevute,
                java.util.Collection<JsonObject> logs) {
            JsonObject d = new JsonObject();
            d.addProperty("blocco", b);
            d.addProperty("timestamp", ts);
            JsonArray tx = new JsonArray();
            rilevanti.forEach(tx::add);
            d.add("transazioni", tx);
            JsonArray ric = new JsonArray();
            ricevute.values().forEach(ric::add);
            d.add("ricevute", ric);
            JsonArray lg = new JsonArray();
            logs.forEach(lg::add);
            d.add("log", lg);
            return d.toString();
        }
    }

    //=====================================================================================================
    //=== UTILITA'
    //=====================================================================================================

    /**
     * Stringa ABI restituita da {@code name()}/{@code symbol()}: dinamica, oppure {@code bytes32} nei contratti
     * vecchi. Il testo resta com'e' (spazi, due punti, link): il riconoscimento degli SCAM legge proprio quei nomi,
     * come arrivavano da Blockscout e Moralis. Si tolgono solo i caratteri di controllo.
     */
    static String Stringa(String r) {
        if (r == null || r.length() <= 2) return "";
        String h = r.substring(2);
        byte[] b = null;
        try {
            if (h.length() >= 128) {
                int off = new BigInteger(h.substring(0, 64), 16).intValueExact() * 2;
                int len = new BigInteger(h.substring(off, off + 64), 16).intValueExact();
                if (off + 64 + len * 2 <= h.length()) b = Byte(h.substring(off + 64, off + 64 + len * 2));
            }
        } catch (Exception ignore) {
            b = null;
        }
        if (b == null && h.length() == 64) {
            //bytes32: fino al primo zero
            byte[] tutto = Byte(h);
            int n = 0;
            while (n < tutto.length && tutto[n] != 0) n++;
            b = java.util.Arrays.copyOf(tutto, n);
        }
        if (b == null) return "";
        return new String(b, StandardCharsets.UTF_8).replaceAll("[\\p{Cntrl}\\x{FFFD}]", "").trim();
    }

    private static byte[] Byte(String h) {
        byte[] b = new byte[h.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(h.substring(i * 2, i * 2 + 2), 16);
        return b;
    }

    /** Coppie id/quantita' di un {@code TransferBatch}: i dati sono due array dinamici. */
    static List<BigInteger[]> Lotto1155(String dati) {
        List<BigInteger[]> r = new ArrayList<>();
        try {
            String h = dati.substring(2);
            int offId = new BigInteger(h.substring(0, 64), 16).intValueExact() * 2;
            int offVal = new BigInteger(h.substring(64, 128), 16).intValueExact() * 2;
            int n = new BigInteger(h.substring(offId, offId + 64), 16).intValueExact();
            for (int i = 0; i < n; i++) {
                BigInteger id = new BigInteger(h.substring(offId + 64 + i * 64, offId + 128 + i * 64), 16);
                BigInteger v = new BigInteger(h.substring(offVal + 64 + i * 64, offVal + 128 + i * 64), 16);
                r.add(new BigInteger[]{id, v});
            }
        } catch (Exception ignore) {
            //dati malformati: nessuna riga
        }
        return r;
    }

    static BigInteger Esadecimale(String v) {
        if (v == null || v.isBlank()) return BigInteger.ZERO;
        String s = v.trim().toLowerCase();
        if (s.startsWith("0x")) s = s.substring(2);
        return s.isEmpty() ? BigInteger.ZERO : new BigInteger(s, 16);
    }

    static String Testo(JsonObject o, String campo) {
        return o != null && o.has(campo) && !o.get(campo).isJsonNull() ? o.get(campo).getAsString().trim() : "";
    }
}
