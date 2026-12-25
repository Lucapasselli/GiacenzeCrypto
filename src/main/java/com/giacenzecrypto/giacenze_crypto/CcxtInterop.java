package com.giacenzecrypto.giacenze_crypto;

/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

/**
 *
 * @author lucap
 */
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.awt.Component;
import java.awt.Cursor;
import java.io.*;
import java.math.BigDecimal;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.*;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import org.json.JSONObject;

public class CcxtInterop {
    
    /**
     * Versione di Node.js in uso, da {@code config/varie/Runtime.json} ({@link VersioniRuntime}): non e' piu' una costante
     * perche' aggiornarla non deve voler dire una versione nuova del programma. Non si usa nei pacchetti che portano
     * Node dentro ({@link #NODE_ESTERNO}).
     */
    public static String nodeVersion() {
        return VersioniRuntime.versioni().node();
    }

    /**
     * Versione di CCXT pinnata, sullo stesso principio di {@link #nodeVersion()}: {@link #installCcxt()}
     * la confronta con quella effettivamente presente in {@code node_modules/ccxt/package.json} e
     * reinstalla se non coincidono, invece di limitarsi a verificare che la cartella esista.
     * <p>
     * Prima di questa costante un {@code npm install ccxt} (senza versione) veniva eseguito una sola
     * volta, alla primissima importazione via API su ogni installazione: chi aveva scaricato l'app
     * mesi prima restava agganciato per sempre a quella versione. Un utente segnalò il 2026-09-03 lo
     * scaricamento OKX bloccato su "Funding errore ... : exchange[metodo] is not a function" per
     * {@code privateGetAssetBillsHistory} — l'endpoint {@code asset/bills-history} introdotto in CCXT
     * dopo la sua installazione, quindi assente. Con il vecchio Trading (`privateGetAccountBillsArchive`)
     * funzionante, un utente del genere non ha modo di capire da solo che a mancare e' una libreria mai
     * vista: da qui il pin, aggiornato a mano quando serve (bug **C14**).
     */
    public static String ccxtVersion() {
        return VersioniRuntime.versioni().ccxt();
    }

    /**
     * Radice di una distribuzione Node.js <b>fornita dal pacchetto</b> invece che scaricata dall'app,
     * individuata da {@link #LeggiNodeEsterno()} per variabile d'ambiente ({@code GIACENZE_NODE_HOME},
     * la via del flatpak) oppure per posizione (una cartella {@code node/} accanto alle risorse, la via
     * dell'MSIX). Serve dove scaricare ed eseguire codice a runtime non e' ammesso e la cartella di
     * installazione e' di sola lettura: il pacchetto ci mette dentro {@code bin/node} e
     * {@code node_modules/ccxt} (non npm: a runtime non si potrebbe usare, vedi {@link #getNpmPath()}).
     * <p>
     * Nei pacchetti che non includono Node (deb, dmg, installer Windows, portable, AUR) non c'e' ne'
     * l'una ne' l'altra, il campo resta {@code null} e ogni percorso di codice qui sotto e' identico a
     * prima: Node viene scaricato in {@code <workdir>/tools/node} alla prima importazione via API.
     * <p>
     * Il layout atteso e' quello naturale di un prefisso Node ({@code bin/node}) e non quello della
     * distribuzione standalone ({@code node-<versione>-<piattaforma>/bin/node}), apposta: non contiene
     * il nome dell'architettura, e quindi vale anche su aarch64, dove {@link #getNodeExePath()}
     * cercherebbe comunque una cartella {@code -x64} ({@code os.arch} "aarch64" contiene "64").
     */
    private static final Path NODE_ESTERNO = LeggiNodeEsterno();

    /** {@code true} se Node e ccxt vengono dal pacchetto (flatpak, MSIX) invece di essere scaricati dall'app. */
    static boolean nodeFornitoDalPacchetto() {
        return NODE_ESTERNO != null;
    }

    /**
     * Individua un Node fornito dal pacchetto, per nome di variabile d'ambiente oppure per posizione.
     *
     * <p>Le due vie non sono ridondanti. La variabile {@code GIACENZE_NODE_HOME} e' quella del flatpak,
     * dove il manifest puo' impostarla e Node sta in un prefisso di sistema ({@code /app/node}). Un
     * pacchetto <b>MSIX</b> per il Microsoft Store non ha lo stesso comodo: impostare una variabile
     * d'ambiente da li' richiederebbe l'estensione {@code desktop6:windows.environmentVariables}, e
     * scaricare Node a runtime e' proprio cio' che quel canale non gradisce (policy 10.2.2 e 10.2.3,
     * vedi {@code nocommit/Documentazione/Pubblicazione_MicrosoftStore.md}). Percio' vale anche una
     * cartella {@code node/} <b>accanto alle risorse</b>, cioe' dove gia' stanno {@code Scripts/} e
     * {@code Immagini/}: un pacchetto che include Node non deve fare altro che metterlo li'.
     *
     * <p>Il layout atteso resta quello di {@link #getNodeExePath()}, cioe' {@code node/bin/<eseguibile>}
     * anche su Windows, dove nella distribuzione ufficiale {@code node.exe} sta invece nella radice:
     * chi confeziona il pacchetto sposta l'eseguibile, non si tocca il codice.
     *
     * @return la radice del Node fornito dal pacchetto, oppure {@code null} se non ce n'e' uno e quindi
     *         va scaricato in {@code <workdir>/tools/node} come sempre
     */
    private static Path LeggiNodeEsterno() {
        String v = System.getenv("GIACENZE_NODE_HOME");
        if (v != null && !v.isBlank()) {
            return Paths.get(v.trim()).toAbsolutePath().normalize();
        }
        //Il percorso delle risorse e' noto fin dall'analisi degli argomenti, prima di qualunque uso di
        //questa classe: se la cartella non c'e', il campo resta null e non cambia niente.
        Path accantoAlleRisorse = Paths.get(VarStatiche.getPathRisorse(), "node").toAbsolutePath().normalize();
        if (Files.isDirectory(accantoAlleRisorse)) {
            return accantoAlleRisorse;
        }
        return null;
    }

    /**
     * Cartella di Node: quella fornita dal pacchetto ({@link #NODE_ESTERNO}) oppure
     * {@code <workdir>/tools/node}.
     *
     * <p>Si calcola a ogni chiamata e non e' piu' una costante: fino al 2026-09-25 era un
     * {@code static final} fissato sulla working directory del momento in cui la classe veniva caricata.
     * Nell'applicazione e' la stessa cosa (la working directory si imposta all'avvio, prima di qualunque
     * uso di Node), ma nei test la classe la carica il primo che la tocca, con la sua working directory,
     * e tutti i successivi cercavano Node li' — {@code PrezziLottoCCXTTest} si saltava sempre nella suite
     * completa per "Node non installato".
     */
    public static Path getNodeDir() {
        return NODE_ESTERNO != null
                ? NODE_ESTERNO
                : Paths.get(VarStatiche.getCartellaComune() + "tools", "node").toAbsolutePath().normalize();
    }

    /**
     * Giorni di storico oltre i quali lo scaricamento OKX via API non è più affidabile. Corrisponde a quanto
     * ha effettivamente restituito {@code /api/v5/asset/bills} in pratica (una sola pagina, ferma a poco
     * meno di un mese), che è il più corto dei due endpoint interrogati.
     */
    public static final int GIORNI_STORICO_OKX = 30;

    /**
     * Nome dell'opzione (in {@code personale.mv.db}) in cui viene ricordato il dominio regionale di OKX
     * su cui la chiave API dell'utente esiste davvero. Vedi
     * {@link #fetchMovimento(String, String, String, long, String, String, String, String)}.
     */
    public static final String OPZIONE_HOSTNAME_OKX = "OKX_Hostname";

    /**
     * Primo anno coperto dall'archivio storico di OKX: i dati partono dal 1° febbraio 2021, quindi 2021 Q1
     * è il trimestre più vecchio che abbia senso chiedere.
     */
    public static final int ANNO_MIN_ARCHIVIO_OKX = 2021;

    /**
     * Nome dell'opzione (in {@code personale.mv.db}) in cui viene ricordato l'anno da cui l'utente vuole che
     * parta il recupero dell'archivio storico di OKX.
     *
     * <p>Non e' una preferenza estetica: la richiesta di generazione di un trimestre e' l'operazione piu'
     * limitata di tutta l'integrazione (CCXT le assegna un costo che si traduce in oltre due ore fra due
     * richieste), e ogni trimestre in meno e' una richiesta risparmiata. Un conto aperto nel 2025 non ha
     * motivo di far chiedere a OKX i 16 trimestri che vanno dal 2021 in poi.
     */
    public static final String OPZIONE_ANNO_ARCHIVIO_OKX = "OKX_AnnoInizioArchivio";

    /**
     * Nome dell'opzione (in {@code personale.mv.db}) che ricorda se la scelta sullo storico e' gia' stata
     * proposta almeno una volta.
     *
     * <p>Serve a non far dipendere l'unico accesso a quella scelta dall'eta' dei dati. Il dialogo si apre
     * quando lo scaricamento partirebbe da piu' di {@value #GIORNI_STORICO_OKX} giorni fa, il che va bene per
     * chi non aggiorna da un po', ma taglia fuori proprio il caso per cui l'archivio esiste: chi ha importato
     * solo una parte della propria storia e ha quindi movimenti <b>recenti</b> e un buco dietro. Quell'utente
     * non vedrebbe mai il dialogo, e senza dialogo non c'e' modo di spostare indietro la data ne' di chiedere
     * l'archivio. Proponendolo comunque la prima volta, la scelta gli viene almeno offerta.
     */
    public static final String OPZIONE_ARCHIVIO_PROPOSTO_OKX = "OKX_ArchivioProposto";

    /**
     * Valore scritto in {@link #OPZIONE_ARCHIVIO_PROPOSTO_OKX} quando la scelta e' stata proposta.
     *
     * <p><b>E' versionato di proposito.</b> La proposta viene fatta una volta sola, e va bene finche'
     * l'utente ha scelto sapendo come stavano le cose. Quando invece cambia il quadro - come con il
     * difetto C8, che teneva lo storico del conto Funding fermo ai 100 movimenti piu' recenti e faceva
     * anche dire al dialogo che il Funding "non ha limiti" - la scelta gia' data e' stata presa su
     * un'informazione sbagliata, e chi ha un buco nei depositi resterebbe senza alcun modo di spostare
     * indietro la data. Cambiando la costante il confronto non riconosce piu' il valore vecchio e il
     * dialogo si riaffaccia <b>una volta sola</b> su ogni installazione, senza tornare a chiederlo ad
     * ogni scaricamento.
     */
    static final String VALORE_ARCHIVIO_PROPOSTO_OKX = "SI-C8";

    /**
     * Nome dell'opzione (in {@code personale.mv.db}) che ricorda se l'ultimo recupero dell'archivio storico
     * e' rimasto a meta', cioe' se qualche trimestre e' ancora in preparazione presso OKX.
     *
     * <p>Serve perche' dal 04/08/2026 la data di partenza non e' piu' modificabile a mano: e' sempre quella
     * dell'ultimo movimento OKX gia' scaricato. Senza questa opzione il dialogo — che si apre quando la
     * partenza e' piu' vecchia di {@value #GIORNI_STORICO_OKX} giorni — non si riaprirebbe piu' dopo un
     * recupero parziale, perche' lo scaricamento ordinario ha nel frattempo portato la partenza a ieri. I
     * trimestri lasciati indietro resterebbero irraggiungibili, mentre il messaggio del recupero parziale
     * promette esattamente il contrario ("basta rilanciare lo scaricamento piu' tardi").
     *
     * <p>Si accende quando un trimestre torna in uno stato diverso da "scaricato" e si spegne appena un
     * recupero arriva in fondo: e' uno stato che si risolve da solo, non una preferenza.
     */
    public static final String OPZIONE_ARCHIVIO_DA_COMPLETARE_OKX = "OKX_ArchivioDaCompletare";

    /**
     * Trimestri dell'archivio storico OKX rimasti indietro all'ultimo tentativo, separati da virgola
     * (per esempio {@code "2023Q2,2023Q1"}), in {@code personale.mv.db}.
     *
     * <p>Serve perche' dal 13/08/2026 l'elenco dei trimestri e' <b>limitato alla data di partenza dello
     * scaricamento</b> (vedi {@link #trimestriArchivioOKX(long, long, int)}): senza questa memoria, un
     * recupero rimasto a meta' non si completerebbe piu'. Alla corsa successiva la partenza e' l'ultimo
     * movimento importato — recente, perche' l'importazione precedente e' andata a buon fine — e i
     * trimestri vecchi non comparirebbero piu' nell'elenco.
     *
     * <p>Si e' scelto di ricordare <b>i trimestri</b> e non una data di partenza arretrata: sono
     * esattamente quelli gia' richiesti dall'utente e non arrivati, mentre una data avrebbe rimesso in
     * gioco in silenzio anche tutto cio' che c'e' in mezzo — cioe' anni gia' chiusi e verificati, che e'
     * proprio quello che il vincolo sulla data di partenza serve a evitare.
     */
    public static final String OPZIONE_ARCHIVIO_SOSPESI_OKX = "OKX_ArchivioTrimestriSospesi";

    /**
     * Opzione di {@code personale.mv.db} che ricorda <b>dove si è fermato</b> lo scaricamento dei bill OKX
     * quando ha raggiunto il tetto di pagine di {@code OKX_Bills.js}, così che la corsa successiva riprenda
     * da lì invece di ripercorrere le stesse pagine.
     *
     * <p><b>Perché serve.</b> Il tetto (500 pagine × 100 record = 50.000 movimenti per conto) non è una rete
     * contro un ciclo infinito — a quello pensano i controlli di non avanzamento dentro {@code fetchBills} —
     * ma un budget di <b>tempo</b>: a {@code PAUSA_PAGINA_MS} = 1,5 s per pagina sono circa 12 minuti per
     * conto. Da quando uno scaricamento incompleto non importa più nulla (difetto <b>C13</b>) quel tetto era
     * diventato un vicolo cieco: non importando nulla la data di partenza non avanza, e la corsa successiva
     * incontra esattamente lo stesso muro. 50.000 movimenti sono raggiungibili — sul conto Funding sono 15 al
     * giorno per nove anni — e la data di partenza non è più scegliibile dall'interfaccia dal 04/08/2026.
     *
     * <p><b>Come se ne esce.</b> Il cursore {@code after} degli endpoint bills permette di ripartire da un
     * punto qualsiasi dello storico, quindi lo script restituisce il cursore della pagina che non ha chiesto e
     * qui lo si ricorda, insieme al limite inferiore ancora da coprire. Le righe recuperate <b>vengono
     * importate</b>: fra una corsa e l'altra l'archivio ha quindi un buco in mezzo, ma è un buco <b>ricordato
     * per nome</b> che la corsa successiva chiude — la stessa filosofia di {@link
     * #OPZIONE_ARCHIVIO_SOSPESI_OKX}, e la ragione per cui questo non contraddice C13, che vieta i buchi che
     * <b>nessuno</b> colmerà.
     *
     * <p>⚠️ <b>Si salva solo dopo che le righe sono davvero in mappa.</b> Ricordare la ripresa di uno
     * scaricamento poi abbandonato farebbe saltare alla corsa successiva proprio il tratto mai importato, che
     * diventerebbe irrecuperabile in silenzio: è lo stesso motivo per cui i trimestri sospesi si scrivono in
     * fondo a {@code fetchMovimenti} e non dentro {@code ScaricaArchivioOKX}.
     *
     * <p>Formato: {@code Funding=<after>|<limite>;Trading=<after>|<limite>}, con le voci assenti quando il
     * conto non ha nulla in sospeso. {@code after} è un timestamp sul Funding e un {@code billId} sul Trading
     * (vedi il difetto <b>C8</b>): qui è tenuto come testo proprio perché non ha lo stesso significato sui due
     * conti, e nessuno deve essere tentato di interpretarlo.
     */
    public static final String OPZIONE_RIPRESA_BILLS_OKX = "OKX_RipresaBills";

    /**
     * Il punto da cui riprendere lo scaricamento di un conto OKX rimasto a metà per il tetto di pagine.
     * @param conto {@code "Funding"} oppure {@code "Trading"}
     * @param after cursore da passare a {@code after}: timestamp sul Funding, {@code billId} sul Trading
     * @param limite istante sotto il quale non serve scendere, millisecondi epoch
     */
    public record RipresaOKX(String conto, String after, long limite) {}

    /**
     * Parte pura della lettura di {@link #OPZIONE_RIPRESA_BILLS_OKX}, separata per poter essere provata
     * senza database. Le voci malformate vengono ignorate: l'opzione è testo su un file dell'utente, e una
     * riga sporca non deve tradursi in una richiesta assurda a OKX.
     * @param salvato valore grezzo dell'opzione, eventualmente {@code null}
     * @return le riprese in sospeso, per nome del conto; mappa vuota se non ce n'è nessuna
     */
    static Map<String, RipresaOKX> ripreseOKX(String salvato) {
        Map<String, RipresaOKX> esito = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (salvato == null) return esito;
        for (String voce : salvato.split(";")) {
            int uguale = voce.indexOf('=');
            if (uguale <= 0) continue;
            String conto = voce.substring(0, uguale).trim();
            String resto = voce.substring(uguale + 1).trim();
            int barra = resto.indexOf('|');
            if (barra <= 0) continue;
            String after = resto.substring(0, barra).trim();
            String limite = resto.substring(barra + 1).trim();
            if (conto.isEmpty() || after.isEmpty() || !Funzioni.isNumeric(limite, false)) continue;
            long l;
            try { l = Long.parseLong(limite); } catch (NumberFormatException e) { continue; }
            if (l < 0) continue;
            esito.put(conto, new RipresaOKX(conto, after, l));
        }
        return esito;
    }

    /** @return le riprese nel formato dell'opzione e dell'argomento passato allo script, vedi {@link #OPZIONE_RIPRESA_BILLS_OKX} */
    static String ripreseOKX(Map<String, RipresaOKX> riprese) {
        if (riprese == null || riprese.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (RipresaOKX r : riprese.values()) {
            if (sb.length() > 0) sb.append(';');
            sb.append(r.conto()).append('=').append(r.after()).append('|').append(r.limite());
        }
        return sb.toString();
    }

    /**
     * Le riprese dichiarate dallo script nel campo {@code okx_ripresa} della risposta.
     * @param json risposta di {@code OKX_Bills.js}, eventualmente {@code null}
     * @return le riprese da ricordare; mappa vuota se lo scaricamento è arrivato in fondo
     */
    static Map<String, RipresaOKX> ripreseOKX(JsonObject json) {
        Map<String, RipresaOKX> esito = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (json == null || !json.has("okx_ripresa") || !json.get("okx_ripresa").isJsonObject()) return esito;
        JsonObject o = json.getAsJsonObject("okx_ripresa");
        for (String conto : o.keySet()) {
            if (!o.get(conto).isJsonObject()) continue;
            JsonObject r = o.getAsJsonObject(conto);
            if (!r.has("after") || !r.has("limite")) continue;
            String after = r.get("after").getAsString();
            if (after == null || after.isBlank()) continue;
            try {
                esito.put(conto, new RipresaOKX(conto, after.trim(), r.get("limite").getAsLong()));
            } catch (RuntimeException e) { /* voce illeggibile: si ignora, vedi ripreseOKX(String) */ }
        }
        return esito;
    }

    /**
     * {@code true} se l'unica ragione per cui lo scaricamento non è completo è il <b>tetto di pagine</b>,
     * cioè il solo caso in cui si sa esattamente da dove ripartire e conviene quindi importare comunque.
     *
     * <p>Ogni altro motivo ({@code paginazione_ferma}, {@code pagina_vuota_sospetta}, {@code errore}) dice
     * che manca <i>qualcosa</i> senza dire <i>che cosa</i>: lì vale il blocco di C13. Vale {@code false}
     * anche quando il campo manca del tutto — una risposta prodotta da uno script più vecchio non deve
     * essere scambiata per un tetto raggiunto.
     *
     * @param json risposta di {@code OKX_Bills.js}, eventualmente {@code null}
     */
    static boolean soloTettoPagineOKX(JsonObject json) {
        if (json == null || !json.has("okx_motivo") || !json.get("okx_motivo").isJsonObject()) return false;
        JsonObject motivi = json.getAsJsonObject("okx_motivo");
        boolean almenoUno = false;
        for (String conto : motivi.keySet()) {
            String m = motivi.get(conto).getAsString();
            if (m == null || m.isBlank()) continue;
            if (!m.equals("tetto_pagine")) return false;
            almenoUno = true;
        }
        return almenoUno;
    }

    /** Ricorda dove riprendere lo scaricamento dei bill, vedi {@link #OPZIONE_RIPRESA_BILLS_OKX}. */
    static void ripreseOKX_Salva(Map<String, RipresaOKX> riprese) {
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_RIPRESA_BILLS_OKX, ripreseOKX(riprese));
    }

    /**
     * Elenca i trimestri da chiedere all'archivio storico di OKX per coprire il periodo che va da
     * {@code dalTimestamp} a oggi, <b>dal più recente al più vecchio</b>.
     *
     * <p>Due esclusioni, entrambe imposte dall'endpoint e non da noi:
     * <ul>
     *   <li>il <b>trimestre in corso</b> non è generabile, e va comunque coperto dallo scaricamento
     *       ordinario a 3 mesi di {@code OKX_Bills.js};</li>
     *   <li>non si scende sotto il {@value #ANNO_MIN_ARCHIVIO_OKX}, perché prima non ci sono dati.</li>
     * </ul>
     *
     * <p>L'ordine dal più recente al più vecchio non è estetico: lo script invia <b>una sola</b> richiesta di
     * generazione per esecuzione, quindi il primo trimestre dell'elenco è quello che l'utente ottiene per
     * primo, ed è ragionevole che sia il più vicino ai movimenti che gli mancano.
     *
     * <p>I confini di trimestre sono calcolati nel fuso locale mentre OKX ragiona nel proprio: sui pochi
     * giorni di scarto si preferisce abbondare, perché un trimestre chiesto in più non fa danni (i movimenti
     * già presenti si deduplicano sull'identificativo) mentre uno in meno lascerebbe un buco silenzioso.
     *
     * @param dalTimestamp inizio del periodo da coprire, millisecondi epoch
     * @param adesso istante corrente, millisecondi epoch
     * @return i trimestri nella forma {@code <anno>Q<n>}, dal più recente al più vecchio; lista vuota se non
     *         c'è nulla da chiedere
     */
    static List<String> trimestriArchivioOKX(long dalTimestamp, long adesso) {
        return trimestriArchivioOKX(dalTimestamp, adesso, ANNO_MIN_ARCHIVIO_OKX);
    }

    /**
     * Come {@link #trimestriArchivioOKX(long, long)}, ma con il pavimento sull'anno scelto dall'utente al
     * posto del {@value #ANNO_MIN_ARCHIVIO_OKX} di sistema.
     *
     * <p>{@code annoMinimo} e' un <b>pavimento</b>, non una data di partenza: alzarlo accorcia l'elenco,
     * abbassarlo non lo allunga oltre {@code dalTimestamp}. E' cosi' di proposito, perche' la domanda che
     * l'utente si sente porre e' "prima di quale anno non c'e' niente da cercare", non "da quando scarico".
     *
     * <p><b>La data di partenza limita l'elenco</b>, ed e' il chiamante a passarla. Fra il 04/08/2026 e il
     * 13/08/2026 esisteva una variante senza argomenti che passava {@code 0}, cioe' chiedeva ogni trimestre
     * dall'anno scelto a oggi qualunque fosse la partenza: serviva a far completare da solo un recupero
     * rimasto a meta', ma il prezzo era che ogni scaricamento rimetteva in gioco anche anni fiscali gia'
     * chiusi e verificati, con il rischio di farvi entrare movimenti nuovi non voluti. Quella variante e'
     * stata tolta; i trimestri non arrivati si recuperano ricordandoli per nome, vedi
     * {@link #OPZIONE_ARCHIVIO_SOSPESI_OKX} e {@link #trimestriDaChiedereOKX}.
     *
     * @param annoMinimo primo anno da considerare; valori piu' bassi di {@value #ANNO_MIN_ARCHIVIO_OKX}
     *                   vengono riportati a quello, perche' prima l'archivio non ha dati
     */
    static List<String> trimestriArchivioOKX(long dalTimestamp, long adesso, int annoMinimo) {
        if (annoMinimo < ANNO_MIN_ARCHIVIO_OKX) annoMinimo = ANNO_MIN_ARCHIVIO_OKX;
        final int pavimento = annoMinimo;
        java.time.ZoneId fuso = java.time.ZoneId.systemDefault();
        java.time.LocalDate inizio = java.time.Instant.ofEpochMilli(dalTimestamp).atZone(fuso).toLocalDate();
        java.time.LocalDate oggi = java.time.Instant.ofEpochMilli(adesso).atZone(fuso).toLocalDate();

        if (inizio.getYear() < pavimento) {
            inizio = java.time.LocalDate.of(pavimento, 1, 1);
        }

        int annoInizio = inizio.getYear();
        int trimInizio = (inizio.getMonthValue() - 1) / 3 + 1;
        int annoFine = oggi.getYear();
        int trimFine = (oggi.getMonthValue() - 1) / 3 + 1;

        //Si arretra di uno: il trimestre in corso non è generabile.
        trimFine--;
        if (trimFine == 0) { trimFine = 4; annoFine--; }

        List<String> trimestri = new ArrayList<>();
        int anno = annoFine, trim = trimFine;
        while (anno > annoInizio || (anno == annoInizio && trim >= trimInizio)) {
            if (anno < pavimento) break;
            trimestri.add(anno + "Q" + trim);
            trim--;
            if (trim == 0) { trim = 4; anno--; }
        }
        return trimestri;
    }


    
    /**
     * Un'installazione per volta (bug M21): al primo uso il lotto dei prezzi e un'importazione da API possono chiedere
     * Node insieme, e scaricherebbero sullo stesso file mentre l'altro lo sta estraendo. Vale anche per {@link #installCcxt()}.
     */
    private static final Object BLOCCO_INSTALLAZIONE = new Object();

    /**
     * La piattaforma della distribuzione standalone di Node.js, come nei nomi dei file di nodejs.org/dist
     * ({@code linux-x64}, {@code darwin-arm64}, {@code win-arm64}...). Fino al 2026-12-08 l'architettura era
     * {@code x64} per qualunque {@code os.arch} contenente «64», quindi anche per {@code aarch64}: sui Mac Apple
     * Silicon Node girava solo con Rosetta, su Linux ARM non partiva (bug M22).
     *
     * @param osName il valore di {@code os.name}
     * @param osArch il valore di {@code os.arch}
     * @return la piattaforma: {@code arm64} per i processori ARM a 64 bit, {@code x64} per tutti gli altri
     *         (nodejs.org non ha più distribuzioni a 32 bit)
     */
    static String PiattaformaNode(String osName, String osArch) {
        String os = osName == null ? "" : osName.toLowerCase(Locale.ROOT);
        String arch = osArch == null ? "" : osArch.toLowerCase(Locale.ROOT);
        String sistema = os.contains("win") ? "win" : os.contains("mac") ? "darwin" : "linux";
        String architettura = arch.equals("aarch64") || arch.equals("arm64") ? "arm64" : "x64";
        return sistema + "-" + architettura;
    }

    /** @return la piattaforma di Node per questo computer, vedi {@link #PiattaformaNode(String, String)} */
    static String PiattaformaNode() {
        return PiattaformaNode(System.getProperty("os.name"), System.getProperty("os.arch"));
    }

    /** @return la cartella della distribuzione standalone di Node.js per questo computer, dentro {@link #getNodeDir()} */
    private static Path CartellaDistribuzioneNode() {
        return getNodeDir().resolve("node-" + nodeVersion() + "-" + PiattaformaNode());
    }

    /**
     * Una distribuzione di Node è completa se ha l'eseguibile e npm. Prima si guardava solo se la cartella esisteva, che
     * {@code tar} crea per prima cosa: un'estrazione interrotta restava un Node rotto per sempre (bug M21).
     *
     * @param cartella la cartella {@code node-<versione>-<piattaforma>}
     * @param windows  {@code true} per il layout di Windows ({@code node.exe} e {@code npm.cmd} nella radice)
     */
    static boolean DistribuzioneNodeCompleta(Path cartella, boolean windows) {
        if (windows) {
            return Files.isRegularFile(cartella.resolve("node.exe")) && Files.isRegularFile(cartella.resolve("npm.cmd"));
        }
        //bin/npm è un collegamento a lib/node_modules/npm: isRegularFile lo segue, quindi controlla anche npm
        return Files.isRegularFile(cartella.resolve("bin").resolve("node")) && Files.isRegularFile(cartella.resolve("bin").resolve("npm"));
    }

    /**
     * Verifica che la distribuzione standalone di Node.js ({@link #nodeVersion()}) sia presente nella cartella
     * {@code tools/node} della directory di lavoro; se manca, la scarica dal sito ufficiale (rilevando
     * automaticamente sistema operativo e architettura) e la estrae.
     * <p>
     * L'archivio si scarica in un file {@code .part} e si estrae in una cartella temporanea, che prende il suo posto
     * solo se l'estrazione è finita e completa: un'interruzione lascia al più un file o una cartella da rifare al
     * prossimo uso, mai una distribuzione a metà creduta buona (bug M21).
     * @throws IOException in caso di errore di rete o di estrazione dell'archivio
     */
    public static void ensureNodeInstalled() throws IOException {

        // Node fornito dal pacchetto (flatpak): non c'e' niente da scaricare ne' dove scriverlo.
        if (NODE_ESTERNO != null) return;

        synchronized (BLOCCO_INSTALLAZIONE) {
            boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
            String extension = windows ? "zip" : "tar.xz";
            Path cartella = CartellaDistribuzioneNode();
            String nomeBase = cartella.getFileName().toString();

            //Verifico se è presente una specifica versione di node, qualora non lo sia scarico la nuova
            if (DistribuzioneNodeCompleta(cartella, windows)) {
                return;
            }
            if (Files.exists(cartella)) {
                System.out.println("Node.js incompleto in " + cartella + ": lo reinstallo.");
                CancellaCartella(cartella);
            }
            System.out.println("Node.js non presente.");
            System.out.println("⬇️ Scarico Node.js standalone...");  //NON-A-VIDEO: va sulla console, non nell'interfaccia
            String filename = nomeBase + "." + extension;
            String url = "https://nodejs.org/dist/" + nodeVersion() + "/" + filename;
            Path downloadPath = Paths.get(VarStatiche.getCartellaComune() + "tools", filename);
            Files.createDirectories(downloadPath.getParent());
            Path parziale = downloadPath.resolveSibling(filename + ".part");

            URLConnection connessione = new URL(url).openConnection();
            connessione.setConnectTimeout(30_000);
            connessione.setReadTimeout(120_000);
            try (InputStream in = connessione.getInputStream()) {
                Files.copy(in, parziale, StandardCopyOption.REPLACE_EXISTING);
            }
            Files.move(parziale, downloadPath, StandardCopyOption.REPLACE_EXISTING);

            System.out.println("Scaricato: " + filename);
            System.out.println("Node DIR = "+getNodeDir());
            Path temporanea = getNodeDir().resolve(".estrazione-" + nomeBase);
            CancellaCartella(temporanea);
            Files.createDirectories(temporanea);
            try {
                extractArchive(downloadPath, temporanea, extension);
                Path estratta = temporanea.resolve(nomeBase);
                if (!DistribuzioneNodeCompleta(estratta, windows)) {
                    throw new IOException("Archivio di Node.js incompleto o diverso dal previsto: " + filename);
                }
                try {
                    Files.move(estratta, cartella, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ex) {
                    Files.move(estratta, cartella);
                }
            } finally {
                CancellaCartella(temporanea);
            }
            System.out.println("Estratto Node.js");

            // su Windows, dentro la cartella estratta ci sarà node.exe + npm.cmd
            // su Linux/macOS, sono in /bin
        }
    }

    /** Cancella una cartella con tutto il contenuto, se esiste (i collegamenti si cancellano, non si seguono). */
    private static void CancellaCartella(Path cartella) throws IOException {
        if (!Files.exists(cartella, LinkOption.NOFOLLOW_LINKS)) return;
        try (java.util.stream.Stream<Path> tutti = Files.walk(cartella)) {
            for (Path x : (Iterable<Path>) tutti.sorted(Comparator.reverseOrder())::iterator) {
                Files.deleteIfExists(x);
            }
        }
    }
    

    
    
    /**
     * Installa (o aggiorna a {@link #ccxtVersion()}) la libreria Node.js CCXT in {@code node_modules}
     * tramite {@code npm install}, usando la distribuzione Node.js gestita da {@link #getNodeExePath()}.
     * @throws IOException in caso di errore di avvio/lettura del processo npm
     * @throws InterruptedException se il thread viene interrotto durante l'attesa del processo
     * @throws RuntimeException se {@code npm install} termina con un codice di uscita diverso da zero
     */
    public static void installCcxt() throws IOException, InterruptedException {
        //Due npm install nella stessa cartella insieme si guastano a vicenda (bug M21)
        synchronized (BLOCCO_INSTALLAZIONE) {
            installCcxtSenzaBlocco();
        }
    }

    private static void installCcxtSenzaBlocco() throws IOException, InterruptedException {

        // CCXT fornito dal pacchetto (flatpak/MSIX), in una cartella di sola lettura: nessun controllo
        // di versione qui, la responsabilita' e' del manifest di build - vedi NODE_ESTERNO.
        if (NODE_ESTERNO != null) return;

        Path nodePath = getNodeExePath();
       // System.out.println("nodePath="+nodePath);

        // Non reindirizziamo stderr su stdout
        // builder.redirectErrorStream(true);
        // Calcola la cartella base di Node in modo multipiattaforma
    /*    Path nodeBaseDir = nodePath.getParent(); // es: .../node-vXX-PLATFORM[/bin]
        if (!nodeBaseDir.getFileName().toString().equals("bin")) {
            // Se siamo su Windows, node.exe sta direttamente in base dir, altrimenti sotto bin
            nodeBaseDir = nodeBaseDir.getParent();
        }      */

    Path nodeModulesDir = getNodeDir().resolve("node_modules");
    //Path nodeModulesDir = nodeBaseDir.resolve("node_modules").toAbsolutePath();
    Path ccxtDir = nodeModulesDir.resolve("ccxt");

    String versioneInstallata = versioneCcxtInstallata(ccxtDir);
    if (Files.exists(ccxtDir) && Files.isDirectory(ccxtDir) && ccxtVersion().equals(versioneInstallata)) {
        //System.out.println("CCXT già installato in: " + ccxtDir);
        return;
    }

    Path npmPath = getNpmPath();
    System.out.println("npmPath="+npmPath);


    System.out.println(versioneInstallata == null
            ? "Installo ccxt " + ccxtVersion() + "..."
            : "Aggiorno ccxt da " + versioneInstallata + " a " + ccxtVersion() + "...");
    ProcessBuilder builder = new ProcessBuilder(npmPath.toString(), "install", "ccxt@" + ccxtVersion());
    System.out.println(VarStatiche.getCartellaComune() + "tools/node");
    builder.directory(getNodeDir().toFile());
    //builder.directory(nodeModulesDir.toFile());
    //builder.directory(new File(VarStatiche.getCartellaComune() + "tools/node"));  // directory di lavoro
    System.out.println("Comando: " + String.join(" ", builder.command()));
    System.out.println("Working directory: " + builder.directory().getAbsolutePath());
    System.out.println("Attendere, la prima installazione potrebbe durare diversi minuti");
    Map<String, String> env = builder.environment();

    // Inserisci la directory che contiene node.exe nel PATH
    String currentPath = env.get("PATH");
    env.put("PATH", nodePath.getParent().toAbsolutePath().toString() + File.pathSeparator + currentPath);
    isolaConfigNpm(env);

    Process process = builder.start();
    AtomicBoolean scadutoPerTimeout = avviaWatchdogTimeout(process, TIMEOUT_NPM_INSTALL_MINUTI);
    try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
         BufferedReader errReader = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
        String line;
        // stderr in un thread a parte: leggerlo dopo stdout bloccherebbe npm se riempie il buffer dell'altro flusso
        Thread lettoreErr = new Thread(() -> {
            try {
                String riga;
                while ((riga = errReader.readLine()) != null) scriviRigaStderrNpm(riga);
            } catch (IOException ex) {
                // il processo e' terminato o e' stato interrotto dal watchdog: nulla da leggere
            }
        }, "npm-stderr");
        lettoreErr.start();
        while ((line = reader.readLine()) != null) System.out.println("[npm] " + line);
        lettoreErr.join();
    }

    int exitCode = process.waitFor();
    if (scadutoPerTimeout.get())
        throw new RuntimeException("npm install ccxt interrotto: nessuna risposta entro "
                + TIMEOUT_NPM_INSTALL_MINUTI + " minuti (probabile problema di connessione)");
    if (exitCode != 0) throw new RuntimeException("npm install ccxt fallito");
    System.out.println("ccxt " + ccxtVersion() + " installato con successo");
}

