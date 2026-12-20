---
layout: default
title: Esportazione e importazione da CSV
---

# Esportazione dei file CSV dalle varie piattaforme

- [Introduzione](#introduzione)
- [Crypto.com App](#cryptocom-app)
- [Crypto.com Exchange](#cryptocom-exchange)
- [Binance](#binance)
- [OKX](#okx)
- [CoinTracking.info](#cointrackinginfo)
- [Import CSV sul software Giacenze Crypto](#import-csv-sul-software-giacenze-crypto)

## Introduzione {#introduzione}

Questa guida spiega passo passo come estrarre i file CSV dalle varie piattaforme, per poi importarli nel
programma.

> Per **Binance**, **OKX** e **Bitget** esiste anche la strada dello scaricamento diretto **dalle API**
> (pulsante *Exchange API* della scheda dei movimenti), in genere più completa e più comoda del CSV: si veda
> [Avvertenze e problemi noti](avvertenze-problemi-noti.html). La chiave API da creare sul sito dell'exchange
> va sempre impostata in **sola lettura**, senza permessi di trading né di prelievo: al programma basta
> leggere i movimenti.

> Quali file servono per ogni exchange, quali file accessori scaricare (per esempio per Simple Earn,
> Dual Investment e Auto-Invest di Binance) e in che ordine importarli è spiegato in
> [Particolarità degli import per exchange](particolarita-exchange.html).

## Crypto.com App {#cryptocom-app}

Per scaricare il file dall'app di Crypto.com seguire questi passaggi.

![Sezione Conti dell'app](immagini/export-import-csv/01.jpg)

1. Aprire l'app e andare nella sezione **Conti**.
2. Premere il tasto in alto a destra, rappresentato da un orologio con il dollaro.

![Cronologia delle transazioni](immagini/export-import-csv/02.jpg)

3. Premere su **Crypto Wallet**: si aprirà la cronologia delle transazioni.

![Icona di esportazione](immagini/export-import-csv/03.jpg)

4. Premere sull'**icona in alto a destra**, rappresentata da un quadrato con una freccia.

![Scelta del periodo](immagini/export-import-csv/04.jpg)

5. Assicurarsi che sia selezionato **Crypto Wallet**, scegliere le **date** in base alle proprie esigenze
   e premere **Esporta in CSV**.

![Download del file](immagini/export-import-csv/05.jpg)

6. Una volta terminata l'esportazione, premere **Scarica**.

## Crypto.com Exchange {#cryptocom-exchange}

Da Crypto.com Exchange si possono scaricare due tipi di file: il **file delle transazioni** e il
**report mensile**.

> **NB** — il programma può importare entrambi, ma è importante scegliere e utilizzare **una sola
> tipologia per ogni periodo**, per evitare dati doppi e incoerenti.

### 1 – Come esportare il file delle transazioni {#1--come-esportare-il-file-delle-transazioni}

1. Collegarsi all'exchange da PC e andare nella sezione **Ordini**.
2. Selezionare la linguetta **Transazioni** e scegliere **Tutte le transazioni**.
3. Impostare nel **calendario** le date di cui si necessita l'importazione (massimo 180 giorni).
4. Premere il pulsante **Esporta**.

![Sezione Ordini - Transazioni](immagini/export-import-csv/06.png)

5. Premere su **Esporta CSV** (l'esportazione può durare parecchi minuti).

![Finestra di esportazione](immagini/export-import-csv/07.png)

6. Una volta terminato, il file si trova nella sezione **Esporta Storico** della stessa maschera.

![Esporta Storico](immagini/export-import-csv/08.png)

7. Premere **Scarica** per salvare il file sul PC.

### 2 – Come esportare i file dei movimenti mensili {#2--come-esportare-i-file-dei-movimenti-mensili}

1. Collegarsi all'exchange da PC e andare nella sezione **Ordini**.
2. Premere sulla linguetta **Transazioni** e selezionare **Estratti mensili**.
3. Su ogni riga premere **CSV** per scaricare il file.

![Estratti mensili](immagini/export-import-csv/09.png)

## Binance {#binance}

Da Binance si possono scaricare due tipi di file: il **file delle transazioni** e il
**report finanziario**.

I file accessori di Binance (Simple Earn Flessibile, Dual Investment, Auto-Invest), quando servono e in
che ordine importarli sono descritti in
[Particolarità degli import per exchange](particolarita-exchange.html#binance).

> **NB** — dalle prove fatte durante il 2025 il file delle transazioni risulta più accurato nei
> movimenti.
>
> **NB2** — anche qui è importante utilizzare **una sola tipologia per ogni periodo**, per evitare dati
> doppi e incoerenti.

### 1 – Come esportare il file delle transazioni {#1--come-esportare-il-file-delle-transazioni-2}

![Menù Portafoglio](immagini/export-import-csv/10.png)

1. Premere sull'icona a forma di portafoglio in alto a destra.
2. Premere su **Storico Asset**.

![Esporta i registri delle transazioni](immagini/export-import-csv/11.png)

3. Nella schermata che si apre premere sull'**icona in alto a destra**, un riquadro con una freccia.
4. Selezionare l'opzione **Esporta i registri delle transazioni**.

![Parametri dell'esportazione](immagini/export-import-csv/12.png)

5. Nella maschera che si apre fare attenzione ai parametri evidenziati in rosso: in alto a destra
   selezionare **UTC** (il fuso orario da utilizzare), scegliere il periodo da esportare premendo
   **Personalizza**, scegliere **CSV** come tipo di file e premere **Genera**.

![Stato della generazione](immagini/export-import-csv/13.png)

6. Nella parte bassa della finestra comparirà una riga con stato **Generando**: non serve aspettare, si
   può chiudere e tornare più tardi nella stessa maschera, dove comparirà **Scarica** accanto allo stato.

> **NB** — il programma tenta di individuare il fuso orario dal nome del file: se possibile, non
> rinominarlo.

### 2 – Come esportare il report finanziario {#2--come-esportare-il-report-finanziario}

1. Nel menù a sinistra premere su **Account**.
2. Premere su **Report finanziari**.
3. Selezionare il periodo desiderato e premere **Visualizza**: il file verrà scaricato.

> **NB** — i file di questa sezione vengono generati una volta all'anno.

![Report finanziari](immagini/export-import-csv/14.png)

## OKX {#okx}

Per OKX la strada consigliata è lo **scaricamento dalle API** (chiave in **sola lettura**, secret e passphrase
con il pulsante *Exchange API* della scheda dei movimenti), che recupera i conti Funding e Trading, i rendimenti di Simple Earn e, su richiesta,
l'archivio storico trimestrale che risale fino al 2021.

Restano comunque disponibili le due configurazioni di importazione **OKX_Funding** e **OKX_Trading** per
i file CSV esportati dal sito: in quel caso vanno esportati **entrambi** i conti, perché ciascun file
contiene solo una parte dei movimenti.

## Bitget {#bitget}

Anche per Bitget la strada consigliata è lo **scaricamento dalle API**, con il pulsante *Exchange API* della
scheda dei movimenti. Sul sito di
Bitget la chiave va creata con il solo permesso **Tax** in lettura, che basta a leggere tutto lo storico del
conto spot, interessi di Earn compresi. La passphrase va inserita solo se la chiave ne ha una.

Rispetto al file CSV l'API dà l'orario esatto di ogni movimento. L'export CSV di Bitget invece scrive gli
orari con uno scostamento che cambia da un export all'altro (un'ora o due rispetto all'ora UTC con cui il
programma li legge), e può fermarsi qualche ora prima della fine del periodo richiesto. Per questo i
movimenti importati da CSV e quelli scaricati dalle API non si riconoscono fra loro: chi passa alle API deve
prima eliminare i movimenti Bitget importati da CSV, altrimenti entrerebbero due volte.

I fondi mandati a un **trading bot** e quelli che ne rientrano diventano depositi e prelievi da
classificare. Le operazioni interne ai bot non sono disponibili, né nelle API né nel file CSV, e non vengono
importate. Movimenti dei conti futures, margin e P2P vengono solo segnalati nel resoconto, non importati.

## CoinTracking.info {#cointrackinginfo}

Uno dei modi per importare i dati di exchange o blockchain non supportati direttamente da Giacenze Crypto
è passare da un'altra piattaforma di analisi dei dati: si importano i dati su quella piattaforma, li si
esportano e li si caricano su Giacenze Crypto.

Se si usa **CoinTracking** è opportuno ricordare che l'importazione massiva dei dati è a pagamento:
bisognerà quindi caricare, ad esempio, i dati di un singolo exchange, esportarli, cancellare i dati e
ricominciare il giro con gli exchange mancanti.

Il servizio è raggiungibile all'indirizzo
[cointracking.info](https://cointracking.info/dashboard.php).

1. Importare i dati premendo l'apposito pulsante e seguendo le indicazioni a video.

![Importazione su CoinTracking](immagini/export-import-csv/15.png)

2. Una volta terminata l'importazione premere su **Transazioni**.
3. Premere il pulsante **Export**.

![Esportazione da CoinTracking](immagini/export-import-csv/16.png)

4. Selezionare il formato **CSV**: verrà scaricato il file da importare su Giacenze Crypto.
5. Premere ora il pulsante **Modifica/Elimina di massa**.

![Modifica ed eliminazione di massa](immagini/export-import-csv/17.png)

6. Nella maschera che compare selezionare **eliminare tutte le transazioni** e premere il tasto rosso
   **eliminare le voci selezionate**: in questo modo si potranno ricaricare altri dati ripartendo dal
   punto 1.

![Conferma dell'eliminazione](immagini/export-import-csv/18.png)

## Import CSV sul software Giacenze Crypto {#import-csv-sul-software-giacenze-crypto}

Per importare i dati nel programma procedere come segue.

![Pulsante Carica CSV](immagini/export-import-csv/19.png)

- Premere il pulsante **Carica CSV** presente nella sezione **Transazioni Crypto**.

![Maschera di importazione](immagini/export-import-csv/20.png)

- Selezionare l'exchange dal menù a tendina.
- Decidere se usare l'opzione **Sovrascrivere movimenti già presenti**, che permette di sovrascrivere i
  movimenti già in archivio con quelli del file CSV selezionato. Se però si sta reimportando uno stesso
  periodo è consigliabile cancellare le movimentazioni di quel periodo e reimportarle da capo: i file
  degli exchange, se scaricati in momenti diversi, possono presentare incongruenze pur riferendosi allo
  stesso periodo (orari cambiati, valori ritoccati, ecc.).

![Scelta di tipologia e wallet](immagini/export-import-csv/21.png)

- Se si importa un CSV da una piattaforma come CoinTracking, che gestisce più wallet ed exchange insieme,
  va selezionata anche la tipologia e il **wallet di destinazione** prima di procedere.
- Premere quindi **Seleziona file da importare** per scegliere il file CSV da caricare.

![Resoconto dell'importazione](immagini/export-import-csv/22.png)

- Terminata l'importazione comparirà un resoconto come questo, in cui sono visibili anche gli eventuali
  errori, che è possibile copiare per segnalarli via mail o sul canale Telegram.

> Ogni file importato viene **conservato dal programma in forma compressa** e resta collegato ai
> movimenti che ne derivano: l'elenco si trova in *Analisi Crypto – Gestione Documentale* (oppure in
> *Opzioni – Export – Documenti di origine*), da cui i file possono essere riaperti, esportati o
> eliminati quando non sono più collegati ad alcun movimento.
>
> La tabella ha due colonne di movimenti. *Movimenti* conta quelli che nascono dal file. *Collegati*
> conta quelli che il file non ha creato ma spiega o classifica, come il dettaglio Dual Investment o i
> file Subscription e Redemption dell'Auto-Invest, che completano movimenti del file delle transazioni.
> Eliminando un file da cui nascono dei movimenti, il programma propone di eliminare anche quelli.
> Eliminando un file solo collegato, i movimenti restano e perdono soltanto il collegamento. Nel
> dettaglio di un movimento il file da cui nasce compare come *Documento di origine*, gli altri come
> *Documento collegato*.

### Raccordare un estratto ai movimenti già importati {#raccordare-un-estratto}

Se i movimenti di un exchange sono già in archivio perché sono arrivati da un'altra strada, per esempio dall'API o da un altro file, l'estratto CSV ufficiale non va reimportato: si può **raccordare**. Il file viene conservato fra i documenti e collegato ai movimenti che il programma riconosce, così compare fra i documenti di origine della dichiarazione dell'anno.

In *Analisi Crypto – Gestione Documentale* il pulsante **Raccorda un estratto** apre una finestra in cui:

1. si sceglie la **configurazione** con cui il file è stato importato (la stessa che si userebbe per importarlo)
2. si indica il **nome dell'exchange** usato importando, se la configurazione non lo fissa
3. si scelgono uno o più file, e se il fuso orario non è nella configurazione né nel nome del file il programma lo chiede
4. si preme **Analizza**, che legge i file e dice quanti movimenti riconosce, senza scrivere niente
5. si preme **Collega ai movimenti**

L'analisi riporta, per ogni file, le righe lette, i movimenti ricostruiti, quelli riconosciuti in archivio (da collegare e già collegati), quelli **ambigui** e quelli **senza corrispondenza**.

Come funziona il riconoscimento:

- Il file si legge come in importazione, senza cercare prezzi e senza scrivere movimenti.
- Un movimento del file è lo stesso dell'archivio se hanno in comune l'istante al secondo, il nome dell'exchange e le monete con le quantità. Per questo il **nome dell'exchange** e il **fuso orario** devono essere quelli usati importando: con un nome o un fuso diversi non si riconosce niente.
- Il riconoscimento è **uno a uno**. Se più movimenti dell'archivio hanno la stessa chiave, o più righe del file portano allo stesso movimento, il programma non collega nessuno di loro e li conta fra gli ambigui.
- Un movimento che l'archivio ha in un'altra forma, per esempio un movimento Binance importato dall'API che il CSV descrive in modo diverso, risulta senza corrispondenza.
- Il file è collegato come **documento collegato** e non come origine: i movimenti che lo avevano già come origine non cambiano, e il collegamento riguarda solo il movimento riconosciuto, non quelli generati da una classificazione. Ripetere il raccordo con lo stesso file non duplica niente.
- Se non si riconosce nessun movimento il file non viene archiviato.
- Il raccordo non cambia nessun valore dei movimenti e non richiede un ricalcolo. I collegamenti restano in memoria fino a **Salva** nella scheda *Transazioni Crypto*.

Il raccordo funziona con le configurazioni JSON. I file dell'app Crypto.com e i CSV mensili di Crypto.com Exchange non si raccordano. Per togliere un collegamento si elimina il documento da *Gestione Documentale*: se non ne nascono movimenti, i movimenti restano e perdono soltanto il collegamento.

[Torna all'indice della documentazione](./)
