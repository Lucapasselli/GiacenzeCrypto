---
layout: default
title: I derivati nel programma
---

# I derivati nel programma (perpetui e futures)

> **Funzione in bozza.** La gestione dei derivati è ancora in versione di prova. Il calcolo dei redditi, il conto
> derivati, i righi con il codice 9 del quadro W/RW, le schermate dedicate e questo manuale possono cambiare con le
> prossime versioni, anche nei valori calcolati. Il manuale descrive come funziona il programma oggi.

- [In breve](#in-breve)
- [Cosa conta come derivato](#cosa-conta)
- [Da dove arrivano i movimenti](#da-dove-arrivano)
- [La classificazione dei movimenti](#classificazione)
- [Il doppio effetto di ogni movimento](#doppio-effetto)
- [Il conto derivati](#conto-derivati)
- [Il token del contratto e il LIFO](#token-e-lifo)
- [Funding, commissioni e bonus](#funding-commissioni-bonus)
- [Dove si vedono i risultati](#dove-si-vedono)
- [Il quadro T/RT](#quadro-rt)
- [Il quadro W/RW, codice 9](#quadro-rw)
- [Le scelte del programma](#scelte)
- [Limiti noti](#limiti)

## In breve {#in-breve}

I redditi dei contratti derivati (perpetui e futures) sono redditi diversi di natura finanziaria, anche quando il
sottostante è una cripto-attività (art. 67, comma 1, lettera c-quater, del TUIR, circolare 30/E del 27/10/2023,
paragrafo 2.3.2). Stanno in una categoria diversa dalle plusvalenze da cripto-attività e non si compensano con loro.

Per questo il programma tiene i derivati separati dalle cripto-attività:

- ogni movimento classificato come derivato ha il suo risultato in euro in una colonna a parte, *PnL Derivati in Euro*,
- questi risultati vanno nella sezione dei redditi finanziari del **quadro T/RT**, non fra le cripto-attività,
- il conto derivati di un exchange estero va nel **quadro W/RW** con il codice 9, non fra i righi delle cripto-attività.

Il resto del manuale spiega ogni passaggio e rimanda alle pagine dove ci sono i dettagli e gli esempi con i numeri.

## Cosa conta come derivato {#cosa-conta}

| Strumento | Come lo tratta il programma |
|---|---|
| **Perpetui** | Derivati, gestiti |
| **Futures** | Derivati, gestiti |
| **Opzioni** (call e put) | Non ancora gestite, vedi [Limiti noti](#limiti) |
| **Dual Investment** di Binance | Cripto-attività, non derivati (vedi [Dual Investment](calcolo-plusvalenze-opzioni.html#dual-investment)) |
| Margine del **Bybit Unified Trading Account** | Cripto-attività, perché il collaterale non si sposta mai |

Un movimento conta come derivato solo se è **classificato** come derivato. Un movimento non classificato resta una
cripto-attività, con le regole di tutti gli altri movimenti.

## Da dove arrivano i movimenti {#da-dove-arrivano}

| Exchange | Origine | Cosa diventa |
|---|---|---|
| **OKX** | API | Token del contratto, margine sul sotto-wallet *Derivati*, profitti, perdite, commissioni, funding, liquidazioni, riduzioni automatiche (ADL) e consegne a scadenza |
| **Bybit**, conto Derivati | File CSV | Profitti e perdite un movimento per riga, funding sommato per giorno, token del contratto, sotto-wallet *Derivati* |
| **Bybit**, Unified Trading Account | File CSV | Aperture e chiusure un movimento per riga, commissioni a parte, token del contratto, margine fra le cripto-attività |
| **Binance**, conti futures | File CSV | Profitto o perdita realizzati, funding sommato per giorno, commissioni, sotto-wallet *Derivati* |
| Altri exchange | File CSV con una configurazione | I movimenti marcati dalla chiave `causaliDerivati` |

I dettagli di ogni exchange, compresi i file da scaricare e l'ordine in cui importarli, sono in
[Particolarità degli import per exchange](particolarita-exchange.html). La chiave `causaliDerivati` è descritta in
[Configurazione JSON per le importazioni personalizzate](creazione-json-importazioni-personalizzate.html#causaliderivati).

## La classificazione dei movimenti {#classificazione}

Un movimento di derivati porta due informazioni distinte:

- un **marcatore**, che dice che cos'è (profitto, funding, commissione, margine, contratto). Da solo non cambia nessun
  calcolo,
- la **classificazione** come accredito o addebito da derivati. È questa che decide il calcolo.

Come si arriva alla classificazione:

- i movimenti appena importati nascono **già classificati**,
- quelli già in archivio da versioni precedenti si classificano con *Classifica come derivato* (menu dei movimenti,
  *Altre modifiche*),
- un movimento importato con la data in un anno che ha una **dichiarazione definitiva archiviata** resta da
  classificare, per non cambiare i valori di quell'anno. Alla fine dell'importazione il programma chiede se
  classificarlo comunque.

La voce *Marca come derivato* serve invece a spostare sul sotto-wallet *Derivati* i movimenti dei conti futures importati
con le versioni precedenti (vedi [Il conto derivati](#conto-derivati)).

## Il doppio effetto di ogni movimento {#doppio-effetto}

Ogni movimento classificato come derivato ha due effetti, uno per categoria:

1. **lato derivati**: il provento o l'onere vale la quantità di moneta accreditata o addebitata, al suo valore in euro
   nel momento del movimento,
2. **lato cripto**: la moneta accreditata entra nel LIFO al valore del momento, senza plusvalenza. La moneta addebitata
   esce come una cessione, con la plusvalenza o la minusvalenza cripto del suo costo di carico.

Con una stablecoin il lato cripto è quasi sempre piccolo: è la sola variazione del cambio dollaro/euro. Gli esempi
completi sono in [Esempio 7, perdita pagata con il proprio margine](calcolo-plusvalenze-opzioni.html#esempio-7--perdita-margine)
e in [Esempio 8, perdita pagata con un bonus](calcolo-plusvalenze-opzioni.html#esempio-8--perdita-bonus).

Un derivato regolato in euro o in un'altra valuta FIAT ha solo il lato derivati: il risultato è il valore in euro del
movimento, del giorno del movimento per una valuta diversa dall'euro.

## Il conto derivati {#conto-derivati}

Su OKX, sul conto Derivati di Bybit e sui conti futures di Binance il margine passa a un conto a parte, che nel programma è
il sotto-wallet **Derivati** dell'exchange. Il programma tratta questo conto come **parte del derivato**:

- quando le cripto-attività entrano nel conto derivati è una **cessione**, con la sua plusvalenza o minusvalenza cripto,
- dentro il conto le monete hanno un costo proprio, quello del momento in cui sono entrate,
- quando rientrano nel conto spot c'è un **reddito da derivati**, pari al valore del momento meno quel costo,
- perdite, commissioni e funding pagati dal conto sono oneri da derivati, senza nessuna cessione cripto.

Nel conto c'è quindi una pila LIFO separata da quella delle cripto-attività dello stesso exchange. Il metodo è uno solo,
non c'è un'opzione per cambiarlo.

Le regole complete, con un esempio passo per passo in guadagno e in perdita e i casi di ogni exchange, sono in
[Il conto derivati](calcolo-plusvalenze-opzioni.html#conto-derivati).

## Il token del contratto e il LIFO {#token-e-lifo}

Per i perpetui e i futures di OKX e di Bybit ogni apertura e chiusura diventa anche un **token del contratto**, sul
sotto-wallet *Derivati*, con un nome come `DERIV.BTC-USDT-BYBIT.LONG`. La sua quantità sono i contratti, non un valore in
euro.

Con il token il programma calcola il risultato di ogni chiusura in **LIFO**, dal prezzo di apertura dei contratti chiusi:

- il LIFO vale per le posizioni in cui i prezzi di esecuzione ricostruiscono il profitto che l'exchange dichiara,
- altrimenti resta il profitto dell'exchange, per esempio con prezzi in un'unità diversa o con la chiusura di una
  posizione aperta prima del primo file importato.

Quando una posizione aperta a fine anno smette di tornare l'anno dopo, gli anni già passati non cambiano: la differenza
fra il profitto dell'exchange e il LIFO degli anni prima va su una chiusura del primo anno che non torna, come
**conguaglio**. Il conguaglio si vede nel dettaglio del movimento e nella scheda *Redditi da derivati*.

Per Binance non c'è il token: il risultato è quello calcolato da Binance.

## Funding, commissioni e bonus {#funding-commissioni-bonus}

- **Funding**: conta nell'anno in cui è pagato o incassato, anche se la posizione si chiude in un anno successivo.
- **Commissioni**: sono oneri da derivati. Secondo quello che riporta l'exchange sono un movimento a parte, oppure sono già
  comprese nel profitto o nella perdita della chiusura (conto Derivati di Bybit).
- **Bonus** dell'exchange: l'accredito è un provento da derivati e il recupero da parte dell'exchange è un onere. Così la
  parte di bonus consumata compensa le commissioni, il funding e le perdite pagate con il bonus invece che con i fondi
  dell'utente (vedi l'[Esempio 8](calcolo-plusvalenze-opzioni.html#esempio-8--perdita-bonus)).
- **Liquidazione** (OKX): si importa come una chiusura, con in più la penale di liquidazione, un addebito da derivati a
  parte. Quando la perdita supera il margine OKX copre la differenza, e il *Clawback* è un piccolo accredito da derivati.

## Dove si vedono i risultati {#dove-si-vedono}

| Dove | Cosa mostra |
|---|---|
| Tabella dei movimenti, colonna *PnL Derivati in Euro* | Il risultato di ogni movimento classificato |
| Riquadri dei totali di *Transazioni Crypto* | Plusvalenza cripto e redditi da derivati in due riquadri separati |
| Menu dei movimenti, *Analizza*, *Mostra il giro del movimento* | Tutti i movimenti di una posizione, dall'apertura alla chiusura, ciascuno con una riga che dice cos'è |
| *Giacenze a data*, righe **.DERIVATI** | Le monete sul conto derivati, con il loro costo di carico separato |
| *Giacenze a data*, pulsante *Contratti aperti* | Le posizioni con il token del contratto ancora aperte a una data (vedi [I contratti derivati aperti](giacenze-a-data.html#contratti-aperti)) |
| Quadro RT, scheda *Redditi da derivati* | Le due colonne del quadro, il risultato e un movimento per riga |
| Dashboard, riquadro dei redditi da derivati | Il totale dell'anno, solo informativo |

## Il quadro T/RT {#quadro-rt}

I redditi da derivati vanno nella **sezione II-A del quadro RT** e nella **sezione II del quadro T**, insieme agli altri
redditi diversi di natura finanziaria.

Il criterio è **movimento per movimento**:

- un movimento con un risultato positivo va nella colonna 1 (differenziali positivi e altri proventi),
- un movimento con un risultato negativo va nella colonna 2 (costi), senza segno.

Le due colonne si arrotondano all'euro sul totale. Il programma non compila compensazioni, perdite degli anni precedenti
né imposta. Righi per anno, esempio di calcolo e scheda *Redditi da derivati* sono in
[Derivati nei quadri T e RT](calcolo-plusvalenze-opzioni.html#derivati-quadri).

## Il quadro W/RW, codice 9 {#quadro-rw}

Il conto derivati di ogni exchange estero diventa un rigo con il **codice 9**, che paga l'IVAFE. Il rigo segue i periodi in
cui il conto ha un saldo, e le posizioni aperte a fine anno si valutano con il mark price dell'exchange.

Un'opzione permette invece di trattare il conto come un solo periodo per tutto l'anno. Le regole, l'esempio con i numeri e
quello che dice l'Agenzia delle entrate sono in
[Contratti derivati (codice 9)](opzioni-calcolo-rw.html#contratti-derivati-codice-9).

## Le scelte del programma {#scelte}

Su alcuni punti nessuna fonte ufficiale dice come procedere. Il programma fa queste scelte:

- il **funding** conta nell'anno in cui è pagato o incassato, ed è dichiarato nelle note del quadro T/RT,
- il **conto derivati** è parte del derivato, e il passaggio delle monete al conto è una cessione,
- il risultato di una chiusura è il **LIFO** del token del contratto, quando i prezzi ricostruiscono il profitto
  dell'exchange,
- il risultato va nelle colonne del quadro T/RT **movimento per movimento**,
- i **Dual Investment** sono cripto-attività,
- nel rigo con **codice 9** un periodo finisce quando il conto si svuota, salvo l'opzione del periodo unico.

## Limiti noti {#limiti}

- **Le opzioni** (call e put) non sono ancora gestite, da nessun exchange. Le righe scaricate dalle API di OKX entrano
  marcate come derivati, ma nessuna è stata verificata su dati reali, la scadenza e l'esercizio non diventano movimenti e il
  premio non segue un calcolo per contratto. Il loro risultato può essere incompleto o sbagliato.
- **Binance** non ha il token del contratto: il risultato è sempre quello di Binance.
- **OKX**, i casi che restano sul wallet principale: le operazioni di cui OKX non dà il margine (margine cross, archivio
  trimestrale in CSV), profitto e commissione delle posizioni aperte con la versione 1.0.66 e il funding con un long e
  uno short aperti insieme sullo stesso contratto. Lì vale il doppio effetto senza conto derivati.
- **Movimenti importati con le versioni precedenti**: vanno classificati con *Classifica come derivato* e, per Bybit e
  Binance, spostati sul sotto-wallet con *Marca come derivato* prima di reimportare i file.
- **Anni con una dichiarazione definitiva**: i movimenti nuovi di quegli anni restano da classificare finché non lo si
  sceglie, quindi i valori dell'anno non cambiano da soli.