    /**
     * Legge la versione installata in {@code <ccxtDir>/package.json} ({@code "version": "x.y.z"}), o
     * {@code null} se la cartella non esiste o il file non e' leggibile/parsabile — in entrambi i casi
     * {@link #installCcxt()} tratta la situazione come "da (re)installare", mai come un errore.
     */
    /**
     * Isola l'esecuzione di {@code npm install} dalla configurazione della macchina, puntando
     * {@code userconfig}/{@code globalconfig} a due file che non esistono — npm si comporta come se non
     * trovasse ulteriore configurazione (comportamento documentato, nessun errore) invece di leggere
     * l'{@code .npmrc} utente/globale reale. Senza questo, un valore lasciato li' da un altro strumento
     * del tutto estraneo a quest'app puo' finire nei log dell'utente come un warning incomprensibile —
     * osservato il 2026-09-04: {@code npm warn Unknown user config "allow-scripts"}, una chiave che
     * questa applicazione non imposta mai. L'installazione di ccxt e' interna e deterministica (vedi
     * {@link #ccxtVersion()}) e non deve dipendere da configurazioni npm messe li' per altri scopi.
     * <p>
     * I due placeholder devono essere **file distinti**, non lo stesso percorso riusato per entrambi i
     * ruoli: l'npm bundlato con Node {@code v24.7.0} rifiuta di caricare lo stesso file sotto due ruoli
     * diversi ("user" e "global"), fallendo con {@code Error: double-loading config "..." as "global",
     * previously loaded as "user"} — osservato il 2026-09-05, indipendentemente dal fatto che il file
     * esista o meno. La vecchia versione con un solo {@code segnaposto} condiviso funzionava con npm
     * bundlati in Node precedenti; questo controllo e' una regressione di npm su cui il codice faceva
     * affidamento, non un problema di permessi.
     */
    private static void isolaConfigNpm(Map<String, String> env) {
        env.put("npm_config_userconfig", getNodeDir().resolve("npmrc-vuoto-user.ini").toString());
        env.put("npm_config_globalconfig", getNodeDir().resolve("npmrc-vuoto-global.ini").toString());
    }

    /**
     * Limite di tempo per {@code npm install}: oltre questo, {@link #avviaWatchdogTimeout} forza la
     * terminazione del processo invece di lasciarlo appeso a tempo indeterminato.
     */
    private static final long TIMEOUT_NPM_INSTALL_MINUTI = 3;

    /**
     * Limite di tempo per gli script Node di {@code Prezzi.java} (scaricamento prezzi/giacenze da CCXT):
     * operazioni delimitate (un simbolo, un intervallo, un exchange) che in condizioni normali finiscono
     * in secondi — il margine è ampio solo per non disturbare una rete semplicemente lenta.
     */
    public static final long TIMEOUT_SCRIPT_PREZZI_MINUTI = 5;

    /**
     * Limite di **inattività** (non di durata totale) per {@link #fetchMovimento}: gli script che vi
     * passano (Binance_Trades, OKX_Bills, OKX_Earn, ...) possono legittimamente durare
     * ore su un account con molto storico, ma restano quasi sempre entro pochi secondi/decine di secondi
     * senza scrivere nulla — ogni retry, backoff o pagina e' preceduto da una riga di log (verificato su
     * {@code Binance_Trades.js}: ogni tentativo fallito logga prima di riprovare, il rate-limit backoff
     * arriva al massimo a 60s; su {@code OKX_Bills.js}: ogni errore logga prima di un'attesa di al più
     * 18s). Un timeout sulla durata *totale* del processo (come per {@code npm install}) ucciderebbe uno
     * scaricamento legittimo di ore; un timeout sull'*inattività* lo lascia proseguire indefinitamente
     * finché continua a produrre output, e interviene solo quando smette del tutto — il sintomo di una
     * singola chiamata di rete rimasta appesa senza mai fallire né rispondere.
     */
    public static final long TIMEOUT_INATTIVITA_FETCH_MOVIMENTO_MINUTI = 10;

    /**
     * Avvia un thread "cane da guardia" che forza la terminazione di {@code process} (via
     * {@link Process#destroyForcibly()}) se non e' ancora terminato dopo {@code timeoutMinuti} minuti,
     * e restituisce un flag che diventa {@code true} solo in quel caso.
     * <p>
     * Senza questo limite {@code process.waitFor()} e le letture bloccanti su stdout/stderr restano
     * appese indefinitamente se la connessione cade a meta' di {@code npm install} — osservato il
     * 2026-09-05: un calo di rete di ~30s ha bloccato l'intera GUI per oltre 4 minuti, perche' questa
     * chiamata avviene dentro la finestra di attesa indeterministica di {@code Download} (vedi
     * {@code MostraProgressAttesa}), che nasconde deliberatamente il pulsante "Interrompi" trattandosi
     * di un'operazione di durata sconosciuta — quindi l'utente non aveva alcun modo di intervenire e ha
     * dovuto terminare il processo dall'esterno. Distruggere il processo chiude i suoi stream, cosa che
     * sblocca anche le {@code readLine()} in corso sul chiamante (tornano a EOF invece di restare ferme).
     * Il thread e' demone: non deve impedire la chiusura della JVM se il processo termina da solo prima
     * dello scadere del timeout.
     */
    public static AtomicBoolean avviaWatchdogTimeout(Process process, long timeoutMinuti) {
        AtomicBoolean scaduto = new AtomicBoolean(false);
        Thread watchdog = new Thread(() -> {
            try {
                if (!process.waitFor(timeoutMinuti, TimeUnit.MINUTES) && process.isAlive()) {
                    System.err.println("[watchdog] nessuna risposta entro " + timeoutMinuti
                            + " minuti, termino il processo");
                    scaduto.set(true);
                    uccidiConDiscendenti(process);
                }
            } catch (InterruptedException ignored) {
            }
        }, "npm-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
        return scaduto;
    }

    /**
     * Termina {@code process} e, ricorsivamente, ogni suo discendente ({@link Process#descendants()}).
     * <p>
     * {@link Process#destroyForcibly()} termina solo il processo diretto: se questo ha a sua volta
     * lanciato un figlio (una shell che esegue un comando, un sotto-processo avviato da npm), quel figlio
     * eredita gli stessi file descriptor di stdout/stderr e li tiene aperti anche dopo la morte del
     * padre — le {@code readLine()} del chiamante restano bloccate fino a quando **il figlio** termina
     * da solo, vanificando lo scopo del watchdog. Verificato con un processo di test: un {@code sh -c
     * "sleep 5; ..."} ucciso senza uccidere anche {@code sleep} teneva la pipe aperta per l'intera durata
     * del figlio (~5s) nonostante il watchdog scattasse dopo 1s; uccidendo anche i discendenti la pipe si
     * chiude regolarmente entro il timeout previsto.
     */
    private static void uccidiConDiscendenti(Process process) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
    }

    /**
     * Come {@link #avviaWatchdogTimeout}, ma basato sull'**inattività** invece che sulla durata totale:
     * termina {@code process} solo se non arriva più alcun output (né su stdout né su stderr) per
     * {@code timeoutMinuti} minuti consecutivi, non se il processo dura a lungo mentre continua a
     * produrne. Il chiamante deve aggiornare {@code ultimaAttivita} (con {@code System.currentTimeMillis()})
     * ad ogni riga letta da **entrambi** gli stream — aggiornarlo da uno solo dei due farebbe scadere il
     * timeout mentre il processo lavora normalmente ma scrive soprattutto sull'altro stream.
     */
    public static AtomicBoolean avviaWatchdogInattivita(Process process, long timeoutMinuti, AtomicLong ultimaAttivita) {
        AtomicBoolean scaduto = new AtomicBoolean(false);
        long timeoutMillis = TimeUnit.MINUTES.toMillis(timeoutMinuti);
        Thread watchdog = new Thread(() -> {
            try {
                while (process.isAlive()) {
                    long inattivoDa = System.currentTimeMillis() - ultimaAttivita.get();
                    if (inattivoDa >= timeoutMillis) {
                        System.err.println("[watchdog] nessun output da " + timeoutMinuti
                                + " minuti, termino il processo");
                        scaduto.set(true);
                        uccidiConDiscendenti(process);
                        return;
                    }
                    Thread.sleep(Math.min(15_000, timeoutMillis - inattivoDa + 100));
                }
            } catch (InterruptedException ignored) {
            }
        }, "script-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
        return scaduto;
    }

    static String versioneCcxtInstallata(Path ccxtDir) {
        Path packageJson = ccxtDir.resolve("package.json");
        if (!Files.exists(packageJson)) return null;
        try {
            String contenuto = Files.readString(packageJson, StandardCharsets.UTF_8);
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("\"version\"\\s*:\\s*\"([^\"]+)\"").matcher(contenuto);
            return m.find() ? m.group(1) : null;
        } catch (IOException e) {
            return null;
        }
    }

 
    
    
    /**
     * Inoltra una riga che npm scrive su stderr. npm usa stderr anche per le comunicazioni che non sono errori
     * ({@code npm notice} per l'aggiornamento disponibile, {@code npm warn}): nella finestra degli errori
     * traevano in inganno, quindi solo le righe {@code npm error} (o senza prefisso riconoscibile, per non
     * perdere un errore) vanno su {@code System.err}. Le altre vanno su {@code System.out}, e finiscono comunque nel log.
     */
    private static void scriviRigaStderrNpm(String riga) {
        String r = riga.trim();
        boolean informativa = r.startsWith("npm notice") || r.startsWith("npm warn");
        if (informativa) System.out.println("[npm] " + riga);
        else System.err.println("[npm-err] " + riga);
    }

    /** @return il percorso dell'eseguibile {@code npm} della distribuzione Node.js gestita da questa classe */
    public static Path getNpmPath() {
        if (NODE_ESTERNO != null) {
            // La radice fornita dal pacchetto e' di sola lettura: un modulo mancante va aggiunto al
            // manifest del pacchetto, non installato a runtime. Meglio un errore parlante qui che un
            // "npm install" che fallisce con "EROFS" tre livelli piu' in basso.
            throw new IllegalStateException("Node fornito dal pacchetto (" + NODE_ESTERNO
                    + "): i moduli npm devono essere inclusi nel pacchetto, non installati a runtime.");
        }
        String os = System.getProperty("os.name").toLowerCase();
        if (os.contains("win")) {
            return CartellaDistribuzioneNode().resolve("npm.cmd");
        } else {
            return CartellaDistribuzioneNode().resolve("bin").resolve("npm");
        }
    }

    
/** @return il percorso dell'eseguibile {@code node} della distribuzione Node.js gestita da questa classe */
public static Path getNodeExePath() {
    String os = System.getProperty("os.name").toLowerCase();
    String nodeExecutable = os.contains("win") ? "node.exe" : "node";

    // Node fornito dal pacchetto (flatpak): prefisso semplice, senza cartella per piattaforma.
    if (NODE_ESTERNO != null) return NODE_ESTERNO.resolve("bin").resolve(nodeExecutable);

    // Supponiamo di avere le distribuzioni in una cartella "nodejs" interna al progetto
    // es. nodejs/node-v18.20.3-win-x64/node.exe oppure nodejs/node-v18.20.3-linux-x64/bin/node
    //La piattaforma (sistema e architettura) la decide una funzione sola, la stessa dello scaricamento (bug M22)
    if (os.contains("win")) {
        return CartellaDistribuzioneNode().resolve("node.exe");
    } else {
        return CartellaDistribuzioneNode().resolve("bin").resolve("node");
    }
}
   
    
    
    /**
     * Estrae l'archivio di Node in {@code targetDir} e torna solo a estrazione finita. Su Linux e macOS {@code tar}
     * veniva avviato senza attenderlo né guardarne l'esito: chi chiamava andava avanti con npm a estrazione in corso
     * (bug M21).
     *
     * @throws IOException se l'estrazione fallisce, non finisce entro dieci minuti o una voce uscirebbe dalla cartella
     */
    private static void extractArchive(Path archive, Path targetDir, String extension) throws IOException {
        Path radice = targetDir.toAbsolutePath().normalize();
        if (extension.equals("zip")) {
            try (ZipInputStream zipIn = new ZipInputStream(new FileInputStream(archive.toFile()))) {
                ZipEntry entry;
                while ((entry = zipIn.getNextEntry()) != null) {
                    Path filePath = radice.resolve(entry.getName()).normalize();
                    if (!filePath.startsWith(radice)) {
                        throw new IOException("Voce dell'archivio fuori dalla cartella di destinazione: " + entry.getName());
                    }
                    if (entry.isDirectory()) {
                        Files.createDirectories(filePath);
                    } else {
                        Files.createDirectories(filePath.getParent());
                        Files.copy(zipIn, filePath, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        } else {
            // Richiede tar + xz nel sistema (presente su Linux/macOS)
            Files.createDirectories(radice);
            Process tar = new ProcessBuilder("tar", "-xf", archive.toString(), "-C", radice.toString())
                    .inheritIO().start();
            try {
                if (!tar.waitFor(10, TimeUnit.MINUTES)) {
                    tar.destroyForcibly();
                    throw new IOException("Estrazione di Node.js non terminata entro dieci minuti");
                }
            } catch (InterruptedException ex) {
                tar.destroyForcibly();
                Thread.currentThread().interrupt();
                throw new IOException("Estrazione di Node.js interrotta", ex);
            }
            if (tar.exitValue() != 0) {
                throw new IOException("Estrazione di Node.js fallita (tar ha restituito " + tar.exitValue() + ")");
            }
        }
    }
    
    
    /**
     * Avvia in background (tramite {@link SwingWorker}) il recupero dei movimenti da un exchange via CCXT
     * ({@link #fetchMovimenti}), mostrando una finestra di progresso indeterminata mentre verifica/installa
     * Node.js e CCXT ed esegue la chiamata.
     * @param exchangeId identificativo CCXT dell'exchange
     * @param apiKey API key dell'account
     * @param secret API secret dell'account
     * @param startDate data di inizio da cui recuperare i movimenti, millisecondi epoch
     * @param Tokens elenco di token (separati da virgola) di cui recuperare esplicitamente i trade
     * @param c componente rispetto a cui centrare la finestra di progresso
     */

    /**
     * Interpreta il valore salvato in {@link #OPZIONE_ANNO_ARCHIVIO_OKX}, riportandolo dentro l'intervallo
     * che ha senso chiedere a OKX.
     *
     * <p>E' tenuto separato dalla lettura del database per poterlo provare senza: e' la parte che decide, e
     * un valore fuori scala qui si tradurrebbe in un elenco di trimestri sbagliato e quindi in richieste
     * sprecate su un endpoint che ne concede pochissime.
     *
     * @param valoreSalvato quanto letto dalle preferenze; vuoto, nullo o non numerico se mai scelto
     * @param annoCorrente anno di riferimento, passato dal chiamante per non dipendere dall'orologio
     * @return l'anno da usare come pavimento, sempre fra {@value #ANNO_MIN_ARCHIVIO_OKX} e {@code annoCorrente}
     */
    static int annoInizioArchivioOKX(String valoreSalvato, int annoCorrente) {
        if (valoreSalvato == null || valoreSalvato.isBlank()) return ANNO_MIN_ARCHIVIO_OKX;
        int anno;
        try {
            anno = Integer.parseInt(valoreSalvato.trim());
        } catch (NumberFormatException e) {
            //Preferenza illeggibile: si torna al comportamento di sistema invece di indovinare
            return ANNO_MIN_ARCHIVIO_OKX;
        }
        if (anno < ANNO_MIN_ARCHIVIO_OKX) return ANNO_MIN_ARCHIVIO_OKX;
        //Un anno nel futuro non lascerebbe alcun trimestre da chiedere: si tratta come "quest'anno"
        if (anno > annoCorrente) return annoCorrente;
        return anno;
    }

    /** @return {@code true} se l'utente ha gia' scelto una volta da che anno partire */
    static boolean annoInizioArchivioOKXGiaScelto() {
        return !DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_ANNO_ARCHIVIO_OKX, "").isBlank();
    }

    /** @return l'anno di partenza dell'archivio scelto dall'utente, o {@value #ANNO_MIN_ARCHIVIO_OKX} */
    static int annoInizioArchivioOKX() {
        return annoInizioArchivioOKX(
                DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_ANNO_ARCHIVIO_OKX, ""),
                java.time.LocalDate.now().getYear());
    }

    /**
     * Dice se di OKX non e' ancora stato importato nulla, cioe' se lo scaricamento in partenza e' il primo.
     *
     * <p>E' la condizione a cui e' legata la domanda sull'anno di partenza dell'archivio: quella scelta ha
     * senso una volta sola, quando non c'e' alcun movimento da cui dedurre da quando cercare. Appena un
     * movimento OKX esiste, la partenza la detta lui e chiedere l'anno non cambierebbe nulla.
     *
     * <p>Guarda i movimenti in memoria e non la tabella degli exchange, perche' e' la stessa fonte da cui
     * {@code GUI_ExchangeAPI} ricava la data proposta: le due letture non possono discordare.
     *
     * @return {@code true} se in archivio non c'e' alcun movimento dell'exchange OKX
     */
    static boolean archivioOKXVuoto() {
        if (Principale.MappaCryptoWallet == null) return true;
        for (String[] Trans : Principale.MappaCryptoWallet.values()) {
            if (Trans != null && Trans.length > 3 && Trans[3] != null
                    && Trans[3].trim().equalsIgnoreCase("OKX")) {
                return false;
            }
        }
        return true;
    }

    /** @return {@code true} se un recupero dell'archivio storico e' rimasto a meta', vedi
     *          {@link #OPZIONE_ARCHIVIO_DA_COMPLETARE_OKX} */
    static boolean archivioOKXDaCompletare() {
        return "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_ARCHIVIO_DA_COMPLETARE_OKX, ""));
    }

    /**
     * L'importazione e' stata abbandonata dopo che l'archivio era gia' stato chiesto: le sue righe sono
     * state buttate via insieme alle altre, quindi <b>nessun</b> trimestre di questa corsa puo' contare
     * come fatto. Si riscrive l'elenco completo di quelli chiesti (meno gli {@code ignorato}, che OKX non
     * copre) e si riaccende il flag che riapre il dialogo dello storico.
     */
    static void ArchivioOKXAbbandonato() {
        trimestriSospesiOKX(ArchivioOKX_SospesiSeAbbandonata);
        archivioOKXDaCompletare(true);
    }

    /** Ricorda se restano trimestri da ritirare, vedi {@link #OPZIONE_ARCHIVIO_DA_COMPLETARE_OKX}. */
    static void archivioOKXDaCompletare(boolean daCompletare) {
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_ARCHIVIO_DA_COMPLETARE_OKX, daCompletare ? "SI" : "NO");
    }

    /**
     * @return i trimestri rimasti indietro all'ultimo tentativo, dal piu' recente al piu' vecchio; lista
     *         vuota se non ce n'e' nessuno. Vedi {@link #OPZIONE_ARCHIVIO_SOSPESI_OKX}
     */
    static List<String> trimestriSospesiOKX() {
        return trimestriSospesiOKX(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_ARCHIVIO_SOSPESI_OKX, ""));
    }

    /**
     * Parte pura di {@link #trimestriSospesiOKX()}, separata per poter essere provata senza database.
     * Le voci che non hanno la forma {@code <anno>Q<n>} vengono ignorate: l'opzione e' testo su un file
     * dell'utente, e una riga sporca non deve trasformarsi in una richiesta assurda a OKX.
     * @param salvato valore grezzo dell'opzione, eventualmente {@code null}
     */
    static List<String> trimestriSospesiOKX(String salvato) {
        List<String> esito = new ArrayList<>();
        if (salvato == null) return esito;
        for (String voce : salvato.split(",")) {
            String t = voce.trim().toUpperCase();
            if (t.matches("\\d{4}Q[1-4]") && !esito.contains(t)) esito.add(t);
        }
        return esito;
    }

    /**
     * Trimestri da ricordare come sospesi se l'importazione arriva in fondo (quelli non arrivati) e se
     * invece viene abbandonata (tutti quelli chiesti, tranne gli {@code ignorato}).
     *
     * <p>Sono due liste e non una perche' il salvataggio <b>non puo' avvenire dentro
     * {@link #ScaricaArchivioOKX}</b>: da li' le righe dell'archivio possono ancora essere buttate via da
     * un'uscita anticipata di {@link #fetchMovimenti} — errore sui rendimenti Earn, INTERROMPI, il
     * cancello finale — e un elenco di sospesi gia' scritto direbbe "arrivato" di un trimestre i cui
     * movimenti non sono mai stati importati. Con l'elenco limitato alla data di partenza (vedi C11)
     * quel trimestre non tornerebbe piu' in nessun elenco: sarebbe perso in silenzio.
     *
     * <p>Sono statiche perche' la classe lo e' tutta e la catena di chiamate e' a un livello solo:
     * {@link #ScaricaArchivioOKX} le riempie, {@link #fetchMovimenti} sceglie quale delle due scrivere.
     */
    static List<String> ArchivioOKX_SospesiSeCompletata = new ArrayList<>();
    /** @see #ArchivioOKX_SospesiSeCompletata */
    static List<String> ArchivioOKX_SospesiSeAbbandonata = new ArrayList<>();

    /** Salva i trimestri rimasti indietro, vedi {@link #OPZIONE_ARCHIVIO_SOSPESI_OKX}. */
    static void trimestriSospesiOKX(List<String> trimestri) {
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_ARCHIVIO_SOSPESI_OKX,
                trimestri == null ? "" : String.join(",", trimestri));
    }

    /**
     * L'elenco dei trimestri da chiedere davvero: quelli coperti dalla data di partenza, piu' quelli
     * rimasti indietro da un tentativo precedente, senza doppioni e ordinati dal piu' recente.
     *
     * <p>I due insiemi rispondono a due domande diverse e vanno tenuti distinti: il primo e' "fin dove
     * arretrare", ed e' limitato dalla partenza dello scaricamento perche' oltre ci sono anni gia' chiusi
     * che non vanno rimessi in gioco; il secondo e' "cosa mi manca di quello che ho gia' chiesto", e non
     * ha nulla a che vedere con la partenza di oggi.
     *
     * @param dal data di partenza dello scaricamento, millisecondi epoch
     * @param adesso istante corrente, millisecondi epoch
     * @param annoMinimo pavimento sull'anno scelto dall'utente
     * @param sospesi trimestri rimasti indietro dall'ultimo tentativo
     */
    static List<String> trimestriDaChiedereOKX(long dal, long adesso, int annoMinimo, List<String> sospesi) {
        List<String> esito = new ArrayList<>(trimestriArchivioOKX(dal, adesso, annoMinimo));
        for (String t : sospesi) if (!esito.contains(t)) esito.add(t);
        //Dal piu' recente al piu' vecchio: e' l'ordine in cui lo script chiede i trimestri, e il primo
        //dell'elenco e' quello che l'utente ottiene per primo.
        esito.sort(java.util.Comparator.reverseOrder());
        return esito;
    }

