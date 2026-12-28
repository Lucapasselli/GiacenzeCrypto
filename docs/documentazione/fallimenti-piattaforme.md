---
layout: default
title: Fallimenti delle piattaforme
---

# Fallimenti delle piattaforme (Celsius, FTX e simili)

- [Introduzione](#introduzione)
- [La pagina](#dove-si-trova)
- [Prima di iniziare](#prima-di-iniziare)
- [Caso 1: Celsius, più monete, euro e un conto Custody](#caso-1-celsius)
- [Caso 2: FTX, rimborso oltre il 100%](#caso-2-ftx)
- [Caso 3: Voyager, restituzione in natura e chiusura](#caso-3-voyager)
- [Il credito in euro](#credito-in-euro)
- [Correggere i dati](#correggere-i-dati)
- [Annullare un'operazione](#annullare)
- [Il valore del credito nel quadro W/RW e in Giacenze a data](#valore-del-credito)
- [Rimborsi come scambi ordinari fra cripto-attività](#rimborsi-come-permuta)
- [Limiti e cose da sapere](#limiti)

## Introduzione {#introduzione}

Quando una piattaforma fallisce, le monete che vi erano depositate non sono più disponibili: diventano un
**credito** verso la procedura di fallimento, che restituisce poi una parte del valore a rate (tranche), spesso
in monete diverse da quelle depositate, in dollari o in euro.

Il programma gestisce questi casi dalla pagina *Fallimenti piattaforme*. Il funzionamento in breve:

- **alla data della domanda di fallimento** ogni moneta depositata viene scambiata con un **token credito**
  dal nome riconoscibile, per esempio *CELSIUS.CREDITO.BTC*. Lo scambio non genera plusvalenze: il token
  credito eredita il costo di carico della moneta. Gli euro (e le altre valute) diventano un **credito in
  valuta**, per esempio *CELSIUS.CREDITO.EUR*, che resta FIAT.
- **ogni rimborso** è uno scambio dal token credito alle monete ricevute. Lo scambio è un realizzo, quindi
  genera una plusvalenza o una minusvalenza pari alla differenza fra il valore ricevuto e la quota di costo
  del credito che il rimborso consuma. Con l'opzione [Rimborsi come scambi ordinari](#rimborsi-come-permuta)
  lo scambio segue invece le regole di ogni altro scambio fra cripto-attività.
- **alla chiusura della procedura** il credito non rimborsato esce senza valore e senza minusvalenza.
- nel **quadro W/RW** e in *Giacenze a data* il token credito compare finché resta in giacenza, con il valore
  scelto nelle opzioni (vedi [Il valore del credito](#valore-del-credito)).

Tutte le righe create dalla procedura sono movimenti normali, visibili nella tabella dei movimenti e
modificabili come gli altri. La guida descrive cosa calcola il programma con ogni scelta: le valutazioni
fiscali del proprio caso restano dell'utente.

Gli esempi usano dati inventati: tre piattaforme (Celsius, FTX e Voyager), importi e quantità di fantasia,
prezzi di mercato veri alle date indicate.

## La pagina {#dove-si-trova}

La pagina è in **Analisi – Fallimenti piattaforme**.

![La pagina con tre procedure e le tappe di Celsius](immagini/fallimenti-piattaforme/01.png)

In alto c'è **un riquadro per ogni piattaforma**, con quanto credito resta, quanto hai ricevuto e il risultato dei rimborsi. Con un clic scegli
quella da guardare. Sotto ci sono quattro viste:

| Vista | Che cosa mostra |
|---|---|
| **Tappe** | La domanda di fallimento, ogni rimborso e la chiusura, in ordine di data, con il credito che restava dopo. Sotto ci sono i movimenti della tappa scelta. |
| **Credito, moneta per moneta** | Quanto era bloccato di ogni moneta, con quale costo, quanto ne hanno usato i rimborsi e quanto ne resta. |
| **Parte in euro** | Compare se sulla piattaforma c'erano degli euro ([Il credito in euro](#credito-in-euro)). |
| **Come si calcola** | Le due scelte che valgono per tutte le procedure: [i rimborsi](#rimborsi-come-permuta) e [il valore del credito](#valore-del-credito). |

A destra leggi lo stato della procedura:

- *Aperta*, con la parte di credito che resta.
- *Credito finito*: i rimborsi l'hanno consumato tutto.
- *Chiusa*, con il giorno della [chiusura](#chiusura).

Sotto lo stato ci sono i pulsanti:

- **Registra un rimborso** — quando la procedura paga qualcosa.
- **Correggi i dati** — il credito in dollari e il recupero atteso ([Correggere i dati](#correggere-i-dati)).
- **Chiudi** — quando non aspetti altri rimborsi. Se la procedura è chiusa, al suo posto c'è **Riapri**.
- **Annulla l'ultimo** — toglie l'ultimo rimborso ([Annullare un'operazione](#annullare)).
- **Elimina** — toglie la procedura con tutti i suoi movimenti.

**Com'è andata** somma tutti i rimborsi: quanto hai ricevuto, il costo che hanno usato e il risultato. **Nei quadri, per anno** lo divide per anno.

Lo stato si ricava dai movimenti. Dopo ogni operazione una striscia in alto dice come è cambiata la plusvalenza, e fino al *Salva* si può
annullare.

## Prima di iniziare {#prima-di-iniziare}

- Importare **tutti i movimenti della piattaforma fino alla data della domanda di fallimento**: il programma
  blocca le giacenze che risultano a quella data, sotto-wallet per sotto-wallet.
- Importare anche i **depositi con cui sono arrivati i rimborsi** sulle altre piattaforme del programma
  (Coinbase, Kraken...) e **lasciarli da classificare**: la registrazione del rimborso li abbina da sola. Gli
  euro arrivati su un conto che non è nel programma, come un bonifico in banca o PayPal, si registrano senza
  deposito (vedi [Un rimborso in euro ricevuti fuori dal programma](#rimborso-in-euro)).
- La data della domanda di fallimento si trova nei documenti della procedura (per Celsius il 13 luglio 2022,
  per Voyager il 5 luglio 2022, per FTX l'11 novembre 2022).

## Caso 1: Celsius, più monete, euro e un conto Custody {#caso-1-celsius}

Su Celsius, alla data della domanda, c'erano:

| **Sotto-wallet** | **Moneta** | **Quantità** | **Costo di carico** |
|---|---|---|---|
| Earn | BTC | 0,8 | 21.600 € |
| Earn | ETH | 10 | 15.000 € |
| Earn | EUR | 7.000 | |
| Custody | BTC | 0,2 | 3.200 € |

Il conto Custody è stato restituito per intero nel marzo 2023. Gli altri saldi sono diventati un credito,
rimborsato poi in tre tranche.

### 1. Il blocco alla data della domanda {#blocco}

Con **Nuova procedura** si sceglie la piattaforma. Per Celsius, Voyager e FTX la data della domanda è già scritta, per le altre si scrive a mano.
Le giacenze di quel giorno compaiono da sole:

![Nuova procedura: le giacenze di Celsius alla data della domanda](immagini/fallimenti-piattaforme/02.png)

- **La spunta** dice che cosa entra nel credito. Togliendola, quella moneta resta dov'è.
- **Valore quel giorno** è il valore della moneta alla data della domanda. Si corregge con un doppio clic, se il credito ammesso dalla procedura è
  diverso. Per gli euro è la quantità.
- **Diventa** è il nome del token che prende il posto della moneta. Lo stesso token raccoglie la stessa moneta di più conti. Gli euro
  diventano *CELSIUS.CREDITO.EUR*, un credito in valuta che resta FIAT.
- **Credito in dollari** è proposto convertendo il valore in euro al cambio del giorno. Se conosci il credito ammesso dalla procedura, scrivi
  quello. Serve al [valore del credito](#valore-del-credito) nel W/RW e a ricavare i dollari di ogni rimborso dalla percentuale.
- **Recupero atteso** è la parte del credito che pensi di ricevere in tutto. Si può cambiare anche dopo, a ogni rimborso
  (vedi [più avanti](#rimborso-in-cripto)).

Negli importi il punto e la virgola separano tutti e due i decimali: `33058,85`. Se scrivi `1.250`, che si può leggere in due modi, alla conferma il programma
chiede se intendi 1,25 o 1250.

A destra **Che cosa succede** riassume l'effetto, e **Da guardare** segnala quello che va controllato: un conto che sembra in custodia, dei movimenti
della piattaforma dopo la domanda, che possono dare giacenze negative, e gli anni già presentati.

**Il conto Custody.** Le monete in custodia, che la piattaforma restituisce nella stessa quantità, non fanno parte del credito. Il programma le
riconosce dal nome del conto e le lascia senza spunta. Restano dove sono con il loro costo di carico. Se mettessi la spunta anche al
Custody, il credito proposto salirebbe da 33.058,85 a 36.952,01 dollari.

Con **Crea la procedura** il programma scrive i movimenti del blocco, che si vedono scegliendo la prima tappa:

![La domanda di fallimento di Celsius con i movimenti del blocco](immagini/fallimenti-piattaforme/03.png)

- alla mezzanotte della data della domanda le giacenze passano con un **trasferimento interno** nel
  sotto-wallet *Credito fallimento* della piattaforma, euro compresi.
- subito dopo ogni moneta viene scambiata con il suo token credito (**BLOCCO PER FALLIMENTO**): il costo di
  carico passa al token (21.600 € a *CELSIUS.CREDITO.BTC*, 15.000 € a *CELSIUS.CREDITO.ETH*) e la
  plusvalenza è zero. Gli euro passano a *CELSIUS.CREDITO.EUR* con uno scambio fra valute, senza effetti
  fiscali.

Le procedure di Voyager e di FTX si creano allo stesso modo.

### 2. La restituzione del conto Custody {#custody}

Il conto Custody, escluso dal blocco, è tornato con un prelievo da Celsius e un deposito su Coinbase. Si
classifica come un normale trasferimento fra wallet di proprietà, da **Analisi – Depositi
e prelievi** (vedi il manuale [Classificazione dei movimenti](classificazioni-movimenti.html)):

![Il prelievo dal conto Custody abbinato al deposito su Coinbase](immagini/fallimenti-piattaforme/04.png)

I BTC arrivano su Coinbase con il loro costo di carico di 3.200 €, senza plusvalenze.

### 3. Un rimborso in monete diverse arrivato su un altro exchange {#rimborso-in-cripto}

La prima tranche di Celsius ha pagato il 57,65% del credito: 0,25 BTC e 1,9 ETH arrivati su Coinbase il
15 gennaio 2024. Si sceglie la procedura e si preme **Registra un rimborso**:

![Il rimborso in BTC ed ETH, con il risultato a destra](immagini/fallimenti-piattaforme/06.png)

1. **Che cosa è arrivato**: l'elenco mostra i depositi non ancora classificati sulle altre piattaforme, dopo l'ultimo rimborso. Metti la spunta a
   quelli del rimborso, qui BTC ed ETH del 15 gennaio. Se un valore non c'è, o è diverso da quello della procedura, si scrive nella colonna
   *Valore* con un doppio clic.
2. **Quanto ha pagato la procedura**: basta la percentuale o i dollari, l'altro si ricava dal credito ammesso. La procedura annuncia la
   percentuale di ogni distribuzione, la comunicazione al singolo creditore riporta di solito i dollari. Il **recupero atteso** nell'esempio
   è 60%, la stima del recupero totale fatta a questa data.
3. **Quando**: è proposto da solo, un minuto prima del deposito. Si scrive come *gg/mm/aaaa hh:mm*.

A destra vedi il risultato **prima di registrarlo**, e cambia mentre scrivi:

- **quanto credito esce**: la percentuale pagata divisa per il recupero atteso, qui 57,65 ÷ 60 = 96,08% del credito. Con il recupero atteso
  al 100% uscirebbe il 57,65%. Di ogni moneta, e anche degli euro, esce la stessa parte.
- **come si divide quello che ricevi**: in proporzione al valore di ogni parte del credito alla data della domanda. Dei 14.120 € ricevuti,
  11.110,01 € vanno alle cripto e 3.009,99 € al credito in euro.
- **il risultato**: 11.110,01 € ricevuti meno 35.166,50 € di costo fanno una minusvalenza di 24.056,49 €, perché i BTC e gli ETH erano
  stati comprati a prezzi più alti.

Con **Registra il rimborso** il programma scrive i movimenti sul sotto-wallet *Credito fallimento* e collega ogni moneta ricevuta al suo
deposito su Coinbase, come trasferimento fra wallet di proprietà. Le monete arrivano su Coinbase con costo di carico pari al valore ricevuto.
Nella vista *Tappe* i movimenti sono di tre tipi:

- **Rimborso da fallimento**: uno scambio dal token credito alla moneta ricevuta, con la sua plusvalenza o minusvalenza.
- **Acquisto con rimborso da fallimento**: la quota del credito in euro, che compra la moneta ricevuta al suo valore.
- **Trasferimento tra wallet**: le monete che arrivano su Coinbase.

Il recupero atteso scritto in un rimborso vale da quello in poi e resta salvato nella procedura. Se la stima cambia, si corregge al
rimborso successivo: quelli già registrati non cambiano.

### 4. Un rimborso in euro ricevuti fuori dal programma {#rimborso-in-euro}

La seconda tranche di Celsius, il 2,75% del credito, è arrivata con 940 € su PayPal, un conto che non è nel programma. Nessun deposito ha la
spunta, e l'importo si scrive in **Euro arrivati fuori dal programma**. La data in questo caso si scrive a mano:

![Il rimborso in euro ricevuti fuori dal programma](immagini/fallimenti-piattaforme/07.png)

Con il recupero atteso al 60% la tranche userebbe 2,75 ÷ 60 = 4,58% del credito, ma ne restava solo il 3,92%: ne usa il residuo e **il
credito è finito**. La quota del credito in euro è uno scambio da *CELSIUS.CREDITO.EUR* agli euro ricevuti, senza effetti. Gli euro escono dalla
piattaforma con un prelievo, perché il programma non segue il conto su cui sono arrivati.

### 5. Un rimborso arrivato a credito finito {#oltre-il-credito}

Più di un anno dopo, con il credito già finito, arrivano altri 0,01 BTC (950 €) su Coinbase. Si registra come gli altri rimborsi, ma la
finestra chiede solo che cosa è arrivato e quando: **percentuale, dollari e recupero atteso non servono**, perché non c'è più credito da usare.

![Un rimborso arrivato a credito finito](immagini/fallimenti-piattaforme/08.png)

Il costo di carico del credito è già stato usato tutto dai rimborsi precedenti, quindi il rimborso ha costo
zero e **tutto il valore ricevuto è plusvalenza**. Il programma lo scrive come un deposito sul sotto-wallet
*Credito fallimento* (tipo *RIMBORSO OLTRE IL CREDITO*), seguito dal trasferimento verso Coinbase: i BTC
arrivano su Coinbase con costo di carico pari al loro valore, 950 €. Lo stesso vale per un rimborso in euro.

Registrato da qui resta un rimborso della procedura e non dipende dalle opzioni delle reward. Fra le tappe compare come *Oltre il credito*, e
il credito in dollari della procedura non cambia.

## Caso 2: FTX, rimborso oltre il 100% {#caso-2-ftx}

Su FTX c'erano 100 SOL comprati per 300 €. Alla data della domanda, l'11 novembre 2022, valevano 1.763 €,
cioè 1.817,34 dollari di credito. Nel febbraio 2025 la procedura ha pagato il 119% del credito: 2.163 dollari
(2.075 €), arrivati su Kraken.

Si registra il rimborso con la percentuale 119 e il deposito in dollari su Kraken:

![Il rimborso di FTX oltre il 100%](immagini/fallimenti-piattaforme/09.png)

Il rimborso usa tutto il credito (non può usarne più del 100%) e la plusvalenza è la differenza fra il
valore ricevuto e il costo di carico: 2.075 - 300 = 1.775 €. Un rimborso superiore al credito non richiede
nulla di particolare.

## Caso 3: Voyager, restituzione in natura e chiusura {#caso-3-voyager}

Su Voyager c'erano 2 ETH comprati per 4.600 €.

### Restituzione in natura {#in-natura}

La prima tranche, il 35% del credito, è stata restituita nella stessa moneta: 0,7 ETH arrivati su Coinbase. Scegliendo quel deposito compare la
casella **È la stessa moneta restituita**. Con la spunta il rimborso è trattato come un giroconto invece che come un realizzo:

![Una restituzione nella stessa moneta](immagini/fallimenti-piattaforme/10.png)

Il costo di carico del credito consumato (1.610 €, il 35% di 4.600) passa agli ETH ricevuti e la plusvalenza
è zero.

La casella compare solo per la stessa moneta che era bloccata, e solo se il credito è di una moneta sola (niente altre monete né credito in
euro): con più parti il rimborso si dividerebbe fra tutte. Per una posizione restituita nella stessa quantità, come un conto Custody, la via è
lasciarla fuori dal blocco (vedi [La restituzione del conto Custody](#custody)).

### Chiusura della procedura {#chiusura}

Quando non aspetti altri rimborsi, si preme **Chiudi**. La data proposta è un minuto dopo l'ultimo movimento della procedura, e si può
cambiare. Nell'esempio si chiude alla fine del 2023. La finestra dice che cosa esce senza valore e quale costo si perde:

![La chiusura di Voyager](immagini/fallimenti-piattaforme/11.png)

Alla chiusura il credito non rimborsato (qui 1,3 *VOYAGER.CREDITO.ETH*, con 2.990 € di costo) e l'eventuale
credito in euro rimasto escono senza valore e **senza minusvalenza**. Dalla data della chiusura il credito non compare
più nel quadro W/RW né in *Giacenze a data*.

### Un rimborso arrivato dopo la chiusura {#dopo-la-chiusura}

Qualche mese dopo la chiusura Voyager paga un altro 5% del credito: 300 USDC su Coinbase. Si registra come gli altri rimborsi, e a destra la
finestra avvisa che la chiusura si sposta:

![Il rimborso dopo la chiusura](immagini/fallimenti-piattaforme/13.png)

Il rimborso usa il credito che c'era prima della chiusura: escono 0,1 token con il loro costo di 230 €, e la plusvalenza è
278 - 230 = 48 €. La chiusura viene tolta e rifatta subito dopo il rimborso, con quello che resta del credito (qui 1,2 token). Se non resta
più nulla, la procedura risulta con il credito finito invece che chiusa.

## Il credito in euro {#credito-in-euro}

Gli euro rimasti sulla piattaforma sono una parte del credito come le monete (*CELSIUS.CREDITO.EUR*) e ogni
rimborso li consuma nella stessa proporzione. Restano però FIAT: la loro quota del rimborso compra la moneta
ricevuta, al suo valore, oppure è uno scambio fra valute se arrivano euro. La differenza fra quanto riceve il
credito in euro e il credito che consuma **non è una plusvalenza o minusvalenza su cripto-attività**, e la finestra di
ogni rimborso lo ricorda.

Per chi vuole conoscerla, la vista **Parte in euro** la mostra rimborso per rimborso. Nel caso 1 di Celsius:

![La parte in euro di Celsius](immagini/fallimenti-piattaforme/18.png)

- la prima tranche usa il 96,0833% dei 7.000 € di credito in euro, cioè 6.725,83 €, e il credito in euro
  riceve 3.009,99 € di monete: −3.715,84 €.
- la seconda usa gli ultimi 274,17 € e riceve 200,39 €: −73,78 €.
- alla chiusura il credito in euro rimasto uscirebbe senza valore, e la tabella lo mostrerebbe con tutto il suo
  importo come differenza.

Il programma non riporta queste differenze in nessun quadro.

## Correggere i dati {#correggere-i-dati}

**Correggi i dati** cambia il credito ammesso in dollari e il recupero atteso di una procedura già creata, per esempio quando arriva la
comunicazione con il credito definitivo:

![I dati di Celsius](immagini/fallimenti-piattaforme/20.png)

- **Il credito in dollari** cambia quanto vale il credito nel W/RW e in *Giacenze a data*. Le plusvalenze e i rimborsi già registrati restano
  uguali.
- **Il recupero atteso** vale per i rimborsi che registrerai da adesso.

Se i dati di una procedura si perdono, per esempio con un backup di una versione vecchia, la pagina lo dice e li ricava dai movimenti. Il credito in
dollari dai movimenti non si può sapere, e si riscrive da qui.

## Annullare un'operazione {#annullare}

**Annulla l'ultimo** toglie l'ultimo rimborso della procedura. Se la procedura è chiusa si toglie prima la chiusura, con **Riapri**. Si può
ripetere per tornare indietro un rimborso alla volta. La conferma dice come cambia la plusvalenza:

![La conferma prima di togliere la chiusura](immagini/fallimenti-piattaforme/15.png)

- I depositi importati che erano stati abbinati al rimborso tornano da classificare, pronti per una nuova
  registrazione.
- Dopo uno [spostamento della chiusura](#dopo-la-chiusura), annullando si toglie prima la nuova chiusura e
  poi il rimborso: la chiusura originale non torna e va rifatta con *Chiudi*.
- Quando resta solo il blocco, la procedura si toglie con **Elimina**, che toglie tutti i suoi movimenti e i dati del piano.

Tutto diventa definitivo quando si salva. Fino ad allora *Annulla* nella striscia, o nel menu a sinistra, rimette i movimenti e anche i dati
della procedura.

## Il valore del credito nel quadro W/RW e in Giacenze a data {#valore-del-credito}

Finché il token credito è in giacenza compare nel quadro W/RW e in *Giacenze a data*. In *Giacenze a data* al
31/12/2023 dell'esempio:

![I token credito in Giacenze a data al 31/12/2023](immagini/fallimenti-piattaforme/16.png)

Il valore si sceglie nella vista **Come si calcola**. Accanto a ogni scelta c'è il valore di tutti i crediti a fine anno, degli euro compresi:

![Le due scelte, con i numeri di ognuna](immagini/fallimenti-piattaforme/17.png)

- **Quello che manca da rimborsare** (la scelta di partenza): il credito ammesso in dollari meno i rimborsi già pagati, al cambio del giorno,
  diviso fra le monete in proporzione al loro valore alla data della domanda. Nell'esempio, a fine 2023 gli 0,8 *CELSIUS.CREDITO.BTC* valgono
  14.093,20 €.
- **Il prezzo della moneta che avevi**: il prezzo di mercato della moneta che era depositata, che può essere molto diverso dal credito.
- **Il costo di carico**: il costo di carico trasferito al credito.

Nell'esempio, i crediti in cripto a fine 2023 valgono 26.503,73 € con la prima scelta e 39.890 € con la terza. I 33.503,73 € e i
46.890 € della pagina comprendono anche i 7.000 € del credito in euro.

La scelta non cambia plusvalenze e minusvalenze. Dopo un cambio, un quadro W/RW o una tabella di *Giacenze a data* già calcolati mostrano
l'avviso di ricalcolo. Negli anni in cui c'è un credito la scelta compare fra le opzioni stampate in fondo al quadro e
nell'[archivio delle dichiarazioni](opzioni-calcolo-rw.html#archivio-delle-dichiarazioni).

Una restituzione in natura continua il periodo di detenzione del credito: con i metodi a media ponderata
del quadro W/RW il valore iniziale delle monete restituite viene dal valore del credito a inizio anno, quindi
dipende anche dalla scelta.

## Rimborsi come scambi ordinari fra cripto-attività {#rimborsi-come-permuta}

Di default ogni rimborso è un realizzo: il credito consumato esce al suo costo di carico e la moneta ricevuta
entra al valore di mercato, con la plusvalenza o la minusvalenza della differenza. Nella vista **Come si calcola** la scelta
**È uno scambio fra cripto** cambia questo trattamento, per tutti i rimborsi già registrati e per quelli futuri. Prima di sceglierla vedi accanto la
plusvalenza di ogni anno che cambia. Il rimborso diventa uno scambio come gli altri e lo decidono le regole del programma:

- se il credito e la moneta ricevuta hanno le **medesime caratteristiche e funzioni**, per esempio il credito di
  un BTC rimborsato in ETH, non c'è plusvalenza e il costo di carico del credito consumato passa alla moneta
  ricevuta. La plusvalenza si realizza quando si vende la moneta ricevuta.
- se hanno **caratteristiche diverse**, per esempio il credito di una stablecoin E-Money rimborsato in ETH, lo
  scambio è un realizzo come al solito.
- restano valide le opzioni sugli scambi in *Opzioni – Opzioni di calcolo*: con *Ogni scambio fra cripto genera plusvalenza*
  ogni rimborso realizza, e prima del 2023 vale la scelta sugli scambi di quegli anni.

Il tipo del credito è quello della **moneta che era depositata**, al giorno del rimborso: il credito di USDC
è E-Money dalla data in cui lo è USDC, anche se il nome *CELSIUS.CREDITO.USDC* non compare nell'elenco delle
monete E-Money.

Con questa scelta cambia solo il trattamento fiscale del rimborso. Restano uguali:

- **il blocco** alla data della domanda e la **restituzione in natura**, che non generano mai plusvalenze.
- **la quantità di credito consumata**, che dipende sempre dalla percentuale pagata e dal recupero atteso.
- **un rimborso oltre il credito**, che è tutto plusvalenza, e i rimborsi in euro o in un'altra valuta.
- **la chiusura**: il credito non rimborsato esce senza minusvalenza, quindi la parte di costo non passata alle
  monete ricevute dai rimborsi non viene dedotta in nessun caso.

La finestra di ogni rimborso dice quanto costo passa alle monete e quanto si realizza. Quando si usa questa scelta e
nell'anno c'è almeno un rimborso, la scelta compare fra le opzioni
stampate in fondo ai quadri RT e W/RW e nell'archivio delle dichiarazioni. Nel quadro W/RW conta per i metodi a
media ponderata che chiudono il rigo agli scambi rilevanti: un rimborso senza plusvalenza non lo chiude.

## Limiti e cose da sapere {#limiti}

- **Il nome del token credito è solo un'etichetta**: il programma riconosce i token credito dalle righe del
  blocco. Due monete con lo stesso simbolo su reti diverse diventano per esempio *CELSIUS.CREDITO.USDC* e
  *CELSIUS.CREDITO.USDC-2*.
- **I rimborsi vanno registrati in ordine di data**: un rimborso non può essere precedente all'ultimo già registrato.
- **Più valute FIAT sulla piattaforma**: ogni valuta ha il suo credito in valuta (*CELSIUS.CREDITO.EUR*,
  *CELSIUS.CREDITO.USD*), con il valore in euro alla data della domanda. Un credito in valuta vale la sua
  valuta: l'euro alla pari, le altre al cambio del giorno, con ogni scelta del
  [valore del credito](#valore-del-credito). Nella parte FIAT del quadro W/RW resta la valuta che era sulla
  piattaforma.
- **Trasla Orario** non sposta i movimenti di una procedura.
- **Movimenti della piattaforma dopo la data della domanda**: dopo il blocco la piattaforma ha giacenza zero,
  quindi un movimento successivo (per esempio un interesse accreditato dopo la domanda) dà una giacenza
  negativa da sistemare.
