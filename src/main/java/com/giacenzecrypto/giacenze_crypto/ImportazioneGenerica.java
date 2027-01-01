package com.giacenzecrypto.giacenze_crypto;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoField;

/**
 * Importatore CSV generico guidato da configurazione JSON.
 *
 * <p>
 * Questa classe permette di leggere file CSV provenienti da exchange o wallet
 * eterogenei senza dover creare ogni volta una nuova classe di importazione
 * dedicata. Il comportamento dell'import viene descritto tramite un file JSON
 * che definisce struttura del CSV, mappatura delle causali, regole sul segno,
 * eventuali rinominhe delle monete e criteri di consolidamento delle righe.</p>
 *
 * <p>
 * Il flusso generale è il seguente:</p>
 * <ol>
 * <li>Lettura della configurazione JSON.</li>
 * <li>Lettura e validazione del CSV.</li>
 * <li>Ordinamento cronologico delle righe valide.</li>
 * <li>Raggruppamento per ID transazione e vicinanza temporale.</li>
 * <li>Consolidamento del gruppo in uno o più movimenti interni compatibili con
 * il formato usato da {@code MovimentiCrypto}.</li>
 * <li>Scrittura finale dei movimenti nella struttura applicativa.</li>
 * </ol>
 *
 * <p>
 * La logica di raggruppamento supporta una tolleranza temporale parametrica:
 * tale tolleranza può essere applicata a tutte le causali oppure solo ad un
 * sottoinsieme specificato in {@code causaliDifferite}. Questo consente di
 * gestire CSV in cui righe appartenenti allo stesso scambio arrivano con
 * timestamp leggermente diversi.</p>
 */
public class ImportazioneGenerica {

    
    public static boolean importa(String fileCSV, String fileConfigurazione,
        boolean sovrascriEsistenti, Download progressb) {
    return importa(fileCSV, fileConfigurazione, sovrascriEsistenti, progressb, null, null);
}

    public static boolean importa(String fileCSV, String fileConfigurazione,
        boolean sovrascriEsistenti, Download progressb, String nomeExchangeOverride) {
    return importa(fileCSV, fileConfigurazione, sovrascriEsistenti, progressb, nomeExchangeOverride, null);
}

    /**
     * Legge il fuso orario dichiarato in una riga di intestazione, nella forma {@code <etichetta><fuso>}: per
     * gli export OKX {@code "UID:123,Account Type:Main,Time Zone:UTC+8"} con etichetta {@code "Time Zone:"}.
     * Il valore finisce alla prima virgola o al primo punto e virgola. Accetta solo {@code UTC}/{@code GMT}
     * con o senza scostamento ({@code UTC+8}, {@code UTC-3:30}) e lo restituisce normalizzato
     * ({@code "UTC+08:00"}, {@code "UTC"}), che {@code risolviFuso} sa leggere. Restituisce {@code null} se
     * l'etichetta non c'e' o il valore non e' un fuso riconosciuto: chi chiama tiene allora il fuso che aveva.
     */
    static String estraiFusoDaRigaIntestazione(String riga, String etichetta) {
        if (riga == null || etichetta == null || etichetta.isBlank()) return null;
        int i = riga.toLowerCase().indexOf(etichetta.toLowerCase());
        if (i < 0) return null;
        String v = riga.substring(i + etichetta.length()).split("[,;]", 2)[0].replace("\"", "").trim();
        Matcher m = Pattern.compile("(?i)(?:UTC|GMT)(?:([+-])(\\d{1,2})(?::(\\d{2}))?)?").matcher(v);
        if (!m.matches()) return null;
        if (m.group(1) == null) return "UTC";
        try {
            int ore = Integer.parseInt(m.group(2));
            int minuti = m.group(3) == null ? 0 : Integer.parseInt(m.group(3));
            int segno = m.group(1).equals("-") ? -1 : 1;
            ZoneOffset o = ZoneOffset.ofHoursMinutes(segno * ore, segno * minuti);
            return o.equals(ZoneOffset.UTC) ? "UTC" : "UTC" + o.getId();
        } catch (Exception ex) {
            return null;
        }
    }

    /**
     * Cerca nel nome del file pattern di fuso orario come UTC, UTC+1, UTC+2, CET.
     * Restituisce il pattern trovato (es. "UTC+1", "CET") oppure null.
     */
    public static String estraiTZdaNomeFile(String nomeFile) {
        if (nomeFile == null || nomeFile.isBlank()) return null;
        Pattern p = Pattern.compile("(?i)\\b(UTC[+-]\\d{1,2}(?::\\d{2})?|UTC|CET)\\b");
        //Pattern p = Pattern.compile("\\(UTC([+-]?\\d*)\\)");
        Matcher m = p.matcher(nomeFile);
        if (m.find()) {
            return m.group(1).toUpperCase();
        }
        return null;
    }
    
    
    
    /**
     * Importa un file CSV utilizzando una configurazione JSON esterna.
     *
     * <p>
     * Il metodo esegue l'intero flusso di importazione:</p>
     * <ol>
     * <li>azzera i contatori globali di importazione;</li>
     * <li>carica il file di configurazione JSON;</li>
     * <li>legge e valida le righe del CSV;</li>
     * <li>raggruppa le righe per ID transazione;</li>
     * <li>applica, se previsto, una tolleranza temporale tra righe dello stesso
     * gruppo;</li>
     * <li>consolida ogni gruppo in movimenti finali;</li>
     * <li>scrive i movimenti nel formato atteso dall'applicazione.</li>
     * </ol>
     *
     * <p>
     * La tolleranza temporale è espressa in secondi nel JSON tramite
     * {@code tolleranzaSecondiConsolidamento}. Se {@code causaliDifferite} è
     * vuoto, la tolleranza viene applicata a tutte le causali; se invece
     * contiene valori, la tolleranza viene applicata solo ai gruppi che
     * coinvolgono almeno una di quelle causali. Negli altri casi il
     * consolidamento richiede timestamp identico.</p>
     *
     * <p>
     * Il metodo aggiorna anche gli indicatori di avanzamento e i contatori
     * globali usati dall'applicazione.</p>
     *
     * @param fileCSV percorso del file CSV da importare
     * @param fileConfigurazione percorso del file JSON contenente le regole di
     * importazione
     * @param sovrascriEsistenti se {@code true}, consente la sovrascrittura dei
     * movimenti già presenti
     * @param progressb oggetto opzionale per il reporting dell'avanzamento; può
     * essere {@code null}
     * @param nomeExchangeOverride
     * @return {@code true} se l'importazione termina correttamente,
     * {@code false} in caso di errore
     */
    public static boolean importa(String fileCSV, String fileConfigurazione,
            boolean sovrascriEsistenti, Download progressb, String nomeExchangeOverride, String fusoOverride) {

        Importazioni.AzzeraContatori();

        ConfigurazioneImport cfg;
        try {
            cfg = ConfigurazioneImport.carica(fileConfigurazione);
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }

        if (nomeExchangeOverride != null && !nomeExchangeOverride.isBlank()) {
            cfg.nomeExchange = nomeExchangeOverride;
        }
        if (fusoOverride != null && !fusoOverride.isBlank()) {
            cfg.fuso = fusoOverride;
        }
        
        List<String[]> righe;
        try {
            righe = leggiCSV(fileCSV, cfg);
  /*          if (righe.isEmpty()) {
    Importazioni.movimentiSconosciuti +=
        "=== NESSUNA RIGA VALIDA LETTA DAL CSV ===\n" +
        "Verificare: separatore='" + cfg.separatore + "', " +
        "encoding='" + cfg.encoding + "', " +
        "righeIntestazione=" + cfg.righeIntestazione + "\n";
    return true; // torna true per mostrare il resoconto
}*/
      /*      Importazioni.AccodaSconosciuti("=== RIGHE LETTE: " + righe.size() + " ===\n");*/
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }

        boolean esito = importaRighe(righe, cfg, sovrascriEsistenti, progressb, false);
        // Credit Line di Nexo (NexoCreditLine): prestiti dal fido e restituzioni in euro, sull'intero archivio come i giroconti, anche
        // con zero movimenti aggiunti. Serve il file intero (anche le righe ignorate dalla configurazione), quindi sta qui e non in importaRighe
        if (esito && NexoCreditLine.EXCHANGE.equalsIgnoreCase(cfg.nomeExchange) && NexoCreditLine.ClassificaDopoImport(fileCSV) > 0) {
            Principale.TabellaCryptodaAggiornare = true;
        }
        return esito;
    }

    /**
     * Seconda meta' di {@link #importa}: dalle righe gia' lette e ordinate ({@link #ordinaRighe}) fino alla
     * scrittura in archivio. Esiste a parte per chi le righe non le legge da un file ma le costruisce da una
     * API nello stesso formato del CSV ({@link Bitget_API}): stesse causali, stesso consolidamento, stessa
     * deduplica. I contatori di {@link Importazioni} vanno azzerati dal chiamante, prima di produrre le righe.
     *
     * @param consolidaAllUltimaRiga data della riga sintetica di {@link #consolidaCausaliPerGiorno}: quella
     *        dell'ultima riga del giorno invece che della prima (vedi li')
     */
    static boolean importaRighe(List<String[]> righe, ConfigurazioneImport cfg, boolean sovrascriEsistenti,
            Download progressb, boolean consolidaAllUltimaRiga) {

        // Chiavi della config che questa versione non conosce: un avviso nel resoconto, non un errore
        Importazioni.ChiaviConfigSconosciute.addAll(cfg.chiaviSconosciute);
        Importazioni.TipiConfigSconosciuti.addAll(cfg.tipiSconosciuti);

        // Prelievi annullati (Bybit 'Withdrawal Canceled'): la coppia prelievo/annullamento non entra
        righe = scartaAnnullamenti(righe, cfg);

        // Pre-consolidamento per (giorno, moneta) delle causali indicate (micro-interessi Bitget & c.)
        righe = consolidaCausaliPerGiorno(righe, cfg, consolidaAllUltimaRiga);

        // Esecuzioni dei contratti derivati (contrattiDerivati): lette ora, prima del raggruppamento, i token si creano dopo la scrittura
        List<DerivatiDaCsv.Esecuzione> esecuzioniDerivati = DerivatiDaCsv.Leggi(righe, cfg);

        if (progressb != null) {
            progressb.SetMassimo(righe.size());
            progressb.SetAvanzamento(0);
        }

        List<String[]> listaCompleta = new ArrayList<>();
        List<String[]> movimentiDifferiti = new ArrayList<>();

        //Pre-scarico prezzi: qui le righe del CSV sono tutte lette e gia' consolidate, quindi
        //l'insieme di cio' che verra' valorizzato e' noto in anticipo. Chiederlo a lotti costa
        //~188 ms per quotazione invece dei ~3.300 ms di un processo Node per volta.
        //Non si puo' riusare Prezzi.PreScaricaPrezzi, che vuole movimenti gia' formati: qui i
        //movimenti nascono dopo, dentro costruisciMovimenti, e data e monete si leggono dalla
        //configurazione. Raccogliere DOPO consolidaCausaliPerGiorno e' voluto: quella somma le
        //quantita' ma non tocca data ne' moneta, quindi le coppie sono esattamente quelle che
        //verranno poi cercate.
        PreScaricaPrezziDaRighe(righe, cfg, progressb);
        if (progressb != null) {
            progressb.SetLabel("Importazione in corso...");
            progressb.SetMassimo(righe.size());
            progressb.SetAvanzamento(0);
        }

        int righeFatte = 0;
        for (List<String[]> gruppo : raggruppaRighe(righe, cfg)) {
            if (progressb != null && progressb.FineThread) {
                return false;
            }
            listaCompleta.addAll(consolidaGruppo(gruppo, cfg, movimentiDifferiti));
            righeFatte += gruppo.size();
            if (progressb != null) {
                progressb.SetAvanzamento(righeFatte);
            }
        }

       /* Importazioni.movimentiSconosciuti +=
    "=== MOVIMENTI DA SCRIVERE: " + listaCompleta.size() + " ===\n";*/

        // Snapshot PRIMA della scrittura: quali ID di movimentiDifferiti sono già in mappa da un import
        // precedente (vero re-import della stessa causale SCAMBIO DIFFERITO). Va preso ora: dopo la
        // scrittura un movimento appena inserito da questo stesso import e uno che c'era già da prima
        // sono indistinguibili guardando la sola MappaCryptoWallet (vedi Importazioni.ConsolidaMovimentiDifferiti).
        Set<String> differitiGiaEsistenti = new HashSet<>();
        for (String[] r : movimentiDifferiti) {
            if (Principale.MappaCryptoWallet.get(r[0]) != null) differitiGiaEsistenti.add(r[0]);
        }

        int[] insScart = Importazioni.ScriviListaSuMappaCrypto(listaCompleta, sovrascriEsistenti);
        Importazioni.TransazioniAggiunte = insScart[0];
        Importazioni.TrasazioniScartate = insScart[1];
        Importazioni.Transazioni = insScart[0] + insScart[1];

        // Va fatto DOPO la scrittura: CreaMovimentiScambioCryptoDifferito rilegge i movimenti da
        // MappaCryptoWallet per ID (li rimuove e li rinumera), quindi prima della scrittura li
        // troverebbe null - stesso ordine di Importazioni.Ex_Binance_Importa/Ex_OKX_ConsolidaPerOrdine.
        if (!movimentiDifferiti.isEmpty()) {
            Importazioni.ConsolidaMovimentiDifferiti(movimentiDifferiti, sovrascriEsistenti, cfg.minutiScambioDifferito, differitiGiaEsistenti);
        }

        // Token dei contratti derivati e collegamento con le righe del profitto (DerivatiDaCsv): dopo la scrittura, anche per le righe
        // gia' in archivio, cosi' reimportare il file aggiunge i token ai movimenti importati prima
        if (!esecuzioniDerivati.isEmpty()) {
            DerivatiDaCsv.Applica(esecuzioniDerivati, cfg);
        }

        // Anche con zero movimenti aggiunti : gira sull'intero archivio, quindi reimportare il file
        // sistema i giroconti gia' in archivio, e l'altra meta' puo' essere arrivata da un import
        // precedente dell'altro wallet.
        int giroconti = GirocontiFiat.Abbina(cfg.nomeExchange, cfg.girocontoFiat);
        if (giroconti > 0) {
            GirocontiFiat.AbbinatiImportazione += giroconti;
            Principale.TabellaCryptodaAggiornare = true;
        }

        // Lo scambio fatto dalle pool interne (PoolInterne): come i giroconti, sull'intero archivio dell'exchange, quindi
        // reimportare il file completa anche i ritiri gia' in archivio
        if (!cfg.sottoWalletPool.isEmpty()) {
            PoolInterne.Chiudi(cfg.nomeExchange, cfg.sottoWalletPool, cfg.walletSpecularePerCausale);
        }

        if (Importazioni.TransazioniAggiunte > 0) {
            Principale.TabellaCryptodaAggiornare = true;
        }
        return true;
    }

    // -------------------------------------------------------------------------
    // LETTURA CSV
    // -------------------------------------------------------------------------
    /**
     * Legge il file CSV, ne filtra le righe utili e restituisce una lista di
     * record validati.
     *
     * <p>
     * La lettura avviene in tre fasi:</p>
     * <ol>
     * <li><b>Estrazione righe utili</b>: rimuove righe vuote, BOM, intestazioni
     * e separatori fittizi.</li>
     * <li><b>Validazione</b>: effettua lo split sui campi, verifica la presenza
     * della data e controlla che la data sia interpretabile.</li>
     * <li><b>Ordinamento</b>: ordina cronologicamente le righe valide in modo
     * da rendere deterministico il successivo raggruppamento.</li>
     * </ol>
     *
     * <p>
     * Le righe non valide vengono scartate e registrate nei contatori di
     * scarto.</p>
     *
     * @param fileCSV percorso del file CSV sorgente
     * @param cfg configurazione di importazione da applicare
     * @return lista delle righe valide già splittate in array di colonne
     * @throws IOException se si verifica un errore di lettura del file
     */
    static List<String[]> leggiCSV(String fileCSV, ConfigurazioneImport cfg) throws IOException {
        List<String> righeRaw = new ArrayList<>();
        List<String[]> risultato = new ArrayList<>();
        String sep = cfg.separatore;
        String encoding = cfg.encoding != null ? cfg.encoding : "UTF-8";

        //Colonne della riga di intestazione, -1 se il file non ne ha una: una riga di dati che ne ha di piu' e' stata
        //spezzata da un separatore dentro un valore senza virgolette (12,5 in un CSV separato da virgole)
        int colonneIntestazione = -1;
        //Le stesse contando anche quelle vuote in coda: il campo in piu' di 12,5 puo' cadere in una colonna vuota
        int campiIntestazione = -1;

        //L'esportazione di Binance in Excel da' le stesse righe del suo CSV. Il fuso scritto nel file vince, come piu' sotto
        Binance_Excel.Foglio excel = Binance_Excel.Leggi(new java.io.File(fileCSV));
        if (excel != null && excel.fuso() != null) {
            cfg.fuso = excel.fuso();
        }

        // FASE 1 – estraggo le righe con dati
        try (BufferedReader br = new BufferedReader(excel != null ? new java.io.StringReader(String.join("\n", excel.righe()))
                : new InputStreamReader(new FileInputStream(fileCSV), encoding))) {
            String riga;
            int numRiga = 0;
            while ((riga = br.readLine()) != null) {
                numRiga++;
                if (riga == null) {
                    continue;
                }
                riga = riga.replaceAll("\uFEFF", "").trim();
                if (riga.isBlank()) {
                    continue;
                }
                if (numRiga <= cfg.righeIntestazione) {
                    //Il fuso scritto nel file vince su quello della configurazione e su quello scelto
                    //all'import, sempre: e' uno scostamento fisso (OKX non applica l'ora legale, verificato
                    //su due export UTC+2 e UTC+8 delle stesse operazioni a cavallo del 25/10/2026)
                    String fusoFile = estraiFusoDaRigaIntestazione(riga, cfg.fusoDaIntestazione);
                    if (fusoFile != null) {
                        cfg.fuso = fusoFile;
                    }
                    if (numRiga == cfg.rigaIntestazione && cfg.autoDetectColonne) {
                        cfg.risolviColonneDaIntestazione(splitCsvRispettoVirgolette(riga, sep));
                    }
                    if (numRiga == cfg.rigaIntestazione) {
                        String[] intestazione = splitCsvRispettoVirgolette(riga, sep);
                        colonneIntestazione = colonnePiene(intestazione);
                        campiIntestazione = intestazione.length;
                    }
                    continue;
                }
                if (riga.replace("\"", "").matches("[-,]+")) {
                    continue;
                }
                righeRaw.add(riga);
            }
        }

        // FASE 2 – splitto e valido
        cfg.ControllaRegoleRiga(); //l'autodetect puo' aver spostato la colonna della data
        //Il confronto vale solo se quella riga e' davvero l'intestazione, cioe' copre le colonne che si leggono: una
        //riga di titolo al suo posto ("Report dal...") farebbe scartare tutto
        if (colonneIntestazione <= Math.max(cfg.colonnaData, Math.max(cfg.colonnaMoneta, cfg.colonnaQuantita))) {
            colonneIntestazione = -1;
        }
        boolean primaDataLetta = false;
        for (String r : righeRaw) {
            String[] campi = splitCsvRispettoVirgolette(r, sep);
            if (campi.length <= cfg.colonnaData) {
                scarta("RIGA TROPPO CORTA", r);
                continue;
            }
            String dataStr = safe(campi, cfg.colonnaData);
            String dataNorm = cfg.normalizzaData(dataStr);
            if (dataStr == null || dataStr.isBlank()) {
                scarta("DATA NON VALIDA", r);
                continue;
            }
            long dataLong = cfg.convertiDataInMillis(dataStr);
            if (dataLong <= 0) {
                //Una riga di testa in piu' di quelle dichiarate (la vera intestazione, una riga di titolo): e'
                //prima del primo dato e al posto della data ha un testo senza nemmeno una cifra. Non e' un
                //movimento perso, quindi non va fra le sconosciute.
                if (!primaDataLetta && RigaDiTesta(campi, cfg.colonnaData)) {
                    continue;
                }
                scarta("DATA NON PARSABILE", r);
                continue;
            }
            primaDataLetta = true;
            //Dopo la data: una riga di testa o di preambolo resta "DATA NON PARSABILE" o saltata, come prima
            if (colonneIntestazione > 0 && colonnePiene(campi) > colonneIntestazione) {
                scarta("PIU' COLONNE DELL'INTESTAZIONE (" + colonnePiene(campi) + " invece di " + colonneIntestazione
                        + "): un separatore dentro un valore senza virgolette, per esempio la virgola decimale", r);
                continue;
            }
            //Una colonna numerica intera seguita da sole cifre (12,5 spezzato in 12 e 5) con piu' campi dell'intestazione:
            //il 5 e' finito in una colonna vuota in coda (Remark), quindi le colonne piene sono quelle dell'intestazione.
            //A pari campi (riga scritta a mano senza il separatore finale) non si riconosce: negli export veri una
            //commissione 0 seguita da un'altra colonna 0 ha la stessa forma (Bitget, KuCoin, verificato il 2026-11-06)
            if (colonneIntestazione > 0 && campi.length > campiIntestazione && numeroSpezzato(campi, cfg)) {
                scarta("NUMERO SPEZZATO DAL SEPARATORE: una virgola decimale senza virgolette", r);
                continue;
            }
            //Trasformazioni della riga, in quest'ordine: coppia, colonne calcolate (possono usare le colonne della
            //coppia), regole di riga (possono leggere le colonne calcolate). Senza le chiavi la riga resta com'e'.
            if (cfg.colonnaCoppia >= 0) {
                campi = espandiCoppia(campi, cfg);
                if (campi == null) {
                    scarta("COPPIA NON VALIDA", r);
                    continue;
                }
            }
            for (ConfigurazioneImport.ColonnaCalcolata c : cfg.colonneCalcolate) {
                campi = conColonna(campi, c.colonna());
                campi[c.colonna()] = calcola(c.operazione(), safe(campi, c.a()), safe(campi, c.b()));
            }
            boolean scartata = false;
            for (ConfigurazioneImport.RegolaRiga g : cfg.regoleRiga) {
                if (!g.vale(campi)) continue;
                if (g.scarta()) {
                    scartata = true;
                    break;
                }
                campi = conColonna(campi, g.colonnaImposta());
                campi[g.colonnaImposta()] = g.valore();
            }
            if (scartata) {
                scarta("REGOLA DI RIGA", r);
                continue;
            }
            //Un numero che non si legge veniva saltato in silenzio piu' avanti (la quantita') o preso cosi' com'era
            //(il controvalore): la riga deve finire fra gli scarti, dove l'utente la vede
            String illeggibile = numeroIlleggibile(campi, cfg);
            if (illeggibile != null) {
                scarta("NUMERO NON LEGGIBILE: " + illeggibile, r);
                continue;
            }
            risultato.add(campi);
        }

        // FASE 3 – ordino per data
        ordinaRighe(risultato, cfg);
        return risultato;
    }

