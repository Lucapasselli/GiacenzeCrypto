---
layout: default
title: Classificazione dei movimenti
---

# Classificazione dei depositi e dei prelievi

- [Introduzione](#introduzione)
- [Panoramica delle opzioni](#panoramica-delle-opzioni)
- [La finestra di classificazione](#finestra-di-classificazione)
- [Classificazione dei movimenti di DEPOSITO](#classificazione-dei-movimenti-di-deposito)
- [Classificazione dei movimenti di PRELIEVO](#classificazione-dei-movimenti-di-prelievo)

## Introduzione {#introduzione}

Affinché il calcolo delle plusvalenze avvenga in maniera corretta è **necessario** che ogni movimento di
deposito e prelievo venga classificato correttamente.

I movimenti di deposito o prelievo possono infatti portare o meno alla generazione di
plusvalenze/minusvalenze a seconda della loro tipologia.

*Esempio*: un movimento di prelievo potrebbe derivare da un trasferimento su un altro wallet di
proprietà, oppure essere un cashout. Nel primo caso non vi è alcuna plusvalenza, nel secondo la
plusvalenza viene calcolata.

**NB** — dalla versione 1.0.29 del programma tutti i **movimenti non classificati** manualmente vengono
conteggiati nel modo seguente:

- **movimenti di prelievo**: vengono considerati alla stregua di un **cashout**;
- **movimenti di deposito**: vengono considerati come movimenti a **costo di carico zero**.

Prima della versione 1.0.29 i movimenti non classificati non venivano invece presi in considerazione in
alcun modo nei calcoli delle plusvalenze.

Nelle sezioni successive si analizzano tutte le possibilità offerte dal programma per la classificazione
dei movimenti.

## Panoramica delle opzioni {#panoramica-delle-opzioni}

La classificazione dei depositi e dei prelievi si trova nella sezione **Analisi –
Depositi e prelievi**. A sinistra c'è l'elenco dei movimenti, a destra i dati e le azioni
del movimento selezionato:

![Elenco dei movimenti da classificare e scheda del movimento selezionato](immagini/classificazioni-movimenti/01.png)

### L'elenco {#elenco}

L'elenco mostra i depositi e i prelievi ancora da classificare. In alto ci sono i filtri:

- **Wallet** e **Token** — mostrano solo i movimenti di un wallet, di un gruppo wallet o di un token.
- **Tutti / Depositi / Prelievi** — mostra un verso solo. Il numero dice quante righe ha ognuno.
- **Anche i già classificati** — aggiunge i movimenti che hanno già una classificazione, per rivederla o
  cambiarla.
- **Anche i FIAT** — aggiunge i depositi e i prelievi in euro e nelle altre valute. Senza classificazione
  sono già completi, si classificano solo per collegare un giroconto o la restituzione di un prestito.

Sotto i filtri una barra dice quanti movimenti sono già classificati e quanti ne restano, con il loro valore
in euro. Conta i depositi e i prelievi cripto del wallet e del token scelti, senza i FIAT.

L'ultima colonna dice a che punto è ogni movimento:

- **Da classificare** — manca la classificazione.
- **Controparte probabile** — manca la classificazione, ma nell'archivio c'è un movimento opposto della
  stessa moneta, su un altro wallet, con quantità simile e a meno di 24 ore di distanza, anch'esso da
  classificare. È solo un'indicazione, con lo stesso criterio con cui la finestra di classificazione
  evidenzia il movimento da abbinare: finché non lo classifichi il movimento conta come non classificato.
- la classificazione scelta, in verde, se il movimento ne ha già una.

Nella colonna *Valore* la scritta *senza prezzo* indica un movimento per cui il programma non ha trovato un
prezzo. Un NFT ha nella colonna *Moneta* il [nome della sua collezione](giacenze-a-data.html#nome-nft), con
sotto il numero e il contratto. Con il tasto destro sull'intestazione di una colonna si filtrano i suoi valori. Il pulsante
**Colonne** in alto a destra aggiunge all'elenco il gruppo wallet, il dettaglio DeFi, la controparte e le
note, e cambia l'ordine delle colonne.

### Il movimento selezionato {#movimento-selezionato}

Selezionando una riga la parte destra mostra quantità, valore, data, wallet, gruppo, controparte e note. Di un
NFT dice che è un NFT, e ne mostra il nome e il contratto per intero. Sotto
ci sono le possibili controparti, con la distanza in tempo e in valore, oppure i movimenti già collegati se il
movimento è classificato. Con il tasto destro su uno di questi si apre il menu dei movimenti, con il doppio
clic il suo dettaglio.

- **Classifica movimento** — apre la [finestra di classificazione](#finestra-di-classificazione). Se il
  movimento ha già una classificazione il pulsante si chiama **Cambia classificazione**.
- **Crea mov. opposto** — crea il movimento opposto su un altro wallet, utile quando si vogliono inserire i
  movimenti manualmente.
- **Dettaglio DeFi** — in caso di transazione in DeFi apre l'explorer corrispondente per analizzare la
  transazione più nel dettaglio (funziona solo per le blockchain supportate).
- **Identifica come SCAM** — marca il token del movimento selezionato come token spazzatura, così da
  escluderlo dai calcoli e dai prospetti. Funziona anche su più righe selezionate insieme. La stessa
  marcatura, con le stesse regole, è anche nel menu del tasto destro sulle tabelle dei movimenti
  (*Altre modifiche – Identifica il token come SCAM*): agisce sui depositi e prelievi cripto selezionati e
  non considera gli altri movimenti. I token segnati si ritrovano in *Analisi – Token scam*, dove il segno si può
  togliere (vedi il manuale [Token scam](token-scam.html)).
- **Duplica** — crea una copia del movimento selezionato, utile quando una sola riga importata rappresenta
  in realtà due operazioni.

Con Ctrl o Maiusc si selezionano più righe insieme. La parte destra mostra allora quanti depositi e quanti
prelievi sono, il valore totale e il loro elenco, e il pulsante li classifica tutti in una volta.

### Le azioni su tutto l'elenco {#azioni-elenco}

- **Assegnazione automatica** — il programma cerca in autonomia gli scambi relativi a wallet di
  proprietà e li associa. Assicurarsi di aver prima censito tutti i wallet. Sistema anche i
  [token di debito di AAVE](#token-di-debito-aave). Vale anche per i movimenti nascosti dal selettore
  Tutti / Depositi / Prelievi. Se hai selezionato più righe chiede se limitarsi a quelle.
- **Cerca SCAM** — verifica tramite GoPlusLabs i token che ne hanno i requisiti (solo depositi e prelievi
  non classificati, non valorizzati, con indirizzo e rete noti) e propone quelli risultati sospetti. In
  [Token scam](token-scam.html#forse-scam) gli stessi token hanno il loro elenco, con quello che si vede dal nome.
- **Guida** — apre questa documentazione.

## La finestra di classificazione {#finestra-di-classificazione}

Il pulsante **Classifica movimento** apre la finestra di classificazione, la stessa che si apre dalla voce *Classifica movimento* del tasto destro sulle tabelle dei movimenti. Si legge dall'alto in basso.

![La finestra di classificazione con la scheda informativa](immagini/classificazioni-movimenti/12.png)

1. **Movimento**: il movimento da classificare, oppure i movimenti se ne sono selezionati più d'uno. Una selezione multipla accetta solo depositi o solo prelievi, e solo cripto o solo euro.
2. **Tessere dei tipi**: una tessera per ogni classificazione possibile. Cambiano con il movimento: un deposito ha le tessere dei depositi, un prelievo quelle dei prelievi, un movimento in euro solo il giroconto e la restituzione di un prestito. La tessera scelta ha il contorno colorato. Se il movimento è già classificato, all'apertura è scelta la sua tessera. In fondo c'è sempre **Non classificato**.
3. **Informazioni sulla scelta**: per la tessera scelta spiega che cosa fa, che effetto ha sul calcolo e cosa serve per confermare, per esempio un movimento da scegliere nella tabella sotto o una finestra che si apre alla conferma. Il pulsante *Nascondi* la chiude e *Mostra* la riapre. Su uno schermo basso, meno di 900 pixel di altezza utile, parte chiusa.
4. **Movimento da abbinare**: compare solo per le tessere che collegano un altro movimento, cioè *Trasferimento*, *Scambio differito* e *Annullo spesa*. Nella testata ci sono i filtri dei candidati. *Differenza massima di quantità (%)* vale per i trasferimenti e dice quanto può differire la quantità dei due movimenti, la differenza diventa una commissione. *Finestra di ricerca (giorni)* vale per lo scambio differito e per l'annullo di una spesa. L'ultima scelta dei due filtri viene ricordata per la classificazione successiva.
5. **Note**: un testo libero che resta sul movimento.

**OK** classifica, **Annulla** chiude senza cambiare nulla. Su uno schermo piccolo la finestra scorre, ma OK e Annulla restano sempre in vista.

**Non classificato** toglie la classificazione data al movimento e lo riporta come all'importazione, insieme ai movimenti creati con quella classificazione. Un prelievo non classificato conta come un cashout, un deposito non classificato conta a costo di carico zero.

Ogni tessera corrisponde a un'opzione descritta nelle due sezioni seguenti.

| Deposito | Opzione | Prelievo | Opzione |
|---|---|---|---|
| Reward | 1 | Cashout | 1 |
| Costo zero | 2 | Donazione, furto | 2 |
| Trasferimento | 3 | Trasferimento | 3 |
| Acquisto | 4 | Scambio differito | 4 |
| Scambio differito | 5 | A vault | 5 |
| Da vault | 6 | Liquidazione | 6 |
| Prestito ricevuto | 7 | Collaterale | 7 |
| Sblocco collaterale | 8 | Spesa con carta | 8 |
| Annullo spesa | 9 | Restituzione | 9 |
| Ritiro posizione | [Posizioni di liquidità](#posizioni-uniswap-v3) | Versamento posizione | [Posizioni di liquidità](#posizioni-uniswap-v3) |

## Classificazione dei movimenti di DEPOSITO {#classificazione-dei-movimenti-di-deposito}

Aprendo la finestra su un movimento di deposito le tessere sono queste:

![Opzioni per un movimento di deposito](immagini/classificazioni-movimenti/02.png)

### Opzione 1 – AIRDROP, CASHBACK, EARN, ecc. {#opzione-1--airdrop-cashback-earn-ecc}

Scegliendo la prima opzione il programma propone la maschera seguente, in cui viene chiesto nello
specifico il tipo di movimento da assegnare.

![Tipi di movimento in ingresso](immagini/classificazioni-movimenti/03.png)

Questo serve perché, a seconda del tipo di movimento scelto, si potrebbe generare o meno una plusvalenza
immediata. Le opzioni personalizzabili a riguardo si trovano nella sezione **Opzioni – Rewards**.

### Opzione 2 – DEPOSITO CON COSTO DI CARICO A ZERO {#opzione-2--deposito-con-costo-di-carico-a-zero}

È una categoria generica con cui si segnala al programma di trattare il movimento di deposito con costo
di carico zero (alla stregua di taluni airdrop). Nel campo note si può specificare la motivazione.

![Deposito a costo di carico zero](immagini/classificazioni-movimenti/04.png)

### Opzione 3 – TRASFERIMENTO TRA WALLET DI PROPRIETÀ {#opzione-3--trasferimento-tra-wallet-di-proprietà}

Scegliendo questa opzione, nella parte bassa il programma propone tutti i movimenti di prelievo
compatibili con un possibile trasferimento tra wallet.

![Scelta del prelievo da associare](immagini/classificazioni-movimenti/05.png)

Per trovare più in fretta il movimento giusto, il programma confronta data e valore in euro. Il valore
dei movimenti che si discosta al massimo del 5% da quello che si sta classificando è scritto in verde.
I movimenti più probabili, quelli con valore entro il 5% e più vicini nel tempo, hanno l'intera riga in
giallo e la tabella scorre fino al primo di loro. Se due movimenti sono quasi alla pari si colorano
entrambi. Per un token senza prezzo il confronto si fa sulla quantità. Il giallo è solo un aiuto: la
riga non viene selezionata da sola, il movimento da associare va sempre scelto con il clic.

Selezionando il prelievo desiderato e premendo **OK** i due movimenti vengono associati. Eventuali
differenze di quantità vengono convertite in commissioni.

*Esempio*:

- movimento di prelievo di 1,00 USDT;
- movimento di deposito di 0,99 USDT.

Una volta associati si avranno un prelievo e un deposito di 0,99 USDT e un movimento classificato come
commissione di 0,01 USDT.

A seconda dell'opzione scelta in **Opzioni – Opzioni di calcolo**, il trasferimento risulterà totalmente
irrilevante ai fini del calcolo della plusvalenza, oppure servirà a spostare il costo di carico dal
movimento di prelievo a quello di deposito.

### Opzione 4 – ACQUISTO CRYPTO o DONAZIONE {#opzione-4--acquisto-crypto-o-donazione}

Scegliendo questa opzione il programma propone la maschera seguente, in cui viene chiesto nello
specifico il tipo di movimento da assegnare.

![Acquisto o donazione](immagini/classificazioni-movimenti/06.png)

Scegliendo **ACQUISTO CRYPTO** si presuppone che il deposito sia in realtà un acquisto effettuato, ad
esempio, da una piattaforma esterna come MoonPay o analoghe. Il programma chiede quindi di inserire
l'importo in euro usato per l'acquisto; è opportuno indicarlo **al netto** delle commissioni pagate per
il servizio.

![Importo dell'acquisto](immagini/classificazioni-movimenti/07.png)

Scegliendo **DONAZIONE** il programma propone una maschera analoga, in cui però va indicato il costo di
carico della cripto trasferito dal donante.

![Costo di carico della donazione](immagini/classificazioni-movimenti/08.png)

Per capire come funzionano le donazioni si rimanda a
[questo articolo di CryptoBooks](https://cryptobooks.tax/it/blog/donazione-criptovalute).

### Opzione 5 – SCAMBIO CRYPTO DIFFERITO {#opzione-5--scambio-crypto-differito}

Può capitare che un token cambi contratto e venga chiesto agli utenti di caricarlo su una piattaforma,
per poi ricevere il token nuovo nel proprio wallet. A livello di movimenti si vedrà, ad esempio, un
prelievo di TOKEN_OLD e un deposito di TOKEN_NEW.

Quello che interessa è indicare al programma che TOKEN_OLD è stato scambiato con
TOKEN_NEW: per farlo bisogna scegliere il movimento di controparte da associare, come nell'
[Opzione 3 – Trasferimento tra wallet](#opzione-3--trasferimento-tra-wallet-di-proprietà).
Anche qui i movimenti con valore vicino sono in verde e i più probabili per data e valore hanno la riga
in giallo, come descritto in quell'opzione. Data e valore contano in proporzione: uno scarto di valore
pari al 5% pesa quanto una distanza pari alla finestra di ricerca. Un movimento senza valore non viene mai indicato
come probabile.

Il programma simulerà quindi il caricamento del token su una piattaforma DeFi che si occupa dello
scambio e del trasferimento sul wallet di destinazione. Scambio e trasferimento avranno la stessa data
del movimento di deposito.

Lo scambio segue le stesse regole di ogni altro scambio:
- se **non è fiscalmente rilevante**, il costo di carico passa dal token di origine a quello di destinazione. È il
  caso di un token che cambia contratto, quando i due token sono dello stesso tipo e le *Opzioni di calcolo* non
  rendono rilevante lo scambio.
- se **è rilevante**, per esempio quando si riceve un E-Money token, il programma calcola la plusvalenza o la
  minusvalenza e il token ricevuto prende come costo di carico il valore dello scambio.

La finestra propone i movimenti entro i giorni indicati in *Finestra di ricerca (giorni)*, sia dopo
sia prima del movimento che si classifica. Quando il deposito viene prima del prelievo la riga lo dice accanto
al tipo: *(prima)* se si sta classificando il prelievo e il deposito è anteriore, *(dopo)* se si sta classificando
il deposito e il prelievo viene dopo. Questi movimenti pesano meno nella scelta dei più probabili, perché di
solito il deposito segue il prelievo.

Se il deposito è anteriore al prelievo (per esempio uno scambio OTC in cui la controparte paga per primo
e le cripto vengono spedite dopo), lo scambio resta alla data del deposito, cioè al momento in cui si
incassa. Se lo scambio è rilevante, la plusvalenza è a quella data. Fra le due date la moneta ceduta è però ancora nel wallet, e il
programma la tiene in vista con un token di possesso, per esempio `ETH.DA_CONSEGNARE`:
- all'ingresso della moneta ricevuta, alla data del deposito, entra il token `ETH.DA_CONSEGNARE` con la
  quantità ceduta, mentre lo scambio scarica gli ETH veri, con la plusvalenza se è rilevante
- il prelievo originale esce come `ETH.DA_CONSEGNARE` alla sua data, senza plusvalenza, perché quella
  dell'operazione è già sullo scambio
- scambio, uscita e ingresso stanno sul wallet del prelievo e portano una nota che spiega il token, e i cinque
  movimenti sono collegati fra loro come in ogni scambio differito.

Il token non ha lotti LIFO e non porta plusvalenza. Nel quadro RT e in *Giacenze a data* ha costo di carico
uguale al valore, quindi plusvalenza latente zero, e il suo valore entra comunque nelle rimanenze. Si prezza come
la moneta di cui è la copia. Nel quadro W/RW resta in vista dal deposito al prelievo (Rilevanza A con la giacenza,
metodi B, C e D con un lotto che si apre al deposito e si chiude al prelievo), così il quadro non perde la moneta
ancora nel wallet. Se mancano gli ETH al momento del deposito e li si compra dopo, il saldo negativo compare
sugli ETH, non sul token. La forma con il token vale quando si cede una moneta cripto e si riceve una cripto
oppure euro: la vendita OTC con il bonifico del compratore prima della consegna è il caso più comune. Con gli
euro lo scambio è una vendita alla data del bonifico, e gli euro che la vendita fa entrare sul wallet del prelievo
ne escono nello stesso istante, quindi lì non restano nemmeno un giorno: risultano sul conto dove è arrivato il
bonifico. Quando invece si pagano in euro delle cripto già ricevute, con una moneta SCAM, con i derivati o con
piattaforme particolari come *Dual Savings* resta la piattaforma di scambio creata dal programma, con l'ingresso
alla data del deposito. Lo stesso vale se deposito e prelievo cadono nello
stesso giorno e al momento del deposito la moneta ceduta è già nel wallet, per esempio i pochi secondi di scarto
di certe conversioni: il token non serve e non compare nessuna riga in più nel quadro W/RW. Se invece la moneta
ceduta arriva dopo il deposito, anche nello stesso giorno, si usa il token, così il saldo negativo si vede sulla
moneta. Annullando la classificazione il prelievo torna alla
sua moneta.

Lo scambio differito si fa solo fra monete diverse. Se il prelievo e il deposito hanno lo stesso nome di moneta il
programma lo dice e non abbina i due movimenti: lo scambio permuterebbe la moneta con se stessa e, con il deposito
prima del prelievo, le monete cedute sarebbero quelle ricevute con il deposito. Vale anche per due token con lo stesso
nome e address diversi, perché il programma tiene i costi di carico per nome: per abbinarli si rinomina prima uno dei
due token.

*Trasla Orario* sposta i movimenti di uno scambio differito insieme al prelievo o al deposito che si trasla, ma
non accetta uno spostamento che invertirebbe l'ordine fra deposito e prelievo: con l'ordine invertito lo scambio
ha un'altra forma. In quel caso il programma lo dice e lascia fermo il movimento: si annulla la classificazione,
si trasla l'orario e si classifica di nuovo. Selezionando insieme prelievo e deposito e spostandoli dello stesso
tempo l'ordine non cambia e lo spostamento si fa.

Un'altra casistica in cui è opportuno usare questa opzione è l'utilizzo di **bridge** per passare da una
rete a un'altra, dando ad esempio ETH per ricevere BNB.

### Opzione 6 – TRASFERIMENTO DA VAULT / PIATTAFORMA A RENDITA {#opzione-6--trasferimento-da-vault--piattaforma-a-rendita}

Questa funzione, pensata per la DeFi, permette di specificare che il token proviene da un vault o da una
piattaforma DeFi di altra natura.

È opportuno classificare prima tutti i prelievi verso la piattaforma e poi i depositi, affinché il
programma possa calcolare anche le eventuali differenze dovute alla rendita del token.

Per le blockchain supportate, inoltre, la funzione analizza il numero di contratto e verifica se sono
presenti altri trasferimenti analoghi, chiedendo se si vogliono classificare allo stesso modo.

### Opzione 7 – PRESTITO: RICEZIONE FONDI {#opzione-7--prestito-ricezione-fondi}

Classifica il deposito come ricezione di fondi ottenuti tramite un prestito (ad esempio stablecoin
ricevute a fronte di un collaterale bloccato).

Il programma utilizza automaticamente il valore già presente sul movimento come costo di carico, senza
richiedere ulteriori conferme: il deposito viene trattato alla stregua di un acquisto di cripto e non
genera quindi plusvalenza immediata. Se il movimento non ha un valore in euro, o il valore è zero, il
programma chiede l'importo da usare come costo di carico.

Lo stesso valore è anche il corrispettivo con cui il prestito si chiude: alla restituzione
([Opzione 9 dei prelievi](#opzione-9--prestito-restituzione)) o alla liquidazione
([Opzione 6 dei prelievi](#opzione-6--prestito-liquidazione-forzata)) le cripto che escono valgono, ai fini
della plusvalenza, quanto valevano i fondi ricevuti.

I fondi ricevuti in prestito non contano come capitale investito nella *Dashboard*.

Tutti i passaggi di un prestito, con esempi completi anche per la classificazione a mano, sono nel manuale
[Prestiti in cripto](prestiti.html).

### Opzione 8 – PRESTITO: SBLOCCO COLLATERALE (chiusura del prestito) {#opzione-8--prestito-sblocco-collaterale-chiusura-del-prestito}

Permette di specificare che il token è lo sblocco del collaterale precedentemente messo a garanzia di un
prestito. Il movimento è fiscalmente neutro e non genera alcuna plusvalenza immediata, essendo un
semplice sblocco di fondi.

Analogamente all'Opzione 6, è opportuno classificare prima tutti i prelievi di messa a collaterale (vedi
[Opzione 7 dei prelievi](#opzione-7--prestito-messa-a-collaterale)) e poi i depositi di sblocco: il
programma non accetta uno sblocco se esistono prelievi della stessa moneta, precedenti e non ancora
classificati. Anche in questo caso, per le blockchain supportate, il programma analizza il numero di
contratto e verifica se sono presenti altri trasferimenti analoghi.

A differenza del vault, lo sblocco non crea nessun movimento correttivo: se si sblocca più di quanto
era stato bloccato, la giacenza del collaterale resta negativa.

### Opzione 9 – ANNULLO SPESA CARTA {#opzione-9--annullo-spesa-carta}

Serve per il rimborso di un pagamento fatto con la carta, per esempio un acquisto annullato dal
commerciante il cui importo torna sul conto della carta. Si usa sul **deposito** del rimborso.

Il pagamento resta classificato come cashout: continua a realizzare la sua plusvalenza o minusvalenza al
valore che aveva. Il rimborso entra invece come un acquisto: il token riaccreditato viene caricato a un
**costo di carico pari al valore del pagamento**, quindi senza generare plusvalenza al momento del
rimborso. Funziona anche quando il rimborso arriva in un token diverso da quello pagato.

Come si procede:

1. Selezionare il deposito del rimborso e scegliere la tessera **Annullo spesa**.
2. Nella tabella sotto compaiono i possibili pagamenti, dal più recente: sono i cashout non ancora
   abbinati, fatti prima del rimborso ed entro il numero di giorni scelto in *Finestra di ricerca (giorni)*. Scegliere il
   pagamento che il rimborso annulla. La scelta è facoltativa.
3. Confermare. Il programma propone il costo di carico e lo si può correggere prima di confermare:
   - con un pagamento scelto, il valore in euro del pagamento. Se il rimborso è dello stesso token ma di
     quantità minore, il valore si riduce in proporzione alla quantità rimborsata;
   - senza pagamento, il valore del deposito al momento del rimborso (il prezzo di mercato).

Esempio completo. Un pagamento con carta ha speso 0,8685 weEUR, valore 0,87 €. Il commerciante lo annulla
e sul conto arriva 1 USDC, che al momento del rimborso vale 0,86 €.

- Il pagamento di 0,8685 weEUR resta un cashout e realizza la sua plusvalenza calcolata sul valore di
  0,87 €, come prima.
- Classificando il deposito con la tessera **Annullo spesa** e scegliendo quel pagamento, il costo proposto è
  0,87 €. Il deposito entra nel LiFo con 1 USDC a costo di carico 0,87 € e non genera plusvalenza.
- Se poi si vende 1 USDC a 0,86 €, la vendita realizza una minusvalenza di 0,01 €.

Il pagamento e il rimborso si citano a vicenda nei movimenti collegati, ma solo come riferimento: il
legame non cambia nessun calcolo. Annullando la classificazione del rimborso il pagamento resta com'è,
cashout compreso, e perde solo il riferimento al rimborso.

### Token di debito AAVE {#token-di-debito-aave}

Quando si prende un prestito su AAVE, insieme ai fondi arriva nel wallet un **token di debito** (per
esempio `variableDebtArbUSDT`), che rappresenta il debito acceso e non ha un valore di mercato. Quando
si rimborsa il prestito, o quando viene liquidato, il token di debito viene bruciato.

Il programma sistema da solo questi movimenti quando li importa dal wallet, e il pulsante **Assegnazione
Automatica** fa lo stesso con quelli importati prima, se non sono già classificati:
- l'arrivo del token di debito diventa *MINT TOKEN DI DEBITO*, un deposito a costo di carico zero con
  valore zero
- l'uscita diventa *BURN TOKEN DI DEBITO*, un'uscita senza plusvalenza con valore zero.

Sono riconosciuti i token di debito di AAVE a tasso variabile e a tasso stabile, nelle versioni 2 e 3. I
token di altre piattaforme simili, con nomi propri, vanno classificati a mano. Con AAVE versione 3 anche i
fondi, i rimborsi e le liquidazioni si classificano da soli (vedi il paragrafo seguente). Con la versione 2 i
fondi ricevuti in prestito restano da classificare con l'[Opzione 7](#opzione-7--prestito-ricezione-fondi).

Su AAVE il collaterale non esce dal wallet: si riceve un token che lo rappresenta (per esempio
`aArbUSDT`), quindi il deposito del collaterale compare come uno scambio e non come un prelievo. Le
opzioni *messa a collaterale* e *sblocco collaterale* servono per le piattaforme in cui le cripto escono
davvero dal wallet.

### Il giro di AAVE versione 3 {#giro-aave-v3}

Quando si importa il wallet, e con **Assegnazione Automatica** per i movimenti importati prima, il
programma riconosce le operazioni di AAVE versione 3 e classifica insieme tutti i movimenti della stessa
transazione:
- **borrow**: i fondi ricevuti diventano *Prestito – ricezione fondi*, legati al token di debito coniato
- **repay**, anche con gli aToken: il pagamento diventa *Prestito – restituzione*
- **liquidazione** fatta da altri: l'aToken ceduto diventa *Prestito – liquidazione forzata*, con il debito
  estinto preso dal token di debito bruciato, senza domande
- **rimborso col collaterale** fatto da un servizio automatico: la parte dell'aToken che paga il debito
  diventa *Prestito – restituzione*, la piccola parte tornata nel wallet resta uno scambio
- **swapDebt** (cambio della moneta del debito): il debito vecchio si chiude e quello nuovo si apre come
  *RINNOVO PRESTITO*. Il prestito nuovo prende il valore di quello chiuso, e i piccoli resti dello scambio
  ricevuti nel wallet sono fondi in più del prestito nuovo
- **repay di soli interessi** (interessi maturati più alti del pagato): il pagamento è una restituzione tutta
  al valore di mercato, e il debito cresce degli interessi.

Il token di debito fa da registro. Ogni conio apre un prestito con la quantità dei fondi ricevuti e il loro
valore. Il conio comprende anche gli interessi maturati fino a quel momento sul debito già aperto, e quella
parte è interesse: alla chiusura vale il valore di mercato. Ogni rimborso chiude, dal più vecchio, la
quantità di token di debito bruciata. La quantità di riferimento è quella pagata quando si paga con la
moneta ricevuta in prestito (la parte pagata oltre il bruciato è interesse saldato in quel momento),
altrimenti quella bruciata. La parte ancora aperta del registro è uguale al saldo del token di debito.

Esempio, tutto in USDC:
1. 10 gennaio, borrow di 1.000 USDC del valore di 900 €. Si coniano 1.000 token di debito.
2. 10 febbraio, borrow di 500 USDC del valore di 460 €. Si coniano 505 token di debito: 5 sono interessi
   maturati sui 1.000 già presi. Il registro ha il prestito di gennaio (1.000, 900 €), 5 di interessi e il
   prestito di febbraio (500, 460 €).
3. 10 marzo, repay di 300 USDC del valore di 270 €. Si bruciano 290 token di debito: gli altri 10 sono
   interessi maturati dal 10 febbraio, saldati ora. I 290 bruciati chiudono 290 USDC del prestito di gennaio,
   che valgono 900 × 290 / 1.000 = 261 €. La quantità di riferimento è il pagato, 300 USDC: i 10 oltre il
   prestito valgono il valore di mercato, 270 × 10 / 300 = 9 €. Il corrispettivo dei 300 USDC è 261 + 9 = 270 €.
   Con un costo di carico dei 300 USDC di 280 € la riga ha una minusvalenza di 10 €.
4. Nel registro restano 710 USDC del prestito di gennaio, 5 di interessi e 500 del prestito di febbraio,
   1.215 in tutto: è il saldo del token di debito (1.000 + 505 − 290).

**Interessi degli aToken.** Il saldo di un aToken cresce da solo, senza movimenti. A ogni operazione
sull'aToken il programma crea, subito prima, una reward *INTERESSI ATOKEN AAVE* con gli interessi maturati
dall'operazione precedente, al prezzo dell'aToken, e corregge della stessa quantità il movimento
dell'aToken. Il saldo non cambia. Gli interessi si leggono dagli eventi della blockchain quando si importa il
wallet (nodi pubblici, senza chiavi). Per i movimenti importati prima si ricavano solo da supply e withdraw,
dove si vedono come differenza di quantità.

Esempio: supply di 2.000 USDC, arrivano 2.000,10 aArbUSDCn. I 0,10 in più sono interessi maturati
sugli aArbUSDCn già depositati: il programma crea la reward di 0,10 aArbUSDCn e lo scambio diventa
2.000 USDC contro 2.000 aArbUSDCn. Con un valore dello scambio di 1.800 € la reward vale
1.800 × 0,10 / 2.000 = 0,09 €. La reward segue la scelta *Interessi* di *Opzioni – Rewards*:
spuntata, come è di default, è un provento, senza spunta entra a costo di carico zero.

Non si toccano le transazioni di AAVE versione 2 (lì gli interessi non compaiono nei movimenti), quelle con
la data in un anno che ha una dichiarazione presentata, quelle con un movimento già classificato a mano e
quelle che non hanno una delle forme descritte. Su X Layer gli interessi degli aToken della carta OKX li
scrive già l'importazione del wallet, quindi lì il programma non aggiunge altre reward.

Un prestito classificato a mano resta com'è, ma le chiusure classificate da sole lo trovano quando nella
transazione del borrow c'è il conio del token di debito: repay, repay con aToken, liquidazioni e swapDebt lo
chiudono al suo valore (vedi [Prestiti in cripto](prestiti.html#esempio-h-misto)).

Annullando la classificazione di uno qualunque dei movimenti della transazione, tutti tornano com'erano
all'importazione. Un'*Assegnazione Automatica* successiva li riclassifica. Un movimento creato dalla
classificazione (una reward, la parte di un movimento diviso, un rinnovo) non si riclassifica a mano: il
programma chiede di annullare prima la classificazione della transazione.

Altri esempi del giro, uno per ogni forma riconosciuta, e cosa fare quando la classificazione automatica non parte sono
nel manuale [Prestiti in cripto](prestiti.html#aave-v3).

### Posizioni di liquidità di Uniswap versione 3 {#posizioni-uniswap-v3}

Su Uniswap versione 3, e sui protocolli che ne usano lo stesso meccanismo (PancakeSwap, SushiSwap e Aerodrome
nelle loro versioni a liquidità concentrata), chi fornisce liquidità riceve un **NFT** che rappresenta la
posizione. L'apertura arriva già come scambio dei due token contro l'NFT. Le operazioni successive invece
non muovono l'NFT, che resta nel wallet anche a posizione vuota: aggiunte, ritiri e raccolta delle
commissioni arrivano come prelievi e depositi da classificare.

Il programma le classifica da solo leggendo dalla blockchain gli eventi di ogni transazione (nodi pubblici,
senza chiavi), quando si importa il wallet e con **Assegnazione Automatica** per i movimenti importati prima:
- **raccolta delle commissioni**: i depositi diventano *REWARD POOL DI LIQUIDITA'*. Seguono la scelta
  *Altri premi* di *Opzioni – Rewards*
- **ritiro**: i token ricevuti diventano uno scambio dell'NFT contro i token, *RITIRO DA POSIZIONE DI
  LIQUIDITA'*. Le commissioni raccolte nella stessa transazione si separano e diventano una reward
- **aggiunta** a una posizione aperta: i token versati diventano uno scambio contro l'NFT, *VERSAMENTO IN
  POSIZIONE DI LIQUIDITA'*.

Nei libri del programma l'NFT vale 1 finché la posizione è aperta, come sulla blockchain. Le aggiunte e i
ritiri parziali non cambiano la quantità dell'NFT. Il costo invece si muove con il LIFO, come per ogni altra moneta,
contando le **quote della posizione**:
- l'**apertura** vale 1 quota. Se i token versati sono due, ogni riga riceve la sua parte in proporzione al valore
- un'**aggiunta** ha l'NFT a quantità zero e porta quote in proporzione al valore versato rispetto al valore della
  posizione subito prima: versando 200 € in una posizione che vale 600 € entrano 1 × 200 / 600 = 0,3333 quote, con il
  loro costo
- un **ritiro parziale** ha l'NFT a quantità zero e fa uscire la stessa parte delle quote che ha la liquidità
  ritirata: ritirando metà della liquidità esce metà delle quote. Se i token ricevuti sono due, le quote si dividono
  fra le righe in proporzione al loro valore, e ogni riga scarica le sue in LIFO: prima i lotti più recenti
- il **ritiro di tutto**, o la chiusura, fa uscire l'NFT con tutte le quote e tutto il costo che resta. Se più avanti
  si rimette liquidità nello stesso NFT (si può solo sulla stessa pool e con lo stesso intervallo di prezzo),
  quell'aggiunta riapre la posizione e l'NFT rientra con quantità 1. Un NFT bruciato dopo un ritiro di tutto
  esce con quantità zero, senza effetto.

Il valore della posizione prima di un'aggiunta viene, in quest'ordine:
- dalla liquidità letta dalla blockchain, quando il programma classifica l'aggiunta da solo: è esatto
- dalla **valutazione automatica** della posizione un istante prima dell'aggiunta, la stessa del paragrafo
  [Il valore della posizione a una data](#valore-posizione)
- se la valutazione non riesce, dal costo che la posizione ha nei libri
- se manca anche quello, dal valore versato nella posizione fino a quel momento (aperture e aggiunte al valore del
  giorno, meno la parte ritirata).

Quando nella stessa transazione entrano o escono più token, gli E-Money token (o, se non ce ne sono, le
stablecoin) entrano per ultimi nella posizione ed escono per primi: la loro riga carica il lotto più recente della pila
dell'NFT e lo scarica per prima. Il programma mette le righe in quest'ordine quando importa il wallet o classifica la
transazione, quindi nella tabella la riga degli USDC di una chiusura compare prima di quella dell'ETH. Vale dalla
versione 1.0.67: le righe già in archivio restano nell'ordine che avevano. Esempi nel manuale
[Calcolo delle plusvalenze](calcolo-plusvalenze-opzioni.html#nft-posizioni-liquidita).

Nella tabella dei movimenti, al posto dello zero, la cella della quantità dell'NFT dice di quanto l'aggiunta fa
crescere la posizione, in percentuale delle quote che c'erano prima: aggiungendo metà della liquidità con due token di
uguale valore ogni riga dice *quota +25%*, perché insieme fanno crescere la posizione del 50%. La percentuale non è la
parte del costo che si aggiunge, che dipende dai prezzi del momento. Sul ritiro parziale dice la parte della posizione che esce con quella riga:
ritirando il 50% della liquidità in ETH per 300 € e in USDC per 100 €, la riga dell'ETH dice *quota 37,5%* e
quella degli USDC *quota 12,5%*, perché le quote che escono si dividono fra le righe in proporzione al valore.
Passando con il mouse sulla cella una nota spiega l'effetto, con le quote della riga e da dove viene il valore della
posizione prima di un'aggiunta. Lo stesso si vede nel dettaglio di *Giacenze a data*. Il dettaglio LIFO del movimento
mostra le quote e il costo che escono da ogni lotto, e *Mostra il giro del movimento* elenca tutte le righe della
posizione, dall'apertura alla chiusura, ciascuna con una frase.

Esempio: apertura con 0,1 ETH e 250 USDC, costo 500 €. Nella pila LIFO dell'NFT c'è 1 quota, 500 €.
Un mese dopo si aggiunge metà della liquidità con 0,05 ETH e 125 USDC, costo 250 €: l'NFT resta 1 e nella
pila entra un secondo lotto, 0,5 quote, 250 €. In tutto la posizione ha 1,5 quote e costa 750 €. Poi si ritira metà
della liquidità: escono 0,75 quote. Con il LIFO escono prima le 0,5 quote dell'aggiunta (250 €), poi 0,25 quote
dell'apertura (125 €), in tutto 375 €. Restano 0,75 quote, 375 €. Il ritiro finale fa uscire l'NFT con i 375 €
rimasti. In totale esce il costo di 750 €, quanto si era versato.

Non si toccano le transazioni con la data in un anno che ha una dichiarazione presentata, quelle con un
movimento già classificato, quelle che toccano più posizioni insieme e quelle per cui la blockchain non
risponde: restano da classificare a mano. L'annullamento funziona come per AAVE: annullando uno dei movimenti
della transazione tutti tornano com'erano all'importazione. Su uno scambio nato da questa classificazione
*Classifica Movimento* offre solo l'annullamento.

**A mano.** Per i protocolli che il programma non legge da solo (Orca con ritiri parziali, Meteora, Raydium) o
quando la blockchain non risponde, ci sono due voci:
- per un deposito, *RITIRO DA POSIZIONE DI LIQUIDITA'*: si sceglie la posizione fra quelle aperte del wallet
  (prima quelle sulla stessa pool) e la quota ritirata, 100% se si ritira tutto. Le commissioni raccolte nella
  stessa transazione restano nel capitale
- per un prelievo, *VERSAMENTO IN POSIZIONE DI LIQUIDITA'*: si sceglie la posizione e si indica il valore della
  posizione subito prima del versamento. Il programma lo propone con la valutazione automatica, o con il costo nei
  libri se la valutazione non riesce, e si può cambiare. L'NFT resta 1 e il valore dei token versati si somma al
  suo costo.

Si classificano insieme tutti i depositi, o tutti i prelievi, della stessa transazione.

Esempio: posizione aperta con 62 €, la pila dell'NFT ha 1 quota, 62 €. Si aggiungono 30 € quando la posizione vale
62 €: entrano 30 / 62 = 0,4839 quote, 30 €. La posizione ha 1,4839 quote e costa 92 €. Poi si ritira il 50%: escono
0,7419 quote, tutte le 0,4839 dell'aggiunta (30 €) e 0,2581 dell'apertura (16 €), in tutto 46 €. Restano 0,7419 quote,
46 €. Alla chiusura escono l'NFT e i 46 € rimasti. In totale 92 €, quanto si era versato.

Di default ogni scambio fra l'NFT di una posizione e una cripto-attività è rilevante, perché l'NFT è un tipo diverso. Con l'opzione *NFT delle posizioni di liquidità come cripto* in **Opzioni – Opzioni di calcolo** l'NFT conta come una crypto "generica" negli scambi: versare o ritirare cripto non è rilevante e il costo passa, versare o ritirare E-Money token resta rilevante. Spiegazione ed esempio nel manuale [Calcolo delle plusvalenze](calcolo-plusvalenze-opzioni.html#nft-posizioni-liquidita).

### Il valore della posizione a una data {#valore-posizione}

Quando per l'NFT di una posizione non c'è un prezzo messo a mano, il programma ne calcola il valore. Lo usa in
*Giacenze a data*, nel quadro W/RW e nel quadro RT (valori di fine anno e controllo della soglia per gli anni fino al
2022). Il prezzo messo a mano vince sempre, anche se è zero.

Dalle transazioni della posizione il programma legge la liquidità e l'intervallo di prezzo. Con il prezzo dei due token
alla data calcola quanti token c'erano nella posizione, e il valore è quella quantità per i prezzi dei token. La nota
del prezzo dice da cosa viene, ad esempio *posizione: 0,5 ETH + 1.250 USDC, commissioni non raccolte comprese*.

- **Orca** (Solana): le commissioni maturate e non ancora raccolte non sono comprese, perché Solana non permette di
  leggere com'era la posizione a una data passata. Serve la ApiKey Helius, come per importare i wallet Solana.
- **Uniswap versione 3 e simili**: il programma legge la posizione com'era alla data dai nodi con lo storico (gli
  stessi della colonna *Qta Blockchain*), commissioni non raccolte comprese. Se i nodi non rispondono, il valore è
  calcolato senza le commissioni e la nota lo dice.

Se manca un dato (la transazione di apertura, il prezzo di uno dei due token, la rete) il valore non c'è e la riga
resta *Token senza prezzo*, come prima. I dati letti dalla blockchain restano salvati, quindi la volta dopo non
servono di nuovo.

Esempio: al 31 dicembre la posizione contiene 0,5 ETH e 1.250 USDC. Con ETH a 3.000 € e USDC a 0,95 € il valore è
0,5 × 3.000 + 1.250 × 0,95 = 1.500 + 1.187,50 = 2.687,50 €.

## Classificazione dei movimenti di PRELIEVO {#classificazione-dei-movimenti-di-prelievo}

Aprendo la finestra su un movimento di prelievo le tessere sono queste:

![Opzioni per un movimento di prelievo](immagini/classificazioni-movimenti/09.png)

### Opzione 1 – CASHOUT o similare {#opzione-1--cashout-o-similare}

Scegliendo la prima opzione il programma propone la maschera seguente, in cui viene chiesto nello
specifico il tipo di movimento da assegnare.

![Tipi di movimento in uscita](immagini/classificazioni-movimenti/10.png)

Attualmente, a livello di calcoli, non vi è differenza tra commissioni e cashout: in entrambi i casi
viene calcolata la plusvalenza. Le commissioni vengono infatti equiparate dal programma a un acquisto di
servizi, e per questo considerate fiscalmente rilevanti.

In **Opzioni – Opzioni di calcolo** si può scegliere che le commissioni non generino plusvalenza, e se dedurle dalla
plusvalenza dell'operazione per cui sono pagate, vedi
[Deduzione delle commissioni](calcolo-plusvalenze-opzioni.html#deduzione-commissioni).

### Opzione 2 – DONAZIONE, FURTO, BURN di cripto-attività {#opzione-2--donazione-furto-burn-di-cripto-attività}

Questa opzione permette di togliere dallo stack LIFO una determinata cripto senza che venga generata
plusvalenza. Attualmente è possibile farlo in caso di furto, donazione o burn della cripto-attività.

![Donazione, furto o burn](immagini/classificazioni-movimenti/11.png)

È sufficiente scegliere il tipo di movimento per classificare la transazione.

Per le donazioni si rimanda a
[questo articolo di CryptoBooks](https://cryptobooks.tax/it/blog/donazione-criptovalute).

### Opzione 3 – TRASFERIMENTO TRA WALLET DI PROPRIETÀ {#opzione-3--trasferimento-tra-wallet-di-proprietà-2}

Fare riferimento all'[Opzione 3 dei depositi](#opzione-3--trasferimento-tra-wallet-di-proprietà).

### Opzione 4 – SCAMBIO CRYPTO DIFFERITO {#opzione-4--scambio-crypto-differito}

Fare riferimento all'[Opzione 5 dei depositi](#opzione-5--scambio-crypto-differito).

### Opzione 5 – TRASFERIMENTO A VAULT / PIATTAFORMA A RENDITA {#opzione-5--trasferimento-a-vault--piattaforma-a-rendita}

Permette di specificare che il token è stato trasferito a un vault o a una piattaforma DeFi di altra
natura. Fare riferimento all'
[Opzione 6 dei depositi](#opzione-6--trasferimento-da-vault--piattaforma-a-rendita).

### Opzione 6 – PRESTITO: LIQUIDAZIONE FORZATA {#opzione-6--prestito-liquidazione-forzata}

Classifica il movimento come liquidazione forzata del collaterale messo a garanzia di un prestito (ad
esempio in seguito al mancato rispetto delle condizioni di garanzia). Le cripto liquidate escono dal LiFo e
si calcola la plusvalenza o la minusvalenza. Nella *Dashboard* non conta come cashout, perché nessun euro
esce.

Dopo la classificazione si apre la [finestra di chiusura](prestiti.html#finestra-chiusura): moneta del prestito e
**debito estinto** dalla liquidazione (per esempio 500 USDC), interessi maturati e prestiti da chiudere. Per AAVE
propone la quantità del token di debito bruciato nella stessa transazione, altrimenti il residuo dell'unica moneta
presa in prestito.
- Con il debito indicato il corrispettivo della liquidazione si calcola come per la
  [restituzione](#opzione-9--prestito-restituzione): prima gli interessi al valore di mercato, poi il capitale al valore
  dei fondi ricevuti con il prestito.
- Con *Senza debito* il corrispettivo è il valore di mercato delle cripto liquidate. Le liquidazioni classificate
  con le versioni precedenti restano così finché non si indica il debito, anche dalla sezione *Prestiti*.

Esempio completo. Si comprano 3.000 USDC per 3.000 € e si mettono a collaterale. Si ricevono in prestito 1 ETH
che vale 2.000 €. L'ETH sale e la piattaforma liquida i 3.000 USDC per estinguere il debito di 1 ETH. Più
tardi si vende l'ETH ricevuto in prestito a 3.000 €.
- Liquidazione con debito 1 ETH: corrispettivo 2.000 € (il valore del prestito), costo dei 3.000 USDC 3.000 €,
  minusvalenza 1.000 €.
- Vendita dell'ETH: corrispettivo 3.000 €, costo 2.000 € (il valore all'arrivo del prestito), plusvalenza
  1.000 €.
- In tutto zero: si sono ricevuti 2.000 € di ETH, pagati con 3.000 € di USDC, e l'ETH tenuto ha guadagnato
  1.000 €. Con il corrispettivo al valore di mercato la liquidazione darebbe zero e il totale sarebbe una
  plusvalenza di 1.000 €.

Se la moneta liquidata era stata messa a collaterale con l'[Opzione 7](#opzione-7--prestito-messa-a-collaterale),
la messa a collaterale l'ha spostata sul wallet *Collaterale Bloccato*, mentre la liquidazione esce dal wallet del
movimento. Il programma la riprende allora dal collaterale: nello stesso istante, prima della liquidazione, crea
due movimenti di *SBLOCCO PER LIQUIDAZIONE* che riportano la quantità liquidata dal collaterale al wallet, al
massimo quanto era bloccato. Così il wallet non va in giacenza negativa e sul collaterale non resta un saldo che
non esiste più. I due movimenti non cambiano il calcolo: la plusvalenza della liquidazione resta la stessa.
Annullando la classificazione della liquidazione spariscono anche loro.

### Opzione 7 – PRESTITO: MESSA A COLLATERALE {#opzione-7--prestito-messa-a-collaterale}

Permette di specificare che il token è stato messo a collaterale per l'apertura di un prestito.
L'operazione è fiscalmente neutra e non viene calcolata alcuna plusvalenza: si tratta di un semplice
blocco dei fondi.

### Opzione 8 – SPESA CON CARTA {#opzione-8--spesa-con-carta}

Serve per un pagamento fatto con la carta e saldato con una cripto, per esempio la carta di ether.fi o
quella di OKX. Dal punto di vista del calcolo è un cashout: cedere la cripto per pagare realizza una
plusvalenza o una minusvalenza, come nell'**Opzione 1**. Cambia il nome del movimento, che si riconosce
subito, e la possibilità di scegliere il valore in euro della spesa.

I pagamenti con carta importati da ether.fi e da OKX X Layer arrivano già con questo nome. Quelli
importati prima restano «CASHOUT O SIMILARE» finché non li si riclassifica a mano con questa voce.

Come si procede:

1. Selezionare il prelievo e scegliere la tessera **Spesa con carta**.
2. Il programma chiede il valore in euro della spesa e propone quello calcolato per la transazione. Lo si
   può correggere, con la virgola o con il punto, per esempio con l'importo addebitato dalla carta.
3. Confermando, il valore scelto prende il posto di quello calcolato e la plusvalenza si calcola su quello.

Esempio completo. Un pagamento con carta ha speso 0,8685 weEUR e il programma lo ha valutato 0,87 €.
L'addebito sull'estratto della carta è di 0,85 €.

- Si classifica il prelievo con la tessera **Spesa con carta** e nella finestra si scrive 0,85. Il programma
  proponeva 0,87.
- Il costo di carico dei 0,8685 weEUR, preso dal LiFo, è 0,8685 €. La plusvalenza è 0,85 − 0,8685, cioè
  una minusvalenza di 0,0185 €.
- Annullando la classificazione il movimento torna al suo valore calcolato, 0,87 €.

Se la spesa viene poi rimborsata, il rimborso si classifica con l'[Opzione 9 dei depositi](#opzione-9--annullo-spesa-carta).

### Opzione 9 – PRESTITO: RESTITUZIONE {#opzione-9--prestito-restituzione}

Serve per le cripto che si rimandano alla piattaforma per restituire un prestito, interessi compresi. Si può
usare anche su più prelievi selezionati insieme.

Le cripto restituite escono dal LiFo e si calcola la plusvalenza o la minusvalenza, ma il **corrispettivo**
non è il loro valore alla restituzione: è il valore dei fondi ricevuti con il prestito (vedi
[Opzione 7 dei depositi](#opzione-7--prestito-ricezione-fondi)), in proporzione alla quantità che si restituisce.
Il prestito si tratta come un acquisto pagato più tardi: si ricevono fondi per un certo valore e li si paga
con le cripto che si restituiscono.

Dopo la classificazione si apre la [finestra di chiusura](prestiti.html#finestra-chiusura), che propone gli
interessi maturati e i prestiti da chiudere. Come il programma abbina la restituzione ai prestiti:
- il pagamento va prima agli interessi maturati e non pagati, che hanno come corrispettivo il valore di mercato
- poi al capitale dei prestiti aperti della stessa moneta e dello stesso gruppo wallet, cominciando dal più vecchio,
  oppure ai prestiti scelti nella finestra
- la quantità oltre il capitale aperto vale anch'essa il valore di mercato
- se si restituisce un'altra moneta (per esempio USDC preso e BTC restituito), nella finestra si indicano la moneta
  del prestito e il debito estinto (per esempio 5250 USDC): la restituzione chiude quel debito, al valore dei fondi
  ricevuti per il capitale. Esempio completo in [Prestiti in cripto](prestiti.html#restituzione)
- una restituzione che non chiude prestiti e non paga interessi ha come corrispettivo il valore di mercato e compare fra
  gli *Errori da correggere*, alla voce *Restituzioni e liquidazioni senza prestito*, che porta alla sezione *Prestiti*

Esempio completo. Si ricevono in prestito 500 USDC che valgono 460 €. Dopo qualche mese se ne restituiscono 505
(5 di interessi, che si scrivono nella finestra o restano come parte oltre il capitale, con lo stesso
risultato), che valgono 470 €.
- Lotti scaricati dal LiFo: i 500 USDC del prestito (costo 460 €) e 5 USDC da un lotto precedente comprati
  per 4,50 €. Costo 464,50 €.
- Corrispettivo dei 500 USDC che chiudono il prestito: il valore del prestito, 460 €.
- Corrispettivo dei 5 USDC di interessi: il valore di mercato, 470 × 5 / 505 = 4,65 €.
- Corrispettivo totale 464,65 €, plusvalenza 464,65 − 464,50 = 0,15 €.

Esempio con una vendita. Si possiede 1 BTC con costo di carico zero. Si ricevono in prestito 1 BTC che vale
50.000 €, lo si vende a 50.000 € e più tardi si restituisce il prestito con il BTC posseduto, quando un BTC vale
60.000 €.
- Vendita: il LiFo scarica il BTC del prestito, costo 50.000 €, corrispettivo 50.000 €, plusvalenza zero.
- Restituzione: il LiFo scarica il BTC a costo zero, il corrispettivo è il valore del prestito, 50.000 €,
  plusvalenza 50.000 €.
- In tutto 50.000 €, quanto se si fosse venduto direttamente il BTC posseduto. Se invece si tengono le cripto
  ricevute e si restituiscono quelle, la plusvalenza è zero qualunque sia il prezzo alla restituzione.

Nella tabella dei movimenti la riga della restituzione mostra il valore di mercato e una plusvalenza calcolata
sul valore del prestito. La plusvalenza ha un asterisco, il suo tooltip spiega il calcolo e la colonna
*Corrispettivo fiscale* (da aggiungere con il pulsante *Colonne*) mostra il corrispettivo usato. La stessa
spiegazione compare nel dettaglio del movimento e nel *Giro di un movimento*.

Nella *Dashboard* la restituzione non conta come cashout, perché nessun euro esce. Il token di debito
che la piattaforma brucia alla restituzione si classifica da solo (vedi [Token di debito AAVE](#token-di-debito-aave)).

## Lo staking nativo di Solana {#staking-solana}

Chi delega SOL a un validatore li mette in un *conto di staking* che controlla lui. Il SOL lascia il wallet, e le ricompense
maturano dentro il conto senza nessuna transazione.

- **Importazioni da adesso in poi**: alla delega due giroconti portano il SOL dal wallet al sottowallet *Staking SOL*, e al
  prelievo lo riportano indietro. Il saldo del wallet resta uguale a quello della blockchain e il SOL in staking si vede con un
  nome che dice cos'è. Prima la delega era un prelievo da classificare e il prelievo un deposito nuovo, senza costo di carico.
- Un giroconto fra sottowallet dello stesso wallet non ha effetti fiscali: nessuna plusvalenza e il costo di carico resta quello
  di prima.
- **La ricompensa si registra al prelievo**: quello che torna in più del capitale versato diventa un movimento *STAKING REWARD*
  in SOL, valutato al prezzo di quel momento. Mentre il SOL è in staking non si scrive niente.
- **Prima il capitale**: un prelievo restituisce capitale finché ce n'è. Un prelievo parziale da un conto ancora attivo conta
  quindi come capitale, e la ricompensa compare quando il capitale è finito, di solito alla chiusura del conto. Il totale delle
  ricompense è lo stesso.
- **Un conto di staking alla volta**: il capitale si tiene per conto, quindi chiuderne uno non consuma quello di un altro.
  L'indirizzo del conto è nel campo dati dei movimenti.
- **Cosa resta com'è**: un conto delegato con una versione precedente (il prelievo è un deposito di SOL come prima), la divisione,
  l'unione e il cambio di autorità di un conto, e lo staking liquido (Jito, Marinade e simili), dove si riceve un token.
  Una transazione che non si riconosce per intero non si tocca.
- Il resoconto dell'importazione di una transazione dice quanti movimenti riguardano lo staking.

## I token a saldo variabile (stETH e simili) {#token-saldo-variabile}

Alcuni token cambiano quantità da soli, senza nessun trasferimento: lo stETH cresce a ogni rebase, l'AMPL cresce e cala. L'archivio resta
indietro rispetto alla blockchain finché il token non si muove.

- **L'interesse si registra al primo movimento successivo del token**, come per gli aToken di AAVE: per ogni movimento il programma legge sulla
  blockchain il saldo del wallet a fine del blocco prima, e la differenza con quello dell'archivio diventa un movimento *STAKING REWARD*
  che entra subito prima del movimento, valutato al prezzo di quel momento.
- **Se il saldo sulla blockchain è più basso** (taglio di un validatore, ribasamento negativo, ma anche un'uscita non importata) si scrive
  un prelievo **da classificare**, con una nota che dice da dove viene. Il programma non può sapere se è una cessione o una perdita.
- Tra due movimenti il programma resta più basso della blockchain, e il maturato non ancora registrato al 31/12 non entra nel W/RW.
- Una differenza sotto 0,000001 è un arrotondamento (lo stETH perde 1-2 wei a ogni trasferimento) e non si scrive. Una differenza che non può
  essere un interesse (oltre il 25% annuo del saldo, o con saldo zero nell'archivio) non si scrive: sarebbe un movimento mancante. Un saldo
  che non si riesce a leggere non scrive niente e viene detto nel log.
- **Solo per le importazioni da adesso in poi**, sulle reti con i nodi che conservano lo storico, e mai negli anni con una dichiarazione
  presentata. I token sono in `config/varie/TokenRebasing.json` (oggi stETH e AMPL su Ethereum), che si può completare.
- Non sono qui i token che non cambiano quantità (wstETH, rETH) né gli aToken di AAVE.
- Il resoconto dell'importazione di una transazione dice quanti movimenti sono interessi o cali di questi token.

## La sezione Pool di liquidità {#sezione-pool-liquidita}

La scheda *Analisi – Pool di liquidità* raccoglie le posizioni nelle pool ricavate dai movimenti, aperte e chiuse,
con quanto è entrato, quanto è uscito e com'è andata. È solo informativa: non cambia nessun calcolo (plusvalenze, quadri,
dichiarazioni). I pulsanti che portano a classificare un movimento o a scriverne il prezzo aprono le finestre di sempre, e quelle il
movimento lo cambiano.

![Le posizioni aperte](immagini/classificazioni-movimenti/pool-01.png)

Le famiglie sono tre:

- **Posizioni NFT**: Orca su Solana, Uniswap versione 3 e simili (Pancake, SushiSwap, Slipstream). Una posizione è un NFT,
  con versamenti, ritiri e commissioni classificati come descritto in
  [Posizioni di liquidità di Uniswap versione 3](#posizioni-uniswap-v3).
- **Token LP e vault**: token fungibili di una pool o di un vault (VVS, Meerkat, Pancake, Uniswap versione 2, Beefy `moo…`,
  GM di GMX, Aerodrome `vAMM-…`). Il programma li riconosce dal nome esteso o dal simbolo con le regole di
  `config/varie/TokenPool.json`, aggiornato come gli altri file di configurazione. Gli aToken di AAVE sono esclusi: sono un
  deposito, non una pool.
- **Pool interne**: le pool degli exchange senza token di ricevuta, come il Liquid Swap di Binance (vedi
  [Particolarità degli exchange](particolarita-exchange.html)).

### Come si forma una posizione {#pool-posizione}

Una posizione va dal primo versamento a quando il token della pool torna a zero. La si segue per token, non per wallet:
se il token passa da un wallet proprio a un altro (trasferimento interno, *Trasferimento a Vault/Piattaforma a Rendita* e
ritorno, gambe di uno scambio differito) la posizione resta la stessa e il wallet si aggiunge all'elenco. Contano solo gli
scambi, che sono il versamento e il ritiro veri, e i depositi o prelievi del token che non sono trasferimenti fra wallet
propri.

Per i token LP la posizione si considera chiusa quando ne resta meno di un milionesimo della quantità più alta raggiunta (i
resti degli arrotondamenti). Rientrare dopo la chiusura apre una posizione nuova. Per le pool interne la posizione si chiude
con il ritiro che porta via tutta la liquidità, con la stessa regola dello scambio della pool.

### Com'è fatta la scheda {#pool-schede}

I quattro riquadri in alto scelgono che cosa si vede sotto.

- **Posizioni aperte** e **Posizioni chiuse**: l'elenco, dalla più recente. Le chiuse si filtrano per anno di chiusura. Tutte e due per wallet, per
  tipo e con la ricerca, che guarda pool, token, wallet e rete. Con il tasto destro sull'intestazione di una colonna si sceglie fra i suoi
  valori, e sotto il titolo c'è la somma delle righe che si vedono.
- **Da controllare**: i movimenti che impediscono di dire com'è andata una posizione. Vedi [sotto](#pool-controllare).
- **Token riconosciuti**: i token LP e le quote di vault. Vedi [sotto](#pool-token).

Sotto l'elenco c'è **la storia** della posizione scelta, un'operazione per riga: i movimenti di una stessa transazione sono una riga sola. *Tutte in
elenco* mostra le operazioni di tutte le posizioni che si vedono. Con un doppio clic si apre il movimento, con il tasto destro il suo menu.

A destra c'è la posizione scelta. *Vedi i movimenti* li apre in *Transazioni*, *Apri nel browser* apre la pagina del token sull'explorer della rete.

![Una posizione chiusa, in una pool in cui si è entrati tre volte](immagini/classificazioni-movimenti/pool-02.png)

### Com'è andata {#pool-colonne}

Il conto si legge dall'alto in basso, e l'ultima riga è la somma delle altre.

- **Hai versato**: il valore delle monete quando sono entrate, come le ha prezzate il programma nei movimenti.
- **Hai ritirato**: il valore delle monete quando sono uscite.
- **Commissioni incassate**: le commissioni raccolte dalle posizioni NFT (*REWARD POOL DI LIQUIDITA'*), al valore di quando sono arrivate.
  Si attribuiscono alla posizione della stessa transazione, o all'unica posizione aperta sulla stessa pool dello stesso
  wallet. Se le posizioni possibili sono più di una il movimento finisce fra le cose da controllare, mai attribuito a caso. Nei token LP le
  commissioni non arrivano a parte: sono già dentro il valore del token quando si ritira. Per Orca su Solana
  vedi [Le commissioni di Orca](#pool-commissioni-orca).
- **Vale oggi**: per una posizione aperta, il valore di oggi del token della posizione (per gli NFT lo stesso calcolo di
  [Il valore della posizione a una data](#valore-posizione), per gli LP il prezzo del token). Per una pool interna è una
  stima: le monete versate e non ancora ritirate, senza gli scambi che la pool ha fatto nel frattempo.
- **Costi di rete**: le commissioni pagate alla rete nelle transazioni della posizione.
- **Risultato**: la somma. Accanto ci sono la percentuale del versato e per quanto la posizione è stata aperta.

Se un movimento della posizione non ha un prezzo il risultato è *n.d.* e non entra nei totali: contandolo zero, un versamento senza prezzo
sembrerebbe un guadagno.

**Le altre volte in questa pool** compare quando ci si è entrati più volte: ogni volta con il suo risultato, e il totale.

**Per il fisco** mostra le plusvalenze che il calcolo ha scritto sui movimenti della posizione, per anno se sono più di uno. È un dato a parte e
non si somma al risultato: parte dal costo di carico delle monete e dipende dalle opzioni (ad esempio *NFT delle posizioni di
liquidità come cripto*). Uno scambio fra due token di pool (un LP versato in un vault) conta nella posizione da cui si esce.

I valori che chiedono un prezzo si calcolano in sottofondo dopo che l'elenco è comparso.

Le posizioni **aperte** si valutano ai prezzi di adesso, scaricati in sottofondo da Binance e DefiLlama e tenuti in memoria per
dieci minuti, senza mai salvarli fra i prezzi del programma. Un prezzo personalizzato vale più di quello di adesso. Se anche una
sola moneta di una posizione non ha un prezzo di adesso, tutta la posizione usa l'ultimo prezzo salvato e la scheda lo dice,
così in una posizione non si mescolano due insiemi di prezzi. Senza connessione si usa sempre l'ultimo prezzo salvato. Le
posizioni chiuse si valutano alla chiusura.

### Se avessi tenuto ferme le monete {#pool-confronto}

La scheda mette a confronto la pool con le stesse monete lasciate nel wallet, tutto ai prezzi dello stesso giorno: la chiusura, o oggi se la
posizione è aperta. Una frase dice quanto la pool ha reso in più o in meno. È la colonna *Contro il tenere* dell'elenco.

- **Con la pool**: le monete ritirate, il valore di oggi se la posizione è aperta e le commissioni raccolte, meno i costi di rete.
- **Tenendo ferme le monete versate**: quanto varrebbero le monete versate.

I costi di rete si tolgono perché chi tiene ferme le monete non li paga. Fino alla versione 1.0.67 il confronto non li toglieva, e poteva dire il
contrario del risultato.

Non è la perdita impermanente in senso stretto: dentro ci sono i rendimenti dei vault e le commissioni, e conta anche l'uscita con monete
diverse da quelle versate.

Se il token della pool è entrato o uscito da solo, senza le monete, il confronto non si può fare: di quella parte non si sa quali monete si
sarebbero tenute. Alla chiusura i prezzi delle monete ricevute sono già nei movimenti del ritiro, quindi di solito non serve cercarne altri.

Esempio. Si versano 1 ETH e 2.000 USDC, che valgono 2.000 € e 2.000 €, in tutto 4.000 €. Si ritirano 0,8 ETH (2.000 €, cioè
ETH a 2.500 €) e 2.200 USDC (2.200 €), in tutto 4.200 €. Le commissioni raccolte sono 0,06 ETH, 150 €, e i costi di rete 5 €.

- *Risultato* = 4.200 + 150 − 4.000 − 5 = 345 €.
- *Con la pool* = 4.200 + 0,06 × 2.500 − 5 = 4.345 €.
- *Tenendo ferme le monete versate* = 1 × 2.500 + 2.000 = 4.500 €, cioè un guadagno di 500 €.
- La pool ha reso 4.500 − 4.345 = 155 € in meno. È anche la differenza fra i due guadagni, 500 − 345.

I due modi di contare danno lo stesso numero quando si ritira tutto in una volta. Con ritiri e raccolte in giorni diversi possono scostarsi un po',
perché il risultato usa il prezzo di ogni giorno e il confronto quello della chiusura.

### Che cosa c'è da controllare {#pool-controllare}

Ogni riga dice che cosa non torna, che effetto ha e ha il pulsante per sistemarla o per guardare il movimento.

![Le cose da controllare](immagini/classificazioni-movimenti/pool-03.png)

- **Prelievo o deposito da classificare**: il token della pool esce senza che sia indicato dove va, oppure l'importazione non ha riconosciuto un
  ritiro, una raccolta o un versamento di una posizione NFT aperta. *Classifica il movimento* apre la sua classificazione (vedi
  [Posizioni di liquidità di Uniswap versione 3](#posizioni-uniswap-v3)).
- **Riga senza prezzo**: il risultato della posizione non si può dire. *Scrivi il prezzo che manca* apre la scelta del prezzo. Il prezzo resta nel
  movimento, quindi può cambiare anche le plusvalenze.
- **Token entrato da solo**: non c'è il movimento con le monete versate. Conta come versato quanto valeva quel giorno.
- **Ritirato più di quanto versato**, **Ritiro senza versamenti**: manca una parte della storia, un'importazione o un movimento.
- **Commissioni senza posizione**, **Operazione non riconosciuta**: restano fuori dal risultato delle pool. Le plusvalenze non cambiano.

### I token riconosciuti {#pool-token}

L'elenco dice per ogni token se la scheda lo tratta come token di una pool, e chi lo dice: una regola sul nome, o tu.

![Segnare un token di una pool](immagini/classificazioni-movimenti/pool-04.png)

Con il token scelto, a destra si vede **prima di scegliere** quale posizione comparirebbe o sparirebbe. Poi si indica *È di una pool* o *Non lo è*. *Decide
il programma* torna alle regole. **Segna un altro token** mostra gli altri token dei movimenti, fra cui trovarne uno che le regole non riconoscono.

La scelta vale per indirizzo del token, o per simbolo se non ne ha, e vince sempre sulle regole. Vale solo per questa scheda: le plusvalenze non cambiano.
Le posizioni NFT e le pool interne non passano da qui, il programma le riconosce da solo.

### Le commissioni di Orca {#pool-commissioni-orca}

Su Solana la chiusura di una posizione di Orca restituisce al wallet il capitale e le commissioni nella stessa transazione, e il
wallet vede solo il totale: i movimenti importati hanno una quantità sola per token. Il programma legge le due parti dalla
transazione, con le quantità esatte (serve la chiave Helius e la rete).

- **Importazioni da adesso in poi**: le commissioni diventano movimenti a parte, come per le posizioni EVM (campo 5 *REWARD POOL
  DI LIQUIDITA'*, campo 18 *DAI - Reward da Piattaforma Defi*, che segue la scelta *Altri premi*). Il capitale resta sullo scambio
  dell'NFT con quantità e valore ridotti delle commissioni, e l'NFT si divide fra le gambe in proporzione ai valori nuovi. Una
  raccolta senza ritiro trasforma il deposito che porta esattamente quelle commissioni. Tutto o niente per transazione: senza
  chiave o rete, con una riga già classificata, con una gamba che resterebbe a zero o in un anno con una dichiarazione presentata
  le righe restano come l'importazione le ha scritte.
- **Movimenti già in archivio**: non si toccano. La scheda legge le commissioni dalla blockchain e le sposta a video da *Hai ritirato* a
  *Commissioni incassate*, valutate al prezzo della transazione. Risultato e confronto non cambiano, cambia solo come si divide
  il conto. La scheda dice quanto è stato letto, o quali transazioni non si sono potute leggere. Le
  transazioni che hanno già le commissioni in movimenti a parte non si leggono: le due cose non si sommano mai.
- Le ricompense di Orca (`collect_reward`) non sono separate: restano dentro il capitale.

### Il SOL dell'affitto delle posizioni su Solana {#pool-cauzione-orca}

Aprire una posizione di liquidità su Solana costringe il wallet a versare qualche millesimo di SOL (per Meteora circa 0,02) come affitto dei
conti della posizione, e la chiusura lo restituisce. Sulla blockchain si vede uscire e rientrare, ma è sempre del wallet.

- **Importazioni da adesso in poi**: l'affitto non entra più nello scambio contro l'NFT. Due giroconti lo portano dal wallet al
  sottowallet *Deposito cauzionale* all'apertura, e lo riportano indietro alla chiusura. Il saldo del wallet resta uguale a
  quello della blockchain, e il SOL parcheggiato si vede con un nome che dice cos'è. Il sottowallet è uno solo per tutti i protocolli.
- **Protocolli riconosciuti**, ognuno verificato su transazioni vere: *Orca*, *Raydium CLMM* (posizioni con NFT Token-2022: mint e posizione
  personale) e *Meteora DLMM* (conto della posizione, aperto con *initialize_position* o *initialize_position_pda* e chiuso con
  *close_position_if_empty*). Gli altri conti che il wallet crea (tick array, bin array, protocol position) non si riconoscono come
  rimborsabili e restano nello scambio, come una spesa. Le versioni non ancora verificate restano come prima.
- **Il deposito si tiene conto per conto**, quindi una posizione vecchia non consuma il deposito di una nuova.
- Un giroconto fra sottowallet dello stesso wallet non ha effetti fiscali: nessuna plusvalenza e il costo di carico resta quello di prima.
- Su Orca il mint dell'NFT delle posizioni classiche non si rimborsa mai, quindi non passa dal sottowallet: resta nello scambio, come una spesa.
- **Posizione aperta con una versione precedente**: l'affitto è già dentro lo scambio di apertura. La chiusura non riporta niente dal
  sottowallet e il rimborso torna nello scambio come prima, così apertura e chiusura restano coerenti.
- I movimenti già in archivio non si toccano.
- Il resoconto dell'importazione di una transazione dice quanti movimenti spostano l'affitto.

[Torna all'indice della documentazione](./)
