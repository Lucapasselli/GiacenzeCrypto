---
layout: default
title: Situazione import
---

# Situazione import

- [A cosa serve](#a-cosa-serve)
- [Dove si trova](#dove-si-trova)
- [Gli anni](#anni)
- [L'elenco dei wallet](#elenco)
- [Che cosa vuol dire lo stato](#stato)
- [Il wallet scelto](#wallet-scelto)
- [Mese per mese e documenti](#mese-per-mese)
- [Aggiornare un wallet](#aggiornare)
- [Non aspetto altri movimenti](#non-aspetto)
- [Letto il: quando il programma lo sa](#letto)
- [Prima di preparare una dichiarazione](#prima-della-dichiarazione)
- [Domande frequenti](#domande)

## A cosa serve {#a-cosa-serve}

La scheda risponde a una domanda: **fino a che giorno arrivano i movimenti di ogni exchange e di ogni wallet?** È la prima cosa da
sapere prima di preparare una dichiarazione, perché un file scaricato a metà anno lascia fuori tutto quello che è successo dopo, e
nessun errore lo segnala.

Per ogni wallet dice quanti movimenti ci sono mese per mese, da dove sono arrivati, quando si fermano e che cosa c'era ancora dentro
in quel momento.

Il programma **non può sapere se manca davvero qualcosa**. Un wallet può fermarsi perché non l'hai più usato. La scheda mette insieme
i fatti che servono per capirlo, e da sola non cambia nessun movimento.

> Gli screenshot di questo manuale usano **dati inventati**.

## Dove si trova {#dove-si-trova}

Nella scheda **Analisi Crypto – Situazione Import Crypto**. Il pulsante **Guida** in alto a destra apre questo manuale.

![La scheda con tredici wallet e Coinbase selezionato](immagini/situazione-import/01.png)

- **In alto** ci sono i pulsanti per importare e un riquadro per ogni anno.
- **A sinistra** c'è l'elenco dei wallet e, sotto, tutti gli anni di quello selezionato oppure i suoi documenti.
- **A destra** c'è il wallet selezionato: fin dove arriva, che cosa dicono i movimenti e con che cosa si aggiorna.

## Gli anni {#anni}

Ogni riquadro mostra quanti movimenti ha l'anno, su quanti wallet, e quanti wallet **si fermano**. La scheda si apre sull'ultimo anno
chiuso. Con un clic su un riquadro si passa a un altro anno, e lo stato di ogni wallet viene riscritto per quell'anno.

I wallet nati dopo l'anno scelto non compaiono: non hanno niente da dire su quell'anno.

## L'elenco dei wallet {#elenco}

| Colonna | Che cosa mostra |
|---|---|
| **Exchange o wallet** | Il nome dell'exchange. Per un indirizzo della blockchain il nome del suo gruppo wallet e la rete. L'indirizzo intero si legge passandoci sopra. |
| **Arriva da** | *CSV*, *API*, *Blockchain* o *A mano*. *Non registrato* vuol dire che i movimenti sono stati importati quando il programma non conservava ancora i documenti di origine. |
| **Mese per mese** | I dodici mesi dell'anno. Una casella piena ha dei movimenti, più è piena e più sono. Una casella vuota non ne ha. |
| **Nel (anno)** | Quanti movimenti ha l'anno. |
| **Primo** e **Ultimo** | Le date del primo e dell'ultimo movimento di tutto lo storico. |
| **Stato** | Fin dove si legge il wallet, visto dall'anno scelto. |

In cima ci sono i wallet che si fermano, poi quelli aggiornati, poi quelli chiusi. I pulsanti sopra l'elenco mostrano un gruppo solo.
*Cerca un wallet* trova anche un pezzo di indirizzo. Su una finestra stretta qualche colonna si nasconde: le stesse informazioni si
leggono a destra.

## Che cosa vuol dire lo stato {#stato}

| Stato | Gruppo | Che cosa vuol dire |
|---|---|---|
| **Prosegue nel 2026** | Aggiornati | Ci sono movimenti anche dopo l'anno scelto. |
| **Letto il 30/08/2026** | Aggiornati | Non ci sono movimenti dopo l'anno, ma uno scarico successivo è arrivato in fondo e non ne ha trovati. |
| **Si ferma ad agosto** | Si fermano | Dopo quel mese non c'è nessun movimento, e nel wallet c'era ancora qualcosa. |
| **Svuotato** | Chiusi | Dopo l'ultimo movimento non resta nessuna moneta, o restano solo arrotondamenti. |
| **Chiuso** | Chiusi | Hai segnato *Non aspetto altri movimenti*. |

Per l'**anno in corso** gli stati sono *Arriva a dicembre*, se l'ultimo movimento è degli ultimi 45 giorni, e *Fermo da 4 mesi* se è
più vecchio. Anche qui uno scarico completo degli ultimi 45 giorni vale come aggiornamento.

Un wallet che si è fermato in un anno precedente con qualcosa dentro continua a comparire fra quelli che si fermano, per esempio *Si
ferma a giugno 2024*, finché non lo aggiorni o non lo segni.

Un arrotondamento è una quantità che vale meno della soglia dei microsaldi di [Giacenze a data](giacenze-a-data.html). I token
segnati come SCAM non contano. Un token senza prezzo invece conta, perché non si sa quanto vale.

## Il wallet scelto {#wallet-scelto}

A destra trovi lo stato, il primo e l'ultimo movimento e i totali. Se il wallet si ferma, un avviso dice da quando e quali monete
c'erano ancora in quel momento, prima quelle che valevano di più.

**Che cosa dicono i movimenti** riporta quello che si vede nell'archivio:

- se il wallet prosegue dopo l'anno, e con quanti movimenti
- se l'ultimo movimento viene da un file, quale e quando è stato importato. Se il file era di metà anno, il resto dell'anno non c'è
- se in mezzo c'è un periodo di almeno tre mesi senza movimenti. Compare solo per i wallet con molti movimenti, dove un vuoto si nota
- se i documenti di origine non sono registrati

**Da dove arrivano** conta i movimenti per ogni strada d'ingresso, quando sono più di una. *Generati dal programma* sono le righe che
nascono da una classificazione, per esempio uno scambio differito.

**Vedi i movimenti** apre *Transazioni Crypto* con tutti i movimenti di quel wallet. Il pulsante *Azzera tutti*, accanto ai filtri attivi, riporta tutto com'era,
comprese le date in alto.

## Mese per mese e documenti {#mese-per-mese}

Sotto l'elenco, **Mese per mese** mostra tutti gli anni del wallet, con il numero dei movimenti in ogni casella. Con un clic su un mese
si aprono i suoi movimenti in *Transazioni Crypto*. Un clic sul totale a destra apre tutto l'anno.

**Documenti** elenca i file e gli scarichi da cui sono arrivati i movimenti. *Dal* e *Al* sono le date del primo e dell'ultimo
movimento di quel wallet nel documento, quindi dicono che periodo ha coperto davvero. Con un doppio clic il documento si apre.

![I documenti di origine di Binance](immagini/situazione-import/02.png)

## Aggiornare un wallet {#aggiornare}

Il pulsante grande cambia con il wallet e apre la finestra giusta, già posizionata:

| Pulsante | Quando | Che cosa apre |
|---|---|---|
| **Scarica i nuovi movimenti** | L'exchange ha una chiave API | *Exchange API*, con l'exchange selezionato. Poi si preme *Aggiorna Selezionati*. |
| **Scarica dalla blockchain** | È un indirizzo di una rete | *Gestione Portafogli*, con il wallet selezionato. Poi si preme *Scarica*. |
| **Aggiungi un movimento** | I movimenti sono scritti a mano | Un movimento nuovo, con il wallet già scritto. |
| **Carica un CSV** | In tutti gli altri casi | *Carica CSV*, con l'exchange già scelto se il programma ha il suo formato. |

I pulsanti in alto aprono le stesse finestre senza scegliere un wallet. Quali file scaricare da ogni exchange, e in che ordine
importarli, è spiegato in [Particolarità degli import per exchange](particolarita-exchange.html).

## Non aspetto altri movimenti {#non-aspetto}

Se un wallet si ferma perché non lo usi più, spunta **Non aspetto altri movimenti**. Passa fra i chiusi e non viene più contato fra
quelli che si fermano. Il segno si toglie allo stesso modo.

Vale solo per questa scheda. I movimenti, le giacenze e i calcoli non cambiano, e il wallet resta nei quadri della dichiarazione se
c'è ancora qualcosa dentro.

## Letto il: quando il programma lo sa {#letto}

Dalla versione 1.0.68 il programma ricorda quando uno scarico è **arrivato in fondo**, anche se non ha trovato niente di nuovo. Così un
wallet fermo da mesi ma controllato ieri non sembra da controllare.

- Vale per gli scarichi da **API** e dalla **blockchain**. Un file CSV non dice fin dove arriva, quindi per i CSV non c'è.
- Per gli scarichi fatti con le versioni precedenti la data non si conosce: basta rifarne uno.
- Se lo scarico ha trovato dei movimenti, la data vale **dopo che li hai salvati**. Con *Annulla* si perde anche lei.
- Se poi cancelli gli ultimi movimenti del wallet, la data non vale più.
- Uno scarico **incompleto** non la scrive. Succede con un errore, un'interruzione o una causale sconosciuta, e anche quando l'exchange
  non dà più i movimenti così vecchi. Per Binance e OKX può capitare se l'ultimo movimento è molto indietro nel tempo.

## Prima di preparare una dichiarazione {#prima-della-dichiarazione}

1. Scegli l'anno da dichiarare e premi **Si fermano**.
2. Per ogni wallet guarda quando si ferma e che cosa c'era ancora dentro.
3. Se l'hai usato anche dopo, aggiornalo con il pulsante a destra.
4. Se non l'hai più usato, spunta *Non aspetto altri movimenti*.
5. Guarda anche i mesi vuoti in mezzo: un file saltato si vede lì.

Quando il riquadro dell'anno dice *Nessuno si ferma*, ogni wallet arriva oltre la fine dell'anno, è vuoto o l'hai chiuso tu. Non è una
garanzia che non manchi niente, per esempio un wallet mai importato qui non può comparire.

## Domande frequenti {#domande}

**Un wallet si ferma, ma ha ancora monete e non l'ho più toccato. È un errore?**
No. È il caso di chi tiene le monete ferme. Se è un indirizzo della blockchain basta uno scarico, e lo stato diventa *Letto il* con la
data di quel giorno. Altrimenti spunta *Non aspetto altri movimenti*.

**Il wallet è vuoto, ma il programma dice che c'è ancora qualcosa.**
Di solito manca un'uscita, per esempio il prelievo finale. È proprio il caso in cui conviene riscaricare i movimenti.

**Dice «Svuotato», ma dentro ho ancora delle monete.**
Il saldo si ricava dai movimenti dell'archivio. Se non resta niente ma il wallet non è vuoto, manca un'entrata. Controlla anche
[Verifica saldi negativi](verifica-saldi-negativi.html).

**Lo stesso indirizzo compare più volte.**
C'è una riga per ogni rete, perché i movimenti di ogni rete si scaricano a parte.

**Il numero dei movimenti è diverso da quello di Transazioni Crypto.**
*Transazioni Crypto* mostra solo il periodo scritto in alto a destra e rispetta i filtri attivi. Questa scheda conta tutto l'archivio.