    /**
     * Ordina le righe per data, a parita' per colonna di raggruppamento e poi per identificativo di riga.
     * Il raggruppamento a valle e' su righe consecutive, quindi chi costruisce le righe da sé (l'import
     * via API di {@link Bitget_API}) deve passare di qui come la lettura del CSV.
     */
    static void ordinaRighe(List<String[]> risultato, ConfigurazioneImport cfg) {
        //A parità di data si ordina anche per colonna di raggruppamento, quando ne è configurata una
        //diversa dall'identificativo: il raggruppamento a valle è su righe CONSECUTIVE, e negli export le
        //gambe di ordini diversi allo stesso secondo sono interlacciate (verificato su un export OKX:
        //piu' righe di ordini distinti, in ordine sparso). Senza questo pareggio ogni ordine
        //verrebbe spezzato. Non si tocca l'ordinamento degli altri formati, dove la colonna non c'è.
        int colonnaGruppo = cfg.colonnaIDGruppo;
        int colonnaID = cfg.colonnaIDTransazione;
        risultato.sort((a, b) -> {
            long da = cfg.convertiDataInMillis(safe(a, cfg.colonnaData));
            long db = cfg.convertiDataInMillis(safe(b, cfg.colonnaData));
            int cmp = Long.compare(da, db);
            if (cmp != 0 || colonnaGruppo < 0) return cmp;
            cmp = safe(a, colonnaGruppo).compareTo(safe(b, colonnaGruppo));
            if (cmp != 0 || colonnaID < 0) return cmp;
            //Terzo criterio, l'identificativo di riga: dentro un ordine eseguito in piu' parti decide quale
            //gamba entra per prima nell'accumulatore, e quindi quale identificativo finisce nel movimento
            //consolidato. L'import via API ordina gia' per (data, billId), quindi senza questo pareggio le due
            //strade potrebbero scegliere gambe diverse e produrre due [24] diversi per lo stesso scambio.
            return safe(a, colonnaID).compareTo(safe(b, colonnaID));
        });
    }

    /**
     * Divide una riga CSV grezza sul separatore configurato, rispettando le virgolette: un
     * separatore che compare dentro una coppia di {@code "} non chiude il campo. Le virgolette
     * vengono tolte dal contenuto dei campi qui, non prima dello split — farlo prima scambierebbe
     * per separatore di colonna un separatore che sta dentro un campo quotato (es. la virgola delle
     * migliaia di un importo, {@code "$1,234.56"}), sfasando tutte le colonne successive (bug C16,
     * vedi {@code nocommit/Documentazione/Analisi_Bug_Criticita.md}).
     *
     * <p>Non implementa l'escaping RFC4180 delle virgolette raddoppiate ({@code ""} dentro un campo
     * quotato per rappresentare un {@code "} letterale): come il vecchio {@code replace("\"","")},
     * le virgolette vengono semplicemente rimosse dal contenuto.</p>
     *
     * <p>Se il separatore non è un singolo carattere (mai il caso in nessuna configurazione
     * attuale) si ripiega sul comportamento precedente, per non introdurre un comportamento nuovo
     * e non testato su un caso che oggi non si presenta.</p>
     *
     * @param riga riga CSV grezza, con le virgolette originali ancora presenti
     * @param sep separatore di colonna configurato (es. {@code ","})
     * @return i campi della riga, senza virgolette
     */
    static String[] splitCsvRispettoVirgolette(String riga, String sep) {
        if (sep == null || sep.length() != 1) {
            return riga.replace("\"", "").split(sep, -1);
        }
        char sepChar = sep.charAt(0);
        List<String> campi = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean dentroVirgolette = false;
        for (int i = 0; i < riga.length(); i++) {
            char c = riga.charAt(i);
            if (c == '"') {
                dentroVirgolette = !dentroVirgolette;
            } else if (c == sepChar && !dentroVirgolette) {
                campi.add(campo.toString());
                campo.setLength(0);
            } else {
                campo.append(c);
            }
        }
        campi.add(campo.toString());
        return campi.toArray(new String[0]);
    }

    

    /**
     * Toglie dalle righe le coppie "movimento + suo annullamento" dichiarate in
     * {@code cfg.causaliAnnullamento} (causale dell'annullamento → causale del movimento annullato,
     * es. Bybit {@code Withdrawal Canceled} → {@code Withdrawal}).
     *
     * <p>Per ogni riga di annullamento si cerca, all'indietro, la riga più recente non ancora abbinata
     * con la causale annullata, la stessa moneta e la quantità uguale e di segno opposto: trovata,
     * nessuna delle due entra. Il prelievo annullato non è mai uscito dal wallet, e importarlo come
     * prelievo più un deposito lascerebbe due movimenti da classificare che la classificazione non
     * può abbinare (il trasferimento esclude le controparti sullo stesso wallet). Senza una coppia
     * (il prelievo sta in un export precedente, o l'importo restituito è diverso) l'annullamento
     * resta e segue {@code mappaCausali}. Lo stesso se il prelievo è già in archivio da un import
     * precedente: il prelievo cade come doppione e l'annullamento entra, così la giacenza torna giusta.</p>
     *
     * <p>Le righe devono essere già ordinate per data, come le restituisce {@code leggiCSV}.</p>
     */
    static List<String[]> scartaAnnullamenti(List<String[]> righe, ConfigurazioneImport cfg) {
        if (cfg.causaliAnnullamento.isEmpty()) return righe;

        boolean[] tolta = new boolean[righe.size()];
        for (int i = 0; i < righe.size(); i++) {
            String[] annullo = righe.get(i);
            String causaleAnnullata = cfg.causaliAnnullamento.get(cfg.getCausaleCSV(annullo));
            if (causaleAnnullata == null) continue;
            BigDecimal qtaAnnullo = numeroOppureNull(safe(annullo, cfg.colonnaQuantita));
            if (qtaAnnullo == null || qtaAnnullo.signum() == 0) continue;
            String moneta = cfg.normalizzaMoneta(safe(annullo, cfg.colonnaMoneta));

            for (int j = i - 1; j >= 0; j--) {
                if (tolta[j]) continue;
                String[] r = righe.get(j);
                if (!causaleAnnullata.equalsIgnoreCase(cfg.getCausaleCSV(r))) continue;
                if (!moneta.equals(cfg.normalizzaMoneta(safe(r, cfg.colonnaMoneta)))) continue;
                BigDecimal qta = numeroOppureNull(safe(r, cfg.colonnaQuantita));
                if (qta == null || qta.add(qtaAnnullo).signum() != 0) continue;
                //Prelievo gia' in archivio (file importato prima che la causale fosse conosciuta): toglierlo
                //dal file non lo toglie dall'archivio, e scartare l'annullamento lascerebbe la giacenza piu'
                //bassa del vero. Le due righe restano: il prelievo e' un doppione, l'annullamento entra.
                if (giaInArchivio(r, moneta, qta, cfg)) break;
                tolta[i] = true;
                tolta[j] = true;
                LoggerGC.logInfo("Import " + cfg.nomeExchange + ": " + cfg.getCausaleCSV(r) + " del "
                        + safe(r, cfg.colonnaData) + " annullato il " + safe(annullo, cfg.colonnaData)
                        + " (" + qtaAnnullo.abs().stripTrailingZeros().toPlainString() + " " + moneta
                        + "): nessuno dei due importato");
                break;
            }
        }

        List<String[]> out = new ArrayList<>();
        for (int i = 0; i < righe.size(); i++) {
            if (!tolta[i]) out.add(righe.get(i));
        }
        return out;
    }

