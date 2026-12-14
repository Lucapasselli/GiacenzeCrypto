package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.awt.Component;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONObject;

/**
 * Importazione di una sola transazione di un wallet già importato, conoscendo wallet, rete e hash: per una transazione
 * che l'aggiornamento del wallet non ha portato (explorer che non la riporta, righe cancellate per errore). Logica senza
 * Swing, dialogo in {@link GUI_ImportaTransazione}.
 * <p>
 * Si riusa la strada dell'aggiornamento dei wallet ({@link Importazioni#DeFi_RitornaTransazioni} e
 * {@link ScritturaMovimentiDefi}) sulla finestra dei soli blocchi della transazione ({@link Importazioni#DeFi_BloccoFinale}),
 * tenendo la sola transazione con quell'hash. Due regole tengono intatta la ripresa dell'aggiornamento, che riparte dal
 * blocco più alto già in archivio per quel wallet:
 * <ul>
 * <li>il wallet deve avere già movimenti importati, e il blocco della transazione non deve superare l'ultimo importato:
 * altrimenti l'aggiornamento successivo salterebbe tutte le transazioni in mezzo (decisione dell'utente, 2/12/2026:
 * rifiutare, non marcare);</li>
 * <li>una transazione già presente (stesso wallet e hash in {@code [24]}) non si reimporta.</li>
 * </ul>
 * Fuori: Celo (MiniPay) e i conti ether.fi Cash su Optimism, che ripartono dall'ultimo blocco dell'archivio e non da
 * quello passato.
 */
final class ImportaTransazioneSingola {

    private ImportaTransazioneSingola() {}

    private static final Pattern HEX64 = Pattern.compile("[0-9a-fA-F]{64}");
    private static final Pattern BASE58 = Pattern.compile("[1-9A-HJ-NP-Za-km-z]{64,90}");
    private static final Pattern BASE32_ALGO = Pattern.compile("[A-Z2-7]{52}");

    /** Esito dell'importazione: {@code scritti > 0} se è andata, altrimenti {@code messaggio} dice perché no. */
    record Esito(int scritti, String messaggio, List<TokenTruffa.Marcatura> marcati) {
        boolean riuscito() {
            return scritti > 0;
        }
    }

    /** Il controllo prima della rete: hash già normalizzato e ultimo blocco importato, o il motivo del rifiuto. */
    record Controllo(String hash, long ultimoBlocco, String errore) {}

    /** {@code true} se la rete si importa e quindi si può chiedere una sua transazione. */
    static boolean ReteGestita(String rete) {
        if (rete == null) return false;
        String r = rete.trim().toUpperCase();
        if (r.equals(Trans_MiniPay.RETE)) return false;
        if (Reti.IMPORT_NATIVI.contains(r)) return true;
        return Principale.Mappa_ChainExplorer.containsKey(r);
    }

    private static boolean Evm(String rete) {
        String r = rete.toUpperCase();
        return !r.equals("SOL") && !r.equals("BTC") && !Reti.IMPORT_NATIVI.contains(r);
    }

    /**
     * L'hash nella forma della rete ({@code 0x} e minuscole per le EVM, maiuscole per XRP), {@code null} se non ha la forma
     * di un hash di quella rete.
     */
    static String NormalizzaHash(String rete, String hash) {
        if (hash == null || rete == null) return null;
        String h = hash.trim();
        String r = rete.trim().toUpperCase();
        switch (r) {
            case "SOL" -> {
                return BASE58.matcher(h).matches() ? h : null;
            }
            case "ALGO" -> {
                h = h.toUpperCase();
                return BASE32_ALGO.matcher(h).matches() ? h : null;
            }
            case "BTC", "TRX", "XRP" -> {
                if (h.startsWith("0x") || h.startsWith("0X")) h = h.substring(2);
                if (!HEX64.matcher(h).matches()) return null;
                return r.equals("XRP") ? h.toUpperCase() : h.toLowerCase();
            }
            default -> {
                if (h.startsWith("0x") || h.startsWith("0X")) h = h.substring(2);
                return HEX64.matcher(h).matches() ? "0x" + h.toLowerCase() : null;
            }
        }
    }

