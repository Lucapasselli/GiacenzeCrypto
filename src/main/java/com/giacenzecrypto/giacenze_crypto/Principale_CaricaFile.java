package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Importazioni_Gestione.*;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * La finestra <i>Carica un file</i> senza la finestra ({@link GUI_CaricaFile}, 26/12/2026): che cosa contiene ogni tipo di file, da dove arriva un file, che cosa
 * cambierebbe importandolo.
 *
 * <p><b>Il controllo non scrive niente</b> e usa le strade dell'importazione vera: le righe le fa {@link ProvaConfigurazioneImport#LeggiMovimenti} per le
 * configurazioni JSON e {@link Importazioni#SoloLettura} per gli importatori interni, i già presenti li decide {@link Importazioni#F_ritornaSoloElementiNuovi}. Azzera i
 * contatori di {@link Importazioni}: va lanciato quando non è in corso un'importazione. I file che completano movimenti già importati (Dual Investment, carte,
 * depositi Bybit) non si contano prima, hanno la loro anteprima o il loro resoconto.</p>
 *
 * <p><b>Il riconoscimento propone, non decide</b>: si prova ogni lettore sulle prime righe e vince quello che ne scarta di meno. Due formati uguali restano due
 * possibilità, e sceglie l'utente.</p>
 */
final class Principale_CaricaFile {

    private Principale_CaricaFile() {
    }

    // ------------------------------------------------------------------------------------------------ che cosa contiene ogni file

    /**
     * Come si presenta un tipo di file.
     *
     * @param ordine 0 il file principale, 1 quelli che si caricano dopo, 2 quelli che completano movimenti già importati
     */
    record Testi(String nome, String sotto, int ordine) {
    }

    private static final Map<String, Testi> TESTI = new LinkedHashMap<>();

    private static void Testo(String chiave, String nome, String sotto, int ordine) {
        TESTI.put(chiave, new Testi(nome, sotto, ordine));
    }

    static {
        Testo("Binance CSV", "File delle transazioni", "La base: depositi, prelievi, scambi e premi. Si carica per primo.", 0);
        Testo(NAT_BINANCE_REPORT, "Financial Report", "Il report annuale. Al posto del file delle transazioni, mai insieme per lo stesso periodo.", 0);
        Testo("Binance Simple Earn Flexible", "Real-time APR di Simple Earn", "I premi che il file delle transazioni non ha. Dopo quello.", 1);
        Testo(NAT_BINANCE_DUAL_INVESTMENT, "Dettaglio Dual Investment", "Abbina acquisto e liquidazione dei contratti. Dopo il file delle transazioni.", 2);
        Testo(NAT_BINANCE_AUTO_INVEST, "Dettaglio Auto-Invest", "Ricostruisce gli acquisti dei piani. Dopo il file delle transazioni, tutti i file insieme.", 2);
        Testo(NAT_BINANCE_OLD, "File delle transazioni in formato storico", "La lettura di una volta. Solo per i periodi già caricati così.", 0);
        Testo("Bitget CSV", "Movimenti del conto spot", "In alternativa alle API, mai insieme.", 0);
        for (String b : new String[] {"Bybit ", "Bybit EU "}) {
            Testo(b + "Spot", "Conto Spot", "Il file AssetChangeDetails_spot: scambi, conversioni, prelievi.", 0);
            Testo(b + "Funding", "Conto Funding", "Il file AssetChangeDetails_fund: depositi, prelievi, conversioni, interessi e premi.", 0);
            Testo(b + "Derivati", "Conto Derivati", "Il file AssetChangeDetails_contract: risultato e funding dei contratti.", 0);
            Testo(b + "UTA", "Unified Trading Account", "Il file AssetChangeDetails_uta: scambi" + (b.contains("EU") ? "." : " e derivati dopo il passaggio al conto unico."), 0);
        }
        for (String b : new String[] {NAT_BYBIT_DEPOSITI_PRELIEVI, NAT_BYBIT_EU_DEPOSITI_PRELIEVI}) {
            Testo(b, "Dettaglio depositi e prelievi", "Aggiunge hash, indirizzo e rete ai movimenti già importati. Dopo gli altri.", 2);
        }
        Testo("Coinbase CSV", "Transazioni", "Tutta la storia del conto: acquisti, vendite, invii, ricezioni e premi.", 0);
        Testo("Coinbase Pro GDAX", "Estratto del conto Pro", "Il file account.csv: scambi, commissioni, versamenti e prelievi.", 0);
        Testo("Cointraking", "Trade con le colonne di adesso", "L'esportazione dei trade di un solo exchange o wallet.", 0);
        Testo("Cointraking (Vecchio Layout)", "Trade con le vecchie colonne", "L'esportazione con le colonne di prima.", 0);
        Testo(NAT_COINTRACKING, "Trade in formato storico", "La lettura di una volta. Solo per i file già caricati così.", 0);
        Testo("Tatax (Nuova Versione)", "Movimenti", "L'esportazione di un solo exchange o wallet.", 0);
        Testo(NAT_TATAX_OLD, "Movimenti in formato storico", "La lettura di una volta. Solo per i file già caricati così.", 0);
        Testo(NAT_CDC_APP, "Transazioni dell'app", "Il file crypto_transactions_record dell'app.", 0);
        Testo(NAT_CDC_EXCHANGE, "Transazioni dell'Exchange", "Il file delle transazioni o gli estratti mensili. Uno solo dei due per lo stesso periodo.", 0);
        Testo(NAT_CDC_FIAT_WALLET, "Fiat Wallet dell'app", "Non sono movimenti: le righe vanno nella pagina Fiat Wallet Crypto.com.", 2);
        Testo(NAT_CDC_CARTA, "Carta dell'app", "Non sono movimenti: le righe vanno nella pagina Carta Crypto.com.", 2);
        Testo(NAT_ETHERFI_CARTA, "Spese della carta", "Corregge il valore delle spese già scaricate dalla blockchain.", 2);
        Testo(NAT_MINIPAY_CARTA, "Spese della carta", "Corregge il valore delle spese già scaricate dalla blockchain.", 2);
        Testo("Exodus", "Transazioni", "Depositi, prelievi e scambi del wallet.", 0);
        Testo("Gate.io Spot Trades", "Scambi", "Il file Spot_TradeHistory.", 0);
        Testo("Gate.io Deposits", "Depositi", "Il file mydeposits.", 0);
        Testo("Gate.io Withdrawals", "Prelievi", "Il file mywithdrawals.", 0);
        Testo("KuCoin Spot Trades", "Scambi", "Il file Spot Orders_Completed Trades.", 0);
        Testo("KuCoin Deposits", "Depositi", "Il file Deposit List.", 0);
        Testo("KuCoin Withdrawals", "Prelievi", "Il file Withdrawal List.", 0);
        Testo("Nexo CSV (11 colonne)", "Transazioni da settembre 2026", "Il file con le colonne delle commissioni, 11 in tutto.", 0);
        Testo("Nexo CSV (9 colonne)", "Transazioni prima di settembre 2026", "Il file senza le colonne delle commissioni, 9 in tutto.", 0);
        Testo("Nexo Pro Trades", "Storico ordini", "Il file nexo_pro_trade.", 0);
        Testo("Nexo Pro Depositi e Prelievi", "Depositi e prelievi", "Il file DnWHistory: i trasferimenti fra Nexo e Nexo Pro.", 0);
        Testo("OKX_Funding", "Conto Funding", "L'esportazione Funding History.", 0);
        Testo("OKX_Trading", "Conto Trading", "L'esportazione Trading History.", 0);
        Testo(NAT_OKX_OLD, "Formato storico", "La lettura di una volta. Solo per i file già caricati così.", 0);
        Testo(NAT_OKX_CARTA, "Estratto conto della carta in PDF", "Corregge il valore delle spese già scaricate dalla blockchain. Anche più mesi insieme.", 2);
    }