    /** Un movimento in uscita con stesso secondo (data dell'ID), exchange, moneta e quantita' e' gia' in archivio. */
    private static boolean giaInArchivio(String[] riga, String moneta, BigDecimal qta, ConfigurazioneImport cfg) {
        String data = cfg.normalizzaData(safe(riga, cfg.colonnaData));
        if (data == null) return false;
        String prefisso = data.replaceAll(" |-|:", "") + "_";
        String exchange = cfg.nomeExchange != null ? cfg.nomeExchange : "Exchange Generico";
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (!v[0].startsWith(prefisso) || !exchange.equalsIgnoreCase(v[3]) || !moneta.equals(v[8])) continue;
            BigDecimal q = numeroOppureNull(v[10]);
            if (q != null && q.abs().compareTo(qta.abs()) == 0) return true;
        }
        return false;
    }

    private static BigDecimal numeroOppureNull(String valore) {
        String v = normalizzaNumero(valore);
        if (v.isBlank() || !Funzioni.isNumeric(v, false)) return null;
        return new BigDecimal(v);
    }

    /**
     * Somma per {@code (giorno, moneta, causale)} le righe le cui causali CSV sono elencate in
     * {@code cfg.causaliConsolidaPerGiorno}, restituendo una sola riga sintetica per bucket (data e
     * altre colonne dalla prima riga del giorno, quantità sostituita dalla somma). Le righe non
     * interessate passano invariate. Il risultato è riordinato per data. Se la lista di causali è
     * vuota la lista in ingresso è restituita così com'è.
     *
     * <p>Il giorno è quello di {@code normalizzaData}, cioè nel fuso di sistema: lo stesso file
     * consolidato su macchine con fuso diverso può spostare un accredito a cavallo di mezzanotte in
     * un giorno diverso. Accettabile per micro-interessi; irrilevante lontano dalla mezzanotte.</p>
     */
    static List<String[]> consolidaCausaliPerGiorno(List<String[]> righe, ConfigurazioneImport cfg) {
        return consolidaCausaliPerGiorno(righe, cfg, false);
    }

    /**
     * Come {@link #consolidaCausaliPerGiorno(List, ConfigurazioneImport)}; con {@code dataUltimaRiga} la
     * riga sintetica prende la data dell'<b>ultima</b> riga del giorno invece che della prima.
     *
     * <p>Serve agli scaricamenti via API, che ripartono dall'ultimo movimento in archivio piu' un secondo: con
     * la data della prima riga un giorno scaricato a meta' ripartirebbe dal primo accredito di quel giorno e
     * conterebbe due volte quelli gia' sommati. Con la data dell'ultima, il giorno a meta' diventa due
     * movimenti che insieme fanno la somma giusta. Il CSV resta sulla prima riga: cambiarla sposterebbe gli
     * interessi gia' importati e un re-import li farebbe rientrare come doppioni.</p>
     */
    static List<String[]> consolidaCausaliPerGiorno(List<String[]> righe, ConfigurazioneImport cfg, boolean dataUltimaRiga) {
        if (cfg.causaliConsolidaPerGiorno.isEmpty()) return righe;

        List<String[]> out = new ArrayList<>();
        java.util.LinkedHashMap<String, String[]> template = new java.util.LinkedHashMap<>();
        java.util.HashMap<String, BigDecimal> somma = new java.util.HashMap<>();

        for (String[] riga : righe) {
            String causaleCSV = cfg.getCausaleCSV(riga);
            if (!cfg.causaliConsolidaPerGiorno.contains(causaleCSV)) {
                out.add(riga);
                continue;
            }
            String dataNorm = cfg.normalizzaData(safe(riga, cfg.colonnaData));
            String qtaStr = normalizzaNumero(safe(riga, cfg.colonnaQuantita));
            if (dataNorm == null || dataNorm.length() < 10
                    || qtaStr.isBlank() || !Funzioni.isNumeric(qtaStr, false)) {
                out.add(riga); // non consolidabile: lasciata singola
                continue;
            }
            //La causale fa parte della chiave: due causali diverse dello stesso giorno (il funding e il
            //PnL dei derivati Bybit) restano due movimenti, ciascuno con la sua causale e il suo tipo di
            //derivato. Con una sola causale in elenco (Bitget 'Interest') non cambia nulla.
            String chiave = dataNorm.substring(0, 10) + "|" + cfg.normalizzaMoneta(safe(riga, cfg.colonnaMoneta))
                    + "|" + causaleCSV.trim().toUpperCase();
            BigDecimal acc = somma.get(chiave);
            if (acc == null) {
                somma.put(chiave, new BigDecimal(qtaStr));
                template.put(chiave, riga.clone());
            } else {
                somma.put(chiave, acc.add(new BigDecimal(qtaStr)));
                if (dataUltimaRiga && cfg.colonnaData >= 0) {
                    template.get(chiave)[cfg.colonnaData] = safe(riga, cfg.colonnaData);
                }
            }
        }

        for (java.util.Map.Entry<String, String[]> e : template.entrySet()) {
            String[] r = e.getValue();
            if (cfg.colonnaQuantita >= 0 && cfg.colonnaQuantita < r.length) {
                r[cfg.colonnaQuantita] = somma.get(e.getKey()).stripTrailingZeros().toPlainString();
            }
            // La riga sintetica somma le quantità del giorno ma eredita le altre colonne dalla prima
            // riga: la fee di quella riga sarebbe attribuita all'intero accredito giornaliero, quindi
            // la azzero.
            if (cfg.colonnaQuantitaFee >= 0 && cfg.colonnaQuantitaFee < r.length) {
                r[cfg.colonnaQuantitaFee] = "0";
            }
            out.add(r);
        }

        out.sort((a, b) -> Long.compare(
                cfg.convertiDataInMillis(safe(a, cfg.colonnaData)),
                cfg.convertiDataInMillis(safe(b, cfg.colonnaData))));
        return out;
    }

    /**
     * Raggruppa le righe <b>già ordinate per data</b> in blocchi di righe correlate (le gambe di uno
     * stesso movimento). Due righe consecutive finiscono nello stesso gruppo quando:
     * <ul>
     *   <li>condividono il valore della colonna di raggruppamento
     *       ({@link ConfigurazioneImport#colonnaRaggruppamento(String)}, che
     *       {@code raggruppamentoPerCausale} può sovrascrivere per singola causale — es. Coinbase
     *       {@code Convert} raggruppa sulla colonna Notes invece che sul timestamp), e</li>
     *   <li>se {@code consolidaRigheStessaData} è attivo, cadono entro
     *       {@code tolleranzaSecondiConsolidamento} l'una dall'altra; la finestra &gt; 0 vale solo per
     *       le causali in {@code causaliDifferite} (o per tutte, se la lista è vuota).</li>
     * </ul>
     * Il raggruppamento è su righe <b>consecutive</b>: le gambe di un movimento devono restare
     * adiacenti nello stream ordinato. Una gamba con chiave diversa apre sempre un gruppo nuovo, quindi
     * movimenti distinti non si mescolano anche quando sono vicini nel tempo.
     */
    static List<List<String[]>> raggruppaRighe(List<String[]> righe, ConfigurazioneImport cfg) {
        List<List<String[]>> gruppi = new ArrayList<>();
        List<String[]> gruppoCorrente = new ArrayList<>();
        String idGruppoCorrente = null;
        long tsUltimaRigaGruppo = -1;

        for (String[] riga : righe) {
            String causaleCorrente = cfg.getCausaleCSV(riga);
            int colonnaGruppo = cfg.colonnaRaggruppamento(causaleCorrente);
            boolean usaIDTransazione = colonnaGruppo >= 0;
            String idCorrente = usaIDTransazione ? safe(riga, colonnaGruppo) : "";
            long tsCorrente = cfg.convertiDataInMillis(safe(riga, cfg.colonnaData));

            if (gruppoCorrente.isEmpty()) {
                gruppoCorrente.add(riga);
                idGruppoCorrente = idCorrente;
                tsUltimaRigaGruppo = tsCorrente;
                continue;
            }

            String causaleUltima = cfg.getCausaleCSV(gruppoCorrente.get(gruppoCorrente.size() - 1));
            boolean usaDifferitaGlobale = cfg.causaliDifferite.isEmpty();
            boolean coinvolgeDifferita = usaDifferitaGlobale
                    || cfg.causaliDifferite.contains(causaleCorrente)
                    || cfg.causaliDifferite.contains(causaleUltima);
            long tolleranzaMs = coinvolgeDifferita ? cfg.tolleranzaSecondiConsolidamento * 1000L : 0L;

            boolean stessoID = !usaIDTransazione
                    || (!idCorrente.isBlank() && idCorrente.equals(idGruppoCorrente));
            boolean entroTolleranza = cfg.consolidaRigheStessaData
                    && Math.abs(tsCorrente - tsUltimaRigaGruppo) <= tolleranzaMs;

            if (stessoID && entroTolleranza) {
                gruppoCorrente.add(riga);
                tsUltimaRigaGruppo = tsCorrente;
            } else {
                gruppi.add(gruppoCorrente);
                gruppoCorrente = new ArrayList<>();
                gruppoCorrente.add(riga);
                idGruppoCorrente = idCorrente;
                tsUltimaRigaGruppo = tsCorrente;
            }
        }
        if (!gruppoCorrente.isEmpty()) gruppi.add(gruppoCorrente);
        return gruppi;
    }

    // -------------------------------------------------------------------------
    // PUNTO 2 – consolidaGruppo RISCRITTO
    // -------------------------------------------------------------------------
    /**
     * Consolida un gruppo di righe CSV correlate in uno o più movimenti finali.
     *
     * <p>
     * Il gruppo contiene righe che condividono lo stesso ID transazione e che,
     * in base alla configurazione, sono state considerate temporalmente
     * compatibili.</p>
     *
     * <p>
     * La logica di consolidamento è la seguente:</p>
     * <ul>
     * <li>se il gruppo contiene una sola riga, il movimento viene costruito
     * direttamente;</li>
     * <li>se il gruppo contiene più righe, ogni riga viene analizzata in base
     * alla causale;</li>
     * <li>le causali mappate come {@code IGNORA} o {@code NON CONSIDERARE}
     * vengono saltate;</li>
     * <li>le causali presenti in {@code causaliChiuse} vengono trattate come
     * movimenti singoli, anche se fanno parte di un gruppo multi-riga;</li>
     * <li>le altre righe vengono accumulate in una {@code TransazioneDefi} e
     * convertite in movimenti finali tramite la logica già esistente
     * dell'applicazione.</li>
     * </ul>
     *
     * <p>
     * Questa impostazione consente di gestire in modo uniforme casi misti, dove
     * nello stesso gruppo possono coesistere righe da trattare singolarmente e
     * righe che devono invece essere consolidate come scambio o movimento
     * composto.</p>
     *
     * @param gruppo insieme di righe CSV già raggruppate logicamente
     * @param cfg configurazione attiva dell'importazione
     * @param differiti lista dei movimenti differiti da consolidare
     * successivamente
     * @return lista dei movimenti finali costruiti a partire dal gruppo
     */
    static List<String[]> consolidaGruppo(List<String[]> gruppo,
            ConfigurazioneImport cfg, List<String[]> differiti) {

        List<String[]> risultato = new ArrayList<>();

        // Caso 1: movimento singolo – consolido direttamente
        if (gruppo.size() == 1) {
            String[] riga0 = gruppo.get(0);
            // Una riga ignorata non entra nell'archivio: niente avviso, come nel caso multi-riga sotto.
            String tipoRiga0 = cfg.tipoMovimentoNelGruppo(riga0, gruppo);
            boolean ignorata = "IGNORA".equalsIgnoreCase(tipoRiga0) || "NON CONSIDERARE".equalsIgnoreCase(tipoRiga0);
            if (!ignorata && cfg.causaliAllertaDerivati.contains(cfg.getCausaleCSV(riga0))) {
                Importazioni.SegnalaCausaleDerivato(cfg.getCausaleCSV(riga0), cfg.tipoDerivato(cfg.getCausaleCSV(riga0)));
            }
            List<String[]> movs = costruisciMovimenti(riga0, tipoRiga0, cfg);
            if (movs != null) {
                risultato.addAll(movs);
                // "SCAMBIO DIFFERITO" (autoinvest/asset recovery/token swap): il movimento principale
                // (il primo di movs, prima di eventuali gambe fee/speculare) va accodato anche alla lista
                // da riesaminare a fine import, per l'abbinamento automatico prelievo/deposito - vedi
                // Importazioni.ConsolidaMovimentiDifferiti.
                if (!movs.isEmpty() && "SCAMBIO DIFFERITO".equalsIgnoreCase(tipoRiga0)) {
                    differiti.add(movs.get(0));
                }
            }
            return risultato;
        }

        // Caso multi-riga: per ogni riga verifico se la causale è in movimentoChiuso
        // (gestione singola) oppure no (gestione TransazioneDefi come in Importazioni.java)
        TransazioneDefi scambio = new TransazioneDefi();

        // Tengo traccia della data e del wallet per la chiamata finale a RitornaScambi
        String dataDiGruppo = null;
        String dataRawDiGruppo = null;
        String walletPrincipale = null;
        String noteDiGruppo = "";
        boolean haMovimentiDefi = false;

        // Commissioni incontrate nel gruppo, emesse in coda: {moneta, qta assoluta, causale CSV, id originale}
        List<String[]> feeDaEmettere = new ArrayList<>();

        // Tipo di derivato (campo 44) dello scambio ricomposto: basta una riga accumulata con causale
        // derivata perche' lo scambio lo sia. Solo identificazione, vedi Derivati.
        String tipoDerivatoScambio = "";

        for (String[] riga : gruppo) {
            String causaleCSV = cfg.getCausaleCSV(riga);
            String tipoMovimento = cfg.tipoMovimentoNelGruppo(riga, gruppo);

            if (tipoMovimento == null || tipoMovimento.isBlank()) {
                scarta("CAUSALE SCONOSCIUTA: " + causaleCSV, Arrays.toString(riga));
                continue;
            }

            if (tipoMovimento.equalsIgnoreCase("IGNORA")
                    || tipoMovimento.equalsIgnoreCase("NON CONSIDERARE")) {
                continue;
            }

            if (cfg.causaliAllertaDerivati.contains(causaleCSV)) {
                Importazioni.SegnalaCausaleDerivato(causaleCSV, cfg.tipoDerivato(causaleCSV));
            }

            if (dataDiGruppo == null) {
                dataRawDiGruppo = safe(riga, cfg.colonnaData);
                dataDiGruppo = cfg.normalizzaData(dataRawDiGruppo);

                walletPrincipale = cfg.nomeWallet != null ? cfg.nomeWallet : "Principale";
                String overrideWallet = cfg.walletPerCausale.get(causaleCSV);
                if (overrideWallet != null && !overrideWallet.isBlank()) {
                    walletPrincipale = overrideWallet;
                }

                if (cfg.colonnaNote >= 0) noteDiGruppo = safe(riga, cfg.colonnaNote);
            }

            // Se la causale è in movimentoChiuso => tratto come movimento singolo
            /*if (cfg.causaliChiuse.contains(causaleCSV) ||
                (tipoMovimento != null && cfg.causaliChiuse.contains(tipoMovimento))) {*/
            //Una riga con la contropartita nella nota ha le sue due gambe: accumulata qui ne perderebbe una
            //(l'accumulo legge solo moneta/quantita'), e piu' esecuzioni dello stesso ordine cadono allo stesso secondo.
            if (cfg.causaliChiuse.contains(tipoMovimento) || cfg.contropartitaDaNota.containsKey(causaleCSV.trim())) {
                List<String[]> movs = costruisciMovimenti(riga, tipoMovimento, cfg);
                if (movs != null) {
                    risultato.addAll(movs);
                    // Stesso motivo del caso "movimento singolo" sopra.
                    if (!movs.isEmpty() && "SCAMBIO DIFFERITO".equalsIgnoreCase(tipoMovimento)) {
                        differiti.add(movs.get(0));
                    }
                }
                continue;
            }

            // Altrimenti accumulo nel TransazioneDefi come fa Importazioni.java
            // con InserisciMoneteCEX
            String qtaStr = normalizzaNumero(safe(riga, cfg.colonnaQuantita));
            String moneta = cfg.normalizzaMoneta(safe(riga, cfg.colonnaMoneta));
            String idOrig = safe(riga, cfg.colonnaIDTransazione);

            // Applico la regola di segno del JSON (causaliUscita / causaliEntrata)
            ConfigurazioneImport.RegolaSegno regola = cfg.regolaSegno(causaleCSV);
            if (regola == ConfigurazioneImport.RegolaSegno.FORZATO_USCITA) {
                if (!qtaStr.startsWith("-")) {
                    qtaStr = "-" + qtaStr;
                }
            } else if (regola == ConfigurazioneImport.RegolaSegno.FORZATO_ENTRATA) {
                qtaStr = qtaStr.replace("-", "");
            }

            if (qtaStr.isBlank() || !Funzioni.isNumeric(qtaStr, false)) {
                continue;
            }
            // Come ogni altra quantita' costruita in questo file: mai zeri non significativi in giro.
            qtaStr = new BigDecimal(qtaStr).stripTrailingZeros().toPlainString();

            Moneta mon = new Moneta();
            mon.InserisciValori(moneta, qtaStr, "", "");
            mon.AssegnaTipoAuto();

            // Commissioni della riga: vanno scorporate dalla quantità, non lasciate dentro.
            // Se il CSV riporta la quantità già al netto della fee (tipico degli export che danno la
            // variazione di saldo, come il Trading di OKX), importarla così com'è equivarrebbe a dedurre
            // la commissione dal costo di carico, cosa che per le cripto-attività l'art. 68 c.9-bis del
            // TUIR non consente. Si ricostruisce quindi il lordo e la fee diventa un movimento a sé.
            // La ricostruzione va fatta PRIMA della ricerca prezzo, che lavora sulla quantità.
            String monetaFee = cfg.normalizzaMoneta(safe(riga, cfg.colonnaMonetaFee));
            String qtaFee = normalizzaNumero(safe(riga, cfg.colonnaQuantitaFee));
            boolean haFee = !qtaFee.isBlank()
                    && !monetaFee.isBlank()
                    && Funzioni.isNumeric(qtaFee, false)
                    && new BigDecimal(qtaFee).compareTo(BigDecimal.ZERO) != 0;

            if (haFee) {
                BigDecimal qtaFeeBD = new BigDecimal(qtaFee).abs();
                ricostruisciLordoConFee(mon, monetaFee, qtaFeeBD, cfg);
                feeDaEmettere.add(new String[]{monetaFee, qtaFeeBD.stripTrailingZeros().toPlainString(),
                    causaleCSV, idOrig});
            }

            // Recupero prezzo se disponibile. Per le causali con controvalore "al netto della sola
            // commissione" (Coinbase 'Convert') il costo di carico della gamba e' Total - commissione,
            // non il Subtotal: lo spread resta nel costo di carico, la commissione (solo in euro, le
            // monete sono gia' nette) no. Nessun movimento COMMISSIONI separato per queste.
            String controvaloreNettoLeg = controvaloreAlNetto(riga, cfg);
            String valEuro = controvaloreNettoLeg != null ? controvaloreNettoLeg
                    : normalizzaNumero(safe(riga, cfg.colonnaValoreEuro));
            String prezzoUn = normalizzaNumero(safe(riga, cfg.colonnaPrezzo));
            long dataLong = cfg.convertiDataInMillis(dataRawDiGruppo);

            Prezzi.InfoPrezzo ip = null;
            if (valEuro.isBlank() && prezzoUn.isBlank()) {
                ip = Prezzi.DammiPrezzoInfoTransazione(mon, null, dataLong, null, cfg.fontePrezzoPreferita);
            }
            if (ip != null) {
                mon.SetPrezzo(ip.prezzoQta != null ? ip.prezzoQta.toPlainString() : "0");
                mon.InfoPrezzo = ip;
            } else if (!valEuro.isBlank()) {
                mon.SetPrezzo(valEuro);
                mon.setFontePrezzo("CSV");
            } else if (!prezzoUn.isBlank()) {
                mon.SetPrezzo(prezzoUn);
                mon.setFontePrezzo("CSV");
            } else {
                mon.SetPrezzo("0");  // ← fallback obbligatorio, mai null
            }

            // Determino wallet secondario
            String walletSec = walletPrincipale;
            String owallet = cfg.walletPerCausale.get(causaleCSV);
            if (owallet != null && !owallet.isBlank()) {
                walletSec = owallet;
            }

            scambio.InserisciMoneteCEX(mon, walletSec, causaleCSV, idOrig);
            haMovimentiDefi = true;
            if (tipoDerivatoScambio.isEmpty()) tipoDerivatoScambio = cfg.tipoDerivato(causaleCSV);
        }

        // Se ho accumulato movimenti nel TransazioneDefi, li elaboro con RitornaScambi
        List<String[]> righeScambio = new ArrayList<>();
        if (haMovimentiDefi && !scambio.isEmpty()) {
            List<String[]> movScambio = Importazioni.RitornaScambi(
                    scambio, dataDiGruppo, cfg.nomeExchange, null);
            if (movScambio != null) {
                // RitornaScambi non riceve la nota: la riporto qui nel campo [21] (le due gambe di un
                // Convert condividono la stessa identica stringa Notes).
                if (cfg.colonnaNote >= 0 && !noteDiGruppo.isBlank()) {
                    String notaNorm = MovimentiCrypto.normalizzaNome(noteDiGruppo);
                    for (String[] m : movScambio) {
                        if (m != null && m.length > 21 && (m[21] == null || m[21].isBlank())) {
                            m[21] = notaNorm;
                        }
                    }
                }
                for (String[] m : movScambio) Derivati.Marca(m, tipoDerivatoScambio);
                risultato.addAll(movScambio);
                righeScambio.addAll(movScambio);
            }
        }

        // Movimenti di commissione, dopo lo scambio: la fee cede la moneta che lo scambio ha appena
        // accreditato, quindi deve pescare da un carico che esiste già.
        // Anche a parità di secondo l'ordine è garantito dalle chiavi: il calcolo plusvalenze scorre
        // MappaCryptoWallet.values(), che è una TreeMap con String.CASE_INSENSITIVE_ORDER, lo scambio ha
        // identificativo "<exchange>" e la commissione "<exchange>C" (la "C" la accoda creaMovimento ai
        // movimenti CM in uscita). Il confronto è case-INsensitive, quindi avviene sui caratteri minuscoli:
        // '_' (0x5F) precede 'c' (0x63) e lo scambio resta primo. Con un confronto sensibile alle maiuscole
        // l'ordine sarebbe invertito ('C' = 0x43), quindi non è un dettaglio da dare per scontato.
        long dataFeeLong = feeDaEmettere.isEmpty() ? 0 : cfg.convertiDataInMillis(dataRawDiGruppo);
        for (String[] fee : feeDaEmettere) {
            Moneta mFee = new Moneta();
            mFee.InserisciValori(fee[0], "-" + fee[1], "", "");
            mFee.AssegnaTipoAuto();

            // Stesso recupero prezzo dello scambio principale (righe piu' sopra): senza questo, creaMovimento
            // non trova ne' un Prezzo ne' un InfoPrezzo gia' assegnati sulla moneta e ripiega sul proprio
            // calcolo interno usando "Wallet" (qui cfg.nomeExchange) come fonte - che e' il nome exchange
            // cosi' com'e' scritto nel JSON (spesso maiuscolo, es. "OKX"), non fontePrezzoPreferita. La
            // commissione finiva cosi' su una fonte diversa da quella dello scambio a cui appartiene.
            Prezzi.InfoPrezzo ipFee = Prezzi.DammiPrezzoInfoTransazione(mFee, null, dataFeeLong, null, cfg.fontePrezzoPreferita);
            if (ipFee != null) {
                mFee.SetPrezzo(ipFee.prezzoQta != null ? ipFee.prezzoQta.toPlainString() : "0");
                mFee.InfoPrezzo = ipFee;
            }

            String[] rtFee = MovimentiCrypto.creaMovimento(
                    mFee, null,
                    cfg.nomeExchange, walletPrincipale,
                    dataFeeLong,
                    null, "CSV",
                    1, 1, null, null, "A",
                    fee[3], "COMMISSIONI", cfg.nomeExchange);

            if (rtFee != null) {
                if (rtFee.length > 7) {
                    rtFee[7] = fee[2];
                }
                if (rtFee.length > 39) {
                    rtFee[39] = "D";
                }
                if (!cfg.tipoDerivato(fee[2]).isEmpty()) Derivati.Marca(rtFee, Derivati.COMMISSIONE);
                risultato.add(rtFee);
            }
        }
        // Commissioni del gruppo ancora senza collegamento: quelle delle righe accumulate nello scambio
        // (appena emesse qui sopra) e le righe di commissione a se' del CSV (causale COMMISSIONI fra le
        // causali chiuse, es. la riga "Fee" di Binance). Le commissioni gia' collegate alla propria riga da
        // costruisciMovimenti restano dove sono. Destinazione, nell'ordine: lo scambio ricostruito; se non
        // c'e', i movimenti del gruppo ancora senza commissioni; solo se non ce ne sono, tutti i movimenti
        // del gruppo, i cui gruppi di commissioni vengono allora fusi (Collega con ambito).
        List<String[]> feeSenzaChiave = new ArrayList<>();
        List<String[]> principaliSenzaChiave = new ArrayList<>();
        for (String[] m : risultato) {
            if (!CommissioniCollegate.Chiave(m).isEmpty()) continue;
            if (CommissioniCollegate.isCommissione(m)) feeSenzaChiave.add(m);
            else principaliSenzaChiave.add(m);
        }
        List<String[]> destinazione = !righeScambio.isEmpty() ? righeScambio
                : !principaliSenzaChiave.isEmpty() ? principaliSenzaChiave : risultato;
        CommissioniCollegate.Collega(destinazione, feeSenzaChiave, risultato);

        return risultato;
    }

    // -------------------------------------------------------------------------
    // PUNTO 1 – costruisciMovimento con segno SENZA abs()
    // -------------------------------------------------------------------------
    /**
     * Costruisce un singolo movimento interno a partire da una riga CSV.
     *
     * <p>
     * Il metodo traduce una riga del CSV nel formato standard atteso da
     * {@code MovimentiCrypto.creaMovimento(...)}. La causale originale del CSV
     * viene convertita nella tipologia interna tramite la mappa definita nel
     * JSON.</p>
     *
     * <p>
     * La quantità mantiene sempre il proprio segno reale:</p>
     * <ul>
     * <li>se il CSV fornisce già il segno, questo viene rispettato;</li>
     * <li>se esiste una colonna separata per il segno, questa viene
     * applicata;</li>
     * <li>le regole {@code causaliUscita} e {@code causaliEntrata} possono
     * forzare il segno;</li>
     * <li>non viene mai usato {@code abs()}, per evitare di perdere
     * l'informazione direzionale del movimento.</li>
     * </ul>
     *
     * <p>
     * Il metodo gestisce inoltre:</p>
     * <ul>
     * <li>override del wallet per causale;</li>
     * <li>fee opzionali;</li>
     * <li>valore euro o prezzo unitario, se presenti;</li>
     * <li>campi extra configurabili da JSON;</li>
     * <li>marcatura del movimento come proveniente da import CSV.</li>
     * </ul>
     *
     * @param riga riga CSV già validata e splittata
     * @param tipoForzato tipologia interna da usare forzatamente; se
     * {@code null} viene ricavata dalla causale CSV
     * @param cfg configurazione attiva dell'importazione
     * @return array di stringhe nel formato interno del movimento, oppure
     * {@code null} se la riga non produce un movimento valido
     */
    /**
     * Riporta al lordo la quantità di {@code m} quando il CSV la fornisce già decurtata della commissione,
     * <b>modificando l'oggetto sul posto</b>. Non fa nulla se la fee è su un'altra moneta o se il flag
     * corrispondente della configurazione è spento.
     *
     * <p>Serve perché per le cripto-attività le commissioni non sono deducibili (art. 68 c.9-bis del TUIR,
     * circolare 30/E del 27/10/23): importare la quantità netta equivarrebbe a dedurre la commissione dal
     * costo di carico. La quantità torna quindi al lordo e la fee viene emessa come movimento
     * {@code COMMISSIONI} a sé stante dal chiamante.
     *
     * <p>È l'<b>unico</b> punto in cui vive la formula: la usano sia {@link #costruisciMovimenti} (righe
     * singole) sia {@link #consolidaGruppo} (gruppi multi-riga), così lo stesso flag di configurazione non
     * può significare due cose diverse a seconda del formato del file.
     *
     * <p><b>Nota aperta sul lato uscita.</b> La formula qui sotto è quella storica, mantenuta invariata
     * perché è quella con cui è stato tarato l'import CoinTracking, l'unica configurazione che accende
     * {@code ricostruisciLordoSeFeeSuMonetaUscita}. Somma però la fee anche quando la quantità è negativa,
     * il che <i>riduce</i> il modulo dell'uscita ({@code -485,86 + 1,18 = -484,68}), mentre il commento
     * originale del metodo indicava {@code -485,86 - 1,18 = -487,04}, cioè un'uscita più grande. Le due
     * letture corrispondono a due convenzioni diverse su cosa contenga la colonna del CSV (quantità già
     * comprensiva della fee oppure al netto), e senza un export CoinTracking di riferimento non è
     * decidibile. Sul lato entrata non c'è ambiguità: il lordo è sempre maggiore del netto. Gli import di
     * OKX non sono toccati dalla questione, perché tengono il flag sull'uscita spento (la commissione è
     * sempre addebitata sulla gamba in entrata).
     *
     * @param m moneta da correggere, può essere {@code null}
     * @param monetaFee simbolo della moneta in cui è espressa la commissione
     * @param qtaFeeAssoluta quantità della commissione, in valore assoluto
     * @param cfg configurazione attiva dell'importazione
     */
    private static void ricostruisciLordoConFee(Moneta m, String monetaFee,
            BigDecimal qtaFeeAssoluta, ConfigurazioneImport cfg) {

        if (m == null || monetaFee == null || monetaFee.isBlank()) return;

        String nome = m.GetNome();
        if (!monetaFee.equalsIgnoreCase(nome)) return;

        BigDecimal qtaNetta = new BigDecimal(m.GetQta());
        boolean inUscita = qtaNetta.signum() < 0;

        if (inUscita && !cfg.ricostruisciLordoSeFeeSuMonetaUscita) return;
        if (!inUscita && !cfg.ricostruisciLordoSeFeeSuMonetaEntrata) return;

        //Entrata: ne è arrivata di meno, il lordo è più grande (2130 + 1,18 = 2131,18).
        //Uscita: formula storica, vedi la nota aperta nel javadoc.
        BigDecimal qtaLorda = qtaNetta.add(qtaFeeAssoluta);
        m.InserisciValori(nome, qtaLorda.stripTrailingZeros().toPlainString(), "", "");
        m.AssegnaTipoAuto();
    }

    /** La gamba letta dalla nota: moneta, quantita' scambiata (positiva, senza commissione) e commissione (>= 0). */
    record ContropartitaNota(String moneta, BigDecimal quantita, BigDecimal commissione) {}

    /**
     * Nota degli scambi Coinbase: "Bought|Sold Q BASE for Y VALUTA", seguita da " on BASE-VALUTA at P VALUTA/BASE"
     * negli ordini Advanced Trade e da nient'altro nei 'Sell' semplici. Y e' quanto si e' pagato (acquisto) o
     * incassato (vendita) della valuta, commissione compresa.
     */
    private static final Pattern NOTA_CONTROPARTITA = Pattern.compile(
            "^(Bought|Sold)\\s+(\\S+)\\s+(\\S+)\\s+for\\s+(\\S+)\\s+(\\S+)(?:\\s+on\\s+\\S+\\s+at\\s+(\\S+)(?:\\s.*)?)?$");

    /**
     * La contropartita di una riga {@code contropartitaDaNota}, o {@code null} se la nota non la dice in modo
     * coerente con la riga: verbo e segno della quantita', quantita' e moneta della nota uguali a quelle delle
     * colonne, monete diverse. Su {@code null} la riga va scartata, mai indovinata.
     *
     * <p>Il controvalore lordo e' {@code Q x P}; senza il prezzo (i 'Sell' semplici) e' il controvalore in euro
     * della riga, e quindi vale solo se la valuta e' EUR. La commissione e' la differenza fra Y e il lordo: in un
     * acquisto si paga piu' del lordo, in una vendita si incassa meno. La gamba scambiata e' il lordo (Y meno la
     * commissione, o piu' in una vendita), cosi' gamba piu' movimento COMMISSIONI muovono esattamente Y, e la
     * commissione resta fuori dal costo e dal corrispettivo come per il 'Buy'. Un Y dalla parte sbagliata del
     * lordo (mai visto sull'export reale) da' commissione zero e gamba uguale a Y.</p>
     */
    static ContropartitaNota contropartitaDaNota(String[] riga, ConfigurazioneImport cfg) {
        Matcher m = NOTA_CONTROPARTITA.matcher(safe(riga, cfg.colonnaNote));
        if (!m.matches()) return null;
        boolean acquisto = m.group(1).equals("Bought");
        BigDecimal qtaNota = numeroOppureNull(m.group(2));
        BigDecimal y = numeroOppureNull(m.group(4));
        BigDecimal qtaRiga = numeroOppureNull(safe(riga, cfg.colonnaQuantita));
        if (qtaNota == null || y == null || y.signum() <= 0 || qtaRiga == null) return null;
        if (qtaRiga.signum() != (acquisto ? 1 : -1) || qtaRiga.abs().compareTo(qtaNota) != 0) return null;

        String base = cfg.normalizzaMoneta(m.group(3));
        String valuta = cfg.normalizzaMoneta(m.group(5));
        if (!base.equals(cfg.normalizzaMoneta(safe(riga, cfg.colonnaMoneta))) || valuta.equals(base)) return null;

        BigDecimal lordo;
        if (m.group(6) != null) {
            BigDecimal prezzo = numeroOppureNull(m.group(6));
            if (prezzo == null || prezzo.signum() <= 0) return null;
            lordo = qtaNota.multiply(prezzo);
        } else {
            BigDecimal euro = numeroOppureNull(safe(riga, cfg.colonnaValoreEuro));
            if (!valuta.equals("EUR") || euro == null) return null;
            lordo = euro.abs();
        }
        BigDecimal commissione = (acquisto ? y.subtract(lordo) : lordo.subtract(y)).max(BigDecimal.ZERO);
        BigDecimal gamba = acquisto ? y.subtract(commissione) : y.add(commissione);
        return new ContropartitaNota(valuta, gamba, commissione);
    }

    /**
     * Importo (>= 0) della commissione della riga, nella valuta di controvalore. Un valore assente, non
     * numerico o non positivo vale 0: in alcune righe dust di Coinbase la colonna 'Fees and/or Spread'
     * porta un rapporto di spread con segno, non un importo di commissione.
     */
    static BigDecimal commissioneControvalore(String[] riga, ConfigurazioneImport cfg) {
        if (cfg.colControvaloreCommissione < 0) return BigDecimal.ZERO;
        String f = normalizzaNumero(safe(riga, cfg.colControvaloreCommissione));
        if (f.isBlank() || !Funzioni.isNumeric(f, false)) return BigDecimal.ZERO;
        BigDecimal v = new BigDecimal(f);
        return v.signum() > 0 ? v : BigDecimal.ZERO;
    }

    /**
     * Controvalore in euro "al netto della sola commissione" per la riga: {@code |Total| - commissione},
     * dove {@code Total} e' la colonna comprensiva di commissione e spread. È l'<b>unico</b> punto in cui
     * vive la formula, condivisa da {@link #costruisciMovimenti} (righe singole, es. Coinbase 'Buy') e
     * {@link #consolidaGruppo} (gruppi multi-riga, es. Coinbase 'Convert'), così la stessa causale non
     * puo' avere un costo di carico diverso a seconda del formato della riga.
     *
     * <p>Lo spread resta nel costo di carico: per le cripto-attivita' non e' deducibile la commissione
     * (art. 68 c.9-bis TUIR, circ. 30/E del 27/10/23), ma lo spread non e' una commissione.
     *
     * @return la stringa {@code BigDecimal} del controvalore, oppure {@code null} se la riga non e' fra
     *         quelle in {@code causaliControvaloreNetto} o manca la colonna del totale.
     */
    static String controvaloreAlNetto(String[] riga, ConfigurazioneImport cfg) {
        if (cfg.colControvaloreTotale < 0 || cfg.causaliControvaloreNetto.isEmpty()) return null;
        String causale = cfg.getCausaleCSV(riga);
        if (causale == null || !cfg.causaliControvaloreNetto.contains(causale.trim())) return null;
        String tot = normalizzaNumero(safe(riga, cfg.colControvaloreTotale));
        if (tot.isBlank() || !Funzioni.isNumeric(tot, false)) return null;
        BigDecimal netto = new BigDecimal(tot).abs().subtract(commissioneControvalore(riga, cfg));
        return netto.stripTrailingZeros().toPlainString();
    }

    /**
     * Raccoglie dalle righe già lette di un CSV le coppie (moneta, ora) che verranno cercate durante
     * l'importazione, e le scarica a lotti <b>prima</b> che cominci la costruzione dei movimenti.
     *
     * <p>Perché non si riusa {@code Prezzi.PreScaricaPrezzi}: quella vuole movimenti già formati, ma
     * qui i movimenti nascono dopo, dentro {@link #costruisciMovimenti}, e la valorizzazione avviene
     * durante la costruzione. A questo punto esistono solo righe grezze, e data e monete si leggono
     * dalla configurazione — con gli stessi metodi che userà poi la costruzione
     * ({@code convertiDataInMillis}, {@code normalizzaMoneta}), così le coppie raccolte sono
     * esattamente quelle che verranno cercate.
     *
     * <p>Le colonne moneta da guardare sono <b>tre</b>: quella principale, quella della commissione e
     * quella della gamba in uscita degli scambi ({@code colonnaMonetaUscita}, dichiarata ottanta righe
     * più in basso delle altre nella configurazione). Dimenticarne una lascerebbe metà degli scambi
     * al percorso lento.
     *
     * <p>Come per l'altro pre-scarico: <b>non cambia quale prezzo verrà scelto</b>, riempie solo la
     * cache che la valorizzazione interroga. Una raccolta incompleta costa tempo, non correttezza.
     */
    static void PreScaricaPrezziDaRighe(List<String[]> righe, ConfigurazioneImport cfg, Download progressb) {
        List<Prezzi.RichiestaPrezzo> richieste = RaccogliRichiestePerRighe(righe, cfg);
        if (richieste.isEmpty()) return;

        //Si scarta qui cio' che e' gia' in cache o gia' stato chiesto: senza questo filtro il
        //pre-scarico rispediva a Node anche le ore gia' coperte, cioe' quasi tutto su un archivio
        //maturo. Il conteggio annunciato sotto e' quello DOPO il filtro, altrimenti la barra
        //prometterebbe un lavoro che non viene fatto.
        richieste = Prezzi.FiltraRichiesteGiaCoperte(richieste, progressb);
        if (richieste.isEmpty()) return;

        System.out.println("Pre-scarico prezzi (CSV): " + richieste.size() + " coppie (moneta, ora)");
        if (progressb != null) {
            progressb.SetLabel("Pre-scarico prezzi: " + richieste.size() + " quotazioni da recuperare...");
            progressb.SetMassimo(richieste.size());
            //SetMassimo non azzera il valore corrente, che dopo la fase di filtro vale il numero di
            //coppie esaminate: senza questa riga la nuova fase partirebbe a barra gia' piena.
            progressb.SetAvanzamento(0);
        }
        Prezzi.ScaricaRichiesteABlocchi(richieste, progressb);
    }

    /**
     * La raccolta di {@link #PreScaricaPrezziDaRighe}, separata dallo scaricamento perché è la parte
     * che decide <b>cosa</b> chiedere ed è l'unica provabile senza Node, senza rete e senza database
     * ({@code ImportazioneGenericaPreScaricoRigheTest}).
     *
     * <p>Vale anche qui la regola dell'altra raccolta ({@link Prezzi#RaccogliRichiestePerMovimenti}):
     * riproduce i bivi che la valorizzazione prenderà dopo, e sbagliarli non cambia un prezzo ma
     * produce lavoro inutile — una coppia di troppo è una richiesta sprecata, una di meno è una riga
     * che si riscarica il prezzo da sola con un processo Node dedicato (~3.300 ms contro ~188 ms
     * dentro un lotto). Due cose che <b>devono</b> restare allineate a {@code CambioXXXEUR}:
     * <ul>
     *   <li><b>Tre ore, non una</b>: la ricerca lavora a ±5 minuti dall'istante, quindi copre l'ora
     *       della data e quelle a ±5 minuti. Con una sola ora, ogni riga nei primi o negli ultimi
     *       cinque minuti restava scoperta proprio sull'ora accanto. Lontano dai bordi le tre ore
     *       coincidono e l'insieme si richiude da sé su una: non moltiplica le richieste.</li>
     *   <li><b>Il simbolo si normalizza</b> con {@link Principale#Mappa_MoneteStessoPrezzo}
     *       (WETH→ETH, WCRO→CRO, XDAI→DAI) <b>dopo</b> {@code normalizzaMoneta} della configurazione:
     *       la prima rinomina è quella del CSV, la seconda è quella che fa la valorizzazione in
     *       ingresso. Saltandola la cache si riempie sotto una chiave che nessuno andrà a cercare.</li>
     * </ul>
     *
     * <p>Le colonne moneta da guardare sono <b>tre</b>: quella principale, quella della commissione e
     * quella della gamba in uscita degli scambi ({@code colonnaMonetaUscita}, dichiarata ottanta righe
     * più in basso delle altre nella configurazione). Dimenticarne una lascerebbe metà degli scambi
     * al percorso lento.
     *
     * @return le coppie (moneta, ora) da chiedere, ancora da filtrare su ciò che è già in cache
     */
    static List<Prezzi.RichiestaPrezzo> RaccogliRichiestePerRighe(List<String[]> righe, ConfigurazioneImport cfg) {
        List<Prezzi.RichiestaPrezzo> richieste = new ArrayList<>();
        if (righe == null || righe.isEmpty() || cfg == null) return richieste;

        long adessoMs = System.currentTimeMillis();
        java.util.LinkedHashSet<String> chiavi = new java.util.LinkedHashSet<>();
        int[] colonneMoneta = {cfg.colonnaMoneta, cfg.colonnaMonetaFee, cfg.colonnaMonetaUscita};
        //Stessa fonte che userà la valorizzazione vera (DammiPrezzoInfoTransazione, righe 660/724):
        //è la stessa per tutta questa config, quindi si risolve una volta sola qui invece che per
        //ogni riga. ExchangeRiconosciuto normalizza/valida esattamente come fa CambioXXXEUR.
        String exchangePreferito = Prezzi.ExchangeRiconosciuto(cfg.fontePrezzoPreferita);

        for (String[] riga : righe) {
            if (Interruzione.Richiesta()) break;
            long data = cfg.convertiDataInMillis(safe(riga, cfg.colonnaData));
            if (data <= 0) continue;

            //Le stesse tre ore di CambioXXXEUR: quella della data e quelle a ±5 minuti, che solo al
            //confine dell'ora diventano distinte.
            java.util.LinkedHashSet<Long> oreDaCoprire = Prezzi.OreDaCoprire(data);

            for (int col : colonneMoneta) {
                if (col < 0) continue;
                String moneta = cfg.normalizzaMoneta(safe(riga, col));
                if (moneta == null || moneta.isBlank()) continue;
                // "-" e' il segnaposto di "assente" di export come Nexo (Fee/Fee Currency valgono "-"
                // quando la riga non ha commissione): non e' mai un vero ticker, ma senza questo salto
                // finisce trattato come una moneta reale e richiede quotazioni orarie su tutto lo storico.
                if (moneta.equals("-")) continue;
                if (moneta.equalsIgnoreCase("EUR") || moneta.equalsIgnoreCase("USD")) continue;
                if (Funzioni.isSCAM(moneta)) continue;
                if (Prezzi.EMoneyAncoratoAdEuro(moneta, data)) continue;

                String simbolo = AliasPrezziToken.StessoPrezzo(moneta, data).toUpperCase();
                for (long inizioOra : oreDaCoprire) {
                    if (inizioOra > adessoMs) continue;
                    if (chiavi.add(simbolo + "|" + inizioOra)) {
                        //`data` (quella della riga) e non l'ora: e' l'istante su cui il filtro verifica la
                        //cache con la stessa tolleranza di chi poi valorizza.
                        richieste.add(new Prezzi.RichiestaPrezzo(simbolo, inizioOra,
                                Math.min(inizioOra + 3600000L - 1, adessoMs), data, exchangePreferito));
                    }
                }
            }
        }
        return richieste;
    }

    static List<String[]> costruisciMovimenti(String[] riga, String tipoForzato, ConfigurazioneImport cfg) {
    try {
        List<String[]> risultato = new ArrayList<>();

        String dataRaw = safe(riga, cfg.colonnaData);
        String data = cfg.normalizzaData(dataRaw);
        if (data == null || data.isBlank()) {
            return null;
        }

        long dataLong = cfg.convertiDataInMillis(dataRaw);
        if (dataLong <= 0) {
            return null;
        }

        String exchange = nvl(cfg.nomeExchange, "Exchange Generico");
        String wallet = nvl(cfg.nomeWallet, "Principale");

        if (cfg.colonnaWallet >= 0 && cfg.colonnaWallet < riga.length && !safe(riga, cfg.colonnaWallet).isBlank()) {
            wallet = safe(riga, cfg.colonnaWallet);
        }

        String causaleCSV = cfg.getCausaleCSV(riga);

        // Scambio gambe (vedi causaliScambiaGambe): per le causali elencate, scambia le celle grezze
        // di quantita'/quantitaUscita (e di moneta/monetaUscita, se non condividono gia' la colonna
        // con quantita'/quantitaUscita) PRIMA di ogni lettura successiva. Lavora su una copia della
        // riga: gli altri campi (data, causale, id, fee, note...) restano agli indici originali.
        if (!cfg.causaliScambiaGambe.isEmpty() && cfg.causaliScambiaGambe.contains(causaleCSV.trim())
                && cfg.colonnaQuantita >= 0 && cfg.colonnaQuantitaUscita >= 0) {
            riga = riga.clone();
            scambiaColonne(riga, cfg.colonnaQuantita, cfg.colonnaQuantitaUscita);
            if (cfg.colonnaMoneta != cfg.colonnaQuantita || cfg.colonnaMonetaUscita != cfg.colonnaQuantitaUscita) {
                scambiaColonne(riga, cfg.colonnaMoneta, cfg.colonnaMonetaUscita);
            }
        }

        String walletOverride = cfg.walletPerCausale.get(causaleCSV);
        if (walletOverride != null && !walletOverride.isBlank()) {
            wallet = walletOverride;
        }

        // Tipo di derivato (campo 44): va su ogni movimento nato dalla riga, le commissioni come
        // COMMISSIONE. Solo identificazione, nessun calcolo lo legge (vedi Derivati).
        String tipoDerivato = cfg.tipoDerivato(causaleCSV);
        String tipoDerivatoFee = tipoDerivato.isEmpty() ? "" : Derivati.COMMISSIONE;

        String tipoMovimento = tipoForzato != null ? tipoForzato : cfg.tipoMovimentoPerRiga(riga);
        if (tipoMovimento == null || tipoMovimento.isBlank()) {
            scarta("CAUSALE SCONOSCIUTA: " + causaleCSV, Arrays.toString(riga));
            return null;
        }
        if (tipoMovimento.equalsIgnoreCase("IGNORA") || tipoMovimento.equalsIgnoreCase("NON CONSIDERARE")) {
            return null;
        }

        String[] pPrimaria = leggiCoppiaMonetaQuantita(riga, cfg, cfg.colonnaMoneta, cfg.colonnaQuantita);
        String qtaStr = pPrimaria[0];
        String moneta = pPrimaria[1];
        String[] pFee = leggiCoppiaMonetaQuantita(riga, cfg, cfg.colonnaMonetaFee, cfg.colonnaQuantitaFee);
        String qtaFee = pFee[0];
        String monetaFee = pFee[1];
        String valoreEuro = normalizzaNumero(safe(riga, cfg.colonnaValoreEuro));
        String prezzo = normalizzaNumero(safe(riga, cfg.colonnaPrezzo));
        String idTrans = safe(riga, cfg.colonnaIDTransazione);

        // Gestione segno da colonna dedicata
        if (cfg.colonnaSegno >= 0 && cfg.colonnaSegno < riga.length) {
            String segno = safe(riga, cfg.colonnaSegno);
            if ("-".equals(segno) && !qtaStr.startsWith("-")) {
                qtaStr = "-" + qtaStr;
            } else if ("+".equals(segno)) {
                qtaStr = qtaStr.replace("-", "");
            }
        }

        // Forzatura segno in base alla causale CSV
        ConfigurazioneImport.RegolaSegno regola = cfg.regolaSegno(causaleCSV);
        if (regola == ConfigurazioneImport.RegolaSegno.FORZATO_USCITA) {
            if (!qtaStr.startsWith("-")) {
                qtaStr = "-" + qtaStr;
            }
        } else if (regola == ConfigurazioneImport.RegolaSegno.FORZATO_ENTRATA) {
            qtaStr = qtaStr.replace("-", "");
        }

        // Forzatura di verso globale (vedi versoForzato): si applica a prescindere dalla causale,
        // per i file a direzione unica dove non c'e' nessuna colonna causale affidabile da cui
        // dedurla riga per riga.
        if (cfg.versoForzato == ConfigurazioneImport.RegolaSegno.FORZATO_USCITA) {
            if (!qtaStr.startsWith("-")) {
                qtaStr = "-" + qtaStr;
            }
        } else if (cfg.versoForzato == ConfigurazioneImport.RegolaSegno.FORZATO_ENTRATA) {
            qtaStr = qtaStr.replace("-", "");
        }

        Moneta mOUT = null;
        Moneta mIN = null;
        BigDecimal qtaPrimaria = null;
        // Riga a gamba singola con la stessa moneta su Input e Output e l'importo letto dalla colonna
        // principale (vedi sotto): quell'importo e' gia' al netto della fee, quindi non va ricostruito il lordo.
        boolean importoGiaNettoDiFee = false;

        // Lato principale letto da moneta/quantita
        if (!qtaStr.isBlank() && Funzioni.isNumeric(qtaStr, false)) {
            BigDecimal qta = new BigDecimal(qtaStr);
            qtaPrimaria = qta;
            if (qta.compareTo(BigDecimal.ZERO) < 0) {
                mOUT = new Moneta();
                mOUT.InserisciValori(moneta, qta.stripTrailingZeros().toPlainString(), "", "");
                mOUT.AssegnaTipoAuto();
            } else if (qta.compareTo(BigDecimal.ZERO) > 0) {
                mIN = new Moneta();
                mIN.InserisciValori(moneta, qta.stripTrailingZeros().toPlainString(), "", "");
                mIN.AssegnaTipoAuto();
            }
        }

        // Eventuale lato uscita separato sulla stessa riga
        if (cfg.colonnaQuantitaUscita >= 0 && cfg.colonnaMonetaUscita >= 0) {
            String[] pUscita = leggiCoppiaMonetaQuantita(riga, cfg, cfg.colonnaMonetaUscita, cfg.colonnaQuantitaUscita);
            String qtaOut = pUscita[0];
            String monOut = pUscita[1];

            if (!qtaOut.isBlank() && Funzioni.isNumeric(qtaOut, false)) {
                BigDecimal qOut = new BigDecimal(qtaOut);

                // Formato "gamba doppia con segno sull'uscita": la riga ha SEMPRE due colonne moneta,
                // ma sono le due gambe di UNO scambio solo quando le monete differiscono. Quando la
                // moneta di uscita coincide con quella principale (export tipo Nexo: 'Interest',
                // 'Top up', 'Withdrawal', term deposit… ripetono la stessa moneta su Input e Output),
                // la riga e' un movimento a gamba singola: il verso lo da il segno della colonna di
                // uscita (l'unica che lo porta), l'importo lo da la colonna principale (che e' quello
                // effettivo: su 'Top up' Input e Output differiscono di poco per via della fee di rete).
                // Eccezione: alcuni 'Top up Crypto' promozionali di Nexo ('Campaign Rewards') mettono
                // l'importo solo su Input e lasciano Output a 0 — se la principale e' zero (o assente) si
                // ripiega su quella di uscita, altrimenti la riga verrebbe scartata con qta=0.
                // Senza questo, un accredito di interessi 'NEXO -> NEXO' diventerebbe un finto scambio.
                boolean stessaMoneta = !monOut.isBlank() && monOut.equalsIgnoreCase(moneta);

                if (cfg.gambaDoppiaConSegnoSuUscita && stessaMoneta) {
                    mOUT = null;
                    mIN = null;
                    importoGiaNettoDiFee = qtaPrimaria != null && qtaPrimaria.signum() != 0;
                    BigDecimal importo = (qtaPrimaria != null && qtaPrimaria.signum() != 0 ? qtaPrimaria : qOut).abs();
                    if (qOut.signum() != 0 && importo.signum() != 0) {
                        Moneta m = new Moneta();
                        String q = (qOut.signum() < 0 ? importo.negate() : importo).stripTrailingZeros().toPlainString();
                        m.InserisciValori(monOut, q, "", "");
                        m.AssegnaTipoAuto();
                        if (qOut.signum() < 0) mOUT = m; else mIN = m;
                    }
                } else if (qOut.compareTo(BigDecimal.ZERO) > 0) {
                    mOUT = new Moneta();
                    mOUT.InserisciValori(monOut, "-" + qOut.stripTrailingZeros().toPlainString(), "", "");
                    mOUT.AssegnaTipoAuto();
                } else if (qOut.compareTo(BigDecimal.ZERO) < 0) {
                    mOUT = new Moneta();
                    mOUT.InserisciValori(monOut, qOut.stripTrailingZeros().toPlainString(), "", "");
                    mOUT.AssegnaTipoAuto();
                }
            }
        }

        // Contropartita dalla nota (vedi contropartitaDaNota): la gamba che manca alla riga, al netto della
        // commissione, che esce piu' sotto come movimento COMMISSIONI nella stessa moneta.
        ContropartitaNota contropartita = null;
        if (cfg.contropartitaDaNota.containsKey(causaleCSV.trim())) {
            contropartita = contropartitaDaNota(riga, cfg);
            if (contropartita == null) {
                scarta("NOTA SENZA CONTROPARTITA: " + causaleCSV, Arrays.toString(riga));
                return null;
            }
            boolean acquisto = mIN != null;
            BigDecimal q = acquisto ? contropartita.quantita().negate() : contropartita.quantita();
            Moneta m = new Moneta();
            m.InserisciValori(contropartita.moneta(), q.stripTrailingZeros().toPlainString(), "", "");
            m.AssegnaTipoAuto();
            if (acquisto) mOUT = m; else mIN = m;
        }

        // Controvalore "al netto della sola commissione" (Coinbase Buy): il Total del CSV comprende
        // commissione + spread; il costo di carico e' Total - commissione (lo spread resta). Per le
        // causali in causaliControvaloreConCommissione la riga porta la sola gamba crypto in entrata:
        // si sintetizza la gamba FIAT in uscita di quell'importo, così l'acquisto diventa un vero
        // scambio FIAT->crypto (categoria AC invece di deposito crypto), e la commissione esce come
        // movimento COMMISSIONI a se'.
        String controvaloreNetto = controvaloreAlNetto(riga, cfg);
        String valutaControv = "";
        BigDecimal commControv = BigDecimal.ZERO;
        boolean causaleConCommissione = controvaloreNetto != null
                && cfg.causaliControvaloreConCommissione.contains(causaleCSV.trim());

        // Acquisto pagato con strumento ESTERNO al saldo dell'exchange (carta, Apple/Google Pay,
        // bonifico diretto): riconosciuto dall'assenza, nella nota, di ogni marcatore di
        // "pagamento dal saldo" (es. Coinbase "using EUR Wallet"). Per queste righe NON si
        // sintetizza la gamba FIAT in uscita ne' il movimento COMMISSIONI: sotto, il movimento
        // viene marcato campo5/campo18 come "DAC - Acquisto Crypto" e il motore lo carica a costo
        // pieno (Total - fee) senza movimentare euro. Nota vuota => comportamento invariato.
        boolean pagamentoEsterno = false;
        if (causaleConCommissione && !cfg.noteAcquistoDaSaldo.isEmpty()) {
            String noteLower = (cfg.colonnaNote >= 0 ? safe(riga, cfg.colonnaNote) : "").toLowerCase();
            if (!noteLower.isBlank()) {
                boolean daSaldo = false;
                for (String s : cfg.noteAcquistoDaSaldo) {
                    if (!s.isBlank() && noteLower.contains(s.toLowerCase())) { daSaldo = true; break; }
                }
                pagamentoEsterno = !daSaldo;
            }
        }

        if (controvaloreNetto != null) {
            valutaControv = cfg.colControvaloreValuta >= 0
                    ? cfg.normalizzaMoneta(safe(riga, cfg.colControvaloreValuta)) : "EUR";
            commControv = commissioneControvalore(riga, cfg);
            if (causaleConCommissione && !pagamentoEsterno && mOUT == null && mIN != null && !valutaControv.isBlank()) {
                mOUT = new Moneta();
                mOUT.InserisciValori(valutaControv, "-" + controvaloreNetto, "", "");
                mOUT.AssegnaTipoAuto();
            }
        }

        String prezzoMov = controvaloreNetto != null ? controvaloreNetto
                : (!valoreEuro.isBlank() ? valoreEuro : prezzo);

        // Nota da riportare nel campo [21] del movimento
        String nota = cfg.colonnaNote >= 0 ? safe(riga, cfg.colonnaNote) : null;

        // Fee: sempre trattata come valore assoluto positivo di lavoro
        boolean haFee = !qtaFee.isBlank()
                && !monetaFee.isBlank()
                && Funzioni.isNumeric(qtaFee, false)
                && new BigDecimal(qtaFee).compareTo(BigDecimal.ZERO) != 0;

        BigDecimal qtaFeeBD = BigDecimal.ZERO;
        if (haFee) {
            qtaFeeBD = new BigDecimal(qtaFee).abs();
            // Prelievo Nexo con fee (Input -0,006, Output 0,0059, Fee 0,0001): Output e' gia'
            // il netto inviato, Input il totale addebitato. Sottrarre la fee una seconda volta faceva
            // sparire 0,0001 dalle rimanenze (PRELIEVO + COMMISSIONI = Output - Fee invece di Input).
            if (!importoGiaNettoDiFee) {
                ricostruisciLordoConFee(mOUT, monetaFee, qtaFeeBD, cfg);
                ricostruisciLordoConFee(mIN, monetaFee, qtaFeeBD, cfg);
            }
        }

        // Gamba speculare (walletSpecularePerCausale): stesso importo a segno invertito su un altro
        // sotto-wallet. Il numero di movimento delle due gambe non e' fisso ma deciso dal segno della
        // riga, perche' l'uscita deve sempre precedere l'entrata nell'ordinamento di MappaCryptoWallet
        // (TreeMap sull'ID) e quale delle due gambe sia l'uscita dipende dalla riga: su una riga
        // negativa esce la principale, su una positiva esce la speculare.
        // Si agisce sul TERZO campo dell'ID (numMovimento) e non sul quarto: il quarto e' quello che
        // getIDUnivoco incrementa in scrittura per risolvere le collisioni (incrementaQuartoCampoID),
        // quindi un ordinamento affidato a quello potrebbe essere ribaltato da una collisione esterna.
        // Nota: MovimentiCrypto.creaMovimento forza numMovimento a "000" sui depositi FIAT puri; una
        // gamba TI non e' mai DF, ma su una causale che risolvesse in DF quel forzamento vincerebbe.
        String walletSpeculare = cfg.walletSpecularePerCausale.get(causaleCSV);
        boolean chiedeSpeculare = walletSpeculare != null && !walletSpeculare.isBlank();
        // Solo su righe a gamba singola: su una riga che muove gia' due monete lo speculare non e'
        // definito (quale delle due si rispecchia?), quindi si emette il solo movimento principale.
        boolean haSpeculare = chiedeSpeculare && (mOUT == null) != (mIN == null);
        if (chiedeSpeculare && !haSpeculare) {
            LoggerGC.ScriviErrore("walletSpecularePerCausale: la causale \"" + causaleCSV
                    + "\" non e' a gamba singola, gamba speculare non emessa - " + Arrays.toString(riga));
        }
        boolean principaleInUscita = mOUT != null;
        int nmPrincipale = (!haSpeculare || principaleInUscita) ? 1 : 2;
        int nmSpeculare = principaleInUscita ? 2 : 1;

        // Movimento principale
        String[] rt = MovimentiCrypto.creaMovimento(
                mOUT, mIN, exchange, wallet, dataLong,
                prezzoMov, "CSV", nmPrincipale, 1, null, nota, "A",
                idTrans, tipoMovimento, exchange
        );

        if (rt != null) {
            if (rt.length > 7) {
                rt[7] = causaleCSV;
            }
            if (rt.length > 39) {
                rt[39] = "D";
            }
            Derivati.Marca(rt, tipoDerivato);
            // Acquisto con pagamento esterno al saldo: stessa forma gia' prodotta dall'import
            // Crypto.com App (Importazioni.java, "Forzo il fatto che sia un acquisto crypto") -
            // la categoria nell'ID passa da _DC a _AC e campo5 diventa "ACQUISTO CRYPTO", campo18
            // resta vuoto. Il motore instrada su TipoID.equals("AC"): carico a costo pieno
            // campo[15] (= Total - fee, gia' impostato sopra), plusvalenza 0, nessun euro movimentato.
            if (pagamentoEsterno) {
                String[] parts = rt[0].split("_");
                if (parts.length == 5 && parts[4].equals("DC")) {
                    parts[4] = "AC";
                    rt[0] = String.join("_", parts);
                    rt[5] = "ACQUISTO CRYPTO";
                }
            }

            for (Map.Entry<String, Integer> e : cfg.campiExtra.entrySet()) {
                try {
                    int campoMov = Integer.parseInt(e.getKey());
                    int colCsv = e.getValue();
                    if (campoMov < 0 || campoMov >= rt.length) {
                        continue;
                    }
                    String valore = safe(riga, colCsv);
                    // Il campo [29] è il timestamp epoch del movimento, già valorizzato da
                    // creaMovimento. Un campiExtra che vi versa una colonna di testo (era il caso
                    // di "Binance CSV.json" con "29": 6 -> colonna Remark: "Binance Earn", ecc.)
                    // ne distrugge il timestamp. Qui si rifiuta sempre una scrittura non numerica
                    // su [29] e si mantiene il valore calcolato.
                    if (campoMov == 29 && !Funzioni.isNumeric(valore, false)) {
                        LoggerGC.ScriviErrore("campiExtra: ignorata scrittura non numerica sul campo 29 (timestamp): \"" + valore + "\"");
                        continue;
                    }
                    rt[campoMov] = valore;
                } catch (Exception ex) {
                    LoggerGC.ScriviErrore(ex);
                }
            }

            risultato.add(rt);
        }

        // Gamba speculare sul sotto-wallet di destinazione. Nessun prezzo e nessuna commissione: e' uno
        // spostamento interno, la fee della riga resta attaccata alla sola gamba principale.
        if (haSpeculare) {
            Moneta mSpec = (principaleInUscita ? mOUT : mIN).ClonaMoneta();
            // Il segno si inverte con InvertiQta: un replace("-","") cancellerebbe anche il segno
            // dell'esponente e trasformerebbe 1.5E-8 in 1.5E8 (bug M7).
            mSpec.InvertiQta();

            String[] rtSpec = MovimentiCrypto.creaMovimento(
                    principaleInUscita ? null : mSpec,
                    principaleInUscita ? mSpec : null,
                    exchange, walletSpeculare, dataLong,
                    prezzoMov, "CSV", nmSpeculare, 1, null, nota, "A",
                    idTrans, tipoMovimento, exchange
            );
            if (rtSpec != null) {
                if (rtSpec.length > 7) rtSpec[7] = causaleCSV;
                if (rtSpec.length > 39) rtSpec[39] = "D";
                Derivati.Marca(rtSpec, tipoDerivato);
                risultato.add(rtSpec);
            }
        }

        // Movimento commissione separato
        if (haFee) {
            Moneta mFee = new Moneta();
            mFee.InserisciValori(monetaFee, "-" + qtaFeeBD.stripTrailingZeros().toPlainString(), "", "");
            mFee.AssegnaTipoAuto();

            String[] rtFee = MovimentiCrypto.creaMovimento(
                    mFee,
                    null,
                    exchange,
                    wallet,
                    dataLong,
                    null,
                    "CSV",
                    1, 1,
                    null, null,
                    "A",
                    idTrans,
                    "COMMISSIONI",
                    exchange
            );

            if (rtFee != null) {
                if (rtFee.length > 7) {
                    rtFee[7] = causaleCSV;
                }
                if (rtFee.length > 39) {
                    rtFee[39] = "D";
                }
                Derivati.Marca(rtFee, tipoDerivatoFee);
                risultato.add(rtFee);
            }
        }

        // Movimento COMMISSIONI in valuta di controvalore (Coinbase Buy: commissione in EUR, gia'
        // esclusa dal costo di carico da controvaloreAlNetto). Non emesso se la commissione non e' un
        // importo positivo, o se l'acquisto e' stato pagato con strumento esterno al saldo.
        if (causaleConCommissione && !pagamentoEsterno && commControv.signum() > 0 && !valutaControv.isBlank()) {
            Moneta mComm = new Moneta();
            mComm.InserisciValori(valutaControv, "-" + commControv.stripTrailingZeros().toPlainString(), "", "");
            mComm.AssegnaTipoAuto();

            String[] rtComm = MovimentiCrypto.creaMovimento(
                    mComm, null, exchange, wallet, dataLong,
                    null, "CSV", 1, 1, null, nota, "A",
                    idTrans, "COMMISSIONI", exchange
            );
            if (rtComm != null) {
                if (rtComm.length > 7) rtComm[7] = causaleCSV;
                if (rtComm.length > 39) rtComm[39] = "D";
                Derivati.Marca(rtComm, tipoDerivatoFee);
                risultato.add(rtComm);
            }
        }

        // Movimento COMMISSIONI della contropartita letta dalla nota, nella sua moneta (EUR o USDC): il
        // controvalore e' la commissione gia' convertita in euro dall'exchange, quando la config la indica.
        if (contropartita != null && contropartita.commissione().signum() > 0) {
            Moneta mComm = new Moneta();
            mComm.InserisciValori(contropartita.moneta(),
                    contropartita.commissione().negate().stripTrailingZeros().toPlainString(), "", "");
            mComm.AssegnaTipoAuto();
            String prezzoComm = normalizzaNumero(safe(riga, cfg.colonnaCommissioneEuroContropartita));

            String[] rtComm = MovimentiCrypto.creaMovimento(
                    mComm, null, exchange, wallet, dataLong,
                    prezzoComm.isBlank() ? null : prezzoComm, "CSV", 1, 1, null, nota, "A",
                    idTrans, "COMMISSIONI", exchange
            );
            if (rtComm != null) {
                if (rtComm.length > 7) rtComm[7] = causaleCSV;
                if (rtComm.length > 39) rtComm[39] = "D";
                Derivati.Marca(rtComm, tipoDerivatoFee);
                risultato.add(rtComm);
            }
        }

        // Commissioni della riga collegate alla sola gamba principale: la speculare e' uno spostamento
        // interno e non riceve la chiave (Collega ignora comunque le righe che non sono CM)
        CommissioniCollegate.Collega(rt, risultato.toArray(new String[0][]));

        return risultato.isEmpty() ? null : risultato;

    } catch (Exception ex) {
        LoggerGC.ScriviErrore(ex);
        return null;
    }
}
    
 
    // -------------------------------------------------------------------------
    // UTILITY
    // -------------------------------------------------------------------------
    /**
     * Restituisce il contenuto di una colonna in modo sicuro.
     *
     * <p>
     * Se l'array è nullo, l'indice è fuori range oppure il valore è nullo,
     * restituisce stringa vuota invece di lanciare eccezioni.</p>
     *
     * @param arr array sorgente
     * @param idx indice della colonna da leggere
     * @return contenuto trimmato della colonna, oppure stringa vuota
     */
    private static String safe(String[] arr, int idx) {
        if (arr == null || idx < 0 || idx >= arr.length || arr[idx] == null) {
            return "";
        }
        return arr[idx].trim();
    }

    /**
     * Normalizza una rappresentazione numerica proveniente dal CSV.
     *
     * <p>
     * Il metodo:</p>
     * <ul>
     * <li>rimuove spazi superflui (compreso lo spazio unificatore {@code U+00A0});</li>
     * <li>rimuove il simbolo di valuta anteposto o posposto ({@code € $ £ ¥}), come
     * negli export Coinbase ({@code €0.05}, {@code -€1.50}) e Nexo ({@code $1000.50}):
     * il segno meno resta dov'è, quindi {@code -€1.50} diventa {@code -1.50};</li>
     * <li>converte la virgola decimale in punto;</li>
     * <li>trasforma la notazione scientifica in formato decimale espanso
     * tramite {@link BigDecimal#toPlainString()}.</li>
     * </ul>
     * <p>Non gestisce il separatore delle migliaia: gli export trattati usano il punto
     * come separatore decimale e nessun raggruppamento.</p>
     *
     * <p>
     * L'ultimo punto è importante per evitare problemi nei casi in cui il CSV
     * contenga valori come {@code 9.4E-7}, che devono essere preservati come
     * quantità decimale effettiva.</p>
     *
     * @param s stringa numerica da normalizzare
     * @return numero normalizzato, oppure stringa vuota se il valore è assente
     */
    private static String normalizzaNumero(String s) {
        if (s == null) {
            return "";
        }
        s = s.trim();
        if (s.isBlank()) {
            return "";
        }
        s = s.replace(" ", "").replace(" ", "")
             .replace("€", "").replace("$", "").replace("£", "").replace("¥", "")
             .replace(",", ".");

        // Converti notazione scientifica (es. 9.4E-7, 1.2e+3) in decimale piano
        try {
            if (s.toUpperCase().contains("E")) {
                s = new BigDecimal(s).toPlainString();
            }
        } catch (NumberFormatException ex) {
            // se non è un numero valido lascia passare così com'è
        }

        return s;
    }

    /** Quanti campi ha la riga senza contare quelli vuoti in coda: alcuni export chiudono le righe di dati con un separatore. */
    static int colonnePiene(String[] campi) {
        int n = campi.length;
        while (n > 0 && (campi[n - 1] == null || campi[n - 1].isBlank())) n--;
        return n;
    }

    /**
     * Il primo valore delle colonne numeriche della riga (quantita', commissione, controvalore, prezzo) che contiene
     * cifre ma non si legge come numero, per esempio {@code 1.234,56} con il punto delle migliaia. Un valore senza
     * cifre ({@code --}, {@code N/A}) e' un segnaposto per "nessun valore", come una cella vuota, e non conta.
     * @return il valore come scritto nel file, {@code null} se sono tutti leggibili
     */
    static String numeroIlleggibile(String[] riga, ConfigurazioneImport cfg) {
        //{colonna moneta, colonna quantita'}
        int[][] coppie = {
            {cfg.colonnaMoneta, cfg.colonnaQuantita},
            {cfg.colonnaMonetaUscita, cfg.colonnaQuantitaUscita},
            {cfg.colonnaMonetaFee, cfg.colonnaQuantitaFee}};
        for (int[] c : coppie) {
            int colonna = c[1];
            if (colonna < 0) continue;
            String grezzo = safe(riga, colonna);
            //Valore composto ("400 AME"): conta solo la parte prima del separatore, come in leggiCoppiaMonetaQuantita
            if (!cfg.separatoreValoreMoneta.isEmpty() && c[0] == colonna) {
                int idx = grezzo.indexOf(cfg.separatoreValoreMoneta);
                if (idx >= 0) grezzo = grezzo.substring(0, idx);
            }
            if (illeggibile(grezzo)) return grezzo.trim();
        }
        for (int colonna : new int[]{cfg.colonnaValoreEuro, cfg.colonnaPrezzo}) {
            if (colonna >= 0 && illeggibile(safe(riga, colonna))) return safe(riga, colonna).trim();
        }
        return null;
    }

    /** Una colonna numerica della riga e' un intero e il campo dopo ha solo cifre: la forma di 12,5 diviso dal separatore. */
    static boolean numeroSpezzato(String[] campi, ConfigurazioneImport cfg) {
        for (int k : new int[]{cfg.colonnaQuantita, cfg.colonnaQuantitaUscita, cfg.colonnaQuantitaFee,
            cfg.colonnaValoreEuro, cfg.colonnaPrezzo}) {
            if (k >= 0 && k + 1 < campi.length && campi[k].trim().matches("[-+]?\\d+")
                    && campi[k + 1].trim().matches("\\d+")) return true;
        }
        return false;
    }

    private static boolean illeggibile(String grezzo) {
        if (grezzo == null || !grezzo.chars().anyMatch(Character::isDigit)) return false;
        String n = normalizzaNumero(grezzo);
        return !n.isBlank() && !Funzioni.isNumeric(n, false);
    }

    /** Scambia in-place due colonne di una riga CSV gia' splittata (no-op se un indice e' &lt; 0 o fuori range). */
    private static void scambiaColonne(String[] riga, int a, int b) {
        if (a < 0 || b < 0 || a >= riga.length || b >= riga.length) {
            return;
        }
        String tmp = riga[a];
        riga[a] = riga[b];
        riga[b] = tmp;
    }

    /**
     * Spezza la cella "BASE-QUOTE" (vedi {@link ConfigurazioneImport#colonnaCoppia}) in due colonne
     * virtuali accodate alla riga, agli indici {@code colonnaCoppiaBase}/{@code colonnaCoppiaQuote}.
     * Si fa alla lettura del file, e non dentro {@code costruisciMovimenti}, perche' la moneta della
     * riga la leggono anche il raggruppamento, la raccolta dei prezzi e lo scambio gambe: da li' in poi
     * sono colonne come le altre e nessuno di quei punti deve sapere che non stavano nel CSV.
     *
     * @return la riga allungata, oppure {@code null} se la cella non e' una coppia
     */
    private static String[] espandiCoppia(String[] campi, ConfigurazioneImport cfg) {
        String cella = safe(campi, cfg.colonnaCoppia);
        int idx = cella.indexOf(cfg.separatoreCoppia);
        if (idx <= 0 || idx + cfg.separatoreCoppia.length() >= cella.length()) {
            return null;
        }
        String[] nuova = Arrays.copyOf(campi, Math.max(campi.length,
                Math.max(Math.max(cfg.colonnaCoppiaBase, cfg.colonnaCoppiaQuote), cfg.colonnaCoppiaImporto) + 1));
        for (int i = campi.length; i < nuova.length; i++) {
            nuova[i] = "";
        }
        nuova[cfg.colonnaCoppiaBase] = cella.substring(0, idx).trim();
        nuova[cfg.colonnaCoppiaQuote] = cella.substring(idx + cfg.separatoreCoppia.length()).trim();
        if (cfg.colonnaCoppiaImporto >= 0) {
            nuova[cfg.colonnaCoppiaImporto] = prodottoQuantitaPrezzo(
                    safe(campi, cfg.colonnaCoppiaImportoQta), safe(campi, cfg.colonnaCoppiaImportoPrezzo));
        }
        return nuova;
    }

    /** La riga allungata con celle vuote fino a contenere l'indice {@code colonna}. */
    private static String[] conColonna(String[] campi, int colonna) {
        if (colonna < campi.length) return campi;
        String[] nuova = Arrays.copyOf(campi, colonna + 1);
        for (int i = campi.length; i < nuova.length; i++) nuova[i] = "";
        return nuova;
    }

    /**
     * Una colonna calcolata (vedi {@link ConfigurazioneImport#colonneCalcolate}): risultato esatto, sempre in notazione
     * normale ({@code toPlainString}, mai {@code 2.5E-9}, che verrebbe letto come quantita' in uscita, bug M7), o
     * stringa vuota se un operando manca o non e' un numero, o il divisore e' zero.
     */
    static String calcola(String operazione, String a, String b) {
        String x = normalizzaNumero(a);
        String y = normalizzaNumero(b);
        if (x.isBlank() || y.isBlank() || !Funzioni.isNumeric(x, false) || !Funzioni.isNumeric(y, false)) {
            return "";
        }
        BigDecimal p = new BigDecimal(x), q = new BigDecimal(y);
        BigDecimal r;
        switch (operazione) {
            case "prodotto" -> r = p.multiply(q);
            case "somma" -> r = p.add(q);
            case "differenza" -> r = p.subtract(q);
            case "quoziente" -> {
                if (q.signum() == 0) return "";
                r = p.divide(q, java.math.MathContext.DECIMAL128);
            }
            default -> {
                return "";
            }
        }
        return r.signum() == 0 ? "0" : r.stripTrailingZeros().toPlainString();
    }

    /**
     * Prodotto esatto quantita' x prezzo, come testo senza zeri finali ("19.985"), o stringa vuota se uno dei due
     * fattori manca o non e' un numero (vedi {@link ConfigurazioneImport#colonnaCoppiaImporto}).
     */
    static String prodottoQuantitaPrezzo(String quantita, String prezzo) {
        String q = normalizzaNumero(quantita);
        String p = normalizzaNumero(prezzo);
        if (q.isBlank() || p.isBlank() || !Funzioni.isNumeric(q, false) || !Funzioni.isNumeric(p, false)) {
            return "";
        }
        return new BigDecimal(q).multiply(new BigDecimal(p)).stripTrailingZeros().toPlainString();
    }

    /**
     * Legge una coppia quantita'/moneta, gestendo il caso "valore composto" (vedi
     * {@link ConfigurazioneImport#separatoreValoreMoneta}): se le due colonne configurate
     * coincidono, la cella e' "NUMERO&lt;separatore&gt;SIMBOLO" in un'unica cella (es. Gate.io
     * "400 AME") e va spezzata sul primo separatore invece di leggere due colonne distinte.
     *
     * @return {quantita' normalizzata, moneta normalizzata}
     */
    private static String[] leggiCoppiaMonetaQuantita(String[] riga, ConfigurazioneImport cfg,
            int colonnaMoneta, int colonnaQuantita) {
        if (!cfg.separatoreValoreMoneta.isEmpty() && colonnaQuantita >= 0 && colonnaMoneta == colonnaQuantita) {
            String raw = safe(riga, colonnaQuantita);
            int idx = raw.indexOf(cfg.separatoreValoreMoneta);
            if (idx >= 0) {
                return new String[]{
                    normalizzaNumero(raw.substring(0, idx)),
                    cfg.normalizzaMoneta(raw.substring(idx + cfg.separatoreValoreMoneta.length()))
                };
            }
        }
        return new String[]{
            normalizzaNumero(safe(riga, colonnaQuantita)),
            cfg.normalizzaMoneta(safe(riga, colonnaMoneta))
        };
    }

    /**
     * Restituisce una stringa di fallback se il valore passato è nullo o vuoto.
     *
     * @param s valore originale
     * @param def valore di default
     * @return {@code s} se valorizzata, altrimenti {@code def}
     */
    private static String nvl(String s, String def) {
        return (s == null || s.isBlank()) ? def : s;
    }

    /**
     * Una riga di testa e' riconoscibile dalla colonna della data e dal resto della riga: al posto della data c'e'
     * un testo ("Timestamp", "Date(UTC)") senza nessuna cifra, e nessun'altra colonna e' un numero. Una data
     * scritta male ne ha sempre, e una riga di dati con la data assente ("N/A", "-") ha i suoi importi: restano
     * fra le righe sconosciute.
     *
     * @param campi la riga gia' divisa in colonne
     * @param colonnaData indice della colonna della data
     */
    static boolean RigaDiTesta(String[] campi, int colonnaData) {
        String dataStr = safe(campi, colonnaData);
        if (dataStr == null || dataStr.isBlank() || dataStr.chars().anyMatch(Character::isDigit)) {
            return false;
        }
        for (int i = 0; i < campi.length; i++) {
            if (i != colonnaData && campi[i] != null
                    && campi[i].replaceAll("[€$£¥\\s]", "").matches("[-+]?\\d+([.,]\\d+)*([eE][-+]?\\d+)?")) {
                return false;
            }
        }
        return true;
    }

    /**
     * Registra una riga come scartata durante il processo di importazione.
     *
     * <p>
     * Il metodo aggiorna il log testuale dei movimenti sconosciuti e incrementa
     * i contatori globali degli scarti. Viene usato per righe non valide,
     * causali non riconosciute o record non importabili.</p>
     *
     * @param motivo descrizione sintetica del motivo dello scarto
     * @param riga contenuto originale della riga o sua rappresentazione
     * testuale
     */
    private static void scarta(String motivo, String riga) {
        Importazioni.AccodaSconosciuti(motivo + " | " + riga + "\n");
        //Solo "sconosciute": TrasazioniScartate nel resoconto vuol dire "gia' esistenti", e
        //contarla anche li' faceva risultare doppione una riga illeggibile. In un import completo
        //non si vedeva perche' ScriviListaSuMappaCrypto sovrascrive TrasazioniScartate; dopo un
        //Interrompi (uscita prima della scrittura) il conteggio restava e compariva come
        //"1 scartata perche' gia' esistente" su un archivio vuoto (2026-09-27).
        Importazioni.TrasazioniSconosciute++;
    }

    // =========================================================================
    // CLASSE CONFIGURAZIONE
    // =========================================================================
    /**
     * Contenitore della configurazione JSON usata per pilotare l'importazione
     * CSV.
     *
     * <p>
     * Questa classe descrive sia la struttura fisica del file sorgente
     * (separatore, encoding, colonne, formato data), sia le regole funzionali
     * necessarie per trasformare le righe CSV nei movimenti interni
     * dell'applicazione.</p>
     *
     * <p>
     * Tra gli aspetti configurabili rientrano:</p>
     * <ul>
     * <li>mappatura delle causali CSV verso le tipologie interne;</li>
     * <li>regole di segno per entrate e uscite;</li>
     * <li>causali da trattare come movimenti chiusi/singoli;</li>
     * <li>causali per cui è ammessa una tolleranza temporale di
     * consolidamento;</li>
     * <li>rinomina o pulizia dei simboli moneta;</li>
     * <li>override del wallet in base alla causale;</li>
     * <li>copia di colonne CSV in campi extra del movimento finale.</li>
     * </ul>
     *
     * <p>
     * L'obiettivo è rendere l'importatore il più possibile riusabile per
     * exchange diversi senza duplicare codice Java per ogni nuovo formato
     * CSV.</p>
     */
    public static class ConfigurazioneImport {

        public String nomeExchange = "";
        /**
         * Exchange da preferire quando si cerca il prezzo di un movimento importato da questa
         * configurazione (colonna {@code exchange} di {@code PrezziNew} - stesso id usato da CCXT,
         * minuscolo: {@code "binance"}, {@code "okx"}...). Tutti e 7 gli exchange configurati vengono
         * comunque interrogati allo scaricamento ({@code Prezzi.RecuperaPrezziDaCCXT}): questo campo
         * sceglie solo quale dei prezzi già scaricati usare quando più di uno è disponibile, non
         * limita da chi si scarica. Vuoto (default) = nessuna preferenza, comportamento di sempre.
         * Vale solo al momento dell'import (vedi ImportazioneGenerica.consolidaGruppo): le rivalorizzazioni
         * fiscali successive (Calcoli_RT/Calcoli_RW) non lo consultano.
         */
        public String fontePrezzoPreferita = "";
        /**
         * Exchange o fornitore dei dati sotto cui raggruppare questa configurazione nella finestra di
         * import: è la voce della prima combo, e il suo slug è anche il nome del file del logo in
         * {@code config/loghi/}.
         * <p>Va indicato solo quando il fornitore non si ricava da solo, perché nell'ordine normale
         * basta {@link #nomeExchange} (formati di un singolo exchange) oppure una parola nota nel nome
         * del file (formati multi-exchange come CoinTracking e Tatax, vedi
         * {@code Importazioni_Gestione.FornitoreDaNomeFile}). In mancanza di tutto si usa il nome del
         * file di configurazione.
         */
        public String fornitore = "";
        /**
         * Nome dell'estrazione all'interno del fornitore, cioè la voce della seconda combo: {@code "CSV"},
         * {@code "Funding"}, {@code "Trading"}… Va scritto senza ripetere il nome del fornitore, che è già
         * nella prima combo. Se vuoto si usa il nome del file di configurazione.
         */
        public String estrazione = "";
        /**
         * Testo libero che descrive le caratteristiche di questo import (da dove si scarica il file,
         * cosa copre, limiti noti). Non incide sull'importazione: viene mostrato come tooltip sulla
         * voce corrispondente nella finestra {@code Importazioni_Gestione}. Vuoto = nessun tooltip.
         */
        public String descrizione = "";
        /**
         * Versione minima dell'applicazione (es. {@code "1.0.65"}) che sa interpretare questa
         * configurazione. Vuoto (default) = nessun vincolo, si comporta come oggi. Serve per le
         * configurazioni che usano una funzionalità del formato aggiunta dopo una certa versione
         * (es. {@link #separatoreValoreMoneta}, {@link #causaliScambiaGambe}, {@link #versoForzato}):
         * su un push di {@code config/import/}, un'installazione con l'app ancora alla versione
         * precedente vedrebbe il file ma non saprebbe interpretarne i campi nuovi. Il confronto è in
         * {@code Funzioni.VersioneAppAlmeno}; chi COSTRUISCE l'elenco delle estrazioni disponibili
         * ({@code Importazioni_Gestione.raccogliEstrazioni}) è responsabile di scartare le
         * configurazioni non ancora supportate, non {@code ConfigurazioneImport.carica} stesso — un
         * caricamento diretto (test, uso da programma) resta sempre possibile.
         */
        public String versioneMinimaApp = "";
        public String nomeWallet = "Principale";
        public String separatore = ",";
        public String encoding = "UTF-8";
        public boolean testing = false;
        public int righeIntestazione = 1;
        public int rigaIntestazione = 1;
        public boolean autoDetectColonne = false;
        public String formatoData = "yyyy-MM-dd HH:mm:ss";
        /**
         * Ora da aggiungere a una data che nel file ha solo il giorno ({@code "23:59:59"}), quando la stessa colonna ha
         * altre righe con l'orario completo di {@link #formatoData}: per esempio lo storico Simple Earn di Binance, dove
         * le Real-time APR hanno solo la data e i Bonus anche l'ora. Senza (default {@code null}) quelle righe non si
         * leggono e vengono scartate. Si usa solo se la data non si legge con {@link #formatoData}.
         * <p>L'ora è in <b>UTC</b>, qualunque sia il fuso del file: Binance mette nel nome dell'export il fuso scelto
         * sul sito (es. {@code (UTC+2)}) e lo applica agli orari dei Bonus, ma il giorno delle Real-time è sempre il
         * giorno UTC (stesse date negli export UTC0 e UTC+2). Letto nel fuso del file, il 1° gennaio cadrebbe il 31
         * dicembre dell'anno prima in ora italiana.
         */
        public String oraSeSoloData = null;
        public String fuso = "UTC";
        /**
         * Etichetta con cui il file dichiara il proprio fuso in una riga di intestazione (es. {@code "Time Zone:"}
         * negli export OKX, dove il fuso e' quello scelto dall'utente al momento dell'export). Se la trova,
         * {@link ImportazioneGenerica#leggiCSV} sostituisce {@link #fuso} con quel valore; se manca (export
         * vecchi) resta {@link #fuso}. Default {@code null}: nessuna ricerca.
         */
        public String fusoDaIntestazione = null;

        /**
         * Fuso di un intervallo di date (chiave {@code fusoPerPeriodo}): per i file che cambiano fuso nel tempo (il
         * DnWHistory di Nexo Pro e' UTC nel 2023 e ora locale nel 2025). Si sceglie dalla data della riga cosi' come
         * e' scritta, estremi compresi, e <b>vince</b> su tutto il resto ({@link #fusoDaIntestazione}, scelta
         * all'import, {@link #fuso}) solo per quelle righe. Vuoto (default) = nessun effetto.
         */
        public record FusoPeriodo(java.time.LocalDate da, java.time.LocalDate a, String fuso) {}
        public List<FusoPeriodo> fusoPerPeriodo = new ArrayList<>();

        /**
         * Colonna VIRTUALE calcolata da due colonne della riga (chiave {@code colonneCalcolate}), accodata alla
         * lettura del file dopo la {@code coppia}: si applicano in ordine, quindi una puo' usare quelle prima.
         * Operazioni: {@code prodotto}, {@code quoziente}, {@code somma}, {@code differenza}. Cella vuota se un
         * operando manca o non e' un numero, o se il divisore e' zero.
         */
        public record ColonnaCalcolata(int colonna, String operazione, int a, int b) {}
        public List<ColonnaCalcolata> colonneCalcolate = new ArrayList<>();

        /**
         * Regola su una riga (chiave {@code regoleRiga}), applicata alla lettura del file dopo le colonne calcolate:
         * una condizione sola su una colonna ({@code uguale} o {@code contiene}, senza distinzione di maiuscole, o
         * {@code vuota}) e un'azione sola, scrivere un valore fisso in una colonna o scartare la riga (che finisce fra
         * gli scarti del resoconto). Non e' un linguaggio di regole e non deve diventarlo: niente catene, niente
         * altre colonne nel valore. Non puo' scrivere la colonna della data.
         */
        public record RegolaRiga(int colonna, String uguale, String contiene, Boolean vuota, int colonnaImposta,
                String valore, boolean scarta) {

            boolean vale(String[] riga) {
                String c = safe(riga, colonna).trim();
                if (vuota != null) return c.isEmpty() == vuota;
                if (uguale != null) return c.equalsIgnoreCase(uguale);
                return c.toLowerCase().contains(contiene.toLowerCase());
            }
        }
        public List<RegolaRiga> regoleRiga = new ArrayList<>();

        // Indici colonne (-1 = non presente)
        public int colonnaData = 0;
        public int colonnaMoneta = 1;
        public int colonnaQuantita = 2;
        public int colonnaSegno = -1;
        public int colonnaCausale = 3;
        public int colonnaValoreEuro = -1;
        public int colonnaPrezzo = -1;
        public int colonnaMonetaFee = -1;
        public int colonnaQuantitaFee = -1;
        public int colonnaIDTransazione = -1;
        //Colonna su cui raggruppare le righe, quando NON coincide con quella dell'identificativo.
        //Serve perché i due ruoli sono distinti: `idTransazione` dice *chi è* la riga (finisce nel campo [24]
        //del movimento ed è ciò su cui lavora la deduplica), `idGruppo` dice *con chi sta*. Nell'export di
        //trading di OKX ogni gamba e ogni fill hanno un `id` diverso ma condividono l'`Order id`: usare il
        //primo anche per raggruppare spezzerebbe ogni scambio in gambe isolate.
        //Quando non è configurata si raggruppa come sempre sull'identificativo, quindi gli altri file di
        //ImportConfig/ non cambiano comportamento.
        public int colonnaIDGruppo = -1;
        public int colonnaWallet = -1;
        //Colonna del CSV da riportare nel campo Note del movimento ([21]).
        public int colonnaNote = -1;

        //Raggruppamento specifico per causale CSV: sovrascrive colonnaRaggruppamento() per le sole
        //causali elencate. Serve quando due gambe dello stesso movimento condividono una colonna
        //(es. Coinbase 'Convert': stessa stringa Notes) ma NON il timestamp esatto, per cui il
        //raggruppo di default le spezzerebbe. Le altre causali non cambiano comportamento.
        public Map<String, Integer> raggruppamentoPerCausale = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        //--- Controvalore "al netto della sola commissione" (Coinbase Buy/Convert) ---------------------
        //Il costo di carico per queste causali NON e' una colonna diretta ma [colControvaloreTotale] -
        //[colControvaloreCommissione]: il Total del CSV comprende commissione E spread; per le cripto la
        //commissione non e' deducibile (art. 68 c.9-bis TUIR) ma lo spread si', quindi lo spread resta.
        //La commissione conta solo se importo positivo (in alcune righe dust e' un rapporto con segno).
        public int colControvaloreTotale = -1;
        public int colControvaloreCommissione = -1;
        public int colControvaloreValuta = -1;   // valuta della gamba FIAT sintetica e del movimento COMMISSIONI
        public Set<String> causaliControvaloreNetto = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        //Sottoinsieme di causaliControvaloreNetto: la riga porta la sola gamba crypto in entrata, quindi
        //oltre a correggere il controvalore si sintetizza la gamba FIAT in uscita (l'acquisto diventa un
        //vero scambio FIAT->crypto) e la commissione esce come movimento COMMISSIONI a se'.
        public Set<String> causaliControvaloreConCommissione = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        //Marcatori (sottostringa, case-insensitive) che nella colonna note indicano un acquisto pagato
        //DAL SALDO dell'exchange (es. Coinbase: "using EUR Wallet"). Vale solo per le causali in
        //causaliControvaloreConCommissione. Se la nota NON e' vuota e non contiene nessuno di questi
        //marcatori, l'acquisto e' stato pagato con uno strumento ESTERNO al saldo (carta, Apple/Google
        //Pay, bonifico diretto): in quel caso NON si sintetizza la gamba FIAT in uscita ne' il
        //movimento COMMISSIONI, e il movimento resta un solo deposito crypto marcato campo5="ACQUISTO
        //CRYPTO" / campo18="DAC - Acquisto Crypto" (il motore lo carica a costo pieno = Total - fee,
        //senza movimentare euro). Lista vuota = disattivato: ogni Buy sintetizza la gamba FIAT come prima.
        public List<String> noteAcquistoDaSaldo = new ArrayList<>();

        //--- Contropartita scritta solo nel testo della nota (chiave contropartitaDaNota) ------------
        //Coinbase 'Advanced Trade Buy/Sell' e 'Sell': la riga porta la sola gamba crypto, l'altra moneta
        //(EUR o USDC) e il suo importo stanno solo nella nota ("Bought 0.5 FORTH for 3.015 EUR on
        //FORTH-EUR at 6 EUR/FORTH", "Sold 50 USDC for 46.5 EUR"). Causale CSV -> tipo interno: il tipo
        //vive qui e non in mappaCausali, cosi' le versioni che non leggono la chiave continuano a scartare
        //quelle righe come causali sconosciute invece di importarle a gamba singola (vedi
        //ImportazioneGenerica.contropartitaDaNota). La riga e' sempre trattata come movimento chiuso.
        public Map<String, String> contropartitaDaNota = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        //Colonna con la commissione gia' convertita in euro: diventa il controvalore del movimento COMMISSIONI
        //(per le coppie in USDC la commissione e' in USDC). -1 = prezzo cercato come per ogni commissione.
        public int colonnaCommissioneEuroContropartita = -1;

        //--- Classificazione in base al testo libero della colonna note ------------------------------
        //Alcuni export mettono la natura del movimento solo nelle note: Coinbase scrive un premio
        //"Coinbase Earn" come 'Receive' con nota "Received X TOK from Coinbase Earn", indistinguibile
        //da un vero trasferimento se non dal testo. Ogni regola: se la causale CSV combacia (o è
        //assente) e la colonna note contiene la sottostringa, il tipo interno diventa quello indicato.
        public List<RegolaCausaleNota> causalePerNota = new ArrayList<>();

        //--- Tipo di ripiego per una causale rimasta SOLA nel suo gruppo -----------------------------
        //Alcune causali sono la meta' di una coppia che il file non lega con un id (Bybit: il BIT
        //impegnato nel Launchpad e il token ricevuto, a un secondo l'uno dall'altro, ma il token puo'
        //anche arrivare da solo). Con una regola, la riga ha il tipo normale della mappaCausali se nel
        //gruppo c'e' almeno una delle causali "con", altrimenti il tipo della regola.
        public List<RegolaSeSola> tipoSeSola = new ArrayList<>();

        //--- Tipo di una causale quando la moneta della riga non e' FIAT -----------------------------
        //Alcune causali hanno due nature a seconda della moneta: la carta Bybit scrive 'Purchase' sia
        //per la spesa in euro (un prelievo fiat) sia per la cripto ceduta quando la spesa e' coperta da
        //USDC, seguita da 'Coin Purchase' (gli euro ricevuti) e dal 'Purchase' in euro. Con una voce
        //qui la riga con una moneta non FIAT (ListeSimboli.Fiat) prende questo tipo invece di quello
        //della mappaCausali; le righe in moneta FIAT restano come sono.
        public Map<String, String> tipoSeCrypto = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        //--- Chiavi che questa versione non legge ----------------------------------------------------
        //Percorsi puntati ("coppia.importoQuote") delle chiavi della config che non compaiono in CHIAVI_NOTE:
        //un errore di battitura in una config dell'utente, o una funzione aggiunta al formato da una versione
        //piu' recente di questa, che senza avviso verrebbe ignorata in silenzio. Riempita da carica(),
        //portata nel resoconto da importaRighe (Principale_ResocontoImport).
        public List<String> chiaviSconosciute = new ArrayList<>();

        //--- Valori che dovrebbero essere tipi interni e non lo sono (vedi TipiSconosciuti) ------------
        //Riempita da carica(), portata nel resoconto da importaRighe (Principale_ResocontoImport).
        public List<String> tipiSconosciuti = new ArrayList<>();

        /**
         * Le chiavi che {@link #carica} sa leggere, per ogni oggetto a chiavi fisse della config: {@code ""} e' la
         * radice, {@code "x[]"} ogni elemento dell'array {@code x}. Gli oggetti a chiavi libere (mappaCausali,
         * causaliAPI, rinominaMonete...) non ci sono, e il controllo non ci entra. Le chiavi che cominciano con
         * {@code _} sono commenti e valgono ovunque. Una chiave nuova letta da {@link #carica} va aggiunta qui:
         * {@code ChiaviConfigImportTest} lo verifica su tutte le config distribuite. Va aggiunta anche allo schema
         * pubblicato {@code docs/schema/configurazione-import.schema.json}, con la sua descrizione: lo verifica
         * {@code SchemaConfigImportTest}. {@code $schema} e' l'indirizzo di quello schema, che gli editor leggono.
         */
        static final Map<String, Set<String>> CHIAVI_NOTE = Map.ofEntries(
                Map.entry("", Set.of(
                        "$schema", "versione", "noteRevisione", "versioneMinimaApp", "centralizzato", "testing",
                        "nomeExchange", "nomeWallet", "fornitore", "estrazione", "descrizione", "fontePrezzoPreferita",
                        "separatore", "encoding", "righeIntestazione", "rigaIntestazione", "autoDetectColonne",
                        "mappaAutoDetect", "formatoData", "oraSeSoloData", "fuso", "fusoDaIntestazione", "fusoPerPeriodo",
                        "colonne", "colonneCalcolate", "colonneControvalore", "contropartitaDaNota", "regoleRiga",
                        "coppia", "campiExtra",
                        "mappaCausali", "separatoreCausale", "causaliUppercase", "causaliChiuse", "causaliEntrata",
                        "causaliUscita", "causaliScambiaGambe", "causaliDifferite", "causaliAPI", "causaliAnnullamento",
                        "causaliAllertaDerivati", "causaliDerivati", "causaliConsolidaPerGiorno", "causalePerNota",
                        "tipoSeSola", "tipoSeCrypto", "movimentoChiuso", "versoForzato", "separatoreValoreMoneta",
                        "consolidaRigheStessaData", "tolleranzaSecondiConsolidamento", "minutiScambioDifferito",
                        "raggruppamentoPerCausale", "girocontoFiat", "walletPerCausale", "walletSpecularePerCausale", "sottoWalletPool",
                        "ricostruisciLordoSeFeeSuMonetaUscita", "ricostruisciLordoSeFeeSuMonetaEntrata",
                        "gambaDoppiaConSegnoSuUscita", "rinominaMonete", "rimuoviCaseSensitive", "rimuoviDaNomeMoneta",
                        "contrattiDerivati")),
                Map.entry("contrattiDerivati", DerivatiDaCsv.Config.CHIAVI),
                Map.entry("colonne", Set.of(
                        "data", "moneta", "quantita", "monetaUscita", "quantitaUscita", "segno", "causale", "causale2",
                        "causale3", "valoreEuro", "prezzo", "monetaFee", "quantitaFee", "idTransazione", "idGruppo",
                        "wallet", "note")),
                Map.entry("colonneControvalore", Set.of(
                        "totale", "commissione", "valuta", "causali", "causaliConMovimentoCommissione", "noteAcquistoDaSaldo")),
                Map.entry("contropartitaDaNota", Set.of("causali", "commissioneEuro")),
                Map.entry("coppia", Set.of("colonna", "separatore", "base", "quote", "importoQuote")),
                Map.entry("coppia.importoQuote", Set.of("colonna", "quantita", "prezzo")),
                Map.entry("girocontoFiat", Set.of("controparte", "causali", "causaliControparte", "secondiTolleranza")),
                Map.entry("fusoPerPeriodo[]", Set.of("da", "a", "fuso")),
                Map.entry("colonneCalcolate[]", Set.of("operazione", "colonna", "a", "b")),
                Map.entry("regoleRiga[]", Set.of("colonna", "uguale", "contiene", "vuota", "scarta", "imposta")),
                Map.entry("regoleRiga[].imposta", Set.of("colonna", "valore")),
                Map.entry("causalePerNota[]", Set.of("causale", "notaContiene", "tipo")),
                Map.entry("tipoSeSola[]", Set.of("causale", "con", "tipo")));

        /**
         * I tipi interni che una configurazione puo' scrivere come valore di {@code mappaCausali} e delle chiavi simili:
         * le chiavi di {@link MovimentiCrypto#TipologieMovimento}, quelli che lasciano decidere al programma dalle monete
         * ({@code TRASFERIMENTO-CRYPTO}, {@code SCAMBIO CRYPTO-CRYPTO}...) e quelli trattati a parte qui
         * ({@code IGNORA}, {@code NON CONSIDERARE}, {@code SCAMBIO DIFFERITO}). Il programma accetta qualunque testo e
         * tratta quelli fuori elenco come movimenti generici: {@link #TipiSconosciuti} li segnala nel resoconto. Lo
         * schema pubblicato ha lo stesso elenco ({@code SchemaConfigImportTest}).
         */
        static final Set<String> TIPI_INTERNI = Set.of(
                "TRASFERIMENTO-CRYPTO", "SCAMBIO CRYPTO-CRYPTO", "DUST-CONVERSION", "ACQUISTO CRYPTO", "VENDITA CRYPTO",
                "DEPOSITO FIAT", "PRELIEVO FIAT", "SPESA",
                "TRASFERIMENTO-CRYPTO-INTERNO", "TRASFERIMENTO INTERNO", "TRANSAZIONE TECNICA INTERNA",
                "REWARD", "ALTRE-REWARD", "EARN", "STAKING REWARDS", "STAKING REWARD", "CASHBACK", "AIRDROP",
                "COMMISSIONI", "COMMISSIONE", "CASHOUT O SIMILARE", "RETTIFICA GIACENZA", "DEPOSITO A COSTO 0",
                "SCAMBIO DIFFERITO", "IGNORA", "NON CONSIDERARE");

        /** I tipi che il codice confronta senza distinzione di maiuscole: scritti in minuscolo funzionano lo stesso */
        private static final Set<String> TIPI_SENZA_MAIUSCOLE = Set.of("IGNORA", "NON CONSIDERARE", "SCAMBIO DIFFERITO");

        /** @return vero se {@code tipo} e' un tipo interno che il programma tratta come tale */
        static boolean TipoInternoNoto(String tipo) {
            if (tipo == null) return false;
            String t = tipo.trim();
            return TIPI_INTERNI.contains(t) || TIPI_SENZA_MAIUSCOLE.contains(t.toUpperCase());
        }

        /**
         * I valori della configurazione che dovrebbero essere tipi interni e non lo sono, nella forma
         * {@code "mappaCausali: Interest -> reward"}. Un tipo sconosciuto non da' errore: la riga diventa un movimento
         * generico, classificato solo dalle monete (una ricompensa scritta {@code reward} diventa un deposito). Un
         * valore di {@code causaliChiuse} fuori elenco e' quasi sempre una causale del CSV messa al posto del tipo.
         */
        static List<String> TipiSconosciuti(JSONObject root) {
            List<String> sconosciuti = new ArrayList<>();
            for (String chiave : List.of("mappaCausali", "tipoSeCrypto")) {
                JSONObject o = root.optJSONObject(chiave);
                if (o == null) continue;
                for (String k : new TreeSet<>(o.keySet())) {
                    if (k.startsWith("_")) continue;
                    String v = o.optString(k, null);
                    if (!TipoInternoNoto(v)) sconosciuti.add(chiave + ": " + k + " -> " + v);
                }
            }
            JSONObject cn = root.optJSONObject("contropartitaDaNota");
            JSONObject causaliCn = cn == null ? null : cn.optJSONObject("causali");
            if (causaliCn != null) {
                for (String k : new TreeSet<>(causaliCn.keySet())) {
                    String v = causaliCn.optString(k, null);
                    if (!k.startsWith("_") && !TipoInternoNoto(v)) sconosciuti.add("contropartitaDaNota.causali: " + k + " -> " + v);
                }
            }
            for (String chiave : List.of("causalePerNota", "tipoSeSola")) {
                JSONArray a = root.optJSONArray(chiave);
                if (a == null) continue;
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o != null && !TipoInternoNoto(o.optString("tipo", null))) {
                        sconosciuti.add(chiave + ": " + o.optString("tipo", ""));
                    }
                }
            }
            for (String chiave : List.of("causaliChiuse", "movimentoChiuso")) {
                JSONArray a = root.optJSONArray(chiave);
                if (a == null) continue;
                for (int i = 0; i < a.length(); i++) {
                    String v = a.optString(i, null);
                    if (!TipoInternoNoto(v)) sconosciuti.add(chiave + ": " + v);
                }
            }
            return sconosciuti;
        }

        /** @return i percorsi puntati delle chiavi di {@code root} che non sono in {@link #CHIAVI_NOTE}, in ordine di lettura */
        static List<String> ChiaviSconosciute(JSONObject root) {
            List<String> sconosciute = new ArrayList<>();
            ControllaChiavi(root, "", sconosciute);
            return sconosciute;
        }

        private static void ControllaChiavi(JSONObject oggetto, String percorso, List<String> sconosciute) {
            Set<String> note = CHIAVI_NOTE.get(percorso);
            for (String chiave : new TreeSet<>(oggetto.keySet())) {
                if (chiave.startsWith("_")) continue;
                String figlio = percorso.isEmpty() ? chiave : percorso + "." + chiave;
                if (!note.contains(chiave)) {
                    sconosciute.add(figlio);
                    continue;
                }
                Object valore = oggetto.get(chiave);
                if (valore instanceof JSONObject o && CHIAVI_NOTE.containsKey(figlio)) {
                    ControllaChiavi(o, figlio, sconosciute);
                } else if (valore instanceof JSONArray a && CHIAVI_NOTE.containsKey(figlio + "[]")) {
                    for (int i = 0; i < a.length(); i++) {
                        if (a.get(i) instanceof JSONObject o) ControllaChiavi(o, figlio + "[]", sconosciute);
                    }
                }
            }
        }

        /** Regola "se nel gruppo non c'e' nessuna delle causali {@code con}, la causale {@code causale} ha tipo {@code tipo}". */
        public static final class RegolaSeSola {
            public final String causale;
            public final Set<String> con = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            public final String tipo;
            public RegolaSeSola(String causale, List<String> con, String tipo) {
                this.causale = causale.trim();
                for (String c : con) this.con.add(c.trim());
                this.tipo = tipo;
            }
        }

        /**
         * Come {@link #tipoMovimentoPerRiga(String[])}, ma tenendo conto del gruppo di righe in cui la
         * riga e' finita: una regola di {@code tipoSeSola} si applica solo se nessun'altra riga del
         * gruppo ha una delle causali partner. Senza regole coincide con {@code tipoMovimentoPerRiga}.
         */
        public String tipoMovimentoNelGruppo(String[] riga, List<String[]> gruppo) {
            if (!tipoSeSola.isEmpty()) {
                String causale = getCausaleCSV(riga).trim();
                for (RegolaSeSola r : tipoSeSola) {
                    if (!r.causale.equalsIgnoreCase(causale)) continue;
                    boolean haPartner = false;
                    for (String[] altra : gruppo) {
                        if (altra != riga && r.con.contains(getCausaleCSV(altra).trim())) {
                            haPartner = true;
                            break;
                        }
                    }
                    if (!haPartner) return r.tipo;
                }
            }
            return tipoMovimentoPerRiga(riga);
        }

        /** Regola "se la nota contiene X (e la causale CSV è Y) allora il tipo è Z". */
        public static final class RegolaCausaleNota {
            public final String causale;      // null = qualsiasi causale
            public final String notaContiene; // già in minuscolo, confronto case-insensitive
            public final String tipo;
            public RegolaCausaleNota(String causale, String notaContiene, String tipo) {
                this.causale = (causale == null || causale.isBlank()) ? null : causale.trim();
                this.notaContiene = notaContiene == null ? "" : notaContiene.toLowerCase();
                this.tipo = tipo;
            }
        }

        /**
         * Tipo interno del movimento per la riga: se una regola di {@code causalePerNota} corrisponde
         * (causale CSV giusta e colonna note contenente la sottostringa) restituisce il tipo della
         * regola, poi la voce di {@code tipoSeCrypto} se la moneta della riga non e' FIAT, altrimenti
         * la normale {@link #convertiCausale(String)} della causale CSV.
         */
        public String tipoMovimentoPerRiga(String[] riga) {
            String causaleCSV = getCausaleCSV(riga);
            String tipoContropartita = causaleCSV == null ? null : contropartitaDaNota.get(causaleCSV.trim());
            if (tipoContropartita != null) return tipoContropartita;
            if (!causalePerNota.isEmpty() && colonnaNote >= 0) {
                String nota = safe(riga, colonnaNote).toLowerCase();
                if (!nota.isEmpty()) {
                    for (RegolaCausaleNota r : causalePerNota) {
                        if (!r.notaContiene.isEmpty() && nota.contains(r.notaContiene)
                                && (r.causale == null || r.causale.equalsIgnoreCase(causaleCSV.trim()))) {
                            return r.tipo;
                        }
                    }
                }
            }
            if (!tipoSeCrypto.isEmpty() && causaleCSV != null) {
                String tipo = tipoSeCrypto.get(causaleCSV.trim());
                if (tipo != null) {
                    String moneta = normalizzaMoneta(safe(riga, colonnaMoneta));
                    if (!moneta.isEmpty() && !ListeSimboli.Fiat().contains(moneta)) return tipo;
                }
            }
            return convertiCausale(causaleCSV);
        }

        /** @return la colonna da usare per decidere se due righe appartengono allo stesso movimento */
        public int colonnaRaggruppamento() {
            return colonnaIDGruppo >= 0 ? colonnaIDGruppo : colonnaIDTransazione;
        }

        /** @return la colonna di raggruppamento per la causale CSV data, o quella di default se non ha override */
        public int colonnaRaggruppamento(String causaleCSV) {
            Integer c = causaleCSV == null ? null : raggruppamentoPerCausale.get(causaleCSV.trim());
            return c != null ? c : colonnaRaggruppamento();
        }
        public int colonnaMonetaUscita  = -1;
        public int colonnaQuantitaUscita = -1;
        
        //Questi 2 parametri servono per dire al programma come trattare le fee nei file che hanno tutto in una riga ovvero   
        // true  = ricostruisce il lordo + genera rigo commissione separato
        // false = genera solo il rigo commissione, non tocca la quantità principale
        public boolean ricostruisciLordoSeFeeSuMonetaUscita  = false;  // default: non ricostruisce il lordo su mOUT
        public boolean ricostruisciLordoSeFeeSuMonetaEntrata = false;  // default: non ricostruisce il lordo su mIN

        // Export in cui OGNI riga ha due colonne moneta (moneta/quantita + monetaUscita/quantitaUscita)
        // ma sono le due gambe di uno scambio SOLO quando le monete differiscono; quando coincidono la
        // riga e' un movimento a gamba singola e il verso sta nel segno della colonna di uscita.
        // Tipico dell'export Nexo (Input Currency/Amount + Output Currency/Amount): 'Exchange' ha monete
        // diverse, 'Interest'/'Top up'/'Withdrawal'/term deposit ripetono la stessa moneta.
        public boolean gambaDoppiaConSegnoSuUscita = false;

        // Causali (valore CSV) le cui righe vengono sommate per (giorno, moneta) in un unico movimento
        // PRIMA del raggruppamento. Serve per gli export che accreditano micro-interessi molte volte al
        // giorno (Bitget: 28k righe 'Interest'): senza, l'archivio si gonfia di decine di migliaia di
        // movimenti EARN minuscoli. La riga sintetica eredita data (primo accredito del giorno) e le
        // altre colonne dalla prima riga del gruppo, con la sola quantita' sostituita dalla somma.
        public Set<String> causaliConsolidaPerGiorno = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        public boolean consolidaRigheStessaData = false;
        public long tolleranzaSecondiConsolidamento = 2;

        // Tolleranza, in minuti, tra un prelievo e un deposito perché la causale SCAMBIO DIFFERITO
        // (autoinvest/asset recovery/token swap differiti, vedi causaliChiuse) li consideri le due gambe
        // dello stesso scambio e li abbini con Importazioni.ConsolidaMovimentiDifferiti. Storicamente 15
        // minuti, fissi, per Binance (Ex_Binance_Consolida): parametrico qui perché un altro exchange puo'
        // avere tempi di regolamento diversi.
        public long minutiScambioDifferito = 15;

        // Giroconti FIAT verso/da un altro wallet dello stesso utente, abbinati a fine import come
        // trasferimento tra wallet (vedi GirocontiFiat). null = nessun abbinamento.
        public GirocontiFiat.Regola girocontoFiat = null;

        // Sotto-wallet che sono pool interne dell'exchange senza token di ricevuta (il Liquid Swap di Binance): a fine import
        // lo scambio fatto dalla pool fra versamento e ritiro diventa un movimento (vedi PoolInterne). Vuoto = nessuna pool.
        public List<String> sottoWalletPool = new ArrayList<>();

        public Map<String, String> mappaCausali = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        /**
         * Codice del tipo restituito da un'API dell'exchange -> causale del CSV dello stesso exchange
         * ({@code causaliAPI}). Lo legge solo chi costruisce le righe da un'API ({@link Bitget_API}), prima
         * che entrino nella pipeline: cosi' API e CSV passano dalla stessa {@code mappaCausali} e dallo
         * stesso consolidamento. Un codice assente resta com'e', e se non e' una causale nota la riga
         * risulta sconosciuta come nel CSV.
         */
        public Map<String, String> causaliAPI = new java.util.LinkedHashMap<>();
        public Set<String> causaliUscita = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        public Set<String> causaliEntrata = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        // Forzatura di verso globale, applicata a OGNI riga indipendentemente dalla causale. Serve per
        // gli export a file separato per direzione (es. Gate.io 'mywithdrawals.csv'/'mydeposits.csv':
        // nessuna colonna causale, ogni riga del file e' per definizione un prelievo o un deposito).
        // A differenza di causaliUscita/causaliEntrata, che dipendono dal testo esatto della causale,
        // questa non richiede che quel testo sia costante o prevedibile riga per riga.
        public RegolaSegno versoForzato = RegolaSegno.NESSUNA;

        // Colonna/colonna: quando la cella di 'quantita' (o 'quantitaUscita', o 'quantitaFee') e'
        // nella stessa colonna configurata anche come 'moneta' (risp. 'monetaUscita'/'monetaFee'), il
        // valore grezzo e' "NUMERO<separatore>SIMBOLO" in un'unica cella (es. Gate.io Spot Trade
        // History: "400 AME", separatore " ") invece di due colonne separate. Vuoto (default) = comportamento
        // invariato, moneta e quantita' restano due colonne distinte come in tutte le altre config.
        public String separatoreValoreMoneta = "";

        // Coppia di trading in una sola cella ("KCS-ETH", KuCoin Spot), senza colonne moneta separate:
        // 'colonnaCoppia' e' la colonna della coppia, 'separatoreCoppia' cio' che divide base e quota.
        // La lettura del file accoda alla riga due colonne VIRTUALI, agli indici 'colonnaCoppiaBase' e
        // 'colonnaCoppiaQuote' (da scegliere oltre l'ultima colonna vera del CSV), che la config usa poi
        // come 'moneta'/'monetaUscita' normali. -1 (default) = nessuna espansione, config invariate.
        public int colonnaCoppia = -1;
        public String separatoreCoppia = "-";
        public int colonnaCoppiaBase = -1;
        public int colonnaCoppiaQuote = -1;
        // Facoltativo, dentro 'coppia': export che dichiarano la sola quantita' della base e il prezzo di
        // esecuzione, senza l'importo della quota (Nexo Pro: 'filledAmount' e 'executedPrice'). La lettura del
        // file accoda una terza colonna VIRTUALE, 'colonnaCoppiaImporto', col prodotto quantita' x prezzo;
        // la config la legge poi come 'quantitaUscita' (o 'quantita', dopo causaliScambiaGambe). Vuota se uno
        // dei due fattori manca o non e' un numero (ordine annullato). -1 (default) = nessuna colonna.
        public int colonnaCoppiaImporto = -1;
        public int colonnaCoppiaImportoQta = -1;
        public int colonnaCoppiaImportoPrezzo = -1;

        // Causali per cui, su una riga che porta GIA' entrambe le gambe (moneta/quantita' +
        // monetaUscita/quantitaUscita), il ruolo entrata/uscita delle due colonne va scambiato prima
        // di ogni altra elaborazione. Serve quando lo stesso export usa due colonne a ruolo fisso
        // (es. Gate.io: colonna 'Deal amount' e colonna 'Total') ma la direzione reale dipende dalla
        // causale della riga (Buy: Deal amount entra, Total esce; Sell: il contrario). Lo scambio
        // avviene sulle celle grezze, quindi se moneta/quantita' condividono la stessa colonna
        // (vedi separatoreValoreMoneta) simbolo e importo si scambiano insieme in un solo passaggio.
        public Set<String> causaliScambiaGambe = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        /**
         * NUOVO – causali che, anche in gruppo multi-riga, vanno trattate come
         * movimento singolo (non accumulate nel TransazioneDefi). Es:
         * commissioni, earn, reward, trasferimenti interni.
         */
        public Set<String> causaliChiuse = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        public Map<String, String> rinominaMonete = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        public List<RimuoviRegola> rimuoviDaNomeMoneta = new ArrayList<>();
        public boolean rimuoviCaseSensitive = false; // default: case insensitive
        public Map<String, Integer> campiExtra = new TreeMap<>();
        public Map<String, String> walletPerCausale = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        /**
         * Causale CSV di un annullamento → causale CSV del movimento che annulla (Bybit Funding:
         * {@code "Withdrawal Canceled": "Withdrawal"}). La coppia trovata nel file non entra, vedi
         * {@link ImportazioneGenerica#scartaAnnullamenti}. L'annullamento va mappato anche in
         * {@code mappaCausali}: vale quando la coppia non si trova.
         */
        public Map<String, String> causaliAnnullamento = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        /**
         * Causale CSV → sotto-wallet ({@code [4]}) su cui emettere la <b>gamba speculare</b> del
         * movimento, cioè lo stesso importo a segno invertito.
         *
         * <p>Pensato per le operazioni che spostano una moneta in un comparto dell'exchange e la
         * restituiscono più tardi, con un rendimento e a volte in un'altra moneta. Le due gambe
         * rendono il movimento visibile e il saldo esatto su entrambi i lati; lo scarto fra quanto è
         * uscito e quanto è rientrato resta come <b>giacenza negativa</b> sul sotto-wallet di
         * destinazione, che l'utente compensa a mano con una reward.
         *
         * <p><b>Non è la scelta usata oggi per i Dual Investment di Binance</b> (che restano
         * {@code TRASFERIMENTO-CRYPTO}, campo18 vuoto, abbinati via {@link Binance_DualInvestment} o a
         * mano): il meccanismo resta qui, generico e disponibile, per un futuro caso analogo su un
         * altro exchange.
         *
         * <p><b>Perché il sotto-wallet e non l'exchange.</b> {@code [3]} resta quello di
         * {@code nomeExchange}: è la chiave del gruppo wallet fiscale e della deduplica del re-import,
         * e cambiarlo sposterebbe i movimenti di gruppo. {@code Funzioni.ControllaSaldiNegativi}
         * costruisce però la sua chiave come {@code [3];[4];token}, quindi il sotto-wallet basta a
         * far comparire la giacenza negativa nella scheda <i>Verifica Saldi Negativi</i>.
         *
         * <p><b>È senza stato e per riga</b>: nessun accoppiamento, nessuna lettura di ciò che è già in
         * archivio, quindi l'esito non dipende dall'ordine in cui i CSV vengono caricati.
         *
         * <p>La causale va mappata su una tipologia che non muova il LIFO — in pratica
         * {@code TRASFERIMENTO-CRYPTO-INTERNO} — e quella tipologia va messa in {@code causaliChiuse},
         * altrimenti un gruppo multi-riga finisce in {@code TransazioneDefi} e {@code RitornaScambi}
         * ne butta via la causale (vedi {@link #consolidaGruppo}).
         */
        public Map<String, String> walletSpecularePerCausale = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        public Map<String, Integer> mappaNomiColonne = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        public Set<String> causaliDifferite = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        /**
         * Causali CSV (testo grezzo, non quello mappato) per cui il programma non gestisce
         * correttamente il trattamento fiscale — tipicamente prodotti derivati/a termine (es. i Dual
         * Investment di Binance, i perpetui di Bybit) importati e trattati come cripto-attività.
         * Ogni riga che le incontra fa comparire, a fine importazione, un avviso in
         * {@link GUI_ResocontoImport} (vedi {@link Importazioni#SegnalaCausaleDerivato}):
         * indipendente dall'esito dell'abbinamento delle singole righe, serve solo a segnalare il
         * limite del programma su quel tipo di operazione. Contiene anche tutte le chiavi di
         * {@link #causaliDerivati}, aggiunte al caricamento.
         */
        public Set<String> causaliAllertaDerivati = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        /**
         * Causale CSV (testo grezzo) → tipo di derivato da scrivere nel campo {@link Derivati#CAMPO} dei
         * movimenti che nascono da quella riga (le costanti di {@link Derivati}). Una causale qui dentro
         * alza anche l'avviso di fine import. Le versioni del programma che non conoscono questa chiave
         * la ignorano: per questo le configurazioni ripetono le stesse causali anche in
         * {@code causaliAllertaDerivati}, che quelle versioni leggono.
         */
        public Map<String, String> causaliDerivati = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        /**
         * Colonne delle esecuzioni dei contratti derivati: con questa chiave ogni esecuzione diventa il token del contratto
         * ({@link DerivatiDaCsv}), {@code null} senza.
         */
        public DerivatiDaCsv.Config contrattiDerivati = null;

        /** @return il tipo di derivato della causale, stringa vuota se la causale non è un derivato */
        public String tipoDerivato(String causaleCSV) {
            if (causaleCSV == null) return "";
            String t = causaliDerivati.get(causaleCSV.trim());
            return t == null ? "" : t.trim();
        }

        // Causale composita (max 3 colonne concatenate con separatoreCausale)
        public int colonnaCausale2 = -1;
        public int colonnaCausale3 = -1;
        public String separatoreCausale = ".";
        public boolean causaliUppercase = false;

        public boolean centralizzato = false;

        // Mappa nome-header → nome-campo per auto-detect colonne da intestazione
        public Map<String, String> mappaAutoDetect = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        // -----------------------------------------------------------------
        // Caricamento da JSON
        // -----------------------------------------------------------------
        /**
         * Carica una configurazione di importazione da file JSON.
         *
         * <p>
         * Il metodo legge il file di configurazione, applica i valori trovati e
         * lascia invariati i default per tutti i campi non specificati.</p>
         *
         * <p>
         * Supporta anche alcune chiavi legacy o alternative, come ad esempio
         * {@code movimentoChiuso} come alias di {@code causaliChiuse}.</p>
         *
         * @param percorso percorso del file JSON di configurazione
         * @return istanza popolata di {@code ConfigurazioneImport}
         * @throws Exception in caso di errori di lettura o parsing del JSON
         */
        public static ConfigurazioneImport carica(String percorso) throws Exception {
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new FileReader(percorso))) {
                String riga;
                while ((riga = br.readLine()) != null) {
                    sb.append(riga);
                }
            }
            JSONObject root = new JSONObject(sb.toString());
            ConfigurazioneImport cfg = new ConfigurazioneImport();

            if (root.has("nomeExchange")) {
                cfg.nomeExchange = root.getString("nomeExchange");
            }
            if (root.has("fontePrezzoPreferita")) {
                cfg.fontePrezzoPreferita = root.getString("fontePrezzoPreferita");
            }
            if (root.has("fornitore")) {
                cfg.fornitore = root.getString("fornitore");
            }
            if (root.has("estrazione")) {
                cfg.estrazione = root.getString("estrazione");
            }
            if (root.has("descrizione")) {
                cfg.descrizione = root.getString("descrizione");
            }
            if (root.has("versioneMinimaApp")) {
                cfg.versioneMinimaApp = root.getString("versioneMinimaApp");
            }
            if (root.has("nomeWallet")) {
                cfg.nomeWallet = root.getString("nomeWallet");
            }
            if (root.has("testing")) {
                cfg.testing = root.optBoolean("testing", false);
            }
            if (root.has("separatore")) {
                cfg.separatore = root.getString("separatore");
            }
            if (root.has("encoding")) {
                cfg.encoding = root.getString("encoding");
            }
            if (root.has("righeIntestazione")) {
                cfg.righeIntestazione = root.getInt("righeIntestazione");
            }
            if (root.has("rigaIntestazione")) {
                cfg.rigaIntestazione = root.getInt("rigaIntestazione");
            }
            if (root.has("autoDetectColonne")) {
                cfg.autoDetectColonne = root.getBoolean("autoDetectColonne");
            }
            if (root.has("formatoData")) {
                cfg.formatoData = root.getString("formatoData");
            }
            if (root.has("oraSeSoloData")) {
                cfg.oraSeSoloData = root.getString("oraSeSoloData");
            }
            if (root.has("fuso")) {
                cfg.fuso = root.getString("fuso");
            }
            if (root.has("fusoDaIntestazione")) {
                cfg.fusoDaIntestazione = root.getString("fusoDaIntestazione");
            }
            if (root.has("fusoPerPeriodo")) {
                JSONArray arr = root.getJSONArray("fusoPerPeriodo");
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    java.time.LocalDate da = java.time.LocalDate.parse(o.getString("da").trim());
                    java.time.LocalDate a = java.time.LocalDate.parse(o.getString("a").trim());
                    String f = o.getString("fuso").trim();
                    if (a.isBefore(da) || ConfigurazioneImport.Zona(f) == null) {
                        throw new IllegalArgumentException("'fusoPerPeriodo' richiede da <= a e un fuso valido: " + o);
                    }
                    for (ConfigurazioneImport.FusoPeriodo p : cfg.fusoPerPeriodo) {
                        if (!a.isBefore(p.da()) && !da.isAfter(p.a())) {
                            throw new IllegalArgumentException("'fusoPerPeriodo': periodi sovrapposti " + p.da() + "/" + p.a() + " e " + da + "/" + a);
                        }
                    }
                    cfg.fusoPerPeriodo.add(new ConfigurazioneImport.FusoPeriodo(da, a, f));
                }
            }
            if (root.has("colonneCalcolate")) {
                JSONArray arr = root.getJSONArray("colonneCalcolate");
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    String op = o.getString("operazione").trim().toLowerCase();
                    int col = o.getInt("colonna"), a = o.getInt("a"), b = o.getInt("b");
                    if (col < 0 || a < 0 || b < 0 || !Set.of("prodotto", "quoziente", "somma", "differenza").contains(op)) {
                        throw new IllegalArgumentException("'colonneCalcolate' richiede colonna/a/b >= 0 e un'operazione fra prodotto, quoziente, somma, differenza: " + o);
                    }
                    cfg.colonneCalcolate.add(new ConfigurazioneImport.ColonnaCalcolata(col, op, a, b));
                }
            }
            if (root.has("regoleRiga")) {
                JSONArray arr = root.getJSONArray("regoleRiga");
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    int col = o.getInt("colonna");
                    String uguale = o.has("uguale") ? o.getString("uguale").trim() : null;
                    String contiene = o.has("contiene") ? o.getString("contiene").trim() : null;
                    Boolean vuota = o.has("vuota") ? o.getBoolean("vuota") : null;
                    int condizioni = (uguale != null ? 1 : 0) + (contiene != null ? 1 : 0) + (vuota != null ? 1 : 0);
                    boolean scarta = o.optBoolean("scarta", false);
                    JSONObject imp = o.optJSONObject("imposta");
                    if (col < 0 || condizioni != 1 || (contiene != null && contiene.isEmpty()) || scarta == (imp != null)) {
                        throw new IllegalArgumentException("'regoleRiga' richiede una colonna, una sola condizione (uguale, contiene, vuota) e una sola azione (imposta o scarta): " + o);
                    }
                    int colImp = imp != null ? imp.getInt("colonna") : -1;
                    if (imp != null && colImp < 0) {
                        throw new IllegalArgumentException("'regoleRiga': 'imposta' richiede una colonna >= 0: " + o);
                    }
                    cfg.regoleRiga.add(new ConfigurazioneImport.RegolaRiga(col, uguale, contiene, vuota, colImp,
                            imp != null ? imp.getString("valore") : null, scarta));
                }
            }
            if (root.has("consolidaRigheStessaData")) {
                cfg.consolidaRigheStessaData = root.getBoolean("consolidaRigheStessaData");
            }
            if (root.has("tolleranzaSecondiConsolidamento")) {
                cfg.tolleranzaSecondiConsolidamento = root.getLong("tolleranzaSecondiConsolidamento");
            }
            if (root.has("minutiScambioDifferito")) {
                cfg.minutiScambioDifferito = root.getLong("minutiScambioDifferito");
            }
            if (root.has("girocontoFiat")) {
                cfg.girocontoFiat = GirocontiFiat.Regola.daJson(root.getJSONObject("girocontoFiat"));
            }
            if (root.has("sottoWalletPool")) {
                JSONArray arr = root.getJSONArray("sottoWalletPool");
                for (int i = 0; i < arr.length(); i++) {
                    String sw = arr.getString(i).trim();
                    if (!sw.isEmpty()) cfg.sottoWalletPool.add(sw);
                }
            }
            if (root.has("causaliDifferite")) {
                JSONArray arr = root.getJSONArray("causaliDifferite");
                for (int i = 0; i < arr.length(); i++) {
                    cfg.causaliDifferite.add(arr.getString(i));
                }
            }
            if (root.has("causaliAPI")) {
                JSONObject o = root.getJSONObject("causaliAPI");
                for (String k : o.keySet()) {
                    cfg.causaliAPI.put(k, o.getString(k));
                }
            }
            if (root.has("causaliAllertaDerivati")) {
                JSONArray arr = root.getJSONArray("causaliAllertaDerivati");
                for (int i = 0; i < arr.length(); i++) {
                    cfg.causaliAllertaDerivati.add(arr.getString(i));
                }
            }
            if (root.has("causaliDerivati")) {
                JSONObject cd = root.getJSONObject("causaliDerivati");
                for (String k : cd.keySet()) {
                    cfg.causaliDerivati.put(k, cd.getString(k));
                    cfg.causaliAllertaDerivati.add(k);
                }
            }
            if (root.has("contrattiDerivati")) {
                cfg.contrattiDerivati = DerivatiDaCsv.Config.Leggi(root.getJSONObject("contrattiDerivati"));
            }

            if (root.has("ricostruisciLordoSeFeeSuMonetaUscita")) {
                cfg.ricostruisciLordoSeFeeSuMonetaUscita = root.getBoolean("ricostruisciLordoSeFeeSuMonetaUscita");
            }
            if (root.has("ricostruisciLordoSeFeeSuMonetaEntrata"))
                cfg.ricostruisciLordoSeFeeSuMonetaEntrata = root.getBoolean("ricostruisciLordoSeFeeSuMonetaEntrata");
            if (root.has("gambaDoppiaConSegnoSuUscita"))
                cfg.gambaDoppiaConSegnoSuUscita = root.getBoolean("gambaDoppiaConSegnoSuUscita");
            if (root.has("causaliConsolidaPerGiorno")) {
                JSONArray arr = root.getJSONArray("causaliConsolidaPerGiorno");
                for (int i = 0; i < arr.length(); i++) cfg.causaliConsolidaPerGiorno.add(arr.getString(i));
            }

            if (root.has("colonne")) {
                JSONObject col = root.getJSONObject("colonne");
                if (col.has("data")) {
                    cfg.colonnaData = col.getInt("data");
                }
                if (col.has("moneta")) {
                    cfg.colonnaMoneta = col.getInt("moneta");
                }
                if (col.has("quantita")) {
                    cfg.colonnaQuantita = col.getInt("quantita");
                }
                if (col.has("monetaUscita"))   cfg.colonnaMonetaUscita   = col.getInt("monetaUscita");
                if (col.has("quantitaUscita")) cfg.colonnaQuantitaUscita = col.getInt("quantitaUscita");
                if (col.has("segno")) {
                    cfg.colonnaSegno = col.getInt("segno");
                }
                if (col.has("causale")) {
                    cfg.colonnaCausale = col.getInt("causale");
                }
                if (col.has("valoreEuro")) {
                    cfg.colonnaValoreEuro = col.getInt("valoreEuro");
                }
                if (col.has("prezzo")) {
                    cfg.colonnaPrezzo = col.getInt("prezzo");
                }
                if (col.has("monetaFee")) {
                    cfg.colonnaMonetaFee = col.getInt("monetaFee");
                }
                if (col.has("quantitaFee")) {
                    cfg.colonnaQuantitaFee = col.getInt("quantitaFee");
                }
                if (col.has("idTransazione")) {
                    cfg.colonnaIDTransazione = col.getInt("idTransazione");
                }
                if (col.has("idGruppo")) {
                    cfg.colonnaIDGruppo = col.getInt("idGruppo");
                }
                if (col.has("wallet")) {
                    cfg.colonnaWallet = col.getInt("wallet");
                }
                if (col.has("causale2")) cfg.colonnaCausale2 = col.getInt("causale2");
                if (col.has("causale3")) cfg.colonnaCausale3 = col.getInt("causale3");
                if (col.has("note")) cfg.colonnaNote = col.getInt("note");
            }

            if (root.has("raggruppamentoPerCausale")) {
                JSONObject rp = root.getJSONObject("raggruppamentoPerCausale");
                for (String k : rp.keySet()) cfg.raggruppamentoPerCausale.put(k, rp.getInt(k));
            }

            if (root.has("causalePerNota")) {
                JSONArray arr = root.getJSONArray("causalePerNota");
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    cfg.causalePerNota.add(new ConfigurazioneImport.RegolaCausaleNota(
                            o.has("causale") ? o.getString("causale") : null,
                            o.optString("notaContiene", ""),
                            o.getString("tipo")));
                }
            }

            if (root.has("tipoSeSola")) {
                JSONArray arr = root.getJSONArray("tipoSeSola");
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    List<String> con = new ArrayList<>();
                    JSONArray ac = o.getJSONArray("con");
                    for (int j = 0; j < ac.length(); j++) con.add(ac.getString(j));
                    cfg.tipoSeSola.add(new ConfigurazioneImport.RegolaSeSola(
                            o.getString("causale"), con, o.getString("tipo")));
                }
            }

            if (root.has("tipoSeCrypto")) {
                JSONObject tc = root.getJSONObject("tipoSeCrypto");
                for (String k : tc.keySet()) cfg.tipoSeCrypto.put(k.trim(), tc.getString(k));
            }

            if (root.has("colonneControvalore")) {
                JSONObject cv = root.getJSONObject("colonneControvalore");
                if (cv.has("totale"))      cfg.colControvaloreTotale      = cv.getInt("totale");
                if (cv.has("commissione")) cfg.colControvaloreCommissione = cv.getInt("commissione");
                if (cv.has("valuta"))      cfg.colControvaloreValuta      = cv.getInt("valuta");
                if (cv.has("causali")) {
                    JSONArray a = cv.getJSONArray("causali");
                    for (int i = 0; i < a.length(); i++) cfg.causaliControvaloreNetto.add(a.getString(i));
                }
                if (cv.has("causaliConMovimentoCommissione")) {
                    JSONArray a = cv.getJSONArray("causaliConMovimentoCommissione");
                    for (int i = 0; i < a.length(); i++) cfg.causaliControvaloreConCommissione.add(a.getString(i));
                }
                if (cv.has("noteAcquistoDaSaldo")) {
                    JSONArray a = cv.getJSONArray("noteAcquistoDaSaldo");
                    for (int i = 0; i < a.length(); i++) cfg.noteAcquistoDaSaldo.add(a.getString(i));
                }
            }

            if (root.has("contropartitaDaNota")) {
                JSONObject cn = root.getJSONObject("contropartitaDaNota");
                if (cn.has("causali")) {
                    JSONObject c = cn.getJSONObject("causali");
                    for (String k : c.keySet()) cfg.contropartitaDaNota.put(k.trim(), c.getString(k));
                }
                if (cn.has("commissioneEuro")) cfg.colonnaCommissioneEuroContropartita = cn.getInt("commissioneEuro");
            }

            if (root.has("mappaCausali")) {
                JSONObject mc = root.getJSONObject("mappaCausali");
                for (String k : mc.keySet()) {
                    cfg.mappaCausali.put(k, mc.getString(k));
                }
            }
            if (root.has("causaliUscita")) {
                JSONArray arr = root.getJSONArray("causaliUscita");
                for (int i = 0; i < arr.length(); i++) {
                    cfg.causaliUscita.add(arr.getString(i));
                }
            }
            if (root.has("causaliEntrata")) {
                JSONArray arr = root.getJSONArray("causaliEntrata");
                for (int i = 0; i < arr.length(); i++) {
                    cfg.causaliEntrata.add(arr.getString(i));
                }
            }
            if (root.has("versoForzato")) {
                String v = root.getString("versoForzato");
                if ("USCITA".equalsIgnoreCase(v)) {
                    cfg.versoForzato = ConfigurazioneImport.RegolaSegno.FORZATO_USCITA;
                } else if ("ENTRATA".equalsIgnoreCase(v)) {
                    cfg.versoForzato = ConfigurazioneImport.RegolaSegno.FORZATO_ENTRATA;
                }
            }
            if (root.has("separatoreValoreMoneta")) {
                cfg.separatoreValoreMoneta = root.getString("separatoreValoreMoneta");
            }
            if (root.has("coppia")) {
                JSONObject cp = root.getJSONObject("coppia");
                cfg.colonnaCoppia = cp.getInt("colonna");
                cfg.separatoreCoppia = cp.optString("separatore", "-");
                cfg.colonnaCoppiaBase = cp.getInt("base");
                cfg.colonnaCoppiaQuote = cp.getInt("quote");
                if (cfg.separatoreCoppia.isEmpty() || cfg.colonnaCoppiaBase < 0 || cfg.colonnaCoppiaQuote < 0) {
                    throw new IllegalArgumentException("'coppia' richiede separatore non vuoto e colonne base/quote >= 0");
                }
                if (cp.has("importoQuote")) {
                    JSONObject iq = cp.getJSONObject("importoQuote");
                    cfg.colonnaCoppiaImporto = iq.getInt("colonna");
                    cfg.colonnaCoppiaImportoQta = iq.getInt("quantita");
                    cfg.colonnaCoppiaImportoPrezzo = iq.getInt("prezzo");
                    if (cfg.colonnaCoppiaImporto < 0 || cfg.colonnaCoppiaImportoQta < 0 || cfg.colonnaCoppiaImportoPrezzo < 0) {
                        throw new IllegalArgumentException("'coppia.importoQuote' richiede colonna/quantita/prezzo >= 0");
                    }
                }
            }
            if (root.has("causaliScambiaGambe")) {
                JSONArray arr = root.getJSONArray("causaliScambiaGambe");
                for (int i = 0; i < arr.length(); i++) {
                    cfg.causaliScambiaGambe.add(arr.getString(i));
                }
            }

            // NUOVO: causaliChiuse (movimentiChiuso nel JSON per compatibilità)
            String keyChiuse = root.has("causaliChiuse") ? "causaliChiuse"
                    : root.has("movimentoChiuso") ? "movimentoChiuso" : null;
            if (keyChiuse != null) {
                JSONArray arr = root.getJSONArray(keyChiuse);
                for (int i = 0; i < arr.length(); i++) {
                    cfg.causaliChiuse.add(arr.getString(i));
                }
            }

            if (root.has("rinominaMonete")) {
                JSONObject rm = root.getJSONObject("rinominaMonete");
                for (String k : rm.keySet()) {
                    cfg.rinominaMonete.put(k, rm.getString(k));
                }
            }
            if (root.has("rimuoviCaseSensitive")) {
                cfg.rimuoviCaseSensitive = root.getBoolean("rimuoviCaseSensitive");
            }
            if (root.has("rimuoviDaNomeMoneta")) {
                JSONArray arr = root.getJSONArray("rimuoviDaNomeMoneta");
                for (int i = 0; i < arr.length(); i++) {
                    RimuoviRegola r = RimuoviRegola.parse(arr.getString(i));
                    if (r != null) {
                        cfg.rimuoviDaNomeMoneta.add(r);
                    }
                }
            }
            if (root.has("campiExtra")) {
                JSONObject ce = root.getJSONObject("campiExtra");
                for (String k : ce.keySet()) {
                    cfg.campiExtra.put(k, ce.getInt(k));
                }
            }
            if (root.has("walletPerCausale")) {
                JSONObject wc = root.getJSONObject("walletPerCausale");
                for (String k : wc.keySet()) {
                    cfg.walletPerCausale.put(k, wc.getString(k));
                }
            }
            if (root.has("causaliAnnullamento")) {
                JSONObject ca = root.getJSONObject("causaliAnnullamento");
                for (String k : ca.keySet()) {
                    cfg.causaliAnnullamento.put(k, ca.getString(k));
                }
            }
            if (root.has("walletSpecularePerCausale")) {
                JSONObject ws = root.getJSONObject("walletSpecularePerCausale");
                for (String k : ws.keySet()) {
                    cfg.walletSpecularePerCausale.put(k, ws.getString(k));
                }
            }
            if (root.has("separatoreCausale")) cfg.separatoreCausale = root.getString("separatoreCausale");
            if (root.has("causaliUppercase"))  cfg.causaliUppercase  = root.getBoolean("causaliUppercase");
            if (root.has("centralizzato"))     cfg.centralizzato     = root.getBoolean("centralizzato");
            if (root.has("mappaAutoDetect")) {
                JSONObject mad = root.getJSONObject("mappaAutoDetect");
                for (String k : mad.keySet()) cfg.mappaAutoDetect.put(k, mad.getString(k));
            }
            cfg.ControllaRegoleRiga();
            cfg.chiaviSconosciute = ChiaviSconosciute(root);
            if (!cfg.chiaviSconosciute.isEmpty()) {
                LoggerGC.logInfo("Configurazione di import \"" + percorso + "\": chiavi non riconosciute da questa versione ("
                        + VarStatiche.Versione + "): " + String.join(", ", cfg.chiaviSconosciute));
            }
            cfg.tipiSconosciuti = TipiSconosciuti(root);
            if (!cfg.tipiSconosciuti.isEmpty()) {
                LoggerGC.logInfo("Configurazione di import \"" + percorso + "\": tipi interni non riconosciuti: "
                        + String.join(", ", cfg.tipiSconosciuti));
            }

            return cfg;
        }
        
    /** Una regola che scrive la colonna della data sposterebbe l'istante del movimento: si rifiuta (anche dopo l'autodetect). */
    void ControllaRegoleRiga() {
        for (RegolaRiga r : regoleRiga) {
            if (!r.scarta() && r.colonnaImposta() == colonnaData) {
                throw new IllegalArgumentException("'regoleRiga': 'imposta' non puo' scrivere la colonna della data (" + colonnaData + ")");
            }
        }
    }

    /** Il fuso della riga: quello di {@link #fusoPerPeriodo} se la data ci cade, altrimenti {@link #fuso}. */
    private ZoneId risolviFuso(java.time.LocalDate giorno) {
        for (FusoPeriodo p : fusoPerPeriodo) {
            if (!giorno.isBefore(p.da()) && !giorno.isAfter(p.a())) {
                ZoneId z = Zona(p.fuso());
                if (z != null) return z;
            }
        }
        return risolviFuso();
    }

    /** Il fuso scritto in una configurazione ({@code UTC}, {@code UTC+2}, {@code Europe/Rome}), {@code null} se non valido. */
    static ZoneId Zona(String fuso) {
        String f = fuso == null ? "" : fuso.trim();
        if (f.isBlank()) return null;
        try {
            if (f.equalsIgnoreCase("UTC")) return ZoneOffset.UTC;
            String up = f.toUpperCase();
            if (up.startsWith("UTC+") || up.startsWith("UTC-") || up.startsWith("GMT+") || up.startsWith("GMT-")) {
                String offset = f.substring(3).trim();
                if (offset.matches("[+-]\\d")) {
                    offset = offset.charAt(0) + "0" + offset.charAt(1);
                }
                return ZoneOffset.of(offset);
            }
            return ZoneId.of(f);
        } catch (Exception ex) {
            return null;
        }
    }

    private ZoneId risolviFuso() {
    String f = fuso == null ? "" : fuso.trim();
    if (f.isBlank()) return ZoneId.systemDefault();

    try {
        if (f.equalsIgnoreCase("UTC")) return ZoneOffset.UTC;

        String up = f.toUpperCase();
        if (up.startsWith("UTC+") || up.startsWith("UTC-") || up.startsWith("GMT+") || up.startsWith("GMT-")) {
            String offset = f.substring(3).trim();
            // ZoneOffset.of richiede "+HH" (2 cifre), normalizzo "+1" → "+01"
            if (offset.matches("[+-]\\d")) {
                offset = offset.charAt(0) + "0" + offset.charAt(1);
            }
            return ZoneOffset.of(offset);
        }

        return ZoneId.of(f);
    } catch (Exception ex) {
        return ZoneId.systemDefault();
    }
}

