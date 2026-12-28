---
layout: default
title: Token scam
---

# Token scam

- [I token segnati](#token-segnati)
- [Dire che un token non è SCAM](#non-e-scam)
- [Eliminare i movimenti](#eliminare)
- [I token che forse sono SCAM](#forse-scam)
- [Domande frequenti](#domande)

> Gli screenshot di questo manuale usano **dati inventati**.

Sulle blockchain chiunque può mandare un token a un indirizzo che non è suo. Molti di questi token servono a portare chi li riceve su un sito
pericoloso, o a confondersi con un token vero. Il programma li chiama **SCAM**: li tiene nell'archivio, ma non ne cerca il prezzo e non li conta
fra i movimenti da classificare.

La pagina è in *Analisi – Token scam*. Un token si segna anche da *Depositi e prelievi*, da *Giacenze a data* e dal menu del tasto destro dei
movimenti, e qualcuno lo segna da solo il programma quando scarica un wallet, solo se è certo.

## I token segnati {#token-segnati}

Quattro riquadri in alto filtrano l'elenco:

| Riquadro | Che cosa contiene |
|---|---|
| **Segnati** | Tutti i token segnati come SCAM che hanno ancora dei movimenti. |
| **Solo ricevuti** | Quelli arrivati da soli, senza un pagamento e senza un valore. |
| **Comprati o con un valore** | Quelli scambiati con una moneta vera, o con un valore scritto in un movimento. Vanno guardati prima di toglierli. |
| **Forse SCAM** | Quelli non segnati che potrebbero esserlo ([più sotto](#forse-scam)). |

![I token segnati, con quello scelto a destra](immagini/token-scam/01.png)

La colonna **Che cosa si vede** dice quello che si ricava dal nome e dai movimenti:

| Che cosa leggi | Che cosa vuol dire |
|---|---|
| **L'hai comprato**, **L'hai venduto** | C'è uno scambio con una moneta vera, o con degli euro. |
| **Ha un valore** | Un movimento ha un valore in euro. Di solito un token SCAM non ha prezzo. |
| **Imita USDC** | Il nome sembra quello di un token conosciuto. Una lettera è di un altro alfabeto, o l'indirizzo non è quello vero. |
| **Link nel nome** | Il nome contiene l'indirizzo di un sito. Il programma non lo apre mai. |
| **Nome da esca** | Il nome invita a ritirare un premio. |
| **Mai entrato** | Il token risulta uscito dal wallet senza essere mai entrato. Chi lo manda finge un trasferimento. |
| **Solo ricevuto** | È arrivato da solo, e non ha un prezzo. |

Degli NFT dello stesso contratto c'è una riga sola, con il numero dei pezzi. Un token senza indirizzo, per esempio su un exchange, non
ha una rete: il segno vale solo per i movimenti che ci sono già su quel wallet.

A destra ci sono i dati del token scelto e il pulsante *Vedi in rete*, che apre la sua pagina nell'explorer della blockchain. Sotto l'elenco ci
sono i suoi movimenti, con il menu del tasto destro.

## Dire che un token non è SCAM {#non-e-scam}

**Non è SCAM** toglie il segno. I depositi e i prelievi di quel token tornano da classificare, e il programma ne cerca il prezzo.

- **Vale subito**, senza il *Salva*. Fa eccezione un token senza indirizzo, per esempio di un exchange: il cambio resta solo se salvi i movimenti. Per tornare indietro c'è *Rimetti com'era* nella striscia in alto.
- Se avevi dato tu un nome al token, torna quello.

## Eliminare i movimenti {#eliminare}

Un token SCAM si può lasciare dov'è: non cambia niente. Se preferisci toglierlo dall'archivio, a destra leggi prima che cosa cambia. Il
programma fa una prova vera: toglie i movimenti, rifà i calcoli, legge i numeri e rimette tutto com'era.

Per toglierne molti insieme, scegli il riquadro **Solo ricevuti** e premi *Scegli tutti*. Con Ctrl o Maiusc scegli solo quelli che vuoi.

![Più token scelti insieme, con quello che cambia eliminandoli](immagini/token-scam/02.png)

**Uno scambio con una moneta vera resta fuori.** Se hai pagato un token 0,05 ETH, eliminando anche quello scambio gli 0,05 ETH tornerebbero nella
giacenza, che non sarebbe più quella vera. Per toglierlo lo stesso c'è la casella *Elimina anche lo scambio*, spenta finché non la accendi tu.

Quando togli l'unico movimento a cui è collegata una commissione, compare la casella *Elimina anche la commissione collegata*. Anche questa è
spenta: il costo di rete l'hai pagato davvero.

**Fino al Salva si può annullare**, dalla striscia in alto o dal menu a sinistra. Se dopo riscarichi il wallet da capo i movimenti tornano, già
segnati come SCAM.

## I token che forse sono SCAM {#forse-scam}

Il riquadro **Forse SCAM** elenca i token non segnati che hanno solo depositi e prelievi da classificare, senza un prezzo. Restano fuori quelli
che il programma conosce: i token nell'elenco di CoinGecko e gli E-Money Token.

![Un token che imita USDT](immagini/token-scam/03.png)

- **Segna come SCAM** vale subito, e anche per i movimenti che importerai. Per un token senza indirizzo resta solo se salvi i movimenti, e quelli che
  importerai non avranno il segno.
- **È un token vero** lo toglie da questo elenco. I suoi movimenti restano da classificare.
- **Controlla tutti** chiede a GoPlusLabs se i token sono segnalati. Manda solo l'indirizzo del token e la rete, mai quello del tuo wallet. Ci
  vogliono circa quattro secondi per token. Quelli segnalati vengono scelti nell'elenco, e a segnarli sei tu. Se di
  qualche token GoPlusLabs non sa niente, la pagina dice di quanti ha avuto una risposta.

## Domande frequenti {#domande}

**Un token segnato conta nel W/RW o nelle plusvalenze?**
Non ha un prezzo, quindi non aggiunge un valore. Uno scambio con una moneta vera resta uno scambio, e segue le regole di tutti gli altri.

**Perché un token non segnato non è in Forse SCAM?**
Perché ha un prezzo, un movimento già classificato, oppure ne hai già detto che è vero.

**Ho segnato un token per errore e ho anche salvato.**
Il segno si toglie sempre da qui, con *Non è SCAM*. Se hai eliminato i movimenti e salvato, si riprendono da un
[backup](pulizie-backup.html#ripristinare) o riscaricando il wallet da capo.