    /** {@code "wallet (rete)"}, la forma di {@code [3]} per i movimenti dei wallet DeFi. */
    static String CampoWallet(String wallet, String rete) {
        return wallet.trim() + " (" + rete.trim().toUpperCase() + ")";
    }

    /**
     * Il blocco da cui riparte l'aggiornamento del wallet meno uno: il più alto {@code [23]} dei suoi movimenti, come in
     * {@code GUI_GestioneWallets.PopolaTabella}.
     *
     * @return {@code -1} se il wallet non ha movimenti con un blocco
     */
    static long UltimoBloccoImportato(Collection<String[]> archivio, String wallet, String rete) {
        String campo = CampoWallet(wallet, rete);
        long max = -1;
        for (String[] v : archivio) {
            if (v.length <= 23 || v[3] == null || !v[3].trim().equalsIgnoreCase(campo)) continue;
            if (!Funzioni.isNumeric(v[23], false)) continue;
            try {
                max = Math.max(max, Long.parseLong(v[23].trim()));
            } catch (NumberFormatException e) {
                //blocco non intero: non e' un movimento da explorer
            }
        }
        return max;
    }

    /** Quanti movimenti del wallet hanno già quell'hash in {@code [24]}. */
    static int MovimentiConHash(Collection<String[]> archivio, String wallet, String rete, String hash) {
        String campo = CampoWallet(wallet, rete);
        int n = 0;
        for (String[] v : archivio) {
            if (v.length > 24 && v[3] != null && v[3].trim().equalsIgnoreCase(campo) && v[24] != null
                    && v[24].trim().equalsIgnoreCase(hash)) n++;
        }
        return n;
    }

    /** I controlli che non vanno in rete, nell'ordine in cui l'utente li può risolvere. */
    static Controllo Controlla(String wallet, String rete, String hash, Collection<String[]> archivio) {
        if (wallet == null || wallet.isBlank() || rete == null || rete.isBlank()) {
            return new Controllo(null, -1, "Scegliere il wallet.");
        }
        //Rete chiusa (Reti.json "chiusa", BLAST): senza nodi ne' explorer la ricerca del blocco darebbe un errore che non
        //spiega niente
        String chiusa = Reti.Chiusa(rete.trim());
        if (chiusa != null) return new Controllo(null, -1, Importazioni.Testo_ReteChiusa(rete.trim(), chiusa));
        if (!ReteGestita(rete)) {
            return new Controllo(null, -1, "La rete " + rete + " non permette l'importazione di una transazione singola.");
        }
        if (rete.trim().equalsIgnoreCase(Trans_EtherFi.RETE) && Trans_EtherFi.isRegistrato(wallet.trim())) {
            return new Controllo(null, -1, TESTO_ETHERFI);
        }
        String h = NormalizzaHash(rete, hash);
        if (h == null) {
            return new Controllo(null, -1, "Il testo inserito non ha la forma di un hash di transazione della rete " + rete + ".");
        }
        int presenti = MovimentiConHash(archivio, wallet, rete, h);
        if (presenti > 0) {
            return new Controllo(h, -1, "La transazione è già in archivio per questo wallet ("
                    + (presenti == 1 ? "un movimento" : presenti + " movimenti") + "). Per importarla di nuovo vanno prima "
                    + "cancellati i movimenti esistenti.");
        }
        long ultimo = UltimoBloccoImportato(archivio, wallet, rete);
        if (ultimo < 0) {
            return new Controllo(h, -1, "Il wallet non ha ancora movimenti importati: la transazione arriva quando si scaricano i suoi "
                    + "movimenti in Gestione Portafogli.");
        }
        return new Controllo(h, ultimo, null);
    }