    /**
     * Chiede da quale anno far partire il recupero dell'archivio storico, e ricorda la scelta.
     *
     * <p>La domanda si fa perche' la richiesta di generazione di un trimestre e' la chiamata piu' limitata di
     * tutta l'integrazione con OKX: chiedere il 2021 a chi ha aperto il conto nel 2025 significa spendere
     * una dozzina di richieste per scaricare trimestri vuoti. Ogni voce dell'elenco riporta quanti trimestri
     * comporta, cosi' il costo della scelta e' visibile mentre la si fa e non dopo.
     *
     * <p>La domanda si fa <b>solo al primo scaricamento</b>, cioe' quando di OKX non c'e' ancora alcun
     * movimento in archivio ({@link #archivioOKXVuoto()}). Dal secondo in poi la partenza e' la data
     * dell'ultimo movimento gia' scaricato, e un pavimento sull'anno non toglierebbe ne' aggiungerebbe
     * alcun trimestre: chiederlo sarebbe una domanda senza effetto.
     *
     * @param owner finestra rispetto a cui centrare il dialogo
     * @param adesso istante di riferimento, millisecondi epoch
     * @return l'anno scelto, oppure {@code -1} se l'utente ha annullato
     */
    static int ChiediAnnoInizioArchivioOKX(java.awt.Window owner, long adesso) {
        int annoCorrente = java.time.Instant.ofEpochMilli(adesso)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate().getYear();
        int annoSalvato = annoInizioArchivioOKX();

        List<String> voci = new ArrayList<>();
        for (int anno = annoCorrente; anno >= ANNO_MIN_ARCHIVIO_OKX; anno--) {
            //Qui la partenza e' volutamente 0, e NON la data dello scaricamento: la domanda del combo e'
            //"prima di quale anno non c'e' niente da cercare", e ogni voce deve mostrare quanto costa
            //quella scelta. Passando la partenza reale, tutti gli anni piu' vecchi mostrerebbero lo
            //stesso numero e la scelta perderebbe senso. Il conteggio dei trimestri che verranno
            //davvero chiesti e' quello del dialogo dello storico, che usa trimestriDaChiedereOKX.
            int quanti = trimestriArchivioOKX(0, adesso, anno).size();
            voci.add(anno + (anno == ANNO_MIN_ARCHIVIO_OKX ? " (tutto lo storico)" : "")
                    + " — " + quanti + (quanti == 1 ? " trimestre" : " trimestri"));
        }
        if (voci.isEmpty()) return ANNO_MIN_ARCHIVIO_OKX;

        String scelta = AppDialog.showComboBoxDialog(owner,
                "Archivio storico OKX",
                "Da quale anno recuperare lo storico?",
                "OKX prepara l'archivio un trimestre per volta, e la richiesta di generazione è "
                + "fortemente limitata: ogni trimestre in meno è tempo risparmiato.\n\n"
                + "Indica l'anno prima del quale non c'è nulla da cercare, tipicamente quello in cui hai "
                + "aperto il conto. I trimestri più recenti di questa scelta vengono comunque scaricati.\n\n"
                + "Più indietro del " + ANNO_MIN_ARCHIVIO_OKX + " non si può andare in ogni caso: l'archivio "
                + "di OKX parte dal 1° febbraio " + ANNO_MIN_ARCHIVIO_OKX + " e prima di allora non ci sono "
                + "dati.\n\nLa domanda viene fatta una volta sola, adesso che di OKX non hai ancora nulla in "
                + "archivio: dai prossimi scaricamenti in poi la partenza è la data dell'ultimo movimento "
                + "già scaricato."
                + (annoSalvato > ANNO_MIN_ARCHIVIO_OKX ? "\n\nScelta attuale: " + annoSalvato + "." : ""),
                "Non cercare nulla prima del:",
                voci.toArray(new String[0]));

        if (scelta == null || scelta.isBlank()) return -1;

        int anno;
        try {
            anno = Integer.parseInt(scelta.trim().substring(0, 4));
        } catch (RuntimeException e) {
            //L'etichetta e' costruita qui sopra, quindi non dovrebbe succedere: se succede si torna al
            //comportamento di sistema invece di far fallire lo scaricamento
            LoggerGC.ScriviErrore(e);
            return ANNO_MIN_ARCHIVIO_OKX;
        }
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_ANNO_ARCHIVIO_OKX, String.valueOf(anno));
        return anno;
    }

    /** Cosa fare quando lo scaricamento OKX partirebbe da più indietro di quanto le API a 3 mesi coprano. */
    public enum SceltaStorico {
        /** Solo lo scaricamento ordinario: i movimenti Trading più vecchi di 3 mesi non arriveranno. */
        PROCEDI,
        /** Scaricamento ordinario più il recupero dall'archivio storico trimestrale del conto Trading. */
        PROCEDI_CON_ARCHIVIO,
        /** L'utente ha rinunciato: non deve partire nulla. */
        ANNULLA
    }

    /**
     * Decide se aprire il dialogo sullo storico OKX. È tenuta separata dal dialogo per poterla provare senza
     * interfaccia: è una condizione a tre ingressi ed è il punto in cui un errore si tradurrebbe o in un
     * modale a ogni scaricamento, o — peggio — in una funzione irraggiungibile proprio a chi serve.
     *
     * <p>Si apre in tre casi:
     * <ul>
     *   <li>lo scaricamento partirebbe da più di {@value #GIORNI_STORICO_OKX} giorni fa, cioè da oltre la
     *       finestra che le API coprono;</li>
     *   <li>oppure la scelta non è <b>mai</b> stata proposta. Senza questo secondo caso resterebbe fuori
     *       proprio chi ha importato solo una parte della propria storia: i suoi movimenti sono recenti,
     *       quindi il primo controllo non scatta, ma il buco dietro resta e non avrebbe alcun modo di
     *       chiedere l'archivio;</li>
     *   <li>oppure l'ultimo recupero dell'archivio è rimasto a metà. È il caso normale — OKX genera i
     *       trimestri con calma — e senza questo terzo ingresso i trimestri rimasti indietro non
     *       sarebbero più raggiungibili: lo scaricamento ordinario porta intanto la partenza a ieri, e
     *       il primo controllo smette di scattare. Vedi
     *       {@link #OPZIONE_ARCHIVIO_DA_COMPLETARE_OKX}.</li>
     * </ul>
     *
     * @param exchangeId exchange in corso; per tutti gli altri il dialogo non si applica
     * @param startDate data da cui partirebbe lo scaricamento, millisecondi epoch
     * @param adesso istante di riferimento, millisecondi epoch
     * @param giaProposto se la scelta è già stata proposta almeno una volta
     * @param archivioDaCompletare se restano trimestri da ritirare da un recupero precedente
     */
    /** L'unico exchange a cui si applica il limite di storico delle API. */
    static boolean isOKX(String exchangeId) {
        return exchangeId != null && exchangeId.trim().equalsIgnoreCase("OKX");
    }

    /**
     * Vero se lo scarico di OKX appena importato ha letto tutto dal punto di partenza a oggi: nessun tratto rimasto indietro per il tetto di
     * pagine, nessuna causale sconosciuta lasciata fuori, e una partenza dentro lo storico delle API o l'archivio trimestrale ritirato per intero.
     */
    static boolean LetturaCompletaOKX(boolean completo, int sconosciute, long startDate, long adesso, boolean conArchivio, boolean archivioIntero) {
        boolean nelloStorico = (adesso - startDate) / (24L * 60 * 60 * 1000) <= GIORNI_STORICO_OKX;
        return completo && sconosciute == 0 && (conArchivio ? archivioIntero : nelloStorico);
    }

    static boolean serveDialogoStoricoOKX(String exchangeId, long startDate, long adesso, boolean giaProposto,
            boolean archivioDaCompletare) {
        if (!isOKX(exchangeId)) return false;
        long giorni = (adesso - startDate) / (24L * 60 * 60 * 1000);
        return giorni > GIORNI_STORICO_OKX || !giaProposto || archivioDaCompletare;
    }

    /**
     * Esito del dialogo sullo storico OKX: cosa fare, e <b>da quando</b>.
     *
     * <p>La data e' sempre quella con cui il dialogo e' stato chiamato — l'ultimo movimento OKX gia'
     * scaricato, o il 1° gennaio 2017 quando di OKX non c'e' ancora nulla. Fino al 04/08/2026 il dialogo
     * permetteva di spostarla indietro a mano; la scelta e' stata tolta perche' una partenza diversa da
     * quella dei dati e' un'informazione che l'utente non ha modo di verificare, mentre l'ultimo movimento
     * e' un fatto. Il campo resta perche' e' cio' che il chiamante usa per partire, e tenerlo qui evita che
     * il dialogo e lo scaricamento possano parlare di due date diverse.
     *
     * @param scelta cosa fare
     * @param startDate data da cui partire, millisecondi epoch
     */
    record EsitoStorico(SceltaStorico scelta, long startDate) { }

    /**
     * Chiede all'utente come procedere quando lo scaricamento OKX dovrebbe partire da una data più vecchia di
     * quanto {@code account/bills-archive} sia in grado di restituire.
     *
     * <p>Il limite riguarda ormai il <b>solo conto Trading</b>: dal 03/08/2026 il Funding passa da
     * {@code asset/bills-history}, che restituisce l'intero storico (verificato: 524 giorni in una sola
     * pagina). Per il Trading esiste invece l'archivio trimestrale, asincrono ma rapido — 105 secondi sui
     * dati reali — che questo dialogo permette di attivare.
     *
     * <p><b>La data di partenza non si sceglie.</b> È sempre quella dell'ultimo movimento OKX già
     * scaricato, o l'inizio dello storico quando di OKX non c'è ancora nulla in archivio: sono le uniche
     * due date che corrispondono a un fatto verificabile. L'unica domanda che resta è l'anno prima del
     * quale non cercare, e viene fatta <b>solo al primo scaricamento</b>, quando non esiste un ultimo
     * movimento da cui partire. Fino al 04/08/2026 questo dialogo aveva due pulsanti in più per
     * modificare a mano data e anno.
     *
     * @param exchangeId exchange su cui si sta per scaricare; per tutti gli altri il controllo non si applica
     * @param startDate data da cui partirebbe lo scaricamento, millisecondi epoch
     * @param c componente rispetto a cui centrare la finestra
     * @return la scelta dell'utente; {@link SceltaStorico#PROCEDI} anche quando il dialogo non serve
     */
    static EsitoStorico SceltaStoricoOKX(String exchangeId, long startDate, Component c) {
        //Per gli altri exchange la risposta e' gia' decisa: si esce prima di leggere le opzioni dal
        //database personale, che per loro non servono (e che nei test puo' non essere aperto).
        if (!isOKX(exchangeId)) return new EsitoStorico(SceltaStorico.PROCEDI, startDate);
        boolean giaProposto = VALORE_ARCHIVIO_PROPOSTO_OKX.equalsIgnoreCase(
                DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_ARCHIVIO_PROPOSTO_OKX, ""));
        boolean daCompletare = archivioOKXDaCompletare();
        if (!serveDialogoStoricoOKX(exchangeId, startDate, System.currentTimeMillis(), giaProposto,
                daCompletare)) {
            return new EsitoStorico(SceltaStorico.PROCEDI, startDate);
        }

        java.awt.Window owner = (c instanceof java.awt.Window w) ? w
                : (c == null ? null : SwingUtilities.getWindowAncestor(c));

        long giorni = (System.currentTimeMillis() - startDate) / (24L * 60 * 60 * 1000);
        //Dev'essere lo stesso elenco che ScaricaArchivioOKX chiedera' davvero, altrimenti il conteggio
        //mostrato nel dialogo direbbe una cosa e lo scaricamento ne farebbe un'altra.
        List<String> trimestri = trimestriDaChiedereOKX(startDate, System.currentTimeMillis(),
                annoInizioArchivioOKX(), trimestriSospesiOKX());

        //Primo scaricamento: non c'è un ultimo movimento da cui partire, quindi la partenza è quella di
        //default e l'anno da cui cercare è una domanda che ha senso porre. È l'unico caso in cui si pone.
        boolean primoScaricamento = archivioOKXVuoto();
        boolean annoGiaScelto = annoInizioArchivioOKXGiaScelto();
        int annoScelto = annoInizioArchivioOKX();
        //Il dialogo si apre per tre motivi diversi (vedi serveDialogoStoricoOKX) e il titolo deve dire
        //quello giusto: con la partenza a ieri, "partirebbe da troppo indietro" sarebbe falso.
        boolean soloDaCompletare = daCompletare && giorni <= GIORNI_STORICO_OKX;
        String titolo;
        if (giorni > GIORNI_STORICO_OKX)  titolo = "Lo scaricamento partirebbe da troppo indietro";
        else if (daCompletare)            titolo = "Restano dei trimestri da ritirare";
        else                              titolo = "Puoi recuperare anche lo storico più vecchio";

        AppDialog.Builder dialogo = AppDialog.builder(owner)
                .windowTitle("Storico OKX oltre il limite delle API")
                .bodyTitle(titolo)
                .showTitleInBody(false)
                .theme()
                .type(AppDialog.DialogType.WARNING)
                .message("")
                .details((soloDaCompletare
                            ? "L'ultimo recupero dell'archivio storico è rimasto a metà: qualche trimestre "
                              + "era ancora in preparazione presso OKX.\n\n"
                            : "")
                        + "Lo scaricamento parte dal "
                        + FunzioniDate.ConvertiDatadaLongAlSecondo(startDate)
                        + (primoScaricamento
                            ? ": di OKX non hai ancora alcun movimento in archivio, quindi si parte "
                              + "dall'inizio dello storico.\n\n"
                            : ", cioè " + giorni + " giorni fa: è la data dell'ultimo movimento OKX già in "
                              + "archivio, e da lì si riparte sempre.\n\n")
                        + "Il conto Funding (depositi, prelievi, giroconti) non ha limiti di finestra: viene "
                          + "scaricato per intero, ma sempre e solo dalla data di partenza in avanti.\n\n"
                        + "Il conto Trading invece torna al massimo gli ultimi 3 mesi. I movimenti più vecchi si "
                        + "recuperano dall'archivio storico di OKX, che li fornisce un trimestre alla volta: "
                        + "servono " + trimestri.size() + " trimestri per coprire tutto lo storico"
                        + (annoGiaScelto
                            ? " dal " + annoScelto + " a oggi, l'anno che hai indicato come inizio. Quelli "
                              + "già scaricati in passato vengono ritirati senza nuove richieste.\n\n"
                            : ", ma potrai restringerli indicando l'anno in cui hai aperto il conto (mai "
                              + "prima del " + ANNO_MIN_ARCHIVIO_OKX + ", da cui parte l'archivio di OKX).\n\n")
                        + "Il programma li chiede tutti insieme e attende fino a 10 minuti, ritirando ogni file "
                        + "appena è pronto; sui dati reali 11 trimestri sono stati generati in 5 minuti. Quello "
                        + "che non fa in tempo non va perso: basta rilanciare lo scaricamento più tardi e viene "
                        + "raccolto senza rifare la richiesta.\n\n"
                        + "Come vuoi procedere?")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("continua", "Solo ultimi 3 mesi")
                        .role(AppDialog.ActionRole.DANGER)
                        .build())
                .action(AppDialog.DialogAction.builder("archivio", "Recupera anche l'archivio")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build());

        AppDialog.DialogResult result = dialogo.showDialog();

        if (result == null) return new EsitoStorico(SceltaStorico.ANNULLA, startDate);

        //Da qui in poi si esce con una risposta: la proposta e' stata fatta e non va rifatta ogni volta
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_ARCHIVIO_PROPOSTO_OKX, VALORE_ARCHIVIO_PROPOSTO_OKX);

        if (result.isAction("archivio")) {
            //L'anno si chiede solo al primo scaricamento e solo a chi l'archivio lo vuole davvero: e' la
            //scelta che determina quante richieste di generazione verranno spese su un endpoint che ne
            //concede poche, e dal secondo scaricamento in poi non avrebbe piu' alcun effetto, perche' la
            //partenza la detta l'ultimo movimento gia' scaricato.
            //Annullare la scelta dell'anno annulla l'intero scaricamento, non solo l'archivio: chi voleva il
            //solo scaricamento ordinario ha il suo pulsante, e ripetere costa un clic.
            if (primoScaricamento
                    && ChiediAnnoInizioArchivioOKX(owner, System.currentTimeMillis()) < 0) {
                return new EsitoStorico(SceltaStorico.ANNULLA, startDate);
            }
            return new EsitoStorico(SceltaStorico.PROCEDI_CON_ARCHIVIO, startDate);
        }
        if (result.isAction("continua")) {
            //"Solo ultimi 3 mesi" e' anche la risposta a un promemoria: chi la sceglie non va richiamato al
            //prossimo scaricamento. Nulla va perso, perche' l'elenco dei trimestri riparte comunque
            //dall'anno scelto e i sospesi si ripresentano appena si chiede di nuovo l'archivio.
            if (daCompletare) archivioOKXDaCompletare(false);
            return new EsitoStorico(SceltaStorico.PROCEDI, startDate);
        }
        return new EsitoStorico(SceltaStorico.ANNULLA, startDate);
    }

    public static Importazioni.Esito fetchMovimentiConBar(String exchangeId, String apiKey, String secret, long startDate,String Tokens,Component c) {
        return fetchMovimentiConBar(exchangeId, apiKey, secret, startDate, Tokens, "", c);
    }

    /**
     * Come {@link #fetchMovimentiConBar(String, String, String, long, String, Component)}, ma con la terza
     * credenziale richiesta da alcuni exchange (la passphrase di OKX, che CCXT chiama {@code password}).
     * @param exchangeId identificativo CCXT dell'exchange
     * @param apiKey API key dell'account
     * @param secret API secret dell'account
     * @param passphrase terza credenziale (passphrase OKX); stringa vuota per gli exchange che non la prevedono
     * @param startDate data di inizio da cui recuperare i movimenti, millisecondi epoch
     * @param Tokens elenco di token (separati da virgola) di cui recuperare esplicitamente i trade
     * @param c componente rispetto a cui centrare la finestra di progresso
     * @return l'esito dello scaricamento da mostrare nel resoconto, oppure {@code null} se l'importazione non
     *         è stata portata a termine (rinuncia dell'utente, interruzione o errore già segnalato)
     */
    public static Importazioni.Esito fetchMovimentiConBar(String exchangeId, String apiKey, String secret, long startDate,String Tokens,String passphrase,Component c) {
             // TODO add your handling code here:
        //CcxtInterop a = new CcxtInterop();

        //L'avviso va dato prima di aprire la finestra di avanzamento: se l'utente rinuncia non deve
        //essere partito nulla, né il download di Node né la chiamata all'exchange.
        final EsitoStorico esitoScelta = SceltaStoricoOKX(exchangeId, startDate, c);
        if (esitoScelta.scelta() == SceltaStorico.ANNULLA) return null;
        //Bitget: movimenti gia' importati da CSV non si deduplicano con quelli dell'API (orari diversi)
        if (Bitget_API.isBitget(exchangeId) && !Bitget_API.ConfermaConMovimentiNonDaAPI(c)) return null;
        final boolean conArchivio = (esitoScelta.scelta() == SceltaStorico.PROCEDI_CON_ARCHIVIO);
        //L'utente può aver spostato indietro la data nel dialogo: da qui in poi vale la sua.
        final long dataInizio = esitoScelta.startDate();

        //L'esito viene raccolto qui dal thread in background e letto solo quando la finestra di progresso
        //(modale) si è chiusa, cioè quando lo scaricamento è finito: il resoconto lo mostra il chiamante,
        //così più exchange scaricati di seguito possono confluire in un'unica finestra.
        final Importazioni.Esito Esiti[] = new Importazioni.Esito[1];

        c.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        Download progress = new Download();
        progress.setIndeterminate(true);
        progress.SetLabel("Scaricamento da API in corso...");
        //progress.RipristinaStdout();
        //progress.MostraProgressAttesa("Export in Excel", "Esportazione in corso...");
        progress.setLocationRelativeTo(c);

        // Esegui lo scaricamento in background. EseguiBloccante chiude sempre la finestra e registra nel log
        // anche un'eccezione non prevista (prima il SwingWorker la teneva per se': nessuna traccia, nessun avviso)
        //Da qui in poi INTERROMPI vale per tutta l'operazione, fase di scaricamento prezzi compresa.
        //Lo scope si apre e si chiude QUI, nel proprietario dell'operazione, e non nel costruttore di
        //Download: le finestre di avanzamento si annidano, e legare lo scope alla finestra lascerebbe il
        //conteggio disallineato appena una di esse salta la chiusura. Vedi Interruzione.
        //AttesaConnessione ha lo stesso proprietario e la stessa durata: dentro questo scope una
        //caduta di linea fa aspettare e, se non torna, fa abbandonare lo scarico senza scrivere.
        Interruzione.Apri();
        AttesaConnessione.Apri(progress);
        Throwable errore;
        try {
            errore = progress.EseguiBloccante(() -> {
                try {
                    //Bitget si interroga direttamente da Java (Bitget_API): Node e CCXT non servono
                    if (!Bitget_API.isBitget(exchangeId)) {
                        System.out.println("Verifico Installazione di Node");
                        ensureNodeInstalled();
                        System.out.println("Verifico Installazione di CCXT");
                        installCcxt();
                    }
                    System.out.println("Eseguo la chiamata");

                    Esiti[0] = fetchMovimenti(exchangeId, apiKey, secret, dataInizio, Tokens, passphrase, progress, c, conArchivio);
                } catch (IOException ex) {
                    Logger.getLogger(Principale.class.getName()).log(Level.SEVERE, null, ex);
                } catch (InterruptedException ex) {
                    Logger.getLogger(Principale.class.getName()).log(Level.SEVERE, null, ex);
                }
            });
        } finally {
            AttesaConnessione.Chiudi();
            Interruzione.Chiudi();
            c.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        }
        if (errore != null) {
            //Senza questo avviso l'utente vedrebbe solo "nessun movimento": un guasto non e' un conto vuoto
            Messaggi.Message("Scaricamento non completato",
                    "Si è verificato un errore durante lo scaricamento da " + exchangeId + ".",
                    "<b>" + errore.getClass().getSimpleName() + "</b>: "
                    + String.valueOf(errore.getMessage()).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                    + "<br>Il dettaglio è nel file di log.",
                    AppDialog.DialogType.ERROR, c instanceof java.awt.Window w ? w : javax.swing.SwingUtilities.getWindowAncestor(c));
        }

        return Esiti[0];
    }
    
    

    /**
     * Recupera tramite CCXT (script Node) tutti i movimenti storici di un account exchange e li scrive in
     * {@link Principale#MappaCryptoWallet}. Per {@code "Binance"}: scarica depositi, prelievi, movimenti fiat,
     * conversioni, asset dividend ed earn ({@link #fetchMovimento}), determina i token effettivamente
     * movimentati (giacenza netta diversa da zero, uniti a quelli passati esplicitamente in {@code Tokens} e a
     * quelli forzati manualmente in {@link DatabaseH2#Pers_ExchangeTokens_LeggiTokensExchange}) e infine
     * recupera anche i trade spot per quei token, importando tutto nel database tramite
     * {@link Importazioni#ScriviListaSuMappaCrypto}. L'elaborazione può essere interrotta anticipatamente
     * impostando {@link Principale#InterrompiCiclo} o in presenza di errori Node.js segnalati da {@code progress}.
     * @param exchangeId identificativo CCXT dell'exchange (attualmente gestito solo {@code "Binance"})
     * @param apiKey API key dell'account
     * @param secret API secret dell'account
     * @param startDate data di inizio da cui recuperare i movimenti, millisecondi epoch
     * @param Tokens elenco di token (separati da virgola) di cui recuperare esplicitamente i trade
     * @param passphrase terza credenziale (passphrase OKX); stringa vuota per gli exchange che non la prevedono
     * @param progress finestra di progresso su cui riportare l'avanzamento e verificare interruzione/errori
     * @param c componente parent per gli eventuali dialog di avviso
     * @return l'esito dell'importazione (conteggi e movimenti sconosciuti) da mostrare nel resoconto, oppure
     *         {@code null} se l'elaborazione è stata interrotta o non è arrivata all'importazione
     */
    public static Importazioni.Esito fetchMovimenti(String exchangeId, String apiKey, String secret, long startDate,String Tokens,String passphrase,Download progress,Component c) {
        return fetchMovimenti(exchangeId, apiKey, secret, startDate, Tokens, passphrase, progress, c, false);
    }

    /**
     * Come {@link #fetchMovimenti(String, String, String, long, String, String, Download, Component)}, ma con
     * la possibilità di recuperare anche l'archivio storico trimestrale del conto Trading di OKX.
     *
     * @param conArchivio {@code true} per aggiungere allo scaricamento ordinario il recupero dall'archivio
     *        storico; ignorato per gli exchange diversi da OKX
     * @return l'esito dell'importazione, oppure {@code null} se l'elaborazione è stata interrotta
     */
    public static Importazioni.Esito fetchMovimenti(String exchangeId, String apiKey, String secret, long startDate,String Tokens,String passphrase,Download progress,Component c,boolean conArchivio) {
        //Scaricamento da API: il documento di origine non esiste su disco, va creato. Uno solo per
        //scaricamento, in NDJSON, perché uno "scarico da exchange" non è una chiamata sola: OKX_Bills pagina
        //a 100 record, Binance_Trades gira una volta per token e OKX_Archivio raccoglie fino a 21 trimestri.
        //Un documento per risposta produrrebbe centinaia di file per un solo scaricamento.
        int IdSessione = DocumentiFonte.ApriSessione(exchangeId);
        IdDocumentoSessione = IdSessione;
        Importazioni.DocumentoFonteCorrente = IdSessione;
        Importazioni.Esito Esito;
        try {
            Esito = fetchMovimentiInterno(exchangeId, apiKey, secret, startDate, Tokens, passphrase, progress, c, conArchivio);
        } finally {
            IdDocumentoSessione = 0;
            Importazioni.DocumentoFonteCorrente = 0;
            DocumentiFonte.ChiudiSessione(IdSessione);
        }
        //Uno scaricamento che non aggiunge nulla (nessuna novità, interruzione, errore) butta via il proprio
        //NDJSON: il registro resterebbe altrimenti pieno di documenti a cui nessun movimento fa riferimento.
        //Non quello che ha scartato dei bill perché sconosciuti: e' l'unico posto in cui quei bill esistono
        //ancora, e la data di partenza dei prossimi scaricamenti li ha gia' superati (vedi ScartiImport).
        int Aggiunte = Esito == null ? 0 : Esito.Aggiunte;
        if (Aggiunte > 0 || !ScartiImport.HaScarti(IdSessione)) {
            DocumentiFonte.ChiudiRegistrazione(new DocumentiFonte.Registrazione(IdSessione, true), Aggiunte);
        }
        return Esito;
    }

    /**
     * Avvisa che uno degli script di scaricamento non ha restituito dati e che quindi non si importa nulla.
     * @param exchangeId exchange interrogato
     * @param script nome dello script fallito, per il log
     */
    private static void AvvisoScaricamentoIncompleto(String exchangeId, String script) {
        System.err.println("Errore: lo script " + script + " non ha restituito dati, importazione da " + exchangeId + " annullata");
        Dialoghi.showConfirmDialog(null, "Scaricamento da " + exchangeId + " non completato: una parte dei dati non e' arrivata"
                + " (problema di connessione o risposta non valida).\nNon e' stato importato nulla, riprovare piu' tardi.",
                "Attenzione", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
    }

    /**
     * Dopo un'importazione Binance via API: segnala cosa non è stato letto e confronta le giacenze dell'archivio con i
     * saldi attuali di Binance ({@link GiacenzeExchange#SaldiBinance}). Le API non danno le operazioni dei bot di
     * trading, di margin e futures, i trade spot oltre i due anni ({@link #STORICO_TRADE_BINANCE_GIORNI}) e i
     * pagamenti Pay oltre i 18 mesi: senza questo confronto la giacenza resterebbe
     * sbagliata senza che nulla lo dica. Solo un avviso: non ferma né annulla nulla, e se i saldi non si leggono lo
     * dice e basta. L'utente può chiedere di non rivederlo finché il contenuto resta uguale
     * ({@link #OPZIONE_AVVISO_BINANCE_IGNORATO}): sul suo archivio completo restavano due differenze minime fisse.
     * @param Avvisi le righe di {@link #AvvisiBinanceStaking}
     */
    private static void AvvisoDopoImportBinance(String exchangeId, List<String> Avvisi, Download progress) {
        List<String> Differenze = List.of();
        String SaldiNonLetti = null;
        try {
            progress.SetMessaggioAvanzamento("Confronto con i saldi di " + exchangeId + "...");
            List<String> Problemi = new ArrayList<>();
            Map<String, BigDecimal> Saldi = GiacenzeExchange.SaldiBinance(Problemi);
            if (Saldi == null) SaldiNonLetti = String.join(", ", Problemi);
            else Differenze = GiacenzeExchange.DifferenzeSaldi(
                    GiacenzeExchange.GiacenzeArchivio(GiacenzeExchange.BINANCE, Principale.MappaCryptoWallet.values()), Saldi);
        } catch (RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
            SaldiNonLetti = ex.getMessage();
        }
        for (String a : Avvisi) System.out.println("Binance, " + a);
        for (String d : Differenze) System.out.println("Binance, giacenza diversa: " + d);
        if (Avvisi.isEmpty() && Differenze.isEmpty() && SaldiNonLetti == null) return;
        //In evidenza l'elenco, nei dettagli la spiegazione: tutto in grassetto non si leggeva
        StringBuilder sb = new StringBuilder();
        StringBuilder Dettagli = new StringBuilder();
        if (!Differenze.isEmpty()) {
            sb.append("Giacenze del programma diverse dai saldi attuali di ").append(exchangeId).append(":\n");
            int n = 0;
            for (String d : Differenze) {
                if (++n > 15) {
                    sb.append("... e altre ").append(Differenze.size() - 15).append(" monete (elenco completo nel log)\n");
                    break;
                }
                sb.append(d).append('\n');
            }
            Dettagli.append("Le API di Binance non restituiscono le operazioni dei bot di trading, di margin e futures, i")
              .append(" trade spot più vecchi di circa due anni, né i pagamenti Binance Pay più vecchi di 18 mesi: queste")
              .append(" si trovano solo nel file CSV della cronologia delle transazioni. Possono mancare anche movimenti")
              .append(" precedenti al primo scaricamento. Un token comprato e rivenduto per intero non lascia differenze")
              .append(" nelle giacenze, quindi questo confronto non lo segnala.\n");
        }
        if (SaldiNonLetti != null) {
            sb.append(sb.length() > 0 ? "\n" : "").append("Confronto con i saldi di ").append(exchangeId)
              .append(" non disponibile: ").append(SaldiNonLetti).append('\n');
        }
        if (!Avvisi.isEmpty()) {
            sb.append(sb.length() > 0 ? "\n" : "").append("Non importato:\n");
            for (String a : Avvisi) sb.append(a).append('\n');
            Dettagli.append(Dettagli.length() > 0 ? "\n" : "")
              .append("Gli scaricamenti successivi partono dall'ultimo movimento importato: le operazioni non importate,")
              .append(" se comprese nel periodo di questo scaricamento, non verranno riprese.\n");
        }
        //"Non mostrare piu'" vale per questo contenuto: se le differenze o gli avvisi cambiano anche di poco, ricompare
        String Impronta = ImprontaAvviso(sb.toString());
        if (Impronta.equals(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_AVVISO_BINANCE_IGNORATO))) return;
        try {
            SwingUtilities.invokeAndWait(() -> {
                AppDialog.Builder Dialogo = AppDialog.builder(null)
                        .windowTitle("Binance")
                        .bodyTitle("Controllo dopo l'importazione")
                        .theme()
                        .type(AppDialog.DialogType.WARNING)
                        .message(sb.toString().trim())
                        .primaryAction("ok", "Chiudi")
                        .checkBoxField("Non mostrare più finché questo avviso resta uguale");
                if (Dettagli.length() > 0) Dialogo.details(Dettagli.toString().trim());
                AppDialog.DialogResult Risultato = Dialogo.showDialog();
                if (Risultato.isChecked()) DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_AVVISO_BINANCE_IGNORATO, Impronta);
            });
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (java.lang.reflect.InvocationTargetException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /**
     * Un testo a righe già impaginate come HTML per {@link AppDialog}: caratteri speciali neutralizzati e spazi multipli
     * (rientri e colonne dell'elenco) mantenuti, che l'HTML altrimenti ridurrebbe a uno.
     */
    static String TestoAvvisoComeHtml(String testo) {
        String esc = testo.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        java.util.regex.Matcher mt = java.util.regex.Pattern.compile(" {2,}").matcher(esc);
        StringBuilder sb = new StringBuilder();
        while (mt.find()) mt.appendReplacement(sb, "&nbsp;".repeat(mt.group().length()));
        mt.appendTail(sb);
        return sb.toString();
    }

    /** Opzione personale: impronta dell'ultimo avviso dopo l'import Binance che l'utente ha chiesto di non rivedere. */
    static final String OPZIONE_AVVISO_BINANCE_IGNORATO = "Binance_AvvisoDopoImport_Ignorato";

    /** SHA-256 del testo dell'avviso, in esadecimale: nelle opzioni si conserva l'impronta, non il testo. */
    static String ImprontaAvviso(String Testo) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(Testo.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException ex) {
            return Integer.toHexString(Testo.hashCode());
        }
    }

    /** Id del documento NDJSON dello scaricamento in corso, a cui {@link #fetchMovimento} appende le risposte. */
    private static int IdDocumentoSessione = 0;

    /** Corpo di {@link #fetchMovimenti(String, String, String, long, String, String, Download, Component, boolean)}, eseguito con la sessione di documento già aperta. */
    private static Importazioni.Esito fetchMovimentiInterno(String exchangeId, String apiKey, String secret, long startDate,String Tokens,String passphrase,Download progress,Component c,boolean conArchivio) {
       // Map<String, JsonObject> Mappa_Json = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        List<JsonObject> Jsons = new ArrayList<>();
        final long InizioScarico = System.currentTimeMillis();
        
        //BINACE
        if (exchangeId.equalsIgnoreCase("Binance")) {
            
            //Intanto aggiungo in una lista univoca i tokens
            Set<String> setTokens = new HashSet<>();
            String tokens[]=Tokens.split(",");
            setTokens.addAll(Arrays.asList(tokens));
            
            //0 - RECUPERO TUTTI I TOKEN DI BINANCE CON GIACENZA DIVERSA DA ZERO
            //Recupero la lista dei token con le varie somme e prendo solo quelli che hanno una somma diversa da zero
            //solo su quelli vado a cercare i trades, infatti i token che vanno a zero molto probabilmente non sono stati scambiati oltre le varie conversions
            Map<String, Moneta> QtaCrypto = new TreeMap<>();//nel primo oggetto metto l'ID, come secondo oggetto metto la moneta con tutti i dati
            for (String[] movimento : Principale.MappaCryptoWallet.values()) {
                if (movimento[3].trim().equalsIgnoreCase("Binance")) {
                    Moneta Monete[] = new Moneta[2];//in questo array metto la moneta in entrata e quellain uscita
                    //in paricolare la moneta in uscita nella posizione 0 e quella in entrata nella posizione 1
                    Monete[0] = new Moneta();
                    Monete[1] = new Moneta();
                    Monete[0].Moneta = movimento[8];
                    Monete[0].Tipo = movimento[9];
                    Monete[0].Qta = movimento[10];
                    Monete[1].Moneta = movimento[11];
                    Monete[1].Tipo = movimento[12];
                    Monete[1].Qta = movimento[13];
                    //questo ciclo for serve per recuperare le qta di tutte le monete
                    for (int a = 0; a < 2; a++) {
                        //ANALIZZO MOVIMENTI
                        if (!Monete[a].Moneta.isBlank() && QtaCrypto.get(Monete[a].Moneta + ";" + Monete[a].Tipo) != null) {
                            //Movimento già presente da implementare
                            Moneta M1 = QtaCrypto.get(Monete[a].Moneta + ";" + Monete[a].Tipo);
                            M1.Qta = new BigDecimal(M1.Qta)
                                    .add(new BigDecimal(Monete[a].Qta)).stripTrailingZeros().toPlainString();

                        } else if (!Monete[a].Moneta.isBlank()) {
                            //Movimento Nuovo da inserire
                            Moneta M1 = new Moneta();
                            M1.InserisciValori(Monete[a].Moneta, Monete[a].Qta, "", Monete[a].Tipo);//il campo vuoto sarebbe risevato all'address che non mi serve in questo momento
                            QtaCrypto.put(Monete[a].Moneta + ";" + Monete[a].Tipo, M1);

                        }
                    }
                }
            }           
            //Adesso che ho le qta di tutte le monete le metto quelli che hanno qta zero in una lista separata da virgole e la do in pasto alla funzione che recupera i trades
            for(Moneta m:QtaCrypto.values()){
                if (BG(m.Qta).compareTo(BigDecimal.ZERO)!=0){
                    //Tokens=Tokens+","+m.Moneta;
                    setTokens.add(m.Moneta);
                }
            }
            
            //1 - RECUPERO TUTTI I MOVIMENTI TRANNE I TRADES
            progress.setTitle("Scaricamento dei dati di "+exchangeId+" tramite API");
            String estrazioni[] = new String[]{"depositi", "prelievi", "Binance_MovimentiFiat","Binance_Conversioni","Binance_ConversioniSmall", "Binance_AssetDividend","Binance_EarnFlessibili","Binance_EarnLocked","Binance_Staking"};
            //String estrazioni[] = new String[]{"Binance_StakingSOL"};
            int chiamate=estrazioni.length+1;
            int j=0;
            for (String script : estrazioni) {
                //Interrompo la funzione se ho premuto interrompi o se ho degli errori bloccanti sulla funzione
                if (Principale.InterrompiCiclo||progress.ErroriNodeJS())
                {
                    Dialoghi.showConfirmDialog(null, "Scaricamento da "+exchangeId+" interrotto prima della fine.","Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,null);
                    return null;
                }
                j++;
                progress.SetMessaggioAvanzamento("Comunicazione con endpoint "+j+" di "+chiamate+" in corso...");
                JsonObject json = fetchMovimento(exchangeId, apiKey, secret, startDate, "", script);
                //Ogni script deve rispondere: null e' un guasto (timeout di inattivita', Node o script mancante,
                //JSON illeggibile) che ErroriNodeJS() non vede. Importare il resto lascerebbe un buco che lo
                //scaricamento successivo, partendo dall'ultimo movimento, non colmerebbe piu'.
                if (json == null) {
                    //Con INTERROMPI premuto l'avviso giusto e' quello del giro successivo
                    if (Principale.InterrompiCiclo) continue;
                    AvvisoScaricamentoIncompleto(exchangeId, script);
                    return null;
                }
                Jsons.add(json);
            }


            //2 - RECUPERO I TOKEN COINVOLTI NELLE TRANSAZIONI PER CUI LA LORO SOMMA SIA DIVERSA DA ZERO
            //Adesso che ho scaricato tutti i movimenti recupero la lista dei movimenti nel formato standard di GiacenzeCrypto.
            //Conversione a secco, senza prezzi: qui servono solo le quantita' per scegliere i token dei trades, e i
            //prezzi si scaricano tutti insieme al punto 4 (creaMovimento li cercava uno per riga, un processo Node per
            //ogni prezzo mancante).
            List<String[]> lista = Prezzi.SenzaValorizzare(() -> getListaMovimenti(Jsons, exchangeId));


            //Recupero la lista dei token con le varie somme e prendo solo quelli che hanno una somma diversa da zero
            //solo su quelli vado a cercare i trades, infatti i token che vanno a zero molto probabilmente non sono stati scambiati oltre le varie conversions
            QtaCrypto = new TreeMap<>();//nel primo oggetto metto l'ID, come secondo oggetto metto la moneta con tutti i dati
            for (String[] movimento : lista) {
                Moneta Monete[] = new Moneta[2];//in questo array metto la moneta in entrata e quellain uscita
                //in paricolare la moneta in uscita nella posizione 0 e quella in entrata nella posizione 1
                Monete[0] = new Moneta();
                Monete[1] = new Moneta();
                Monete[0].Moneta = movimento[8];
                Monete[0].Tipo = movimento[9];
                Monete[0].Qta = movimento[10];
                Monete[1].Moneta = movimento[11];
                Monete[1].Tipo = movimento[12];
                Monete[1].Qta = movimento[13];                
                //questo ciclo for serve per recuperare le qta di tutte le monete
                for (int a = 0; a < 2; a++) {
                    //ANALIZZO MOVIMENTI
                    if (!Monete[a].Moneta.isBlank() && QtaCrypto.get(Monete[a].Moneta + ";" + Monete[a].Tipo) != null) {
                        //Movimento già presente da implementare
                        Moneta M1 = QtaCrypto.get(Monete[a].Moneta + ";" + Monete[a].Tipo);
                        M1.Qta = new BigDecimal(M1.Qta)
                                .add(new BigDecimal(Monete[a].Qta)).stripTrailingZeros().toPlainString();

                    } else if (!Monete[a].Moneta.isBlank()) {
                        //Movimento Nuovo da inserire
                        Moneta M1 = new Moneta();
                        M1.InserisciValori(Monete[a].Moneta, Monete[a].Qta, "", Monete[a].Tipo);//il campo vuoto sarebbe risevato all'address che non mi serve in questo momento
                        QtaCrypto.put(Monete[a].Moneta + ";" + Monete[a].Tipo, M1);

                    }
                }
            }
            
            //Adesso che ho le qta di tutte le monete le metto quelli che hanno qta zero in una lista separata da virgole e la do in pasto alla funzione che recupera i trades
            for(Moneta m:QtaCrypto.values()){
                if (BG(m.Qta).compareTo(BigDecimal.ZERO)!=0){
                    setTokens.add(m.Moneta);
                    //Tokens=Tokens+","+m.Moneta;
                }
            }
            //Come ultima cosa aggiungo i token Forzati manualmente alla lista
            List<String> lis=DatabaseH2.Pers_ExchangeTokens_LeggiTokensExchange("Binance");
            for (String l:lis){
                setTokens.add(l);
            }
            
            //Butto tutti i token nella stringa da passare allo script
            String tok="";
            for (String t:setTokens){
                tok=tok+","+t;
            }
            
            //Come ultima cosa aggiungo i token Forzati manualmente alla lista
            
            //3 - RECUPERO I TRADES DEI TOKEN COINVOLTI + QUELLI RICHIESTI IN ORIGINE
            //Importazioni.inserisciListaMovimentisuMappaCryptoWallet(
            //Recuperato la lista di token da richiedere procedo con il recupero dei trades
            j++;
            progress.SetMessaggioAvanzamento("Comunicazione con endpoint "+j+" di "+chiamate+" in corso...");
            JsonObject json = fetchMovimento(exchangeId, apiKey, secret, startDate, tok, "Binance_Trades");
            if (json == null && !Principale.InterrompiCiclo) {
                AvvisoScaricamentoIncompleto(exchangeId, "Binance_Trades");
                return null;
            }
            lista.addAll(Prezzi.SenzaValorizzare(() -> getListaMovimento(json, exchangeId)));
            if (Principale.InterrompiCiclo||progress.ErroriNodeJS())
                {
                    Dialoghi.showConfirmDialog(null, "Scaricamento da "+exchangeId+" interrotto prima della fine.","Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,null);
                    return null;
                }

            //PREZZI: dalle righe a secco si sa quali coppie (moneta, istante) serviranno, e si scaricano a lotti con la
            //stessa fonte che usera' creaMovimento (il nome dell'exchange). Poi la conversione vera, che le trova in
            //cache: il prezzo scelto non cambia, cambia solo quanto costa averlo.
            Prezzi.PreScaricaPrezziSimboli(Prezzi.SimboliDaMovimenti(lista), progress, "import " + exchangeId, exchangeId);
            if (Principale.InterrompiCiclo || Interruzione.Richiesta())
                {
                    Dialoghi.showConfirmDialog(null, "Scaricamento da "+exchangeId+" interrotto prima della fine.","Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,null);
                    return null;
                }
            progress.SetLabel("Importazione in corso...");
            progress.SetMessaggioAvanzamento("Conversione dei movimenti...");
            lista = getListaMovimenti(Jsons, exchangeId);
            lista.addAll(getListaMovimento(json, exchangeId));
            if (Principale.InterrompiCiclo || Interruzione.Richiesta())
                {
                    Dialoghi.showConfirmDialog(null, "Scaricamento da "+exchangeId+" interrotto prima della fine.","Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,null);
                    return null;
                }

            //4 - IMPORTO TUTTO NEL DATABASE
            //Recuperati tutti i movimenti posso procedere all'aggiunta al database vera e propria
            //Se non è andato tutto a buon fine non porto a termine l'importazione
            //Importazioni.inserisciListaMovimentisuMappaCryptoWallet(lista);
            //Come ogni scaricamento API sovrascrive per ID, ma non riporta come doppioni i movimenti che l'archivio ha già da un file CSV
            int risultato[]=Importazioni.ScriviListaSuMappaCryptoRiconciliando(lista);
            if (risultato[0]!=0)
            {
                Principale.TabellaCryptodaAggiornare=true;
            }
            JsonObject Staking = null;
            for (JsonObject Risposta : Jsons) if (Risposta.has("Binance_Staking") && Risposta.get("Binance_Staking").isJsonObject()) Staking = Risposta.getAsJsonObject("Binance_Staking");
            List<String> Avvisi = AvvisiBinanceStaking(Staking);
            long Adesso = System.currentTimeMillis();
            String PayVecchi = AvvisoPayOltreStoricoBinance(startDate, Adesso);
            if (PayVecchi != null) Avvisi.add(0, PayVecchi);
            String TradeVecchi = AvvisoTradeOltreStoricoBinance(startDate, Adesso);
            if (TradeVecchi != null) Avvisi.add(0, TradeVecchi);
            AvvisoDopoImportBinance(exchangeId, Avvisi, progress);
            //Ogni avviso qui è qualcosa che Binance non ha restituito: la lettura non è completa
            if (Avvisi.isEmpty()) ScarichiWallet.Registra(List.of(exchangeId), InizioScarico, risultato[0]);
            //I movimenti da CSV non hanno l'hash dei depositi e dei prelievi: lo storico dei trasferimenti lo ha, e prova la coppia
            Principale_DatiTrasferimento.CompletaDaApi("Binance", exchangeId, apiKey, secret, "", "");
            //ScriviListaSuMappaCrypto non tocca i contatori statici di Importazioni: l'esito va costruito
            //dai valori che restituisce, altrimenti si mostrerebbero i numeri di un'importazione precedente.
            //Il ramo CCXT di Binance non produce causali sconosciute: quello che non sa convertire non lo genera.
            return new Importazioni.Esito(exchangeId, risultato[0]+risultato[1], risultato[0], risultato[1], 0, "");
        }

        //BITGET
        //API fiscale (permesso Tax): i record diventano righe dell'export CSV e passano dalla sua configurazione
        if (Bitget_API.isBitget(exchangeId)) {
            return Bitget_API.Importa(apiKey, secret, passphrase, startDate, progress, c);
        }

        //OKX
        if (exchangeId.equalsIgnoreCase("OKX")) {
            //A differenza di Binance non serve scoprire prima i token movimentati: gli endpoint bills di OKX
            //restituiscono tutti i movimenti senza che sia necessario indicare la coppia scambiata.
            progress.setTitle("Scaricamento dei dati di "+exchangeId+" tramite API");
            progress.SetMessaggioAvanzamento("Comunicazione con OKX in corso...");

            //La tabella dei codici "type" si legge PRIMA di scaricare, e la sua assenza ferma tutto: senza,
            //ogni bill risulterebbe di tipo sconosciuto e l'importazione non porterebbe dentro nulla pur
            //sembrando riuscita. Si carica una volta sola e si passa ai convertitori: la decodifica avviene
            //una volta per bill, e OKX_Bills.js ne consegna fino a 50.000 per conto.
            TipiOKX tipiOKX = TipiOKX.Carica();
            if (tipiOKX == null) {
                Dialoghi.showConfirmDialog(null, MappeCausali.MessaggioMappaNonDisponibile(TipiOKX.NOME),
                        "Attenzione", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                return null;
            }

            //Il dominio regionale di OKX su cui la chiave esiste viene individuato dallo script alla prima
            //esecuzione e poi ricordato: è una proprietà dell'account, non cambia da uno scaricamento all'altro.
            String hostnameOKX = DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_HOSTNAME_OKX);
            if (hostnameOKX == null) hostnameOKX = "";

            //Se una corsa precedente si e' fermata sul tetto di pagine, lo script riparte da li' invece
            //che dal movimento piu' recente: senza, ripercorrerebbe le stesse pagine e ritroverebbe lo
            //stesso muro senza scendere di un movimento. Vedi OPZIONE_RIPRESA_BILLS_OKX.
            Map<String, RipresaOKX> ripreseInSospeso = ripreseOKX(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_RIPRESA_BILLS_OKX, ""));
            if (!ripreseInSospeso.isEmpty()) {
                System.out.println("Scaricamento OKX: riprendo i tratti rimasti indietro -> "+ripreseOKX(ripreseInSospeso));
            }

            JsonObject json = fetchMovimento(exchangeId, apiKey, secret, startDate, "", "OKX_Bills", passphrase, hostnameOKX, ripreseOKX(ripreseInSospeso));

            if (json != null && json.has("okx_hostname")) {
                String riconosciuto = json.get("okx_hostname").getAsString();
                if (!riconosciuto.isBlank() && !riconosciuto.equals(hostnameOKX)) {
                    DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_HOSTNAME_OKX, riconosciuto);
                    System.out.println("Dominio OKX riconosciuto e memorizzato : "+riconosciuto);
                }
                //Il dominio va ripreso anche nella variabile locale, non solo salvato: OKX_Archivio.js non
                //sonda i domini per conto suo (ripiega su www.okx.com) e gli script che seguono in QUESTA
                //stessa esecuzione lo ricevono da qui. Senza, alla prima corsa di un account non-www
                //l'archivio storico falliva tutti i trimestri con 50119 "la chiave API non esiste", e solo
                //la corsa successiva - che rilegge l'opzione dal database - funzionava.
                if (!riconosciuto.isBlank()) hostnameOKX = riconosciuto;
            }

            if (Principale.InterrompiCiclo||progress.ErroriNodeJS()) {
                Dialoghi.showConfirmDialog(null, "Scaricamento da "+exchangeId+" interrotto prima della fine.","Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,null);
                return null;
            }
            if (json == null) {
                Dialoghi.showConfirmDialog(null, "Nessuna risposta da OKX: importazione non eseguita.",
                        "Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,null);
                return null;
            }
            if (json.has("error")) {
                Dialoghi.showConfirmDialog(null, "Errore nella comunicazione con OKX:\n"+json.get("error").getAsString(),
                        "Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,null);
                return null;
            }

            //Le righe dei due conti confluiscono in un'unica lista: il raggruppamento per orario deve poterle
            //vedere insieme, perché le due gambe di uno scambio possono arrivare da conti diversi.
            List<String[]> righe = new ArrayList<>();
            JsonArray fundingBills = json.has("okx_fundingBills") ? json.getAsJsonArray("okx_fundingBills") : new JsonArray();
            JsonArray tradingBills = json.has("okx_tradingBills") ? json.getAsJsonArray("okx_tradingBills") : new JsonArray();
            //Le posizioni a voucher si riconoscono sui bill del Trading (hanno posBal): l'esito serve anche piu' sotto,
            //per togliere dalle righe dell'archivio trimestrale quelle che qui sono gia' state omesse.
            OKXVoucher.Esito voucherOKX = OKXVoucher.Analizza(tradingBills);
            if (voucherOKX.episodiAperti > 0) {
                LoggerGC.logInfo("OKX: " + voucherOKX.episodiAperti + " posizione/i su derivati aperta/e senza chiusura fra i bill scaricati: "
                        + "se usano un voucher, chiusura e accredito arriveranno con uno scaricamento successivo e non verranno abbinati");
            }
            List<String[]> rf = convertOKXBills(fundingBills, "Funding", tipiOKX);
            List<String[]> rt = convertOKXBills(tradingBills, "Trading", tipiOKX, voucherOKX);
            if (rf == null || rt == null) {   //null = interruzione richiesta dall'utente
                Dialoghi.showConfirmDialog(null, "Scaricamento da "+exchangeId+" interrotto prima della fine.","Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,null);
                return null;
            }
            righe.addAll(rf);
            righe.addAll(rt);

            //Archivio storico del conto Trading, solo se richiesto: recupera i trimestri che account/bills-archive
            //non copre. Le due finestre si SOVRAPPONGONO: l'archivio copre il trimestre intero, bills-archive gli
            //ultimi ~3 mesi, quindi le operazioni che cadono in entrambe arrivano due volte. I doppioni vengono
            //tolti subito sotto, da deduplicaBillOKX: non si eliminano da soli piu' avanti nella catena, perche'
            //il consolidamento somma le gambe per moneta e la deduplica per ID che c'e' in Ex_OKX_ImportaDaAPI
            //guarda solo i movimenti gia' salvati, non quelli dello stesso scaricamento.
            //Se da qui in poi l'importazione viene abbandonata, le righe dell'archivio vengono buttate via
            //insieme alle altre, e il flag "restano trimestri da completare" va riacceso: e' l'unica cosa
            //che riapre il dialogo dello storico alla corsa successiva, e senza di esso un utente con
            //movimenti recenti non avrebbe piu' modo di richiedere l'archivio. Non e' uno spreco: i file
            //gia' generati restano pronti su OKX e vengono ritirati senza rispendere una richiesta.
            boolean archivioDaRecuperare = false;
            if (conArchivio) {
                List<String[]> ra = ScaricaArchivioOKX(exchangeId, apiKey, secret, startDate, passphrase,
                        hostnameOKX, progress, tipiOKX);
                if (ra == null) {
                    //null = interruzione dell'utente oppure errore dell'API: in entrambi i casi non si importa
                    //nulla, quindi nessun trimestre di questa corsa conta come fatto.
                    ArchivioOKXAbbandonato();
                    //L'avviso specifico dell'errore l'ha gia' mostrato ScaricaArchivioOKX: qui si parla solo
                    //del caso interruzione, altrimenti l'utente vedrebbe due finestre di seguito.
                    if (Principale.InterrompiCiclo) {
                        Dialoghi.showConfirmDialog(null, "Scaricamento da "+exchangeId+" interrotto prima della fine.","Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,null);
                    }
                    return null;
                }
                //Il CSV dell'archivio non ha posBal e non permette di riconoscere un voucher: le sue righe di una
                //posizione gia' abbinata dai bill (fill e 257) tornerebbero come movimenti veri
                ra.removeIf(r -> voucherOKX.riguarda(r[14]));
                righe.addAll(ra);
                archivioDaRecuperare = true;
            }

            //Si deduplica anche quando l'archivio non e' stato chiesto: costa una scansione su una lista
            //gia' in memoria e non dipende da quale ramo l'ha riempita. Riguarda le sole righe dei bill:
            //i rendimenti Earn qui sotto non ci passano, ma non ne hanno bisogno, perche' il loro ID
            //(EARN-<moneta>-<aaaammgg>) e' uno per moneta e per giornata gia' per costruzione.
            righe = deduplicaBillOKX(righe);

            //I rendimenti dei prodotti Earn non sono nei bill: hanno endpoint propri e vanno chiesti a parte.
            //Si riparte dalla mezzanotte del giorno di startDate, non da startDate: l'aggregazione è per
            //giornata e una giornata va scaricata intera, altrimenti se ne importerebbe solo la coda.
            progress.SetMessaggioAvanzamento("Rendimenti dei prodotti Earn...");
            long inizioGiornata = FunzioniDate.ConvertiDatainLongSecondo(
                    FunzioniDate.ConvertiDatadaLongAlSecondo(startDate).substring(0, 10) + " 00:00:00");
            //Gli accrediti sono orari: al primo scaricamento, dove startDate è il 2017 di default, si
            //chiederebbero anni di storico un'ora alla volta, si sbatterebbe contro il tetto di pagine e
            //l'utente vedrebbe un avviso di scaricamento incompleto senza potervi rimediare. Ci si ferma
            //quindi allo stesso orizzonte di 3 mesi degli altri endpoint OKX.
            long limiteEarn = System.currentTimeMillis() - 90L * 24 * 60 * 60 * 1000;
            if (inizioGiornata < limiteEarn) {
                System.out.println("Rendimenti Earn: richiesta limitata a 3 mesi, da "
                        + FunzioniDate.ConvertiDatadaLongAlSecondo(limiteEarn));
                inizioGiornata = limiteEarn;
            }
            //Lo storico degli ordini On-chain Earn si scarica tutto solo se c'e' una conversione da abbinare:
            //l'argomento in coda e' lo stesso posto che OKX_Bills.js usa per la ripresa
            String argomentoStaking = ContieneLiquidStaking(righe) ? ARGOMENTO_STORICO_ONCHAIN_COMPLETO : "";
            JsonObject jsonEarn = fetchMovimento(exchangeId, apiKey, secret, inizioGiornata, "", "OKX_Earn", passphrase, hostnameOKX, argomentoStaking);

            //Interruzione durante i rendimenti Earn: senza questo controllo il ramo "else" qui sotto la
            //scambiava per un'assenza di rendimenti - jsonEarn e' null tanto quando OKX non risponde quanto
            //quando l'utente ha premuto INTERROMPI e il processo Node e' stato ucciso - e l'importazione
            //proseguiva fino in fondo, scaricando poi i prezzi dei movimenti appena inseriti. Premere
            //INTERROMPI deve fermare tutto, non solo lo script in corso.
            if (Principale.InterrompiCiclo || progress.ErroriNodeJS()) {
                if (archivioDaRecuperare) ArchivioOKXAbbandonato();
                Dialoghi.showConfirmDialog(null, "Scaricamento da "+exchangeId+" interrotto prima della fine.","Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,null);
                return null;
            }
            //Un errore dell'API sui rendimenti ferma l'importazione come tutte le altre chiamate dello stesso
            //scaricamento. jsonEarn e' null solo in caso di guaio: fetchMovimento restituisce null se lo
            //script non parte, se esce con codice diverso da zero o se il JSON porta un "error"; quando
            //semplicemente non ci sono prodotti Earn lo script risponde con savings_lending vuoto.
            //Fino al 13/08/2026 questo caso proseguiva con "Nessun rendimento Earn restituito da OKX",
            //importando i bill e lasciando fuori i rendimenti senza che l'utente lo sapesse.
            if (jsonEarn == null) {
                if (archivioDaRecuperare) ArchivioOKXAbbandonato();
                Dialoghi.showConfirmDialog(null, "Errore nella comunicazione con OKX durante lo scaricamento\n"
                        + "dei rendimenti dei prodotti Earn: importazione non eseguita.\n\n"
                        + "Nel log trovi il dettaglio dell'errore.",
                        "Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,null);
                System.out.println("Nessun rendimento Earn restituito da OKX: importazione interrotta.");
                return null;
            }
            //Gli interessi che lo storico non restituisce piu' sono un calcolo, non un dato dell'exchange: si
            //ricostruiscono solo se l'utente lo ha scelto (OKX_InteressiEarn.OPZIONE_RICOSTRUZIONE)
            boolean interessiCalcolati = "SI".equalsIgnoreCase(
                    DatabaseH2.Pers_Opzioni_Leggi(OKX_InteressiEarn.OPZIONE_RICOSTRUZIONE));
            if (jsonEarn.has("savings_lending") && jsonEarn.get("savings_lending").isJsonArray()) {
                List<String[]> re = convertOKXEarn(jsonEarn.getAsJsonArray("savings_lending"));
                if (re == null) {
                    if (archivioDaRecuperare) ArchivioOKXAbbandonato();
                    Dialoghi.showConfirmDialog(null, "Scaricamento da "+exchangeId+" interrotto prima della fine.","Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,null);
                    return null;
                }
                //Il giorno piu' vecchio di una finestra tagliata dal limite di un mese arriva a meta': lo
                //completa la ricostruzione qui sotto, se e' attiva. Senza, si tiene il dato ufficiale com'e'.
                if (interessiCalcolati) {
                    OKX_InteressiEarn.ScartaPrimoGiornoTroncato(re, inizioGiornata, OKX_InteressiEarn.MoneteRicostruibili(jsonEarn),
                            OKX_InteressiEarn.PrimoRecordLending(jsonEarn));
                } else {
                    String avvisoStorico = OKX_InteressiEarn.TestoAvvisoStoricoCorto(jsonEarn, inizioGiornata);
                    if (!avvisoStorico.isEmpty()) {
                        System.out.println(avvisoStorico);
                        Dialoghi.showConfirmDialog(null, avvisoStorico, "Interessi Simple Earn",
                                JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null);
                    }
                }
                righe.addAll(re);
                if (jsonEarn.has("savings_lending_completo") && !jsonEarn.get("savings_lending_completo").getAsBoolean()) {
                    Dialoghi.showConfirmDialog(null,
                            "Lo scaricamento dei rendimenti Earn non ha coperto tutto il periodo richiesto.\n\n"
                            + "Gli interessi sono accreditati ogni ora e OKX li restituisce cento alla volta, "
                            + "quindi lo storico più vecchio può non essere raggiungibile. Le giornate scaricate "
                            + "sono comunque corrette: nel log trovi da quando partono.",
                            "Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,null);
                }
            } else {
                //Risposta valida ma senza l'array: nessun prodotto Earn sul conto, non c'e' nulla da aggiungere
                System.out.println("Nessun rendimento Earn restituito da OKX.");
            }

            //Interessi Simple Earn dei giorni che lo storico interessi (un mese) non restituisce piu': il totale
            //di ogni periodo si ricava da saldo, sottoscrizioni e riscatti. Vedi OKX_InteressiEarn.
            boolean interessiAncheAnniPassati = "SI".equalsIgnoreCase(
                    DatabaseH2.Pers_Opzioni_Leggi(OKX_InteressiEarn.OPZIONE_ANCHE_ANNI_PASSATI));
            OKX_InteressiEarn.Esito interessiRicostruiti = interessiCalcolati
                    ? OKX_InteressiEarn.Ricostruisci(jsonEarn, righe, Principale.MappaCryptoWallet.values(),
                            interessiAncheAnniPassati, inizioGiornata, System.currentTimeMillis())
                    : new OKX_InteressiEarn.Esito();
            righe.addAll(interessiRicostruiti.righe);
            //Nel log va sempre l'avviso intero. A video la parte che si ripete identica a ogni scaricamento (anni fino
            //al 2025 non registrati, anomalie) si puo' nascondere con "Non mostrare piu'": ricompare se l'elenco cambia.
            //Le righe ricostruite si dichiarano sempre, perche' hanno scritto movimenti.
            String avvisoInteressi = OKX_InteressiEarn.TestoAvviso(interessiRicostruiti);
            if (!avvisoInteressi.isEmpty()) {
                System.out.println(avvisoInteressi);
                String firma = OKX_InteressiEarn.FirmaRipetibile(interessiRicostruiti);
                boolean parteRipetibile = OKX_InteressiEarn.HaParteRipetibile(interessiRicostruiti)
                        && !firma.equals(DatabaseH2.Pers_Opzioni_Leggi(OKX_InteressiEarn.OPZIONE_AVVISO_NASCOSTO));
                String avvisoVideo = OKX_InteressiEarn.TestoAvviso(interessiRicostruiti, parteRipetibile);
                if (!avvisoVideo.isEmpty()) {
                    final boolean conCasella = parteRipetibile;
                    try {
                        Runnable mostra = () -> {
                            AppDialog.Builder dialogo = AppDialog.builder(null)
                                    .windowTitle("Interessi Simple Earn")
                                    .bodyTitle("Interessi Simple Earn")
                                    .theme()
                                    .type(AppDialog.DialogType.INFO)
                                    .bodyWidth(640)
                                    .message(TestoAvvisoComeHtml(avvisoVideo))
                                    .primaryAction("ok", "OK");
                            if (conCasella) {
                                dialogo.checkBoxField("Non mostrare più questo elenco finché non cambia");
                            }
                            AppDialog.DialogResult risultato = dialogo.showDialog();
                            if (conCasella && risultato.isChecked()) {
                                DatabaseH2.Pers_Opzioni_Scrivi(OKX_InteressiEarn.OPZIONE_AVVISO_NASCOSTO, firma);
                            }
                        };
                        //Di norma l'import gira su un thread proprio; sull'EDT invokeAndWait lancerebbe un errore
                        if (SwingUtilities.isEventDispatchThread()) mostra.run(); else SwingUtilities.invokeAndWait(mostra);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    } catch (java.lang.reflect.InvocationTargetException ex) {
                        LoggerGC.ScriviErrore(ex);
                    }
                }
            }

            //La conversione di una posizione On-chain Earn in un token di Liquid Staking (funding type 330)
            //arriva con la sola gamba in entrata: quella in uscita si ricostruisce dallo storico degli ordini.
            JsonArray stakingStorico = jsonEarn.has("staking_storico") && jsonEarn.get("staking_storico").isJsonArray()
                    ? jsonEarn.getAsJsonArray("staking_storico") : null;
            List<String[]> liquidStakingNonAbbinati = AbbinaLiquidStakingOnChain(righe, stakingStorico);
            if (!liquidStakingNonAbbinati.isEmpty()) {
                boolean storicoCompleto = jsonEarn.has("staking_storico_completo")
                        && jsonEarn.get("staking_storico_completo").getAsBoolean();
                Dialoghi.showConfirmDialog(null, TestoAvvisoLiquidStakingNonAbbinati(liquidStakingNonAbbinati, storicoCompleto),
                        "Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,null);
            }

            //Wallet della carta OKX: l'exchange lo alimenta con il bill 325, che non dice l'indirizzo. Lo si
            //ricava dalla blockchain di X Layer (OKX_WalletCarta) e lo si salva, cosi' l'utente non deve cercarlo.
            //Un errore qui non ferma l'importazione: il wallet si riprova al prossimo scaricamento con un 325.
            List<OKX_WalletCarta.Trasferimento> versoCarta = OKX_WalletCarta.TrasferimentiVersoCarta(fundingBills);
            if (!versoCarta.isEmpty()) {
                progress.SetMessaggioAvanzamento("Wallet della carta OKX...");
                OKX_WalletCarta.Esito carta = OKX_WalletCarta.Trova(versoCarta, OKX_WalletCarta.RpcXLayer());
                for (String nota : carta.note()) System.out.println("Wallet carta OKX: " + nota);
                if (carta.indirizzo() != null) {
                    System.out.println("Wallet carta OKX su X Layer: " + carta.indirizzo());
                    if (!carta.indirizzo().equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi(OKX_WalletCarta.OPZIONE_WALLET))) {
                        DatabaseH2.Pers_Opzioni_Scrivi(OKX_WalletCarta.OPZIONE_WALLET, carta.indirizzo());
                        OKX_WalletCarta.Registra(carta.indirizzo());
                        Dialoghi.showConfirmDialog(null, OKX_WalletCarta.TestoAvviso(carta.indirizzo()), "Carta OKX",
                                JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null);
                    }
                }
            }

            //Ultimo cancello prima di toccare la mappa dei movimenti: la conversione dei rendimenti e la
            //deduplica non sono istantanee e l'utente puo' aver premuto INTERROMPI proprio li'. Da qui in
            //poi l'importazione scrive, e dietro le scritture parte lo scaricamento dei prezzi.
            if (Principale.InterrompiCiclo || progress.ErroriNodeJS()) {
                if (archivioDaRecuperare) ArchivioOKXAbbandonato();
                Dialoghi.showConfirmDialog(null, "Scaricamento da "+exchangeId+" interrotto prima della fine.","Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,null);
                return null;
            }

            //Se lo script non è riuscito a scorrere tutto lo storico richiesto NON si importa nulla.
            //
            //Perché si scarta tutto invece di importare quello che è arrivato: la data di partenza di
            //ogni scaricamento è ricavata dall'ultimo movimento OKX già presente (GUI_ExchangeAPI.ScaricaExchange),
            //quindi un'importazione parziale sposterebbe in avanti quella data e i movimenti saltati non
            //verrebbero più richiesti da nessuno: un buco in mezzo allo storico, silenzioso e permanente.
            //Non scrivendo nulla, invece, startDate resta dov'era e la corsa successiva ritenta la stessa
            //finestra: l'interruzione è idempotente. È la stessa scelta già fatta il 13/08/2026 per i
            //rendimenti Earn, che prima proseguivano lasciandoli fuori senza dirlo.
            //
            //okx_completo=false NON è il normale esaurirsi dello storico: le uscite regolari di fetchBills
            //(data di partenza raggiunta, pagina non piena) dichiarano completo=true. Vale false solo per
            //un'anomalia della paginazione o un errore dell'endpoint, ed è per questo che merita di fermare
            //l'importazione. Il caso opposto è savings_lending_completo qui sopra, che avvisa e prosegue
            //perché l'orizzonte di 3 mesi dei rendimenti Earn è un limite noto e non un guasto.
            //
            //Il resoconto delle causali non riconosciute viene prodotto lo stesso, da
            //Ex_OKX_SoloCausaliSconosciute: è l'unico modo in cui i codici type ancora da decodificare
            //vengono alla luce, ed è così che è stato scoperto il type 30 del conto Trading. Si ferma
            //prima del consolidamento, che qui non servirebbe a nessuno e scaricherebbe i prezzi.
            boolean completo = !json.has("okx_completo") || json.get("okx_completo").getAsBoolean();
            //Il tetto di pagine e' l'unica incompletezza da cui si sa ripartire, quindi non blocca:
            //si importa e ci si ricorda dove si era arrivati. Vedi OPZIONE_RIPRESA_BILLS_OKX.
            boolean tettoPagine = soloTettoPagineOKX(json);
            if (!completo && !tettoPagine) {
                //Come ogni altra uscita anticipata di questo blocco: i trimestri di questa corsa non
                //contano come fatti, altrimenti resterebbero irrecuperabili.
                if (archivioDaRecuperare) ArchivioOKXAbbandonato();
                Dialoghi.showConfirmDialog(null,
                        "Lo scaricamento da OKX non è stato completato interamente.\n\n"
                        + "Nessun movimento è stato importato: importarne solo una parte\n"
                        + "lascerebbe un buco nello storico che non verrebbe più colmato.\n\n"
                        + "Riprova più tardi: lo scaricamento riparte dallo stesso punto,\n"
                        + "nulla è andato perduto. Nel log trovi dove si è fermato.",
                        "Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,null);
                System.out.println("Scaricamento OKX incompleto: importazione non eseguita.");
                //Classifica soltanto: nessuna scrittura, ma le causali sconosciute arrivano al resoconto.
                //Con zero causali sconosciute torna null e il resoconto non si apre a vuoto.
                Importazioni.Esito sconosciute = Importazioni.Ex_OKX_SoloCausaliSconosciute(righe, exchangeId);
                if (sconosciute != null) {
                    System.out.println("Causali OKX non mappate:\n"+Importazioni.Sconosciuti());
                }
                return sconosciute;
            }

            Importazioni.Ex_OKX_ImportaDaAPI(righe, progress);
            //Esito reale dei contatori appena valorizzati da Ex_OKX_ImportaDaAPI: va catturato QUI perche'
            //serve anche sul ramo di interruzione qui sotto, non solo sull'uscita riuscita in fondo.
            Importazioni.Esito esitoOKX = Importazioni.Esito.daiContatori(exchangeId);

            //Il consolidamento fa da solo la parte piu' lunga dell'importazione — scarica i prezzi mancanti,
            //un processo Node per quotazione — quindi INTERROMPI puo' arrivare li' dentro. Non si torna piu'
            //null secco:
            //  - se dei movimenti erano gia' stati scritti (Aggiunte>0), l'import NON e' stato annullato —
            //    [41] e' gia' timbrato — e restituire null farebbe scartare da fetchMovimenti il documento
            //    NDJSON a cui quei movimenti puntano (ChiudiRegistrazione con Aggiunte=0 -> Annulla, orfano);
            //  - se non e' stato scritto nulla ma la classificazione aveva gia' trovato codici type ignoti
            //    (Sconosciute>0, la guardia interna di Ex_OKX_ImportaDaAPI scatta dopo Ex_OKX_OrdinaEClassifica),
            //    quei codici vanno comunque nel resoconto, stessa logica del ramo Ex_OKX_SoloCausaliSconosciute.
            //Solo quando non c'e' nulla da riportare (0 e 0) si torna null e il resoconto non si apre a vuoto.
            //In uno scaricamento "tutti gli exchange" un'interruzione spuria fra un exchange e l'altro
            //nascondeva del tutto questo esito (era l'unico modo di vedere il type 328).
            if (Interruzione.Richiesta()) {
                if (archivioDaRecuperare) ArchivioOKXAbbandonato();
                Dialoghi.showConfirmDialog(null, "Scaricamento da "+exchangeId+" interrotto prima della fine.","Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,null);
                return (esitoOKX.Aggiunte > 0 || esitoOKX.Sconosciute > 0) ? esitoOKX : null;
            }
            //I movimenti dell'archivio sono ora in mappa: solo adesso i trimestri arrivati possono
            //smettere di essere sospesi. Scriverlo prima avrebbe dichiarato "fatto" un trimestre le cui
            //righe una delle uscite anticipate qui sopra avrebbe potuto ancora buttare via.
            if (archivioDaRecuperare) {
                trimestriSospesiOKX(ArchivioOKX_SospesiSeCompletata);
                archivioOKXDaCompletare(!ArchivioOKX_SospesiSeCompletata.isEmpty());
            }

            //Stesso momento e stessa ragione dei trimestri sospesi qui sopra: la ripresa si ricorda solo
            //ora che le righe sono in mappa. Scritta prima, un'uscita anticipata avrebbe fatto saltare alla
            //corsa successiva proprio il tratto mai importato, che sarebbe sparito in silenzio.
            //Una mappa vuota cancella l'opzione, ed e' cio' che chiude il buco quando lo scaricamento
            //arriva finalmente in fondo: non serve un ramo apposta.
            ripreseOKX_Salva(ripreseOKX(json));
            if (!completo) {
                System.out.println("Scaricamento OKX fermato dal tetto di pagine, riprendera' da -> "+ripreseOKX(ripreseOKX(json)));
                Dialoghi.showConfirmDialog(null,
                        "Lo scaricamento da OKX ha raggiunto il limite di una singola sessione.\n\n"
                        + "I movimenti recuperati sono stati importati, ma un tratto più vecchio\n"
                        + "manca ancora. Lancia di nuovo lo scaricamento: riprenderà dal punto\n"
                        + "in cui si è fermato.\n\n"
                        + "Finché lo storico non è completo i calcoli sono parziali.",
                        "Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,null);
            }
            if (Importazioni.TrasazioniSconosciute > 0) {
                //I codici bill di OKX non ancora mappati finiscono nel resoconto, ma restano anche a log
                System.out.println("Causali OKX non mappate:\n"+Importazioni.Sconosciuti());
            }
            //I bills di OKX non hanno l'hash dei depositi e dei prelievi: lo storico dei trasferimenti lo ha, e prova la coppia
            Principale_DatiTrasferimento.CompletaDaApi("OKX", exchangeId, apiKey, secret, passphrase, hostnameOKX);
            if (LetturaCompletaOKX(completo, Importazioni.TrasazioniSconosciute, startDate, InizioScarico, archivioDaRecuperare,
                    ArchivioOKX_SospesiSeCompletata.isEmpty())) {
                ScarichiWallet.Registra(List.of(exchangeId), InizioScarico, esitoOKX.Aggiunte);
            }
            //Ex_OKX_ImportaDaAPI azzera e rivalorizza i contatori statici, quindi qui sono suoi di sicuro
            return Importazioni.Esito.daiContatori(exchangeId);
        }

        //Exchange non gestito da questa funzione: nessun resoconto da mostrare
        return null;
    }
    
    /** @param S valore decimale come stringa
     *  @return {@code S} come {@link BigDecimal} */
    public static BigDecimal BG(String S){
        return new BigDecimal(S);
    }

    /**
     * Converte i "bills" grezzi di OKX (l'equivalente API delle righe del CSV) nel formato intermedio a 19
     * campi atteso da {@link Importazioni#Ex_OKX_RaggruppaEConsolida}, così che import da CSV e import da API
     * condividano interamente classificazione e consolidamento.
     *
     * <p><b>Le causali vengono espresse con le stesse etichette testuali del CSV</b> ({@code "Buy"},
     * {@code "Sell"}, {@code "deposit"}, {@code "withdrawal"}), non con i codici numerici di OKX: in questo
     * modo {@link Importazioni#Ex_OKX_MappaCausali} resta l'unica tabella di conversione delle causali OKX.
     *
     * <p>La decodifica dei codici {@code type} è in {@link #causaleBillOKX}. Per il conto Trading
     * {@code Buy}/{@code Sell} si ricavano dal <b>segno di {@code balChg}</b>, senza bisogno del
     * {@code subType}: le due righe di uno swap hanno lo stesso {@code ts} e segni opposti, che è
     * esattamente ciò che il raggruppamento per orario si aspetta. I codici non riconosciuti restano
     * <b>non mappati</b>, con il codice grezzo in causale: finiscono così nel riepilogo dei movimenti
     * sconosciuti già gestito dall'import, che diventa l'elenco esatto dei codici ancora da decodificare.
     * È una scelta deliberata: meglio un movimento segnalato che un movimento classificato male.
     *
     * <p><b>Le commissioni vengono scorporate.</b> Nei bill di OKX {@code balChg} è la variazione <i>netta</i>
     * di saldo, cioè la quantità già decurtata della commissione ({@code balChg = sz + fee}, con {@code fee}
     * negativo; verificato su tutti i bill reali scaricati, dove la fee è sempre addebitata sulla gamba in
     * <b>entrata</b> e sempre nella stessa moneta del bill). Importare direttamente {@code balChg}
     * porterebbe in carico solo il netto, cioè <b>dedurrebbe di fatto la commissione dal costo di carico</b>:
     * per le cripto-attività l'art. 68 c.9-bis del TUIR (e la circolare 30/E del 27/10/23) non lo consente,
     * a differenza di quanto vale per le attività finanziarie con il c.6.
     *
     * <p>Si riporta quindi in {@code [6]} la quantità <b>lorda</b> ({@code balChg - fee}) e la commissione in
     * {@code [11]}/{@code [12]}, da cui {@link Importazioni#Ex_OKX_Consolida} genera un secondo movimento di
     * tipo {@code COMMISSIONI}. Il costo di carico resta così sull'intero importo scambiato e la commissione
     * diventa una cessione a sé stante, con la sua eventuale plusvalenza accessoria.
     *
     * <p>La commissione deve essere elaborata <b>dopo</b> lo scambio, perché cede la moneta che lo scambio ha
     * appena accreditato. Lo garantisce l'ordinamento delle chiavi: {@code Calcoli_PlusvalenzeNew} scorre
     * {@code MappaCryptoWallet.values()}, e la mappa è una {@code TreeMap} con
     * {@code String.CASE_INSENSITIVE_ORDER}. Qui lo scambio ha identificativo {@code OKX$IDE$} e la
     * commissione {@code OKX<billId>C}, e {@code '$'} precede le cifre. Attenzione che il confronto è
     * <b>case-insensitive</b>, quindi confronta i caratteri in minuscolo: è per questo che il suffisso
     * {@code "C"} che {@code creaMovimento} accoda ai movimenti {@code CM} in uscita li porta dopo e non
     * prima ({@code '_'} = 0x5F precede {@code 'c'} = 0x63, mentre precederebbe {@code 'C'} = 0x43 in un
     * confronto sensibile alle maiuscole).
     *
     * <p><b>Il conto di provenienza scritto in {@code [2]} non arriva fino al movimento.</b> Serve alla
     * decodifica dei codici {@code type}, che hanno significati diversi sui due conti, e alla deduplica di
     * {@link #deduplicaBillOKX}, che discrimina su di esso; subito prima del consolidamento
     * {@code Importazioni.Ex_OKX_ImportaDaAPI} lo sostituisce con {@code Importazioni.WALLET_OKX}, perche'
     * Funding e Trading non sono due portafogli distinti (i giroconti fra i due non vengono importati).
     *
     * @param bills array JSON dei bill grezzi restituiti da {@code OKX_Bills.js}, oppure {@code null}
     * @param Wallet nome del conto di provenienza, {@code "Funding"} oppure {@code "Trading"}
     * @return le righe in formato intermedio a 19 campi (non ordinate)
     */
    /**
     * Traduce il codice numerico {@code type} di un bill OKX nella causale testuale corrispondente, cioè
     * nella stessa etichetta che comparirebbe nella colonna "Type"/"Action" dell'export CSV.
     *
     * <p>OKX non pubblica la tabella dei codici in forma consultabile: quelli qui sotto sono stati
     * <b>ricavati per confronto</b> fra i bill scaricati via API e le righe degli export CSV dello stesso
     * periodo (cartella {@code okx/} del dataset di prova), verificando la corrispondenza su data, moneta e
     * importo. I conteggi coincidono esattamente: 29 bill Trading {@code type=1} ↔ 29 righe
     * "Transfer in"/"Transfer out", 22 bill {@code type=12} ↔ 22 righe "Transfer" con azione vuota.
     *
     * <p><b>La tabella non è più nel codice.</b> Dal 20/08/2026 i codici vivono in
     * {@code config/importmappe/OKX_Tipi.json} e sono letti da {@link TipiOKX}, allineati dal repository e
     * modificabili a mano come le mappe causali: un codice nuovo, o una classificazione da correggere, non
     * richiede più una nuova versione del programma. Quella qui sotto è la fotografia del file di default —
     * si aggiorna quando cambia il file, ma è il file a comandare. Resta invece nel codice il ripiego per i
     * codici non elencati, perché è l'unico modo in cui un codice nuovo si fa vedere.
     *
     * <table><caption>Codici riconosciuti</caption>
     * <tr><th>conto</th><th>type</th><th>riga CSV corrispondente</th><th>trattamento</th></tr>
     * <tr><td>Trading</td><td>2</td><td>Spot Buy / Spot Sell</td><td>scambio</td></tr>
     * <tr><td>Trading</td><td>30</td><td>(nessuna, vedi sotto)</td><td>scambio</td></tr>
     * <tr><td>Trading</td><td>1</td><td>Transfer in / Transfer out</td><td>giroconto interno</td></tr>
     * <tr><td>Trading</td><td>12</td><td>Transfer (azione vuota, coppie +/-)</td><td>giroconto interno</td></tr>
     * <tr><td>Funding</td><td>1</td><td>Deposit</td><td>trasferimento crypto</td></tr>
     * <tr><td>Funding</td><td>2</td><td>Withdrawal</td><td>trasferimento crypto</td></tr>
     * <tr><td>Funding</td><td>48</td><td>Received</td><td>trasferimento crypto</td></tr>
     * <tr><td>Funding</td><td>130</td><td>From unified trading account</td><td>giroconto interno</td></tr>
     * <tr><td>Funding</td><td>131</td><td>To unified trading account</td><td>giroconto interno</td></tr>
     * <tr><td>Funding</td><td>75</td><td>Simple Earn subscription</td><td>giroconto interno</td></tr>
     * <tr><td>Funding</td><td>76</td><td>Simple Earn redemption</td><td>giroconto interno</td></tr>
     * <tr><td>Funding</td><td>61</td><td>Convert (conversione rapida)</td><td>scambio</td></tr>
     * <tr><td>Funding</td><td>80 / 82</td><td>On-chain Earn (gia' Flash Deals) sottoscrizione / riscatto</td><td>giroconto interno</td></tr>
     * <tr><td>Funding</td><td>89</td><td>Flash Deals Earnings</td><td>provento</td></tr>
     * <tr><td>Funding</td><td>189</td><td>Mystery box bonus</td><td>provento</td></tr>
     * <tr><td>Funding</td><td>311</td><td>Transfer in from trading account</td><td>giroconto interno</td></tr>
     * <tr><td>Funding</td><td>326 / 327</td><td>Data migration out / in</td><td>giroconto interno</td></tr>
     * <tr><td>Funding</td><td>328</td><td>Staking earnings</td><td>provento</td></tr>
     * <tr><td>Funding</td><td>330</td><td>Liquid Staking swapping</td><td>scambio, vedi {@link #AbbinaLiquidStakingOnChain}</td></tr>
     * </table>
     *
     * <p>Dal 03/08/2026 la tabella non è più ricavata solo per confronto con il CSV: l'endpoint
     * {@code asset/bills-history} restituisce anche il campo {@code notes}, che porta l'etichetta in chiaro
     * del tipo ({@code "Simple Earn subscription"}, {@code "Data migration out"}, …). È da lì che vengono le
     * righe 75 e 326/327 di questa tabella, e per questo i tipi non riconosciuti riportano {@code notes} nella
     * causale: il prossimo codice ignoto arriva già con la propria descrizione, senza bisogno di indagini.
     *
     * <p>Tutti i giroconti interni a OKX sono resi con le etichette {@code "Transfer in"}/{@code "Transfer out"},
     * che {@link Importazioni#Ex_OKX_MappaCausali} associa a {@code NON CONSIDERARE}: sono spostamenti fra
     * conti dello stesso utente e non vengono importati, come già si fa per Binance. Le tre righe della
     * tabella che sono giroconti verso un prodotto Earn ricadono nella stessa categoria per lo stesso motivo.
     *
     * <p><b>Il {@code type} 30 del conto Trading non viene dalla documentazione.</b> OKX non pubblica la
     * tabella dei codici e nessuna fonte consultabile ne dà l'etichetta; è stato riconosciuto il 20/08/2026
     * sui bill segnalati da un utente, dove le righe compaiono a coppie di segno opposto sullo stesso
     * istante, una in cripto e una in EUR, con {@code ordId} valorizzato. È la forma di uno scambio spot,
     * e come tale viene trattato: {@code Buy}/{@code Sell} dal segno di {@code balChg}, esattamente come il
     * {@code type} 2. Non gli si attribuisce un nome ufficiale proprio perché non se ne conosce uno, e il
     * campo {@code notes} di quei bill arriva vuoto.
     *
     * <p>{@code Received} è invece un accredito proveniente da un <b>altro</b> account OKX: è crypto che entra
     * davvero nel wallet, quindi viene trattato come un deposito e non come un giroconto.
     *
     * <p>I codici {@code 326}/{@code 327} compaiono solo a coppie di segno opposto sulla stessa moneta, sullo
     * stesso istante, e non hanno alcuna riga corrispondente nell'export CSV. Il campo {@code notes} li
     * identifica come {@code "Data migration out"} e {@code "Data migration in"}: sono le due gambe della
     * <b>migrazione dei dati fra entità regionali di OKX</b>, non movimenti reali. Restano fra i giroconti
     * interni, cioè non importati, che è il trattamento corretto: le due gambe si compensano esattamente.
     *
     * <p>Come sono stati riconosciuti gli altri codici del Funding, tutti sui dati reali:
     * <ul>
     * <li>{@code 61} — la conversione rapida di OKX ({@code "Convert"}), quella con cui si scambiano due
     *     monete senza passare da un ordine di mercato. Riconosciuta il 04/08/2026: le 12 righe compaiono
     *     sempre a coppie di segno opposto sullo stesso istante, che è esattamente ciò che il raggruppamento
     *     per orario si aspetta da uno scambio. L'etichetta {@code "Convert"} era già una chiave della mappa
     *     causali, usata dall'import del CSV.</li>
     * <li>{@code 75}/{@code 76} — sottoscrizione e riscatto di Simple Earn, cioè spostamenti fra il conto
     *     Funding e il prodotto Earn dello stesso utente. Il 75 viene dal campo {@code notes}.</li>
     * <li>{@code 80}/{@code 82} — sottoscrizione e riscatto dei "Flash Deals", che sono lo stesso meccanismo
     *     di Simple Earn con un altro nome: il capitale esce e rientra identico (lo stesso capitale in USDT esce
     *     e rientra dopo alcuni giorni). È un giroconto; il rendimento arriva a parte con il 89.
     *     Dal 2026 il campo {@code notes} li chiama {@code "On-chain Earn subscription"}: e' lo stesso
     *     meccanismo, il capitale resta dell'utente dentro il prodotto (es. le posizioni "Spark USDC").
     *     Quando OKX chiude la posizione restituendo un'altra moneta non arriva l'82 ma il 330, vedi
     *     {@link #AbbinaLiquidStakingOnChain}.</li>
     * <li>{@code 89} — il rendimento dei Flash Deals, accreditato in una moneta <b>diversa</b> da quella
     *     investita (un importo in MRST a fronte di USDT vincolati). È un provento, non un giroconto, e va
     *     trattato come gli interessi di Simple Earn.</li>
     * <li>{@code 189} — omaggio promozionale ("mystery box"). Entra
     *     davvero nel wallet senza contropartita: come gli altri accrediti gratuiti vale un reward.</li>
     * <li>{@code 311} — l'accredito che arriva dal conto Trading. <b>Non è il 130 con un altro nome</b>: le
     *     due righe di un caso osservato hanno per contropartita esatta — stesso istante, stesso importo di segno
     *     opposto — due righe {@code subType} 290 dell'archivio del conto Trading, vedi
     *     {@link #tipoDaArchivioOKX}.</li>
     * <li>{@code 328} — il rendimento dello staking on-chain (SOL, ETH, …): un accredito senza contropartita,
     *     con il campo {@code notes} valorizzato a {@code "<moneta> Staking earnings"} (segnalato
     *     da uno scaricamento vero). È un provento come il 89: entra nel wallet senza che nulla
     *     esca. L'etichetta emessa è {@code "Staking earnings"} — fissa, senza il prefisso della moneta, che
     *     varia — e {@code OKX.json} la porta a {@code REWARD}.</li>
     * </ul>
     *
     * @param tipo valore del campo {@code type} del bill
     * @param balChg variazione di saldo, usata per ricavare il verso del movimento
     * @param isTrading {@code true} se il bill viene dal conto Trading, {@code false} dal Funding
     * @return la causale testuale, oppure {@code "OKX type <n>"} se il codice non è fra quelli riconosciuti
     */
    static String causaleBillOKX(String tipo, String balChg, boolean isTrading) {
        return causaleBillOKX(tipo, balChg, isTrading, "");
    }

    /**
     * Come {@link #causaleBillOKX(String, String, boolean)}, ma per i codici non riconosciuti riporta anche
     * l'etichetta in chiaro che OKX espone nel campo {@code notes} del bill.
     *
     * <p><b>Comoda ma costosa</b>: rilegge la tabella da disco a ogni chiamata. Va bene per una verifica
     * isolata o per un test; in un ciclo sui bill si usa
     * {@link #causaleBillOKX(TipiOKX, String, String, boolean, String)} con la tabella caricata una volta sola.
     *
     * @param tipo valore del campo {@code type} del bill
     * @param balChg variazione di saldo, usata per ricavare il verso del movimento
     * @param isTrading {@code true} se il bill viene dal conto Trading, {@code false} dal Funding
     * @param notes campo {@code notes} del bill; può essere vuoto o {@code null}
     * @return la causale testuale, oppure {@code "OKX type <n> (<notes>)"} se il codice non è riconosciuto
     */
    static String causaleBillOKX(String tipo, String balChg, boolean isTrading, String notes) {
        return causaleBillOKX(TipiOKX.Carica(), tipo, balChg, isTrading, notes);
    }

    /**
     * Come {@link #causaleBillOKX(String, String, boolean, String)}, con la tabella dei codici già caricata.
     *
     * @param tabella tabella di decodifica, oppure {@code null}: in quel caso ogni codice risulta non
     *                riconosciuto. Non è la via da percorrere — chi importa deve fermarsi prima, vedi
     *                {@link TipiOKX#Carica()} — ma è il ripiego meno dannoso, perché segnala invece di tacere.
     * @param tipo valore del campo {@code type} del bill
     * @param balChg variazione di saldo, usata per ricavare il verso del movimento
     * @param isTrading {@code true} se il bill viene dal conto Trading, {@code false} dal Funding
     * @param notes campo {@code notes} del bill; può essere vuoto o {@code null}
     * @return la causale testuale, oppure {@code "OKX type <n> (<notes>)"} se il codice non è riconosciuto
     */
    static String causaleBillOKX(TipiOKX tabella, String tipo, String balChg, boolean isTrading, String notes) {
        if (tabella == null) {
            String sconosciuto = "OKX type " + tipo;
            if (notes != null && !notes.isBlank()) sconosciuto = sconosciuto + " (" + notes.trim() + ")";
            return sconosciuto;
        }
        return tabella.Causale(tipo, balChg, isTrading, notes);
    }

    /**
     * Converte lo storico degli interessi di OKX Simple Earn ({@code finance/savings/lending-history}) nelle
     * righe in formato intermedio a 19 campi, <b>aggregando per giorno e per moneta</b>.
     *
     * <p>L'aggregazione non è un'ottimizzazione ma una necessità: OKX accredita gli interessi <b>ogni ora</b>
     * (verificato in pratica: un record per moneta per ora, con importi piccolissimi
     * in BTC), il che su tre monete fa circa 72 movimenti al giorno e 26.000 all'anno, ognuno con la propria
     * ricerca prezzo. Sommandoli per giornata restano circa 3 movimenti al giorno: il rendimento imponibile è
     * lo stesso, cambia solo il prezzo usato per convertirlo in euro — uno di fine giornata invece di 24.
     *
     * <p>Il movimento porta la data dell'<b>ultimo</b> accredito della giornata per quella moneta e la causale
     * {@code "Deposit yield"}, che {@link Importazioni#Ex_OKX_MappaCausali} associa già a {@code REWARD}: non
     * nasce quindi nessuna combinazione campo5/campo18/categoria nuova.
     *
     * <p>La <b>giornata in corso viene esclusa</b>, perché è ancora incompleta: verrebbe importata a metà e,
     * essendo l'ID deterministico, la deduplica impedirebbe poi di completarla. Verrà importata per intero
     * allo scaricamento successivo.
     *
     * <p>L'ID originale {@code [14]} è costruito come {@code EARN-<moneta>-<aaaammgg>}: è deterministico, così
     * uno scaricamento ripetuto sullo stesso periodo riconosce le giornate già importate invece di duplicarle.
     *
     * @param lending array JSON dei record restituiti da {@code OKX_Earn.js}, oppure {@code null}
     * @return le righe in formato intermedio a 19 campi, una per giornata e moneta
     */
    public static List<String[]> convertOKXEarn(JsonArray lending) {
        List<String[]> lista = new ArrayList<>();
        if (lending == null) return lista;

        String oggi = FunzioniDate.ConvertiDatadaLongAlSecondo(System.currentTimeMillis()).substring(0, 10);

        //chiave = giorno + moneta, così la somma è per giornata e valuta
        Map<String, BigDecimal> somme = new TreeMap<>();
        Map<String, String> monete = new TreeMap<>();
        Map<String, Long> ultimoTs = new TreeMap<>();
        //I record non hanno un id: moneta+timestamp è l'unica chiave disponibile (sui dati reali è univoca).
        //Serve perché qui si somma, e un record ripetuto dalla paginazione gonfierebbe il totale del giorno
        //senza che nulla se ne accorga.
        Set<String> visti = new HashSet<>();

        for (JsonElement el : lending) {
            if (Principale.InterrompiCiclo) return null;
            JSONObject obj = new JSONObject(el.toString());

            String ccy      = obj.optString("ccy", "");
            String earnings = obj.optString("earnings", "");
            String ts       = obj.optString("ts", "");

            if (ccy.isEmpty() || earnings.isEmpty() || ts.isEmpty()) continue;
            if (!Funzioni.isNumeric(earnings, false) || !Funzioni.isNumeric(ts, false)) continue;
            if (new BigDecimal(earnings).compareTo(BigDecimal.ZERO) == 0) continue;
            if (!visti.add(ccy + "|" + ts)) continue;   //stesso accredito già conteggiato

            long tsLong = Long.parseLong(ts);
            String giorno = FunzioniDate.ConvertiDatadaLongAlSecondo(tsLong).substring(0, 10);
            if (giorno.equals(oggi)) continue;   //giornata ancora in corso: si importa domani, intera

            String chiave = giorno + "|" + ccy;
            somme.merge(chiave, new BigDecimal(earnings), BigDecimal::add);
            monete.put(chiave, ccy);
            ultimoTs.merge(chiave, tsLong, Math::max);
        }

        for (Map.Entry<String, BigDecimal> voce : somme.entrySet()) {
            String chiave = voce.getKey();
            if (voce.getValue().compareTo(BigDecimal.ZERO) == 0) continue;

            String DatoRiga[] = new String[19];
            DatoRiga[0]  = FunzioniDate.ConvertiDatadaLongAlSecondo(ultimoTs.get(chiave));  //Timestamp
            DatoRiga[1]  = "OKX";                                                           //Exchange
            DatoRiga[2]  = "Funding";                                                       //Conto: l'Earn fa capo al Funding
            DatoRiga[3]  = "";                                                              //Categoria: la assegna l'import
            DatoRiga[4]  = "Deposit yield";                                                 //Causale già mappata su REWARD
            DatoRiga[5]  = monete.get(chiave);                                              //Moneta
            DatoRiga[6]  = voce.getValue().stripTrailingZeros().toPlainString();            //Interessi del giorno
            DatoRiga[11] = "";                                                              //Nessuna fee sugli interessi
            DatoRiga[12] = "";
            DatoRiga[14] = "EARN-" + monete.get(chiave) + "-" + chiave.substring(0, 10).replace("-", "");
            DatoRiga[15] = "NO";
            DatoRiga[16] = "";
            Importazioni.RiempiVuotiArray(DatoRiga);
            lista.add(DatoRiga);
        }
        return lista;
    }

    /** Causale del token di Liquid Staking ricevuto quando OKX converte una posizione On-chain Earn (funding {@code type} 330). */
    static final String CAUSALE_LIQUID_STAKING_SWAPPING = "Liquid Staking swapping";

    /**
     * Causale data al {@code type} 330 quando la posizione di origine non si trova. Non e' una chiave di
     * {@code OKX.json}, quindi il movimento finisce fra gli sconosciuti del resoconto invece di entrare come
     * un accredito senza contropartita.
     */
    static final String CAUSALE_LIQUID_STAKING_SENZA_ORIGINE = "Liquid Staking swapping senza posizione On-chain Earn di origine";

    /** Scarto massimo fra il bill 330 e il {@code redeemedTime} dell'ordine On-chain Earn chiuso (sui dati reali: 1 secondo). */
    static final long TOLLERANZA_RISCATTO_ONCHAIN_MS = 60_000L;

    /**
     * Ultimo argomento di {@code OKX_Earn.js} che chiede lo storico degli ordini On-chain Earn per intero invece
     * della sola pagina dei 100 piu' recenti. L'endpoint pagina per ordId in ordine di creazione, mentre
     * l'abbinamento cerca la data di riscatto, quindi non ci si puo' fermare a una data: si scorre fino in fondo.
     */
    static final String ARGOMENTO_STORICO_ONCHAIN_COMPLETO = "stakingCompleto";

    /**
     * @return {@code true} se fra le righe c'e' una conversione in un token di Liquid Staking ancora senza la
     *         gamba in uscita, cioe' se serve lo storico completo degli ordini On-chain Earn
     */
    static boolean ContieneLiquidStaking(List<String[]> righe) {
        if (righe == null) return false;
        for (String[] riga : righe) {
            if (CAUSALE_LIQUID_STAKING_SWAPPING.equals(riga[4]) && !Funzioni.isNegativo(riga[6])) return true;
        }
        return false;
    }

    /**
     * Testo dell'avviso per le conversioni in token di Liquid Staking rimaste senza posizione di origine. Distingue
     * lo storico ordini scaricato per intero (la posizione non c'e' o non torna) da quello interrotto (la posizione
     * puo' stare nella parte mancante), perche' il rimedio non e' lo stesso.
     */
    static String TestoAvvisoLiquidStakingNonAbbinati(List<String[]> nonAbbinati, boolean storicoCompleto) {
        StringBuilder sb = new StringBuilder();
        sb.append("OKX ha convertito delle posizioni On-chain Earn in un token di Liquid Staking,\n")
          .append("ma per questi accrediti non è stata trovata la posizione di origine:\n\n");
        for (String[] riga : nonAbbinati) {
            sb.append("   ").append(riga[0]).append("   ").append(riga[6]).append(" ").append(riga[5]).append("\n");
        }
        sb.append("\n");
        if (storicoCompleto) {
            sb.append("Lo storico degli ordini On-chain Earn è stato scaricato per intero: la posizione\n")
              .append("non c'è oppure il suo capitale non coincide con la quantità ricevuta.\n\n");
        } else {
            sb.append("Lo storico degli ordini On-chain Earn non è stato scaricato fino in fondo (nel log\n")
              .append("trovi il motivo): la posizione può stare nella parte mancante.\n\n");
        }
        sb.append("Questi accrediti non vengono importati, compaiono fra le causali sconosciute del\n")
          .append("resoconto e uno scaricamento successivo non li riprende. Vanno inseriti a mano come\n")
          .append("scambio fra la moneta della posizione e il token ricevuto, altrimenti le giacenze\n")
          .append("restano sbagliate: la moneta della posizione risulta ancora presente e il token manca.");
        return sb.toString();
    }

    /**
     * Ricostruisce la gamba in uscita delle conversioni di una posizione On-chain Earn in un token di Liquid
     * Staking (funding {@code type} 330), che OKX registra con il solo bill in entrata.
     *
     * <p>Un esempio: due posizioni "Spark USDC" da 800 e 100 USDC vengono chiuse da OKX in uno stesso istante e
     * convertite in 900 LYUSDC, accreditati un secondo prima con un bill 330. Il capitale era uscito dal Funding alla sottoscrizione con il {@code type} 80, che e' un giroconto
     * verso il prodotto e non viene considerato: per il programma quegli USDC sono quindi ancora in giacenza.
     * Importare il solo LYUSDC li lascerebbe li' e aggiungerebbe 900 LYUSDC dal nulla. Come per il prodotto
     * ETH Staking (137/138, ETH -> BETH) e' una permuta, e la gamba che manca e' il capitale delle posizioni.
     *
     * <p>Le posizioni si cercano nello storico degli ordini On-chain Earn ({@code staking_storico} di
     * {@code OKX_Earn.js}): quelle chiuse entro {@link #TOLLERANZA_RISCATTO_ONCHAIN_MS} dal bill, in una moneta
     * diversa da quella ricevuta, il cui capitale ({@code investData}) sommato sia <b>esattamente</b> la quantita'
     * ricevuta e tutto nella stessa moneta. Ogni posizione diventa una riga in uscita con l'orario del bill
     * (il raggruppamento dello scambio e' al secondo esatto) e l'ID deterministico {@code ONCHAIN-<ordId>},
     * cosi' uno scaricamento ripetuto produce lo stesso scambio e la deduplica lo riconosce.
     *
     * <p>I rendimenti maturati nella posizione <b>non</b> si leggono da qui: OKX li accredita a parte, nel token
     * ricevuto, con un bill "Liquid Staking earnings" (alcune ore dopo, 3,1 LYUSDC contro
     * 3 USDC di {@code realizedEarnings}), che e' gia' un REWARD. Leggerli anche qui li conterebbe due volte.
     *
     * <p>Non e' l'unica forma del 330. Quando l'utente <b>sottoscrive direttamente</b> un prodotto di Liquid Staking
     * (per esempio SOL in OKSOL, o USDC in LYUSDC) OKX scrive anche la gamba in uscita, un bill 329
     * "Liquid Staking subscription" nello stesso secondo: {@code OKX_Tipi.json} gli da' la stessa etichetta del 330
     * proprio perche' qui sotto venga riconosciuto come uscita gia' presente, e allora non si cerca nessuna posizione.
     * Prima della mappatura del 329 (v1.004) la ricerca falliva e finivano fra gli sconosciuti tutte e due le righe.
     *
     * <p>Lo storico arriva per intero quando fra i bill c'e' un 330 ({@link #ARGOMENTO_STORICO_ONCHAIN_COMPLETO}).
     * Se le posizioni non si trovano il bill riceve {@link #CAUSALE_LIQUID_STAKING_SENZA_ORIGINE}, resta fra gli
     * sconosciuti e viene restituito, perche' il chiamante avvisi l'utente. Se fra i bill c'e' gia' una gamba in
     * uscita con la stessa causale sullo stesso istante non si aggiunge nulla.
     *
     * @param righe righe in formato intermedio a 19 campi; le gambe ricostruite vengono aggiunte in coda e la
     *              causale dei bill non abbinati viene modificata sul posto
     * @param stakingStorico ordini On-chain Earn restituiti da {@code OKX_Earn.js}, oppure {@code null}
     * @return i bill 330 rimasti senza posizione di origine (lista vuota se tutti abbinati)
     */
    static List<String[]> AbbinaLiquidStakingOnChain(List<String[]> righe, JsonArray stakingStorico) {
        List<String[]> nonAbbinati = new ArrayList<>();
        if (righe == null) return nonAbbinati;
        List<String[]> gambeUscita = new ArrayList<>();
        Set<String> ordiniUsati = new HashSet<>();
        for (String[] riga : righe) {
            if (!CAUSALE_LIQUID_STAKING_SWAPPING.equals(riga[4]) || Funzioni.isNegativo(riga[6])) continue;
            boolean uscitaPresente = false;
            for (String[] altra : righe) {
                if (altra != riga && altra[0].equals(riga[0]) && CAUSALE_LIQUID_STAKING_SWAPPING.equals(altra[4])
                        && Funzioni.isNegativo(altra[6])) uscitaPresente = true;
            }
            if (uscitaPresente) continue;
            List<String[]> gambe = GambeUscitaLiquidStaking(riga, stakingStorico, ordiniUsati);
            if (gambe.isEmpty()) {
                System.out.println("OKX: " + riga[0] + " " + riga[6] + " " + riga[5]
                        + " da Liquid Staking senza posizione On-chain Earn di origine nello storico degli ordini");
                riga[4] = CAUSALE_LIQUID_STAKING_SENZA_ORIGINE;
                nonAbbinati.add(riga);
            } else {
                gambeUscita.addAll(gambe);
            }
        }
        righe.addAll(gambeUscita);
        return nonAbbinati;
    }

    /**
     * @return le righe in uscita, una per posizione On-chain Earn chiusa insieme alla conversione descritta da
     *         {@code riga}, oppure una lista vuota se le posizioni non tornano esattamente
     */
    private static List<String[]> GambeUscitaLiquidStaking(String[] riga, JsonArray stakingStorico, Set<String> ordiniUsati) {
        List<String[]> gambe = new ArrayList<>();
        if (stakingStorico == null || !Funzioni.isNumeric(riga[6], false)) return gambe;
        long istante = FunzioniDate.ConvertiDatainLongSecondo(riga[0]);
        BigDecimal ricevuto = new BigDecimal(riga[6]);

        Map<String, BigDecimal> capitalePerOrdine = new LinkedHashMap<>();
        Set<String> monete = new HashSet<>();
        BigDecimal totale = BigDecimal.ZERO;
        for (JsonElement el : stakingStorico) {
            if (!el.isJsonObject()) continue;
            JsonObject ordine = el.getAsJsonObject();
            String ordId = ordine.has("ordId") ? ordine.get("ordId").getAsString() : "";
            String riscatto = ordine.has("redeemedTime") ? ordine.get("redeemedTime").getAsString() : "";
            if (ordId.isEmpty() || ordiniUsati.contains(ordId) || !Funzioni.isNumeric(riscatto, false)) continue;
            if (Math.abs(Long.parseLong(riscatto) - istante) > TOLLERANZA_RISCATTO_ONCHAIN_MS) continue;
            if (!ordine.has("investData") || !ordine.get("investData").isJsonArray()) continue;
            for (JsonElement inv : ordine.getAsJsonArray("investData")) {
                if (!inv.isJsonObject()) continue;
                JsonObject capitale = inv.getAsJsonObject();
                String ccy = capitale.has("ccy") ? capitale.get("ccy").getAsString() : "";
                String amt = capitale.has("amt") ? capitale.get("amt").getAsString() : "";
                if (ccy.isEmpty() || ccy.equalsIgnoreCase(riga[5]) || !Funzioni.isNumeric(amt, false)) continue;
                BigDecimal q = new BigDecimal(amt);
                if (q.signum() <= 0) continue;
                monete.add(ccy.toUpperCase());
                capitalePerOrdine.merge(ordId + "|" + ccy, q, BigDecimal::add);
                totale = totale.add(q);
            }
        }
        if (monete.size() != 1 || totale.compareTo(ricevuto) != 0) return gambe;

        for (Map.Entry<String, BigDecimal> voce : capitalePerOrdine.entrySet()) {
            String[] chiave = voce.getKey().split("\\|", 2);
            ordiniUsati.add(chiave[0]);
            String[] gamba = new String[19];
            gamba[0]  = riga[0];                                                     //Stesso istante del bill: lo scambio si raggruppa al secondo
            gamba[1]  = riga[1];
            gamba[2]  = riga[2];
            gamba[3]  = "";
            gamba[4]  = CAUSALE_LIQUID_STAKING_SWAPPING;
            gamba[5]  = chiave[1];
            gamba[6]  = voce.getValue().negate().stripTrailingZeros().toPlainString();
            gamba[11] = "";
            gamba[12] = "";
            gamba[13] = "";
            gamba[14] = "ONCHAIN-" + chiave[0];                                      //Deterministico: la deduplica lo ritrova
            gamba[15] = "NO";
            gamba[16] = "";
            Importazioni.RiempiVuotiArray(gamba);
            gambe.add(gamba);
        }
        return gambe;
    }

    /**
     * Traduce la coppia {@code instType}/{@code subType} del CSV d'archivio nel codice {@code type} usato dai
     * bill JSON, così che la classificazione resti governata da {@link #causaleBillOKX} e non esista un
     * secondo classificatore da tenere allineato.
     *
     * <p>Il CSV dell'archivio <b>non ha la colonna {@code type}</b>: espone solo {@code subType}, che è un
     * vocabolario diverso. La corrispondenza qui sotto non è dedotta dalla documentazione ma <b>ricavata sui
     * dati</b>: i 112 {@code billId} dell'archivio 2026 Q2 sono tutti presenti anche fra i bill scaricati via
     * API, quindi per ogni riga è stato possibile leggere il {@code type} corrispondente.
     *
     * <p>Anche questa corrispondenza sta in {@code config/importmappe/OKX_Tipi.json} (blocchi
     * {@code archivioInstType} e {@code archivioSubType}) e non nel codice: è la stessa esigenza dei codici
     * {@code type}, perché un {@code subType} mai visto arriva anche da qui e finisce nello stesso riepilogo
     * dei movimenti sconosciuti.
     *
     * <table><caption>Corrispondenza verificata il 03/08/2026, riga 290 aggiunta il 04/08/2026</caption>
     * <tr><th>instType</th><th>subType</th><th>type</th><th>significato</th></tr>
     * <tr><td>SPOT</td><td>1 / 2</td><td>2</td><td>gambe di uno scambio spot</td></tr>
     * <tr><td>-</td><td>11 / 12</td><td>1</td><td>giroconto col conto Funding</td></tr>
     * <tr><td>-</td><td>200 / 202</td><td>12</td><td>giroconto interno</td></tr>
     * <tr><td>-</td><td>290</td><td>1</td><td>uscita verso il conto Funding</td></tr>
     * </table>
     *
     * <p>Il {@code subType} 290 non viene dall'incrocio dei {@code billId} come gli altri — l'archivio è
     * l'unica fonte che lo espone — ma dalla sua contropartita sul conto Funding: le due righe del
     * primo caso osservato (una in ETH e una in BTC) hanno stesso istante e stesso
     * importo di segno opposto rispetto a due bill {@code type=311}, che OKX etichetta "Transfer in from
     * trading account". È quindi l'uscita di un giroconto, e va sul {@code type} 1 come 11/12.
     *
     * <p>Il verso non si ricava dal {@code subType} ma sempre dal segno di {@code balChg}, come già fa
     * {@code causaleBillOKX}: nei dati osservati le righe {@code subType=1} hanno tutte {@code balChg}
     * positivo e quelle {@code subType=2} tutte negativo, quindi le due letture coincidono e quella per segno
     * vale anche per i tipi non spot.
     *
     * @param instType valore della colonna {@code instType} ({@code "SPOT"} oppure {@code "-"})
     * @param subType valore della colonna {@code subType}
     * @return il codice {@code type} corrispondente, oppure stringa vuota se la combinazione è ignota, così
     *         che il movimento finisca fra quelli sconosciuti invece di essere classificato a caso
     */
    /**
     * Recupera dall'archivio storico trimestrale di OKX i movimenti del conto Trading più vecchi dei 3 mesi
     * coperti da {@code account/bills-archive}, e li restituisce già nel formato intermedio a 19 campi.
     *
     * <p>Lo script {@code OKX_Archivio.js} lavora in tre fasi: interroga tutti i trimestri (la lettura costa
     * pochissimo e trova gratis i file già generati in passato), chiede la generazione di <b>tutti</b> quelli
     * mai richiesti, poi attende fino a 10 minuti ritirando ciascun file appena è pronto.
     *
     * <p>Fino al 04/08/2026 ne veniva chiesto <b>uno solo per esecuzione</b>, sulla base del costo che CCXT
     * assegna a quella chiamata. Misurato sul campo, quel limite non è applicato dal server: 15 richieste
     * consecutive sono state tutte accettate e 11 file erano pronti entro 5 minuti. Un rifiuto resta però
     * gestito, perché non è escluso che una soglia più alta esista: al primo "troppe richieste" lo script si
     * ferma, tiene quel che ha ottenuto e lascia il resto alla prossima esecuzione, che ripartirà di lì
     * ritirando gratis quanto nel frattempo è stato generato.
     *
     * <p>L'esito di ciascun trimestre viene riportato all'utente, altrimenti un recupero parziale — che è la
     * norma quando i trimestri sono molti — sarebbe indistinguibile da uno completo.
     *
     * @param exchangeId identificativo CCXT dell'exchange
     * @param apiKey API key dell'account
     * @param secret API secret dell'account
     * @param startDate data di partenza dello scaricamento, millisecondi epoch; <b>limita</b> l'elenco dei
     *                  trimestri, ai quali si aggiungono solo quelli rimasti indietro da un tentativo
     *                  precedente (vedi {@link #trimestriDaChiedereOKX})
     * @param passphrase passphrase di OKX
     * @param hostname dominio regionale già riconosciuto, stringa vuota se ancora ignoto
     * @param progress finestra di progresso su cui riportare l'avanzamento
     * @param tipiOKX tabella di decodifica dei codici {@code type}, già caricata dal chiamante (vedi {@link TipiOKX})
     * @return le righe in formato intermedio a 19 campi, lista vuota se non c'è nulla da recuperare, oppure
     *         {@code null} se l'utente ha interrotto o se una richiesta è andata in errore — in quest'ultimo
     *         caso l'avviso è già stato mostrato qui, e l'intera importazione non deve essere eseguita
     */
    static List<String[]> ScaricaArchivioOKX(String exchangeId, String apiKey, String secret, long startDate,
            String passphrase, String hostname, Download progress, TipiOKX tipiOKX) {

        List<String> sospesi = trimestriSospesiOKX();
        List<String> trimestri = trimestriDaChiedereOKX(startDate, System.currentTimeMillis(),
                annoInizioArchivioOKX(), sospesi);
        //Finche' non si sa come e' finita, l'unica cosa certa e' che quello che c'era prima resta da fare
        ArchivioOKX_SospesiSeCompletata = new ArrayList<>(sospesi);
        ArchivioOKX_SospesiSeAbbandonata = new ArrayList<>(trimestri);
        if (trimestri.isEmpty()) {
            System.out.println("Archivio storico OKX: nessun trimestre da recuperare.");
            //Non c'e' nulla da chiedere: un eventuale sospeso non e' piu' completabile e tenerlo acceso
            //farebbe riaprire il dialogo a ogni scaricamento senza che l'utente possa farci nulla.
            archivioOKXDaCompletare(false);
            trimestriSospesiOKX(new ArrayList<>());
            ArchivioOKX_SospesiSeCompletata = new ArrayList<>();
            ArchivioOKX_SospesiSeAbbandonata = new ArrayList<>();
            return new ArrayList<>();
        }
        if (!sospesi.isEmpty()) {
            System.out.println("Archivio storico OKX, trimestri rimasti indietro dall'ultimo tentativo: "
                    + String.join(", ", sospesi));
        }

        if (progress != null) progress.SetMessaggioAvanzamento("Archivio storico OKX (può richiedere qualche minuto)...");
        System.out.println("Archivio storico OKX, trimestri richiesti: " + String.join(", ", trimestri));

        JsonObject json = fetchMovimento(exchangeId, apiKey, secret, startDate,
                String.join(",", trimestri), "OKX_Archivio", passphrase, hostname);

        if (Principale.InterrompiCiclo) return null;
        if (json == null) {
            //Fino al 13/08/2026 qui si proseguiva importando lo scaricamento ordinario. Un errore su questa
            //chiamata e' pero' un errore dello stesso scaricamento: proseguire significa scrivere movimenti
            //e scaricarne i prezzi mentre una parte della storia e' rimasta fuori. Del ritentare se ne
            //occupa il chiamante, che su ra == null chiama ArchivioOKXAbbandonato().
            Dialoghi.showConfirmDialog(null, "Nessuna risposta da OKX per l'archivio storico.\n\n"
                    + "L'importazione è stata interrotta e non è stato inserito nulla:\n"
                    + "nel log trovi il dettaglio dell'errore. Rilancia lo scaricamento\n"
                    + "quando il problema è risolto.",
                    "Attenzione", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
            return null;
        }

        //Il riepilogo per trimestre è la parte utile del messaggio: dice cosa è entrato e cosa va ritentato.
        StringBuilder riepilogo = new StringBuilder();
        boolean daRitentare = false;
        boolean conErrori = false;
        List<String> rimasti = new ArrayList<>();
        List<String> ignorati = new ArrayList<>();
        if (json.has("okx_periodi") && json.get("okx_periodi").isJsonArray()) {
            for (JsonElement el : json.getAsJsonArray("okx_periodi")) {
                JsonObject p = el.getAsJsonObject();
                String periodo = p.has("periodo") ? p.get("periodo").getAsString() : "?";
                String stato = p.has("stato") ? p.get("stato").getAsString() : "?";
                riepilogo.append("  ").append(periodo).append(" : ").append(stato);
                if (p.has("righe")) riepilogo.append(" (").append(p.get("righe").getAsString()).append(" movimenti)");
                if (p.has("dettaglio")) riepilogo.append(" - ").append(p.get("dettaglio").getAsString());
                riepilogo.append("\n");
                if (!stato.equals("scaricato")) daRitentare = true;
                //"errore" e' l'unico stato che segnala un guaio: "in preparazione" e "da richiedere" sono
                //passaggi normali dell'archivio, che si completa da solo alla corsa successiva.
                if (stato.equals("errore")) conErrori = true;
                //I trimestri non arrivati vanno ricordati per nome: dal 13/08/2026 l'elenco e' limitato
                //alla data di partenza, e senza questa memoria alla corsa successiva — con la partenza
                //ormai recente — non verrebbero piu' chiesti. "ignorato" no: e' un trimestre che OKX non
                //copre, chiederlo di nuovo non servirebbe a niente.
                if (!stato.equals("scaricato") && !stato.equals("ignorato")) rimasti.add(periodo);
                //Un trimestre che OKX non copre non va richiesto di nuovo nemmeno se la corsa viene
                //abbandonata: non c'e' nulla da recuperare li'.
                if (stato.equals("ignorato")) ignorati.add(periodo);
            }
        }
        System.out.println("Archivio storico OKX:\n" + riepilogo);
        ArchivioOKX_SospesiSeCompletata = rimasti;
        ArchivioOKX_SospesiSeAbbandonata.removeAll(ignorati);

        //Con la data di partenza ancorata all'ultimo movimento, questo flag e' l'unica cosa che riporta
        //l'utente dentro il dialogo per ritirare i trimestri rimasti indietro: senza, il prossimo
        //scaricamento partirebbe da ieri e il dialogo non si aprirebbe piu'.
        archivioOKXDaCompletare(daRitentare);

        //Un trimestre andato in errore ferma tutta l'importazione, come ogni altra chiamata fallita di
        //questo scaricamento: i trimestri riusciti non si perdono, perche' i file gia' generati restano
        //pronti sul server di OKX e la corsa successiva li ritira senza rispendere una richiesta.
        if (conErrori) {
            Dialoghi.showConfirmDialog(null,
                    "Archivio storico OKX: una o più richieste hanno dato errore.\n\n" + riepilogo + "\n"
                    + "L'importazione è stata interrotta e non è stato inserito nulla. I trimestri già "
                    + "generati restano pronti su OKX: risolto il problema, rilancia lo scaricamento e "
                    + "verranno ritirati senza rifare la richiesta.",
                    "Archivio storico OKX", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
            return null;
        }

        JsonArray archivio = json.has("okx_archivioBills") ? json.getAsJsonArray("okx_archivioBills") : new JsonArray();
        List<String[]> righe = filtraArchivioOKXPerData(convertOKXArchivio(archivio, tipiOKX), startDate, sospesi);

        if (daRitentare) {
            Dialoghi.showConfirmDialog(null,
                    "Archivio storico OKX: recupero parziale.\n\n" + riepilogo + "\n"
                    + "I trimestri ancora in preparazione vengono generati da OKX anche adesso: rilancia lo "
                    + "scaricamento fra qualche minuto e verranno ritirati senza rifare la richiesta. Quelli "
                    + "eventualmente indicati come «da richiedere» sono rimasti fuori perché OKX ha smesso di "
                    + "accettare richieste: verranno chiesti al prossimo tentativo.",
                    "Archivio storico OKX", JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null);
        }
        return righe;
    }

    /**
     * Scarta dalle righe dell'archivio storico OKX quelle anteriori alla data di partenza dello
     * scaricamento.
     *
     * <p><b>Perche' serve.</b> L'archivio si chiede per <b>trimestri interi</b>, quindi il trimestre che
     * contiene {@code startDate} torna dal suo primo giorno: la coda che precede la partenza copre un
     * periodo gia' importato. Il ramo dei bill ordinari questo filtro ce l'ha ({@code Scripts/OKX_Bills.js},
     * {@code if (ts < startTime) continue}); il ramo dell'archivio no, e si reggeva sulla sola deduplica
     * per ID a valle. Che bastasse era un'illusione: quella deduplica confronta {@code [24]} carattere per
     * carattere, e uno scambio importato prima del 02/04/2026 porta le due gambe unite da {@code _} invece
     * che da {@code -}, quindi non viene riconosciuto e il movimento entra due volte (difetto <b>C12</b>).
     *
     * <p><b>L'eccezione dei trimestri sospesi non e' un dettaglio.</b> Un trimestre rimasto indietro da un
     * tentativo precedente ({@link #OPZIONE_ARCHIVIO_SOSPESI_OKX}) e' di norma <b>anteriore</b> alla
     * partenza, perche' nel frattempo lo scaricamento ordinario ha portato avanti l'ultimo movimento. Un
     * filtro cieco lo svuoterebbe, ma {@code okx_periodi} lo dichiarerebbe comunque {@code scaricato} e la
     * corsa successiva lo toglierebbe dai sospesi: il trimestre diventerebbe irrecuperabile in silenzio,
     * cioe' proprio cio' che i sospesi esistono per evitare.
     *
     * <p>Il confronto e' {@code ts < startDate}, e {@code startDate} e' gia' l'ultimo movimento + 1 s: e'
     * la stessa soglia, con lo stesso verso, del filtro di {@code OKX_Bills.js}. Tenerla identica sulle due
     * strade vale piu' del secondo di margine che entrambe perdono.
     *
     * <p>Una riga con data illeggibile viene <b>tenuta</b>: senza data non si puo' dimostrare che sia gia'
     * stata importata, e scartarla perderebbe un movimento per un dato che manca.
     *
     * @param righe righe in formato intermedio a 19 campi; {@code null} passa attraverso
     * @param startDate data di partenza dello scaricamento, millisecondi epoch
     * @param sospesi trimestri chiesti in recupero, che il filtro non tocca; puo' essere {@code null}
     * @return una nuova lista senza le righe gia' coperte dalla partenza, nello stesso ordine
     */
    static List<String[]> filtraArchivioOKXPerData(List<String[]> righe, long startDate, List<String> sospesi) {
        if (righe == null) return null;
        Set<String> recuperi = new HashSet<>();
        if (sospesi != null) recuperi.addAll(sospesi);

        List<String[]> tenute = new ArrayList<>();
        int scartate = 0;
        for (String[] r : righe) {
            long ts = (r != null && r.length > 0 && r[0] != null && !r[0].isBlank())
                    ? FunzioniDate.ConvertiDatainLongSecondo(r[0]) : 0;
            if (ts <= 0 || ts >= startDate || recuperi.contains(trimestreOKXdiData(ts))) {
                tenute.add(r);
            } else {
                scartate++;
            }
        }

        if (scartate > 0) {
            System.out.println("Archivio storico OKX: " + scartate + " righe scartate perche' anteriori a "
                    + FunzioniDate.ConvertiDatadaLongAlSecondo(startDate) + ", data da cui parte lo scaricamento"
                    + (recuperi.isEmpty() ? "." : " (trimestri in recupero esclusi dal filtro: "
                            + String.join(", ", new TreeSet<>(recuperi)) + ")."));
        }
        return tenute;
    }

    /**
     * Etichetta del trimestre ({@code 2024Q2}) in cui cade un istante, nella stessa forma e nello stesso
     * fuso usati da {@link #trimestriArchivioOKX(long, long, int)} per comporre l'elenco: le due cose si
     * confrontano fra loro in {@link #filtraArchivioOKXPerData}, e derivarle da fusi diversi sposterebbe di
     * trimestre le righe a cavallo del confine.
     *
     * @param ms istante, millisecondi epoch
     * @return l'etichetta del trimestre
     */
    static String trimestreOKXdiData(long ms) {
        java.time.LocalDate d = java.time.Instant.ofEpochMilli(ms)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate();
        return d.getYear() + "Q" + ((d.getMonthValue() - 1) / 3 + 1);
    }

    /**
     * Ricostruisce {@code balChg} a partire da {@code sz}, che nel CSV dell'archivio è il campo pulito,
     * <b>modificando l'oggetto sul posto</b>.
     *
     * <p>Le due fonti riportano lo stesso movimento con precisione diversa: l'API dà
     * {@code balChg = 0.499}, il CSV dà {@code 0.4989999999999999}, cioè lo stesso numero con la
     * sbavatura di un passaggio in virgola mobile. {@code sz} invece coincide esattamente in entrambe
     * ({@code 0.5}), quindi ricalcolare {@code balChg = segno × |sz| + fee} restituisce cifra per
     * cifra il valore dell'API. Senza questo passaggio lo stesso scambio importato dalle due strade
     * darebbe quantità diverse a partire dalla quindicesima cifra: irrilevante per l'imposta, ma è
     * sporcizia che non ha motivo di entrare nei calcoli.
     *
     * <p>La riscrittura avviene solo se {@code sz} è valorizzato e il valore ricostruito coincide con quello
     * dichiarato entro un margine minimo. Nei dati osservati il controllo passa su tutte le righe spot,
     * mentre le righe di giroconto hanno {@code sz} a zero e restano com'erano: se un domani OKX
     * cambiasse il significato di {@code sz}, il controllo se ne accorgerebbe e non toccherebbe nulla.
     *
     * @param o riga dell'archivio, già in forma di bill
     */
    private static void ripulisciBalChgArchivioOKX(JsonObject o) {
        if (!o.has("sz") || !o.has("balChg")) return;
        String sz = o.get("sz").getAsString();
        String balChg = o.get("balChg").getAsString();
        String fee = o.has("fee") ? o.get("fee").getAsString() : "0";
        if (!Funzioni.isNumeric(sz, false) || !Funzioni.isNumeric(balChg, false)) return;
        if (!Funzioni.isNumeric(fee, false)) fee = "0";

        BigDecimal szBD = new BigDecimal(sz);
        if (szBD.compareTo(BigDecimal.ZERO) == 0) return;   //giroconti: sz non valorizzato

        BigDecimal vecchio = new BigDecimal(balChg);
        BigDecimal feeBD = new BigDecimal(fee).abs().negate();
        BigDecimal nuovo = (vecchio.signum() < 0 ? szBD.abs().negate() : szBD.abs()).add(feeBD);

        //Tolleranza relativa: si corregge la sbavatura, non si riscrive un valore diverso
        BigDecimal margine = vecchio.abs().multiply(new BigDecimal("0.000000001")).add(new BigDecimal("1E-18"));
        if (nuovo.subtract(vecchio).abs().compareTo(margine) <= 0) {
            o.addProperty("balChg", nuovo.toPlainString());
        }
    }

    static String tipoDaArchivioOKX(String instType, String subType) {
        return tipoDaArchivioOKX(TipiOKX.Carica(), instType, subType);
    }

    /**
     * Come {@link #tipoDaArchivioOKX(String, String)}, con la tabella dei codici già caricata: è questa la
     * forma da usare nel ciclo sulle righe dell'archivio, la due-parametri rilegge il file a ogni chiamata.
     *
     * @param tabella tabella di decodifica, oppure {@code null} (ogni combinazione risulta ignota)
     * @param instType valore della colonna {@code instType}
     * @param subType valore della colonna {@code subType}
     * @return il codice {@code type} corrispondente, oppure stringa vuota se la combinazione è ignota
     */
    static String tipoDaArchivioOKX(TipiOKX tabella, String instType, String subType) {
        if (tabella == null) return "";
        return tabella.TipoDaArchivio(instType, subType);
    }

    /**
     * Converte le righe del CSV dell'archivio storico ({@code Scripts/OKX_Archivio.js}) nel formato
     * intermedio a 19 campi, riusando integralmente {@link #convertOKXBills}.
     *
     * <p>L'unico adattamento è la sintesi del campo {@code type} tramite {@link #tipoDaArchivioOKX}, assente
     * dal CSV. Tutto il resto — verso, scorporo delle commissioni, causali, ID originale — passa dalla stessa
     * strada dello scaricamento a 3 mesi, ed è questo che fa sì che i movimenti dell'archivio abbiano
     * <b>gli stessi identificativi</b> di quelli già importati via API: i periodi sovrapposti si deduplicano
     * da soli invece di generare doppioni.
     *
     * <p>L'apostrofo iniziale con cui il CSV forza il testo per Excel ({@code '1000000000000000001}) viene
     * tolto anche qui e non solo nello script: è la condizione perché gli ID coincidano, e va garantita nel
     * punto in cui l'ID viene consumato.
     *
     * @param righe array JSON delle righe del CSV, oppure {@code null}
     * @return le righe in formato intermedio a 19 campi
     */
    public static List<String[]> convertOKXArchivio(JsonArray righe) {
        return convertOKXArchivio(righe, TipiOKX.Carica());
    }

    /**
     * Come {@link #convertOKXArchivio(JsonArray)}, con la tabella dei codici già caricata.
     *
     * @param righe array JSON delle righe del CSV, oppure {@code null}
     * @param tabella tabella di decodifica dei codici {@code type}, vedi {@link TipiOKX}
     * @return le righe in formato intermedio a 19 campi
     */
    public static List<String[]> convertOKXArchivio(JsonArray righe, TipiOKX tabella) {
        if (righe == null) return new ArrayList<>();

        JsonArray comeBill = new JsonArray();
        for (JsonElement el : righe) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject().deepCopy();

            String instType = o.has("instType") ? o.get("instType").getAsString() : "";
            String subType  = o.has("subType")  ? o.get("subType").getAsString()  : "";
            String tipo = tipoDaArchivioOKX(tabella, instType, subType);
            //Se la combinazione è ignota si conserva il subType nel codice, così il riepilogo dei movimenti
            //sconosciuti dice esattamente quale valore va decodificato.
            o.addProperty("type", tipo.isEmpty() ? "archivio subType " + subType : tipo);

            if (o.has("billId")) {
                String id = o.get("billId").getAsString();
                if (id.startsWith("'")) o.addProperty("billId", id.substring(1));
            }

            ripulisciBalChgArchivioOKX(o);
            comeBill.add(o);
        }
        return convertOKXBills(comeBill, "Trading", tabella);
    }

    /**
     * Toglie dalle righe grezze a 19 campi i bill che compaiono piu' di una volta, tenendo la prima
     * occorrenza.
     *
     * <p><b>Perche' serve.</b> Lo scaricamento OKX mette insieme finestre temporali che si sovrappongono:
     * {@code account/bills-archive} copre gli ultimi ~3 mesi, mentre l'archivio trimestrale di
     * {@code OKX_Archivio.js} copre il trimestre per intero. Le operazioni che cadono in entrambe arrivano
     * quindi due volte, con lo stesso {@code billId}.
     *
     * <p><b>Perche' va fatto qui e non dopo.</b> {@code Ex_OKX_Consolida} raggruppa le righe per istante e
     * accumula le gambe in {@code TransazioneDefi.MappaToken}, che e' indicizzata per simbolo di moneta e
     * <b>somma le quantita'</b>. Quattro gambe invece di due non producono due scambi identici — che la
     * deduplica per ID a valle potrebbe ancora riconoscere — ma <b>un solo scambio con una gamba
     * raddoppiata</b>, cioe' prezzo unitario dimezzato e costo di carico sbagliato, piu' un deposito o
     * prelievo fantasma con l'avanzo spaiato. Una volta consolidato il danno non e' piu' reversibile:
     * l'unico punto utile e' prima del raggruppamento.
     *
     * <p>Misurato su dati veri: le operazioni duplicate spiegavano esattamente il 100%
     * dello scostamento fra lo scaricamento con archivio e quello senza.
     *
     * <p><b>Chiave.</b> Conto di provenienza ({@code [2]}, {@code "Funding"} o {@code "Trading"}) piu'
     * {@code billId} ({@code [14]}). Il conto entra nella chiave perche' i due endpoint numerano i propri
     * bill in modo indipendente: senza, un'ipotetica collisione fra un bill del Funding e uno del Trading
     * farebbe sparire un movimento vero. Le due fonti che si sovrappongono sono entrambe {@code "Trading"}
     * ({@code convertOKXArchivio} chiama {@code convertOKXBills(..., "Trading")}), quindi la deduplica che
     * serve continua a funzionare.
     *
     * <p>Si tiene la <b>prima</b> occorrenza, cioe' quella dello scaricamento ordinario, che nell'ordine di
     * composizione della lista precede l'archivio. Le due copie sono comunque allineate cifra per cifra,
     * perche' {@code ripulisciBalChgArchivioOKX} riporta il {@code balChg} del CSV d'archivio al valore
     * dell'API.
     *
     * <p>Una riga senza {@code billId} viene <b>sempre tenuta</b>: senza identificativo non c'e' modo di
     * riconoscere un doppione, e scartarla significherebbe perdere un movimento per un dato che manca.
     *
     * @param righe righe in formato intermedio a 19 campi, in ordine di composizione
     * @return una nuova lista senza i bill ripetuti, nello stesso ordine
     */
    static List<String[]> deduplicaBillOKX(List<String[]> righe) {
        List<String[]> uniche = new ArrayList<>();
        Set<String> visti = new HashSet<>();
        int scartate = 0;

        for (String[] r : righe) {
            String billId = (r != null && r.length > 14 && r[14] != null) ? r[14].trim() : "";
            if (billId.isEmpty()) {
                uniche.add(r);
                continue;
            }
            String conto = (r.length > 2 && r[2] != null) ? r[2].trim() : "";
            if (visti.add(conto + "|" + billId)) {
                uniche.add(r);
            } else {
                scartate++;
            }
        }

        if (scartate > 0) {
            System.out.println("Import OKX: " + scartate + " righe scartate perche' lo stesso bill era gia' "
                    + "arrivato da un'altra finestra temporale (sovrapposizione archivio / bills-archive).");
        }
        return uniche;
    }

    public static List<String[]> convertOKXBills(JsonArray bills, String Wallet) {
        return convertOKXBills(bills, Wallet, TipiOKX.Carica());
    }

    /** Valori di {@code instType} dei bill OKX che sono derivati: perpetui e futures (SWAP, FUTURES) e opzioni (OPTION). */
    static final java.util.Set<String> INSTTYPE_DERIVATI_OKX = java.util.Set.of("SWAP", "FUTURES", "OPTION");

    /** Prima parte della causale di un fill su derivati che porta la sola commissione (apertura: nessun profitto realizzato). */
    static final String CAUSALE_COMMISSIONE_DERIVATI_OKX = "Fee";

    /** Prima parte della causale del funding di un derivato (bill {@code type 8}): {@code Funding|FUTURES}. */
    static final String CAUSALE_FUNDING_DERIVATI_OKX = "Funding";

    /** Prima parte della causale della penale di una liquidazione (ricavata dal bill {@code type 5}). */
    static final String CAUSALE_PENALE_DERIVATI_OKX = "Penale liquidazione";

    /** Prima parte della causale del clawback (bill {@code type 10}): OKX copre il deficit di una posizione liquidata. */
    static final String CAUSALE_CLAWBACK_DERIVATI_OKX = "Clawback";

    /** Suffisso del {@code billId} della riga della penale: e' una seconda riga dello stesso bill, la deduplica la terrebbe sola. */
    static final String SUFFISSO_BILL_PENALE = "-PEN";

    /**
     * @param causale causale di una riga OKX a 19 campi ({@code [4]}), anche {@code null}
     * @return {@link Derivati#PNL} se la causale porta il suffisso di un derivato ({@code Sell|SWAP}), altrimenti
     *         stringa vuota
     */
    static String TipoDerivatoDaCausaleOKX(String causale) {
        if (causale == null) return "";
        int sep = causale.lastIndexOf('|');
        if (sep < 0) return "";
        if (!INSTTYPE_DERIVATI_OKX.contains(causale.substring(sep + 1).trim().toUpperCase())) return "";
        if (causale.startsWith(CAUSALE_FUNDING_DERIVATI_OKX + "|")) return Derivati.FUNDING;
        if (causale.startsWith(CAUSALE_PENALE_DERIVATI_OKX + "|")) return Derivati.COMMISSIONE;
        return causale.startsWith(CAUSALE_COMMISSIONE_DERIVATI_OKX + "|") ? Derivati.COMMISSIONE : Derivati.PNL;
    }

    /**
     * Come {@link #convertOKXBills(JsonArray, String)}, con la tabella dei codici già caricata: la
     * decodifica avviene una volta per bill, e {@code OKX_Bills.js} ne consegna fino a 50.000 per conto,
     * quindi la tabella va letta da disco una volta sola e passata qui.
     *
     * @param bills array JSON dei bill grezzi, oppure {@code null}
     * @param Wallet nome del conto di provenienza, {@code "Funding"} oppure {@code "Trading"}
     * @param tabella tabella di decodifica dei codici {@code type}, vedi {@link TipiOKX}
     * @return le righe in formato intermedio a 19 campi (non ordinate), oppure {@code null} se l'utente ha
     *         chiesto di interrompere
     */
    public static List<String[]> convertOKXBills(JsonArray bills, String Wallet, TipiOKX tabella) {
        //Posizioni su perpetui/futures aperte con un voucher OKX: vedi OKXVoucher. Solo sul conto Trading.
        OKXVoucher.Esito voucher = Wallet.equalsIgnoreCase("Trading") ? OKXVoucher.Analizza(bills) : OKXVoucher.Vuoto();
        if (voucher.episodiAperti > 0) {
            LoggerGC.logInfo("OKX: " + voucher.episodiAperti + " posizione/i su derivati aperta/e senza chiusura fra i bill scaricati: "
                    + "se usano un voucher, chiusura e accredito arriveranno con uno scaricamento successivo e non verranno abbinati");
        }
        return convertOKXBills(bills, Wallet, tabella, voucher);
    }

    /**
     * Come {@link #convertOKXBills(JsonArray, String, TipiOKX)}, con l'esito di {@link OKXVoucher#Analizza} già calcolato:
     * serve a chi importa anche dall'archivio trimestrale e deve togliere dalle sue righe quelle che lo
     * scaricamento ha già omesso, perché il CSV dell'archivio non ha {@code posBal} e non permette l'abbinamento.
     *
     * @param voucher esito dell'analisi dei bill del Trading, {@link OKXVoucher#Vuoto()} se non c'è
     */
    public static List<String[]> convertOKXBills(JsonArray bills, String Wallet, TipiOKX tabella, OKXVoucher.Esito voucher) {
        List<String[]> lista = new ArrayList<>();
        if (bills == null) return lista;

        boolean isTrading = Wallet.equalsIgnoreCase("Trading");

        for (JsonElement el : bills) {
            if (Principale.InterrompiCiclo) return null;
            JSONObject obj = new JSONObject(el.toString());

            String billId = obj.optString("billId", "");
            String ccy    = obj.optString("ccy", "");
            String balChg = obj.optString("balChg", "");
            String tipo   = obj.optString("type", "");
            String ts     = obj.optString("ts", "");
            String fee    = obj.optString("fee", "");
            //Etichetta in chiaro del tipo, presente sui bill del Funding: serve solo a rendere
            //autoesplicativi i codici non ancora mappati nel riepilogo dei movimenti sconosciuti.
            String notes  = obj.optString("notes", "");
            //Identificativo dell'ordine: presente su tutti i bill di trade, assente sui movimenti del
            //Funding, che non sono ordini. Serve a raggruppare per ordine invece che a naso.
            String ordId  = obj.optString("ordId", "");

            if (billId.isEmpty() || ccy.isEmpty() || balChg.isEmpty() || ts.isEmpty()) continue;
            if (!Funzioni.isNumeric(balChg, false) || !Funzioni.isNumeric(ts, false)) continue;

            //Bill di una posizione a voucher: il margine non era dell'utente, resta solo la 257 (vedi sotto)
            if (voucher.omessi.contains(billId)) continue;

            //La commissione è sempre nella stessa moneta del bill (verificato su tutti i bill reali) ed è
            //già compresa in balChg: la si scorpora per riportare in carico il lordo. Il campo manca del
            //tutto sui bill del Funding, quindi la sua assenza è la norma e non un errore.
            BigDecimal feeBD = BigDecimal.ZERO;
            if (!fee.isEmpty() && Funzioni.isNumeric(fee, false)) feeBD = new BigDecimal(fee).abs().negate();

            //Quantità lorda: balChg è il netto, la fee è negativa, quindi sottrarla la riaggiunge.
            //Si ricava da balChg e non da sz perché il segno di sz non è affidabile su tutti i tipi di bill,
            //mentre balChg porta sempre il verso reale del movimento.
            BigDecimal lordo = new BigDecimal(balChg).subtract(feeBD);

            //Funding di un perpetuo o di un future (type 8): il bill ha balChg 0, perche' il funding esce dal margine della
            //posizione e non dal saldo, e porta l'importo in pnl (negativo se pagato, positivo se incassato). Si importa
            //quell'importo, come il pnl di un fill: deposito o prelievo marcato FUNDING, da classificare.
            String causaleFunding = null;
            if (isTrading && "8".equals(tipo)) {
                String instTypeF = obj.optString("instType", "").trim().toUpperCase();
                String pnlF = obj.optString("pnl", "").trim();
                if (INSTTYPE_DERIVATI_OKX.contains(instTypeF) && Funzioni.isNumeric(pnlF, false)) {
                    BigDecimal importoF = new BigDecimal(pnlF);
                    if (importoF.signum() == 0) continue;
                    lordo = importoF;
                    feeBD = BigDecimal.ZERO;
                    causaleFunding = CAUSALE_FUNDING_DERIVATI_OKX + "|" + instTypeF;
                }
            }

            //Clawback di una liquidazione (type 10): balChg 0, OKX versa nel margine il deficit della posizione (posBalChg positivo),
            //che l'utente non ha pagato. Si importa quell'importo come accredito marcato PNL, da classificare come il pnl
            if (isTrading && OKXDerivati.TIPO_CLAWBACK.equals(tipo) && causaleFunding == null) {
                String instTypeC = obj.optString("instType", "").trim().toUpperCase();
                String posC = obj.optString("posBalChg", "").trim();
                if (INSTTYPE_DERIVATI_OKX.contains(instTypeC) && Funzioni.isNumeric(posC, false) && new BigDecimal(posC).signum() > 0) {
                    lordo = new BigDecimal(posC);
                    feeBD = BigDecimal.ZERO;
                    causaleFunding = CAUSALE_CLAWBACK_DERIVATI_OKX + "|" + instTypeC;
                }
            }
            //Liquidazione, ADL e consegna a scadenza (type 5, 9, 3) su un derivato: chiudono la posizione come un fill di chiusura, e
            //seguono la stessa strada qui sotto (token, margine, pnl e commissione). La liquidazione ha in piu' la penale
            boolean ChiusuraForzata = isTrading && OKXDerivati.TIPI_CHIUSURA_FORZATA.contains(tipo)
                    && INSTTYPE_DERIVATI_OKX.contains(obj.optString("instType", "").trim().toUpperCase());

            //Un bill che non muove nulla, nemmeno in commissioni, non è un movimento
            if (lordo.compareTo(BigDecimal.ZERO) == 0 && feeBD.compareTo(BigDecimal.ZERO) == 0 && !ChiusuraForzata) continue;

            //Causale nelle stesse etichette usate dal CSV, così la mappa causali resta una sola
            String causale = causaleFunding != null ? causaleFunding : causaleBillOKX(tabella, tipo, balChg, isTrading, notes);
            if (ChiusuraForzata) causale = "Sell";

            //Futures, perpetui e opzioni: le righe di trade hanno la stessa forma di quelle dello spot (Buy/Sell dal
            //segno di balChg), ma sono bill di margine e profitto, non scambi di monete. Il tipo di strumento
            //(instType) si aggiunge alla causale, "Sell|SWAP", cosi' OKX.json le manda fra i movimenti da
            //classificare e l'import le marca come derivati (vedi Ex_OKX_Consolida). Solo Buy/Sell: ogni altro
            //codice, anche su un derivato, resta com'e' (e se non e' mappato finisce fra gli sconosciuti).
            if (isTrading && (causale.equals("Buy") || causale.equals("Sell"))) {
                String instType = obj.optString("instType", "").trim().toUpperCase();
                if (INSTTYPE_DERIVATI_OKX.contains(instType)) {
                    causale = causale + "|" + instType;
                    //Token del contratto e margine parcheggiato (OKXDerivati): una riga "portatrice" per fill, in piu' a quelle
                    //del pnl e della commissione. null = il bill non si presta e resta solo la forma di sotto.
                    String[] portatrice = OKXDerivati.RigaContratto(obj);
                    if (portatrice != null) lista.add(portatrice);
                    //Penale di una liquidazione: un addebito a parte, marcato come commissione del derivato (decisione dell'utente del 21/11/2026)
                    if (OKXDerivati.TIPO_LIQUIDAZIONE.equals(tipo)) {
                        BigDecimal penale = OKXDerivati.PenaleLiquidazione(obj);
                        if (penale != null && penale.signum() < 0) {
                            String[] rp = new String[19];
                            rp[0] = FunzioniDate.ConvertiDatadaLongAlSecondo(Long.parseLong(ts));
                            rp[1] = "OKX";
                            rp[2] = Wallet;
                            rp[3] = "";
                            rp[4] = CAUSALE_PENALE_DERIVATI_OKX + "|" + instType;
                            rp[5] = ccy;
                            rp[6] = penale.stripTrailingZeros().toPlainString();
                            rp[7] = obj.optString("instId", "").trim();
                            rp[13] = ordId;
                            rp[14] = billId + SUFFISSO_BILL_PENALE;
                            rp[15] = "NO";
                            Importazioni.RiempiVuotiArray(rp);
                            lista.add(rp);
                        }
                    }
                    //Il margine non e' un movimento (decisione D15, margine nelle cripto): balChg di un fill e' margine piu'
                    //profitto meno commissione, e importarlo cosi' farebbe uscire e rientrare dal LIFO denaro che e' rimasto
                    //dell'utente (e a posizione aperta darebbe un risultato falso). Il bill porta il profitto realizzato a
                    //parte, nel campo pnl: si importa quello, con la commissione come sempre. Un fill senza profitto (ogni
                    //apertura) diventa la sola commissione. Senza il campo pnl (CSV dell'archivio trimestrale) resta balChg.
                    String pnl = obj.optString("pnl", "").trim();
                    if (obj.has("pnl") && Funzioni.isNumeric(pnl, false)) {
                        BigDecimal pnlBD = new BigDecimal(pnl);
                        if (pnlBD.signum() != 0) {
                            lordo = pnlBD;
                            causale = (pnlBD.signum() > 0 ? "Buy" : "Sell") + "|" + instType;
                        } else if (feeBD.signum() != 0) {
                            lordo = feeBD;
                            feeBD = BigDecimal.ZERO;
                            causale = CAUSALE_COMMISSIONE_DERIVATI_OKX + "|" + instType;
                        } else {
                            continue;
                        }
                    }
                }
            }
            //Accredito del voucher (type 1 / subType 257) di una posizione riconosciuta: e' il solo importo che l'utente
            //ha davvero ricevuto. Senza abbinamento la 257 resta quello che era, un "Transfer in" non considerato.
            String strumentoVoucher = voucher.voucher.get(billId);
            if (isTrading && strumentoVoucher != null) causale = OKXVoucher.CAUSALE + "|" + strumentoVoucher;

            //Contratto su cui si e' operato (instId, es. BTC-USD_UM_XPERP-991231): solo per i derivati, e per l'accredito di
            //un voucher, che non lo porta sul bill e lo prende dalla posizione abbinata. Ex_OKX_Consolida lo scrive nelle note
            String contratto = "";
            if (isTrading && strumentoVoucher != null) contratto = voucher.contratto.getOrDefault(billId, "");
            else if (isTrading && causale.contains("|")) contratto = obj.optString("instId", "").trim();

            String DatoRiga[] = new String[19];
            DatoRiga[0]  = FunzioniDate.ConvertiDatadaLongAlSecondo(Long.parseLong(ts));   //Timestamp
            DatoRiga[1]  = "OKX";                                                          //Exchange
            DatoRiga[2]  = Wallet;                                                         //Conto di provenienza, noto senza euristiche
            DatoRiga[3]  = "";                                                             //Categoria interna: la assegna Ex_OKX_RaggruppaEConsolida
            DatoRiga[4]  = causale;                                                        //Causale originale
            DatoRiga[5]  = ccy;                                                            //Moneta
            DatoRiga[6]  = lordo.stripTrailingZeros().toPlainString();                     //Qta LORDA, già con segno
            DatoRiga[7]  = contratto;                                                      //Contratto del derivato, vuoto per ogni altro bill
            //Fee lasciate vuote quando sono nulle: Ex_OKX_Consolida genera il movimento di commissione sulla
            //sola base di [12] non vuoto, e uno "0" produrrebbe un movimento fantasma su ogni bill senza fee.
            if (feeBD.compareTo(BigDecimal.ZERO) != 0) {
                DatoRiga[11] = ccy;                                                        //Moneta fee
                DatoRiga[12] = feeBD.stripTrailingZeros().toPlainString();                 //Qta fee, negativa: è un'uscita
            } else {
                DatoRiga[11] = "";
                DatoRiga[12] = "";
            }
            DatoRiga[13] = ordId;                                                          //ID dell'ordine, vuoto sul Funding
            DatoRiga[14] = billId;                                                         //ID originale OKX
            //"NO": Funding e Trading vengono scaricati entrambi nella stessa esecuzione, quindi un
            //trasferimento interno compare già come bill su tutti e due i conti. Generare anche il
            //movimento opposto lo conterebbe due volte.
            DatoRiga[15] = "NO";
            DatoRiga[16] = "";                                                             //Wallet destinazione
            Importazioni.RiempiVuotiArray(DatoRiga);
            lista.add(DatoRiga);
        }
        return lista;
    }

    /**
     * Converte un unico oggetto JSON grezzo restituito da uno script CCXT (contenente eventualmente più
     * sezioni: depositi, prelievi, trade, conversioni, movimenti fiat, earn/reward) nella lista di righe nel
     * formato standard dei movimenti dell'applicazione, delegando a ciascun metodo {@code convert*} specifico.
     * @param json oggetto JSON grezzo restituito dallo script Node
     * @param Exchange nome dell'exchange di provenienza
     * @return la lista di righe di movimento convertite
     */
    public static List<String[]> getListaMovimento(JsonObject json,String Exchange) {
             List<String[]> lista = new ArrayList<>();       
             // Depositi
            JsonArray deposits = json.has("deposits") ? json.getAsJsonArray("deposits") : new JsonArray();
            lista.addAll(convertDepositi(deposits,Exchange));
          /*  for (JsonElement d : deposits) {
                System.out.println(d.toString());
            }*/

            // Prelievi
            JsonArray withdrawals = json.has("withdrawals") ? json.getAsJsonArray("withdrawals") : new JsonArray();
            lista.addAll(convertPrelievi(withdrawals,Exchange));
           /* for (JsonElement w : withdrawals) {
                System.out.println(w.toString());
            }*/

            // Trades
            JsonArray trades = json.has("trades") ? json.getAsJsonArray("trades") : new JsonArray();
            lista.addAll(convertTrades(trades,Exchange));
           /* for (JsonElement t : trades) {
                System.out.println(t.toString());
            }*/

            // Conversioni
            JsonArray conversions = json.has("Binance_smallAssetConversions") ? json.getAsJsonArray("Binance_smallAssetConversions") : new JsonArray();
            lista.addAll(convertBinanceConversioniSmall(conversions,Exchange));
            JsonArray conversions2 = json.has("Binance_Convert") ? json.getAsJsonArray("Binance_Convert") : new JsonArray();
            lista.addAll(convertBinanceConversioni(conversions2,Exchange));
           /* for (JsonElement c2 : conversions) {
                System.out.println(c2.toString());
            }*/

           
           // Depositi/prelievi e acquisti/vendite FIAT
            JsonObject Binance_fiat = json.has("Binance_fiat") ? json.getAsJsonObject("Binance_fiat") : new JsonObject();
            lista.addAll(convertBinanceMovimentiFiat(Binance_fiat,Exchange));

            
            
            
            // Binance Earn Flessibile
            JsonArray earnFlexible = json.has("Binance_earnFlexible") ? json.getAsJsonArray("Binance_earnFlexible") : new JsonArray();
            lista.addAll(convertBinanceEarn(earnFlexible,Exchange));
          /*  for (JsonElement s2 : earnFlexible) {
                System.out.println(s2.toString());
            }*/
            
            // Binance Earn Bloccato
            JsonArray earnLocked = json.has("Binance_EarnLocked") ? json.getAsJsonArray("Binance_EarnLocked") : new JsonArray();
            lista.addAll(convertBinanceEarn(earnLocked,Exchange));
            /*for (JsonElement s2 : earnLocked) {
                System.out.println(s2.toString());
            }*/
            
            // Binance Earn Bloccato
            JsonArray rewards = json.has("Binance_Rewards") ? json.getAsJsonArray("Binance_Rewards") : new JsonArray();
            lista.addAll(convertBinanceRewards(rewards,Exchange));

            // Staking SOL/ETH, RWUSD, pagamenti Binance Pay
            if (json.has("Binance_Staking") && json.get("Binance_Staking").isJsonObject())
                lista.addAll(convertBinanceStaking(json.getAsJsonObject("Binance_Staking"),Exchange));
            /*for (JsonElement s2 : earnLocked) {
                System.out.println(s2.toString());
            }*/
            

            return lista;
    }
    
    /**
     * Come {@link #getListaMovimento}, ma applicato a più oggetti JSON grezzi (uno per ogni chiamata script
     * effettuata), concatenando i risultati.
     * @param Jsons oggetti JSON grezzi restituiti dagli script Node
     * @param Exchange nome dell'exchange di provenienza
     * @return la lista concatenata di tutte le righe di movimento convertite
     */
    public static List<String[]> getListaMovimenti(List<JsonObject> Jsons,String Exchange) {
        List<String[]> lista = new ArrayList<>();
        for(JsonObject json:Jsons){
            lista.addAll(getListaMovimento(json,Exchange));
        }
       return lista; 
    }
    
    /**
     * Esegue uno specifico script Node CCXT (identificato per nome, in {@code Scripts/<script>.js}) passandogli
     * credenziali, data di inizio e token come argomenti a riga di comando, e ne restituisce l'output JSON.
     * L'esecuzione può essere interrotta anticipatamente impostando {@link Principale#InterrompiCiclo}.
     * @param exchangeId identificativo CCXT dell'exchange
     * @param apiKey API key dell'account
     * @param secret API secret dell'account
     * @param startDate data di inizio da cui recuperare i movimenti, millisecondi epoch
     * @param Tokens elenco di token (separati da virgola) da passare allo script
     * @param script nome dello script Node da eseguire (senza estensione {@code .js})
     * @return l'oggetto JSON restituito dallo script, oppure {@code null} se node/script non sono trovati o l'esecuzione fallisce
     */
    public static JsonObject fetchMovimento(String exchangeId, String apiKey, String secret, long startDate,String Tokens,String script) {
        return fetchMovimento(exchangeId, apiKey, secret, startDate, Tokens, script, "");
    }

    /**
     * Come {@link #fetchMovimento(String, String, String, long, String, String)}, ma passa allo script anche la
     * terza credenziale richiesta da alcuni exchange (la passphrase di OKX, che CCXT chiama {@code password}).
     * <p>La passphrase viene aggiunta <b>in coda</b> agli argomenti a riga di comando, dopo {@code Tokens}: tutti
     * gli script esistenti destrutturano {@code process.argv} per posizione, quindi inserirla in mezzo li
     * romperebbe tutti.
     * @param exchangeId identificativo CCXT dell'exchange
     * @param apiKey API key dell'account
     * @param secret API secret dell'account
     * @param startDate data di inizio da cui recuperare i movimenti, millisecondi epoch
     * @param Tokens elenco di token (separati da virgola) da passare allo script
     * @param script nome dello script Node da eseguire (senza estensione {@code .js})
     * @param passphrase terza credenziale (passphrase OKX); stringa vuota per gli exchange che non la prevedono
     * @return l'oggetto JSON restituito dallo script, oppure {@code null} se node/script non sono trovati o l'esecuzione fallisce
     */
    public static JsonObject fetchMovimento(String exchangeId, String apiKey, String secret, long startDate,String Tokens,String script,String passphrase) {
        return fetchMovimento(exchangeId, apiKey, secret, startDate, Tokens, script, passphrase, "");
    }

    /**
     * Come {@link #fetchMovimento(String, String, String, long, String, String, String)}, ma passa allo script
     * anche il dominio da interrogare.
     * <p>Serve a OKX, che non ha un dominio unico: le entità regionali sono separate e una chiave API creata
     * su una di esse non esiste sulle altre (il dominio sbagliato risponde 50119 "API key doesn't exist" anche
     * con credenziali valide). Lo script individua il dominio giusto da solo alla prima esecuzione; qui gli si
     * ripassa quello già riconosciuto, per evitare di rifare ogni volta la stessa ricerca.
     * <p>Anche questo argomento è aggiunto <b>in coda</b>, dopo la passphrase, per la stessa ragione: gli altri
     * script destrutturano {@code process.argv} per posizione.
     * @param exchangeId identificativo CCXT dell'exchange
     * @param apiKey API key dell'account
     * @param secret API secret dell'account
     * @param startDate data di inizio da cui recuperare i movimenti, millisecondi epoch
     * @param Tokens elenco di token (separati da virgola) da passare allo script
     * @param script nome dello script Node da eseguire (senza estensione {@code .js})
     * @param passphrase terza credenziale (passphrase OKX); stringa vuota per gli exchange che non la prevedono
     * @param hostname dominio da interrogare; stringa vuota per lasciare allo script il compito di individuarlo
     * @return l'oggetto JSON restituito dallo script, oppure {@code null} se node/script non sono trovati o l'esecuzione fallisce
     */
    public static JsonObject fetchMovimento(String exchangeId, String apiKey, String secret, long startDate,String Tokens,String script,String passphrase,String hostname) {
        return fetchMovimento(exchangeId, apiKey, secret, startDate, Tokens, script, passphrase, hostname, "");
    }

    /**
     * Come {@link #fetchMovimento(String, String, String, long, String, String, String, String)}, ma passa
     * allo script anche il punto da cui riprendere uno scaricamento rimasto a metà.
     * <p>Serve a {@code OKX_Bills.js}, che con questo cursore riparte da dove il tetto di pagine lo
     * aveva fermato invece di ripercorrere le pagine già scaricate — vedi {@link #OPZIONE_RIPRESA_BILLS_OKX}.
     * {@code OKX_Earn.js} usa lo stesso posto per {@link #ARGOMENTO_STORICO_ONCHAIN_COMPLETO}.
     * <p>Anche questo argomento è aggiunto <b>in coda</b>, per la stessa ragione degli altri due: tutti gli
     * script destrutturano {@code process.argv} per posizione, e un argomento inserito in mezzo li
     * romperebbe tutti. Gli script che non lo prevedono ricevono un argomento in più e lo ignorano.
     * @param exchangeId identificativo CCXT dell'exchange
     * @param apiKey API key dell'account
     * @param secret API secret dell'account
     * @param startDate data di inizio da cui recuperare i movimenti, millisecondi epoch
     * @param Tokens elenco di token (separati da virgola) da passare allo script
     * @param script nome dello script Node da eseguire (senza estensione {@code .js})
     * @param passphrase terza credenziale (passphrase OKX); stringa vuota per gli exchange che non la prevedono
     * @param hostname dominio da interrogare; stringa vuota per lasciare allo script il compito di individuarlo
     * @param ripresa riprese in sospeso nel formato di {@link #OPZIONE_RIPRESA_BILLS_OKX}; stringa vuota se non ce ne sono
     * @return l'oggetto JSON restituito dallo script, oppure {@code null} se node/script non sono trovati o l'esecuzione fallisce
     */
    public static JsonObject fetchMovimento(String exchangeId, String apiKey, String secret, long startDate,String Tokens,String script,String passphrase,String hostname,String ripresa) {
    try {
        if (passphrase == null) passphrase = "";
        if (hostname == null) hostname = "";
        if (ripresa == null) ripresa = "";
        
        
        
        Path nodePath = getNodeExePath();
        Path scriptPath = Paths.get(VarStatiche.getPathRisorse()
                + "Scripts/"
                + script
                + ".js");

        if (!Files.exists(nodePath)) {
            System.err.println("Errore: node non trovato a " + nodePath.toAbsolutePath());
            return null;
        }
        if (!Files.exists(scriptPath)) {
            System.err.println("Errore: script JS non trovato a " + scriptPath.toAbsolutePath());
            return null;
        }

        System.out.println("Eseguo script : "+script+".js");
        ProcessBuilder builder = new ProcessBuilder(
                nodePath.toString(),
                scriptPath.toAbsolutePath().toString(),
                exchangeId.toLowerCase(), apiKey, secret, String.valueOf(startDate),Tokens,passphrase,hostname,ripresa
        );
        builder.directory(scriptPath.getParent().toFile());
        // Correzione della connessione di ccxt (Scripts/Ccxt_Rete.js): le opzioni di Node vanno prima dello script
        builder.command().addAll(1, ServizioNodePrezzi.OpzioniPreload(scriptPath));
        // Non reindirizziamo stderr su stdout
        // builder.redirectErrorStream(true);
        // Calcola la cartella base di Node in modo multipiattaforma
      /*  Path nodeBaseDir = nodePath.getParent(); // es: .../node-vXX-PLATFORM[/bin]
        if (!nodeBaseDir.getFileName().toString().equals("bin")) {
            // Se siamo su Windows, node.exe sta direttamente in base dir, altrimenti sotto bin
            nodeBaseDir = nodeBaseDir.getParent();
        }
*/
        //Path nodeModulesPath = nodeBaseDir.resolve("node_modules").toAbsolutePath();
        Path nodeModulesPath = getNodeDir().resolve("node_modules").toAbsolutePath();
        
        Map<String, String> env = builder.environment();

        // Aggiungi node_modules a NODE_PATH (se esiste già, concatena)
        String existingNodePath = env.get("NODE_PATH");
        //System.out.println("existingNodePath : "+existingNodePath);
        String newNodePath = nodeModulesPath.toString();
        //String newNodePath = getNodeDir().toString();
        //System.out.println("newNodePath : "+newNodePath);
        if (existingNodePath != null && !existingNodePath.isEmpty()) {
            newNodePath += File.pathSeparator + existingNodePath;
        }
        env.put("NODE_PATH", newNodePath);
        System.out.println("newNodePath : "+newNodePath);

        Process process = builder.start();
        // Aggiornata da entrambi i thread di lettura: uno script sano che scrive soprattutto su uno dei
        // due stream (qui, quasi sempre stderr) non deve risultare "inattivo" solo perché l'altro tace.
        AtomicLong ultimaAttivita = new AtomicLong(System.currentTimeMillis());
        AtomicBoolean scadutoPerTimeout = avviaWatchdogInattivita(
                process, TIMEOUT_INATTIVITA_FETCH_MOVIMENTO_MINUTI, ultimaAttivita);

        // Thread per log (stderr)
        new Thread(() -> {
            try (BufferedReader logReader = new BufferedReader(
                    new InputStreamReader(process.getErrorStream(), StandardCharsets.UTF_8))) {
                String logLine;
                while ((logLine = logReader.readLine()) != null) {
                    ultimaAttivita.set(System.currentTimeMillis());
                    if(Principale.InterrompiCiclo)
                    {
                        System.out.println("Premuto tasto INTERROMPI, blocco l'esecuzione dello script");
                        process.destroy();
                        return;
                    }
                    System.out.println("[Node-LOG] " + logLine);
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }).start();

        // Lettura JSON finale (stdout)
        StringBuilder output = new StringBuilder();
        try (BufferedReader jsonReader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String jsonLine;
            while ((jsonLine = jsonReader.readLine()) != null) {
                ultimaAttivita.set(System.currentTimeMillis());
                output.append(jsonLine);
            }
        }

        int exitCode = process.waitFor();
        if (scadutoPerTimeout.get()) {
            System.err.println("Errore: script " + script + " interrotto, nessun output da "
                    + TIMEOUT_INATTIVITA_FETCH_MOVIMENTO_MINUTI + " minuti (probabile problema di connessione)");
            return null;
        }
        if (exitCode != 0) {
            System.err.println("Errore: processo Node.js terminato con codice " + exitCode);
            return null;
        }

        // Parse JSON con Gson
        Gson gson = new Gson();
        System.out.println(output.toString());
        JsonObject json = gson.fromJson(output.toString(), JsonObject.class);

        //Traccia della risposta nel documento di origine dello scaricamento in corso.
        //ATTENZIONE: apiKey, secret e passphrase NON devono comparire qui. Il documento contiene già
        //l'intera storia transazionale dell'utente; aggiungerci le credenziali lo renderebbe un singolo
        //punto di compromissione dell'account. Si registrano solo gli argomenti non segreti.
        DocumentiFonte.AggiungiAllaSessione(IdDocumentoSessione, script,
                exchangeId + " startDate=" + startDate
                + (Tokens == null || Tokens.isBlank() ? "" : " tokens=" + Tokens)
                + (hostname.isBlank() ? "" : " hostname=" + hostname),
                json == null ? null : json.toString());

        if (json.has("error") && !json.get("error").isJsonNull() && !json.get("error").getAsString().isEmpty()) {
            System.err.println("Errore dallo script JS: " + json.get("error").getAsString());
            return null;
        } else {
            return json;
                     
        }
    } catch (Exception e) {
        e.printStackTrace();
    }
    return null;
}




    /**
     * Stati dei depositi Binance (capital/deposit/hisrec) da non importare: 2 respinto, 7 deposito sbagliato.
     * Gli altri restano: 1 riuscito, 0 in attesa, 6 accreditato ma non prelevabile, 8 in attesa di conferma.
     * Quelli ancora in corso si importano perché quasi sempre vanno a buon fine, e lo scaricamento
     * successivo, che parte dopo l'ultimo movimento, non li ritroverebbe più.
     */
    static final Set<String> STATI_FALLITI_DEPOSITI_BINANCE = Set.of("2", "7");

    /**
     * Stati dei prelievi Binance (capital/withdraw/history) da non importare: 1 annullato, 3 respinto,
     * 5 fallito. Gli altri restano (0 email inviata, 2 in attesa di approvazione, 4 in lavorazione,
     * 6 completato), per la stessa ragione dei depositi.
     */
    static final Set<String> STATI_FALLITI_PRELIEVI_BINANCE = Set.of("1", "3", "5");

/**
 * Converte un array JSON di depositi (formato CCXT) nelle righe di movimento standard dell'applicazione,
 * ordinandoli per data di inserimento/completamento e determinando il tipo (Crypto/FIAT) in base alla
 * presenza dell'indirizzo di contratto. Può essere interrotta impostando {@link Principale#InterrompiCiclo}.
 * @param jsonList array JSON dei depositi grezzi, oppure {@code null}
 * @param Exchange nome dell'exchange di provenienza
 * @return la lista di righe di movimento convertite (deposito), oppure {@code null} se l'elaborazione è stata interrotta, oppure lista vuota se {@code jsonList} è {@code null}
 */
public static List<String[]> convertDepositi(JsonArray jsonList,String Exchange) {
        List<String[]> lista = new ArrayList<>();
        
         // Ordiniamo per completeTime (servono per avere gruppi ordinati)
        List<JsonObject> objects = new ArrayList<>();
        if (jsonList==null)return lista;
        for (JsonElement el : jsonList) {
            objects.add(el.getAsJsonObject());
        }
        objects.sort((o1, o2) -> {
            long t1 = Long.parseLong(
                o1.has("insertTime") ? o1.get("insertTime").getAsString() : o1.get("completeTime").getAsString()
            );
            long t2 = Long.parseLong(
                o2.has("insertTime") ? o2.get("insertTime").getAsString() : o2.get("completeTime").getAsString()
            );
            return Long.compare(t1, t2);
        });
        
        
        
        
        int totMov = 1;
        int i = 1;
        String OldData="0";

        for (JsonElement el : objects) {
            if(Principale.InterrompiCiclo)return null;
            JSONObject obj = new JSONObject(el.toString());
            //Un deposito respinto o sbagliato non e' mai entrato nel conto
            if (STATI_FALLITI_DEPOSITI_BINANCE.contains(obj.optString("status", ""))) continue;

            String coin = obj.optString("coin", "");
            String amount = obj.optString("amount", "");
            String network = obj.optString("network", "");
            String txId = obj.optString("txId", "");
            String address = obj.optString("address", "");
            String insertTime = obj.optString("insertTime", "completeTime");
            //String completeTime = obj.optString("completeTime", insertTime);

            long time = Long.parseLong(insertTime);
            String data = FunzioniDate.ConvertiDatadaLongAlSecondo(time);
            //Questo serve per incrementae il numero sull'id in caso di movimenti contemporanei
            //Altrimenti andrei a sovrascrivere il movimento precedente
            if (OldData.equals(data))totMov++;
            else {
                totMov=1;
                OldData=data;
            }
            


            
            // Tipo moneta: se c'è l'address --> Crypto
            // se non c'è l'address --> FIAT solo se coin = EUR o USD
            String tipoMoneta;
            if (!address.isEmpty()) {
                tipoMoneta = "Crypto";
            } else {
                if (coin.equalsIgnoreCase("EUR") || coin.equalsIgnoreCase("USD")) {
                    tipoMoneta = "FIAT";
                } else {
                    tipoMoneta = "Crypto";
                }
            }

            Moneta Mon=new Moneta();
            Mon.Moneta=coin;
            Mon.Tipo=tipoMoneta;
            Mon.Qta=amount;

            String[] RT = MovimentiCrypto.creaMovimento(null, Mon, Exchange, "Principale",
                    time, null, null, totMov, i, null,
                    "Rete di provenienza : "+ network, "A", txId, null, null);
            if (RT != null) {
                RT[2] = i + " di " + totMov;                             // Numero movimenti
                RT[37] = address;
                RT[39] = "A"; //Fonte dati A = API Exchange
                Importazioni.RiempiVuotiArray(RT);
                lista.add(RT);
            }
        }

        return lista;
    }
    

/**
 * Converte i movimenti fiat di Binance (depositi/prelievi in {@code orders} e acquisti/vendite crypto con
 * fiat che non passano dai trade, es. con carta, in {@code payments}) nelle righe di movimento standard
 * dell'applicazione, generando anche la relativa riga di commissione. Considera solo i movimenti con stato
 * {@code "Successful"}. Può essere interrotta impostando {@link Principale#InterrompiCiclo}.
 * @param JObjetc oggetto JSON grezzo con le sezioni {@code orders} e {@code payments}
 * @param Exchange nome dell'exchange di provenienza
 * @return la lista di righe di movimento convertite, oppure {@code null} se l'elaborazione è stata interrotta
 */
public static List<String[]> convertBinanceMovimentiFiat(JsonObject JObjetc,String Exchange) {
        List<String[]> lista = new ArrayList<>();
        
        //Dentro orders ci sono i depositi e prelievi FIAT
        JsonArray orders= JObjetc.has("orders") ? JObjetc.getAsJsonArray("orders") : new JsonArray();
        //Dentro payments ci sono invece  gli acquisti e vendite crypto tramite fiat che non passano per i trades
        //Ad esempio acquisti con carte
        JsonArray payments= JObjetc.has("payments") ? JObjetc.getAsJsonArray("payments") : new JsonArray();
        
         // Ordiniamo per completeTime (servono per avere gruppi ordinati)
        List<JsonObject> ordersOBJ = new ArrayList<>();
        List<JsonObject> paymentsOBJ = new ArrayList<>();
        if (orders==null&&payments==null)return lista;
        
        
        for (JsonElement el : orders) {
            ordersOBJ.add(el.getAsJsonObject());
        }
        
        for (JsonElement el : payments) {
            paymentsOBJ.add(el.getAsJsonObject());
        }
        
        ordersOBJ.sort((o1, o2) -> {
            long t1 = Long.parseLong(
                o1.has("updateTime") ? o1.get("updateTime").getAsString() : o1.get("createTime").getAsString()
            );
            long t2 = Long.parseLong(
                o2.has("updateTime") ? o2.get("updateTime").getAsString() : o2.get("createTime").getAsString()
            );
            return Long.compare(t1, t2);
        });
        
        paymentsOBJ.sort((o1, o2) -> {
            long t1 = Long.parseLong(
                o1.has("updateTime") ? o1.get("updateTime").getAsString() : o1.get("createTime").getAsString()
            );
            long t2 = Long.parseLong(
                o2.has("updateTime") ? o2.get("updateTime").getAsString() : o2.get("createTime").getAsString()
            );
            return Long.compare(t1, t2);
        });
        
        //Cominciamo dai depositi prelievi FIAT
        int totMov = 1;
        //int i = 1;
        String OldData="0";

        for (JsonElement el : ordersOBJ) {
            if(Principale.InterrompiCiclo)return null;
            JSONObject obj = new JSONObject(el.toString());

            String coin = obj.optString("fiatCurrency", "");
            String amount = obj.optString("indicatedAmount", "");
            String amountp = obj.optString("amount", "");
            String feeamount = obj.optString("totalFee", "");
            String metodo = obj.optString("method", "");//Metodo di pagamento
            String direzione = obj.optString("movimento", "");//può essere deposito o prelievo
            String insertTime = obj.optString("updateTime", obj.optString("createTime", ""));
            String status=obj.optString("status", "");//deve essere Successful perchè sia valido


            long time = Long.parseLong(insertTime);
            String data = FunzioniDate.ConvertiDatadaLongAlSecondo(time);
            //Questo serve per incrementae il numero sull'id in caso di movimenti contemporanei
            //Altrimenti andrei a sovrascrivere il movimento precedente
            if (OldData.equals(data))totMov++;
            else {
                totMov=1;
                OldData=data;
            }
            

            if (status.trim().equalsIgnoreCase("Successful")) {
                Moneta Mon = new Moneta();
                Mon.Moneta = coin;
                Mon.Tipo = "FIAT";
                String[] RT;
                if (direzione.equalsIgnoreCase("deposito")) {
                    Mon.Qta = amount;
                    RT = MovimentiCrypto.creaMovimento(null, Mon, Exchange, "Principale",
                            time, null, null, totMov, 1, null,
                            null, "A", null, null, null);
                } else //Il fatto che sia prelievo è sottointeso visto che ci sono solo 2 opzioni
                {
                    Mon.Qta = ValoreNegativo(amountp);
                    RT = MovimentiCrypto.creaMovimento(Mon, null, Exchange, "Principale",
                            time, null, null, totMov, 1, null,
                            null, "A", null, null, null);
                }
                if (RT != null) {
                    RT[2] = "1 di 2";                                        // Numero movimenti
                    RT[7] = "Metodo di pagamento : " + metodo;                // Causale originale
                    RT[39] = "A"; //Fonte dati A = API Exchange
                    Importazioni.RiempiVuotiArray(RT);
                    lista.add(RT);
                }

                //Adesso è il turno delle commissioni
                Moneta Fee = new Moneta();
                Fee.Moneta = coin;
                Fee.Tipo = "FIAT";
                Fee.Qta = ValoreNegativo(feeamount);
                String[] RTPrincipale = RT; //il movimento a cui appartiene la commissione che segue
                RT = MovimentiCrypto.creaMovimento(Fee, null, Exchange, "Principale",
                        time, null, null, totMov, 2, null,
                        null, "A", null, "COMMISSIONE", null);
                if (RT != null) {
                    RT[2] = "2 di 2";                                        // Numero movimenti
                    RT[39] = "A"; //Fonte dati A = API Exchange
                    Importazioni.RiempiVuotiArray(RT);
                    lista.add(RT);
                    CommissioniCollegate.Collega(RTPrincipale, RT);
                }
            }
        }

        
        
        //Adesso è il turno dei pagamenti
        totMov = 1;
        //int i = 1;
        OldData="0";

        for (JsonElement el : paymentsOBJ) {
            if(Principale.InterrompiCiclo)return null;
            JSONObject obj = new JSONObject(el.toString());
            
            boolean inserisciFee=false;
            boolean inserisciArrivoFIAT=false;
            
            Moneta FIAT = new Moneta();
            Moneta CRYPTO = new Moneta();
            Moneta FEE = new Moneta();

            String feeamount = obj.optString("totalFee", "");
            String direzione = obj.optString("movimento", "");//può essere acquisto o vendita
            String souceAmount = obj.optString("sourceAmount", "");
            String metodo = obj.optString("paymentMethod", "");//Metodo di pagamento
            //se il metodo è diverso da Cash Balance devo anche inserire un movimento di DEPOSITO FIAT
            if (!metodo.trim().equalsIgnoreCase("Cash Balance"))inserisciArrivoFIAT=true;
            
            FIAT.Moneta = obj.optString("fiatCurrency", "");
            FIAT.Qta = souceAmount;
            FIAT.Tipo="FIAT";
            CRYPTO.Moneta = obj.optString("cryptoCurrency", "");
            CRYPTO.Qta = obj.optString("obtainAmount", "");
            CRYPTO.Tipo="Crypto";
            
            //Adesso a seconda del movimento calcolo anche la fee
            if (direzione.equalsIgnoreCase("acquisto")){//Acquisto
                //FIAT.Qta=new BigDecimal(FIAT.Qta).subtract(new BigDecimal(feeamount)).toPlainString();
                FEE.Moneta=FIAT.Moneta;
                FEE.Qta=feeamount;
                FEE.Tipo=FIAT.Tipo;
                if (new BigDecimal(FEE.Qta).compareTo(BigDecimal.ZERO)!=0){
                    inserisciFee=true;
                }
                
            }else{//Vendita
                //Non ho i dati nei miei file quindi per le vendite per ora non calcolo le fee ma prendo il prezzo lordo
                inserisciFee=false;
            }

            String insertTime = obj.optString("updateTime", obj.optString("createTime", ""));
            String status=obj.optString("status", "");//deve essere Completed perchè sia valido


            long time = Long.parseLong(insertTime);
            String data = FunzioniDate.ConvertiDatadaLongAlSecondo(time);
            //Questo serve per incrementae il numero sull'id in caso di movimenti contemporanei
            //Altrimenti andrei a sovrascrivere il movimento precedente
            int numMovimenti=1;
            int movScambio=1;
            int movCommissione=2;
            if(inserisciArrivoFIAT)
            {
                movScambio++;
                numMovimenti++;
                movCommissione++;
            }
            if(inserisciFee)numMovimenti++;
            if (OldData.equals(data))totMov++;
            else {
                totMov=1;
                OldData=data;
            }
            

            if (status.trim().equalsIgnoreCase("Completed")) {
                String[] RT;
                if (inserisciArrivoFIAT) {
                    //Inserisco l'arrivo nel wallet delle FIAT
                    RT = MovimentiCrypto.creaMovimento(null, FIAT, Exchange, "Principale",
                            time, null, null, totMov, 1, null,
                            null, "A", null, null, null);
                    if (RT != null) {
                        RT[2] = "1 di "+numMovimenti;                          // Numero movimenti
                        RT[7] = "Metodo di pagamento : "+metodo;               // Causale originale
                        RT[39] = "A"; //Fonte dati A = API Exchange
                        Importazioni.RiempiVuotiArray(RT);
                        lista.add(RT);
                    }
                }

                if (direzione.equalsIgnoreCase("acquisto")){
                    FIAT.Qta=ValoreNegativo(new BigDecimal(FIAT.Qta).subtract(new BigDecimal(feeamount)).toPlainString());
                    RT = MovimentiCrypto.creaMovimento(FIAT, CRYPTO, Exchange, "Principale",
                            time, null, null, totMov, movScambio, null,
                            null, "A", null, null, null);
                } else //Il fatto che sia prelievo è sottointeso visto che ci sono solo 2 opzioni
                {
                    CRYPTO.Qta=ValoreNegativo(CRYPTO.Qta);
                    RT = MovimentiCrypto.creaMovimento(CRYPTO, FIAT, Exchange, "Principale",
                            time, null, null, totMov, movScambio, null,
                            null, "A", null, null, null);
                }
                if (RT != null) {
                    RT[2] = movScambio+" di "+numMovimenti;                    // Numero movimenti
                    RT[7] = "Metodo di pagamento : " + metodo;                 // Causale originale
                    RT[39] = "A"; //Fonte dati A = API Exchange
                    Importazioni.RiempiVuotiArray(RT);
                    lista.add(RT);
                }

                //Adesso è il turno delle commissioni
                if (inserisciFee) {
                    FEE.Qta=ValoreNegativo(FEE.Qta);
                    String[] RTPrincipale = RT; //il movimento a cui appartiene la commissione che segue
                    RT = MovimentiCrypto.creaMovimento(FEE, null, Exchange, "Principale",
                            time, null, null, totMov, movCommissione, null,
                            null, "A", null, "COMMISSIONE", null);
                    if (RT != null) {
                        RT[2] = movCommissione+" di "+numMovimenti;            // Numero movimenti
                        RT[39] = "A"; //Fonte dati A = API Exchange
                        Importazioni.RiempiVuotiArray(RT);
                        lista.add(RT);
                        CommissioniCollegate.Collega(RTPrincipale, RT);
                    }
                }
            }
        }
        
        
        
        
        return lista;
    }    

    /** @param qta quantità come stringa decimale (segno indifferente) @return il valore assoluto di {@code qta} reso negativo */
    public static String ValoreNegativo(String qta){
        return new BigDecimal(qta).abs().multiply(new BigDecimal(-1)).toPlainString();
    }

   /**
    * Converte un array JSON di prelievi (formato CCXT) nelle righe di movimento standard dell'applicazione,
    * analogamente a {@link #convertDepositi} ma per i prelievi (quantità resa negativa).
    * @param jsonList array JSON dei prelievi grezzi, oppure {@code null}
    * @param Exchange nome dell'exchange di provenienza
    * @return la lista di righe di movimento convertite (prelievo), oppure {@code null} se l'elaborazione è stata interrotta, oppure lista vuota se {@code jsonList} è {@code null}
    */
   public static List<String[]> convertPrelievi(JsonArray jsonList,String Exchange) {
        List<String[]> lista = new ArrayList<>();
        
         // Ordiniamo per completeTime (servono per avere gruppi ordinati)
        List<JsonObject> objects = new ArrayList<>();
        if (jsonList==null)return lista;
        for (JsonElement el : jsonList) {
            objects.add(el.getAsJsonObject());
        }
        objects.sort((o1, o2) -> {
            long t1 = Long.parseLong(
                o1.has("insertTime") ? o1.get("insertTime").getAsString() : o1.get("completeTime").getAsString()
            );
            long t2 = Long.parseLong(
                o2.has("insertTime") ? o2.get("insertTime").getAsString() : o2.get("completeTime").getAsString()
            );
            return Long.compare(t1, t2);
        });
        
        
        
        
        int totMov = 1;
        int i = 1;
        String OldData="0";

        for (JsonElement el : objects) {
            if(Principale.InterrompiCiclo)return null;
            JSONObject obj = new JSONObject(el.toString());
            //Un prelievo annullato, respinto o fallito non e' mai uscito dal conto
            if (STATI_FALLITI_PRELIEVI_BINANCE.contains(obj.optString("status", ""))) continue;

            String coin = obj.optString("coin", "");
            String amount = obj.optString("amount", "");
            String network = obj.optString("network", "");
            String txId = obj.optString("txId", "");
            String address = obj.optString("address", "");
            //String transferType = obj.optString("transferType", "0"); // 0 deposito, 1 prelievo
            String fee = obj.optString("transactionFee", "0"); // 0 deposito, 1 prelievo
            String insertTime = obj.optString("insertTime", "completeTime");
            //String completeTime = obj.optString("completeTime", insertTime);

            long time = Long.parseLong(insertTime);
            String data = FunzioniDate.ConvertiDatadaLongAlSecondo(time);
            //Questo serve per incrementae il numero sull'id in caso di movimenti contemporanei
            //Altrimenti andrei a sovrascrivere il movimento precedente
            if (OldData.equals(data))totMov++;
            else {
                totMov=1;
                OldData=data;
            }
            


            
            // Tipo moneta: se c'è l'address --> Crypto
            // se non c'è l'address --> FIAT solo se coin = EUR o USD
            String tipoMoneta;
            if (!address.isEmpty()) {
                tipoMoneta = "Crypto";
            } else {
                if (coin.equalsIgnoreCase("EUR") || coin.equalsIgnoreCase("USD")) {
                    tipoMoneta = "FIAT";
                } else {
                    tipoMoneta = "Crypto";
                }
            }

            Moneta Mon=new Moneta();
            Mon.Moneta=coin;
            Mon.Tipo=tipoMoneta;
            Mon.Qta=ValoreNegativo(amount);

            String[] RT = MovimentiCrypto.creaMovimento(Mon, null, Exchange, "Principale",
                    time, null, null, totMov, i, null,
                    "Rete di trasferimento : "+ network, "A", txId, null, null);
            if (RT != null) {
                RT[2] = "1 di 2";                                        // Numero movimenti
                RT[37] = address;
                RT[39] = "A"; //Fonte dati A = API Exchange
                Importazioni.RiempiVuotiArray(RT);
                lista.add(RT);
            }

            //SECONDA PARTE RELATIVA ALLE FEE
            Moneta Fee=new Moneta();
            Fee.Moneta=coin;
            Fee.Tipo=tipoMoneta;
            Fee.Qta=ValoreNegativo(fee);
            String[] RTPrincipale = RT; //il movimento a cui appartiene la commissione che segue
            RT = MovimentiCrypto.creaMovimento(Fee, null, Exchange, "Principale",
                    time, null, null, totMov, 2, null,
                    "Rete di trasferimento : "+ network, "A", txId, "COMMISSIONE", null);
            if (RT != null) {
                RT[2] = "2 di 2";                                        // Numero movimenti
                RT[37] = address;
                RT[39] = "A"; //Fonte dati A = API Exchange
                Importazioni.RiempiVuotiArray(RT);
                lista.add(RT);
                CommissioniCollegate.Collega(RTPrincipale, RT);
            }
        }

        return lista;
    }
    
   /**
    * Converte un array JSON di trade spot (formato CCXT) nelle righe di movimento standard dell'applicazione
    * (scambio tra le due monete della coppia, con relativa commissione), ordinandoli per timestamp e
    * determinando moneta uscente/entrante in base al verso (buy/sell) del trade.
    * @param jsonList array JSON dei trade grezzi, oppure {@code null}
    * @param Exchange nome dell'exchange di provenienza
    * @return la lista di righe di movimento convertite (scambio + commissione), oppure {@code null} se l'elaborazione è stata interrotta, oppure lista vuota se {@code jsonList} è {@code null}
    */
   public static List<String[]> convertTrades(JsonArray jsonList,String Exchange) {
        List<String[]> lista = new ArrayList<>();
        
         // Ordiniamo per completeTime (servono per avere gruppi ordinati)
        List<JsonObject> objects = new ArrayList<>();
        if (jsonList==null)return lista;
        for (JsonElement el : jsonList) {
            objects.add(el.getAsJsonObject());
        }
        objects.sort((o1, o2) -> {
            long t1 = Long.parseLong(o1.get("timestamp").getAsString());
            long t2 = Long.parseLong(o2.get("timestamp").getAsString());
            return Long.compare(t1, t2);
        });
        
        
        
        
        int totMov = 1;
        int i = 1;
        String OldData="0";

        for (JsonElement el : objects) {
            if(Principale.InterrompiCiclo)return null;
            JSONObject obj = new JSONObject(el.toString());
            Moneta mu=new Moneta();
            Moneta me=new Moneta();
            
            String verso = obj.optString("side", "");
            String Simboli[] = obj.optString("symbol", "").split("/");
            if (verso.equalsIgnoreCase("sell"))
            {
                mu.Moneta=Simboli[0];
                mu.Qta=obj.getJSONObject("info").optString("qty", "");
                mu.Tipo = (mu.Moneta.equalsIgnoreCase("EUR") || mu.Moneta.equalsIgnoreCase("USD")) ? "FIAT" : "Crypto";
                me.Moneta=Simboli[1];
                me.Qta=obj.getJSONObject("info").optString("quoteQty", "");
                me.Tipo = (me.Moneta.equalsIgnoreCase("EUR") || me.Moneta.equalsIgnoreCase("USD")) ? "FIAT" : "Crypto";
            }
            else
            {
                mu.Moneta=Simboli[1];
                mu.Qta=obj.getJSONObject("info").optString("quoteQty", "");
                mu.Tipo = (mu.Moneta.equalsIgnoreCase("EUR") || mu.Moneta.equalsIgnoreCase("USD")) ? "FIAT" : "Crypto";
                me.Moneta=Simboli[0];
                me.Qta=obj.getJSONObject("info").optString("qty", "");
                me.Tipo = (me.Moneta.equalsIgnoreCase("EUR") || me.Moneta.equalsIgnoreCase("USD")) ? "FIAT" : "Crypto";
            }
            
            mu.Qta=new BigDecimal(mu.Qta).abs().stripTrailingZeros().multiply(new BigDecimal(-1)).toPlainString();
            me.Qta=new BigDecimal(me.Qta).abs().stripTrailingZeros().toPlainString();
            
            Moneta mc=new Moneta();
            mc.Moneta = obj.getJSONObject("fee").optString("currency", "");
            mc.Qta = new BigDecimal(obj.getJSONObject("fee").optString("cost", "")).stripTrailingZeros().toPlainString();
            mc.Tipo = (mc.Moneta.equalsIgnoreCase("EUR") || mc.Moneta.equalsIgnoreCase("USD")) ? "FIAT" : "Crypto";
            String Time = obj.optString("timestamp", "");
            //String completeTime = obj.optString("completeTime", insertTime);

            long time = Long.parseLong(Time);
            String data = FunzioniDate.ConvertiDatadaLongAlSecondo(time);
            //Questo serve per incrementae il numero sull'id in caso di movimenti contemporanei
            //Altrimenti andrei a sovrascrivere il movimento precedente
            if (OldData.equals(data))totMov++;
            else {
                totMov=1;
                OldData=data;
            }
            


            String[] RT = MovimentiCrypto.creaMovimento(mu, me, Exchange, "Principale",
                    time, null, null, totMov, i, null,
                    null, "A", null, null, null);
            if (RT != null) {
                RT[2] = "1 di 2";                                        // Numero movimenti
                RT[39] = "A"; //Fonte dati A = API Exchange
                Importazioni.RiempiVuotiArray(RT);
                lista.add(RT);
            }

            //SECONDA PARTE RELATIVA ALLE FEE
            mc.Qta=new BigDecimal(mc.Qta).abs().multiply(new BigDecimal(-1)).toPlainString();
            String[] RTPrincipale = RT; //il movimento a cui appartiene la commissione che segue
            RT = MovimentiCrypto.creaMovimento(mc, null, Exchange, "Principale",
                    time, null, null, totMov, 2, null,
                    null, "A", null, "COMMISSIONE", null);
            if (RT != null) {
                RT[2] = "2 di 2";                                        // Numero movimenti
                RT[39] = "A"; //Fonte dati A = API Exchange
                Importazioni.RiempiVuotiArray(RT);
                lista.add(RT);
                CommissioniCollegate.Collega(RTPrincipale, RT);
            }
        }

        return lista;
    }     
   
      /**
       * Converte un array JSON di conversioni "small asset" (dust) Binance nelle righe di movimento standard
       * dell'applicazione (scambio tra le due monete + relativa commissione di servizio).
       * @param jsonList array JSON delle conversioni grezze, oppure {@code null}
       * @param Exchange nome dell'exchange di provenienza
       * @return la lista di righe di movimento convertite, oppure {@code null} se l'elaborazione è stata interrotta, oppure lista vuota se {@code jsonList} è {@code null}
       */
      public static List<String[]> convertBinanceConversioniSmall(JsonArray jsonList,String Exchange) {
        List<String[]> lista = new ArrayList<>();
         // Ordiniamo per completeTime (servono per avere gruppi ordinati)
        List<JsonObject> objects = new ArrayList<>();
        if (jsonList==null)return lista;
        for (JsonElement el : jsonList) {
           // System.out.println("Conversioni!!!"+jsonList);
            objects.add(el.getAsJsonObject());
        }
        objects.sort((o1, o2) -> {
            long t1 = Long.parseLong(o1.get("operateTime").getAsString());
            long t2 = Long.parseLong(o2.get("operateTime").getAsString());
            return Long.compare(t1, t2);
        });
        
        
        
        
        int totMov = 1;
        int i = 1;
        String OldData="0";

        for (JsonElement el : objects) {
            if(Principale.InterrompiCiclo)return null;
            //System.out.println("Conversioni!!! : "+el);
            JSONObject obj = new JSONObject(el.toString());
            Moneta mu=new Moneta();
            Moneta me=new Moneta();
            
            
          //  String Simboli[] = obj.optString("symbol", "").split("/");

                mu.Moneta=obj.optString("fromAsset", "");
                mu.Qta=obj.optString("amount", "");
                mu.Tipo = (mu.Moneta.equalsIgnoreCase("EUR") || mu.Moneta.equalsIgnoreCase("USD")) ? "FIAT" : "Crypto";
                me.Moneta=obj.optString("toAsset", "");
                me.Qta=obj.optString("transferedAmount", "");
                me.Tipo = (me.Moneta.equalsIgnoreCase("EUR") || me.Moneta.equalsIgnoreCase("USD")) ? "FIAT" : "Crypto";
 

            mu.Qta=new BigDecimal(mu.Qta).abs().stripTrailingZeros().multiply(new BigDecimal(-1)).toPlainString();
            me.Qta=new BigDecimal(me.Qta).abs().stripTrailingZeros().toPlainString();
            
            Moneta mc=new Moneta();
            mc.Moneta = obj.optString("toAsset", "");
            mc.Qta = new BigDecimal(obj.optString("serviceChargeAmount", "")).stripTrailingZeros().toPlainString();
            mc.Tipo = (mc.Moneta.equalsIgnoreCase("EUR") || mc.Moneta.equalsIgnoreCase("USD")) ? "FIAT" : "Crypto";
            
            String Time = obj.optString("operateTime", "");
            //String completeTime = obj.optString("completeTime", insertTime);

            long time = Long.parseLong(Time);
            String data = FunzioniDate.ConvertiDatadaLongAlSecondo(time);
            //Questo serve per incrementae il numero sull'id in caso di movimenti contemporanei
            //Altrimenti andrei a sovrascrivere il movimento precedente
            if (OldData.equals(data))totMov++;
            else {
                totMov=1;
                OldData=data;
            }
            


            String[] RT = MovimentiCrypto.creaMovimento(mu, me, Exchange, "Principale",
                    time, null, null, totMov, i, null,
                    null, "A", null, null, null);
            if (RT != null) {
                RT[2] = i + " di " + totMov;                             // Numero movimenti
                RT[7] = "asset/dribblet (API)";                          // Causale originale
                RT[39] = "A"; //Fonte dati A = API Exchange
                Importazioni.RiempiVuotiArray(RT);
                lista.add(RT);
            }

            //SECONDA PARTE RELATIVA ALLE FEE
            mc.Qta=new BigDecimal(mc.Qta).abs().multiply(new BigDecimal(-1)).toPlainString();
            String[] RTPrincipale = RT; //il movimento a cui appartiene la commissione che segue
            RT = MovimentiCrypto.creaMovimento(mc, null, Exchange, "Principale",
                    time, null, null, totMov, 2, null,
                    null, "A", null, "COMMISSIONE", null);
            if (RT != null) {
                RT[2] = i + " di " + totMov;                             // Numero movimenti
                RT[7] = "asset/dribblet (API)";                          // Causale originale
                RT[39] = "A"; //Fonte dati A = API Exchange
                Importazioni.RiempiVuotiArray(RT);
                lista.add(RT);
                CommissioniCollegate.Collega(RTPrincipale, RT);
            }
        }

        return lista;
    }
   
        /**
         * Converte un array JSON di conversioni della feature Binance Convert (senza commissione separata,
         * a differenza di {@link #convertBinanceConversioniSmall}) nelle righe di movimento standard dell'applicazione.
         * @param jsonList array JSON delle conversioni grezze, oppure {@code null}
         * @param Exchange nome dell'exchange di provenienza
         * @return la lista di righe di movimento convertite, oppure {@code null} se l'elaborazione è stata interrotta, oppure lista vuota se {@code jsonList} è {@code null}
         */
        public static List<String[]> convertBinanceConversioni(JsonArray jsonList,String Exchange) {
        List<String[]> lista = new ArrayList<>();
         // Ordiniamo per completeTime (servono per avere gruppi ordinati)
        List<JsonObject> objects = new ArrayList<>();
        if (jsonList==null)return lista;
        for (JsonElement el : jsonList) {
           // System.out.println("Conversioni!!!"+jsonList);
            objects.add(el.getAsJsonObject());
        }
        objects.sort((o1, o2) -> {
            long t1 = Long.parseLong(o1.get("createTime").getAsString());
            long t2 = Long.parseLong(o2.get("createTime").getAsString());
            return Long.compare(t1, t2);
        });
        
        
        
        
        int totMov = 1;
        int i = 1;
        String OldData="0";

        for (JsonElement el : objects) {
            if(Principale.InterrompiCiclo)return null;
            //System.out.println("Conversioni!!! : "+el);
            JSONObject obj = new JSONObject(el.toString());
            Moneta mu=new Moneta();
            Moneta me=new Moneta();
            
            
          //  String Simboli[] = obj.optString("symbol", "").split("/");

                mu.Moneta=obj.optString("fromAsset", "");
                mu.Qta=obj.optString("fromAmount", "");
                mu.Tipo = (mu.Moneta.equalsIgnoreCase("EUR") || mu.Moneta.equalsIgnoreCase("USD")) ? "FIAT" : "Crypto";
                me.Moneta=obj.optString("toAsset", "");
                me.Qta=obj.optString("toAmount", "");
                me.Tipo = (me.Moneta.equalsIgnoreCase("EUR") || me.Moneta.equalsIgnoreCase("USD")) ? "FIAT" : "Crypto";
 

            mu.Qta=new BigDecimal(mu.Qta).abs().stripTrailingZeros().multiply(new BigDecimal(-1)).toPlainString();
            me.Qta=new BigDecimal(me.Qta).abs().stripTrailingZeros().toPlainString();
                      
            String Time = obj.optString("operateTime", "");
            if (Time.isBlank())Time=obj.optString("createTime", "");
            //String completeTime = obj.optString("completeTime", insertTime);

            long time = Long.parseLong(Time);
            String data = FunzioniDate.ConvertiDatadaLongAlSecondo(time);
            //Questo serve per incrementae il numero sull'id in caso di movimenti contemporanei
            //Altrimenti andrei a sovrascrivere il movimento precedente
            if (OldData.equals(data))totMov++;
            else {
                totMov=1;
                OldData=data;
            }
            


            String[] RT = MovimentiCrypto.creaMovimento(mu, me, Exchange, "Principale",
                    time, null, null, totMov, i, null,
                    null, "A", null, null, null);
            if (RT != null) {
                RT[2] = i + " di " + totMov;                             // Numero movimenti
                RT[7] = "convert/tradeFlow (API)";                       // Causale originale
                RT[39] = "A"; //Fonte dati A = API Exchange
                Importazioni.RiempiVuotiArray(RT);
                lista.add(RT);
            }
        }

        return lista;
    }
    
   /**
    * Converte un array JSON di reward Simple Earn (flessibile o bloccato) Binance nelle righe di movimento
    * standard dell'applicazione, classificate come reward in entrata.
    * @param jsonList array JSON delle reward Earn grezze, oppure {@code null}
    * @param Exchange nome dell'exchange di provenienza
    * @return la lista di righe di movimento convertite, oppure {@code null} se l'elaborazione è stata interrotta, oppure lista vuota se {@code jsonList} è {@code null}
    */
   public static List<String[]> convertBinanceEarn(JsonArray jsonList,String Exchange) {
        List<String[]> lista = new ArrayList<>();
        
         // Ordiniamo per completeTime (servono per avere gruppi ordinati)
        List<JsonObject> objects = new ArrayList<>();
        if (jsonList==null)return lista;
        for (JsonElement el : jsonList) {
            objects.add(el.getAsJsonObject());
        }
        objects.sort((o1, o2) -> {
            long t1 = Long.parseLong(
                o1.get("time").getAsString()
            );
            long t2 = Long.parseLong(
                o2.get("time").getAsString()
            );
            return Long.compare(t1, t2);
        });
        
        
        
        
        int totMov = 1;
        int i = 1;
        String OldData="0";

        for (JsonElement el : objects) {
            if(Principale.InterrompiCiclo)return null;
            JSONObject obj = new JSONObject(el.toString());

            String coin = obj.optString("asset", "");
            String amount = obj.optString("amount", "");
            amount = obj.optString("rewards", amount);
            String tipo = obj.optString("type", "");
            String insertTime = obj.optString("time", "");


            long time = Long.parseLong(insertTime);
            String data = FunzioniDate.ConvertiDatadaLongAlSecondo(time);
            //Questo serve per incrementae il numero sull'id in caso di movimenti contemporanei
            //Altrimenti andrei a sovrascrivere il movimento precedente
            if (OldData.equals(data))totMov++;
            else {
                totMov=1;
                OldData=data;
            }
            


            
            // Tipo moneta: se c'è l'address --> Crypto
            // se non c'è l'address --> FIAT solo se coin = EUR o USD
            String tipoMoneta;
                if (coin.equalsIgnoreCase("EUR") || coin.equalsIgnoreCase("USD")) {
                    tipoMoneta = "FIAT";
                } else {
                    tipoMoneta = "Crypto";
                }
            

            Moneta Mon=new Moneta();
            Mon.Moneta=coin;
            Mon.Tipo=tipoMoneta;
            Mon.Qta=amount;

            String[] RT = MovimentiCrypto.creaMovimento(null, Mon, Exchange, "Principale",
                    time, null, null, totMov, i, null,
                    null, "A", null, tipoMoneta.equals("FIAT") ? null : "EARN", null);
            if (RT != null) {
                RT[2] = i + " di " + totMov;                             // Numero movimenti
                RT[7] = tipo;                                            // Causale originale
                RT[39] = "A"; //Fonte dati A = API Exchange
                Importazioni.RiempiVuotiArray(RT);
                lista.add(RT);
            }
        }

        return lista;
    }
   
   
      /**
       * Converte un array JSON di asset dividend/reward Binance (ordinati per data di distribuzione) nelle
       * righe di movimento standard dell'applicazione, classificate come reward in entrata.
       * @param jsonList array JSON delle reward grezze, oppure {@code null}
       * @param Exchange nome dell'exchange di provenienza
       * @return la lista di righe di movimento convertite, oppure {@code null} se l'elaborazione è stata interrotta, oppure lista vuota se {@code jsonList} è {@code null}
       */
      public static List<String[]> convertBinanceRewards(JsonArray jsonList,String Exchange) {
        List<String[]> lista = new ArrayList<>();
        
         // Ordiniamo per completeTime (servono per avere gruppi ordinati)
        List<JsonObject> objects = new ArrayList<>();
        if (jsonList==null)return lista;
        for (JsonElement el : jsonList) {
            objects.add(el.getAsJsonObject());
        }
        objects.sort((o1, o2) -> {
            long t1 = Long.parseLong(
                o1.get("divTime").getAsString()
            );
            long t2 = Long.parseLong(
                o2.get("divTime").getAsString()
            );
            return Long.compare(t1, t2);
        });
        
        
        
        
        int totMov = 1;
        int i = 1;
        String OldData="0";

        for (JsonElement el : objects) {
            if(Principale.InterrompiCiclo)return null;
            JSONObject obj = new JSONObject(el.toString());

            String coin = obj.optString("asset", "");
            String amount = obj.optString("amount", "");
            String tipo = obj.optString("enInfo", "");
            String insertTime = obj.optString("divTime", "");
            
            //Queste tipologie non le voglio conteggiare perchè già conteggiate in altro ciclo
            if (!tipo.equalsIgnoreCase("Flexible")&&!tipo.equalsIgnoreCase("Locked")){
//&&!tipo.equalsIgnoreCase("BNB Vault")
            //System.out.println("Inserito " +amount+" "+coin+" - tipologia:"+tipo);

            long time = Long.parseLong(insertTime);
            String data = FunzioniDate.ConvertiDatadaLongAlSecondo(time);
            //Questo serve per incrementae il numero sull'id in caso di movimenti contemporanei
            //Altrimenti andrei a sovrascrivere il movimento precedente
            if (OldData.equals(data))totMov++;
            else {
                totMov=1;
                OldData=data;
            }
            


            
            // Tipo moneta: se c'è l'address --> Crypto
            // se non c'è l'address --> FIAT solo se coin = EUR o USD
            String tipoMoneta;
                if (coin.equalsIgnoreCase("EUR") || coin.equalsIgnoreCase("USD")) {
                    tipoMoneta = "FIAT";
                } else {
                    tipoMoneta = "Crypto";
                }
            

            Moneta Mon=new Moneta();
            Mon.Moneta=coin;
            Mon.Tipo=tipoMoneta;
            Mon.Qta=amount;

            String TipoTr = null;
            if (!tipoMoneta.equals("FIAT")) {
                TipoTr = tipo.toLowerCase().contains("staking") ? "STAKING REWARD" : "EARN";
            }

            String[] RT = MovimentiCrypto.creaMovimento(null, Mon, Exchange, "Principale",
                    time, null, null, totMov, i, null,
                    null, "A", null, TipoTr, null);
            if (RT != null) {
                RT[2] = i + " di " + totMov;                             // Numero movimenti
                RT[7] = tipo;                                            // Causale originale
                RT[39] = "A"; //Fonte dati A = API Exchange
                Importazioni.RiempiVuotiArray(RT);
                lista.add(RT);
            }
        }
}
        return lista;
    }
   
   
   
   

    /** Una riga da creare con {@link MovimentiCrypto#creaMovimento}: le monete, l'istante e come classificarla. */
    private record VoceBinance(long Istante, Moneta Uscita, Moneta Entrata, String Causale, String TipoTr, String Prezzo) {}

    /**
     * Converte la risposta di {@code Scripts/Binance_Staking.js} nelle righe di movimento, con le stesse forme che
     * l'import del CSV ({@code Binance CSV.json}) dà alle stesse operazioni:
     * <ul>
     * <li>staking SOL e ETH, sottoscrizione di RWUSD: uno scambio a due gambe (SOL→BNSOL, ETH→WBETH, USDC→RWUSD);</li>
     * <li>riscatto di WBETH: uno scambio unico all'accredito dell'ETH, come la riga "WBETH2.0 - Redemption Unfreeze
     * and Transfer" del CSV;</li>
     * <li>riscatto di BNSOL e di RWUSD: due righe a una gamba, l'uscita alla richiesta e l'entrata all'accredito
     * giorni dopo, come "Deduction"/"Distribute" del CSV, da abbinare poi come scambio differito;</li>
     * <li>"Tax Payment" di Binance Pay (orderType TAX): uscita delle monete usate come cash out, al valore in euro
     * del pagamento;</li>
     * <li>gli altri pagamenti Binance Pay (invii fra utenti, negozi, rimborsi, crypto box): depositi e prelievi da
     * classificare a mano, una riga per moneta mossa, come le righe "Transfer" con nota "Binance Pay" del CSV.</li>
     * </ul>
     * Si importano solo le operazioni riuscite. Un riscatto si importa se il suo accredito cade da {@code inizio} in
     * poi: lo script li cerca da 30 giorni prima per riprendere quelli in corso all'ultimo scaricamento, e quelli
     * accreditati prima sono già in archivio (reimportarli, con la sovrascrittura del ramo Binance, annullerebbe lo
     * scambio differito fatto dall'utente).
     * @param o l'oggetto {@code Binance_Staking}, oppure {@code null}
     * @param Exchange nome dell'exchange di provenienza
     * @return le righe convertite, mai {@code null}
     */
    public static List<String[]> convertBinanceStaking(JsonObject o, String Exchange) {
        List<String[]> lista = new ArrayList<>();
        if (o == null) return lista;
        long Inizio = o.has("inizio") ? o.get("inizio").getAsLong() : 0L;
        List<VoceBinance> Voci = new ArrayList<>();

        for (String Chiave : new String[]{"solStaking", "ethStaking", "rwusdSottoscrizioni"}) {
            String Causale = Chiave.startsWith("sol") ? "SOL Staking - Purchase (API)"
                    : Chiave.startsWith("eth") ? "WBETH2.0 - Staking (API)" : "RWUSD - Subscription (API)";
            String CampoArrivo = Chiave.startsWith("rwusd") ? "receive" : "distribute";
            for (JsonObject r : RigheBinance(o, Chiave)) {
                long t = LungoBinance(r, "time");
                if (!RiuscitoBinance(r) || t < Inizio) continue;
                Voci.add(new VoceBinance(t, MonetaBinance(r, "asset", "amount", true),
                        MonetaBinance(r, CampoArrivo + "Asset", CampoArrivo + "Amount", false), Causale, null, null));
            }
        }
        for (JsonObject r : RigheBinance(o, "ethRiscatti")) {
            long Arrivo = LungoBinance(r, "arrivalTime");
            if (!RiuscitoBinance(r) || Arrivo < Inizio) continue;
            Voci.add(new VoceBinance(Arrivo, MonetaBinance(r, "asset", "amount", true),
                    MonetaBinance(r, "distributeAsset", "distributeAmount", false),
                    "WBETH2.0 - Redemption Unfreeze and Transfer (API)", null, null));
        }
        for (String Chiave : new String[]{"solRiscatti", "rwusdRiscatti"}) {
            String Nome = Chiave.startsWith("sol") ? "SOL Staking Redemption" : "RWUSD - Redemption";
            String CampoArrivo = Chiave.startsWith("rwusd") ? "receive" : "distribute";
            for (JsonObject r : RigheBinance(o, Chiave)) {
                long Arrivo = LungoBinance(r, "arrivalTime");
                if (!RiuscitoBinance(r) || Arrivo < Inizio) continue;
                Voci.add(new VoceBinance(LungoBinance(r, "time"), MonetaBinance(r, "asset", "amount", true), null,
                        Nome + " - Deduction (API)", null, null));
                Voci.add(new VoceBinance(Arrivo, null, MonetaBinance(r, CampoArrivo + "Asset", CampoArrivo + "Amount", false),
                        Nome + " - Distribute (API)", null, null));
            }
        }
        for (JsonObject r : RigheBinance(o, "pay")) {
            long t = LungoBinance(r, "transactionTime");
            if (t < Inizio) continue;
            boolean HaFondi = r.has("fundsDetail") && r.get("fundsDetail").isJsonArray()
                    && !r.getAsJsonArray("fundsDetail").isEmpty();
            if ("TAX".equalsIgnoreCase(Testo(r, "orderType"))) {
                if (!HaFondi) continue;
                JsonArray Fondi = r.getAsJsonArray("fundsDetail");
                //Il valore in euro e' quello del pagamento, se le monete usate sono una sola
                String Prezzo = Fondi.size() == 1 && "EUR".equalsIgnoreCase(Testo(r, "currency")) ? Testo(r, "amount") : null;
                for (JsonElement f : Fondi) {
                    if (!f.isJsonObject()) continue;
                    Voci.add(new VoceBinance(t, MonetaBinance(f.getAsJsonObject(), "currency", "amount", true), null,
                            "Tax Payment (API)", "CASHOUT O SIMILARE", Prezzo));
                }
                continue;
            }
            //Tutti gli altri (invii fra utenti, negozi, rimborsi, crypto box): depositi e prelievi da classificare a mano,
            //come le righe "Transfer" con nota "Binance Pay" del file CSV. Il segno di amount dice la direzione, le monete
            //mosse sono in fundsDetail (un pagamento puo' usarne piu' d'una), altrimenti in currency/amount.
            boolean Uscita = Funzioni.isNegativo(Testo(r, "amount"));
            String Causale = CausalePayBinance(r);
            List<JsonObject> Fondi = new ArrayList<>();
            if (HaFondi) {
                for (JsonElement f : r.getAsJsonArray("fundsDetail")) if (f.isJsonObject()) Fondi.add(f.getAsJsonObject());
            } else {
                Fondi.add(r);
            }
            for (JsonObject f : Fondi) {
                Moneta m = MonetaBinance(f, "currency", "amount", Uscita);
                if (m.Moneta.isBlank() || m.Qta.isBlank() || new BigDecimal(m.Qta).signum() == 0) continue;
                Voci.add(new VoceBinance(t, Uscita ? m : null, Uscita ? null : m, Causale, null, null));
            }
        }

        //Numerazione per istante come negli altri convertitori: ordinare prima la rende indipendente dall'ordine
        //delle sezioni della risposta
        Voci.sort(Comparator.comparingLong(VoceBinance::Istante));
        String OldData = "";
        int totMov = 0;
        for (VoceBinance v : Voci) {
            if (Principale.InterrompiCiclo) return lista;
            String data = FunzioniDate.ConvertiDatadaLongAlSecondo(v.Istante());
            totMov = data.equals(OldData) ? totMov + 1 : 1;
            OldData = data;
            String[] RT = MovimentiCrypto.creaMovimento(v.Uscita(), v.Entrata(), Exchange, "Principale",
                    v.Istante(), v.Prezzo(), v.Prezzo() == null ? null : "Binance Pay", totMov, 1, null,
                    null, "A", null, v.TipoTr(), null);
            if (RT != null) {
                RT[2] = "1 di " + totMov;
                RT[7] = v.Causale();
                RT[39] = "A"; //Fonte dati A = API Exchange
                Importazioni.RiempiVuotiArray(RT);
                lista.add(RT);
            }
        }
        return lista;
    }

    /**
     * Ciò che lo scaricamento di {@code Binance_Staking.js} non ha potuto importare, da mostrare all'utente: gli
     * endpoint che Binance ha rifiutato.
     * @param o l'oggetto {@code Binance_Staking}, oppure {@code null}
     * @return righe di testo, vuota se non c'è nulla da segnalare
     */
    static List<String> AvvisiBinanceStaking(JsonObject o) {
        List<String> Avvisi = new ArrayList<>();
        if (o == null) return Avvisi;
        if (o.has("nonDisponibili") && o.get("nonDisponibili").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("nonDisponibili").entrySet()) {
                Avvisi.add("non letto da Binance: " + e.getKey() + " (" + e.getValue().getAsString() + ")");
            }
        }
        return Avvisi;
    }

    /**
     * Giorni di storico dei trade spot che Binance restituisce via API. Limite non documentato, verificato il
     * 2026-11-06 su un conto con trade dal 2023: {@code myTrades} (con {@code startTime}, con {@code endTime}, con
     * {@code fromId} 0, con la finestra esatta di 24 ore) e {@code allOrders} (anche con {@code orderId} 0) non
     * restituivano nulla prima del 2025, mentre un trade di 21 mesi prima c'era.
     */
    static final long STORICO_TRADE_BINANCE_GIORNI = 730;

    /**
     * L'avviso per i trade spot che Binance non restituisce più, se lo scaricamento parte da prima del suo storico.
     * Senza, un token comprato e rivenduto per intero in quel periodo sparirebbe senza che il controllo delle
     * giacenze lo veda.
     * @param startDate data di inizio dello scaricamento, millisecondi epoch
     * @param adesso istante attuale, millisecondi epoch
     * @return la riga da aggiungere agli avvisi, oppure {@code null} se lo scaricamento è tutto nello storico
     */
    static String AvvisoTradeOltreStoricoBinance(long startDate, long adesso) {
        long Limite = adesso - STORICO_TRADE_BINANCE_GIORNI * 24L * 60 * 60 * 1000;
        if (startDate >= Limite) return null;
        return "trade spot anteriori al " + DataAvvisoBinance(Limite) + " circa: Binance li restituisce via API solo per gli"
                + " ultimi due anni, vanno importati dal file CSV della cronologia delle transazioni";
    }

    /** Giorni di storico di Binance Pay ({@code pay/transactions}): 18 mesi secondo la documentazione di Binance. */
    static final long STORICO_PAY_BINANCE_GIORNI = 540;

    /**
     * Come {@link #AvvisoTradeOltreStoricoBinance}, per i pagamenti Binance Pay.
     * @param startDate data di inizio dello scaricamento, millisecondi epoch
     * @param adesso istante attuale, millisecondi epoch
     * @return la riga da aggiungere agli avvisi, oppure {@code null} se lo scaricamento è tutto nello storico
     */
    static String AvvisoPayOltreStoricoBinance(long startDate, long adesso) {
        long Limite = adesso - STORICO_PAY_BINANCE_GIORNI * 24L * 60 * 60 * 1000;
        if (startDate >= Limite) return null;
        return "pagamenti Binance Pay anteriori al " + DataAvvisoBinance(Limite) + ": Binance li restituisce via API solo"
                + " per gli ultimi 18 mesi, vanno importati dal file CSV della cronologia delle transazioni";
    }

    private static String DataAvvisoBinance(long Istante) {
        return java.time.Instant.ofEpochMilli(Istante).atZone(java.time.ZoneId.of("Europe/Rome")).toLocalDate()
                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    /**
     * Causale di un pagamento Binance Pay importato come deposito o prelievo: tipo e identificativo, lo stesso che il
     * file CSV scrive nella nota ({@code Binance Pay - P_...}). Niente dati della controparte.
     */
    private static String CausalePayBinance(JsonObject r) {
        String Tipo = Testo(r, "orderType");
        String Id = Testo(r, "transactionId");
        return "Binance Pay - " + (Tipo.isBlank() ? "?" : Tipo) + (Id.isBlank() ? "" : " " + Id) + " (API)";
    }

    private static List<JsonObject> RigheBinance(JsonObject o, String Chiave) {
        List<JsonObject> Righe = new ArrayList<>();
        if (o == null || !o.has(Chiave) || !o.get(Chiave).isJsonArray()) return Righe;
        for (JsonElement e : o.getAsJsonArray(Chiave)) if (e.isJsonObject()) Righe.add(e.getAsJsonObject());
        return Righe;
    }

    private static String Testo(JsonObject r, String Campo) {
        return r.has(Campo) && !r.get(Campo).isJsonNull() ? r.get(Campo).getAsString() : "";
    }

    private static long LungoBinance(JsonObject r, String Campo) {
        try {
            return Long.parseLong(Testo(r, Campo));
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    private static boolean RiuscitoBinance(JsonObject r) {
        String Stato = Testo(r, "status");
        return Stato.isBlank() || Stato.equalsIgnoreCase("SUCCESS");
    }

    /** La moneta di un campo di Binance, con la quantità resa negativa per l'uscita. */
    private static Moneta MonetaBinance(JsonObject r, String CampoMoneta, String CampoQta, boolean Uscita) {
        Moneta m = new Moneta();
        m.Moneta = Testo(r, CampoMoneta);
        m.Tipo = m.Moneta.equalsIgnoreCase("EUR") || m.Moneta.equalsIgnoreCase("USD") ? "FIAT" : "Crypto";
        try {
            BigDecimal q = new BigDecimal(Testo(r, CampoQta)).abs().stripTrailingZeros();
            m.Qta = (Uscita ? q.negate() : q).toPlainString();
        } catch (NumberFormatException ex) {
            m.Qta = "";
        }
        return m;
    }

    
}