/**
 * Vero per una data letta con {@link #oraSeSoloData}: il solo giorno, senza ora, in una configurazione che lo prevede.
 * Quelle righe sono giorni UTC, e il fuso del file non si applica.
 */
private boolean isSoloGiorno(String dataCSV) {
    if (oraSeSoloData == null || oraSeSoloData.isBlank() || dataCSV == null) return false;
    String s = dataCSV.trim();
    if (s.contains(" ") || s.contains("T") || s.contains(":")) return false;
    try {
        LocalDateTime.parse(s, DateTimeFormatter.ofPattern(formatoData));
        return false;
    } catch (Exception ex) {
        return true;
    }
}

private LocalDateTime parseDataRaw(String dataCSV) {
    if (dataCSV == null) return null;

    String s = dataCSV.trim();
    if (s.isBlank() || s.matches("-+")) return null;

    // Rimuove suffisso timezone tipo " +00:00" o " -05:30" se presente
    s = s.replaceAll("\\s[+-]\\d{2}:\\d{2}$", "");

    try {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern(formatoData);

        if (formatoData.contains("yy") && !formatoData.contains("yyy")) {
            java.time.temporal.TemporalAccessor ta = fmt.parse(s);

            int anno;
            if (ta.isSupported(ChronoField.YEAR)) {
                anno = ta.get(ChronoField.YEAR);
            } else {
                int yy = ta.get(ChronoField.YEAR_OF_ERA);
                anno = (yy < 100) ? (2000 + yy) : yy;
            }

            int mese = ta.get(ChronoField.MONTH_OF_YEAR);
            int giorno = ta.get(ChronoField.DAY_OF_MONTH);
            int ora = ta.isSupported(ChronoField.HOUR_OF_DAY) ? ta.get(ChronoField.HOUR_OF_DAY) : 0;
            int min = ta.isSupported(ChronoField.MINUTE_OF_HOUR) ? ta.get(ChronoField.MINUTE_OF_HOUR) : 0;
            int sec = ta.isSupported(ChronoField.SECOND_OF_MINUTE) ? ta.get(ChronoField.SECOND_OF_MINUTE) : 0;

            if (anno < 100) anno += 2000;

            return LocalDateTime.of(anno, mese, giorno, ora, min, sec);
        }

        return LocalDateTime.parse(s, fmt);
    } catch (Exception ex) {
        //Una riga con il solo giorno, in un file in cui le altre hanno anche l'ora (vedi oraSeSoloData)
        if (oraSeSoloData != null && !oraSeSoloData.isBlank() && !s.contains(" ")) {
            try {
                return LocalDateTime.parse(s + " " + oraSeSoloData.trim(), DateTimeFormatter.ofPattern(formatoData));
            } catch (Exception ex2) {
                return null;
            }
        }
        return null;
    }
}