    /** Il nome del file della configurazione senza estensione, o l'identificativo dell'importatore interno. */
    private static String Chiave(VoceImport v) {
        return v.isJson() ? v.fileJson.getName().replaceAll("(?i)\\.json$", "") : v.idNativo;
    }

    /** @return i testi del tipo di file; per una configurazione dell'utente o della community il suo nome e la sua descrizione */
    static Testi DiVoce(VoceImport v) {
        Testi t = v.personalizzata || v.community ? null : TESTI.get(Chiave(v));
        if (t != null) return t;
        String d = v.descrizione.replaceAll("<[^>]+>", " ").replace("&ndash;", "-").replace("&egrave;", "è").replace("&agrave;", "à").replace("&ugrave;", "ù")
                .replaceAll("&\\w+;", " ").replaceAll("\\s+", " ").trim();
        if (d.length() > 160) d = d.substring(0, d.lastIndexOf(' ', 157)) + " (continua)";
        return new Testi(v.estrazione.replaceAll(" \\((ATTENZIONE|In fase).*\\)$", ""), d.isEmpty() && v.isJson() ? "Il file di configurazione " + v.fileJson.getName() + "." : d, 0);
    }

    /** Un formato provato su pochi file veri. */
    static boolean InProva(VoceImport v) {
        return v.estrazione.contains("in fase ALFA") || v.estrazione.contains("In fase di test");
    }

    /** Il tipo di file come lo si nomina in un elenco: «Binance, file delle transazioni». */
    static String NomeCompleto(VoceImport v) {
        String n = DiVoce(v).nome();
        //una sigla o un nome proprio non si abbassa
        boolean minuscola = n.length() > 1 && Character.isLowerCase(n.charAt(1)) && !n.matches("(Real|Financial|Unified|Fiat).*");
        return v.fornitore + ", " + (minuscola ? Character.toLowerCase(n.charAt(0)) + n.substring(1) : n);
    }

    /** Un file di un servizio che raccoglie exchange diversi: il file non dice di chi sono i movimenti. */
    static boolean ChiedeWallet(VoceImport v) {
        if (v.isNativo(NAT_COINTRACKING) || v.isNativo(NAT_TATAX_OLD)) return true;
        return v.isJson() && Configurazione(v) != null && Funzioni.noData(Configurazione(v).nomeExchange);
    }

    private static ImportazioneGenerica.ConfigurazioneImport Configurazione(VoceImport v) {
        try {
            return ImportazioneGenerica.ConfigurazioneImport.carica(v.fileJson.getAbsolutePath());
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            return null;
        }
    }

    /** Il file non aggiunge movimenti: completa o corregge quelli già importati, o va in un'altra pagina. */
    static boolean Accessorio(VoceImport v) {
        return !v.isJson() && DiVoce(v).ordine() == 2;
    }

    // ------------------------------------------------------------------------------------------------ di chi sono i movimenti

    enum Contenitore {
        EXCHANGE("Exchange"), WALLET("Wallet"), BLOCKCHAIN("Blockchain");

        final String nome;

        Contenitore(String nome) {
            this.nome = nome;
        }
    }

