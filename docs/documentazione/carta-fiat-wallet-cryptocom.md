---
layout: default
title: Carta e Fiat Wallet Crypto.com
---

# Carta e Fiat Wallet Crypto.com

- [A cosa servono](#a-cosa-servono)
- [Caricare i file](#caricare)
- [Il conto del periodo](#conto)
- [I movimenti](#movimenti)
- [Per esercente, per categoria, per mese](#viste)
- [La giacenza media](#giacenza-media)
- [La giacenza iniziale](#giacenza-iniziale)
- [La carta](#carta)
- [Il Fiat Wallet](#fiat-wallet)
- [Gli avvisi](#avvisi)
- [Il rapporto PDF](#rapporto)
- [Domande frequenti](#domande)

## A cosa servono {#a-cosa-servono}

L'app Crypto.com ha due conti in euro. Nel menu stanno sotto *Carte*, ognuno con la sua pagina:

- **Fiat Wallet Crypto.com** è il conto con l'IBAN: ci arrivano i bonifici, e da lì si comprano le cripto e si ricarica la carta,
- **Carta Crypto.com** è la prepagata che ricarichi dal Fiat Wallet.

Le due pagine sono fatte allo stesso modo. Le loro righe **non sono movimenti in cripto**, quindi fra le *Transazioni* non ci sono.

> Gli screenshot di questo manuale usano **dati inventati**.

## Caricare i file {#caricare}

Le righe arrivano dai file che si esportano dall'app, uno per la carta e uno per il Fiat Wallet. I passaggi sono nel
[manuale con le schermate](export-import-csv.html#cryptocom-app).

Il pulsante **Carica un CSV** ne accetta anche più di uno insieme. Alla fine dice quante righe nuove sono entrate. Quelle che ci sono già non
si duplicano, quindi puoi caricare un file che si sovrappone a uno vecchio.

I tre file dell'app si somigliano. Se scegli quello sbagliato il programma se ne accorge, dice dove va caricato e chiede se saltarlo.

Gli stessi file si caricano anche da *Carica un file*: il programma li riconosce, e li trovi fra i file di Crypto.com con i nomi *Fiat Wallet dell'app* e *Carta dell'app*.

## Il conto del periodo {#conto}

![La pagina della carta con una spesa selezionata](immagini/carta-fiat-wallet-cryptocom/01.png)

In alto c'è il **periodo**, lo stesso di *Transazioni*: si cambia con le frecce o con il pulsante in mezzo. Vedi [Il periodo](finestra-principale.html#periodo).

Sotto, il conto si legge da sinistra a destra come una somma: il saldo di partenza, quello che è entrato, quello che è uscito, il saldo
finale. Nell'esempio 28,43 + 8.050,00 + 74,59 − 7.674,59 − 304,00 fa 174,43 euro.

I riquadri in mezzo sono anche **filtri**: con un clic l'elenco mostra solo quei movimenti, con un secondo clic li mostra di nuovo tutti.

## I movimenti {#movimenti}

L'elenco parte dal più recente. L'**importo** ha il segno: le entrate sono in verde con il più, le uscite hanno il meno. Il **saldo dopo** è quello
subito dopo il movimento, e se è sotto zero è rosso. L'ora è quella del file, cioè l'ora di Greenwich.

Il campo di ricerca trova un esercente o una parola, e accanto ai pulsanti si legge quanti movimenti restano e quanto fanno in tutto. Anche il titolo
di ogni colonna ha un filtro, con il tasto destro.

A destra c'è il movimento selezionato. Per una spesa si vedono la categoria e quanto hai speso lì nel periodo. Per una ricarica c'è la stessa riga
nell'altro conto.

## Per esercente, per categoria, per mese {#viste}

![I movimenti raggruppati per esercente](immagini/carta-fiat-wallet-cryptocom/02.png)

I pulsanti sopra l'elenco lo raggruppano. Sotto restano i movimenti del gruppo selezionato.

- **Per esercente**, solo per la carta: dal più caro. Un rimborso sta con le spese dello stesso esercente e le riduce. A destra c'è quanto hai speso lì
  negli altri anni.
- **Per categoria**, solo per la carta: le categorie sono quelle di [*Tutte le carte*](tutte-le-carte.html#classificare). Si cambiano con **Cambia categoria**, e la scelta vale per tutti i
  movimenti di quell'esercente, in entrambe le pagine.
- **Per mese**: entrate, uscite e saldo a fine mese. Ci sono anche i mesi senza movimenti.

## La giacenza media {#giacenza-media}

A destra il grafico mostra il saldo di ogni giorno. Passandoci sopra si legge la cifra, e con un clic si seleziona l'ultimo movimento fino a quel giorno.

La **giacenza media** è la somma dei saldi di tutti i giorni del periodo divisa per il numero dei giorni. Il saldo di ogni giorno può essere:

- quello **a fine giornata**, come nel W/RW e nell'ISEE,
- **il più alto del giorno**.

La scelta cambia solo la media di questa pagina, il suo grafico e il suo rapporto PDF.

I giorni contati sono tutti quelli del periodo. Per l'anno in corso ci sono anche quelli che devono ancora venire, con l'ultimo saldo che si conosce.

## La giacenza iniziale {#giacenza-iniziale}

Se il primo file non parte dall'apertura del conto, prima della prima riga poteva esserci già qualcosa. **Modifica**, sotto la giacenza media, permette di
scriverlo. L'importo si scrive per esempio *1234,56*, e si somma a tutti i saldi.

La giacenza iniziale del Fiat Wallet conta nel W/RW e nell'ISEE, quella della carta nell'ISEE.

Vale prima di un giorno preciso, quello della prima riga. Se poi carichi un file più vecchio quel giorno cambia, e l'importo di prima non è più vero:
la giacenza iniziale **torna a zero** e la pagina lo dice, con l'importo che avevi scritto.

## La carta {#carta}

Ogni ricarica della carta esce dal Fiat Wallet lo stesso giorno e con lo stesso importo. Se il programma trova la riga, a destra ci sono la sua ora e il pulsante
**Vedi nel Fiat Wallet**.

Il saldo al 31/12 della carta va nell'**ISEE**, in un rapporto 99 a parte. Vedi [La carta prepagata Crypto.com](isee.html#carta-prepagata).
Le spese non entrano nelle dichiarazioni.

## Il Fiat Wallet {#fiat-wallet}

![La pagina del Fiat Wallet con una ricarica selezionata](immagini/carta-fiat-wallet-cryptocom/04.png)

Accanto a che cos'è ogni movimento c'è il nome che gli dà Crypto.com. Da una ricarica si passa alla stessa riga nella carta.

Queste righe sono la parte in euro di Crypto.com nel **W/RW** e nell'**ISEE**, giacenza iniziale compresa.
Vedi [Liquidità presso intermediari esteri](opzioni-calcolo-rw.html#liquidita-presso-intermediari-esteri).

### I movimenti che il programma non conosce {#non-riconosciuti}

![La domanda su un movimento non riconosciuto](immagini/carta-fiat-wallet-cryptocom/05.png)

Il segno di un movimento del Fiat Wallet dipende dal suo tipo. Se Crypto.com ne aggiunge uno nuovo il programma non sa se è un'entrata o un'uscita, e lo
lascia fuori dal saldo e dal W/RW. Un avviso in alto dice quanti sono, e **Mostrali** li fa vedere.

Con **Entra** o **Esce** lo dici tu. La risposta vale per tutti i movimenti di quel tipo, anche per quelli che caricherai. Se cambi idea, il movimento selezionato ha
il pulsante per la scelta opposta e **Togli la scelta**.

## Gli avvisi {#avvisi}

![L'avviso di un saldo sotto zero](immagini/carta-fiat-wallet-cryptocom/03.png)

- **Il saldo va sotto zero**: a fine giornata il conto risulta negativo. Di solito mancano dei movimenti, per esempio un periodo mai scaricato, oppure c'era già
  qualcosa prima della prima riga. Per la carta il programma guarda anche il Fiat Wallet: se poco prima c'è una ricarica che nella carta manca, la indica.
- **Movimenti che il programma non conosce**: vedi [sopra](#non-riconosciuti).
- **Righe senza un importo in euro**: restano nell'elenco ma non si contano.
- **La giacenza iniziale è tornata a zero**: vedi [La giacenza iniziale](#giacenza-iniziale).

Dentro la giornata il saldo può andare sotto zero senza che manchi niente, perché un pagamento può essere registrato prima della sua ricarica.

## Il rapporto PDF {#rapporto}

**Rapporto PDF** prepara il conto del periodo con i totali e **tutti** i movimenti, qualunque filtro ci sia nella pagina, e lo apre. Il file sta fra quelli temporanei del
programma, che si cancellano da soli: per tenerlo salvalo dal programma con cui lo leggi.

## Domande frequenti {#domande}

**Perché il saldo della carta non è quello vero?** Quasi sempre manca un periodo. Confronta la data della prima riga, scritta sotto il titolo, con quella della prima
ricarica, e guarda *Per mese*: un mese vuoto fra due mesi pieni salta all'occhio.

**Il saldo del Fiat Wallet è sempre zero, è giusto?** Sì, se ricarichi la carta con tutto quello che arriva. A fine giornata non resta niente. Con *Il più alto del giorno*
si vede quanto è passato.

**Ho caricato un file nella pagina sbagliata.** Le righe si tolgono da *Opzioni*, *Pulizie*, scegliendo il periodo, e da lì si possono anche rimettere. Vedi
[Pulizie](pulizie-backup.html#righe-crypto-com).

**Le spese della carta riducono le plusvalenze?** No. La carta spende euro, e la vendita delle cripto è già avvenuta prima, fra le *Transazioni*.