/**
 * Converte una data grezza letta dal CSV (formato configurabile via {@code risolviFuso()}/{@code parseDataRaw})
 * in millisecondi epoch, applicando il fuso orario di origine configurato per questo import.
 * @param dataCSV data grezza da convertire, così come letta dal CSV
 * @return i millisecondi epoch corrispondenti, oppure {@code 0L} se la data non è parsabile
 */
public long convertiDataInMillis(String dataCSV) {
    try {
        LocalDateTime ldt = parseDataRaw(dataCSV);
        if (ldt == null) return 0L;

        ZoneId zonaOrigine = isSoloGiorno(dataCSV) ? ZoneOffset.UTC : risolviFuso(ldt.toLocalDate());
        ZonedDateTime zdt = ldt.atZone(zonaOrigine);

        return zdt.toInstant().toEpochMilli();
    } catch (Exception ex) {
        return 0L;
    }
}

/**
 * Converte una data grezza letta dal CSV dal fuso orario di origine configurato per questo import al fuso
 * orario di sistema, restituendola nel formato standard interno {@code yyyy-MM-dd HH:mm:ss}. Il fuso di sistema è
 * Europe/Rome, fissato all'avvio da {@code Giacenze_Crypto.main} (bug M23): prima era quello del PC, e su un PC con un
 * altro fuso le righe dei CSV non coincidevano con quelle delle API, che passano da {@link FunzioniDate}.
 * @param dataCSV data grezza da normalizzare, così come letta dal CSV
 * @return la data normalizzata, oppure {@code null} se non è parsabile
 */
