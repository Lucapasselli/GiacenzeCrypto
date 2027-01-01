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
   **Personalizza**, scegliere **CSV** come tipo di file (dalla versione 2.0 va bene anche **Excel**) e premere **Genera**.

![Stato della generazione](immagini/export-import-csv/13.png)

6. Nella parte bassa della finestra comparirà una riga con stato **Generando**: non serve aspettare, si
   può chiudere e tornare più tardi nella stessa maschera, dove comparirà **Scarica** accanto allo stato.

> **NB** — il programma tenta di individuare il fuso orario dal nome del file: se possibile, non
> rinominarlo. Nel file Excel il fuso è scritto anche dentro, e vale quello.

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

I file si caricano con **Carica un file**, in *Transazioni* e nella *Dashboard*. La finestra dice da dove arriva ogni file e che cosa cambierebbe, e scrive
solo quando premi *Importa*.

![Il pulsante Carica un file](immagini/export-import-csv/19.png)

### Scegliere i file {#scegliere-i-file}

**Trascina i file nella finestra**, anche più di uno insieme, oppure premi *Scegli i file*. Il programma riconosce da solo da dove arrivano, guardando il contenuto e
non il nome.

![La finestra Carica un file](immagini/export-import-csv/20.png)

Se non sai ancora quale file scaricare, scegli la piattaforma a sinistra. In alto ci sono quelle che usi già. A destra trovi i suoi tipi di file, che cosa contiene
ognuno, quale va caricato per primo e quando hai caricato l'ultimo. *Quali file e in che ordine* apre la guida di quella piattaforma, che è una parte di
[Particolarità degli import per exchange](particolarita-exchange.html).

### Controllare prima di importare {#controllare-prima}

Con i file scelti la finestra mostra che cosa succederebbe. Fino a qui non è stato scritto niente.

![Tre file controllati](immagini/export-import-csv/23.png)

- **Nuovi** sono i movimenti che entrerebbero, **Già presenti** quelli che hai già e che restano come sono, **Non riconosciuti** le righe che il programma non sa leggere.
- **Guarda i movimenti** li elenca uno per uno, ancora senza prezzi.
- **Da sapere prima** dice che cosa merita attenzione: righe sconosciute, depositi e prelievi che resteranno da classificare, un file già caricato.
- **Da scegliere** compare quando due file hanno la stessa forma, come i depositi e i prelievi di KuCoin, o quando il programma non riconosce il file. Si sceglie a destra che
  cosa contiene, oppure si toglie il file dall'elenco.
