---
layout: default
title: Giacenze a data
---

# Giacenze a data

- [A cosa serve](#a-cosa-serve)
- [Dove si trova](#dove-si-trova)
- [Scegliere cosa guardare](#scegliere)
- [La tabella dei token](#tabella)
- [Costo di carico e plus/minus latente](#costo-di-carico)
- [Token senza prezzo e prezzi da correggere](#prezzi)
- [Il dettaglio dei movimenti di un token](#dettaglio)
- [Il grafico di un token](#grafico)
- [Guardare un solo wallet](#wallet)
- [Correggere una giacenza](#rettifica)
- [Rinominare un token e segnalare i token SCAM](#nome-scam)
- [Confronto con blockchain ed exchange](#confronto)
- [Evidenziare i microsaldi](#microsaldi)
- [I costi netti](#costi-netti)
- [I contratti derivati aperti](#contratti-aperti)
- [Domande frequenti](#domande)
- [Limiti e cose da sapere](#limiti)

## A cosa serve {#a-cosa-serve}

*Giacenze a data* risponde alla domanda **«che cosa possedevo a questa data, e quanto valeva?»**. Per ogni token mostra:

- la **quantità** posseduta alla data scelta, sommando tutti i movimenti dell'archivio fino a quel giorno,
- il suo **valore** in euro al prezzo di quella data,
- il **costo di carico** di quella quantità, calcolato con il metodo LIFO dello stesso motore che calcola le plusvalenze,
- la differenza fra i due, il **plus/minus latente**,
- su richiesta, i **costi netti** di ogni token in un dialogo a parte (vedi [I costi netti](#costi-netti)).

Serve soprattutto a tre cose:

1. **controllare i saldi**: confrontare quello che il programma ritiene di avere con la situazione vera di un exchange o di
   un wallet, e trovare i movimenti mancanti o sbagliati,
2. **scoprire gli errori**: giacenze negative, token senza prezzo, movimenti non classificati,
3. **conoscere la situazione patrimoniale** a una data, per esempio a fine anno.

La scheda non modifica nulla da sola. Le modifiche, come la correzione di una quantità, si fanno sempre con una funzione
esplicita e vanno poi salvate dalla scheda *Transazioni*.

> Gli screenshot di questo manuale usano **dati inventati**: tre wallet di fantasia (*Alfa Exchange*, *Beta Exchange*,
> *Wallet Hardware*), quantità e importi di fantasia, prezzi di mercato veri alle date indicate. Il token *ZZDEMO* è
> inventato e non ha un prezzo.

## Dove si trova {#dove-si-trova}

Nella scheda **Analisi – Giacenze a data**. Il pulsante **Guida**, in alto a destra, apre
questo manuale.

![La scheda Giacenze a data con la tabella dei token e il dettaglio dei movimenti del BTC](immagini/giacenze-a-data/01.png)

La scheda ha cinque zone:

- in alto il titolo e gli **strumenti**: *Costi netti*, *Contratti aperti*, *Vedi situazione Wallet ad oggi* e *Guida*,
- la barra dei **selettori** (gruppo wallet, wallet, sottowallet, data) con *Azzera filtri* e *Calcola*, e sotto la riga *Wallet in esame*,
- i **riquadri di riepilogo** del calcolo, spiegati più sotto,
- la **tabella dei token**, con gli interruttori sopra e, sotto, i pulsanti che lavorano sul token selezionato,
- in basso il **dettaglio dei movimenti** del token selezionato, in forma di tabella o di grafico.

Il divisore fra la tabella dei token e il dettaglio si trascina con il mouse, per dare più spazio all'una o all'altro.

## Scegliere cosa guardare {#scegliere}

![I selettori: gruppo wallet, wallet, sottowallet, data, Vedi situazione Wallet ad Oggi e Calcola](immagini/giacenze-a-data/02.png)

- **Gruppo Wallet**: *Tutti* oppure un gruppo di wallet. Scegliendo un gruppo, l'elenco dei wallet qui sotto mostra solo
  quelli che ne fanno parte.
- **Wallet**: *Tutti* oppure un singolo wallet. Scegliendolo, il gruppo si posiziona su quello che lo contiene. Con
  *Tutti* in entrambi gli elenchi si vede la situazione complessiva, con un gruppo e *Tutti* nel wallet si vede quella del
  gruppo.
- **Sottowallet**: per esempio *Principale* di un exchange. Si può scegliere solo quando è scelto un wallet, altrimenti
  l'elenco è spento.
- **Azzera filtri**: riporta gruppo, wallet e sottowallet su *Tutti*. Non ricalcola la tabella, poi si preme *Calcola*.
- **Data**: il giorno di riferimento. Contano i movimenti fino alla **fine di quel giorno** e il valore è quello alla
  mezzanotte che lo chiude. Scegliendo **oggi**, o una data futura, si vede la situazione fino a questo momento, con i prezzi
  attuali.
- **Calcola**: costruisce la tabella. Cambiare un selettore non la aggiorna da solo, bisogna premere *Calcola*.
- **Wallet in Esame**: ricorda, sotto i selettori, che cosa ha usato l'ultimo calcolo.
- **Vedi situazione Wallet ad Oggi**: si abilita solo per i wallet DeFi e apre nel browser la situazione attuale di quel
  wallet sull'explorer della sua rete.

![La tendina dei wallet con Tutti e i tre wallet di fantasia](immagini/giacenze-a-data/03.png)

Se dopo il calcolo cambia qualcosa che incide sui valori (una classificazione, un prezzo), compare in rosso l'avviso
*«ATTENZIONE! Sono variate delle informazioni, premere CALCOLA per vedere i valori corretti!»*.

## La tabella dei token {#tabella}

![La tabella dei token alla data del 31/12/2025](immagini/giacenze-a-data/04.png)

Ogni riga è un token. Le colonne sono:

| Colonna | Che cosa mostra |
|---|---|
| **Nome** | il simbolo del token, o il nome della collezione per un [NFT](#nome-nft). Un token marcato come SCAM ha due asterischi in coda al nome |
| **Rete** | la rete, se il token ha un indirizzo di contratto (token DeFi) |
| **Address Defi del Token** | l'indirizzo di contratto, per i token DeFi |
| **Tipo** | *Crypto*, *FIAT*, *NFT* |
| **Qta** | la quantità posseduta alla data |
| **Valore (in Euro)** | quantità × prezzo alla data |
| **Costo Carico (in Euro)** | il costo di carico LIFO di quella quantità, vedi [sotto](#costo-di-carico) |
| **Valore Unitario** | il prezzo di un'unità alla data |
| **Costo Unitario** | il costo di carico diviso la quantità |
| **Plus/Minus Latente** | valore meno costo di carico, in verde se positivo e in rosso se negativo |
| **Errori** | cosa non va nella riga, per esempio *Token senza prezzo* |
| **Qta Blockchain** (o *Qta OKX*, *Qta Binance*) | la quantità letta da blockchain o da exchange, solo quando si confronta, vedi [Confronto](#confronto) |

I numeri sono scritti in **formato italiano** (punto per le migliaia, virgola per i decimali, per esempio *8.159,53*) e allineati a destra. È solo la presentazione: l'ordinamento, le somme nelle intestazioni e i filtri lavorano sugli stessi valori di sempre, e il menu del filtro di una colonna elenca i numeri col punto decimale (*8159.53*), come sono memorizzati.

Sopra la tabella cinque **riquadri** riassumono il calcolo:

- **Totale in euro** è la somma dei valori delle righe mostrate, escluse quelle del conto derivati (vedi sotto). Comprende
  anche le righe FIAT (in questo esempio gli euro) e le righe con quantità negativa, che riducono il totale. Sotto il numero
  trovi i due valori che lo compongono, *Cripto* e *FIAT* (in questo esempio 16.466,61 € e 10.785,00 €), che si vedono quando
  l'elenco ha righe FIAT,
- **Costo di carico** è la somma dei costi di carico LIFO delle righe,
- **Plus/minus latente** è la somma delle plus/minus latenti, in verde se positiva e in rosso se negativa,
- **Totale derivati in euro** somma il valore delle sole righe del conto derivati,
- **Da controllare** conta i token con un errore, per esempio *Token senza prezzo*, e nomina il primo.

I riquadri riassumono tutto il calcolo e **non cambiano con i filtri per colonna**: le somme che seguono i filtri restano nell'intestazione
di ogni colonna.

Se un token sta in parte sul conto derivati di un exchange (il sotto-wallet *Derivati*), compare su **due righe**: quella del token
e quella con il nome seguito da **.DERIVATI**. Ognuna ha la sua quantità, il suo costo di carico e la sua plus/minus latente, come
nel quadro RT, dove il LIFO dei derivati è separato da quello delle cripto. Il dettaglio dei movimenti di una riga mostra solo i
movimenti di quella riga. La riga del conto non si può rinominare né marcare come SCAM (si fa dalla riga del token).

Il confronto con il saldo dell'exchange non si fa per la riga del conto: il saldo di OKX non comprende il margine di una posizione
(esce dal saldo all'apertura e rientra alla chiusura) e quello di Binance, Spot, Funding ed Earn, non comprende il conto dei futures. Si
confronta quindi con la sola riga del token, che grazie alla separazione ora coincide anche mentre una posizione è aperta.

Cose da sapere sulle righe:

- una riga con **quantità negativa** è in rosso: significa che il programma ha registrato più uscite che entrate.
  Di solito è un movimento mancante (vedi [Correggere una giacenza](#rettifica)),
- le righe **FIAT** non hanno costo di carico, valore unitario né plus/minus latente,
- le colonne unitarie e il plus/minus latente restano **vuote**, non a zero, quando non c'è nulla da confrontare:
  token FIAT, quantità nulla o negativa, token senza prezzo,
- le colonne si **ordinano** con un clic sull'intestazione e si **filtrano** dal menu dell'intestazione.

Sopra la tabella, a destra del titolo *Token*, tre **interruttori** a forma di pillola si accendono e si spengono con un clic (da accesa la pillola ha il bordo e lo sfondo colorati). Due cambiano le righe mostrate, e la tabella si ricalcola da sola:

- **Mostra Giacenze a Zero**: include anche i token con quantità zero, normalmente nascosti,
- **Nascondi Token Scam**: nasconde i token marcati come SCAM. È attiva di default.

### Il nome degli NFT {#nome-nft}

Un NFT si legge su due righe: sopra il **nome della collezione**, sotto il numero del token, la rete e il contratto.

![Alcuni NFT nella tabella dei token, con il nome della collezione sopra numero e contratto](immagini/giacenze-a-data/18.png)

- È il nome che la blockchain dà alla **collezione**, non al singolo pezzo. Di un gioco dice quale gioco, non quale oggetto.
- Se la blockchain non dà un nome, o dà solo un numero, sopra c'è scritto *Senza nome*.
- Un nome lungo si accorcia, e anche un numero con più di 12 cifre, ad esempio *#5789…9967*. Passando il mouse si leggono nome, numero e
  contratto per intero.
- Il nome lo sceglie chi ha creato il contratto, quindi può promettere premi o contenere un sito. Il programma lo mostra come testo, e non
  apre niente.
- L'ordine e il filtro della colonna *Nome* seguono il nome che si legge.

Lo stesso nome c'è in *Transazioni*, *Depositi e prelievi*, *Saldi negativi*, *Token scam*, *Plusvalenze (T/RT)* e *Valori e bollo (W/RW)*, nel
dettaglio di un movimento, nella finestra del prezzo, in quella di classificazione e nel dettaglio LiFo. Dove a destra c'è la scheda della riga
scelta, la scritta **NFT** dice che è un NFT e sotto il nome c'è il contratto per intero. Serve solo a riconoscere gli NFT: giacenze, costi di carico e plusvalenze restano gli stessi.

## Costo di carico e plus/minus latente {#costo-di-carico}

Il costo di carico è il costo **dei lotti che compongono ancora la giacenza**, secondo il metodo LIFO: ogni vendita scarica
per primi i lotti acquistati più di recente. È calcolato dallo stesso motore delle plusvalenze e quindi segue le stesse
opzioni di calcolo, senza ricalcolarlo.

Un esempio con il BTC del dettaglio che segue: alla vendita di 0,06 BTC (5.500 €) il LIFO scarica prima il lotto da 0,04 BTC
pagato 3.200 € e poi 0,02 BTC dal lotto da 0,05 BTC pagato 2.650 €, cioè 1.060 €. Il costo scaricato è 3.200 + 1.060 = 4.260 € e
la plusvalenza è 5.500 − 4.260 = 1.240 €. Quello che resta ha costo 4.706,10 €, che è il *Costo Carico* della riga BTC.

Il plus/minus latente è il valore attuale meno questo costo: per il BTC 8.159,53 − 4.706,10 = 3.453,43.

Lo stesso token può comparire su più righe, una per rete (per esempio ETH su Ethereum e su Base). Il LIFO però ragiona sul
token intero, come nel calcolo delle plusvalenze: il costo di carico del token si **divide fra le righe in proporzione alla
quantità**, quindi ogni riga ha lo stesso costo unitario e la somma delle righe è il costo di carico del token. Il costo
non dipende da dove si è venduto o da dove sono arrivati i lotti.

Con un wallet selezionato che ha **tutta** la quantità di una riga vale la stessa quota. Se il wallet ne ha solo una parte, il
costo di carico mostrato è quello dei lotti **più recenti** che coprono la quantità di quel wallet. I giroconti fra i propri
wallet non portano con sé nessun costo e non lo fanno sparire: la pila dei lotti resta quella dell'insieme dei wallet.

## Token senza prezzo e prezzi da correggere {#prezzi}

Se per un token non si trova un prezzo alla data, la riga mostra in rosso **Token senza prezzo** nella colonna *Errori*,
il valore è zero e il plus/minus latente resta vuoto. Con la riga selezionata si può intervenire con due pulsanti.

**Modifica Valore** apre l'elenco dei prezzi che il programma conosce per quel token vicino alla data.

![La finestra del prezzo di una moneta a una data](immagini/giacenze-a-data/13.png)

Si può:

- scegliere uno dei prezzi trovati e premere *Usa questo prezzo*,
- scrivere il prezzo di una moneta o di tutta la quantità, in euro o in dollari,
- cercare in tutte le fonti con *Cerca ancora*,
- vedere con *Pool e liquidità* le [pool DEX](calcolo-plusvalenze-opzioni.html#prezzi-pool-dex) trovate per un token DeFi,
  senza cambiare nessun prezzo.

La finestra è la stessa del prezzo di un movimento, spiegata in [Dettaglio, prezzo e versioni](dettaglio-movimento.html#prezzo).

Il prezzo scelto o inserito vale per quel token a quella data e sostituisce quello di prima.

**Con la data di oggi** non si può scrivere un prezzo, e nemmeno confermare lo zero: la tabella usa i prezzi di adesso, e un prezzo
scritto a mano varrebbe solo fino a stasera. Se lo provi, il programma lo dice. Per scriverne uno scegli in *Data* un giorno passato e
premi *Calcola*. Il prezzo resta per quel giorno, anche quando riapri il programma.

L'NFT di una **posizione di liquidità** (Orca, Uniswap versione 3 e simili) senza prezzo messo a mano prende il valore
calcolato dalla posizione: i token che conteneva alla data per i loro prezzi. La nota del prezzo dice quali token e
se le commissioni non raccolte sono comprese (vedi
[Il valore della posizione a una data](classificazioni-movimenti.html#valore-posizione)).

**Conferma prezzo ZERO** è abilitato solo sulle righe con *Token senza prezzo*. Chiede conferma e, se la si dà, assegna il
valore zero a quel token a quella data. Va usato per i token che davvero non valgono nulla (per esempio un airdrop spam), perché
il valore zero entra nel totale.

![La conferma per assegnare il valore zero a un token senza prezzo](immagini/giacenze-a-data/14.png)

## Il dettaglio dei movimenti di un token {#dettaglio}

Selezionando una riga della tabella, in basso compare il **dettaglio**: tutti i movimenti di quel token fino alla data,
dal più vecchio al più recente, con la quantità che resta dopo ciascuno. Rispetta la selezione di wallet e sotto-wallet.

![Il dettaglio dei movimenti del BTC](immagini/giacenze-a-data/05.png)

Le colonne di default sono:

| Colonna | Che cosa mostra |
|---|---|
| **Data**, **Wallet**, **Moneta**, **Address Moneta**, **Tipo Movimento** | quando, dove e che cosa |
| **Quantità** | la quantità del movimento, in verde se entra e in rosso se esce |
| **Valore in Euro** | il valore del movimento |
| **Costo Carico Movimento** | il costo dei lotti caricati o scaricati dal movimento |
| **Qta Residua** | la giacenza subito dopo il movimento |
| **Prezzo Unitario** | il prezzo di un'unità al momento del movimento |
| **Valore Qta Residua**, **Costo Carico Qta Residua**, **Plus/Minus Latente Qta Residua** | gli stessi tre numeri della tabella, ma per la quantità che resta dopo quel movimento |

Sotto le intestazioni di quantità e valore compare la **somma** della colonna. Le ultime cifre del dettaglio, cioè la quantità residua e il costo di carico dopo l'ultimo movimento, coincidono con la
riga della tabella principale.

Nell'esempio, la seconda riga è lo scambio di 0,02 BTC con ETH: il costo di quei 0,02 BTC è 780 € (0,02 × 3.900 €) e, con le
opzioni di default, passa all'ETH ricevuto senza generare plusvalenza, mentre la quantità residua scende a 0,08. Le due righe del *TRASFERIMENTO TRA WALLET* non hanno costo: il BTC
cambia wallet, ma la quantità totale scende solo di 0,0001 BTC, che è la commissione di rete trattenuta (da 0,13 a 0,1299).

Con il tasto destro su una riga si apre il **menu dei movimenti**, lo stesso della tabella *Transazioni*: dettagli e
LiFo del movimento, modifica, eliminazione, classificazione, modifica del prezzo, esportazione in Excel e altre funzioni.

![Il menu del tasto destro sul dettaglio](immagini/giacenze-a-data/12.png)

I pulsanti e l'interruttore a destra delle schede *Tabella* e *Grafico*, attaccati al dettaglio:

- **Colonne** sceglie quali colonne mostrare e in che ordine, anche prendendole dalla tabella dei movimenti (per esempio
  *Causale originale*, *Hash Transazione*, *Note*). Le colonne si spostano e si allargano trascinando le intestazioni e la
  disposizione viene ricordata. *Ripristina predefinito* torna alle colonne iniziali.
- **Mostra solo Qta residue negative** tiene solo le righe in cui la giacenza dopo il movimento è negativa, per trovare il
  punto in cui il saldo è andato sotto zero.

![La finestra per scegliere le colonne del dettaglio](immagini/giacenze-a-data/07.png)

## Il grafico di un token {#grafico}

La scheda **Grafico** del dettaglio disegna la storia del token selezionato.

![Il grafico del BTC: giacenza e valore in euro nel tempo](immagini/giacenze-a-data/06.png)

- la linea blu (asse sinistro) è la **giacenza** nel tempo,
- la linea arancione (asse destro) è il **valore in euro** di quella giacenza,
- i triangoli verdi e rossi sono i **movimenti** che l'hanno aumentata o ridotta.

Con la rotella del mouse si fa lo zoom, trascinando si sposta il grafico, con un doppio clic si torna a tutto il periodo.
Un clic su un triangolo seleziona quel movimento nella tabella.

I prezzi del grafico sono prezzi giornalieri e servono solo a disegnarlo: **non** sono usati per nessun calcolo e non
modificano i prezzi del programma.

## Guardare un solo wallet {#wallet}

Scegliendo un wallet (o un gruppo) e premendo *Calcola*, le quantità sono quelle di quel wallet.

![La tabella di Beta Exchange: il SOL ha quantità negativa](immagini/giacenze-a-data/09.png)

Nell'esempio *Beta Exchange* risulta con **−5 SOL**: in archivio c'è la vendita di 5 SOL, ma non il loro acquisto o il loro
arrivo. Sul totale di tutti i wallet il SOL è positivo, perché gli altri wallet ne hanno, ma su quel wallet il saldo è
sbagliato. È il caso tipico in cui si usa [la rettifica della giacenza](#rettifica) o si cerca il movimento mancante.

![Il dettaglio del SOL su Beta Exchange: la quantità residua è −5, in rosso](immagini/giacenze-a-data/10.png)

Cose da sapere con un wallet selezionato:

- **Valore** e **Plus/Minus Latente** sono quelli della quantità di quel wallet,
- il pulsante dei [costi netti](#costi-netti) si spegne: vale solo per **tutti i wallet** insieme,
- i **totali in euro** sommano i valori di quel solo wallet.

## Correggere una giacenza {#rettifica}

Quando la quantità calcolata non coincide con quella vera, il pulsante **Correggi la giacenza** crea un movimento di
rettifica che porta la giacenza al valore voluto. Funziona così:

1. scegli un **singolo wallet** dalla tendina in alto: con *Tutti* la funzione non è disponibile,
2. seleziona il token nella tabella e, nel dettaglio, il **movimento** dopo il quale vuoi correggere la quantità,
3. premi *Correggi la giacenza* e scrivi nella finestra la **giacenza finale** che il token deve avere.

![La finestra Imposta giacenza finale](immagini/giacenze-a-data/11.png)

Il programma calcola la differenza e propone la classificazione del movimento da creare:

- se serve un **deposito** (la giacenza voluta è maggiore): *Nessuna Classificazione*, *Provento* (il valore diventa una
  plusvalenza, come una reward) oppure *Costo 0* (carico del lotto a costo di carico zero),
- se serve un **prelievo**: *Nessuna Classificazione*, *Cash out* (si calcola la plusvalenza), *Commissione* (trattato come
  una commissione) oppure *Rettifica giacenza* (nessuna plusvalenza, il costo esce dal LIFO),
- per i token **FIAT** si crea un semplice deposito o prelievo FIAT.

Il movimento nasce nello stesso istante di quello selezionato. Se il token ha già avuto saldi negativi in passato il programma
avverte che conviene correggere i movimenti in ordine cronologico. I token andati sotto zero si trovano tutti insieme in
[Verifica saldi negativi](verifica-saldi-negativi.html).

Il nuovo movimento va **salvato** dalla scheda *Transazioni*, come ogni altra modifica. La funzione non è
disponibile per gli NFT né con la selezione *Tutti*.

Con un wallet DeFi su una rete leggibile, la finestra mostra anche la giacenza letta dalla blockchain e propone quella come
valore da impostare, vedi [Confronto con blockchain ed exchange](#confronto).

## Rinominare un token e segnalare i token SCAM {#nome-scam}

Con una riga selezionata sono abilitati altri due pulsanti.

**Cambia Nome Token** rinomina il token.

![La finestra per rinominare un token che non ha indirizzo né rete](immagini/giacenze-a-data/15.png)

- Un token **con indirizzo di contratto e rete** viene rinominato in tutto l'archivio, per ogni wallet, e il programma
  ricorda il nuovo nome anche alle importazioni future.
- Un token **senza indirizzo** (quelli degli exchange) viene rinominato solo sui movimenti già importati, e solo nel
  wallet o nel gruppo selezionato. Le importazioni future porteranno di nuovo il nome originale.
- Un **NFT** delle reti compatibili con Ethereum si chiama con il numero del token, la rete e l'indirizzo del contratto,
  ad esempio *#1234 (ARB:0x…)*. Il nome scelto diventa un'etichetta che compare davanti, ad esempio
  *Spada #1234 (ARB:0x…)*, e vale per tutti i token di quel contratto. Nelle tabelle si legge insieme al
  [nome della collezione](#nome-nft), se è diverso. Numero e indirizzo restano, quindi ogni token resta
  distinto. Quando l'archivio ha movimenti di quel contratto importati senza il numero del token, il contratto è una
  moneta sola, ad esempio *(ARB:0x…)*.

I nomi sono sensibili alle maiuscole: *BTC* e *Btc* sono due token diversi.

**Dividi NFT per numero** si attiva su un NFT che è una moneta sola per tutto il contratto, ad esempio *(ARB:0x…)*. Succede
con gli NFT dei giochi importati prima della versione 1.0.67, quando il programma non leggeva il numero del token: tutti i
token del contratto stanno nella stessa giacenza, anche se sono oggetti diversi. La finestra elenca i movimenti del contratto
con il numero del token di ciascuno:

- per i movimenti importati il numero si cerca con **Cerca i numeri sull'explorer**, che riscarica i trasferimenti del wallet
  e li abbina per transazione,
- per i movimenti scritti a mano il numero si scrive nella colonna *Numero del token*,
- un movimento che conteneva più token si divide in un movimento per token, con il valore e l'altra moneta dello scambio
  in proporzione.

Il pulsante **Dividi** si attiva solo quando ogni movimento ha il suo numero. Dopo la divisione ogni token ha la sua
giacenza e la sua pila del LIFO, quindi costi di carico e plusvalenze di quel contratto possono cambiare. Se i movimenti
stanno in anni con una dichiarazione presentata, la finestra di conferma elenca quegli anni. La stessa funzione
si apre anche dal menu dei movimenti, voce *Dividi l'NFT per numero del token*.

**Identifica come SCAM** segna il token come truffa, tipicamente un airdrop non voluto. Il programma esegue prima dei
controlli e può avvisare:

- se il token ha **movimenti valorizzati**, perché di solito i token SCAM non hanno prezzo,
- se ha **movimenti diversi da deposito e prelievo**, come l'airdrop dell'esempio, perché i token SCAM di solito hanno solo
  quelli.

![L'avviso quando un token ha movimenti diversi dal semplice deposito o prelievo](immagini/giacenze-a-data/16.png)

Se si prosegue, una seconda finestra chiede conferma. Per un token con indirizzo e rete il segno vale per il token ovunque
compaia, per uno senza indirizzo vale per i movimenti presenti nel wallet selezionato.

![La conferma per marcare un token come SCAM](immagini/giacenze-a-data/17.png)

Un token SCAM compare con i due asterischi in coda al nome e viene nascosto dall'interruttore *Nascondi Token Scam*. Sulla stessa riga il
pulsante diventa **Rimuovi da SCAM** e annulla il segno. L'elenco dei token segnati è in *Analisi – Token
scam*, dove si possono anche eliminare i loro movimenti (vedi il manuale [Token scam](token-scam.html)).

## Confronto con blockchain ed exchange {#confronto}

In alcuni casi la tabella mostra una colonna in più, accanto alla quantità, che confronta la giacenza dell'archivio con
quella vera.

- **Qta Blockchain**: scegliendo un **singolo wallet DeFi** di una rete leggibile, il programma legge in background dai nodi
  pubblici la quantità che il wallet aveva davvero alla data e la mette accanto a *Qta*. È **verde** se coincide con
  l'archivio, **rossa** se è diversa. Un saldo che non si riesce a leggere è *n.d.* e non viene mai mostrato come zero.
  Si confronta il solo sotto-wallet *Wallet*, cioè l'indirizzo sulla blockchain: monete messe in una farm o in garanzia
  hanno lasciato l'indirizzo e non fanno parte del confronto.
  Un conto *ether.fi Cash* non si confronta: i suoi fondi stanno nel collaterale del protocollo e non all'indirizzo.
  Su **BSC** le quantità alle date passate si leggono con la ApiKey NodeReal ([*Opzioni – Reti e chiavi*](reti-e-chiavi.html#chiavi)), la stessa che serve
  per importare BSC. L'unico nodo pubblico gratuito che dava lo storico di BSC è quello di Blast API, un servizio che ha
  chiuso e risponde ancora per poco: quando smette, senza la chiave le quantità passate di BSC restano *n.d.*.
- **Qta OKX**: scegliendo il wallet di OKX con sotto-wallet *Tutti*, il confronto usa i saldi riportati dalle operazioni già
  scaricate, alla data scelta, senza collegamento alla rete.
- **Qta Binance**: lo stesso per Binance, ma **solo per la data di oggi**, perché Binance non fornisce lo storico dei saldi.
- **Qta Blockchain su Solana**: scegliendo un singolo wallet Solana con sotto-wallet *Wallet* (o *Tutti*, se il wallet non ne
  ha altri), il programma legge da Helius il saldo di SOL e dei token e lo mette accanto a *Qta*. Serve la ApiKey Helius
  ([*Opzioni – Reti e chiavi*](reti-e-chiavi.html#chiavi)), la stessa dell'importazione, e vale **solo per la data di oggi**, perché Solana non conserva uno
  storico dei saldi. Il SOL comprende anche quello incartato (wSOL). Ogni conto token trattiene circa 0,00203928 SOL di
  affitto che non fanno parte del saldo del wallet. Se il programma ha più SOL del saldo vero e la differenza è proprio
  l'affitto di alcuni conti, la cella porta in coda *(+ la differenza, affitto conti token)* e non si colora. Ogni altra
  differenza resta un numero, verde o rosso come per le altre reti. Gli NFT e i token che nell'archivio non hanno
  l'indirizzo del mint non si confrontano e la cella resta vuota.

Anche il dettaglio dei movimenti ha la colonna di confronto, riga per riga, e *Correggi la giacenza* propone come
giacenza finale quella letta dalla fonte esterna.

Il pulsante **Movimenti Defi** apre nel browser, sull'explorer della rete, i movimenti del wallet selezionato per il token
della riga. Funziona solo con un singolo wallet DeFi e per token con indirizzo di contratto, non per la moneta nativa della
rete.

## Evidenziare i microsaldi {#microsaldi}

Una commissione persa in un prelievo, o una vendita che lascia un residuo, può lasciare nell'archivio una quantità minima che sull'exchange non esiste. Pesa quasi zero sul totale, quindi non si nota, e salta fuori solo quando il token perde il prezzo. La spunta **Evidenzia microsaldi** li mostra in giallo, nella *Qta* della tabella dei token e nella *Qta Residua* del dettaglio (nel dettaglio la riga gialla è quella da cui il residuo nasce).

- Accendendo l'interruttore *Evidenzia microsaldi* il programma chiede due soglie: il **valore massimo in euro** e la **quantità massima**. Un saldo positivo è un microsaldo se rispetta una delle due, e una soglia lasciata vuota non viene usata. La soglia in euro non si applica ai token senza prezzo, che hanno già il loro avviso, la quantità sì. Per cambiare le soglie si toglie e si rimette la spunta.
- Un saldo che le colonne di confronto (*Qta Blockchain*, *Qta OKX*, *Qta Binance*) confermano **non viene colorato**: se l'exchange ha davvero quel residuo, non c'è niente da controllare. Resta giallo se la fonte esterna dice zero o un'altra quantità, o se non si riesce a leggere.
- FIAT e NFT non vengono mai evidenziati, e un saldo negativo resta rosso.

È solo un'evidenziazione. Un microsaldo può essere polvere vera, quindi non compare tra gli errori e non cambia nessun calcolo. L'interruttore e le soglie restano salvati tra una sessione e l'altra.

## I costi netti {#costi-netti}

Il pulsante **Costi netti**, in alto a destra, apre un dialogo con una riga per token: *Costo totale*, *Vendite*,
*Costo medio netto*, *Profitti/Perdite totali* e *Note*. Raccontano un'altra storia rispetto al costo di carico: quanto
denaro hai messo e tolto da ogni token, e a che prezzo dovresti vendere quello che resta per essere in pareggio. Il
risultato si vede **anche per i token che non possiedi più**, con la giacenza a zero.

![Il dialogo dei costi netti](immagini/giacenze-a-data/08.png)

Il pulsante è attivo solo con il wallet *Tutti*. Il dialogo unisce in una riga i token con lo stesso nome anche se su reti
o indirizzi diversi, ed è separato dalla tabella proprio perché è un'informazione diversa da quelle fiscali: profitti e
perdite possono non coincidere con le plusvalenze, perché qui anche gli scambi fra cripto contano come vendita e acquisto.
Come si calcolano, come trattano ogni tipo di movimento e come si leggono le note sono spiegati nel manuale dedicato:
**[Costo medio netto in Giacenze a data](costo-medio-netto.html)**.

## I contratti derivati aperti {#contratti-aperti}

> **Funzione in bozza.** La gestione dei derivati è ancora in versione di prova e può cambiare con le prossime
> versioni, anche nei valori calcolati.

Come il programma tratta i derivati nel loro insieme è spiegato in [I derivati nel programma](derivati.html).

Il pulsante **Contratti aperti**, accanto a *Costi netti*, elenca le posizioni su derivati ancora aperte alla fine della
data scelta, con tutti i wallet: exchange, contratto, verso (long o short), contratti aperti, data del lotto aperto più
vecchio, prezzo medio dei lotti ancora aperti, margine ancora parcheggiato nel sotto-wallet *Derivati* e moneta di
regolamento. Con un doppio clic su una riga, o con *Riepilogo del contratto*, si apre il riepilogo della posizione.

Sono dati di consultazione, non valori fiscali: i token dei contratti non entrano nel quadro W/RW.

Compaiono solo le posizioni con il token del contratto, dalla versione 1.0.67:

- i perpetui e i futures di OKX scaricati dalle API,
- i perpetui e i futures dei file di Bybit (conto Derivati e Unified Trading Account). Il margine è zero, perché i file di
  Bybit non riportano quanto margine impegna ogni posizione.

Non compaiono le posizioni aperte con la versione 1.0.66 né quelle di Binance, che non hanno il token.

## Domande frequenti {#domande}

**Perché devo premere Calcola?** Il calcolo scarica i prezzi e può richiedere tempo, quindi parte solo quando lo chiedi. Dopo
una modifica che cambia i valori compare l'avviso rosso che ricorda di premere *Calcola*.

**Come si valuta la data di oggi?** Per oggi non esiste una quotazione già salvata, quindi il programma scarica in una o due
chiamate i prezzi di adesso di Binance e DefiLlama, in un paio di secondi, e li tiene in memoria per dieci minuti senza salvarli
fra i prezzi del programma. L'ora dei prezzi si legge passando il mouse sul totale. Con la data di oggi non si possono scrivere
[prezzi a mano](#prezzi). I token che non hanno un prezzo di adesso usano l'ultimo prezzo salvato, o lo
cercano come per una data passata, e solo per questi il calcolo può richiedere più tempo. Senza connessione si usano solo i
prezzi già salvati. Il prezzo di adesso non è un prezzo fiscale: serve solo a vedere il valore di oggi.

**Perché un token ha quantità negativa?** Perché in archivio ci sono più uscite che entrate: di solito manca un deposito, un
acquisto o un trasferimento, oppure un'importazione è incompleta. Il dettaglio con *Mostra solo Qta residue negative* mostra
il primo movimento in cui il saldo diventa negativo.

**Perché il costo di carico di un wallet non coincide con quello che si aspetta?** Perché il LIFO ragiona sull'insieme dei
wallet: con un wallet che ha solo una parte della quantità di una riga il costo mostrato è quello dei lotti più recenti che
coprono la sua quantità.

**Perché lo stesso token ha lo stesso costo unitario su reti diverse?** Perché il LIFO è unico per token e il costo si divide
fra le righe in proporzione alla quantità. Non esiste un costo di carico "della rete": vendere su una rete o su un'altra non
cambia né la plusvalenza né il costo di quello che resta.

**Il valore di un token è zero ma il token ha un prezzo.** Controlla la colonna *Errori*: se compare *Token senza prezzo*
puoi assegnare un prezzo con *Modifica Valore*, se la data non è quella di oggi. Se compare un prezzo ma il valore è zero, la quantità del wallet scelto è zero.

**Posso usare Giacenze a data per il quadro W/RW?** La scheda mostra la situazione, ma il quadro W/RW ha un calcolo proprio,
con le sue opzioni e i suoi periodi, descritto nel manuale
**[Opzioni di calcolo del Quadro RW](opzioni-calcolo-rw.html)**.

## Limiti e cose da sapere {#limiti}

- **Il valore dipende dai prezzi**: un prezzo mancante vale zero finché non lo si assegna, e un prezzo sbagliato falsa valore
  e plus/minus latente. I token senza prezzo sono segnalati in rosso.
- **Il costo di carico non si ricalcola qui**: è quello scritto dal motore delle plusvalenze. Dopo una modifica ai
  movimenti vale quello dell'ultimo calcolo.
- **I giroconti fra wallet** non portano costo, ma se la controparte non è classificata come trasferimento il token arriva
  senza costo e il plus/minus latente risulta falsato.
- **La quantità mostrata con un wallet selezionato** può essere negativa anche se il totale non lo è: succede quando i
  movimenti di un wallet sono incompleti.
- **Il grafico** usa prezzi giornalieri solo per il disegno.
- **Il confronto con la blockchain** vale per i wallet DeFi su reti supportate e per le date in cui un nodo pubblico
  conserva lo storico (su Solana solo per oggi). Dove non è disponibile la colonna non compare.

[Torna all'elenco dei manuali](index.html)
