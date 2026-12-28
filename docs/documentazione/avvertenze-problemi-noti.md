---
layout: default
title: Avvertenze e problemi noti
---

# Avvertenze e problemi noti

Di seguito una serie di problemi noti riscontrati durante i test di funzionamento, insieme alle
avvertenze sul corretto utilizzo del programma.

## Importazioni {#importazioni}

- **Importazioni tramite CoinTracking o Tatax** (cioè tutte quelle non supportate direttamente dal
  programma: il supporto diretto riguarda **Binance**, **OKX** e **Crypto.com**) possono essere, a
  seconda dei casi, piuttosto imprecise. Questi servizi possono inoltre cambiare da un giorno all'altro
  il formato del file, creando ulteriori problemi in importazione. Si raccomanda di controllare i saldi
  iniziali e finali e di sistemare le eventuali incongruenze.

- **Binance.** Dove possibile conviene usare lo scaricamento diretto **dalle API** (pulsante *Exchange API*
  della scheda dei movimenti, con una chiave in **sola lettura**), che recupera scambi, conversioni, depositi, prelievi ed Earn. Sui file **CSV** esportati dal sito
  possono invece mancare, a seconda del periodo in cui sono stati generati, alcuni dati (scambi verso
  cripto non più supportate, alcuni Earn, ecc.): anche qui è opportuno verificare manualmente i saldi.

- **OKX.** Anche in questo caso lo scaricamento **dalle API** (con una chiave in **sola lettura**) è la
  strada consigliata: recupera i
  movimenti del conto Funding e del conto Trading, i rendimenti di Simple Earn e — su richiesta —
  l'**archivio storico trimestrale**, che risale fino al 2021. L'esportazione CSV dal sito copre invece
  solo un periodo limitato, e richiede di esportare **sia** il trading **sia** il funding wallet.
  Confrontare sempre i saldi con quelli presenti sull'exchange per essere sicuri di aver importato tutto.

- **In generale gli exchange possono variare da un giorno all'altro la formattazione** dei file CSV,
  oppure introdurre nuovi tipi di riga: controllare sempre il risultato delle importazioni e, in caso di
  problemi, segnalarlo per le opportune correzioni.

## Importazioni da blockchain (DeFi) {#importazioni-da-blockchain-defi}

- Le reti supportate sono oggi: **Bitcoin**, **Solana**, **Algorand**, **XRP Ledger**, **Tron** e le reti EVM **Ethereum, BSC, Cronos, Base,
  Arbitrum, Polygon, Avalanche, Optimism, Gnosis, Linea, Unichain, World Chain, Taiko, Abstract,
  Katana, Sonic, Mantle, Berachain, Monad**.

- La rete **Blast** ha chiuso il 26/10/2026: i movimenti già in archivio restano, ma i suoi wallet non si importano più.

- Su **Algorand** le ricompense di governance arrivano come normali pagamenti e vanno classificate a mano.
  Le quote delle pool (per esempio TMPOOL2 di Tinyman) di solito non hanno un prezzo di mercato: il valore
  dello scambio con cui si entra o si esce da una pool viene dall'altra moneta.

- Su **XRP Ledger** pochi token hanno un prezzo di mercato: quelli senza prezzo vanno valorizzati a mano.
  L'XRP messo in escrow risulta prelevato alla creazione e depositato quando torna, ed entrambi i movimenti
  vanno classificati.

- Su **Tron** alcuni token trattengono una parte di ogni trasferimento senza dichiararlo: la giacenza calcolata
  risulta più alta di quella reale e va rettificata. Il riconoscimento dei token truffa dipende da TronScan: se
  non risponde, l'importazione prosegue senza.