    /** I nomi che la vecchia finestra scriveva al posto di quello scelto dall'utente (B28). */
    static final String NOME_PERSONALIZZATO = "*Nome Personalizzato*";

    /**
     * Il nome che i movimenti avranno nel campo {@code [3]}.
     *
     * @param scelta il nome dell'exchange o del wallet, o l'etichetta della rete ({@code "Ethereum (ETH)"})
     * @param testo  per una blockchain, l'indirizzo o il nome del wallet
     * @return {@code null} se manca qualcosa
     */
    static String NomeWallet(Contenitore quale, String scelta, String testo) {
        String s = Pulito(scelta), t = Pulito(testo);
        if (s.isEmpty() || LoghiImport.isVoceSpeciale(s)) return null;
        if (quale != Contenitore.BLOCKCHAIN) return s;
        int a = s.lastIndexOf('('), b = s.lastIndexOf(')');
        return t.isEmpty() || a < 0 || b < a ? null : t + " " + s.substring(a, b + 1);
    }

    /** Il punto e virgola separa i campi dell'archivio: in un nome lo romperebbe. */
    private static String Pulito(String s) {
        return s == null ? "" : s.replace(";", " ").replaceAll("\\s+", " ").trim();
    }

    /** Il nome con cui la vecchia finestra avrebbe scritto gli stessi movimenti, {@code null} se era quello giusto. */
    static String NomeSbagliatoDiPrima(VoceImport v, Contenitore quale, String scelta) {
        if (!v.isJson() || !ChiedeWallet(v)) return null;
        if (quale == Contenitore.BLOCKCHAIN) return Pulito(scelta);
        for (String[] elenco : new String[][] {Exchanges, Wallets}) for (String n : elenco) if (n.equalsIgnoreCase(Pulito(scelta))) return null;
        return NOME_PERSONALIZZATO;
    }

    /** Quanti movimenti ha già un wallet, per dire se è nuovo. */
    static long Movimenti(String wallet) {
        return Principale.MappaCryptoWallet.values().stream().filter(v -> v[3] != null && v[3].trim().equalsIgnoreCase(wallet)).count();
    }

    // ------------------------------------------------------------------------------------------------ riconoscimento

    /** Quante righe si leggono per riconoscere un file: bastano le prime, e non dipende da quanto è lungo. */
    private static final int RIGHE_DI_PROVA = 200;