    /**
     * Il rifiuto per una transazione più recente dell'ultima importata, {@code null} se si può importare. Il blocco
     * uguale va bene: l'aggiornamento riparte dal successivo.
     */
    static String ControllaBlocco(long bloccoTransazione, long ultimoBlocco) {
        if (bloccoTransazione <= ultimoBlocco) return null;
        return "La transazione (blocco " + bloccoTransazione + ") è successiva all'ultima importata per questo wallet (blocco "
                + ultimoBlocco + "): arriva scaricando i nuovi movimenti del wallet in Gestione Portafogli, insieme a quelle in "
                + "mezzo. Importata da sola, lo scaricamento ripartirebbe dopo di lei e le transazioni in mezzo non "
                + "arriverebbero più.";
    }

    /** Le sole transazioni con quell'hash (maiuscole e minuscole indifferenti). */
    static Map<String, TransazioneDefi> Filtra(Map<String, TransazioneDefi> scaricate, String hash) {
        return Filtra(scaricate, Set.of(hash));
    }

    /** Le sole transazioni con uno di quegli hash (maiuscole e minuscole indifferenti). */
    static Map<String, TransazioneDefi> Filtra(Map<String, TransazioneDefi> scaricate, Collection<String> hash) {
        Set<String> cercati = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        cercati.addAll(hash);
        Map<String, TransazioneDefi> r = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (scaricate == null) return r;
        for (Map.Entry<String, TransazioneDefi> e : scaricate.entrySet()) {
            TransazioneDefi t = e.getValue();
            if (t != null && t.HashTransazione != null && cercati.contains(t.HashTransazione.trim())) r.put(e.getKey(), t);
        }
        return r;
    }

    /**
     * Il primo hash fra {@code hash} che il wallet ha già in archivio, {@code null} se nessuno: il controllo dei doppioni
     * rifatto con gli id del gruppo (Algorand) e con l'hash delle transazioni scaricate.
     */
    static String GiaPresente(Collection<String[]> archivio, String wallet, String rete, Collection<String> hash) {
        for (String h : hash) {
            if (h != null && MovimentiConHash(archivio, wallet, rete, h) > 0) return h;
        }
        return null;
    }

    /** Il primo blocco da chiedere all'importatore: due prima, perché Cronos tiene solo i blocchi oltre quello passato. */
    static long BloccoDiPartenza(long bloccoTransazione) {
        return Math.max(0, bloccoTransazione - 2);
    }

    //=== RETE

    /**
     * Un wallet di Optimism non registrato come conto ether.fi Cash potrebbe esserlo e non essere ancora stato riconosciuto:
     * lo scaricamento lo riconoscerebbe e proporrebbe di cancellare i suoi movimenti per rileggerli tutti. Qui si controlla
     * senza registrarlo ({@link Trans_EtherFi#Riconosci}), come fa {@link Trans_EtherFi#Strada}.
     *
     * @return il rifiuto, {@code null} se il wallet non è un conto ether.fi
     */
    static String ControllaEtherFi(String wallet, String rete) {
        if (!rete.equalsIgnoreCase(Trans_EtherFi.RETE)) return null;
        if (Trans_EtherFi.isRegistrato(wallet)) return TESTO_ETHERFI;
        Trans_EtherFi.Config cfg = Trans_EtherFi.Configurazione();
        if (cfg == null) return null;
        Boolean safe = null;
        for (String url : cfg.nodi()) {
            safe = Trans_EtherFi.Riconosci(wallet, OKX_WalletCarta.RpcNodo(url), cfg);
            if (safe != null) break;
        }
        if (safe == null) return "Non è stato possibile verificare se il wallet è un conto ether.fi Cash (nodi di Optimism non "
                + "raggiungibili). Riprovare più tardi.";
        return safe ? TESTO_ETHERFI : null;
    }

    private static final String TESTO_ETHERFI = "Il wallet è un conto ether.fi Cash: i suoi movimenti si importano solo "
            + "scaricandoli in Gestione Portafogli.";