- Su **Base** e **HyperEVM**, e senza la ApiKey dell'explorer su **Ethereum, Arbitrum, OP, Polygon, Unichain, Berachain, Linea,
  Taiko, Sonic, Monad, Katana, Mantle, Abstract, Gnosis, Ink, Cronos e Robinhood**, i movimenti si leggono dai nodi pubblici gratuiti. I nodi non vedono un token
  ricevuto senza fare nulla e mai spostato, di solito un airdrop truffa: se serve, si recupera con *Cerca token mai
  spostati* in Gestione Portafogli. Un saldo che il wallet ha già al primo blocco leggibile, senza transazione, diventa un
  deposito da classificare con una nota. Robinhood ha un solo nodo gratuito con la storia: se non risponde, l'importazione
  di quella rete non riesce. Lo stesso vale per HyperEVM: i trasferimenti da HyperCore si leggono solo dal nodo ufficiale.
  Su Arbitrum e OP i nodi gratuiti hanno la storia solo da Nitro (31 agosto 2022) e da Bedrock (6 giugno 2023): i movimenti
  precedenti non si importano dai nodi, e il saldo di quel momento diventa un deposito da classificare. Un wallet OP già
  importato fino a prima di Bedrock si legge ancora una volta da Blockscout senza chiave, che è lento (circa venti minuti per
  wallet). Su Arbitrum lo stesso caso resta con un avviso del tratto mancante, perché Etherscan senza chiave non risponde.
  Inoltre su Arbitrum i nodi non danno le chiamate interne: l'ETH mandato al wallet da un contratto, senza un evento che
  nomini il wallet, si legge se il blocco ha una transazione sola, che è il caso normale, altrimenti resta un avviso.
  Su Mantle i nodi gratuiti non danno le chiamate interne in nessun caso: la stessa moneta resta fuori con un avviso che dice
  blocco e importo, da aggiungere a mano. I token il cui saldo cresce da solo (gli aToken di Aave, per esempio) si seguono solo
  fino al primo interesse: dopo, i movimenti fatti da altri, come una liquidazione, non si vedono. Su Cronos i CRO arrivati
  dalla rete Cosmos (IBC) non passano da una transazione: non li vede nemmeno l'explorer, i nodi li segnalano con un avviso.
  Su World Chain i wallet della World App (Safe) non si leggono dai nodi pubblici, che non permettono di cercarne i movimenti:
  serve la ApiKey Etherscan. Su Abstract Etherscan conta una commissione anche sulle transazioni pagate da un paymaster, che il
  wallet non ha pagato: con la ApiKey Etherscan il saldo ETH di un Abstract Global Wallet risulta più basso di quello vero. I nodi
  pubblici non hanno questo problema e si possono scegliere in [*Opzioni – Reti e chiavi*](reti-e-chiavi.html#scegliere).

- Alcune movimentazioni gestite **all'interno** di piattaforme DeFi non vengono esposte dagli explorer
  e quindi non possono essere importate dal programma.

- I trasferimenti di **NFT (ERC-721) ed ERC-1155** vengono letti dove l'explorer della rete li
  espone; dove non lo fa, le relative transazioni vanno inserite a mano.

- Per i **Layer 2** (Arbitrum, Base, Optimism, Linea, ecc.) le API base degli explorer non forniscono la
  quota di commissione relativa alla L1, che quindi non viene importata. I nodi pubblici invece la leggono. Quella parte di fee è
  generalmente molto bassa, ma con migliaia di operazioni può influire sul valore finale degli ETH
  detenuti.

- Vale in ogni caso la regola dei punti precedenti: **controllare i saldi** e sistemare le incongruenze.

## Classificazione e calcolo {#classificazione-e-calcolo}

- Tutti i movimenti di **entrata e uscita di token "sconosciuti" vanno classificati**, altrimenti il
  risultato dei calcoli sarà errato. Vedi
  [Classificazione dei movimenti](classificazioni-movimenti.html).

- Il programma è nato per la **normativa in vigore dal 2023**. Per gli anni precedenti verifica la soglia dei
  51.645,69 euro per almeno sette giorni lavorativi continui, che rendeva fiscalmente rilevanti le operazioni
  antecedenti al 2023, solo nel quadro T/RT e con le regole descritte in
  [La soglia dei 51.645,69 euro nel quadro RT](calcolo-plusvalenze-opzioni.html#soglia-51645). Il resto dei
  calcoli segue le regole in vigore dal 2023.

- I **derivati** (perpetui e futures) sono ancora in **versione bozza**: il calcolo dei loro redditi, il conto
  derivati, i righi con il codice 9 del quadro W/RW e le schermate dedicate possono cambiare con le prossime
  versioni, anche nei valori calcolati. Vedi [I derivati nel programma](derivati.html) e
  [Derivati: come vengono calcolati](calcolo-plusvalenze-opzioni.html#derivati).

- Le **opzioni** (call e put) non sono ancora gestite, da nessun exchange: il loro risultato nel programma può
  essere incompleto o sbagliato. Saranno integrate in una versione futura. Vedi
  [Derivati: come vengono calcolati](calcolo-plusvalenze-opzioni.html#derivati).

- Il programma parte con una serie di **preimpostazioni** che potrebbero non essere quelle corrette o
  desiderate per la propria dichiarazione: è opportuno rivedere le opzioni in base alle proprie
  esigenze e interpretazioni. Vedi
  [Calcolo delle plusvalenze e opzioni](calcolo-plusvalenze-opzioni.html) e
  [Opzioni di calcolo del Quadro RW](opzioni-calcolo-rw.html).

- Le **quotazioni** vengono recuperate da servizi di terze parti e non sempre esistono per tutti i
  token e per tutte le date. I movimenti rimasti senza prezzo si individuano con l'apposito filtro
  sull'elenco movimenti e il valore può essere inserito a mano.

## Prima di lavorare sui dati {#prima-di-lavorare-sui-dati}

- Fare un **backup** prima di operazioni massive o di un aggiornamento: *Opzioni – Backup e ripristino*
  ([manuale](pulizie-backup.html#backup))
  crea un unico archivio con movimenti, impostazioni, gruppi wallet, prezzi inseriti a mano, documenti
  di origine e configurazioni di importazione.

[Torna all'indice della documentazione](./)