public String normalizzaData(String dataCSV) {
    try {
        LocalDateTime ldt = parseDataRaw(dataCSV);
        if (ldt == null) return null;

        ZoneId zonaOrigine = isSoloGiorno(dataCSV) ? ZoneOffset.UTC : risolviFuso(ldt.toLocalDate());
        ZoneId zonaDestinazione = ZoneId.systemDefault();

        LocalDateTime convertita = ldt.atZone(zonaOrigine)
                                     .withZoneSameInstant(zonaDestinazione)
                                     .toLocalDateTime();

        return convertita.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    } catch (Exception ex) {
        return null;
    }
}
        

        

        
        

        // -----------------------------------------------------------------
        // Risoluzione colonne da intestazione
        // -----------------------------------------------------------------
        /**
         * Costruisce la mappa nome-colonna -> indice a partire dalla riga di
         * intestazione del CSV.
         *
         * <p>
         * La mappa viene usata quando è attiva l'autodetection delle colonne,
         * così da poter riferire i campi del CSV tramite nome invece che
         * tramite posizione fissa.</p>
         *
         * @param intestazione array delle intestazioni del CSV
         */
        public void risolviColonneDaIntestazione(String[] intestazione) {
            for (int i = 0; i < intestazione.length; i++) {
                mappaNomiColonne.put(intestazione[i].trim(), i);
            }
            // Applica la mappa auto-detect: nome header → nome campo
            for (Map.Entry<String, String> e : mappaAutoDetect.entrySet()) {
                Integer idx = mappaNomiColonne.get(e.getKey().trim());
                if (idx == null) continue;
                switch (e.getValue().toLowerCase().trim()) {
                    case "data"          -> colonnaData          = idx;
                    case "causale"       -> colonnaCausale       = idx;
                    case "moneta"        -> colonnaMoneta        = idx;
                    case "quantita"      -> colonnaQuantita      = idx;
                    case "monetafee"     -> colonnaMonetaFee     = idx;
                    case "quantitafee"   -> colonnaQuantitaFee   = idx;
                    case "idtransazione" -> colonnaIDTransazione = idx;
                    case "idgruppo"      -> colonnaIDGruppo       = idx;
                    case "valoreeuro"    -> colonnaValoreEuro    = idx;
                    case "segno"         -> colonnaSegno         = idx;
                    case "wallet"        -> colonnaWallet        = idx;
                }
            }
        }

        /**
         * Restituisce la causale CSV dalla riga, componendola da una o più
         * colonne (colonnaCausale, colonnaCausale2, colonnaCausale3) separate
         * da {@code separatoreCausale}. Se {@code causaliUppercase} è true,
         * ogni parte viene convertita in maiuscolo prima della concatenazione.
         */
        public String getCausaleCSV(String[] riga) {
            String c1 = safe(riga, colonnaCausale);
            if (causaliUppercase) c1 = c1.toUpperCase();
            if (colonnaCausale2 < 0) return c1;
            String c2 = safe(riga, colonnaCausale2);
            if (causaliUppercase) c2 = c2.toUpperCase();
            StringBuilder sb = new StringBuilder(c1).append(separatoreCausale).append(c2);
            if (colonnaCausale3 >= 0) {
                String c3 = safe(riga, colonnaCausale3);
                if (causaliUppercase) c3 = c3.toUpperCase();
                sb.append(separatoreCausale).append(c3);
            }
            return sb.toString();
        }

        // -----------------------------------------------------------------
        // Conversione causale
        // -----------------------------------------------------------------
        /**
         * Converte una causale originale del CSV nella tipologia interna
         * dell'applicazione.
         *
         * <p>
         * La conversione avviene tramite match esatto sulla mappa definita nel
         * JSON. Se non viene trovata alcuna corrispondenza, il metodo
         * restituisce {@code null} e la riga potrà essere scartata o gestita
         * dal chiamante.</p>
         *
         * <p>
         * Il match parziale/contains è stato volutamente disabilitato per
         * evitare associazioni ambigue o accidentali tra causali simili.</p>
         *
         * @param causaleCSV causale originale presente nel file CSV
         * @return tipologia interna corrispondente, oppure {@code null} se non
         * mappata
         */
        public String convertiCausale(String causaleCSV) {
            if (causaleCSV == null) {
                return null;
            }
            String r = mappaCausali.get(causaleCSV.trim());
            if (r != null) {
                return r;
            }

            /*for (Map.Entry<String, String> e : mappaCausali.entrySet())
                if (causaleCSV.toLowerCase().contains(e.getKey().toLowerCase())) return e.getValue();*/
            return null;
        }

 

        /**
         * Normalizza la data leggendo il valore direttamente da una colonna
         * della riga CSV.
         *
         * @param riga riga CSV già splittata
         * @param col indice della colonna contenente la data
         * @return data normalizzata nel formato standard, oppure {@code null}
         * se non interpretabile
         */
        public String normalizzaData(String[] riga, int col) {
            return normalizzaData(safe(riga, col));
        }

        private static String safe(String[] arr, int idx) {
            if (arr == null || idx < 0 || idx >= arr.length || arr[idx] == null) {
                return "";
            }
            return arr[idx].trim();
        }

        // -----------------------------------------------------------------
        // Normalizzazione moneta
        // -----------------------------------------------------------------
        /**
         * Normalizza il simbolo moneta letto dal CSV.
         *
         * <p>
         * La normalizzazione può includere:</p>
         * <ul>
         * <li>rimozione di suffissi/prefissi indesiderati;</li>
         * <li>trim finale del valore;</li>
         * <li>rinomina del simbolo tramite la mappa
         * {@code rinominaMonete}.</li>
         * </ul>
         *
         * <p>
         * Questo permette di uniformare simboli diversi che rappresentano la
         * stessa moneta o di ripulire formati proprietari del CSV sorgente.</p>
         *
         * @param moneta simbolo moneta letto dal CSV
         * @return simbolo normalizzato
         */
        public String normalizzaMoneta(String moneta) {
    if (moneta == null) return "";
    String m = moneta.trim();
    if (m.isBlank()) return m;

    for (RimuoviRegola regola : rimuoviDaNomeMoneta) {
        if (regola == null || regola.parola == null || regola.parola.isBlank()) continue;

        // Trova la posizione della parola (con o senza case sensitive)
        int idx = rimuoviCaseSensitive
                ? m.indexOf(regola.parola)
                : m.toLowerCase().indexOf(regola.parola.toLowerCase());

        if (idx < 0) continue; // parola non trovata, salto

        switch (regola.modo) {
            case TRONCA_DOPO:
                // Tronca dalla parola in poi (la parola inclusa viene rimossa)
                m = m.substring(0, idx);
                break;
            case TRONCA_PRIMA:
                // Tronca tutto ciò che precede la parola (la parola inclusa viene rimossa)
                m = m.substring(idx + regola.parola.length());
                break;
            case NESSUNO:
            default:
                // Rimuove solo la parola, preserva il resto
                // Usa replace con la porzione esatta di m per rispettare il case originale
                String trovata = m.substring(idx, idx + regola.parola.length());
                m = m.replace(trovata, "");
                break;
        }
        m = m.trim();
    }

    // Rinomina finale
    String rin = rinominaMonete.get(m);
    return rin != null ? rin : m;
}

        // -----------------------------------------------------------------
        // Regola segno
        // -----------------------------------------------------------------
        /**
         * Restituisce la regola di segno da applicare ad una causale CSV.
         *
         * <p>
         * Se la causale appartiene a {@code causaliUscita}, il segno viene
         * forzato negativo. Se appartiene a {@code causaliEntrata}, il segno
         * viene forzato positivo. In tutti gli altri casi non viene applicata
         * alcuna forzatura.</p>
         *
         * @param causale causale originale del CSV
         * @return regola di segno da applicare
         */
        public RegolaSegno regolaSegno(String causale) {
            if (causale != null) {
                if (causaliUscita.contains(causale)) {
                    return RegolaSegno.FORZATO_USCITA;
                }
                if (causaliEntrata.contains(causale)) {
                    return RegolaSegno.FORZATO_ENTRATA;
                }
            }
            return RegolaSegno.NESSUNA;
        }

        /**
         * Regole possibili di forzatura del segno della quantità.
         *
         * <ul>
         * <li>{@code NESSUNA}: il segno resta quello originale del CSV;</li>
         * <li>{@code FORZATO_USCITA}: la quantità viene resa negativa;</li>
         * <li>{@code FORZATO_ENTRATA}: la quantità viene resa positiva.</li>
         * </ul>
         */
        public enum RegolaSegno {
            NESSUNA,
            FORZATO_USCITA,
            FORZATO_ENTRATA
        }
    }
    
    
      /**
 * Descrive una singola regola di pulizia del nome moneta.
 * - parola: il testo da cercare (senza il ?)
 * - modoTronca: NESSUNO = rimuovi solo la parola
 *               TRONCA_DOPO = rimuovi la parola e tutto ciò che viene dopo  (.STAKING?)
 *               TRONCA_PRIMA = rimuovi la parola e tutto ciò che viene prima  (?.STAKING)
 */
public static class RimuoviRegola {
    public enum Modo { NESSUNO, TRONCA_DOPO, TRONCA_PRIMA }
    public final String parola;
    public final Modo   modo;

    public RimuoviRegola(String parola, Modo modo) {
        this.parola = parola;
        this.modo   = modo;
    }

    /** Parsa una stringa dal JSON: "abc?", "?abc", "abc" */
    public static RimuoviRegola parse(String s) {
        if (s == null || s.isBlank()) return null;
        if (s.endsWith("?"))
            return new RimuoviRegola(s.substring(0, s.length() - 1), Modo.TRONCA_DOPO);
        if (s.startsWith("?"))
            return new RimuoviRegola(s.substring(1), Modo.TRONCA_PRIMA);
        return new RimuoviRegola(s, Modo.NESSUNO);
    }
}
    
}