    /**
     * Gli hash che indicano la stessa operazione dell'importazione: per Algorand tutti gli id del gruppo atomico, perché
     * l'operazione porta l'id del primo membro ({@link Trans_Algorand#IdDelGruppo}); per le altre reti l'hash stesso.
     */
    static Set<String> HashEquivalenti(String rete, String hash, long blocco, BooleanSupplier interrotto) throws Exception {
        if (rete.trim().equalsIgnoreCase(Trans_Algorand.RETE)) return Trans_Algorand.IdDelGruppo(hash, blocco, interrotto);
        return Set.of(hash);
    }

    /**
     * Il blocco (round, ledger, slot) della transazione, {@code -1} se la rete non la conosce.
     *
     * @throws Exception se nessun servizio ha risposto
     */
    static long BloccoDaHash(String rete, String hash, BooleanSupplier interrotto) throws Exception {
        String r = rete.trim().toUpperCase();
        return switch (r) {
            case "SOL" -> Trans_Solana.SlotDiTransazione(hash);
            case "BTC" -> Trans_Bitcoin.BloccoDiTransazione(hash);
            case "TRX" -> Trans_Tron.BloccoDiTransazione(hash, interrotto);
            case "XRP" -> Trans_XRPL.LedgerDiTransazione(hash, interrotto);
            case "ALGO" -> Trans_Algorand.RoundDiTransazione(hash, interrotto);
            default -> BloccoEvm(r, hash);
        };
    }

    /**
     * {@code eth_getTransactionByHash} sui nodi della rete ({@code Reti.json}), uno alla volta perché un nodo potato non
     * conosce le transazioni vecchie e risponde {@code null}; poi l'explorer Etherscan, se la rete c'è e la chiave pure.
     */
    private static long BloccoEvm(String rete, String hash) throws Exception {
        if (Funzioni.ReteDisabilitataPerTest) throw new IOException("rete disabilitata nei test");
        List<String> nodi = new ArrayList<>(GiacenzeBlockchain.Nodi(rete));
        if (rete.equals(Trans_XLayer.RETE) && !nodi.contains(OKX_WalletCarta.RPC_XLAYER)) nodi.add(0, OKX_WalletCarta.RPC_XLAYER);
        Exception ultimo = null;
        boolean risposto = false;
        for (String url : nodi) {
            try {
                NodoPubblicoDefi.NodiPubblici n = new NodoPubblicoDefi.NodiPubblici(new NodoPubblicoDefi.Configurazione(rete,
                        List.of(url), List.of(), List.of(), List.of(), List.of()));
                JsonArray p = new JsonArray();
                p.add(hash);
                JsonElement tx = n.chiama(NodoPubblicoDefi.Uso.STATO, "eth_getTransactionByHash", p);
                risposto = true;
                if (tx != null && tx.isJsonObject() && tx.getAsJsonObject().has("blockNumber")
                        && !tx.getAsJsonObject().get("blockNumber").isJsonNull()) {
                    return Long.decode(tx.getAsJsonObject().get("blockNumber").getAsString());
                }
            } catch (Exception e) {
                ultimo = e;
                LoggerGC.logInfo("Transazione singola: nodo " + DocumentiFonte.UrlSenzaChiave(url) + " non ha risposto ("
                        + DocumentiFonte.UrlSenzaChiave(e.getMessage()) + ")");
            }
        }
        Reti.Rete info = Reti.Get(rete);
        String chiave;
        try {
            chiave = Funzioni.TrasformaNullinBlanc(DatabaseH2.Opzioni_Leggi("ApiKey_Etherscan"));
        } catch (RuntimeException e) {
            chiave = ""; //database non aperto (strumenti di prova): solo i nodi
        }
        if (info != null && info.chainidEtherscan() > 0 && !chiave.isBlank()) {
            try {
                long b = BloccoEtherscan(info.api(), chiave, hash);
                if (b >= 0) return b;
                risposto = true;
            } catch (Exception e) {
                ultimo = e;
                LoggerGC.logInfo("Transazione singola: Etherscan non ha risposto (" + e.getMessage() + ")");
            }
        }
        if (!risposto) throw new IOException("nessun nodo né explorer ha risposto per la rete " + rete
                + (ultimo == null ? "" : " (" + ultimo.getMessage() + ")"));
        return -1;
    }