    /** @return i tipi di file possibili, il più probabile per primo. Vuoto se nessuno lo sa leggere, più di uno se vanno bene allo stesso modo. */
    static List<VoceImport> Riconosci(File file, Collection<VoceImport> voci) {
        List<VoceImport> v = Possibili(file, voci);
        if (v.size() < 2) return v;
        //il nome che il file ha quando lo si scarica: «Deposit List.csv»
        String nome = Normale(file.getName());
        List<VoceImport> dalNome = v.stream().filter(x -> x.isJson() && Normale(x.estrazione).length() >= 6 && nome.contains(Normale(x.estrazione))).toList();
        if (dalNome.size() == 1) return dalNome;
        //lo stesso formato per due exchange: quello che è già nei movimenti
        Set<String> presenti = Principale.MappaCryptoWallet.values().stream().map(x -> x[3] == null ? "" : x[3].trim().toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        List<VoceImport> usati = v.stream().filter(x -> presenti.contains(x.fornitore.toLowerCase(Locale.ROOT))).toList();
        return usati.size() == 1 ? usati : v;
    }

    private static String Normale(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static List<VoceImport> Possibili(File file, Collection<VoceImport> voci) {
        if (file == null || !file.isFile() || file.length() == 0) return List.of();
        if (file.getName().toLowerCase(Locale.ROOT).endsWith(".pdf")) return EstrattoOkx(file) ? Native(voci, NAT_OKX_CARTA) : List.of();
        Binance_Excel.Foglio excel = Binance_Excel.Leggi(file);
        if (excel != null) return ProvandoTutti(file, excel.righe().subList(0, Math.min(RIGHE_DI_PROVA, excel.righe().size())), voci);
        List<String> testa = PrimeRighe(file);
        //uno zip o un foglio di calcolo: non è testo, e provarlo riga per riga non serve
        if (testa.isEmpty() || testa.stream().anyMatch(r -> r.indexOf('\0') >= 0)) return List.of();
        String prima = testa.get(0).toLowerCase(Locale.ROOT), seconda = testa.size() > 1 ? testa.get(1).toLowerCase(Locale.ROOT) : "";
        if (prima.startsWith("date,type,status,description,merchant")) return Native(voci, NAT_MINIPAY_CARTA);
        if (prima.startsWith("timestamp,type,description,status,amount,currency,card")) return Native(voci, NAT_ETHERFI_CARTA);
        if (prima.startsWith("product,order type,product id")) return Native(voci, NAT_BINANCE_DUAL_INVESTMENT);
        if ((prima.startsWith("uid:") ? seconda : prima).startsWith("uid,date,type,asset,chain,")) return Native(voci, NAT_BYBIT_DEPOSITI_PRELIEVI, NAT_BYBIT_EU_DEPOSITI_PRELIEVI);
        switch (Binance_AutoInvest.RiconosciFile(file)) {
            case SUBSCRIPTION, REBALANCING, REDEMPTION -> {
                return Native(voci, NAT_BINANCE_AUTO_INVEST);
            }
            default -> {
            }
        }
        switch (CDC_FiatECardWallet.RiconosciFile(file)) {
            case APP -> {
                return Native(voci, NAT_CDC_APP);
            }
            case FIAT_WALLET -> {
                return Native(voci, NAT_CDC_FIAT_WALLET);
            }
            case CARD_WALLET -> {
                return Native(voci, NAT_CDC_CARTA);
            }
            default -> {
            }
        }
        return ProvandoTutti(file, testa, voci);
    }

    private static List<VoceImport> Native(Collection<VoceImport> voci, String... id) {
        return voci.stream().filter(v -> !v.isJson() && List.of(id).contains(v.idNativo)).toList();
    }

    private static boolean EstrattoOkx(File file) {
        try {
            OKX_SpeseCarta.Leggi(OKX_SpeseCarta.TestoDaPdf(Files.readAllBytes(file.toPath())), 0);
            return true;
        } catch (IOException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /**
     * Che foglio di calcolo è un file che il programma non sa leggere. Lo dice il contenuto, mai l'estensione: c'è chi chiama «.xls» un file di testo, e quello si legge.
     *
     * @return {@code null} se non è un foglio di calcolo, o se è quello di Binance ({@link Binance_Excel})
     */
    static String FoglioDiCalcolo(File file) {
        try (InputStream in = new FileInputStream(file)) {
            byte[] b = in.readNBytes(FIRMA_XLS.length);
            if (Arrays.equals(b, FIRMA_XLS)) return "file Excel";
            if (b.length < 4 || b[0] != 'P' || b[1] != 'K' || b[2] != 3 || b[3] != 4) return null;
        } catch (IOException ex) {
            return null;
        }
        try (ZipFile z = new ZipFile(file)) {
            if (z.stream().anyMatch(e -> e.getName().startsWith("xl/"))) return Binance_Excel.Leggi(file) != null ? null : "file Excel";
            ZipEntry tipo = z.getEntry("mimetype");
            if (tipo == null) return null;
            try (InputStream in = z.getInputStream(tipo)) {
                return new String(in.readNBytes(100), StandardCharsets.US_ASCII).startsWith("application/vnd.oasis.opendocument.spreadsheet") ? "file ODS" : null;
            }
        } catch (IOException ex) {
            //uno zip rovinato: resta un file che il programma non riconosce
            return null;
        }
    }

    /** I primi byte di un file Excel fino al 2003, o di uno con la password. */
    private static final byte[] FIRMA_XLS = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1};

    static final String SPIEGA_FOGLIO = "Il programma legge i file CSV. Di quelli Excel legge solo le transazioni di Binance, così come si scaricano.\nTorna nella pagina da cui l'hai scaricato e scegli CSV come tipo di file.\n"
            + "Non salvarlo in CSV con Excel, che può cambiare le date e i numeri.";

    private static List<String> PrimeRighe(File file) {
        List<String> righe = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String r;
            while (righe.size() < RIGHE_DI_PROVA && (r = br.readLine()) != null) {
                r = r.replace("\uFEFF", "").strip();
                if (!r.isEmpty()) righe.add(r);
            }
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return righe;
    }

    /** Ogni lettore sulle prime righe: resta chi ne scarta di meno, purché ne capisca almeno la metà. */
    private static List<VoceImport> ProvandoTutti(File file, List<String> testa, Collection<VoceImport> voci) {
        File prova = null;
        try {
            //il nome resta in coda: qualche lettore ne ricava il fuso
            prova = File.createTempFile("riconosci", "_" + file.getName().replaceAll("[^\\w.+() -]", "_"));
            Files.write(prova.toPath(), testa, StandardCharsets.UTF_8);
            Map<VoceImport, Double> scarto = new LinkedHashMap<>();
            for (VoceImport v : voci) {
                if (!v.isJson() && !v.isNativo(NAT_CDC_EXCHANGE) && !v.isNativo(NAT_BINANCE_REPORT)) continue;
                try {
                    Righe r = LeggiRighe(prova, v, "Prova", "UTC", false);
                    int tutte = v.isJson() ? r.lette() : r.movimenti().size() + r.scarti().size();
                    if (r.errore() == null && !r.movimenti().isEmpty() && r.scarti().size() * 2 < Math.max(1, tutte)) scarto.put(v, r.scarti().size() / (double) tutte);
                } catch (RuntimeException ex) {
                    //un lettore che non regge un file che non è il suo
                }
            }
            if (scarto.isEmpty()) return List.of();
            double minimo = Collections.min(scarto.values());
            return scarto.entrySet().stream().filter(e -> e.getValue() == minimo).map(Map.Entry::getKey)
                    .sorted(Comparator.comparing((VoceImport v) -> v.community ? 2 : v.personalizzata ? 1 : 0)).toList();
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
            return List.of();
        } finally {
            if (prova != null) prova.delete();
        }
    }

    // ------------------------------------------------------------------------------------------------ controllo

    /** Le righe che l'importazione scriverebbe, senza guardare l'archivio. */
    private record Righe(List<String[]> movimenti, int lette, List<String> scarti, String fuso, String errore) {
    }

    /**
     * Va chiamato quando non è in corso un'importazione: usa e azzera i contatori di {@link Importazioni}.
     *
     * @param prezziSalvati servono per confrontare le righe con l'archivio ({@link ProvaConfigurazioneImport#LeggiMovimenti(File, File, String, String, boolean)}), non per
     *                      riconoscere il file
     */
    private static Righe LeggiRighe(File file, VoceImport v, String wallet, String fuso, boolean prezziSalvati) {
        if (v.isJson()) {
            ProvaConfigurazioneImport.Lettura l = ProvaConfigurazioneImport.LeggiMovimenti(v.fileJson, file, wallet, fuso, prezziSalvati);
            return new Righe(l.movimenti(), l.righeLette(), l.righeScartate(), l.fuso(), l.errore());
        }
        String percorso = file.getAbsolutePath();
        Importazioni.AzzeraContatori();
        try {
            List<String[]> righe = Importazioni.SoloLettura(() -> switch (v.idNativo) {
                case NAT_CDC_APP -> Importazioni.Ex_CDCAPP_Importa(percorso, false, null);
                case NAT_CDC_EXCHANGE -> Importazioni.Ex_CryptoComExchange_Importa(percorso, false, null, false, null);
                case NAT_COINTRACKING -> Importazioni.Ex_CoinTracking_Importa(percorso, false, wallet, null, false, null);
                case NAT_TATAX_OLD -> Importazioni.Ex_Tatax_Importa(percorso, false, wallet, null, false, null);
                case NAT_BINANCE_OLD -> Importazioni.Ex_Binance_Importa(percorso, false, null, null);
                case NAT_BINANCE_REPORT -> Importazioni.Ex_BinanceTaxReport_Importa(percorso, false, null, null);
                case NAT_OKX_OLD -> Importazioni.Ex_OKX_Importa(percorso, false, null, null);
                default -> false;
            }, prezziSalvati);
            List<String> scarti = Importazioni.Sconosciuti().lines().filter(r -> !r.isBlank()).toList();
            return righe == null ? new Righe(List.of(), 0, scarti, "", "Il file non si può leggere.") : new Righe(righe, righe.size() + scarti.size(), scarti, "", null);
        } finally {
            Importazioni.AzzeraContatori();
        }
    }

    /**
     * Che cosa succederebbe importando un file.
     *
     * @param nuovi        i movimenti che entrerebbero
     * @param presenti     quelli che l'archivio ha già, con la riga del file che li descrive
     * @param giaPresenti  quante righe l'importazione lascerebbe fuori perché già presenti
     * @param nomeDiPrima  il nome sbagliato con cui {@code conNomeDiPrima} di questi movimenti sono già in archivio (B28)
     * @param fuso         vuoto se il formato non lo usa
     */
    record Controllo(int righe, List<String[]> nuovi, int giaPresenti, List<Coppia> presenti, List<String> scarti, String dal, String al, String fuso,
            String nomeDiPrima, int conNomeDiPrima, String errore) {

        /** @return quanti movimenti già classificati tornerebbero da classificare con «Sovrascrivi» */
        long TornanoDaClassificare() {
            return presenti.stream().filter(c -> !Funzioni.noData(c.archivio()[18]) && !"AU".equalsIgnoreCase(c.archivio()[22]) && !c.archivio()[18].equals(c.file()[18])).count();
        }
    }

    /** Un movimento dell'archivio e la riga del file che lo descrive. */
    record Coppia(String[] archivio, String[] file) {
    }

    /**
     * Legge tutto il file e lo confronta con l'archivio. Non scrive niente.
     *
     * @param wallet      il nome per il campo {@code [3]}, solo per chi lo chiede ({@link #ChiedeWallet})
     * @param fuso        il fuso scelto dall'utente, {@code null} per quello della configurazione o del nome del file
     * @param nomeDiPrima vedi {@link #NomeSbagliatoDiPrima}
     * @param giaContati  i movimenti nuovi degli altri file scelti insieme: la seconda copia non entrerebbe
     */
    static Controllo Controlla(File file, VoceImport v, String wallet, String fuso, String nomeDiPrima, Collection<String[]> giaContati) {
        String f = v.isJson() ? fuso != null ? fuso : FusoDi(file, v) : "";
        Righe r = LeggiRighe(file, v, wallet, f, true);
        if (r.errore() != null) return new Controllo(0, List.of(), 0, List.of(), r.scarti(), "", "", "", null, 0, r.errore());
        Set<String> chiavi = giaContati.stream().map(Importazioni::F_buildKeyMovimento).collect(Collectors.toCollection(HashSet::new));
        List<String[]> nuovi = Importazioni.F_ritornaSoloElementiNuovi(new ArrayList<>(r.movimenti())).stream().filter(x -> !chiavi.contains(Importazioni.F_buildKeyMovimento(x))).toList();
        List<Coppia> presenti = new ArrayList<>();
        Importazioni.F_riconosciMovimenti(r.movimenti(), Principale.MappaCryptoWallet.values()).collegamenti().forEach((a, b) -> presenti.add(new Coppia(a, b)));
        int conPrima = 0;
        if (nomeDiPrima != null && Movimenti(nomeDiPrima) > 0) {
            List<String[]> altri = nuovi.stream().map(x -> {
                String[] c = x.clone();
                c[3] = nomeDiPrima;
                return c;
            }).toList();
            conPrima = altri.size() - Importazioni.F_ritornaSoloElementiNuovi(new ArrayList<>(altri)).size();
        }
        String dal = r.movimenti().stream().map(x -> x[1]).min(Comparator.naturalOrder()).orElse(""), al = r.movimenti().stream().map(x -> x[1]).max(Comparator.naturalOrder()).orElse("");
        return new Controllo(r.lette(), nuovi, r.movimenti().size() - nuovi.size(), presenti, r.scarti(), Giorno(dal), Giorno(al), r.fuso() == null ? "" : r.fuso(), nomeDiPrima, conPrima, null);
    }

    private static String Giorno(String d) {
        return d.length() >= 10 ? d.substring(0, 10) : d;
    }

    /** @return il fuso con cui il file verrebbe letto, {@code null} se lo deve dire l'utente. Vuoto per gli importatori interni, che lo sanno da soli */
    static String FusoDi(File file, VoceImport v) {
        if (!v.isJson()) return "";
        ImportazioneGenerica.ConfigurazioneImport c = Configurazione(v);
        return ProvaConfigurazioneImport.FusoPerFile(c == null ? "" : c.fuso, file.getName());
    }

    static final List<String> FUSI = List.of("UTC", "UTC+1", "UTC+2", "CET", "Europe/Rome");

    // ------------------------------------------------------------------------------------------------ un file scelto

    enum Stato { LETTURA, FOGLIO, SCONOSCIUTO, SCEGLI, WALLET, FUSO, ILLEGGIBILE, ACCESSORIO, PRONTO }

    /** Un file scelto dall'utente, con quello che se ne sa e quello che l'utente ha detto. */
    static final class FileScelto {
        final File file;
        /** Il tipo di file, {@code null} finché non si sa. */
        VoceImport voce;
        /** I tipi che lo sanno leggere allo stesso modo. */
        List<VoceImport> possibili = List.of();
        /** Il tipo lo ha detto l'utente: il riconoscimento non lo cambia. */
        boolean detto;
        Contenitore contenitore = Contenitore.EXCHANGE;
        String scelta = "", testo = "";
        /** Il fuso detto dall'utente, {@code null} se non è servito chiederlo. */
        String fuso;
        boolean inLettura = true;
        Controllo controllo;
        /** Il documento con lo stesso contenuto già in archivio. */
        DocumentiFonte.Documento gia;
        /** Vedi {@link Principale_CaricaFile#FoglioDiCalcolo}: vale più del tipo scelto, perché nessuno lo sa leggere. */
        String foglio;
        /** Un Excel che si legge ({@link Binance_Excel}), ma solo con una configurazione: gli importatori interni aprono il file per conto loro e vogliono il CSV. */
        boolean excel;

        FileScelto(File file) {
            this.file = file;
        }

        String Wallet() {
            return voce == null || !ChiedeWallet(voce) ? null : NomeWallet(contenitore, scelta, testo);
        }

        Stato Stato() {
            if (inLettura) return Principale_CaricaFile.Stato.LETTURA;
            if (foglio != null) return Principale_CaricaFile.Stato.FOGLIO;
            if (voce == null) return possibili.isEmpty() ? Principale_CaricaFile.Stato.SCONOSCIUTO : Principale_CaricaFile.Stato.SCEGLI;
            if (excel && !voce.isJson()) return Principale_CaricaFile.Stato.ILLEGGIBILE;
            if (Accessorio(voce)) return Principale_CaricaFile.Stato.ACCESSORIO;
            if (ChiedeWallet(voce) && Wallet() == null) return Principale_CaricaFile.Stato.WALLET;
            if (fuso == null && FusoDi(file, voce) == null) return Principale_CaricaFile.Stato.FUSO;
            return controllo == null || controllo.errore() != null ? Principale_CaricaFile.Stato.ILLEGGIBILE : Principale_CaricaFile.Stato.PRONTO;
        }

        /** Si può importare così com'è. */
        boolean Pronto() {
            return Stato() == Principale_CaricaFile.Stato.PRONTO || Stato() == Principale_CaricaFile.Stato.ACCESSORIO;
        }

        /** Legge quello che si può leggere con quello che si sa. */
        void Controlla(Collection<String[]> giaContati) {
            controllo = null;
            foglio = FoglioDiCalcolo(file);
            excel = foglio == null && Binance_Excel.Leggi(file) != null;
            if (foglio != null || voce == null || excel && !voce.isJson() || Accessorio(voce) || ChiedeWallet(voce) && Wallet() == null || fuso == null && FusoDi(file, voce) == null) return;
            controllo = Principale_CaricaFile.Controlla(file, voce, Wallet(), fuso, NomeSbagliatoDiPrima(voce, contenitore, scelta), giaContati);
        }

        EsecuzioneImport.Da DaImportare() {
            String f = fuso != null ? fuso : FusoDi(file, voce);
            return new EsecuzioneImport.Da(file, voce, Wallet(), contenitore == Contenitore.BLOCKCHAIN, f == null ? "" : f);
        }

        /** Che file è, detto in una riga. */
        String CheFile() {
            return switch (Stato()) {
                case LETTURA -> "Lettura in corso";
                case FOGLIO -> "È un " + foglio + ", serve il CSV";
                case SCONOSCIUTO -> "Il programma non lo riconosce: scegli da dove arriva";
                case SCEGLI -> possibili.stream().map(v -> v.fornitore).distinct().count() == 1
                        ? possibili.get(0).fornitore + ", " + possibili.stream().map(v -> DiVoce(v).nome().toLowerCase(Locale.ROOT)).collect(Collectors.joining(" o ")) + ": i file hanno la stessa forma"
                        : possibili.stream().map(v -> v.fornitore).distinct().collect(Collectors.joining(" o ")) + ": i file hanno la stessa forma";
                default -> NomeCompleto(voce) + (detto ? "" : ", riconosciuto");
            };
        }

        /** Che cosa contiene, o che cosa manca per saperlo. */
        String Fatti() {
            return switch (Stato()) {
                case LETTURA -> "";
                case FOGLIO -> "Scaricalo di nuovo in formato CSV";
                case SCONOSCIUTO, SCEGLI -> "Scegli che cosa contiene";
                case WALLET -> "Scegli di chi sono i movimenti";
                case FUSO -> "Scegli il fuso degli orari";
                case ILLEGGIBILE -> controllo == null ? excel ? "Il file è un Excel, questo tipo si legge solo in CSV" : "Non si può leggere" : controllo.errore();
                case ACCESSORIO -> "Completa i movimenti che hai già";
                case PRONTO -> controllo.dal().isEmpty() ? "Nessun movimento" : (controllo.dal().equals(controllo.al()) ? "Il " + FunzioniDate.DataItaliana(controllo.dal())
                        : "Dal " + FunzioniDate.DataItaliana(controllo.dal()) + " al " + FunzioniDate.DataItaliana(controllo.al())) + ", "
                        + Quanti(controllo.righe(), "riga", "righe");
            };
        }
    }

    /** Il testo del pulsante che importa. */
    static String Importa(List<FileScelto> file, boolean sovrascrivi) {
        List<FileScelto> conta = file.stream().filter(f -> f.Stato() == Stato.PRONTO).toList();
        if (conta.isEmpty()) return file.stream().allMatch(FileScelto::Pronto) && !file.isEmpty() ? "Continua" : "Importa";
        if (sovrascrivi) return "Importa e sovrascrivi";
        long nuovi = conta.stream().mapToLong(f -> f.controllo.nuovi().size()).sum();
        return nuovi == 0 ? "Importa lo stesso" : "Importa " + Quanti(nuovi, "movimento", "movimenti");
    }

    /** Che cosa manca per importare, o che cosa succede dopo. */
    static String Nota(List<FileScelto> file, boolean sovrascrivi) {
        FileScelto manca = file.stream().filter(f -> f.Stato() != Stato.LETTURA && !f.Pronto()).findFirst().orElse(null);
        if (manca != null) {
            return "Per " + manca.file.getName() + " " + switch (manca.Stato()) {
                case FOGLIO -> "scarica il CSV";
                case WALLET -> "scegli di chi sono i movimenti";
                case FUSO -> "scegli il fuso";
                case ILLEGGIBILE -> "scegli un altro tipo di file";
                default -> "scegli che cosa contiene";
            } + ", o toglilo dall'elenco.";
        }
        if (file.stream().anyMatch(f -> f.Stato() == Stato.LETTURA)) return "Lettura in corso.";
        List<FileScelto> conta = file.stream().filter(f -> f.Stato() == Stato.PRONTO).toList();
        if (!conta.isEmpty() && !sovrascrivi && conta.stream().allMatch(f -> f.controllo.nuovi().isEmpty())) return "Non c'è niente di nuovo.\nImportando, il programma ricontrolla solo gli abbinamenti.";
        return "Poi si può ancora tornare indietro, con Annulla in Transazioni.";
    }

    /** Quello che è bene sapere prima di importare un file: titolo, testo e se è un problema. */
    record Avviso(String titolo, String testo, boolean problema) {
    }

    static List<Avviso> Avvisi(FileScelto f, boolean sovrascrivi) {
        List<Avviso> l = new ArrayList<>();
        if (f.voce == null || f.inLettura || f.foglio != null) return l;
        VoceImport v = f.voce;
        if (f.Stato() == Stato.ACCESSORIO) {
            l.add(new Avviso("Non aggiunge movimenti", DiVoce(v).sotto() + (v.isNativo(NAT_BYBIT_DEPOSITI_PRELIEVI) || v.isNativo(NAT_BYBIT_EU_DEPOSITI_PRELIEVI) || v.isNativo(NAT_BINANCE_DUAL_INVESTMENT)
                    ? "\nQuanti ne completa lo vedi nel resoconto." : v.isNativo(NAT_CDC_CARTA) || v.isNativo(NAT_CDC_FIAT_WALLET) ? "" : "\nPrima di scrivere ti dice che cosa cambia."), false));
        }
        VoceImport sembra = f.detto && !f.possibili.isEmpty() && !f.possibili.contains(v) ? f.possibili.get(0) : null;
        if (sembra != null && !(sembra.fornitore.equals(v.fornitore) && DiVoce(v).nome().contains("storico"))) {
            l.add(new Avviso("Sembra un altro file", "Il contenuto è quello di «" + NomeCompleto(sembra) + "».\nControlla di aver scelto quello giusto.", true));
        }
        Controllo c = f.controllo;
        if (c != null && c.errore() == null) {
            if (c.conNomeDiPrima() > 0) {
                l.add(new Avviso((c.conNomeDiPrima() == 1 ? "Un movimento lo hai" : Numero(c.conNomeDiPrima()) + " movimenti li hai") + " già, con un altro nome",
                        "Una versione precedente " + (c.conNomeDiPrima() == 1 ? "lo ha" : "li ha") + " messi sotto «" + c.nomeDiPrima() + "» invece che sotto «" + f.Wallet()
                        + "».\nImportando entrerebbero una seconda volta: elimina prima quelli vecchi, da Opzioni, Pulizie.", true));
            }
            if (!c.scarti().isEmpty()) {
                List<String> m = Motivi(c.scarti(), 3);
                l.add(new Avviso(c.scarti().size() == 1 ? "Una riga che il programma non conosce" : Numero(c.scarti().size()) + " righe che il programma non conosce",
                        (m.isEmpty() ? "" : String.join(", ", m) + ".\n") + (c.scarti().size() == 1 ? "Non entra nei movimenti. Dopo l'importazione puoi segnalarla all'autore." : "Non entrano nei movimenti. Dopo l'importazione puoi segnalarle all'autore."), true));
            }
            if (sovrascrivi) {
                long t = c.TornanoDaClassificare();
                if (t > 0) {
                    l.add(new Avviso(t == 1 ? "Un movimento torna da classificare" : Numero(t) + " movimenti tornano da classificare",
                            "Li avevi già classificati: sovrascrivendo prendono la forma che hanno nel file, e la classificazione si perde.", true));
                }
            }
            long d = DaClassificare(c.nuovi());
            if (d > 0) {
                l.add(new Avviso(d == 1 ? "Un deposito o prelievo di cripto" : Numero(d) + " depositi e prelievi di cripto",
                        (d == 1 ? "Resterà" : "Resteranno") + " da classificare, se il programma non trova l'altro capo del trasferimento.", false));
            }
        }
        if (f.gia != null) {
            l.add(new Avviso("Questo file lo hai già caricato", "Il " + new java.text.SimpleDateFormat("dd/MM/yyyy").format(new java.util.Date(f.gia.DataImport))
                    + (f.gia.NomeOriginale.equals(f.file.getName()) ? "" : ", con il nome " + f.gia.NomeOriginale) + ".", false));
        }
        if (InProva(v)) l.add(new Avviso("Formato in prova", "Il programma lo ha letto su pochi file veri. Dopo l'importazione controlla le giacenze.", false));
        if (v.community) l.add(new Avviso("Configurazione della community", "L'ha scritta un altro utente. Guarda i movimenti prima di importarli.", false));
        return l;
    }

    // ------------------------------------------------------------------------------------------------ parole

    private static final Map<String, String> CATEGORIE = Map.ofEntries(Map.entry("SC", "Scambi"), Map.entry("RW", "Premi e interessi"), Map.entry("DC", "Depositi di cripto"),
            Map.entry("PC", "Prelievi di cripto"), Map.entry("AC", "Acquisti"), Map.entry("VC", "Vendite"), Map.entry("CM", "Commissioni"), Map.entry("DF", "Versamenti dalla banca"),
            Map.entry("PF", "Prelievi verso la banca"), Map.entry("SF", "Cambi di valuta"), Map.entry("TI", "Spostamenti interni"));

    /** Quanti movimenti per tipo, dal più numeroso. */
    static Map<String, Long> PerTipo(Collection<String[]> movimenti) {
        Map<String, Long> m = movimenti.stream().collect(Collectors.groupingBy(v -> CATEGORIE.getOrDefault(Principale_TransazioniVista.Categoria(v), "Altri movimenti"), TreeMap::new, Collectors.counting()));
        Map<String, Long> r = new LinkedHashMap<>();
        m.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).forEach(e -> r.put(e.getKey(), e.getValue()));
        return r;
    }

    static long DaClassificare(Collection<String[]> movimenti) {
        return movimenti.stream().filter(Principale_Errori::NonClassificato).count();
    }

    /**
     * Perché delle righe sono rimaste fuori, senza ripetizioni: la causale che il programma non conosce quando la riga la dice.
     *
     * @return al massimo {@code quanti} motivi
     */
    static List<String> Motivi(Collection<String> scarti, int quanti) {
        Set<String> m = new LinkedHashSet<>();
        for (String r : scarti) {
            int due = r.indexOf(':'), barra = r.indexOf(" | ");
            if (r.startsWith("CAUSALE SCONOSCIUTA") && due > 0) m.add("«" + r.substring(due + 1, barra > due ? barra : r.length()).trim() + "»");
            else if (r.startsWith("DATA NON PARSABILE") || r.startsWith("FORMATO DATA ERRATO")) m.add("una data che non si legge");
            else if (barra > 0 && barra < 60) m.add(r.substring(0, barra).toLowerCase(Locale.ROOT));
        }
        return m.stream().limit(quanti).toList();
    }

    static String Numero(long n) {
        return String.format(Locale.ITALY, "%,d", n);
    }

    static String Quanti(long n, String uno, String molti) {
        return n == 1 ? "1 " + uno : Numero(n) + " " + molti;
    }

    /** Quando è stato caricato l'ultimo file di ogni tipo: dall'{@code Origine} del documento (il nome della configurazione o dell'importatore) alla data. */
    static Map<String, Long> UltimiCaricamenti() {
        Map<String, Long> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (DocumentiFonte.Documento d : DocumentiFonte.Elenco()) if (d.Origine != null) m.merge(d.Origine, d.DataImport, Math::max);
        return m;
    }

    /** L'{@code Origine} che i documenti di questo tipo hanno in archivio. */
    static String Origine(VoceImport v) {
        if (v.isJson()) return v.fileJson.getName();
        return switch (v.idNativo) {
            case NAT_CDC_APP -> "Crypto.com App CSV";
            case NAT_CDC_EXCHANGE -> "Crypto.com Exchange CSV";
            case NAT_COINTRACKING -> "CoinTracking CSV";
            case NAT_TATAX_OLD -> "Tatax CSV";
            case NAT_BINANCE_OLD -> "Binance CSV (formato storico)";
            case NAT_BINANCE_REPORT -> "Binance Financial Report";
            case NAT_OKX_OLD -> "OKX CSV (formato storico)";
            case NAT_BINANCE_DUAL_INVESTMENT -> "Binance Dual Investment";
            case NAT_MINIPAY_CARTA -> "MiniPay carta";
            case NAT_ETHERFI_CARTA -> "ether.fi carta";
            case NAT_OKX_CARTA -> "OKX carta";
            default -> "";
        };
    }
}
