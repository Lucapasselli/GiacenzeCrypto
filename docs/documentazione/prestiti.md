---
layout: default
title: Prestiti in cripto
---

# Prestiti in cripto: come il programma li tratta e come classificarli

- [In breve](#in-breve)
- [Le parole di questo manuale](#parole)
- [L'idea: un acquisto pagato più tardi](#idea)
- [I passaggi di un prestito, uno per uno](#passaggi)
- [Il registro dei prestiti aperti](#registro)
- [Dove si vede il calcolo](#dove-si-vede)
- [La sezione Prestiti](#sezione-prestiti)
- [AAVE versione 3: il giro classificato da solo](#aave-v3)
- [Esempi del giro AAVE versione 3](#esempi-aave)
- [Quando la classificazione automatica non parte](#quando-non-parte)
- [Classificare a mano: le voci del dialogo](#voci-a-mano)
- [Esempi di classificazione a mano](#esempi-a-mano)
- [Annullare e rifare](#annullare)
- [Limiti e cose da sapere](#limiti)

## In breve {#in-breve}

Un prestito in cripto ha di solito questi passaggi:

1. si mette a garanzia un **collaterale** (per esempio BTC o ETH)
2. si ricevono i **fondi** del prestito (per esempio USDC)
3. sul debito maturano **interessi**
4. il prestito si chiude con una **restituzione** o con una **liquidazione** del collaterale
5. il collaterale rimasto si **sblocca** e torna disponibile.

Il programma tratta il prestito come un acquisto pagato più tardi. I fondi ricevuti entrano con un costo di carico
pari al loro valore all'arrivo, senza plusvalenza. Quando il prestito si chiude, le cripto che escono (restituite o
liquidate) realizzano una plusvalenza o una minusvalenza, ma il loro **corrispettivo** è il valore che avevano i fondi
ricevuti, non il valore di mercato del momento. La parte pagata per gli interessi ha come corrispettivo il valore di
mercato, e il pagamento va prima agli interessi e poi al capitale.

Con AAVE versione 3 tutto questo si classifica da solo all'importazione del wallet. Con le altre piattaforme, con AAVE
versione 2 e nei casi che il programma non riconosce, i movimenti si classificano a mano dalla scheda *Analisi Crypto –
Classificazione Depositi/Prelievi*. Questo manuale spiega le due strade con esempi completi.

Il manuale descrive cosa calcola il programma. Le scelte fiscali restano dell'utente.

## Le parole di questo manuale {#parole}

- **Collaterale**: le cripto date a garanzia del prestito. Su una piattaforma centralizzata escono dal wallet, su AAVE
  restano nel wallet sotto forma di **aToken**.
- **Fondi**: le cripto ricevute in prestito.
- **Token di debito**: su AAVE e piattaforme simili, il token che arriva nel wallet insieme ai fondi e rappresenta il
  debito (per esempio `variableDebtArbUSDC`). Non ha un valore di mercato. Cresce con gli interessi e si brucia quando
  si rimborsa.
- **aToken**: su AAVE, il token che si riceve depositando una cripto (per esempio `aArbUSDCn` per gli USDC). Vale come
  la cripto depositata e il suo saldo cresce da solo con gli interessi.
- **Restituzione**: il rimborso del prestito, interessi compresi, fatto da chi ha preso il prestito.
- **Liquidazione**: la piattaforma, o un liquidatore, prende il collaterale per estinguere il debito, di solito quando
  il collaterale perde valore.
- **Debito estinto**: la quantità di debito che una restituzione o una liquidazione chiude, interessi compresi, nella
  moneta del prestito, per esempio 700 USDC.
- **Capitale**: la parte del debito che corrisponde ai fondi ricevuti. Gli **interessi** sono il resto.
- **Rinnovo**: su AAVE, il cambio della moneta del debito (*swapDebt*): il debito vecchio si chiude e se ne apre uno
  nuovo in un'altra moneta, senza che i fondi passino dal wallet.
- **Gruppo wallet**: con le plusvalenze calcolate per gruppo wallet, ogni gruppo ha la sua pila LiFo. Anche i prestiti
  si abbinano solo dentro lo stesso gruppo wallet.

## L'idea: un acquisto pagato più tardi {#idea}

Ricevere 1.000 USDC in prestito quando valgono 900 € equivale, per il programma, a comprarli per 900 € e pagarli più
avanti. Il pagamento avviene alla chiusura del prestito, con le cripto che si restituiscono o che vengono liquidate.

- All'arrivo dei fondi i 1.000 USDC entrano nel LiFo con un costo di carico di 900 € e nessuna plusvalenza.
- Alla restituzione escono, per esempio, 1.000 USDC. Il loro costo è quello dei lotti che il LiFo scarica, come
  sempre. Il corrispettivo è 900 €, il valore del prestito.
- Se si restituiscono proprio gli USDC ricevuti, costo e corrispettivo sono entrambi 900 €: plusvalenza zero,
  qualunque sia il prezzo al momento della restituzione.

Lo stesso vale se si restituisce con un'altra moneta, o se il collaterale viene liquidato: il corrispettivo di
quello che esce è il valore del prestito che si chiude.

Ogni prestito si chiude in proporzione. Restituire 300 dei 1.000 USDC presi per 900 € chiude 900 × 300 / 1.000 = 270 €
di prestito.

## I passaggi di un prestito, uno per uno {#passaggi}

La tabella riassume come il programma tratta ogni passaggio. Le sezioni che seguono lo spiegano.

| Passaggio | Come compare | Effetto sul LiFo | Plusvalenza |
|---|---|---|---|
| Collaterale su una piattaforma centralizzata | prelievo *BLOCCO COLLATERALE* | le cripto passano al sotto-wallet *Collaterale Bloccato*, con il loro costo | no |
| Collaterale su AAVE | scambio cripto → aToken | come ogni scambio | secondo le opzioni sugli scambi |
| Fondi ricevuti | deposito *PRESTITO* | entrano con costo = valore all'arrivo | no |
| Token di debito coniato | deposito *MINT TOKEN DI DEBITO* | entra a costo zero e valore zero | no |
| Interessi del collaterale su AAVE | reward *INTERESSI ATOKEN AAVE* | entrano con costo = valore, o a costo zero | sì, provento, se è spuntata la casella *Interessi* delle *Opzioni Rewards* (di default) |
| Restituzione | prelievo *RESTITUZIONE PRESTITO* | escono i lotti, come sempre | sì, al valore del prestito per il capitale, al valore di mercato per gli interessi |
| Liquidazione | prelievo *LIQUIDAZIONE PRESTITO* | escono i lotti, come sempre | sì, al valore del prestito se il debito è indicato |
| Token di debito bruciato | prelievo *BURN TOKEN DI DEBITO* | esce senza plusvalenza | no |
| Rinnovo (swapDebt) | deposito *RINNOVO PRESTITO* più il burn del debito vecchio | nessuno sui fondi | no, il prestito nuovo prende il valore del vecchio |
| Sblocco del collaterale | deposito *SBLOCCO COLLATERALE* | le cripto tornano dal *Collaterale Bloccato*, con il loro costo | no |

Nella *Dashboard* i fondi ricevuti non contano come capitale investito, e restituzioni e liquidazioni in cripto non
contano come cashout, perché nessun euro entra o esce. Per una restituzione pagata in euro vedi più sotto.

### Messa a collaterale {#collaterale}

Su una piattaforma centralizzata le cripto escono dal wallet verso la piattaforma. Il prelievo si classifica come
*Collaterale*: il programma sposta le cripto sul sotto-wallet *Collaterale Bloccato* dello stesso
wallet. Non c'è plusvalenza e il costo di carico resta quello di prima. La giacenza resta visibile, nel sotto-wallet.

Su AAVE il collaterale non esce dal wallet. Depositando 2 WETH si ricevono 2 aWETH, quindi il deposito compare come uno
**scambio** fra WETH e aWETH e segue le regole e le opzioni degli scambi fra cripto (vedi nel manuale *Calcolo delle
plusvalenze e opzioni* lo
[scambio tra cripto-attività](calcolo-plusvalenze-opzioni.html#scambio-tra-cripto-attività-aventi-diverse-caratteristiche-e-funzioni-permuta)
e, per gli anni fino al 2022, gli [scambi cripto-cripto](calcolo-plusvalenze-opzioni.html#scambi-cripto-cripto)). Lo stesso vale per il
ritiro, aWETH contro WETH. Le voci di messa a collaterale e di sblocco non servono.

### Ricezione dei fondi {#fondi}

Il deposito dei fondi diventa *PRESTITO*. I fondi entrano nel LiFo con un costo di carico pari al valore del movimento
all'arrivo e senza plusvalenza. Se il movimento non ha un valore in euro, alla classificazione a mano il programma lo
chiede.

Quel valore è anche il **valore del prestito**: è il corrispettivo con cui il prestito si chiuderà.

Esempio. Il 10 gennaio si ricevono 1.000 USDC che valgono 900 €. Nel LiFo entra un lotto di 1.000 USDC a costo 900 €. Si
apre un prestito di 1.000 USDC del valore di 900 €.

### Gli interessi sul debito {#interessi-debito}

Gli interessi sul prestito si pagano con le cripto che si restituiscono, e il loro corrispettivo è il **valore di
mercato** al momento del pagamento.

Il pagamento va **prima agli interessi** maturati e non ancora pagati, poi al capitale. È la regola che l'art. 1194 del
codice civile dà per i debiti in denaro (il debitore non può imputare il pagamento al capitale prima che agli interessi
senza il consenso del creditore): il programma la usa per analogia, perché per i prestiti in cripto non ci sono regole
fiscali specifiche. Con un rimborso completo l'ordine non cambia niente. Con un rimborso parziale decide quanta parte del
pagamento vale il mercato e quanta il valore del prestito.

Da dove vengono gli interessi:

- **classificazione a mano**: li scrive l'utente nella finestra della restituzione o della liquidazione (vedi
  [La finestra di chiusura](#finestra-chiusura)). Quelli dichiarati e non coperti dal pagamento restano aperti e la
  restituzione successiva li paga per primi
- **AAVE versione 3**: gli interessi fanno crescere il token di debito. Il programma vede quelli già entrati nel debito
  a ogni conio (nuovo prestito, rinnovo) e quelli maturati al momento del rimborso dall'evento della blockchain, o dalla
  differenza fra pagato e bruciato quando si paga con la moneta del prestito (vedi
  [Il registro dei prestiti aperti](#registro)).

### Restituzione {#restituzione}

Il prelievo con cui si rimborsa diventa *RESTITUZIONE PRESTITO*. Le cripto escono dal LiFo come sempre e si calcola la
plusvalenza o la minusvalenza, con questo corrispettivo:

- gli **interessi** pagati valgono il valore di mercato del movimento, in proporzione
- il **capitale** chiuso vale quanto valevano i prestiti che chiude, in proporzione alla quantità chiusa
- la parte oltre il capitale aperto vale anch'essa il valore di mercato.

Classificando il prelievo a mano il programma apre la [finestra di chiusura](#finestra-chiusura), che propone
interessi e prestiti da chiudere. Lasciando la proposta i prestiti si chiudono **dal più vecchio**. I lotti che escono
dal LiFo restano invece quelli del metodo LiFo: sono due cose diverse, il registro dice il corrispettivo, il LiFo dice il
costo.

Esempio di rimborso parziale nella stessa moneta:

1. 10 gennaio, *Prestito ricevuto* di 1.000 USDC del valore di 900 €.
2. 10 marzo si restituiscono 400 USDC del valore di 380 €. Nella finestra si scrivono 30 USDC di interessi maturati.
3. I 30 USDC di interessi valgono il mercato: 380 × 30 / 400 = 28,50 €.
4. I 370 USDC di capitale chiudono il prestito di gennaio al suo valore: 900 × 370 / 1.000 = 333 €.
5. Corrispettivo 28,50 + 333 = 361,50 €. Restano aperti 630 USDC del prestito di gennaio.

Con 0 di interessi i 400 USDC sarebbero tutti capitale: 900 × 400 / 1.000 = 360 €.

Si può restituire anche **un'altra moneta**, per esempio BTC per chiudere un prestito in USDC. Nella finestra si indica
la moneta del prestito e il **debito estinto** totale, nella moneta del prestito e non in quella restituita: i BTC
realizzano al valore dei fondi USDC ricevuti per il capitale, e gli interessi valgono il valore di mercato del movimento,
in proporzione. Esempio:

1. 1° febbraio, *Prestito ricevuto* di 5.000 USDC del valore di 4.600 €.
2. 1° marzo si restituiscono 0,1 BTC comprati a 3.000 €. Quel giorno i 0,1 BTC valgono 4.725 € di mercato. Pagano un
   debito di 5.250 USDC, 5.000 di prestito e 250 di interessi. Classificato il prelievo come *Restituzione*,
   nella finestra si sceglie USDC come moneta del prestito e si scrive 5250 come debito estinto. La finestra propone
   5.000 di capitale e zero interessi (non ce ne sono di rimasti aperti): si scrive 250 negli interessi.
3. I 5.000 USDC del prestito valgono quanto valevano alla ricezione: 4.600 €.
4. I 250 USDC di interessi valgono la loro parte del valore di mercato dei BTC: 4.725 × 250 / 5.250 = 225 €. Il
   programma non cerca il prezzo dell'USDC, divide il valore dei BTC usciti sul debito estinto.
5. Corrispettivo 4.600 + 225 = 4.825 €, costo 3.000 €, plusvalenza 1.825 €. Il prestito in USDC è chiuso.

Senza il debito indicato il corrispettivo sarebbe il valore di mercato dei BTC, 4.725 €, e la plusvalenza 1.725 €.

Nella stessa moneta il debito estinto è la quantità che esce e non si scrive.

#### Restituzione pagata in euro {#restituzione-euro}

Sulle piattaforme centralizzate un prestito in cripto si rimborsa spesso in euro: la piattaforma toglie gli euro dal
saldo, o li riceve con un bonifico. Il prelievo di euro si classifica come *Restituzione*.

- Escono euro: il prelievo **non ha corrispettivo e non dà plusvalenza**, come ogni prelievo di euro.
- Nella finestra di chiusura si indicano la moneta del prestito e il **debito estinto** in quella moneta. Gli euro non
  possono essere la moneta del prestito.
- La proposta sono gli euro pagati convertiti al prezzo della moneta del prestito di quel momento, al massimo il residuo
  aperto. Con prestiti aperti in più monete la moneta la sceglie l'utente.
- Senza debito estinto la restituzione non chiude niente e compare negli *Errori*, alla voce *Restituzioni e
  liquidazioni senza prestito*.
- Nella *Dashboard* è cashout solo la parte che non paga il prestito: gli euro meno quanto valevano i fondi del prestito
  chiuso quando sono arrivati. La parte del prestito, insieme ai fondi ricevuti, vale come un acquisto di cripto pagato
  con euro già depositati. Il resto, per esempio le spese di una carta pagate con lo stesso saldo, resta cashout.

Esempio:

1. 14 aprile, *Prestito ricevuto* di 500 USDC del valore di 460 €. Gli USDC entrano nel LiFo con costo 460 €.
2. 6 maggio la piattaforma prende 95 € dal saldo per rimborsare. Il prelievo di euro si classifica come *Restituzione*. Quel giorno 1 USDC vale 0,95 €: la finestra propone USDC e 100 di debito estinto
   (95 / 0,95), con zero interessi.
3. Plusvalenza zero, perché escono euro. Il prestito di aprile scende a 400 USDC aperti.
4. 20 maggio si restituiscono 400 USDC del valore di 380 €, classificati come *Restituzione*. Chiudono i 400
   USDC rimasti al valore del prestito: 460 × 400 / 500 = 368 €. Se escono dal LiFo gli USDC del prestito, il costo è
   anch'esso 368 € e la plusvalenza zero. Il prestito è chiuso.

Se al punto 2 si scrivesse 500 come debito estinto, il prestito sarebbe già chiuso, e la restituzione del 20 maggio
non troverebbe prestiti: varrebbe il valore di mercato, 380 €, e comparirebbe negli *Errori*.

Alcune piattaforme usano lo stesso pagamento in euro per più debiti, per esempio il prestito e le spese di una carta di
credito. Il debito estinto del prestito allora è solo una parte: la proposta, che converte tutti gli euro, va corretta.
Per la Credit Line di Nexo il programma classifica da solo fondi e restituzioni, con la regola del debito più vecchio
saldato per primo: vedi le [particolarità degli exchange](particolarita-exchange.html#nexo).

Una restituzione che non trova prestiti aperti, e non paga interessi, vale il valore di mercato e compare nel pulsante
*Errori*, alla voce *Restituzioni e liquidazioni senza prestito*. La correzione apre la
[sezione Prestiti](#sezione-prestiti).

### Liquidazione {#liquidazione}

Il collaterale preso dalla piattaforma diventa *LIQUIDAZIONE PRESTITO*. Il collaterale esce dal LiFo e si calcola la
plusvalenza o la minusvalenza. Il corrispettivo dipende dal **debito estinto**:

- con il debito indicato (per esempio 700 USDC) il corrispettivo è calcolato come per la restituzione: prima gli
  interessi al valore di mercato, poi il capitale al valore dei prestiti chiusi. Debito, interessi e prestiti si indicano
  nella stessa [finestra di chiusura](#finestra-chiusura)
- senza il debito indicato il corrispettivo è il valore di mercato del collaterale liquidato, e la liquidazione compare
  nel pulsante *Errori* alla voce *Restituzioni e liquidazioni senza prestito*.

Il collaterale messo con *Collaterale* sta sul sotto-wallet *Collaterale Bloccato*. La liquidazione lo
riprende da lì: nello stesso istante il programma crea due movimenti di *SBLOCCO PER LIQUIDAZIONE* che riportano nel
wallet la quantità liquidata, al massimo quanto era bloccato. Non cambiano il calcolo, evitano una giacenza negativa nel
wallet e un saldo che non esiste più nel collaterale.

### Sblocco del collaterale {#sblocco}

Il collaterale che torna nel wallet dopo la chiusura si classifica come *Sblocco collaterale*. Le cripto tornano
dal sotto-wallet *Collaterale Bloccato* con il loro costo di carico, senza plusvalenza.

Il programma non accetta uno sblocco se ci sono messe a collaterale della stessa moneta, precedenti e non ancora
classificate: si classificano prima i blocchi e poi gli sblocchi. Uno sblocco maggiore di quanto bloccato lascia il
collaterale in giacenza negativa.

### Il token di debito {#token-di-debito}

L'arrivo del token di debito diventa *MINT TOKEN DI DEBITO* (deposito a costo zero, valore zero) e la sua uscita *BURN
TOKEN DI DEBITO* (uscita senza plusvalenza, valore zero). Il saldo resta quello del debito aperto, ma non entra nei
calcoli delle plusvalenze. Il programma lo fa da solo per i token di debito di AAVE, versioni 2 e 3, a tasso variabile e
stabile, anche con *Assegnazione Automatica* per quelli importati prima.

Con AAVE versione 3 il token di debito serve anche da registro dei prestiti (vedi la sezione seguente).

### Il rinnovo (swapDebt) {#rinnovo}

Su AAVE si può cambiare la moneta del debito, per esempio da USDC a WBTC, senza restituire nulla: si brucia il token di
debito vecchio e si conia quello nuovo. Il programma tratta il cambio come un **rinnovo**: il prestito vecchio si chiude e
quello nuovo prende il suo valore. Il conio del debito nuovo diventa *RINNOVO PRESTITO*, l'uscita del vecchio *BURN TOKEN
DI DEBITO*. Nessuna plusvalenza. I piccoli resti dello scambio che arrivano nel wallet entrano come fondi del prestito
nuovo (*PRESTITO*, costo = valore) e il loro valore si aggiunge al prestito nuovo.

Questo vale solo per la classificazione automatica di AAVE versione 3. A mano il rinnovo non si può indicare (vedi
l'[esempio G](#esempio-g-swapdebt)).

### Gli interessi del collaterale su AAVE {#interessi-atoken}

Il saldo di un aToken cresce da solo, senza movimenti. Con AAVE versione 3 il programma crea, a ogni operazione
sull'aToken, una reward *INTERESSI ATOKEN AAVE* con gli interessi maturati dall'operazione precedente, al prezzo
dell'aToken, e corregge della stessa quantità il movimento dell'aToken. Il saldo non cambia.

La reward segue la casella **Interessi** della scheda *Opzioni – Opzioni Rewards*, spuntata di default:

- **casella spuntata**: la reward è un provento. Entra nel LiFo con costo pari al suo valore e con una plusvalenza pari al
  valore
- **casella senza spunta**: la reward entra nel LiFo a costo zero, senza plusvalenza. Il suo valore conta quando la
  cripto si vende o si scambia.

Per gli anni fino al 2022 conta anche l'opzione sulle
[rendite passive ante 2023](calcolo-plusvalenze-opzioni.html#staking-e-altre-rendite-passive) di *Opzioni – Opzioni di
calcolo*: se è attiva la reward entra a costo zero anche con la casella spuntata.

La casella vale per ogni reward la cui descrizione contiene «interessi» o «interest» e nessuna delle altre parole della
tabella (cashback, staking, airdrop, earn, reward). Le reward degli interessi Aave della carta OKX su X Layer hanno come
descrizione *REWARD* e seguono quindi la casella *Reward Generica*.

## Il registro dei prestiti aperti {#registro}

Il programma non tiene una tabella dei prestiti: li ricava dai movimenti a ogni ricalcolo, nell'ordine cronologico.
Modificare un prestito cambia quindi da solo il corrispettivo delle restituzioni successive.

Ci sono due tipi di registro:

- **per moneta**, per i prestiti classificati a mano: i prestiti in USDC si chiudono con restituzioni in USDC, nello
  stesso gruppo wallet
- **per token di debito**, per i prestiti di AAVE versione 3 classificati da soli: ogni token di debito ha la sua pila,
  che contiene i prestiti e gli interessi maturati. Si chiude con la quantità di token di debito bruciata, dal più
  vecchio. La parte ancora aperta è uguale al saldo del token di debito.

Nella pila di un token di debito:

- ogni **borrow** aggiunge un prestito con la quantità dei fondi e il loro valore
- il **conio** di un borrow comprende anche gli interessi maturati sul debito già aperto: quella parte entra come
  interessi, senza valore, prima del prestito nuovo
- ogni **rimborso** estingue il debito bruciato più gli interessi maturati in quel momento, che AAVE aggiunge al debito
  e brucia nella stessa operazione: per questo il trasferimento del token di debito è al netto. Gli interessi maturati
  si leggono dall'evento della blockchain all'importazione, oppure, quando si paga con la moneta ricevuta in prestito,
  dalla differenza fra pagato e bruciato
- il rimborso paga **prima gli interessi**, quelli maturati ora e quelli già nella pila, al valore di mercato, poi il
  capitale dei prestiti dal più vecchio, al loro valore.

Esempio, tutto in USDC:

1. 10 gennaio, borrow di 1.000 USDC del valore di 900 €. Si coniano 1.000 token di debito. Pila: prestito di gennaio
   (1.000, 900 €).
2. 10 febbraio, borrow di 500 USDC del valore di 460 €. Si coniano 505 token di debito: 5 sono interessi maturati sui
   1.000 già presi. Pila: prestito di gennaio (1.000, 900 €), interessi (5), prestito di febbraio (500, 460 €).
3. 10 marzo, repay di 300 USDC del valore di 270 €. Si bruciano 290 token di debito: gli altri 10 sono interessi maturati
   dal 10 febbraio, saldati ora. Il debito estinto è 290 + 10 = 300.
4. Interessi pagati per primi: i 10 maturati ora e i 5 nella pila, 15 USDC al valore di mercato, 270 × 15 / 300 = 13,50 €.
5. Capitale: 300 − 15 = 285 USDC del prestito di gennaio, 900 × 285 / 1.000 = 256,50 €.
6. Corrispettivo dei 300 USDC: 13,50 + 256,50 = 270 €. Se i 300 USDC pagati hanno un costo di carico di 280 €, la
   restituzione ha una minusvalenza di 280 − 270 = 10 €.
7. Pila dopo il repay: prestito di gennaio (715, 643,50 €), prestito di febbraio (500, 460 €), in tutto 1.215. È il
   saldo del token di debito: 1.000 + 505 − 290 = 1.215.
8. 10 giugno si rimborsa tutto: dal 10 marzo sono maturati altri 12 USDC, si pagano 1.227 USDC e si bruciano 1.215 token
   di debito, il saldo intero. I 12 di interessi valgono il mercato, i 1.215 di capitale chiudono i due prestiti al loro
   valore (643,50 + 460 = 1.103,50 €). Il saldo del token di debito torna a zero.

In tutto si coniano 1.505 token di debito e se ne bruciano 1.505. Si pagano 1.527 USDC: 1.500 di capitale e 27 di
interessi (5 entrati nel debito a febbraio, 10 pagati a marzo, 12 a giugno).

**Prestiti a mano e token di debito.** Quando nella transazione dei fondi classificati a mano c'è anche il conio di un
token di debito, come in un borrow di AAVE, il programma collega quel token di debito alla pila della moneta. Da quel
prestito in avanti tutto quello che riguarda il token di debito usa la pila della moneta: prestiti automatici,
interessi, repay, repay con aToken, liquidazioni e swapDebt. I prestiti a mano e quelli automatici stanno allora nella
stessa pila e si chiudono insieme, dal più vecchio (vedi l'[esempio H](#esempio-h-misto)).

Senza il conio nella stessa transazione e nello stesso wallet (per esempio se il movimento del conio è stato cancellato)
il collegamento non c'è. Restano due ripieghi:

- una restituzione classificata a mano, o una restituzione in un'altra moneta o una liquidazione con il debito estinto
  indicato, che non trova prestiti a mano nella sua moneta (quella del debito, quando è indicato) chiude l'unico token di
  debito AAVE dello stesso gruppo wallet nato da fondi in quella moneta
- una restituzione automatica il cui token di debito non ha prestiti chiude i prestiti a mano nella moneta pagata, se
  paga nella moneta dei fondi.

In quel caso repay con aToken, liquidazioni e swapDebt automatici non trovano il prestito a mano.

## Dove si vede il calcolo {#dove-si-vede}

- **Tabella dei movimenti**: la riga di una restituzione o di una liquidazione mostra il valore di mercato e una
  plusvalenza calcolata sul valore del prestito. La plusvalenza ha un asterisco e il suo tooltip spiega il calcolo.
- **Colonna *Corrispettivo fiscale***: si aggiunge alla tabella con il pulsante *Colonne* e mostra il corrispettivo usato
  dal calcolo.
- **Dettaglio del movimento** e **Giro di un movimento**: riportano la stessa spiegazione, riga per riga (quantità
  restituita o debito estinto, interessi pagati per primi al valore di mercato, prestiti chiusi con la data e il valore,
  corrispettivo).
- **Sezione *Prestiti*** di *Analisi Crypto*: tutti i prestiti e le chiusure in un posto solo (vedi
  [La sezione Prestiti](#sezione-prestiti)).
- **Pulsante *Errori***, voce *Restituzioni e liquidazioni senza prestito*: le restituzioni che non trovano un prestito
  aperto e le liquidazioni senza il debito estinto. Il loro corrispettivo è il valore di mercato. La correzione apre la
  sezione *Prestiti*.

Un repay che paga solo interessi maturati (vedi l'[esempio 4](#esempio-aave-4)) non è un errore: la spiegazione lo dice e
la riga non compare negli *Errori*.

## La sezione Prestiti {#sezione-prestiti}

La scheda *Analisi Crypto – Prestiti* mostra i prestiti ricavati dai movimenti, sia quelli classificati a mano sia quelli
del giro automatico di AAVE versione 3. Non scrive niente: è un quadro per capire e correggere.

![Un prestito restituito in parte, con la sua storia](immagini/prestiti/01.png)

In alto ci sono cinque riquadri, e con un clic si sceglie che cosa vedere:

- **Prestiti aperti**: quelli con del capitale ancora da restituire, e quanto ne resta per moneta
- **Prestiti chiusi**: quelli senza più niente da restituire
- **Restituzioni e liquidazioni**: tutti i movimenti che chiudono dei prestiti, con la loro plusvalenza
- **Da correggere**: le chiusure che non trovano il loro prestito, le scelte non più valide e gli avvisi
- **Collaterale bloccato**: le cripto date a garanzia che non sono ancora tornate.

Il menu a destra mostra solo quello di un exchange o wallet. Sotto i riquadri c'è l'elenco, sotto l'elenco la spiegazione
della riga scelta, e a destra i suoi numeri con i pulsanti. Con il tasto destro su una riga si apre il menu dei movimenti,
con un doppio clic il dettaglio. Passando il mouse sul titolo di una colonna si legge che cosa contiene.

Se nei movimenti non ci sono prestiti, la scheda spiega come farli comparire.

### Un prestito {#scheda-prestito}

- **Fondi ricevuti** e **Valevano**: la quantità ricevuta e il suo valore quando è arrivata.
- **Capitale aperto** e **Al prestito valeva**: quello che resta da restituire e quanto valeva all'arrivo. È il
  corrispettivo di chi lo chiuderà.
- **Vale oggi**: il capitale aperto al prezzo di adesso. È solo un'informazione, non entra in nessun calcolo. Se il prezzo
  non si trova c'è scritto *n.d.*.

La **storia del prestito** ha una riga per ogni restituzione, liquidazione o rinnovo che lo ha chiuso, con quanto restava
aperto dopo. Scegliendo una riga e premendo *Vedi il calcolo* si passa al suo corrispettivo.

A destra, *Quando si chiude* dice se il prestito è il primo della fila o se prima ce ne sono altri, e quanti interessi
maturati restano da pagare. Per un prestito chiuso c'è invece *Come si è chiuso*, con gli interessi pagati insieme al
capitale.

### Una restituzione o una liquidazione {#scheda-chiusura}

![Una restituzione, con il conto del corrispettivo e i lotti del LiFo](immagini/prestiti/02.png)

Sotto l'elenco ci sono due tabelle affiancate, e la differenza fra i loro totali è la plusvalenza:

- **Come si arriva al corrispettivo**: gli interessi, il capitale di ogni prestito chiuso e la parte oltre il capitale. Il
  capitale vale quanto valevano i fondi, il resto vale il mercato.
- **Che cosa scarica il LiFo**: i lotti usciti, dal più recente, con il movimento da cui arrivano e il loro costo. Non sono
  per forza quelli del prestito chiuso, vedi [Perché una restituzione ha una plusvalenza](#plus-restituzione). Se il
  programma non ha ancora ricalcolato le plusvalenze la tabella è vuota.

I pulsanti degli anni mostrano solo i movimenti di un anno, e accanto c'è la loro plusvalenza.

- **Correggi la chiusura** riapre la [finestra di chiusura](#finestra-chiusura), se la riga è classificata a mano. Le
  chiusure di AAVE riconosciute dal programma si cambiano annullando la classificazione della transazione.
- **Dettaglio** apre il movimento.
- **Movimenti** apre *Transazioni Crypto* sui movimenti di quel giorno. *Azzera tutti* riporta la tabella com'era.

### Le chiusure da correggere {#scheda-da-correggere}

| Stato | Che cosa vuol dire |
|---|---|
| *Senza prestito* | prima del movimento non c'è un prestito aperto in quella moneta |
| *Manca il debito* | una liquidazione, o una restituzione in euro, senza il debito estinto |
| *Scelta non valida* | un prestito scelto a mano non c'è più, viene dopo la restituzione o ha meno capitale di quello scelto |
| *Da controllare* | la riga è calcolata come l'hai scelta, ma c'era anche un prestito aperto nella moneta restituita |

A destra si legge che cosa manca, che effetto ha adesso sul corrispettivo e quali prestiti erano aperti quel giorno. Il
pulsante apre la finestra per correggere. Le prime due sono le stesse del pulsante *Errori*, che porta qui.

### Il collaterale bloccato {#scheda-collaterale}

![Il collaterale, con una garanzia rimasta bloccata senza prestiti aperti](immagini/prestiti/03.png)

Una riga per ogni moneta data a garanzia su un exchange o wallet: quanta ne è stata messa, quanta è tornata, quanta ne hanno
preso le liquidazioni e quanta è ancora bloccata. Sotto ci sono i suoi movimenti.

*Nessun prestito aperto* vuol dire che una parte è ancora bloccata, ma su quel wallet non ci sono più prestiti da
restituire. Se la garanzia è tornata indietro, il suo deposito è ancora da classificare come *Sblocco collaterale* o non è
stato importato.

Il collaterale di AAVE non è qui, perché resta nel wallet sotto forma di aToken.

### Perché una restituzione ha una plusvalenza {#plus-restituzione}

Il corrispettivo lo dice il registro dei prestiti, il costo lo dice il LiFo, e sono due cose indipendenti. Il registro
chiude il prestito indicato (o il più vecchio). Il LiFo scarica invece i lotti più recenti della moneta nel gruppo wallet,
e fra questi ci sono anche i fondi di altri prestiti, anche presi su un'altra rete.

Esempio. Il 1° gennaio si ricevono 5 SMOL del valore di 5.000 € (1.000 € l'uno), il 2 gennaio altri 2,5 SMOL del valore
di 2.625 € (1.050 € l'uno). Il 1° febbraio se ne restituisce 1.

1. Il registro chiude il prestito del 1° gennaio: corrispettivo 1.000 €.
2. Il LiFo scarica il lotto più recente, quello del 2 gennaio: costo di carico 1.050 €.
3. Plusvalenza: 1.000 − 1.050 = −50 €. Nella sezione *Prestiti* si vede accanto al
   corrispettivo: il lotto scaricato dal LiFo è quello del prestito del 2 gennaio.

Se di quella moneta non ci sono altri movimenti e alla fine tutti i prestiti sono chiusi, le differenze delle singole righe
si annullano: il costo totale scaricato è la somma dei valori dei prestiti, come il corrispettivo totale. Con un solo
prestito, o con prestiti allo stesso prezzo, ogni restituzione ha plusvalenza zero.

## AAVE versione 3: il giro classificato da solo {#aave-v3}

Il programma classifica da solo le operazioni di AAVE versione 3:

- **all'importazione del wallet**, per le transazioni appena scaricate
- con il pulsante **Assegnazione Automatica**, per quelle importate prima.

Lavora per transazione: classifica insieme tutti i movimenti della stessa transazione e dello stesso wallet, oppure
nessuno. Riconosce queste forme:

| Operazione | Movimenti importati | Come diventano |
|---|---|---|
| borrow | deposito dei fondi + conio del token di debito | *PRESTITO* + *MINT TOKEN DI DEBITO* (con gli eventuali interessi maturati) |
| repay | prelievo del pagamento + burn del token di debito | *RESTITUZIONE PRESTITO* + *BURN TOKEN DI DEBITO* |
| repay con aToken | prelievo dell'aToken + burn | *RESTITUZIONE PRESTITO* + *BURN TOKEN DI DEBITO* |
| repay di soli interessi | scambio pagamento → token di debito | *RESTITUZIONE PRESTITO* al valore di mercato + *MINT TOKEN DI DEBITO* di soli interessi |
| liquidazione | prelievo dell'aToken + burn, in una transazione fatta da altri | *LIQUIDAZIONE PRESTITO* con il debito estinto preso dal burn + *BURN TOKEN DI DEBITO* |
| rimborso col collaterale, fatto da un servizio automatico | scambio aToken → piccolo resto + burn | *RESTITUZIONE PRESTITO* per la parte che paga, scambio per il resto, *BURN TOKEN DI DEBITO* |
| swapDebt | scambi token di debito vecchio → token di debito nuovo, più eventuali resti | *BURN TOKEN DI DEBITO* + *RINNOVO PRESTITO* + resti come *PRESTITO* |
| supply, withdraw e ogni operazione con aToken | scambi o movimenti dell'aToken | reward *INTERESSI ATOKEN AAVE* prima del movimento, quantità dell'aToken corretta |

Gli interessi degli aToken si leggono dagli eventi della blockchain quando si importa il wallet, dai nodi pubblici e
senza chiavi. Per i movimenti importati prima si ricavano solo da supply e withdraw, dove si vedono come differenza fra
la quantità depositata e quella di aToken ricevuta.

Un rimborso col collaterale fatto da un servizio automatico, quando non torna nessun resto nel wallet, ha la stessa forma
di una liquidazione e ne prende il nome. Il calcolo è lo stesso.

## Esempi del giro AAVE versione 3 {#esempi-aave}

Negli esempi i valori in euro sono quelli scritti sui movimenti dall'importazione. Ogni esempio parte da zero.

### Esempio 1: borrow e repay in USDC {#esempio-aave-1}

È l'esempio del [registro](#registro): borrow di 1.000 USDC (900 €), borrow di 500 USDC (460 €) con 505 token di debito
coniati, repay di 300 USDC (270 €) con 290 token di debito bruciati.

Movimenti dopo la classificazione:

| Data | Movimento | Quantità | Valore | Dati del registro |
|---|---|---|---|---|
| 10 gen | *PRESTITO* | +1.000 USDC | 900 € | prestito del token di debito USDC |
| 10 gen | *MINT TOKEN DI DEBITO* | +1.000 variableDebtArbUSDC | 0 € | |
| 10 feb | *PRESTITO* | +500 USDC | 460 € | prestito del token di debito USDC |
| 10 feb | *MINT TOKEN DI DEBITO* | +505 variableDebtArbUSDC | 0 € | 5 di interessi |
| 10 mar | *RESTITUZIONE PRESTITO* | −300 USDC | 270 € | chiude 290 token di debito, interessi prima |
| 10 mar | *BURN TOKEN DI DEBITO* | −290 variableDebtArbUSDC | 0 € | 10 di interessi maturati |

Corrispettivo della restituzione: 13,50 € (15 USDC di interessi al mercato, 10 maturati ora e 5 del conio di febbraio) +
256,50 € (285 USDC del prestito di gennaio) = 270 €. Restano aperti 715 USDC del prestito di gennaio (643,50 €) e 500 del
prestito di febbraio (460 €).

### Esempio 2: repay con aToken e liquidazione {#esempio-aave-2}

1. 10 gennaio, borrow di 1.000 USDC del valore di 900 €, con 1.000 token di debito coniati.
2. 10 marzo, repay con aToken: escono 290 aArbUSDCn del valore di 260 € e si bruciano 300 token di debito. Il programma
   classifica l'uscita dell'aToken come *RESTITUZIONE PRESTITO*. L'aToken non è la moneta dei fondi, quindi la quantità
   di riferimento è il bruciato: 300 USDC del prestito di gennaio, 900 × 300 / 1.000 = 270 €. Il corrispettivo dei 290
   aArbUSDCn è 270 €, non 260 €. Con un costo di carico di 261 € la plusvalenza è 9 €.
3. 10 aprile, un liquidatore prende 0,3 aArbWETH del valore di 800 € e brucia 700 token di debito. La transazione non è
   del wallet, quindi è una *LIQUIDAZIONE PRESTITO*, con il debito estinto preso dal burn: 700 USDC del prestito di
   gennaio, 900 × 700 / 1.000 = 630 €. Il corrispettivo dei 0,3 aArbWETH è 630 €. Con un costo di carico di 750 € la
   minusvalenza è 120 €.
4. Il prestito di gennaio è chiuso tutto (300 + 700 = 1.000) e il saldo del token di debito è zero.

### Esempio 3: swapDebt andata e ritorno, con resti {#esempio-aave-3}

1. 10 gennaio, borrow di 1.000 USDC del valore di 900 €. Nel wallet ci sono solo questi USDC.
2. 10 febbraio, swapDebt da USDC a WBTC: si bruciano 1.000 token di debito USDC e si coniano 0,02 token di debito WBTC.
   Il programma scrive il burn del debito USDC e un *RINNOVO PRESTITO* di 0,02 sul debito WBTC. Il rinnovo chiude i 1.000
   USDC del prestito di gennaio (900 €) e il prestito nuovo di 0,02 WBTC prende quel valore: 900 €.
3. 10 marzo, un servizio automatico riporta il debito in USDC. WBTC è sceso, quindi il debito nuovo è più basso: si
   bruciano 0,02 token di debito WBTC, si coniano 950 token di debito USDC e arrivano nel wallet due resti, 0,000005 WBTC
   (0,30 €) e 1 USDC (0,90 €). Il programma scrive il burn del debito WBTC, un *RINNOVO PRESTITO* di 950 sul debito USDC
   e i due resti come *PRESTITO*. Il prestito nuovo di 950 USDC vale 900 € (dal prestito in WBTC) + 0,30 + 0,90 =
   901,20 €. I resti entrano nel LiFo con costo pari al loro valore.
4. 10 aprile, repay di 950 USDC del valore di 850 €, con 950 token di debito bruciati. Il corrispettivo è 901,20 €, il
   valore del prestito rinnovato.
5. Costo dei 950 USDC dal LiFo: prima il lotto più recente, 1 USDC a 0,90 €, poi 949 USDC del lotto di gennaio,
   900 × 949 / 1.000 = 854,10 €. Costo 855,00 €. Plusvalenza 901,20 − 855,00 = 46,20 €: è il debito sceso da 1.000 a
   950 USDC, più i resti.

### Esempio 4: repay di soli interessi {#esempio-aave-4}

1. 10 gennaio, borrow di 1.000 USDC del valore di 900 €.
2. 10 giugno si rimborsano 98 aArbUSDCn del valore di 88 €, ma gli interessi maturati dal 10 gennaio sono più alti del
   rimborso: invece di bruciarsi, il token di debito cresce di 20. L'importazione lo scrive come scambio di 98 aArbUSDCn
   contro 20 token di debito.
3. Il programma divide lo scambio: *RESTITUZIONE PRESTITO* di 98 aArbUSDCn e *MINT TOKEN DI DEBITO* di 20, tutti
   interessi. La restituzione non chiude nessun prestito: paga solo interessi, quindi il corrispettivo è il valore di
   mercato, 88 €. Non compare negli *Errori*.
4. Pila: prestito di gennaio (1.000, 900 €) e interessi (20). Saldo del token di debito 1.020.

### Esempio 5: rimborso col collaterale fatto da un servizio automatico {#esempio-aave-5}

1. 10 gennaio, borrow di 1.000 USDC del valore di 900 €.
2. 10 maggio un servizio automatico usa il collaterale per pagare parte del debito: escono 0,005 aArbWBTC, tornano nel
   wallet 0,00004 WBTC (2,00 €) e si bruciano 250 token di debito. L'importazione lo scrive come scambio di 0,005
   aArbWBTC contro 0,00004 WBTC più il burn.
3. Il programma divide lo scambio:
   - *RESTITUZIONE PRESTITO* di 0,00496 aArbWBTC, la parte che paga il debito. Il valore è quello dell'aToken. Senza un
     prezzo dell'aToken lo si ricava dal resto: 2,00 × 0,00496 / 0,00004 = 248,00 €.
   - scambio di 0,00004 aArbWBTC contro 0,00004 WBTC, del valore di 2,00 €
   - *BURN TOKEN DI DEBITO* di 250.
4. Corrispettivo della restituzione: la quantità di riferimento è il bruciato, 250 USDC del prestito di gennaio,
   900 × 250 / 1.000 = 225 €. Con un costo di carico dei 0,00496 aArbWBTC di 200 € la plusvalenza è 25 €.
5. Restano aperti 750 USDC del prestito di gennaio (675 €).

Se non torna nessun resto, l'operazione ha la forma di una liquidazione e ne prende il nome. Il calcolo è lo stesso.

### Esempio 6: gli interessi dell'aToken {#esempio-aave-6}

Supply di 2.000 USDC, arrivano 2.000,10 aArbUSDCn. I 0,10 in più sono interessi maturati sugli aArbUSDCn già
depositati. Il programma crea la reward di 0,10 aArbUSDCn e lo scambio diventa 2.000 USDC contro 2.000 aArbUSDCn. Con
un valore dello scambio di 1.800 € la reward vale 1.800 × 0,10 / 2.000 = 0,09 €: entra nel LiFo a costo 0,09 € con
una plusvalenza di 0,09 €.

## Quando la classificazione automatica non parte {#quando-non-parte}

Il programma lascia i movimenti come sono, da classificare a mano, in questi casi:

- **AAVE versione 2** (token come `aUSDC` «Aave interest bearing USDC»): lì gli interessi non compaiono nei movimenti.
  Si classificano da soli solo i token di debito, come *MINT* e *BURN TOKEN DI DEBITO*.
- **Altre piattaforme**, centralizzate o DeFi, comprese quelle simili ad AAVE con token di debito dal nome proprio.
- **Anni con una dichiarazione presentata**: le transazioni con la data in quegli anni non si toccano. Oggi questo si
  vede solo nel log del programma.
- **Transazioni con un movimento già classificato a mano**: il programma non sovrascrive una scelta dell'utente.
- **Forme non riconosciute**, per esempio una transazione che fa più operazioni insieme.
- **X Layer**: gli interessi degli aToken della carta OKX li scrive già l'importazione del wallet, quindi lì il
  programma non aggiunge altre reward.

Per riportare alla classificazione automatica una transazione con un movimento classificato a mano, si annulla quella
classificazione (vedi [Annullare e rifare](#annullare)) e si preme *Assegnazione Automatica*.

## Classificare a mano: le voci del dialogo {#voci-a-mano}

La classificazione si fa dalla scheda *Analisi Crypto – Classificazione Depositi/Prelievi*: si seleziona il movimento e
si preme *Classifica Movimento*. La tabella mostra depositi e prelievi. Uno scambio (due monete nella stessa riga) non
compare: se un passaggio del prestito è stato importato come scambio, lo si divide prima con il tasto destro, *Separa e
unisci – Separa in Deposito/Prelievo*. Ciascuna delle due metà prende il proprio valore in euro (quello dello scambio, o un
prezzo cercato per la sua moneta).

| Movimento | Tessera della finestra | Cosa fa |
|---|---|---|
| deposito dei fondi | *Prestito ricevuto* | fondi a costo = valore, apre il prestito. Senza valore il programma lo chiede |
| prelievo del collaterale | *Collaterale* | sposta le cripto sul *Collaterale Bloccato*, senza plusvalenza |
| prelievo per rimborsare | *Restituzione* | apre la finestra di chiusura: interessi al valore di mercato, capitale al valore dei prestiti chiusi. Si può usare su più prelievi selezionati insieme |
| prelievo di euro per rimborsare | *Restituzione* (sul prelievo in euro) | apre la finestra di chiusura con moneta e debito estinto da indicare. Nessuna plusvalenza. Anche su più prelievi di euro ([restituzione pagata in euro](#restituzione-euro)) |
| prelievo del collaterale liquidato | *Liquidazione* | apre la finestra di chiusura con il debito estinto. Anche su più prelievi |
| deposito del collaterale restituito | *Sblocco collaterale* | riporta le cripto dal *Collaterale Bloccato*, senza plusvalenza |
| conio di un token di debito non riconosciuto | *Costo zero* | entra a costo zero, senza plusvalenza |
| burn di un token di debito non riconosciuto | *Donazione, furto*, poi *BURN* | esce dal LiFo senza plusvalenza |
| interessi ricevuti sul collaterale | *Reward* | reward, secondo le *Opzioni Rewards* |

### La finestra di chiusura {#finestra-chiusura}

Dopo una restituzione o una liquidazione classificata a mano il programma apre una finestra con tre dati e i prestiti
aperti del gruppo wallet prima del movimento:

- **Moneta del prestito** e **Debito estinto totale**: si scrivono solo quando esce un'altra moneta o per una
  liquidazione, nella moneta del prestito (capitale più interessi). Nella stessa moneta il debito è la quantità che esce.
  Per AAVE la proposta è la quantità del token di debito bruciato nella stessa transazione, altrimenti il residuo
  dell'unica moneta con prestiti aperti. Per una restituzione pagata in euro la proposta sono gli euro convertiti al
  prezzo della moneta del prestito, al massimo il residuo, e l'anteprima non mostra un corrispettivo.
- **Interessi maturati e non pagati**: la proposta sono gli interessi rimasti aperti dalle chiusure precedenti. Il
  programma non può sapere quanti interessi sono maturati: li scrive l'utente, anche zero. La parte del debito oltre il
  capitale disponibile vale comunque il valore di mercato, anche se non la si scrive fra gli interessi, e se più tardi si
  classifica un prestito precedente la restituzione lo chiude.
- **Prestiti da chiudere**: una tabella con data, piattaforma, fondi ricevuti, valore al prestito e capitale disponibile
  di ogni prestito, con la casella *Chiudi* e il *Capitale da chiudere*. Il disponibile è il capitale ancora aperto, tolto
  quello che altre restituzioni hanno già scelto. La proposta chiude dal prestito più vecchio il debito meno gli interessi.

Sotto, l'anteprima dice interessi pagati, capitale chiuso con il suo valore, parte oltre il capitale e corrispettivo.

- **Lasciando la proposta** dei prestiti, la riga segue le regole: se dopo cambiano i prestiti precedenti, si ricalcola
  dal più vecchio. Si scrivono solo gli interessi.
- **Cambiando i prestiti** o il capitale, la riga chiude i prestiti scelti. Il capitale scelto è riservato: le altre
  restituzioni, anche precedenti, chiudono dal più vecchio solo quello che resta.
- **Senza scelta** (*Senza debito* per una liquidazione) toglie interessi, scelte e debito: la restituzione segue le
  regole senza interessi dichiarati, la liquidazione vale il valore di mercato e compare negli *Errori*.

Con più movimenti classificati insieme la finestra si apre per ognuno, in ordine di data, e la casella *Usa le proposte
per le altre righe* applica la proposta alle successive senza chiedere. Se il movimento è in un anno con una
dichiarazione presentata, la finestra lo dice.

**L'ordine.** Il registro si ricava dalle date dei movimenti, non dall'ordine in cui si classificano: un prestito
classificato dopo la sua restituzione chiude comunque la restituzione, se questa segue le regole. Una scelta fatta nella
finestra invece resta: se una restituzione in BTC chiude un debito in USDC e dopo si classifica un prestito in BTC
precedente, la restituzione continua a chiudere il debito in USDC, il prestito in BTC resta aperto e la sezione
*Prestiti* lo mostra fra quelle *Da controllare*. L'ordine conta solo per i collaterali: prima le messe a collaterale, poi gli
sblocchi. Per più liquidazioni o restituzioni selezionate insieme la proposta tiene conto di quelle precedenti.

## Esempi di classificazione a mano {#esempi-a-mano}

Ogni esempio parte da zero e usa un solo gruppo wallet.

### Esempio A: piattaforma centralizzata, giro completo {#esempio-a-centralizzata}

Movimenti importati:

| Data | Movimento | Quantità | Valore |
|---|---|---|---|
| 1 mar | acquisto | +0,1 BTC | 5.000 € |
| 5 mar | prelievo verso la piattaforma | −0,1 BTC | 5.200 € |
| 5 mar | deposito dalla piattaforma | +1.000 USDC | 900 € |
| 1 set | acquisto | +20 USDC | 18,50 € |
| 5 set | prelievo verso la piattaforma | −1.020 USDC | 935 € |
| 6 set | deposito dalla piattaforma | +0,1 BTC | 6.000 € |

Classificazione:

1. Il prelievo di 0,1 BTC del 5 marzo: *Collaterale*. I 0,1 BTC passano sul sotto-wallet *Collaterale
   Bloccato* con il loro costo, 5.000 €. Nessuna plusvalenza.
2. Il deposito di 1.000 USDC del 5 marzo: *Prestito ricevuto*. Entra un lotto di 1.000 USDC a costo 900 € e si
   apre un prestito di 1.000 USDC del valore di 900 €. Nessuna plusvalenza.
3. Il prelievo di 1.020 USDC del 5 settembre: *Restituzione*. La finestra di chiusura propone il prestito
   del 5 marzo per 1.000 USDC. Si scrivono 20 USDC negli interessi e si conferma. Lasciandoli a zero il risultato non
   cambia: i 20 USDC oltre i 1.000 di capitale aperto valgono comunque il mercato.
   - Corrispettivo: i 20 USDC di interessi valgono il mercato, 935 × 20 / 1.020 = 18,33 €. I 1.000 USDC di capitale
     chiudono il prestito, 900 €. Totale 918,33 €.
   - Costo dal LiFo: prima il lotto più recente, 20 USDC a 18,50 €, poi 1.000 USDC del prestito, 900 €. Totale 918,50 €.
   - Minusvalenza 918,50 − 918,33 = 0,17 €.
4. Il deposito di 0,1 BTC del 6 settembre: *Sblocco collaterale*. I 0,1 BTC tornano dal *Collaterale Bloccato*
   con il costo di 5.000 €. Nessuna plusvalenza.

Senza la classificazione, il prelievo del collaterale sarebbe stato un cashout a 5.200 € e la restituzione un cashout a
935 € (vedi l'introduzione del manuale [Classificazione dei movimenti](classificazioni-movimenti.html#introduzione)).

### Esempio B: più prestiti e più restituzioni {#esempio-b-piu-prestiti}

1. 10 gennaio, *Prestito ricevuto* di 1.000 USDC del valore di 900 €.
2. 10 febbraio, *Prestito ricevuto* di 500 USDC del valore di 460 €.
3. 10 marzo, *Restituzione* di 1.200 USDC del valore di 1.080 €. I prestiti si chiudono dal più vecchio: tutti i
   1.000 USDC di gennaio (900 €) e 200 USDC di febbraio, 460 × 200 / 500 = 184 €. Corrispettivo 1.084 €.
4. 10 aprile, *Restituzione* di 320 USDC del valore di 290 €. Restano aperti 300 USDC di febbraio, che valgono
   460 × 300 / 500 = 276 €. I 20 USDC oltre sono interessi al valore di mercato, 290 × 20 / 320 = 18,13 €. Corrispettivo
   294,13 €.
5. Tutti i prestiti sono chiusi.

Il costo delle due restituzioni viene dal LiFo, come per ogni uscita, e dipende dai lotti di USDC presenti.

### Esempio C: liquidazione con collaterale bloccato {#esempio-c-liquidazione}

1. 1 febbraio, acquisto di 0,5 WETH per 1.200 €.
2. 2 febbraio, prelievo di 0,5 WETH verso la piattaforma: *Collaterale*. I 0,5 WETH vanno sul
   *Collaterale Bloccato* con il costo di 1.200 €.
3. 2 febbraio, deposito di 1.000 USDC del valore di 900 €: *Prestito ricevuto*.
4. 10 aprile WETH scende e la piattaforma prende 0,4 WETH, del valore di 1.100 €, per estinguere il debito di 1.040 USDC
   (1.000 di prestito e 40 di interessi). Il prelievo di 0,4 WETH si classifica come *Liquidazione*.
   - Il programma crea due movimenti di *SBLOCCO PER LIQUIDAZIONE* che riportano 0,4 WETH dal *Collaterale Bloccato* al
     wallet, nello stesso istante.
   - Poi si apre la finestra di chiusura, che propone USDC e 1000 (il residuo dell'unica moneta con prestiti aperti). Si
     scrive 1040 come debito estinto e 40 negli interessi: la finestra propone 1.000 di capitale.
   - Corrispettivo: i 40 USDC di interessi valgono il mercato, 1.100 × 40 / 1.040 = 42,31 €. I 1.000 USDC di capitale
     chiudono il prestito, 900 €. Totale 942,31 €.
   - Costo dei 0,4 WETH: 1.200 × 0,4 / 0,5 = 960 €. Minusvalenza 960 − 942,31 = 17,69 €.
5. 15 aprile tornano 0,1 WETH: *Sblocco collaterale*, con il costo di 240 €.

Lasciando vuoto il debito estinto, il corrispettivo della liquidazione sarebbe il valore di mercato, 1.100 €, con una
plusvalenza di 1.100 − 960 = 140 €, e la liquidazione comparirebbe negli *Errori*.

### Esempio D: AAVE versione 2 {#esempio-d-aave-v2}

1. 1 marzo, supply di 2 WETH: lo scambio WETH contro 2 aWETH resta uno scambio.
2. 2 marzo, borrow: arrivano 1.000 USDC del valore di 900 € e 1.000 token di debito. Il token di debito si classifica da
   solo come *MINT TOKEN DI DEBITO*. Il deposito degli USDC si classifica a mano come *Prestito ricevuto*.
3. 2 settembre, repay di 1.010 USDC del valore di 920 €. Il burn del token di debito si classifica da solo. Il prelievo
   degli USDC si classifica a mano come *Restituzione*. Corrispettivo: 1.000 USDC chiudono il prestito, 900 €,
   e i 10 di interessi valgono 920 × 10 / 1.010 = 9,11 €. Totale 909,11 €.
4. 3 settembre, withdraw di 2,004 aWETH contro 2,004 WETH. Con la versione 2 gli interessi dell'aToken non compaiono nei
   movimenti: il programma conosce 2 aWETH e il withdraw ne fa uscire 2,004, quindi l'aWETH va in giacenza negativa di
   0,004.
5. Per sistemare la giacenza si usa *Correggi la giacenza* nella scheda *Giacenze a data* (vedi
   [Correggere una giacenza](giacenze-a-data.html#rettifica)): si sceglie il wallet, il token aWETH, il movimento di
   supply del 1 marzo, e si scrive come giacenza finale 2,004. Il programma propone un deposito di 0,004 aWETH, da
   classificare come *Provento*. Se il movimento creato non ha un valore in euro, lo si indica a mano come per ogni
   movimento senza prezzo.
6. Il deposito creato prende la data del movimento scelto, qui il supply del 1 marzo: il provento conta in quella data e
   con il valore di quel momento, anche se supply e withdraw cadono in anni diversi. Scegliendo un movimento più vicino
   al withdraw, o inserendo il deposito a mano con la data voluta, il provento prende quella data.

### Esempio E: piattaforme simili ad AAVE {#esempio-e-fork}

Su una piattaforma con un proprio token di debito (per esempio `debtUSDC` di una piattaforma che il programma non conosce)
il programma non riconosce né i fondi né il token di debito. Si classifica tutto a mano:

1. deposito dei fondi: *Prestito ricevuto*
2. conio del token di debito: *Costo zero*
3. pagamento del rimborso: *Restituzione*
4. burn del token di debito: *DONAZIONE, FURTO, BURN di Cripto-Attività*, poi *BURN*.

Il calcolo dei fondi e del rimborso è quello dell'esempio D. Il token di debito entra a costo zero ed esce senza
plusvalenza, quindi non cambia le plusvalenze.

### Esempio F: rimborso con aToken o con il collaterale, a mano {#esempio-f-atoken}

Con AAVE versione 3 il repay con aToken si classifica da solo e trova anche i prestiti classificati a mano (esempio H).
Questo esempio serve quando la classificazione automatica non parte, per esempio su una piattaforma che il programma non
conosce o in un anno con una dichiarazione presentata.

La restituzione a mano chiude i prestiti **nella moneta che esce**. Se si rimborsa un prestito in USDC con 290 aArbUSDCn,
la moneta che esce è aArbUSDCn e non c'è un prestito in aArbUSDCn. Classificando il prelievo come *Restituzione*
nella finestra di chiusura si sceglie USDC come moneta del prestito e si scrive 300 come debito estinto (la quantità di
token di debito bruciata): il
corrispettivo è quello del prestito, 900 × 300 / 1.000 = 270 €, come nell'[esempio 2](#esempio-aave-2). Lasciando vuoto la
restituzione vale il valore di mercato (260 €) e compare negli *Errori*.

Se le cripto sono state prese dalla piattaforma, e non mandate da chi ha il prestito, la tessera è *Liquidazione*, con la stessa finestra e lo stesso corrispettivo. Nella *Dashboard* le due voci contano allo
stesso modo.

Lo stesso vale per un rimborso pagato con altre cripto su una piattaforma centralizzata, per esempio BTC usati per
rimborsare un prestito in USDC: *Restituzione* con il debito estinto in USDC.

### Esempio G: swapDebt a mano {#esempio-g-swapdebt}

Con AAVE versione 3 lo swapDebt si classifica da solo come rinnovo, anche quando il prestito è stato classificato a mano
(esempio H). Questo esempio serve quando la classificazione automatica non parte.

A mano il rinnovo non si può indicare. Uno swapDebt da USDC a USDT si importa come scambio fra i due token di debito. Lo si
divide con *Separa in Deposito/Prelievo* e si classificano le due metà come burn (uscita del debito USDC) e come deposito
a costo zero (entrata del debito USDT), come nell'esempio E.

Il prestito in USDC resta aperto nel registro, e una restituzione successiva in USDT non ha prestiti in USDT da chiudere.

Per chiudere il prestito vecchio al suo valore si classifica la restituzione in USDT come *Restituzione* e,
nella finestra di chiusura, si indica il debito estinto nella moneta vecchia. Esempio:

1. 10 gennaio, *Prestito ricevuto* di 1.000 USDC del valore di 900 €.
2. 10 febbraio, swapDebt: si bruciano 1.000 token di debito USDC e si coniano 1.010 token di debito USDT.
3. 10 maggio si rimborsano 1.010 USDT del valore di 930 €. Classificando il prelievo come restituzione con debito estinto
   1000 USDC e interessi 0, il corrispettivo è 900 €, il valore del prestito di gennaio. È lo stesso risultato che la classificazione
   automatica dà con il rinnovo. Lasciando vuoto il debito, la restituzione vale il valore di mercato e compare negli
   *Errori*.

Con rimborsi a più riprese si indica ogni volta la parte di debito vecchio che si chiude, in proporzione: per 505 dei
1.010 USDT, 500 USDC.

### Esempio H: prestito a mano e chiusure automatiche {#esempio-h-misto}

Chi ha classificato a mano i fondi di un borrow AAVE versione 3 prima che esistesse la classificazione automatica (o li
ha in un anno con una dichiarazione presentata) ha un prestito nel registro **per moneta**. Le chiusure classificate da
sole lo trovano lo stesso, perché nella transazione del borrow c'è il conio del token di debito e il programma collega
il token di debito alla pila della moneta (vedi [Il registro dei prestiti aperti](#registro)).

| Chiusura automatica | Trova il prestito a mano? | Risultato |
|---|---|---|
| repay | sì | corrispettivo al valore del prestito |
| repay con aToken | sì | corrispettivo al valore del prestito |
| liquidazione | sì | corrispettivo al valore del prestito |
| swapDebt | sì | il prestito a mano si chiude e quello nuovo prende il suo valore |

Esempio:

1. 10 gennaio, borrow: arrivano 1.000 USDC del valore di 900 € e 1.000 token di debito. Il deposito degli USDC è
   classificato a mano come *Prestito ricevuto*. Il conio del token di debito si classifica da solo come *MINT
   TOKEN DI DEBITO*. Pila degli USDC: prestito di gennaio (1.000, 900 €).
2. 10 marzo, repay con 290 aArbUSDCn del valore di 260 €, con 300 token di debito bruciati. Si classifica da solo come
   *RESTITUZIONE PRESTITO* e chiude 300 USDC del prestito di gennaio: corrispettivo 900 × 300 / 1.000 = 270 €.
3. 10 aprile, liquidazione di 0,3 aArbWETH del valore di 800 €, con 700 token di debito bruciati. Si classifica da sola
   come *LIQUIDAZIONE PRESTITO* e chiude i 700 USDC rimasti: corrispettivo 900 × 700 / 1.000 = 630 €.
4. Il prestito di gennaio è chiuso e niente compare negli *Errori*.

Sono gli stessi numeri dell'[esempio 2](#esempio-aave-2), dove il borrow si classifica da solo.

Se invece del repay e della liquidazione il 10 febbraio c'è uno swapDebt dei 1.000 token di debito USDC verso il debito
WBTC, il prestito di gennaio si chiude e il prestito nuovo in WBTC prende il suo valore, 900 €, come
nell'[esempio 3](#esempio-aave-3).

Sullo stesso token di debito possono esserci anche prestiti classificati da soli, per esempio un borrow di febbraio di
500 USDC del valore di 460 €. La pila è una sola e i rimborsi chiudono dal più vecchio: un repay con aToken che brucia
1.200 token di debito chiude i 1.000 USDC di gennaio (900 €) e 200 USDC di febbraio (184 €), corrispettivo 1.084 €.

Il collegamento manca se nella transazione dei fondi non c'è il conio del token di debito, per esempio perché quel
movimento è stato cancellato. Allora solo il repay pagato in USDC trova il prestito, e le altre chiusure valgono il
valore di mercato e compaiono negli *Errori*. Le due strade per sistemare:

- **tutto automatico**: si annulla la classificazione a mano dei fondi (vedi [Annullare e rifare](#annullare)) e si
  preme *Assegnazione Automatica*. Il borrow si classifica da solo, se la sua transazione ha il conio. Non vale per gli
  anni con una dichiarazione presentata, che il programma non tocca.
- **chiusura a mano**: si annulla la classificazione automatica della chiusura e la si classifica a mano con il debito
  estinto, per esempio `700 USDC`: *Restituzione* per un repay, *Liquidazione* per una
  liquidazione (esempi F e G).

## Annullare e rifare {#annullare}

Una classificazione si annulla dal dialogo di classificazione, scegliendo la tessera *Non classificato*.

- **Classificazione a mano**: tornano come all'importazione il movimento e quelli creati con lui (per esempio gli
  sblocchi per liquidazione). Il debito estinto indicato si toglie.
- **Classificazione automatica di AAVE versione 3**: annullando uno qualunque dei movimenti della transazione tornano
  com'erano all'importazione **tutti** i movimenti della transazione, comprese le reward degli interessi e le parti
  divise. Un'*Assegnazione Automatica* successiva la riclassifica.
- Un movimento creato dalla classificazione automatica (una reward, la parte di un movimento diviso, un rinnovo) non si
  riclassifica a mano: il programma chiede di annullare prima la classificazione della transazione.
- Cancellando tutti i movimenti di una transazione classificata, per esempio togliendo il wallet con i suoi movimenti,
  se ne vanno davvero. Cancellando solo un movimento creato dalla classificazione, per esempio una reward, la transazione
  torna com'era all'importazione.

Le modifiche vanno salvate dalla scheda *Transazioni Crypto*, come ogni altra.

## Limiti e cose da sapere {#limiti}

- **Il debito non si sottrae.** Il quadro W/RW elenca quello che si possiede: i fondi ricevuti in prestito ci sono come le
  altre cripto, il debito non riduce le giacenze.
- **Il corrispettivo a valore di prestito vale per restituzioni e liquidazioni.** Una vendita dei fondi presi in prestito
  è una vendita come le altre.
- **Gli interessi degli aToken di AAVE versione 2** non compaiono nei movimenti: si recuperano con *Correggi la giacenza*
  (esempio D).
- **Gli interessi degli aToken di AAVE versione 3** seguono la casella *Interessi* delle *Opzioni Rewards*, spuntata di
  default: un provento, oppure costo zero. Per gli anni fino al 2022 conta anche l'opzione sulle rendite passive ante
  2023.
- **Interessi prima del capitale.** È la regola dell'art. 1194 del codice civile per i debiti in denaro, usata per
  analogia. Un prestito di cripto è un mutuo di cose fungibili, e la giurisprudenza riferisce la regola alle obbligazioni
  in denaro con interessi già esigibili.
- **Il prestito più vecchio** è l'ultimo dei criteri che l'art. 1193 del codice civile dà quando chi paga non dichiara
  quale debito estingue (prima vengono il debito scaduto, il meno garantito e il più oneroso, che il programma non
  conosce). La scelta fatta nella finestra di chiusura prevale sempre.
- **Nel rimborso con aToken e nelle liquidazioni di AAVE importati prima di questa versione** gli interessi maturati al
  momento della chiusura non sono stati letti dalla blockchain: si pagano per primi solo quelli già entrati nel debito.
- **Il rinnovo** esiste solo nella classificazione automatica. A mano si classifica la restituzione nella moneta nuova
  con il debito estinto nella moneta vecchia (esempio G).
- **Prestiti a mano e chiusure automatiche** si trovano quando il conio del token di debito è nella stessa transazione dei
  fondi (esempio H). Senza il conio solo il repay pagato nella moneta dei fondi trova il prestito.
- **Una pila per moneta.** Un token di debito collegato a un prestito a mano usa la pila della moneta, che contiene anche
  gli altri prestiti classificati a mano in quella moneta e nello stesso gruppo wallet, anche di altre piattaforme. Un
  repay o una liquidazione automatica di AAVE chiude per primo il più vecchio di tutti. Con le
  [plusvalenze per gruppo wallet](calcolo-plusvalenze-opzioni.html#plusvalenze-globali-o-per-gruppo-wallet) e le
  piattaforme in gruppi diversi le pile restano separate.
- **Restituzione in una moneta diversa da quella del prestito**: il debito estinto si indica nella moneta del prestito
  (esempi F e G). Senza debito indicato vale il valore di mercato e compare negli *Errori*.
- **Assegnazione Automatica** gira sulla finestra del programma. Per il valore di uno swapDebt e di un rimborso col
  collaterale può chiedere un prezzo in rete, come fanno già le altre fasi.

Vedi anche il manuale [Classificazione dei movimenti](classificazioni-movimenti.html), opzioni 7 e 8 dei depositi e 6, 7 e 9
dei prelievi.

[Torna all'indice della documentazione](./)