- **Serve il CSV** compare con un foglio di calcolo, per esempio un file Excel. Il programma ne legge uno solo, quello delle [transazioni di Binance](#binance). Gli altri si
  scaricano di nuovo dalla piattaforma scegliendo CSV come tipo di file, e intanto si tolgono dall'elenco. Meglio non salvarli in CSV con Excel, che può cambiare le date e i
  numeri.
- *Non è questo file? Cambia* corregge un riconoscimento sbagliato.
- Se il file non dice in che fuso sono gli orari, la finestra lo chiede.

I file che completano movimenti già importati, per esempio il dettaglio Dual Investment o le spese di una carta, non hanno questi conteggi. Si caricano insieme agli altri e
il programma li legge per ultimi, con la loro conferma o il loro resoconto.

### Sovrascrivere i movimenti già presenti {#sovrascrivere}

**Sovrascrivi i movimenti già presenti** sostituisce i movimenti che hai già con le righe del file. Quelli che avevi classificato tornano da classificare, e la finestra dice
prima quanti sono. Se si sta reimportando uno stesso periodo è consigliabile cancellare le movimentazioni di quel periodo e reimportarle da capo: i file degli exchange, se
scaricati in momenti diversi, possono presentare incongruenze pur riferendosi allo stesso periodo (orari cambiati, valori ritoccati, ecc.).

### CoinTracking e Tatax: di chi sono i movimenti {#di-chi-sono}

Questi servizi raccolgono exchange e wallet diversi, e il loro file non dice di chi sono i movimenti. Va quindi esportato e caricato **un exchange o un wallet per volta**, e
la finestra chiede il nome:

- **Exchange** o **Wallet**: si sceglie dall'elenco, che comincia con i nomi già usati, oppure si scrive un nome nuovo
- **Blockchain**: si scelgono la rete e l'indirizzo, o un nome. Il wallet si chiamerà con tutti e due, per esempio `0x1111…1111 (ETH)`

![Un file di CoinTracking](immagini/export-import-csv/21.png)

> Fino alla versione 1.0.67 i CSV di CoinTracking e Tatax di una blockchain finivano tutti sotto il nome della rete, per esempio `Ethereum (ETH)`, senza l'indirizzo, e quelli
> con un nome scritto a mano sotto `*Nome Personalizzato*`. Se ricarichi uno di quei file la finestra lo riconosce e avvisa: importandolo gli stessi movimenti entrerebbero
> una seconda volta, quindi prima vanno eliminati quelli vecchi.

### Il resoconto {#resoconto}

Finita l'importazione il resoconto dice che cosa è entrato e che cosa resta da fare.

![Il resoconto](immagini/export-import-csv/22.png)

- **Da fare** elenca quello che aspetta te, con il pulsante per farlo: righe non riconosciute, da guardare e se vuoi da inviare all'autore, depositi e prelievi da classificare,
  movimenti senza prezzo, scambi delle pool da confermare. Quello che non fai adesso si può fare anche dopo.
- **Fatto dal programma** elenca quello che ha deciso lui, per poterlo controllare: trasferimenti fra wallet tuoi, scambi che nel file erano su due righe. *Mostra* apre
  l'elenco. Se una coppia è sbagliata, si annulla la classificazione di uno dei due movimenti.
- **Quanto hai adesso** mostra la quantità di ogni moneta prima e dopo. Confrontala con quella che vedi sull'exchange: se non torna, manca qualche movimento.
- **Vedi i movimenti nuovi** apre *Transazioni* con i soli movimenti di quel file. **Salva** li rende definitivi. *Chiudi* li lascia nella tabella, da salvare o annullare quando
  vuoi.

> Ogni file importato viene **conservato dal programma in forma compressa** e resta collegato ai
> movimenti che ne derivano: l'elenco si trova in *Analisi – Gestione documentale*, da cui i file
> si possono riaprire, esportare o eliminare. Che cosa mostra la scheda, che differenza c'è fra i
> movimenti che nascono da un file e quelli solo collegati, e che cosa succede eliminandone uno è
> spiegato in [Gestione documentale](gestione-documentale.html).
>
> Nel dettaglio di un movimento il file da cui nasce compare come *Documento di origine*, gli altri come
> *Documento collegato*. Sono collegati, per esempio, il dettaglio Dual Investment o i file Subscription e
> Redemption dell'Auto-Invest, che completano movimenti del file delle transazioni.

## Scaricare i movimenti con Exchange API {#exchange-api}

Con *Exchange API* il programma scarica i movimenti direttamente dall'exchange, senza file. Funziona con Binance, Bitget e OKX. Il pulsante non c'è nell'edizione distribuita dal
Microsoft Store.

![La finestra Exchange API](immagini/export-import-csv/24.png)

**Collegare un exchange.** Scegli l'exchange fra quelli da collegare, crea la chiave sul suo sito e copiala nella finestra. Serve una chiave in **sola lettura**, senza permessi di
trading né di prelievo. Il programma la prova subito e la salva sul tuo computer solo se l'exchange la accetta. Se l'exchange non risponde lo dice, e puoi salvarla senza provarla.

**La chiave.** La scheda dice che cosa può fare: se può anche comprare o prelevare te lo segnala, perché al programma basta leggere. Per Bitget si sa solo se la chiave può anche
scrivere. *Prova* ripete il controllo, *Cambia* la sostituisce, *Togli* la elimina dal programma ma non dal sito dell'exchange. I movimenti già scaricati restano.

**Scaricare.** *Scarica i nuovi movimenti* riparte dall'ultimo che hai, e la scheda dice da quando. *Scarica da tutti* fa lo stesso per ogni exchange collegato. Alla fine compare lo
[stesso resoconto](#resoconto) dei file.

**Che cosa non arriva da qui** è scritto nella scheda di ogni exchange. Quello che manca si carica da un file. I dettagli sono in
[Particolarità degli import per exchange](particolarita-exchange.html).

### Raccordare un estratto ai movimenti già importati {#raccordare-un-estratto}

Se i movimenti di un exchange sono già in archivio perché sono arrivati da un'altra strada, per esempio dall'API o da un altro file, l'estratto CSV ufficiale non va reimportato: si può **raccordare**. Il file viene conservato fra i documenti e collegato ai movimenti che il programma riconosce, così compare fra i documenti di origine della dichiarazione dell'anno.

In *Analisi – Gestione documentale* il pulsante **Raccorda un estratto** apre la finestra del raccordo. Quali movimenti non hanno ancora un documento lo dice il riquadro [Senza documento](gestione-documentale.html#senza-documento) della stessa scheda, che la apre già sull'exchange selezionato. Nella finestra:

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
- Il raccordo non cambia nessun valore dei movimenti e non richiede un ricalcolo. I collegamenti restano in memoria fino a **Salva** nella scheda *Transazioni*.

Il raccordo funziona con le configurazioni JSON. I file dell'app Crypto.com e i CSV mensili di Crypto.com Exchange non si raccordano. Per togliere un collegamento si elimina il documento da *Gestione documentale*: se non ne nascono movimenti, i movimenti restano e perdono soltanto il collegamento.

[Torna all'indice della documentazione](./)
