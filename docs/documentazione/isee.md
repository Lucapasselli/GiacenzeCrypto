---
layout: default
title: ISEE, il patrimonio per la DSU
---

# ISEE, il patrimonio per la DSU

- [A cosa serve](#a-cosa-serve)
- [Dove si trova](#dove-si-trova)
- [Calcolare i rapporti di un anno](#calcolare)
- [La tabella dei rapporti](#tabella)
- [Come nascono i rapporti](#rapporti)
- [La carta prepagata Crypto.com](#carta-prepagata)
- [Il dettaglio di un rapporto](#dettaglio)
- [Scrivere i dati di un rapporto](#modifica)
- [La giacenza media giornaliera dei rapporti 99](#media)
- [I prezzi mancanti](#prezzi-mancanti)
- [Il prospetto DSU](#prospetto)
- [Dati senza rapporto](#dati-senza-rapporto)
- [Da dove arrivano i dati](#da-dove)
- [Domande frequenti](#domande)
- [Limiti e cose da sapere](#limiti)

## A cosa serve {#a-cosa-serve}

Il tab *ISEE* prepara i dati del **Quadro FC2** della DSU, il patrimonio mobiliare, per le cripto-attività, per la
liquidità tenuta presso gli exchange e per il saldo della [carta prepagata Crypto.com](#carta-prepagata). Per ogni rapporto mostra quello che il quadro chiede:

- il **tipo di rapporto**: *01* conto corrente oppure *99* altri strumenti,
- il **codice dell'operatore** e l'**identificativo** del rapporto,
- la **data di inizio** e la **data di fine**, se il rapporto è stato aperto o chiuso nell'anno,
- il **valore al 31/12**,
- la **giacenza media annua**, obbligatoria per il conto corrente e informativa per gli altri strumenti.

La DSU presentata in un anno usa il patrimonio al 31/12 di **due anni prima**: la DSU 2026 usa il patrimonio al
31/12/2024. Il tab propone quell'anno.

Il programma non compila né invia la DSU: mostra i valori da riportare e li archivia in un
[prospetto](#prospetto) PDF con il suo Excel. Il tab non cambia nessun movimento e nessun
calcolo dei quadri RT e W/RW, con un'eccezione voluta: i prezzi scritti dalla finestra dei
[prezzi mancanti](#prezzi-mancanti) sono prezzi personalizzati, e valgono per tutte le valutazioni.

> Gli screenshot di questo manuale usano **dati inventati**: 0,25 BTC comprati su Coinbase nel 2023, 0,1 BTC spostati su
> un Ledger il 20/05/2024, 1,2 ETH comprati su Kraken il 05/02/2024 e altri 0,9 ETH nel 2025, prezzi di mercato veri alle
> date indicate. Il token *ZZDEMO* è inventato, arriva sul Ledger con un airdrop il 01/11/2024 e non ha un prezzo.

## Dove si trova {#dove-si-trova}

Nella scheda **Dichiarazioni – ISEE**, fra *Plusvalenze (T/RT)* e *Archivio dichiarazioni*. Finché la funzione è in prova
la voce si chiama *ISEE (bozza)*. Il pulsante **Guida** in alto
a destra apre questo manuale.

![Il tab ISEE con i rapporti del 2024 e il dettaglio del Ledger](immagini/isee/01.png)

Il tab ha tre zone:

- in alto la scelta dell'anno e i pulsanti *Calcola*, *Media giornaliera*, *Stampa prospetto PDF* e *Crea Excel con i
  dettagli*,
- al centro la **tabella dei rapporti**, con i totali dell'anno sotto, a destra,
- in basso il **dettaglio** del rapporto selezionato, diviso nelle schede *Rapporto*, *Monete* e *Avvisi*, e i pulsanti
  *Prezzi mancanti*, *Modifica dati* e *Dati senza rapporto*.

## Calcolare i rapporti di un anno {#calcolare}

1. Nella tendina **Patrimonio al** scegli l'anno. Ogni voce dice anche in quale DSU si usa, per esempio
   *31/12/2024 (DSU 2026)*.
2. Premi **Calcola**. Il programma scarica i prezzi di fine anno che mancano, poi calcola i rapporti. La prima volta può
   richiedere qualche minuto, le volte dopo pochi secondi.

Il calcolo non parte da solo aprendo il tab, perché può scaricare prezzi. Se lo interrompi, la tabella mostra ancora il
risultato precedente: un risultato a metà prezzi sembrerebbe solo incompleto.

Sotto la tabella, a destra, compaiono i totali dell'anno: il numero di rapporti e la somma dei valori al 31/12 dei
rapporti 01 e dei rapporti 99. Nell'esempio: *3 rapporti, valore al 31/12: 01 = 0 EUR, 99 = 25.991 EUR (incompleto)*.

## La tabella dei rapporti {#tabella}

| Colonna | Che cosa mostra |
|---|---|
| **Gruppo** | il gruppo wallet del rapporto, con il suo alias. Per la carta prepagata il nome della carta |
| **Tipo rapporto** | *01 Conto corrente* oppure *99 Altri strumenti* |
| **Codice operatore** | il codice dell'intermediario: *E* seguita dall'identificativo fiscale per un intermediario estero, il codice fiscale per uno italiano, *END* quando non c'è un intermediario o il dato manca |
| **Identificativo** | l'alias del gruppo seguito da quello scritto con *Modifica dati* (l'IBAN, il numero di conto o l'ID utente), per esempio *Binance - 0123456*, così si capisce di quale operatore si parla. Se non è stato scritto compare il solo nome del gruppo, con un avviso |
| **Data inizio** | solo se il rapporto è iniziato nell'anno, vedi [le date](#date) |
| **Data fine** | solo se il rapporto è finito nell'anno |
| **Valore al 31/12 (EUR)** | il valore a fine anno, arrotondato all'euro. *(incompleto)* se almeno una moneta non ha prezzo |
| **Giacenza media (EUR)** | sul 01 la giacenza media annua. Sul 99 la media giornaliera, solo dopo *Media giornaliera* |
| **Avvisi** | quanti avvisi ha il rapporto: il testo è nella scheda *Avvisi* del dettaglio |

Gli importi sono arrotondati all'euro: 299,49 diventa 299 e 299,50 diventa 300.

**Il valore al 31/12** di un rapporto 99 è la somma di due parti:

- le **cripto-attività** del gruppo, valutate come nella fotografia di fine anno del quadro W/RW: stessa quantità, stessa
  data e ora (le 00:00 del 1° gennaio), stessi prezzi. Un token segnato SCAM non conta, come nel quadro W/RW, e un
  avviso lo dice,
- la **liquidità** in valuta del gruppo, se il gruppo non ha un conto corrente (vedi sotto).

Un prezzo mancante non vale zero: il valore resta senza quella moneta e porta la scritta *(incompleto)*. Una giacenza
negativa a fine anno, che di solito vuol dire un movimento mancante, conta zero e porta un avviso.

## Come nascono i rapporti {#rapporti}

**Un rapporto per gruppo wallet.** Il rapporto è il gruppo wallet del quadro W/RW, non il singolo wallet: due wallet dello
stesso gruppo sono un rapporto solo, e un trasferimento fra loro non cambia nulla. Un gruppo senza movimenti nell'anno e
senza saldo al 31/12 non compare.

**L'operatore viene dai periodi FIAT del gruppo.** Lo Stato estero e l'identificativo fiscale scritti sui periodi FIAT
del gruppo (*Opzioni*, gruppi wallet, periodi di detenzione) danno il codice operatore. Per gli exchange preconfigurati
il programma ha già i dati: Coinbase ha *E675475* (Coinbase Europe Ltd, Irlanda) fino al 19/06/2025 e *ELU36476644*
(Coinbase Luxembourg S.A.) dal 20/06/2025. Un gruppo senza periodi FIAT, come un wallet in autocustodia, ha *END*.

**Quando l'operatore cambia, il rapporto si divide.** Due periodi FIAT con operatori diversi che si toccano danno due
rapporti: il primo finisce il giorno prima del cambio, il secondo comincia il giorno del cambio. Nel 2025 il gruppo
Coinbase dell'esempio ha due righe:

![Il 2025: il gruppo Coinbase diviso in due rapporti al cambio di società del 20/06/2025](immagini/isee/04.png)

- *E675475*, data fine 19/06/2025, valore al 31/12 pari a 0: il rapporto è cessato e il valore sta sul successivo,
- *ELU36476644*, data inizio 20/06/2025, valore al 31/12 di 11.137 euro.

L'inizio del primo periodo FIAT e la fine dell'ultimo non sono aperture o chiusure: dicono solo da quando a quando
valgono quei dati. Per gli exchange preconfigurati molte date di inizio sono quelle della licenza MiCA, non quelle
dell'apertura del conto. Il periodo di Kraken, per esempio, comincia il 25/06/2025, ma il rapporto Kraken del 2024
dell'esempio ha lo stesso operatore *E711781*.

**Il conto corrente.** Se il periodo FIAT del gruppo ha *È conto corrente estero = SI*, la liquidità in valuta va in un
rapporto **01** a parte, con la sua giacenza media annua, e le cripto restano nel rapporto 99. Con *NO* la liquidità si
somma alle cripto nel rapporto 99. La giacenza media del 01 è la somma dei saldi di fine giornata dei giorni del
rapporto divisa per 365. Un esempio: 300 euro dal 01/02/2024 al 31/12/2024 sono 335 giorni, 335 × 300 = 100.500,
100.500 / 365 = 275,34 euro.

### Le date {#date}

La data di inizio è, nell'ordine:

1. la data di apertura scritta con *Modifica dati*,
2. il giorno del cambio di operatore,
3. il primo movimento del gruppo.

La data di fine è la data di chiusura scritta con *Modifica dati*, oppure il giorno prima di un cambio di operatore.
Le due date compaiono solo se cadono nell'anno. La data di fine **non** si ricava dai movimenti: un conto a saldo zero
di solito resta aperto. Se il saldo del gruppo è a zero dal giorno di un movimento dell'anno, un avviso lo segnala.

## La carta prepagata Crypto.com {#carta-prepagata}

Le istruzioni della DSU (paragrafi 4.1 e 4.2 del Quadro FC2) dicono come si indicano le carte prepagate:

- una carta prepagata **con IBAN** è assimilata al conto corrente: codice **01**, con il saldo al 31/12 e la giacenza
  media annua,
- una carta prepagata **senza IBAN** va indicata con il codice **99**, con il valore al 31/12.

La carta Crypto.com si ricarica dal Fiat Wallet: l'IBAN in euro è quello del Fiat Wallet, la carta non ne ha uno suo.
Per questo il tab le dà un rapporto **99 a parte**, che compare in tabella con il nome *Carta Crypto.com*, subito dopo i
rapporti del gruppo di Crypto.com. Il Fiat Wallet resta dov'era, nella liquidità del suo gruppo: una ricarica della carta
esce dal Fiat Wallet ed entra nella carta, quindi lo stesso denaro non conta due volte.

**Il saldo al 31/12** è la somma delle righe della carta caricate nel tab *Crypto.com*, sotto-scheda *Carta*: ricariche e
rimborsi in più, spese, prelievi e commissioni in meno, fino alla fine del 31/12. Un esempio: ricarica di 200 euro il
01/03/2024, spesa di 50 euro il 10/03/2024, spesa di 180 euro e ricarica di 100 euro il 01/07/2024, saldo al 31/12/2024
200 − 50 − 180 + 100 = 70 euro.

Il file della carta può avere dei buchi, per esempio i mesi di una carta vecchia mai scaricati. Allora il saldo
ricostruito non è quello vero, e un avviso lo dice quando a fine giornata il saldo scende sotto zero. Dentro la
giornata no: un pagamento registrato pochi minuti prima della ricarica non è un buco. Per questo, con **Modifica
dati**, sulla carta si può scrivere anche il **saldo al 31/12** dell'anno calcolato, letto dall'estratto della carta:

- vale **solo per quell'anno**, gli altri campi valgono per tutti,
- se c'è, è il valore del rapporto. In tabella il valore porta la scritta *(a mano)*, e un avviso dice quanto risulterebbe
  dalle righe se è diverso,
- vuoto, il valore torna quello ricostruito dalle righe.

Il codice operatore e l'identificativo della carta non arrivano dai periodi FIAT, perché l'emittente della carta può non
essere la società dell'app. Finché non li scrivi con *Modifica dati* il codice è *END* e l'identificativo è il nome della
carta, ciascuno con un avviso. La data di inizio è la prima riga della carta, se cade nell'anno. La data di fine è solo
quella di chiusura scritta a mano.

La giacenza media della carta, informativa come per gli altri rapporti 99, si calcola con il pulsante *Media giornaliera*:
è in euro, quindi non servono prezzi.

Le altre carte (Binance, OKX, ether.fi, MiniPay e simili) spendono il saldo del loro gruppo wallet, che è già nel rapporto
99 del gruppo: non hanno un rapporto a parte.

## Il dettaglio di un rapporto {#dettaglio}

Selezionando una riga, il dettaglio in basso mostra il rapporto in tre schede. I titoli di *Monete* e *Avvisi* dicono
quante righe hanno, per esempio *Monete (2)* e *Avvisi (2)*.

La scheda **Rapporto**:

- il **gruppo wallet**, con alias e nome interno,
- il **codice operatore dal periodo FIAT**, con lo Stato estero,
- i **giorni del rapporto nell'anno**,
- per il 99 che arriva al 31/12, il **numero di monete**, il cui dettaglio è nella scheda *Monete*,
- la **liquidità in valuta**, se il gruppo ne ha, e il **valore al 31/12**,
- la **giacenza media giornaliera**, oppure *non calcolata*,
- i **dati scritti a mano** per quel rapporto.

La scheda **Monete** ha una riga per moneta al 31/12: moneta, quantità, valore in euro, oppure *n.d.* se manca il prezzo,
e una nota. Dopo le monete vengono la liquidità in valuta, se il gruppo ne ha, e il **totale**, che è il valore al 31/12
del rapporto. Per un rapporto 01, o per un 99 cessato prima del 31/12, una sola riga dice perché non ci sono monete.

![La scheda Monete del Ledger: 0,1 BTC e 50.000 ZZDEMO senza prezzo](immagini/isee/10.png)

La scheda **Avvisi** ha un avviso per riga:

![La scheda Avvisi del Ledger](immagini/isee/11.png)

Nell'esempio il Ledger ha 0,1 BTC per 8.874,78 euro e 50.000 *ZZDEMO* senza prezzo, quindi il valore è incompleto. Gli
avvisi dicono che il gruppo non ha un periodo FIAT (operatore *END*) e che l'identificativo del rapporto non è stato
scritto.

## Scrivere i dati di un rapporto {#modifica}

Il pulsante **Modifica dati**, o il doppio clic su una riga, apre questa finestra:

![La finestra dei dati di un rapporto](immagini/isee/02.png)

- **Identificativo**: l'IBAN se il conto ne ha uno, altrimenti l'ID utente (UID) o il numero di conto presso l'exchange.
  Un IBAN ha al massimo 34 caratteri.
- **Codice operatore**: solo per correggere quello che arriva dal periodo FIAT.
  Per un operatore italiano è il codice fiscale, per uno estero senza codice fiscale la E seguita da al massimo 15 tra
  lettere e cifre, di solito il numero di registro o la partita IVA. Se non c'è nessun identificativo si usa *END*, che
  sta per non disponibile.
- **Data di apertura** e **Data di chiusura** del rapporto: le date vere, anche di anni diversi da quello calcolato.

I campi partono **vuoti** se non hai mai scritto nulla. Sotto ogni campo una nota dice che cosa vale se resta vuoto,
per esempio *Vuoto = quello del periodo FIAT: E675475*. Premere OK senza cambiare nulla non trasforma i valori
calcolati in dati scritti a mano, quindi una correzione futura del periodo FIAT continua ad arrivare al rapporto.

Mentre scrivi la finestra ti aiuta in tre modi:

- sotto il campo la nota diventa un **avviso arancione** se il valore non è plausibile: un identificativo più lungo di un
  IBAN, un codice operatore con caratteri non ammessi o di più di 16 caratteri, una chiusura precedente all'apertura.
  Gli avvisi non bloccano il salvataggio, salvo la chiusura prima dell'apertura e i limiti del database (255 caratteri
  per l'identificativo, 40 per il codice operatore).
- il riquadro **Come comparirà nel prospetto** mostra l'identificativo e il codice operatore come saranno stampati, per
  esempio *Coinbase - CB-482913*.
- il riquadro **Aiuto** in fondo spiega il campo selezionato, o quello su cui passi il mouse: che cosa scrivere, dove si
  usa e che cosa succede se resta vuoto. Per il codice operatore riporta le regole delle istruzioni della DSU.

Il pulsante **Torna ai valori calcolati** svuota tutti i campi, così tornano i valori ricavati dai movimenti e dal
periodo FIAT.
La modifica si salva premendo OK.

I dati valgono per **tutti gli anni**: si scrivono una volta, e il calcolo dell'anno dopo li ritrova. Dopo OK il tab
ricalcola. Nell'esempio l'identificativo *CB-482913*, scritto sul rapporto Coinbase del 2024, compare in tabella e nel
dettaglio preceduto dall'alias del gruppo (*Coinbase - CB-482913*):

![Il rapporto Coinbase con l'identificativo scritto a mano](immagini/isee/03.png)

Nel 2025 lo stesso identificativo resta sul rapporto con l'operatore irlandese, che è lo stesso rapporto del 2024. Il
nuovo rapporto lussemburghese ha i suoi dati, da scrivere a parte se servono.

## La giacenza media giornaliera dei rapporti 99 {#media}

Per un rapporto 99 la DSU chiede il valore al 31/12. La FAQ n. 13 del Ministero del Lavoro del 13/09/2024 indica per le
cripto-attività presso un prestatore di servizi il codice 99 con il solo controvalore in euro. La giacenza media
giornaliera di un rapporto 99 è quindi un dato **informativo**: il tab la calcola solo se la chiedi, con il pulsante
**Media giornaliera**.

**Come si calcola.** Per ogni giorno del rapporto si prende la quantità di ogni moneta a fine giornata e la si valuta
al prezzo di fine giornata. La somma dei valori di tutti i giorni si divide per **365**, anche negli anni bisestili, come
la giacenza media della DSU. La liquidità del gruppo, se sta nel 99, si aggiunge con la stessa regola.

Il **prezzo di fine giornata** del giorno D è quello delle **00:00 del giorno dopo**, ora italiana, cercato con le stesse
regole del valore al 31/12 e del quadro W/RW: prima i prezzi personalizzati, poi le quotazioni degli exchange e delle
altre fonti. Per il 31/12 è lo stesso istante della fotografia di fine anno, quindi l'ultimo giorno della media vale
esattamente quanto il valore al 31/12.

**Un esempio completo** su un anno bisestile, il 2024 (366 giorni):

- 2 ETH dal 2023. Il 30/06 si vende 1 ETH, il 01/07 se ne compra di nuovo 1.
- Prezzo di fine giornata di 2.000 euro fino al 30/06, di 3.000 euro dal 01/07.
- dal 01/01 al 29/06: 181 giorni × 2 ETH × 2.000 = 724.000
- il 30/06: 1 giorno × 1 ETH × 2.000 = 2.000, perché a fine giornata ne resta 1
- dal 01/07 al 31/12: 184 giorni × 2 ETH × 3.000 = 1.104.000
- somma: 724.000 + 2.000 + 1.104.000 = 1.830.000
- media: 1.830.000 / 365 = 5.013,70 euro

Un caso più semplice: 1 ETH tenuto per tutto il 2024 a 3.000 euro costanti dà 366 × 3.000 / 365 = 3.008,22 euro, più
del valore di un giorno, perché i giorni sono 366 e il divisore resta 365.

**I tempi.** Serve un prezzo per ogni moneta e per ogni giorno, e la prima volta molti vanno scaricati. Prima di
scaricare, il programma conta le quotazioni che mancano e, se servono più di un minuto, chiede conferma con una stima:

![La conferma prima di scaricare i prezzi giornalieri](immagini/isee/05.png)

Su un archivio reale con una cinquantina di monete prezzate per simbolo e oltre 130 token per indirizzo di contratto,
la prima volta sono serviti circa 20 minuti per un anno. Le volte dopo i prezzi sono già in archivio e la media si ricalcola in
pochi secondi. Durante lo scaricamento una finestra mostra l'avanzamento:

![Lo scaricamento dei prezzi giornalieri](immagini/isee/06.png)

Lo scaricamento si può **interrompere** in qualsiasi momento con *Interrompi Elaborazione*. I prezzi già arrivati
restano: premendo di nuovo *Media giornaliera* la stima riparte da quello che manca. Interrotta, la media non compare
e la tabella resta com'era. Nella prima fase, quella dei token per indirizzo di contratto, la barra resta ferma: si
muove nella fase delle quotazioni degli exchange.

Alla fine la colonna *Giacenza media* si riempie per tutti i rapporti 99. Un giorno con giacenza e senza prezzo non vale
zero: la media lo esclude e porta la scritta *(incompleta)*, e la scheda *Rapporto* del dettaglio dice quanti giorni
mancano.

![La giacenza media giornaliera del 2024, con la media del Ledger incompleta](immagini/isee/07.png)

## I prezzi mancanti {#prezzi-mancanti}

Dopo la media, il pulsante **Prezzi mancanti (N)** si attiva se restano giorni senza prezzo. N è il numero di
giorni-moneta da sistemare. La finestra raggruppa i giorni in **tratti** di giorni consecutivi della stessa moneta:

![La finestra dei prezzi mancanti con il tratto del token ZZDEMO](immagini/isee/08.png)

- in alto i tratti: moneta, rete e indirizzo di contratto se ci sono, primo e ultimo giorno, numero di giorni, quantità
  e gruppi che tengono la moneta. Nell'esempio *ZZDEMO* manca dal 01/11/2024 al 31/12/2024, 61 giorni,
- in basso i giorni del tratto selezionato, uno per riga.

Le azioni:

- **Vale zero**: scrive il prezzo 0 per ogni giorno dei tratti selezionati. Serve per i token che non hanno un valore,
  come gli airdrop di spam. Funziona anche su molti tratti insieme: su un archivio reale 42.358 giorni sono stati
  scritti in circa 5 secondi.
- **Prezzo per i tratti**: chiede un prezzo unitario in euro e lo scrive per ogni giorno dei tratti selezionati.
- **Prezzo per i giorni**: lo stesso, per i soli giorni selezionati nella tabella in basso.

Il prezzo si scrive con la virgola o con il punto: *0,05*, *0.05* e *1.234,56* sono tutti accettati.

Alla chiusura della finestra il tab ricalcola il valore al 31/12 e la media, senza scaricare nulla. Nell'esempio, dopo
*Vale zero* su *ZZDEMO*, il valore del Ledger al 31/12 e la sua media non sono più incompleti:

![Dopo Vale zero il valore e la media del Ledger sono completi](immagini/isee/09.png)

> **Un prezzo scritto qui vale ovunque.** È un prezzo personalizzato alle 00:00 del giorno dopo, per tutti i gruppi
> wallet, come quelli scritti dalle altre schede. Lo usano tutte le valutazioni a quell'istante: *Giacenze a data* su
> quel giorno, il quadro W/RW quando il giorno è il 31/12 (lo stesso istante della fine dell'anno), un movimento entro
> un'ora da quella mezzanotte se viene riprezzato. Un prezzo scritto per il 31/12/2024 cambia quindi anche il valore
> finale del quadro W/RW 2024. I prezzi personalizzati si vedono e si correggono anche dalle altre schede, per esempio
> con *Modifica Valore* in [Giacenze a data](giacenze-a-data.html#prezzi).

## Il prospetto DSU {#prospetto}

I pulsanti **Stampa prospetto PDF** e **Crea Excel con i dettagli** generano insieme un prospetto PDF e un Excel per
l'anno scelto nella tendina, e li archiviano in *Dichiarazioni – Archivio dichiarazioni*, come i quadri W/RW e T/RT.
Alla fine il primo apre il PDF, il secondo l'Excel.

Prima di scrivere i file il tab **ricalcola** l'anno, con la media giornaliera se l'ultimo calcolo di quell'anno
l'aveva: i file nascono dai movimenti, dai prezzi e dai dati dei rapporti del momento. Se il ricalcolo viene interrotto
non si archivia nulla.

**Il PDF** non è il modulo della DSU: le cripto-attività non sono ancora nel modello, e il prospetto riporta i valori in
tabelle con le stesse colonne del Quadro FC2, da ricopiare. Le pagine sono:

- la **copertina**, con il patrimonio al 31/12 e la DSU in cui si usa,
- il **Quadro FC2**: la *Sez. I* con i rapporti 01 (saldo al 31/12, giacenza media, date) e i totali (A) e (B) dei
  rapporti del prospetto, poi la *Sez. II* con i rapporti 99 (valore al 31/12, date) e il totale. Accanto alla Sez. II
  c'è la colonna *Media giornaliera (informativa)*, che il modulo non ha: *non calcolata* se non è stata chiesta,
- il **dettaglio dei rapporti**: per ogni rapporto i dati dell'operatore (Stato estero, ragione sociale, registro, partita IVA e licenza, con la fonte da cui sono stati ricavati, per gli exchange che il programma conosce, riconosciuti dal gruppo o dal codice operatore, o per i dati che hai scritto nel periodo FIAT del gruppo). Per gli exchange noti il programma stampa un testo scritto apposta per la DSU, separato dalle note di lavoro del periodo, che non vanno mai nel prospetto: se cambi a mano la nota del periodo, vale la tua. Per ogni rapporto ci sono poi le monete al 31/12, come nella scheda *Monete*, e gli avvisi,
- le **opzioni e note**: gli input che cambiano i valori (fotografia del quadro W/RW, token E-Money, prezzi dei token
  DeFi, media giornaliera) e le note di compilazione.

![La pagina del Quadro FC2 nel prospetto del 2024](immagini/isee/12.png)

I totali (A) e (B) della Sez. I del modulo comprendono tutti i rapporti 01 del componente: quelli del prospetto sono
solo i rapporti che il programma conosce. Un valore incompleto, una giacenza negativa o una media incompleta compaiono
in fondo al Quadro FC2 con la scritta *Attenzione* e fra gli errori della dichiarazione archiviata.

**L'Excel** ha un foglio con i righi del Quadro FC2 (importi con due decimali, gruppo wallet e alias, giorni del
rapporto nell'anno, avvisi), uno con le monete al 31/12 di ogni rapporto, uno con gli avvisi e, se la media è stata
calcolata, uno con i giorni rimasti senza prezzo.

**Nell'archivio** il prospetto compare con *DSU* nella colonna *Quadri* e con l'anno del **patrimonio**, non quello di
presentazione: il prospetto della DSU 2026 sta sotto il 2024. Il dettaglio lo dice per esteso, per esempio *DSU 2026
(patrimonio al 31/12/2024)*. Si possono aprire i file, segnare la dichiarazione presentata come definitiva, aggiungere
una nota o un allegato e confrontare due prospetti dello stesso anno, come per i quadri. Se l'ultimo prospetto dello
stesso anno ha gli stessi valori, il programma propone di aprire quello invece di archiviarne una copia.

![Il prospetto DSU nell'archivio delle dichiarazioni](immagini/isee/13.png)

**Valori diversi dalla definitiva.** Se per l'anno c'è un prospetto segnato come definitivo, dopo ogni calcolo il tab
confronta i rapporti con quelli archiviati. Se sono cambiati, in basso a sinistra compare la scritta rossa *Valori
diversi dalla dichiarazione definitiva DSU 2026*: il suggerimento elenca le prime differenze, per esempio un
identificativo scritto dopo la stampa, e un clic apre l'archivio, dove *Confronta* le mostra tutte. La media giornaliera
dei rapporti 99 si confronta solo se è stata calcolata: un semplice *Calcola* non la rende diversa da una definitiva
stampata con la media.

## Dati senza rapporto {#dati-senza-rapporto}

I dati scritti con *Modifica dati* sono legati al periodo FIAT del gruppo da cui nasce il rapporto. Se quel periodo
viene cancellato, o se cambia il suo numero, i dati restano nell'archivio ma il calcolo non li trova più. Il pulsante
**Dati senza rapporto (N)** si attiva quando ce ne sono e mostra un elenco: per ogni voce il gruppo, il tipo, il periodo
e i dati. Scegliendo una voce la si elimina, dopo una conferma. Se i dati valgono per un rapporto ancora presente, vanno
riscritti su quel rapporto con *Modifica dati*.

## Da dove arrivano i dati {#da-dove}

| Dato | Dove si imposta |
|---|---|
| Gruppi wallet e alias | *Opzioni*, gruppi wallet, vedi [Gruppi wallet](opzioni-calcolo-rw.html#gruppi-wallet-preconfigurati-e-bollo) |
| Stato estero, identificativo fiscale, conto corrente | i periodi FIAT del gruppo, vedi [Periodi di detenzione](opzioni-calcolo-rw.html#periodi-di-detenzione) e [Liquidità presso intermediari esteri](opzioni-calcolo-rw.html#liquidita-presso-intermediari-esteri) |
| Identificativo, operatore corretto, apertura, chiusura | il tab ISEE, con *Modifica dati* |
| Quantità e prezzi di fine anno | i movimenti e la fotografia del quadro W/RW, vedi [Valori di inizio e fine anno](opzioni-calcolo-rw.html#valori-di-inizio-e-fine-anno) |
| Prezzi di un giorno che mancano | la finestra dei [prezzi mancanti](#prezzi-mancanti) o le altre schede dei prezzi personalizzati |
| Righe della carta Crypto.com | il tab *Crypto.com*, sotto-scheda *Carta*, oppure *Carica CSV*, voce *Crypto.com - Carta CSV* |
| Saldo al 31/12 della carta scritto a mano | il tab ISEE, con *Modifica dati* sulla riga della carta |

## Domande frequenti {#domande}

**Perché il codice operatore è END?** Il gruppo non ha un periodo FIAT, oppure il periodo FIAT non ha l'identificativo
fiscale. Un avviso nella scheda *Avvisi* dice quale dei due. Per un wallet in autocustodia è il caso normale. Per un exchange si
completa il periodo FIAT, oppure si scrive il codice con *Modifica dati*.

**Per un operatore estero il codice è sempre END?** No, *END* è l'ultima possibilità. Le istruzioni della DSU chiedono, per un
operatore estero senza codice fiscale italiano ma con un altro codice identificativo, la lettera *E* seguita da quel codice, al
massimo 15 caratteri alfanumerici. *END* ("non disponibile") serve solo quando il codice non c'è, per esempio per operatori
extra Unione Europea. Il codice può essere la partita IVA estera, o il numero di identificazione fiscale, dell'operatore: il
programma prende quello scritto nell'identificativo fiscale del periodo FIAT, toglie spazi e simboli e lo scrive dopo la *E*
(per Coinbase Luxembourg *LU36476644* diventa *ELU36476644*). Un codice più lungo di 15 caratteri dopo la *E* non viene
accorciato da solo: un avviso chiede di farlo con *Modifica dati*.

**Perché l'identificativo è il nome del gruppo?** Perché non ne è stato scritto uno. Il programma non conosce l'IBAN, il
numero di conto o l'ID utente: si scrive con *Modifica dati*, una volta per tutti gli anni.

**Il valore al 31/12 è diverso da quello del quadro W/RW.** Il valore delle cripto è quello della fotografia di fine
anno del quadro W/RW. Nel tab ISEE c'è in più la liquidità del gruppo (nel 99, o nel 01 se c'è il conto corrente),
mentre il quadro W/RW la tratta nei suoi righi di liquidità. Il quadro W/RW inoltre divide un gruppo per periodi di
detenzione, il tab ISEE solo dove cambia l'operatore.

**Perché un rapporto ha valore 0 ma compare?** È un rapporto cessato nell'anno, per esempio prima di un cambio di
operatore: il suo valore al 31/12 sta sul rapporto successivo, e la riga serve per le date.

**Devo calcolare la media giornaliera?** La media dei rapporti 99 è informativa e il tab la calcola solo su richiesta.
Le scelte sulla propria DSU restano dell'utente.

**Ho interrotto lo scaricamento: perdo i prezzi?** No. Quelli già arrivati restano nell'archivio dei prezzi, e la volta
dopo il programma chiede solo quelli che mancano.

## Limiti e cose da sapere {#limiti}

- Il tab prepara il solo Quadro FC2 del dichiarante, per cripto-attività, liquidità presso gli exchange e carta
  prepagata Crypto.com. Gli altri
  quadri della DSU e gli altri componenti del nucleo restano fuori.
- Il programma non conosce IBAN, numeri di conto e date di apertura dei conti: i dati che mancano compaiono come avvisi.
- Un rapporto è un gruppo wallet. Chi tiene più wallet personali nello stesso gruppo ha un solo rapporto. Per avere
  rapporti distinti servono gruppi distinti, nelle opzioni dei gruppi wallet.
- La media giornaliera dei rapporti 99 dipende dai prezzi giornalieri disponibili. I token per indirizzo di contratto
  che DefiLlama non conosce vengono richiesti di nuovo a ogni avvio del programma, finché non hanno un prezzo scritto,
  anche zero.
- Il valore al 31/12 segue le opzioni e i prezzi del quadro W/RW. Una modifica a quei prezzi cambia anche il tab ISEE,
  dopo un nuovo *Calcola*.
