---
layout: default
title: Reti e chiavi
---

# Reti e chiavi

- [Le tue reti](#reti)
- [Quando una rete è da sistemare](#da-sistemare)
- [Scegliere chi legge una rete](#scegliere)
- [Le chiavi](#chiavi)
- [Le otto chiavi](#elenco-chiavi)
- [Domande frequenti](#domande)

> Gli screenshot di questo manuale usano **dati inventati**.

La pagina è in *Opzioni – Reti e chiavi*. Dice da dove il programma legge i movimenti dei tuoi wallet sulla blockchain, e tiene le chiavi che
alcuni servizi chiedono. Fino alla versione 1.0.67 erano due schede, *ApiKey* e *Preferenze Provider DeFi*.

Le chiavi degli **exchange** (Binance, OKX, Bitget) non stanno qui: sono nella finestra [Exchange API](export-import-csv.html#exchange-api).

## Le tue reti {#reti}

Quattro riquadri in alto scelgono che cosa si vede:

| Riquadro | Che cosa contiene |
|---|---|
| **Le tue reti** | Le blockchain su cui hai almeno un wallet, nei movimenti o in *Gestione portafogli*. |
| **Da sistemare** | Quelle fra le tue che adesso non si leggono. |
| **Tutte le reti** | Tutte quelle che il programma sa leggere. |
| **Chiavi** | I servizi che chiedono una chiave ([più sotto](#chiavi)). |

![Le reti dei wallet, con Ethereum scelta a destra](immagini/reti-e-chiavi/01.png)

Per ogni rete l'elenco dice quale servizio dà i movimenti (**Letta da**), se il servizio vuole una chiave e se va (**Chiave**), e chi ha deciso
il servizio (**Scelta**): *Automatica* se lo decide il programma, *Tua* se l'hai scelto tu.

## Quando una rete è da sistemare {#da-sistemare}

Una rete è da sistemare quando il suo servizio vuole una chiave che manca o che è stata rifiutata. Finché resta così, i movimenti nuovi di quei
wallet non arrivano. Quelli già importati non cambiano.

![Solana senza la chiave Helius](immagini/reti-e-chiavi/02.png)

Il pulsante a destra porta alla chiave da aggiungere o da cambiare. Per quasi tutte le reti c'è anche un'altra strada: togliere la chiave che non
va e lasciare che il programma legga i nodi pubblici, che non ne chiedono.

## Scegliere chi legge una rete {#scegliere}

Con **Automatica** il programma usa il servizio migliore fra quelli disponibili, e lo cambia da solo quando aggiungi o togli una chiave. Va bene
quasi sempre.

Le altre voci fissano un servizio, che da quel momento non cambia più da solo:

| Scelta | Quando serve |
|---|---|
| **Sempre i nodi pubblici** | Se non vuoi usare nessuna chiave. La prima lettura di un wallet può essere lenta. |
| **Sempre Etherscan**, **NodeReal**, **Moralis** | Se vuoi proprio quel servizio. Accanto c'è scritto se la sua chiave c'è. |
| **Sempre Blockscout** | Un altro explorer. La chiave è facoltativa, ma senza concede poche richieste. |
| **Un tuo Blockscout** | Un'istanza tua. Scrivi l'indirizzo delle API, che di solito finisce con `/api`. |

La scelta vale subito, dalla prossima importazione. *Rimetti com'era*, nella striscia in alto, torna a quella di prima.

Alcune reti hanno un servizio solo, e lì non c'è niente da scegliere.

## Le chiavi {#chiavi}

Una chiave è un codice che un servizio dà a chi si registra sul suo sito. Il riquadro **Chiavi** le elenca con lo stato di ognuna:

| Stato | Che cosa vuol dire |
|---|---|
| **Valida** | L'ultima volta che è stata provata, il servizio l'ha accettata. |
| **Rifiutata** | Il servizio non l'ha riconosciuta. Va copiata di nuovo dal suo sito. |
| **Mai provata** | C'è, ma il servizio non ha ancora risposto su questa chiave. |
| **Non c'è** | Non l'hai scritta. |

![L'elenco delle chiavi, con quella di Etherscan e che cosa succede togliendola](immagini/reti-e-chiavi/03.png)

Per aggiungerne una:

1. Scegli il servizio e premi **Ottieni la chiave**: si apre il suo sito, dove serve un account.
2. Copia la chiave e incollala nel campo.
3. Premi **Salva e prova**.

Il programma chiede al servizio se la chiave va:

- se **va**, la salva
- se il servizio la **rifiuta**, non la salva, e resta quella di prima
- se il servizio **non risponde**, per esempio perché manca la connessione, la salva lo stesso e si può provare dopo

**Se l'aggiungi** e **Se la togli** dicono prima quali reti cambiano servizio, quali si possono leggere o non si leggono più, e quante sono tue.

**Prova tutte le chiavi**, in alto, le prova una dopo l'altra. Serve quando un'importazione si ferma e non sai quale chiave non va più.

Le chiavi restano sul tuo computer. A video sono coperte, e l'icona dentro il campo le mostra.

## Le otto chiavi {#elenco-chiavi}

| Servizio | A che cosa serve | Costo |
|---|---|---|
| **Etherscan** | I movimenti su Ethereum e molte altre reti compatibili. Senza, quasi tutte si leggono dai nodi pubblici. | Gratuita |
| **Helius** | I movimenti e i saldi dei wallet Solana. Senza, i wallet Solana non si leggono. | Gratuita |
| **Cronos Explorer** | I movimenti dei wallet Cronos. Senza, si leggono dai nodi pubblici. | Gratuita |
| **NodeReal** | I movimenti e i saldi dei wallet Binance Smart Chain. Senza, non si leggono. | Gratuita |
| **Blockscout** | Più richieste al minuto dove il programma usa Blockscout. | Gratuita |
| **CoinGecko** | Più richieste al minuto quando cerca il prezzo di un token. | Gratuita |
| **UniSat** | I token BRC-20 e Runes dei wallet Bitcoin. I BTC si leggono anche senza. | Gratuita |
| **Moralis** | Un'alternativa per Binance Smart Chain, Base e Avalanche. | A pagamento |

I servizi possono cambiare le loro condizioni: vale quello che è scritto sul loro sito.

## Domande frequenti {#domande}

**Ho aggiunto una chiave e la rete è ancora letta dallo stesso servizio.**
Guarda la colonna *Scelta*. Se c'è scritto *Tua* il servizio è fissato: scegli *Automatica*.

**Devo reimportare i wallet dopo aver cambiato servizio?**
No. I movimenti già importati restano, e la prossima importazione riparte dall'ultimo.

**La chiave è valida ma l'importazione si ferma.**
Il servizio può avere un limite di richieste. Aspetta qualche minuto e riprova, oppure usa *Verifica i servizi* per vedere che cosa non risponde.

**Dopo l'importazione il programma mi chiede se confrontare la giacenza con la blockchain. Che cosa fa?**
Legge il saldo della moneta di rete, per esempio gli ETH su Optimism, e lo confronta con quello che risulta dai movimenti.
Se nel programma è più alto nasce un movimento di commissione. Se è più basso nasce un deposito a costo zero.
Se un saldo non si legge non nasce niente, e il messaggio finale dice per quale rete.
La domanda compare solo se c'è almeno una rete da controllare. Quelle lette dai nodi pubblici hanno già il saldo esatto.

**Le chiavi entrano nei backup?**
Solo se lo scegli quando fai il backup. Vedi il [manuale](pulizie-backup.html#fare-un-backup).
