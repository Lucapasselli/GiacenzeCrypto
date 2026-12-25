---
layout: default
title: Verifica saldi negativi
---

# Verifica saldi negativi

- [A cosa serve](#a-cosa-serve)
- [Dove si trova](#dove-si-trova)
- [L'elenco dei token](#elenco)
- [Arrotondamenti e token SCAM](#nascosti)
- [Il token scelto](#token-scelto)
- [Che cosa dicono i movimenti](#indizi)
- [Correggere](#correggere)
- [Gli scambi delle pool interne](#scambi-pool)
- [Le cause più comuni](#cause)
- [Domande frequenti](#domande)

## A cosa serve {#a-cosa-serve}

Un **saldo negativo** è un token di cui un conto ha speso, almeno una volta, più di quanto aveva ricevuto. Nella realtà non può
succedere, quindi nell'archivio manca qualcosa: di solito un'entrata mai importata, un rendimento non registrato, un giroconto o un
movimento con la data sbagliata.

La scheda elenca questi casi in tutto lo storico, dice **quanto manca** e **quando** il saldo va sotto zero, e mostra i movimenti di
quel token. Da sola non cambia niente: classificazioni e correzioni le decidi tu.

Il controllo guarda ogni **conto** per conto suo, cioè l'exchange o il wallet con il suo sotto-wallet (per esempio *Binance* e il
conto *Earn* di Binance sono due conti). È una cosa diversa dalla *parte del LIFO mancante*, l'altra voce del pulsante *Errori*, che
guarda il costo di carico e ragiona per gruppo wallet.

> Gli screenshot di questo manuale usano **dati inventati**.

## Dove si trova {#dove-si-trova}

Nella scheda **Analisi Crypto – Verifica Saldi Negativi**. Ci si arriva anche dal pulsante *Errori*, voce *Giacenze negative*. Il
pulsante **Guida** in alto a destra apre questo manuale.

![La scheda con sei token e il SOL selezionato](immagini/verifica-saldi-negativi/01.png)

- **In alto** ci sono i filtri e i totali: quanti token sono ancora sotto zero e quanto vale, circa, quello che manca.
- **A sinistra** l'elenco dei token e, sotto, i movimenti di quello selezionato.
- **A destra** il token selezionato: quanto manca, che cosa è successo, i pulsanti per correggere e quello che dicono i movimenti.

L'elenco si aggiorna da solo ogni volta che i movimenti cambiano.

## L'elenco dei token {#elenco}

| Colonna | Che cosa mostra |
|---|---|
| **Token** | il nome del token |
| **Wallet** | l'exchange. Per un indirizzo on-chain il nome del suo gruppo wallet |
| **Conto** | il sotto-wallet. Per un indirizzo on-chain l'indirizzo accorciato: passandoci sopra si legge intero |
| **Al minimo** | il saldo più basso toccato, cioè quanto manca |
| **Circa** | quanto vale quello che manca, al prezzo del movimento che porta sotto zero. *n.d.* se quel movimento non ha un valore |
| **Sotto zero dal** | il giorno del primo movimento che porta sotto zero |
| **Oggi** | *Ancora sotto zero* se il saldo è negativo anche dopo l'ultimo movimento, *Rientrato* se è tornato a zero o sopra |

Prima vengono i token ancora sotto zero, dal valore più alto, poi quelli rientrati. I pulsanti *Tutti*, *Ancora sotto zero* e
*Rientrati* mostrano gli uni o gli altri. Su una finestra stretta alcune colonne spariscono, e si leggono a destra.

## Arrotondamenti e token SCAM {#nascosti}

Due gruppi di token non si vedono subito, ma il loro numero sta sul pulsante che li mostra:

- **Infinitesimi**: quello che manca è un arrotondamento, perché vale meno della soglia dei
  [microsaldi](giacenze-a-data.html#microsaldi) di *Giacenze a data* (10 centesimi, se non l'hai cambiata). Un token **senza un
  valore** in euro si nasconde solo se manca meno di un milionesimo, perché altrimenti non si sa quanto vale.
- **SCAM**: i token segnati come SCAM.

Il conteggio delle *Giacenze negative* nel pulsante *Errori* comprende gli arrotondamenti, e non i token SCAM. Può quindi essere più
alto del numero di token che vedi qui.

## Il token scelto {#token-scelto}

Selezionando un token, a sinistra compaiono i suoi movimenti in quel conto, con il **saldo dopo** ognuno. La riga selezionata è già
quella che porta il saldo sotto zero. *Solo sotto zero* lascia i soli movimenti con il saldo negativo. Passando sopra il saldo si
legge quanto token c'era, dopo quel movimento, in tutto il wallet, nel gruppo wallet e in tutto l'archivio. Con il tasto destro si
apre il menu dei movimenti, lo stesso di *Transazioni Crypto*.

A destra, sotto quanto manca, c'è scritto quando il saldo va sotto zero, con quale movimento, quanto token c'era e quanto ne è uscito.

Se i movimenti sono più di due c'è anche il **grafico del saldo**: una colonna per movimento, fino a otto prima e sei dopo quello che
porta sotto zero, in rosso quando il saldo è negativo. Passandoci sopra si legge il movimento, e con un clic lo si seleziona nella
tabella.

## Che cosa dicono i movimenti {#indizi}

Il riquadro in basso a destra riporta quello che si vede nell'archivio. Sono solo fatti: il programma non propone una classificazione.

| Che cosa si legge | Che cosa vuol dire |
|---|---|
| **Torna sopra zero dopo 4 minuti** | dopo l'uscita c'è un'entrata che riporta il saldo a zero o sopra. Se arriva entro un giorno, l'uscita è probabilmente registrata prima dell'entrata |
| **In questo conto ci sono solo giroconti** | nel conto il token è solo entrato e uscito da altri conti tuoi, e ne è uscito più di quanto ne era entrato. La differenza non ha un movimento suo |
| **Un altro conto dello stesso wallet ne aveva** | in quel momento un altro sotto-wallet dello stesso exchange aveva di quel token, con la quantità |
| **Un altro wallet ne aveva** | lo stesso, per gli altri wallet. Si vede solo se non c'è altro da dire |
| **È una pool interna dell'exchange** | il conto è quello di una pool, come il Liquid Swap di Binance |
| **Nessun altro wallet ne aveva** | in quel momento nell'archivio non c'era altro di quel token |

Un'uscita registrata prima dell'entrata:

![Il caso di un token rientrato dopo quattro minuti](immagini/verifica-saldi-negativi/02.png)

Il token era in un altro conto dello stesso exchange:

![Il caso di un token che era in un altro conto dello stesso exchange](immagini/verifica-saldi-negativi/03.png)

## Correggere {#correggere}

I pulsanti valgono per il **movimento selezionato** a sinistra. Quello blu cambia con il caso.

**Modifica il movimento** apre il movimento, per esempio per cambiarne la data. È il primo pulsante quando l'uscita è registrata prima
dell'entrata.

**Correggi la giacenza** crea un movimento che porta il saldo al valore che scrivi, nello stesso istante del movimento selezionato. È la
stessa funzione di *Giacenze a data*: le scelte e i loro effetti sono in [Correggere una giacenza](giacenze-a-data.html#rettifica). Se
prima di quel movimento il saldo era già andato sotto zero, il programma lo segnala, perché le correzioni seguono l'ordine del tempo.

**Scambi delle pool** compare per il conto di una pool interna e apre la finestra descritta [qui sotto](#scambi-pool):

![Il caso di una pool interna](immagini/verifica-saldi-negativi/04.png)

Se il programma non trova scambi da proporre lo dice: il token va sotto zero per un altro motivo, per esempio un versamento nella pool che
non è stato importato.

Se manca un movimento vero, per esempio un deposito mai importato, si importa il file o l'intervallo che manca, oppure si aggiunge il
movimento da *Transazioni Crypto*.

I movimenti cambiati vanno **salvati** da *Transazioni Crypto*, come ogni altra modifica.

## Gli scambi delle pool interne {#scambi-pool}

Una pool interna, come il Liquid Swap di Binance, restituisce le due monete in proporzioni diverse da quelle versate, perché nel frattempo
ne scambia una parte. Il file dell'exchange non lo riporta: il programma ricava lo scambio di ogni ritiro dalle quantità, e lo registra
solo se lo dici tu. La finestra è la stessa in due momenti: alla fine di un'importazione, con gli scambi già spuntati, e dal pulsante
*Scambi delle pool*, con le spunte da mettere.

![La finestra degli scambi delle pool interne](immagini/verifica-saldi-negativi/05.png)

- **L'elenco** ha una riga per scambio, con le monete cedute e ricevute e il valore in euro. *Rilevante* vuol dire che registrandolo si
  calcola la plusvalenza o la minusvalenza e la moneta ricevuta prende un nuovo costo di carico. *Non rilevante* che il costo di carico
  passa dalla moneta ceduta a quella ricevuta. Lo decidono la data, il tipo delle due monete e le *Opzioni di Calcolo*, come per ogni
  altro scambio. *Presentata* segna gli anni con una dichiarazione presentata.
- **Come nasce lo scambio scelto** mostra il conto della riga selezionata: quanto era stato versato per quel ritiro, quanto è stato ritirato
  e la differenza, che è lo scambio.
- **Registra** scrive solo gli scambi con la spunta. Sotto il pulsante c'è scritto se nella pool resta una moneta sotto zero.
- Dopo un'importazione, **Più tardi** non registra niente e la domanda torna alla prossima importazione dello stesso exchange. Lo stesso vale
  per gli scambi lasciati senza spunta. **Non registrare** non registra niente e non lo chiede più: quegli scambi si ritrovano solo con il
  pulsante *Scambi delle pool*.

Dalla scheda la finestra elenca in basso anche i ritiri da sistemare a mano, cioè quelli che il programma non sa ricostruire, con il motivo.

Come si ricavano gli scambi, con un esempio, è in [Binance](particolarita-exchange.html#binance).

## Le cause più comuni {#cause}

- **Un'entrata mai importata**: un deposito, un acquisto o un periodo che manca nei file caricati. Spesso il saldo resta sotto zero da
  quel giorno in poi.
- **Un rendimento non registrato**: da un conto di rendimento (Earn, staking, Dual Investment e simili) è tornato più token di quanto ne
  era partito, e la differenza non è registrata come ricompensa.
- **Un giroconto che manca**: il token era in un altro conto dello stesso exchange.
- **Due date nell'ordine sbagliato**: l'uscita è registrata qualche minuto prima dell'entrata, per esempio perché due file hanno fusi
  orari diversi.
- **Una pool interna**: la pool ha scambiato una parte delle monete, e lo scambio non è registrato.

## Domande frequenti {#domande}

**Un saldo rientrato va corretto?** Il saldo di oggi torna, ma per un periodo il conto risultava sotto zero. Se un 31 dicembre cade in
quel periodo, la giacenza di fine anno di quel conto è negativa.

**Perché il pulsante Errori ne conta di più?** Perché conta anche gli arrotondamenti, che qui sono nascosti: si vedono con
*Infinitesimi*.

**Ho corretto un token e ne resta un altro sotto zero nello stesso conto.** Ogni token ha la sua riga: si corregge uno per volta.

**Il valore della colonna Circa non è quello di oggi.** È calcolato con il prezzo del movimento che porta il saldo sotto zero, e serve solo a
capire da quale token cominciare.