    private static final OkHttpClient HTTP = new OkHttpClient();

    private static long BloccoEtherscan(String api, String chiave, String hash) throws IOException {
        String url = api + "&module=proxy&action=eth_getTransactionByHash&txhash=" + hash + "&apikey=" + chiave;
        try (Response risposta = HTTP.newCall(new Request.Builder().url(url).get().build()).execute()) {
            String corpo = risposta.body() == null ? "" : risposta.body().string();
            //Mai l'indirizzo nel messaggio: contiene la chiave
            if (!risposta.isSuccessful()) throw new IOException("HTTP " + risposta.code() + " da Etherscan");
            JSONObject tx = new JSONObject(corpo).optJSONObject("result");
            if (tx == null || tx.optString("blockNumber", "").isBlank()) return -1;
            return Long.decode(tx.getString("blockNumber"));
        }
    }

    //=== IMPORTAZIONE

    /**
     * Scarica e scrive la transazione. Da un thread di lavoro, con la finestra di avanzamento: può aprire i dialoghi
     * dell'importazione dei wallet (ApiKey mancanti), come l'aggiornamento.
     */
    static Esito Esegui(String wallet, String rete, String hashScritto, Component finestra, Download progress) {
        List<TokenTruffa.Marcatura> marcati = new ArrayList<>();
        wallet = wallet.trim();
        rete = rete.trim().toUpperCase();
        Controllo c = Controlla(wallet, rete, hashScritto, MappaCryptoWallet.values());
        if (c.errore() != null) return new Esito(0, c.errore(), marcati);
        String hash = c.hash();

        progress.Titolo("Importazione di una transazione");
        progress.SetLabel("Ricerca della transazione sulla rete " + rete + "...");
        progress.setIndeterminate(true);
        long blocco;
        try {
            String etherFi = ControllaEtherFi(wallet, rete);
            if (etherFi != null) return new Esito(0, etherFi, marcati);
            blocco = BloccoDaHash(rete, hash, progress::FineThread);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Esito(0, "Importazione interrotta.", marcati);
        } catch (Exception e) {
            LoggerGC.ScriviErrore(e);
            return new Esito(0, "Non è stato possibile cercare la transazione sulla rete " + rete + ": " + e.getMessage(), marcati);
        } finally {
            progress.setIndeterminate(false);
        }
        if (progress.FineThread()) return new Esito(0, "Importazione interrotta.", marcati);
        if (blocco < 0) {
            return new Esito(0, "La transazione non risulta sulla rete " + rete + " (hash sbagliato, rete sbagliata o "
                    + "transazione non ancora confermata).", marcati);
        }
        String rifiuto = ControllaBlocco(blocco, c.ultimoBlocco());
        if (rifiuto != null) return new Esito(0, rifiuto, marcati);
        Set<String> equivalenti;
        try {
            equivalenti = HashEquivalenti(rete, hash, blocco, progress::FineThread);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Esito(0, "Importazione interrotta.", marcati);
        } catch (Exception e) {
            LoggerGC.ScriviErrore(e);
            return new Esito(0, "Non è stato possibile leggere il gruppo della transazione sulla rete " + rete + ": "
                    + e.getMessage(), marcati);
        }
        if (GiaPresente(MappaCryptoWallet.values(), wallet, rete, equivalenti) != null) {
            return new Esito(0, "La transazione fa parte di un gruppo già in archivio per questo wallet. Per importarla di "
                    + "nuovo vanno prima cancellati i movimenti esistenti.", marcati);
        }
        LoggerGC.logInfo("Transazione singola " + rete + ": blocco " + blocco + ", ultimo importato del wallet " + c.ultimoBlocco());

        //Come l'aggiornamento dei wallet: documento di origine NDJSON, attesa della connessione, scrittura solo se completa
        Importazioni.TransazioniAggiunte = 0;
        final int idDocumento = DocumentiFonte.ApriSessione("DeFi");
        Importazioni.DocumentoFonteCorrente = idDocumento;
        int scritti = 0;
        String messaggio;
        AttesaConnessione.Apri(progress);
        try {
            Map<String, TransazioneDefi> scaricate;
            Importazioni.DeFi_BloccoFinale = blocco;
            try {
                scaricate = Importazioni.DeFi_RitornaTransazioni(
                        List.of(wallet + ";" + BloccoDiPartenza(blocco) + ";" + rete), finestra, progress);
            } finally {
                Importazioni.DeFi_BloccoFinale = 0;
            }
            if (scaricate == null || progress.FineThread()) {
                messaggio = "Importazione interrotta o non riuscita, nessun movimento scritto (dettaglio nel log).";
            } else {
                Map<String, TransazioneDefi> sola = Filtra(scaricate, equivalenti);
                List<String> hashScaricati = new ArrayList<>();
                for (TransazioneDefi t : sola.values()) hashScaricati.add(t.HashTransazione);
                if (!sola.isEmpty() && GiaPresente(MappaCryptoWallet.values(), wallet, rete, hashScaricati) != null) {
                    //Per Algorand l'operazione porta l'id del primo membro del gruppo: e' quello a dire se c'e' gia'
                    messaggio = "La transazione è già in archivio per questo wallet. Per importarla di nuovo vanno prima "
                            + "cancellati i movimenti esistenti.";
                } else if (sola.isEmpty()) {
                    messaggio = "La transazione esiste (blocco " + blocco + ") ma il servizio della rete " + rete
                            + " non la riporta fra quelle del wallet: non sposta nulla da o verso questo wallet, o il "
                            + "servizio non la vede. Nessun movimento scritto.";
                } else {
                    ScritturaMovimentiDefi.Esito e = ScritturaMovimentiDefi.Scrivi(sola, progress, idDocumento, marcati);
                    if (e.scartato()) {
                        messaggio = "Importazione interrotta, nessun movimento scritto.";
                    } else {
                        scritti = e.scritti();
                        messaggio = scritti == 1 ? "Importato un movimento." : "Importati " + scritti + " movimenti.";
                        //Il SOL dell'affitto di una posizione Orca va nel sottowallet della cauzione: l'utente deve vederlo
                        if (e.cauzioni() > 0) messaggio += "<br>Di questi " + e.cauzioni() + " spostano il SOL dell'affitto della posizione "
                                + "da e verso «" + CauzionePosizioni.SOTTOWALLET + "».";
                        if (e.staking() > 0) messaggio += "<br>Di questi " + e.staking() + " riguardano lo staking nativo: il SOL va da e verso «"
                                + StakingSolana.SOTTOWALLET + "» e quello che torna in più del versato è ricompensa.";
                        if (e.rebasing() > 0) messaggio += "<br>Di questi " + e.rebasing() + " sono interessi (o cali) di un token a saldo variabile, "
                                + "letti dal saldo sulla blockchain: i cali sono da classificare.";
                    }
                }
            }
        } finally {
            AttesaConnessione.Chiudi();
            Importazioni.TransazioniAggiunte = scritti;
            Importazioni.DocumentoFonteCorrente = 0;
            DocumentiFonte.ChiudiSessione(idDocumento);
            DocumentiFonte.ChiudiRegistrazione(new DocumentiFonte.Registrazione(idDocumento, true), scritti);
        }
        if (scritti > 0) Principale.TabellaCryptodaAggiornare = true;
        return new Esito(scritti, messaggio, marcati);
    }
}
