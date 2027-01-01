---
layout: default
title: Calcolo delle plusvalenze e opzioni
---

# Calcolo delle plusvalenze e opzioni

- [Introduzione e normativa di riferimento](#introduzione-e-normativa-di-riferimento)
- [Definizione di plusvalenza](#definizione-di-plusvalenza)
- [Casi fiscalmente rilevanti](#casi-fiscalmente-rilevanti)
- [Valore degli scambi](#valore-degli-scambi)
- [Metodo di valutazione: LIFO](#metodo-di-valutazione-lifo)
- [Esempi di calcolo con metodo LIFO](#esempi-di-calcolo-con-metodo-lifo)
- [Da dove viene il costo](#origine-costo)
- [Plusvalenze globali o per gruppo wallet](#plusvalenze-globali-o-per-gruppo-wallet)
- [La pagina Opzioni di calcolo](#le-opzioni-di-calcolo)
- [Scambi con più monete insieme](#scambi-piu-monete)
- [Deduzione delle commissioni](#deduzione-commissioni)
- [Derivati: come vengono calcolati](#derivati)
- [Situazione ante Legge di bilancio 2023](#situazione-ante-legge-di-bilancio-2023)
- [La scheda Plusvalenze (T/RT)](#funzione-rt--analisi-pl)
- [Note importanti](#note-importanti)
- [Bibliografia](#bibliografia)

## Introduzione e normativa di riferimento {#introduzione-e-normativa-di-riferimento}

Il calcolo delle plusvalenze derivanti da operazioni su criptovalute in Italia è regolato
principalmente dal **Testo Unico delle Imposte sui Redditi (TUIR)**, in particolare dagli articoli 67 e
68, che trattano i redditi diversi.

Le plusvalenze generate dalla compravendita di cripto-attività sono soggette a tassazione, ma fino al
2022 venivano equiparate a valute estere (per approfondimenti si rimanda alla
[circolare 30/E dell'Agenzia delle Entrate](https://www.agenziaentrate.gov.it/portale/documents/20143/5589638/Circolare+criptoattivita+del+27+ottobre+2023.pdf)
del 27/10/2023).

Con l'entrata in vigore della
[Legge di Bilancio 2023](https://www.gazzettaufficiale.it/atto/serie_generale/caricaDettaglioAtto/originario?atto.dataPubblicazioneGazzetta=2022-12-29&atto.codiceRedazionale=22G00211&elenco30giorni=false)
(commi dal 126 al 146) è stato introdotto un quadro normativo più chiaro, che tra le altre cose include:

- la definizione di **cripto-attività**, ovvero "rappresentazione digitale di valore o di diritti che
  possono essere trasferiti e memorizzati elettronicamente, utilizzando la tecnologia di registro
  distribuito o una tecnologia analoga";
- la definizione di cosa concorre alla realizzazione delle plusvalenze, ovvero i proventi realizzati
  mediante **rimborso**, **cessione a titolo oneroso**, **permuta** o **detenzione**;
- la **non rilevanza fiscale** degli scambi tra cripto-attività aventi eguali caratteristiche e funzioni;
- una **soglia di esenzione annuale** per le plusvalenze inferiori a 2.000 €.

Successivamente, con la
[Legge di Bilancio 2025](https://www.normattiva.it/atto/caricaDettaglioAtto?atto.dataPubblicazioneGazzetta=2024-12-31&atto.codiceRedazionale=24G00229&atto.articolo.numero=0&atto.articolo.sottoArticolo=1&atto.articolo.sottoArticolo1=0&qId=8adc1507-825e-48dc-8e45-bf015a494974)
(commi dal 23 al 29), la soglia dei 2.000 € è stata abolita a partire dall'anno fiscale **2025**.

## Definizione di plusvalenza {#definizione-di-plusvalenza}

La plusvalenza è la differenza positiva tra:

- il prezzo di vendita delle cripto-attività;
- il prezzo di acquisto, ovvero il valore di carico.

Se la differenza è negativa si parla di **minusvalenza**.

> **NB** — nel programma le minusvalenze si trovano molto spesso sotto la voce *Plusvalenze*, ma con
> importo negativo.

Formula generale:

**Plusvalenza = prezzo di vendita − prezzo di acquisto**

## Casi fiscalmente rilevanti {#casi-fiscalmente-rilevanti}

Facendo riferimento alla normativa, sono considerate fiscalmente rilevanti le operazioni che comportano:

### Conversione di cripto-attività in valuta fiat {#conversione-di-cripto-attività-in-valuta-fiat}

Cessione a titolo oneroso: è sempre rilevante.

### Scambio tra cripto-attività aventi diverse caratteristiche e funzioni (permuta) {#scambio-tra-cripto-attività-aventi-diverse-caratteristiche-e-funzioni-permuta}

Come si evince dalla circolare 30/E dell'Agenzia delle Entrate, per ora gli scambi rilevanti sono quelli
tra queste tre categorie disomogenee: **E-Money Token**, **NFT** e **criptovalute "generiche"**.

Sono quindi **fiscalmente rilevanti**:

- E-Money ↔ NFT
- E-Money ↔ crypto "generiche"
- NFT ↔ crypto "generiche"

**Non** sono invece rilevanti gli scambi tra cripto-attività dello stesso tipo:

- NFT ↔ NFT
- E-Money ↔ E-Money
- crypto "generiche" ↔ crypto "generiche"

Il problema sta nella definizione di E-Money Token. Nella circolare 30/E l'Agenzia delle Entrate fa
riferimento al MiCA e divide le stablecoin in due categorie, **E-Money Token (EMT)** e
**Asset-Referenced Token (ART)**, dove:

- per **e-money token** si intende un tipo di cripto-attività che mira a mantenere un valore stabile
  facendo riferimento al valore di una valuta ufficiale;
- per **asset-referenced token** si intende un tipo di cripto-attività che non è un token di moneta
  elettronica e che mira a mantenere un valore stabile facendo riferimento a un altro valore o diritto,
  o a una combinazione dei due, comprese una o più valute ufficiali.

Leggendo la definizione pare che le stablecoin legate a moneta fiat siano classificabili come EMT, ma è
anche vero che per essere EMT secondo la normativa MiCA una cripto-attività deve rispettare determinati
requisiti e ottenere apposite licenze (anche per essere ART autorizzate a operare in UE servono
determinati requisiti). A questo punto ci sono due scuole di pensiero.

**Solo le stablecoin MiCA compliant sono EMT a tutti gli effetti** (ad esempio USDC a partire dal
1° luglio 2024). Opinioni a favore:
[CryptoBooks](https://cryptobooks.tax/it/blog/pagare-meno-tasse-crypto-2024),
[Koinly](https://koinly.io/guides/guida-fiscale-italia/),
[Blockpit.io](https://www.blockpit.io/tax-guides/guida-fiscale-sulle-criptovalute-italia).

**Quasi tutte le stablecoin legate a moneta fiat sono da considerarsi EMT**, con alcune eccezioni.
Opinioni a favore:
[Studio Tibaldo](https://www.studiotibaldo.com/stable-coin-tassazione/),
[FAQ Cripto Attività FinanzaOnline](https://forum.finanzaonline.com/threads/faq-tassazione-cripto-attivita.2058741/),
[Studio Teruzzi](https://www.studioteruzzi.it/cripto-quando-si-tassa-la-plusvalenza-nel-quadro-rt/),
[Agendadigitale.eu](https://www.agendadigitale.eu/mercati-digitali/criptovalute-nella-dichiarazione-dei-redditi-2024-linee-guida-per-non-sbagliare/),
[The Crypto Gateway](https://thecryptogateway.it/tasse-su-criptovalute-2023/),
[Filippo Angeloni](https://youtu.be/pDRzvLjlgB0?si=MR5GU2aWmftNWXUK).

Proprio per questo il programma lascia scegliere all'utente **cosa** considerare EMT e **da quando**. Le
impostazioni si trovano in **Opzioni – E-Money Token (EMT)**.

> **NB** — di default la tabella è **vuota**: va quindi compilata autonomamente.

### La pagina E-Money Token {#e-money-token}

![La pagina E-Money Token](immagini/calcolo-plusvalenze-opzioni/01.png)

A sinistra ci sono i token in tabella, con quanti movimenti li contengono e quanti sono gli scambi con una cripto. Sotto
compaiono le **stablecoin dei tuoi movimenti che non sono in tabella**, che il programma tratta come le altre cripto. Con un
clic su un token la parte destra mostra i suoi dati.

- **E-Money dal**: dal giorno scritto uno scambio fra quel token e una cripto genera plusvalenza. Nell'immagine USDC vale dal
  1° luglio 2024, la data in cui ha acquisito la licenza.
- **Maiuscole esatte**: di norma è spenta e un token vale comunque sia scritto (*EURe* ed *EURE* sono lo stesso). Accesa, vale
  solo se è scritto nello stesso modo.
- **Con i tuoi movimenti**: come cambia la plusvalenza di ogni anno con e senza quel token. Per un token che non è in tabella
  lo dice prima di aggiungerlo.
- **Dichiarazioni presentate**: se il token era in tabella, e da quando, nelle dichiarazioni che hai segnato come presentate.

Un token si aggiunge con **Aggiungi un token**, scrivendone il nome, oppure con **Aggiungi alla tabella** se è fra quelli che
mancano. Un token scritto a mano vale da sempre, finché non cambi la data. I pulsanti di **Aggiungi più token insieme** usano
gli elenchi del programma: i token MiCA, anche quelli dubbi come USDT, o tutte le stablecoin. Valgono dal 1° gennaio 2023, e i
token già in tabella tengono la loro data. Gli elenchi possono non essere completi.

Dopo ogni modifica una striscia in alto dice com'era e com'è la plusvalenza, e **Rimetti com'era** torna alla tabella di prima.

### NFT delle posizioni di liquidità {#nft-posizioni-liquidita}

Chi fornisce liquidità a una pool riceve in cambio un token che rappresenta la sua quota. Su molte pool
(Uniswap versione 2, Curve, i vault, gli aToken di AAVE) è un token ordinario, e il programma lo tratta come
una **crypto "generica"**. Sulle pool a liquidità concentrata (Orca su Solana, Uniswap versione 3 e i
protocolli che ne usano lo stesso meccanismo) è invece un **NFT**. Con le regole viste sopra lo stesso
versamento dà quindi due risultati diversi:

- ETH verso il token di una pool di Uniswap versione 2: crypto ↔ crypto, **non rilevante**
- ETH verso l'NFT di una posizione di Uniswap versione 3: crypto ↔ NFT, **rilevante**

Di default il programma segue la regola dei tipi e tratta come rilevante ogni scambio fra l'NFT di una
posizione e una cripto-attività. In **Opzioni – Opzioni di calcolo** la voce **NFT delle posizioni di
liquidità come cripto** (spenta di norma) tratta invece l'NFT di una posizione come una crypto "generica",
**solo negli scambi**. Le posizioni con l'NFT si allineano così a quelle con il token:

- crypto ↔ NFT della posizione: **non rilevante**, il costo di carico della cripto versata passa alla posizione
  e, alla chiusura, dalla posizione a quello che si riceve
- E-Money ↔ NFT della posizione: **rilevante**
- FIAT ↔ NFT della posizione: **rilevante**

Restano valide le altre opzioni sugli scambi. Con *Ogni scambio fra cripto genera plusvalenza* accesa anche questi scambi sono
rilevanti, e prima del 2023 lo sono se gli scambi di quegli anni sono considerati rilevanti. Un NFT che non è una
posizione (un'opera, una collezione) resta un NFT: lo scambio fra l'NFT di una posizione e un NFT qualunque, oggi
non rilevante, con l'opzione attiva diventa rilevante.

Il programma riconosce le posizioni di Orca dal simbolo (*OWP*) e quelle di Uniswap versione 3, PancakeSwap,
SushiSwap e Aerodrome dal nome del contratto che le emette.

**Perché non c'è la scelta «mai rilevante».** Rendere sempre neutro lo scambio con l'NFT di una posizione porterebbe
a un paradosso: si potrebbe passare da una cripto-attività a un E-Money token senza nessun evento rilevante. Basterebbe
versare ETH in una posizione ETH/USDC e ritirarla tutta in USDC, due scambi entrambi neutri, quando lo scambio diretto
ETH verso USDC è rilevante. Per questo lo scambio con un E-Money token resta rilevante, esattamente come per i token
delle pool.

**Ordine delle righe di una stessa transazione.** Quando in una transazione entrano o escono più token, il costo della
posizione si carica e si scarica in LIFO riga per riga, sulle **quote della posizione** (spiegate nel manuale
[Classificazioni dei movimenti](classificazioni-movimenti.html#posizioni-uniswap-v3)): l'apertura vale 1 quota, ogni riga
riceve la sua parte per valore. Il programma applica questa regola con l'opzione attiva o no:
gli **E-Money token**, o se nella transazione non ce ne sono le **stablecoin**, entrano per ultimi nella posizione ed escono
per primi. La regola vale per le transazioni importate o classificate dalla versione 1.0.67 in avanti, nel momento in cui
il programma le scrive. Le righe già in archivio restano nell'ordine che avevano, così i calcoli degli anni passati non
cambiano. Così la stablecoin che esce porta con sé il costo con cui era entrata, e non quello delle cripto versate
insieme. Sono E-Money i token indicati in **Opzioni – E-Money Token**, dalla loro data. Sono stablecoin quelle dell'elenco
usato dai pulsanti *Aggiungi più token insieme* della stessa pagina (USDC, EURC, USDT, DAI e le altre), anche se non sono indicate
come E-Money.

Esempio, con l'opzione attiva e USDC indicato come E-Money:

1. Si apre una posizione versando 0,1 ETH (valore 300 €, costo di carico 200 €) e 300 USDC (valore 300 €, costo di
   carico 300 €). Ogni riga riceve metà della posizione (0,5 NFT). Entra prima l'ETH: la riga non è rilevante e nella
   pila dell'NFT entra il lotto 0,5 NFT a 200 €. Poi gli USDC: la riga è rilevante e realizza 300 − 300 = 0 €, e nella
   pila entra il lotto 0,5 NFT a 300 €. La posizione costa 500 €.
2. Si chiude la posizione ricevendo 0,12 ETH (valore 360 €, 0,6 NFT) e 240 USDC (valore 240 €, 0,4 NFT). Escono prima gli
   USDC: la riga scarica 0,4 NFT dal lotto più recente, quello da 300 €, cioè 240 €. È rilevante e realizza
   240 − 240 = 0 €.
3. Poi l'ETH: la riga scarica gli altri 0,1 NFT del lotto da 300 € (60 €) e il lotto da 200 €, in tutto 260 €. Non è
   rilevante: i 0,12 ETH ricevuti hanno costo di carico 260 €.

Esempio con un'aggiunta, con l'opzione attiva e USDC indicato come E-Money:

1. Si apre la posizione come sopra: 0,1 ETH (valore 300 €, costo 200 €) e 300 USDC (valore 300 €). Nella pila dell'NFT
   entrano il lotto ETH, 0,5 quote a 200 €, e poi il lotto USDC, 0,5 quote a 300 €.
2. Quando la posizione vale 600 € si aggiungono ETH per 100 € (costo 80 €) e 100 USDC. Il versamento vale 200 € su
   600 €, quindi porta 1 × 200 / 600 = 0,3333 quote, metà per riga. Entra prima l'ETH, neutro: lotto 0,1667 quote a
   80 €. Poi gli USDC, rilevanti (100 − 100 = 0 €): lotto 0,1667 quote a 100 €. La posizione ha 1,3333 quote e costa
   680 €.
3. Si chiude ricevendo ETH per 450 € e 350 USDC, 800 € in tutto. Gli USDC sono 350 / 800 della posizione, cioè 0,5833
   quote, ed escono per primi. In LIFO scaricano il lotto USDC dell'aggiunta (0,1667 quote, 100 €), il lotto ETH
   dell'aggiunta (0,1667 quote, 80 €) e 0,25 quote del lotto USDC dell'apertura (150 €): 330 €. La riga è rilevante e
   realizza 350 − 330 = +20 €.
4. L'ETH scarica le 0,75 quote che restano: 0,25 del lotto USDC dell'apertura (150 €) e il lotto ETH dell'apertura
   (200 €), in tutto 350 €. Non è rilevante: l'ETH ricevuto ha costo di carico 350 €.

Senza l'opzione tutte e quattro le righe sarebbero rilevanti, e la riga dell'ETH all'apertura realizzerebbe
300 − 200 = +100 €. Alla chiusura l'NFT, entrato tutto al valore (600 €), uscirebbe con 240 € sulla riga degli USDC e
360 € su quella dell'ETH, senza plusvalenza.

Nel quadro W/RW l'opzione conta con il metodo che chiude il periodo sugli scambi fiscalmente rilevanti. Le aggiunte
di liquidità a una posizione aperta e i ritiri parziali chiudono comunque il periodo della moneta versata e aprono
quello della moneta ricevuta, perché nel quadro l'NFT resta un rigo solo con quantità 1.

L'opzione vale per tutti gli anni, quindi cambia i valori anche degli anni già dichiarati che hanno scambi con le
posizioni. Quando è attiva e ci sono scambi con le posizioni fino all'anno della dichiarazione, compare fra le opzioni
stampate nei quadri T/RT e W/RW e fra quelle archiviate con la dichiarazione.

### Acquisto di beni o servizi utilizzando cripto-attività {#acquisto-di-beni-o-servizi-utilizzando-cripto-attività}

Cessione a titolo oneroso.

> **NB** — il programma considera le commissioni applicate dagli exchange o in DeFi alla stregua
> dell'acquisto di un servizio: ne viene quindi calcolata la plusvalenza. Se una commissione riduce anche la plusvalenza
> dell'operazione per cui è pagata lo decide un'opzione, vedi [Deduzione delle commissioni](#deduzione-commissioni).

### Rimborso {#rimborso}

Nel contesto delle cripto-attività il termine "rimborso" si riferisce alla situazione in cui il titolare
riceve un pagamento o una restituzione di valore a fronte della cessazione o liquidazione di quella
specifica attività. Può avvenire, ad esempio:

- **stablecoin o token con valore garantito**: alcune cripto-attività garantite da riserve (USDC, USDT)
  possono prevedere la restituzione del token in cambio della somma equivalente nella valuta sottostante;
- **liquidazione di un fondo o progetto**: i partecipanti possono ricevere un rimborso proporzionale del
  valore residuo delle attività.

I **prestiti** (borrowing) sono gestiti dal programma tramite le apposite voci di classificazione dei
depositi e dei prelievi — ricezione dei fondi, messa a collaterale, sblocco del collaterale,
liquidazione forzata e restituzione: vedi
[Classificazione dei movimenti](classificazioni-movimenti.html). I derivati e i futures seguono altre
regole, descritte in [Derivati: come vengono calcolati](#derivati).

### Proventi da detenzione {#proventi-da-detenzione}

I guadagni derivanti da strumenti come **staking**, **earn**, interessi su prestiti di criptovalute e
altre forme di reddito passivo sono considerati fiscalmente rilevanti: il provento è tassato come reddito
diverso al momento della percezione. Alcune precisazioni:

- gli **airdrop**, a differenza di staking ed earn, non sempre sono classificabili come proventi da
  detenzione: molto spesso vengono erogati a fronte di azioni effettuate e non per il semplice fatto di
  detenere determinati asset;
- il **cashback** si può vedere in più modi:
  - **è** un provento da detenzione, in quanto spesso richiede il blocco di fondi per poterne usufruire;
  - **non è** un provento da detenzione, perché non è il mero possesso di un asset a determinare la
    ricompensa, che scaturisce invece dall'acquisto di un bene o servizio. In questo secondo caso ci sono
    due ulteriori possibilità: vedere il cashback come una sorta di sconto, e quindi caricare il provento
    con costo di carico pari al prezzo di mercato, oppure caricarlo a costo zero. L'ipotesi dello sconto
    era stata prospettata dall'Agenzia delle Entrate nell'
    [interpello 338/2021](https://www.agenziaentrate.gov.it/portale/documents/20143/0/Risposta_338_12.05.2021.pdf/37afcc06-0ed0-9e4d-f05d-6be6f2df8adc),
    che però riguardava il cashback in euro: non è detto si possa applicare anche alle cripto-attività.

Viste le molteplici possibilità, in **Opzioni – Rewards** è possibile indicare cosa considerare
o meno provento da detenzione in base alle proprie valutazioni. Ogni tipo di premio ha due scelte:

- **Conta subito** (di norma): il valore del premio è plusvalenza quando arriva, e diventa il suo costo di carico
- **A costo zero**: non conta quando arriva, e conta tutto quando lo vendi

Il **cashback** ne ha una terza, **Come euro**: non conta quando arriva e il suo costo di carico è il valore di quel giorno,
cioè l'ipotesi dello sconto. Si può far valere da un anno in poi: prima di quell'anno vale la scelta che c'era.

![La pagina Rewards](immagini/calcolo-plusvalenze-opzioni/02.png)

Nell'immagine, ad esempio, si è scelto che airdrop e cashback non sono da considerarsi proventi
da detenzione e verranno quindi caricati a costo di carico zero. Accanto a ogni tipo c'è quanti premi hai ricevuto e quanto
valevano. A destra il programma mostra che cosa succede all'ultimo che hai ricevuto con ogni scelta, e come cambierebbe la
plusvalenza dei tuoi anni.

Il programma riconosce la tipologia dalla descrizione del movimento, cercando nell'ordine *cashback*,
*staking*, *airdrop*, *earn* e *reward* (*Altri premi*). Dalla versione 1.0.67 c'è anche la voce
**Interessi**, che di norma conta subito: vale per le reward la cui descrizione contiene «interessi» o
«interest» e nessuna delle parole precedenti, per esempio gli interessi degli aToken di AAVE che il
programma crea da solo (vedi [Prestiti in cripto](prestiti.html#interessi-atoken)). Una
reward la cui descrizione non contiene nessuna di queste parole è sempre un provento.

## Valore degli scambi {#valore-degli-scambi}

Ogni scambio ha un valore in euro, che diventa il corrispettivo della cripto-attività ceduta e il costo
di carico di quella ricevuta. Quando lo scambio muove due monete, il programma deve scegliere quale delle
due ne determina il valore.

**Con una valuta legale da una parte** (acquisto o vendita) il valore è l'importo in valuta: l'importo
in euro così com'è, quello in dollari convertito al cambio della Banca d'Italia.

**Fra due cripto-attività** si usa il valore della cripto-attività **ricevuta**, rilevato al momento in
cui lo scambio si conclude. È l'indicazione della circolare 30/E dell'Agenzia delle Entrate: «si assume
come valore normale della cripto-attività ricevuta quella rilevabile sul sito attraverso il quale è
avvenuto lo scambio alla data in cui lo stesso è concluso». Negli scambi differiti (la moneta esce oggi
e quella acquistata arriva giorni o mesi dopo) è quindi il valore della moneta ricevuta alla data in cui
arriva.

Due eccezioni:

- se la cripto-attività ricevuta non ha un prezzo, si usa quella ceduta.
- se il prezzo della cripto-attività ricevuta non è **preciso**, cioè non è rilevato entro 5 minuti dal
  momento dello scambio, mentre quello della cripto-attività ceduta lo è, si usa quella ceduta. Capita
  soprattutto in DeFi, dove un token poco scambiato ha spesso solo un prezzo per ora: usarlo darebbe
  molti valori sbagliati. Un prezzo inserito a mano, o riportato dal file dell'exchange, conta sempre
  come preciso. Prima di considerare impreciso un prezzo, il programma cerca comunque se esiste un prezzo
  al minuto per quella moneta.
- se il prezzo scelto viene da **CoinMarketCap** e il valore che ne risulta si discosta di oltre il 10% da
  quello dell'altra moneta dello scambio, si usa l'altra moneta (il confronto si fa solo se il prezzo
  dell'altra moneta non viene anch'esso da CoinMarketCap). CoinMarketCap cerca le monete
  per simbolo e a volte restituisce il prezzo di un token diverso con lo stesso nome.

> **NB** — la regola vale per i movimenti importati o riprezzati dalla versione 1.0.65 in avanti. I
> movimenti già presenti mantengono il valore calcolato in precedenza, che sceglieva la moneta con il
> prezzo ritenuto più affidabile (valuta, stablecoin, cripto-attività ad alta capitalizzazione). Chi vuole
> applicare la regola anche a quelli può rigenerarne i prezzi.

### Prezzi dalle pool DEX {#prezzi-pool-dex}

Un token DeFi (cercato per indirizzo di contratto) prende il prezzo da DefiLlama e, se è nell'elenco di
CoinGecko, da CoinGecko e dagli exchange. Molti token minori non sono in nessuna di queste fonti, oppure
DefiLlama li quota con un'affidabilità troppo bassa perché il programma accetti il prezzo: restano senza
prezzo anche se sulla blockchain hanno una pool con monete vere.

L'opzione **Prezzi anche dalle pool DEX** (*Opzioni – Opzioni di calcolo*, spenta di
norma) aggiunge un'ultima fonte. Quando tutte le altre non hanno il prezzo, il programma legge
direttamente dalla blockchain le pool del token sui DEX principali della rete, allo stato dell'ultimo
blocco prima dell'istante cercato:

- cerca le pool del token contro le monete di quotazione della rete (la moneta della rete, come WETH o
  WBNB, e le stablecoin principali) su Uniswap, PancakeSwap, SushiSwap, Aerodrome, Velodrome, Camelot,
  QuickSwap e gli altri DEX elencati nel file `config/varie/PoolDex.json`. Reti: Ethereum, BSC, Base,
  Arbitrum, Optimism, Polygon, Avalanche, Cronos, Berachain e Celo.
- per ogni pool ricava il prezzo del token nella moneta di quotazione e la **liquidità**, cioè il doppio
  del valore in euro delle monete di quotazione che la pool contiene. La liquidità si misura solo da
  quel lato: una pool truffa con poche monete vere e un prezzo inventato resta quindi senza liquidità.
- vale solo una pool con almeno **10.000 euro** di liquidità, e fra queste quella che ne ha di più. Se
  nessuna arriva alla soglia il token resta senza prezzo.

Un NFT non ha una pool, quindi non si cerca.

Durante il calcolo la finestra dice com'è andata per ogni token. «Nessuna pool trovata» vuol dire che sui DEX
dell'elenco il token non c'è. «Pool trovate: 3, nessuna utilizzabile» vuol dire che le pool ci sono, ma a quella
data non esistevano ancora o avevano meno di 10.000 euro di liquidità.

**Con la data di oggi** il programma ricorda per 7 giorni che un token non ha una pool utile, e non lo ricerca a ogni calcolo.
La finestra lo dice con «non cercato». Se in quei giorni nasce una pool, il prezzo di oggi arriva quindi con qualche giorno di
ritardo. Vale solo per il valore di oggi, che non entra nelle dichiarazioni: per una data passata, fine anno compresa, il
programma cerca sempre. Per non aspettare, in [Pulizie](pulizie-backup.html) c'è *Riprova* accanto a *Prezzi non trovati*.

La moneta di quotazione si prezza come ogni altra moneta, quindi il prezzo in euro del token è il prezzo
nella pool per il prezzo in euro della moneta di quotazione allo stesso istante.

Esempio: alle 12:00 del 31/12/2025 un token ha una pool contro WBNB con 2.000.000 di token e 10 WBNB, e
una pool contro USDT con 1.000 token e 0,50 USDT. Alle 12:00 WBNB vale 600 euro e USDT 0,85 euro.

| Pool | Prezzo nella pool | Prezzo in euro | Liquidità |
|---|---|---|---|
| token/WBNB | 10 / 2.000.000 = 0,000005 WBNB | 0,000005 × 600 = 0,003 euro | 2 × 10 × 600 = 12.000 euro |
| token/USDT | 0,50 / 1.000 = 0,0005 USDT | 0,0005 × 0,85 = 0,000425 euro | 2 × 0,50 × 0,85 = 0,85 euro |

La pool contro USDT ha un prezzo diverso, ma la sua liquidità (0,85 euro) è sotto la soglia e non conta.
Il token vale 0,003 euro, dalla pool contro WBNB (12.000 euro di liquidità).

Alcune cose da sapere:

- la fonte si usa solo dove il programma resterebbe senza prezzo: accenderla non cambia il prezzo di un
  token che DefiLlama, CoinGecko o gli exchange già quotano. Anche un prezzo dalle pool già scaricato
  non batte mai il prezzo di un'altra fonte.
- un token già segnato come senza prezzo a un certo istante resta tale anche con l'opzione accesa. Per
  fargli cercare di nuovo il prezzo si cancellano quei segni: per i movimenti con la voce *Ricalcola
  Prezzi* del menu dei movimenti, per una moneta in qualunque data (per esempio il 31/12 dei valori di
  fine anno) con *Opzioni – Pulizie*, [Prezzi non trovati](pulizie-backup.html#da-sistemare). Il pulsante *Cerca ancora* della
  [finestra del prezzo](dettaglio-movimento.html#prezzo) legge invece le pool anche per un token già segnato.
- con l'opzione attiva i valori di fine anno del quadro W/RW e le giacenze a data possono cambiare per i
  token che oggi non hanno prezzo. L'opzione compare fra le opzioni della dichiarazione archiviata solo
  negli anni in cui le pool hanno dato almeno un prezzo.
- il pulsante **Cerca ancora** della finestra del prezzo legge le pool sempre, anche con l'opzione spenta.
  Da spenta, il prezzo si vede nella tabella con fonte *Pool dei DEX*, ed entra nei calcoli solo se lo si
  sceglie per il movimento.
- il pulsante **Pool e liquidità** della stessa finestra mostra tutte le pool trovate per i token del
  movimento, con DEX, tipo, prezzo, liquidità ed esito, e quale pool darebbe il prezzo. Non salva nulla.
  Con un doppio clic su una riga si apre la pool nell'explorer della rete.
- se un nodo pubblico non risponde il token non viene segnato come senza prezzo: si riprova la volta
  successiva.

## Metodo di valutazione: LIFO {#metodo-di-valutazione-lifo}

Il metodo **LIFO (Last In, First Out)** è utilizzato per determinare il prezzo di acquisto delle
criptovalute vendute: si considera venduta per prima l'ultima unità di criptovaluta acquistata.

## Esempi di calcolo con metodo LIFO {#esempi-di-calcolo-con-metodo-lifo}

Gli esempi che seguono sono in ordine di complessità e cercano di coprire un po' tutte le casistiche.

### Esempio 1 – Compravendita BTC {#esempio-1--compravendita-btc}

1. Acquisto di 1 BTC a **20.000 €** il 1° gennaio.
2. Acquisto di 1 BTC a **25.000 €** il 1° marzo.
3. Vendita di 1 BTC a **30.000 €** il 1° maggio.

Al punto **3** si considera venduto il BTC acquistato il 1° marzo a 25.000 €:

*Plusvalenza = 30.000 € − 25.000 € = **5.000 €***

### Esempio 2 – Compravendita BTC con frazioni di vendita {#esempio-2--compravendita-btc-con-frazioni-di-vendita}

1. Acquisto di 1 BTC a **20.000 €** il 1° gennaio.
2. Acquisto di 1 BTC a **40.000 €** il 1° marzo.
3. Vendita di 1,5 BTC a **60.000 €** il 1° maggio.

Al punto **3** il costo di carico di 1,5 BTC è dato dal costo di 1 BTC del 1° marzo più quello di 0,5 BTC
del 1° gennaio: 40.000 € + 10.000 € = 50.000 €.

*Plusvalenza = 60.000 € − 50.000 € = **10.000 €***

### Esempio 3 – Scambio tra cripto omogenee e successiva vendita {#esempio-3--scambio-tra-cripto-omogenee-e-successiva-vendita}

1. Acquisto di 1 BTC a **20.000 €** il 1° gennaio.
2. Vendita di 1 BTC **per 10 ETH** il 1° marzo.
3. Vendita di 1 ETH a **3.000 €** il 1° maggio.

Al punto **2** termina la detenzione di 1 BTC con costo di carico 20.000 € e inizia quella di 10 ETH, che
si portano dietro lo stesso costo di carico: il costo unitario per ETH è quindi 2.000 €.

Al punto **3**: *Plusvalenza = 3.000 € − 2.000 € = **1.000 €***

### Esempio 4 – Successivi scambi e vendite di cripto omogenee {#esempio-4--successivi-scambi-e-vendite-di-cripto-omogenee}

1. Acquisto di 1 BTC a **20.000 €** il 1° gennaio.
2. Acquisto di 1 BTC a **30.000 €** il 1° marzo.
3. Vendita di 2 BTC **per 10 ETH** il 1° aprile.
4. Acquisto di 1 ETH per **3.000 €** il 1° maggio.
5. Vendita di 2 ETH a **9.000 €** il 1° giugno.

Al punto **3** il costo di carico dei 10 ETH è 30.000 € + 20.000 € = 50.000 €, quindi 5.000 € per ETH.

Al punto **5** il costo di carico dei 2 ETH venduti è 3.000 € (ETH del 1° maggio) + 5.000 € (uno degli
ETH del 1° aprile) = 8.000 €.

*Plusvalenza = 9.000 € − 8.000 € = **1.000 €***

> **NB** — non tutti i software si comportano allo stesso modo in questo caso particolare. La maggioranza,
> **Giacenze Crypto** compreso, applica il sistema appena descritto; altri potrebbero invece caricare al
> punto 3 cinque ETH a 6.000 € (30.000/5) e altri cinque a 4.000 € (20.000/5), ottenendo — a seconda
> dell'ordine nello stack — una plusvalenza di 0 € oppure di 2.000 €.

### Esempio 5 – Compravendita NFT {#esempio-5--compravendita-nft}

1. Acquisto di 1 BTC a **20.000 €** il 1° gennaio.
2. Acquisto di 1 BTC a **30.000 €** il 1° marzo.
3. Vendita di 0,5 BTC **per 1 NFT** il 1° aprile, al controvalore di **20.000 €**.
4. Vendita di quell'NFT a **18.000 €** il 1° giugno.

Al punto **3** si calcola una prima plusvalenza per i 0,5 BTC ceduti (scambio tra cripto-attività con
diverse caratteristiche e funzioni): 20.000 € − 15.000 € = **5.000 €**. Il valore della transazione
diventa inoltre il costo di carico dell'NFT, ovvero 20.000 €.

Al punto **4**: 18.000 € − 20.000 € = **−2.000 €**.

La plusvalenza totale di fine anno è quindi **3.000 €**.

### Esempio 6 – Proventi da staking {#esempio-6--proventi-da-staking}

1. Acquisto di 10 ETH a **30.000 €** il 1° gennaio.
2. Ricezione di 0,1 ETH come provento da staking, con prezzo pari a **300 €**, il 1° marzo.
3. Vendita di 0,1 ETH a **200 €** il 1° giugno.

Al punto **2** si calcola una plusvalenza immediata di **300 €** (provento da detenzione); quei 300 €
diventano il nuovo costo di carico dei 0,1 ETH ricevuti.

Al punto **3**: 200 € − 300 € = **−100 €**.

La plusvalenza totale di fine anno è quindi **200 €**.

## Da dove viene il costo {#origine-costo}

I lotti dicono quando è arrivata la moneta che hai venduto. Se era arrivata da uno scambio che non genera plusvalenza, però, il suo costo viene
da prima, a volte da molti scambi prima. **Origine del costo** risale fino a dove il costo è nato. Il pulsante è nella scheda del movimento, in
*Transazioni*, e nella finestra *Dettaglio LiFo*. C'è per ogni vendita e ogni scambio che ha usato dei lotti. Non cambia nessun numero.

![Da dove viene il costo di una vendita](immagini/calcolo-plusvalenze-opzioni/16.png)

Il costo nasce in uno di questi modi:

- **Acquisti**: quello che hai speso
- **Scambi con plusvalenza**: il costo riparte dal valore dello scambio, perché quello di prima è già servito a calcolare la sua plusvalenza.
  **Segui lo scambio** apre la stessa finestra per lui, e mostra da dove veniva il suo
- **Premi**: il valore quando sono arrivati, o zero, secondo le [opzioni](#le-opzioni-di-calcolo)
- **Depositi**: per esempio un prestito ricevuto, o un deposito non ancora classificato
- **Acquisti che mancano**: per una parte di quanto è uscito il programma non trova l'arrivo, e il suo costo è zero

*Costo iniziale* è il costo di tutta la moneta arrivata quel giorno, *Nel costo* la parte finita in questa vendita.
**Scambi attraversati** elenca gli scambi senza plusvalenza che hanno passato il costo da una moneta all'altra. Se le plusvalenze si calcolano per
[gruppo wallet](#calcoli-per-gruppo-wallet) può chiamarsi *Passaggi*, perché ci sono anche i trasferimenti fra i gruppi.

**Esempio.** È quello dell'immagine, con USDC che è un E-Money token.

| Data | Movimento | Valore | Costo |
|---|---|---|---|
| 10/01/2024 | Compri 2 ETH | 4.500 € | 4.500 € |
| 05/03/2024 | Compri 1 ETH | 3.000 € | 3.000 € |
| 20/06/2024 | Ricevi 0,1 ETH di premio | 300 € | 300 € |
| 15/09/2024 | Scambi 1,5 ETH con 30 SOL, senza plusvalenza | 4.800 € | 4.200 € |
| 01/02/2025 | Compri 1.000 USDC | 950 € | 950 € |
| 12/02/2025 | Scambi 1.000 USDC con 10 SOL, con 10 € di plusvalenza | 960 € | 960 € |
| 20/05/2025 | Scambi 20 SOL con 500 DOT, senza plusvalenza | 3.000 € | 2.360 € |
| 10/09/2026 | Vendi 250 DOT | 1.500 € | 1.180 € |

1. I 250 DOT sono metà dei 500 arrivati dallo scambio con SOL: 2.360 / 2 = **1.180 €**. Vengono da 10 dei 20 SOL ceduti.
2. In LIFO i 20 SOL erano i 10 arrivati dallo scambio con USDC (960 €) e 10 dei 30 arrivati dallo scambio con ETH (4.200 × 10 / 30 = 1.400 €).
   Metà dei primi fa **480 €**, e ci si ferma, perché quello scambio ha generato plusvalenza. Metà degli altri fa **700 €**, cioè un sesto
   dello scambio con ETH, e si va ancora indietro.
3. In LIFO gli 1,5 ETH erano lo 0,1 di premio (300 €), 1 ETH comprato a marzo (3.000 €) e 0,4 dei 2 comprati a gennaio (4.500 × 0,4 / 2 = 900 €).
   Un sesto di ognuno fa **50 €**, **500 €** e **150 €**.

In tutto 500 + 480 + 150 + 50 = **1.180 €**. La plusvalenza è 1.500 - 1.180 = 320 €.

**Quando le origini sono tante**, per esempio con un premio al giorno, quelle che valgono meno dell'1% del costo si riuniscono per tipo e per
anno. Succede solo quando sono più di 12, e **Mostra tutte una per una** le apre.

![Una vendita con 733 origini](immagini/calcolo-plusvalenze-opzioni/17.png)

La somma può scostarsi di qualche centesimo dal costo scritto in alto, perché il calcolo arrotonda al centesimo ogni scambio. Le
[commissioni dedotte](#deduzione-commissioni) non sono comprese: hanno [la loro finestra](#origine-commissioni).

## Plusvalenze per aliquota: 26% e 33% {#plusvalenze-per-aliquota}

Fino al 31/12/2025 l'imposta sostitutiva sulle plusvalenze da cripto-attività è al **26%**. Dal **1° gennaio 2026** l'aliquota
ordinaria è del **33%** (Legge di bilancio 2025, art. 1 comma 24). Resta al **26%** il reddito che deriva da operazioni di
detenzione, cessione o impiego di **token di moneta elettronica denominati in euro** (Legge di bilancio 2026, art. 1 comma 28).

Il programma divide le plusvalenze mostrate nella tabella dei movimenti in tre gruppi, che nel dialogo si raccolgono in due aliquote:

| Gruppo | Aliquota |
|---|---|
| Movimenti fino al 31/12/2025 | 26% |
| Dal 01/01/2026, plusvalenza che nasce da un token di moneta elettronica in euro | 26% |
| Dal 01/01/2026, tutte le altre | 33% |

Per aprire il dettaglio si preme **Dividi per aliquota**, sotto la tabella della scheda *Transazioni*, accanto ai totali. Il dialogo riguarda le righe mostrate in quel momento, quindi segue il periodo e tutti i filtri scelti, anche il campo di ricerca e i
filtri di colonna, e in testa dice quali sono. Anche i totali sotto la tabella seguono le stesse righe. In alto quattro schede con i totali (plusvalenza netta, guadagni, perdite e imposta indicativa) e una tabella con una riga per aliquota
(26% e 33%, senza divisione per anno). La tabella mostra il numero di movimenti, la somma delle **vendite**, dei **costi di carico**, della
**plusvalenza**, la parte in **guadagno** e quella in **perdita**, e l'**imposta**. Il totale non è una riga ma la somma sotto il titolo delle
colonne, come nelle altre tabelle, e coincide con la plusvalenza scritta sotto la tabella dei movimenti.
Scegliendo una riga, la tabella sotto elenca i **movimenti che hanno determinato quel calcolo**, con la data al secondo, le monete, le quantità,
il corrispettivo, il costo di carico, la plusvalenza, l'aliquota e il motivo (le righe al 26% comprendono sia il periodo fino al 2025 sia i token
in euro). Con Ctrl si toglie la riga scelta e si vedono i movimenti di tutte le aliquote.

La tabella dei movimenti ha come le altre il campo *Cerca*, i filtri per colonna con il tasto destro sull'intestazione, la somma delle colonne in
euro sotto il titolo e il menu dei movimenti in sola consultazione. Sotto la tabella si legge quanti movimenti si vedono e la loro plusvalenza.
*Azzera filtri* toglie la ricerca e i filtri sulle colonne.

Se qualche movimento ha la plusvalenza calcolata ma il corrispettivo o la plusvalenza non sono numeri, il dialogo lo dice in rosso: le somme lo
contano per quello che c'è, quindi possono essere più basse del vero. Il costo di carico vuoto non conta, perché reward, earn e cashback nascono
senza costo.

In fondo, nelle *Note* (si aprono con il pulsante), si elencano i token di moneta elettronica che hanno prodotto plusvalenza dal 2026, divisi
fra quelli in euro (26%) e quelli che non lo sono (33%), e si spiega che cos'è l'imposta mostrata.

L'imposta è un'**indicazione**: è la plusvalenza di ogni aliquota per l'aliquota stessa, con tutti gli anni insieme, e vale zero dove la somma
è negativa. Non tiene conto di compensazioni fra le due aliquote o con minusvalenze di altri anni, né delle regole del quadro RT dei singoli
anni, per esempio la soglia dei 51.645,69 euro per gli anni fino al 2022.

**Come il programma attribuisce un movimento.** La plusvalenza di un movimento nasce da una gamba: quella **uscita** se c'è e non è
FIAT (una cessione, anche in permuta), altrimenti quella **entrata** (un provento, per esempio una reward). Il movimento va al 26% se
quella gamba è un token di moneta elettronica in euro, altrimenti al 33%. Quindi:

- la cessione di EURC contro BTC e la reward in EURC sono al 26%
- la vendita di BTC contro EURC è al 33%, perché il reddito nasce dal BTC
- la reward in USDC è al 33%, perché USDC è un token di moneta elettronica ma non è in euro

La norma non dice nulla sugli scambi: questa è una lettura del programma, e conviene tenerne conto quando si usano questi totali.

**La neutralità fra euro e token in euro.** La legge dice che la «mera conversione» fra euro e token di moneta elettronica in euro, e il
rimborso in euro del relativo valore nominale, non sono realizzo. Il programma legge questa frase come **parità di valore**: un token in
euro vale un euro anche se il suo prezzo di mercato si scosta, quindi lo scostamento dall'ancoraggio non produce da solo plusvalenza né
minusvalenza. Non la legge come un'esenzione dal realizzo: se il token porta con sé un costo di carico diverso da un euro, per esempio
perché è arrivato da uno scambio che non ha realizzato nulla o da una reward, la differenza fra quel costo e il valore nominale resta
plusvalenza o minusvalenza e il motore la calcola quando il token esce, anche contro euro. Quella plusvalenza nasce da un token in euro e
il dialogo la mette al 26%. Anche questa è una lettura: la norma non dice come si tratta il costo di carico e, al momento della
stesura, non risulta una risposta ufficiale dell'Agenzia delle entrate che la confermi o la smentisca.

**Quando un token conta come "in euro".** Servono due cose insieme. Il token deve essere un *E-Money Token* nelle opzioni
(**Opzioni – E-Money Token**) alla data del movimento, e deve essere dichiarato denominato in euro nell'elenco dei token di moneta
elettronica che il programma aggiorna da solo. Il nome del token non basta: un token con "EUR" nel simbolo ma fuori dall'elenco conta
come una cripto-attività qualsiasi. La legge chiede anche che le riserve siano interamente in euro presso soggetti autorizzati
nell'Unione europea. Per i token con licenza MiCA il requisito è quasi sempre soddisfatto, ma l'elenco dice solo che il token è
ancorato all'euro.

Le plusvalenze di cui si parla sono quelle del calcolo generale: il dialogo non tiene conto di compensazioni fra minusvalenze e
plusvalenze né di altri elementi della dichiarazione.

## Plusvalenze globali o per gruppo wallet {#plusvalenze-globali-o-per-gruppo-wallet}

### Calcoli globali {#calcoli-globali}

Generalmente la plusvalenza viene calcolata considerando tutti i wallet come un'unica entità. Ad esempio:

- 01/01 compro 1 BTC sul **wallet 1** per 10.000 €;
- 01/02 compro 1 BTC sul **wallet 2** per 20.000 €;
- 01/03 vendo 1 BTC sul **wallet 1** per 30.000 €.

Il LIFO si applica come se tutto fosse avvenuto sullo stesso wallet: la plusvalenza è quindi di 10.000 €.

### Calcoli per gruppo wallet {#calcoli-per-gruppo-wallet}

Il programma prevede anche la possibilità di applicare il LIFO **per gruppo di wallet**. Servono due
operazioni.

Accendere in **Opzioni – Opzioni di calcolo** la voce **Costo di carico separato per gruppo wallet**:

![Opzione di calcolo per gruppo wallet](immagini/calcolo-plusvalenze-opzioni/03.png)

In **Opzioni – Gruppi wallet** scegliere il wallet e premere **Sposta in un altro gruppo**. Prima di confermare la finestra
dice come cambierebbero le plusvalenze e il W/RW (vedi [Spostare un
wallet](opzioni-calcolo-rw.html#spostare-un-wallet)):

![Spostare un wallet in un altro gruppo](immagini/calcolo-plusvalenze-opzioni/04.png)

Supponendo di mettere Binance nel **Gruppo 1** e Crypto.com nel **Gruppo 2**, l'esempio precedente
diventa:

- 01/01 compro 1 BTC su Binance (**Gruppo 1**) per 10.000 €;
- 01/02 compro 1 BTC su Crypto.com (**Gruppo 2**) per 20.000 €;
- 01/03 vendo 1 BTC su Binance (**Gruppo 1**) per 30.000 €.

In questo caso la plusvalenza calcolata è di 20.000 € (30.000 € − 10.000 €), perché i wallet appartenenti
al Gruppo 1 possono vendere solo cripto appartenute allo stesso gruppo.

### Trasferimenti tra wallet di proprietà {#trasferimenti-tra-wallet-di-proprietà}

**Con calcolo globale** i trasferimenti tra wallet di proprietà non vengono presi in considerazione: sono
completamente trasparenti.

**Con calcolo per gruppo wallet** il costo di carico della moneta uscita dal wallet di origine viene
trasferito su quello di destinazione (un po' come succede con gli scambi non rilevanti). Esempio:

- 01/01 compro 1 BTC sul **Gruppo 2** per 10.000 €;
- 01/02 compro 1 BTC sul **Gruppo 1** per 20.000 €;
- 01/03 sposto 1 BTC dal **Gruppo 2** al **Gruppo 1**;
- 01/04 vendo 1 BTC sul **Gruppo 1** per 30.000 €.

Il 01/03 viene caricato 1 BTC sul Gruppo 1 con costo di carico pari all'acquisto del 01/01, ovvero
10.000 €: la posizione viene chiusa sul Gruppo 2 e aperta sul Gruppo 1, esattamente come avviene per gli
scambi non rilevanti. Il 01/04 si realizza quindi una plusvalenza di **20.000 €**.

## La pagina Opzioni di calcolo {#le-opzioni-di-calcolo}

Le scelte su come si calcolano le plusvalenze sono in **Opzioni – Opzioni di calcolo**, divise in cinque sezioni: *Scambi e
movimenti*, *Deduzione delle commissioni*, *Anni fino al 2022*, *Prezzi* e *Velocità*. Una scelta vale subito e per tutti gli anni.

![La pagina Opzioni di calcolo](immagini/calcolo-plusvalenze-opzioni/13.png)

L'interruttore a sinistra accende e spegne un'opzione. Un clic sul nome la mostra a destra senza cambiarla, con:

- **che cosa succede** con l'opzione spenta e accesa, e per molte un esempio con i numeri
- **Con i tuoi movimenti**: come cambierebbe la plusvalenza di ogni anno del tuo archivio, prima di scegliere. Il programma
  rifà davvero i calcoli con l'altra scelta e poi rimette tutto com'era. Su un archivio molto grande ci vuole qualche secondo, e
  la prova parte solo premendo **Calcola la differenza**
- **Dove si vede**, per le opzioni che non cambiano le plusvalenze: nel quadro T/RT, nel W/RW o nei prezzi scaricati da adesso in poi
- **Dichiarazioni presentate**: con quale scelta erano state preparate le dichiarazioni che hai segnato come presentate, se in
  archivio è scritto. I loro numeri non cambiano

Dopo una scelta una striscia in alto dice com'era e com'è la plusvalenza, e **Rimetti com'era** torna indietro. Con **Cambiate da
te** restano in elenco solo le opzioni diverse da quelle di norma, e la ricerca trova anche i nomi che le opzioni avevano prima.

Se un'opzione presentata ha un asterisco, la dichiarazione è di una versione fino alla 1.0.67.02: per due opzioni (i trasferimenti
nel W/RW e l'anno del cashback come euro) quelle versioni potevano scrivere in archivio una scelta diversa da quella usata nel
calcolo.

Le pagine **Rewards**, **Calcolo W/RW** ed **E-Money Token** di *Opzioni* funzionano nello stesso modo.

### Che cosa dicono le fonti di una scelta {#fonti-opzioni}

**Il riquadro arancione** *Non conforme alla Circolare 30/E* compare solo quando la circolare 30/E del 2023 dice il contrario della scelta, e
indica la pagina da leggere:

| Scelta | Che cosa dice la circolare |
|---|---|
| *Deduzione delle commissioni* su *Sempre* | Per le operazioni dal 2023 i costi inerenti l'acquisto e la cessione non si considerano (pagina 50) |
| *Ogni scambio fra cripto genera plusvalenza* accesa | Dal 2023 lo scambio di una cripto-valuta con un'altra non è un realizzo (pagina 47) |
| *Ogni scambio fra cripto genera plusvalenza, fino al 2022* spenta | La conversione di una cripto-valuta con un'altra è trattata come quella in euro (pagina 33) |
| *Verifica della soglia dei 51.645,69 euro* spenta | Sotto la soglia le cessioni a pronti di norma non danno redditi imponibili, e le minusvalenze non si deducono (pagine 32 e 33) |
| *Staking* a costo zero, in *Rewards* | Dal 2023 lo staking si tassa per intero, nell'anno in cui si riceve (pagina 51) |

Nessuna di queste è la scelta di norma. Se guardi la scelta opposta, una riga ti dice già che l'altra non è conforme.

**Una riga grigia** compare quando le fonti non si pronunciano, o parlano solo di un caso vicino. Succede per esempio con le commissioni dei
trasferimenti, con gli NFT delle posizioni di liquidità, con il costo di carico separato per gruppo wallet e con gli airdrop.

### Dove restano scritte le scelte {#scelte-nelle-stampe}

I PDF dei quadri T e RT hanno in fondo la pagina *Opzioni scelte per il calcolo*, e le stesse scelte restano nell'archivio della
dichiarazione. Queste cinque si scrivono solo negli anni in cui contano, cioè se i tuoi movimenti le usano:

| Scelta | Quando si scrive |
|---|---|
| Scambi fra cripto fino al 2022 | se fino a quell'anno hai scambi fra cripto con le stesse caratteristiche, fatti entro il 2022 |
| Premi a costo di carico zero, fino al 2022 | se è accesa e fino a quell'anno hai premi ricevuti entro il 2022 |
| Lascia fuori i movimenti non classificati | se è accesa e fino a quell'anno ci sono depositi o prelievi non classificati |
| Costo unico negli scambi con più monete | se è accesa e fino a quell'anno hai scambi con più monete insieme |
| Le commissioni non generano plusvalenza | se è accesa e in quell'anno hai pagato commissioni in cripto |

Le prime quattro valgono anche per gli anni dopo, perché cambiano i costi di carico di quello che vendi più avanti.

Fino alla versione 1.0.67 queste scelte non erano scritte, e per gli anni fino al 2022 il PDF diceva che gli scambi fra cripto con le stesse
caratteristiche non erano rilevanti anche quando il calcolo li contava. I numeri erano giusti. Una dichiarazione già presentata resta com'è, e
non risulta diversa per questo motivo. Per avere la pagina corretta in una dichiarazione ancora in preparazione si preme *Ricalcola* in
[Le mie dichiarazioni](le-mie-dichiarazioni.html).

## Scambi con più monete insieme {#scambi-piu-monete}

In uno scambio si possono cedere più monete per riceverne una, per esempio convertendo i piccoli saldi o versando in una pool. Oppure cederne
una e riceverne più d'una, per esempio ritirando dalla pool. Il programma lo divide in più righe, ognuna con una moneta che esce e una che
entra, e con le quantità in proporzione al valore.

Il costo di carico totale è sempre giusto. Come si divide fra le righe lo decide l'opzione **Costo unico negli scambi con più monete** di
**Opzioni – Opzioni di calcolo**, spenta di norma:

- **Spenta**: ogni riga porta il costo della sua moneta. Le unità ricevute possono avere costi diversi, e quale esce per prima dipende
  dall'ordine delle righe
- **Accesa**: ogni unità di una moneta ha lo stesso costo, sia quando la cedi sia quando la ricevi

Il totale delle plusvalenze è lo stesso. Cambia in quale vendita si vede, quindi può cambiare l'anno.

La circolare 30/E parla solo dello scambio di una moneta con un'altra: dice che il costo di quella ceduta passa a quella ricevuta. Nessuna
fonte dice come dividerlo quando le monete sono di più.

### Più monete in una {#piu-monete-in-una}

Cedi 0,02 BTC e 0,2 ETH, e ricevi 10 SOL.

| Data | Operazione | Valore | Costo, spenta | Costo, accesa |
|---|---|---|---|---|
| 2023 | compri 0,02 BTC | 500 € | 500 € | 500 € |
| 2023 | compri 0,2 ETH | 300 € | 300 € | 300 € |
| 2024 | 0,02 BTC in 7,5 SOL | 1.500 € | 500 € | 600 € |
| 2024 | 0,2 ETH in 2,5 SOL | 500 € | 300 € | 200 € |

Con l'opzione accesa i 10 SOL costano 800 €, cioè 80 € l'uno.

| Vendite del 2025 | Spenta | Accesa |
|---|---|---|
| 2,5 SOL a 500 € | 500 − 300 = **200 €** | 500 − 200 = **300 €** |
| 7,5 SOL a 1.500 € | 1.500 − 500 = **1.000 €** | 1.500 − 600 = **900 €** |
| Totale | 1.200 € | 1.200 € |

### Una moneta in più d'una {#una-moneta-in-piu}

Hai 2 LP, il token di una pool, comprati in due volte. Li cedi insieme e ricevi ETH e DAI, che valgono 2.000 € ciascuno.

| Data | Operazione | Valore | Costo, spenta | Costo, accesa |
|---|---|---|---|---|
| 2023 | compri 1 LP | 500 € | 500 € | 500 € |
| 2023 | compri 1 LP | 1.500 € | 1.500 € | 1.500 € |
| 2024 | 1 LP in 2.000 DAI | 2.000 € | 1.500 € | 1.000 € |
| 2024 | 1 LP in 1 ETH | 2.000 € | 500 € | 1.000 € |

| Vendite del 2025 | Spenta | Accesa |
|---|---|---|
| 2.000 DAI a 2.000 € | 2.000 − 1.500 = **500 €** | 2.000 − 1.000 = **1.000 €** |
| 1 ETH a 2.500 € | 2.500 − 500 = **2.000 €** | 2.500 − 1.000 = **1.500 €** |
| Totale | 2.500 € | 2.500 € |

### Se una delle monete è un E-Money token {#piu-monete-emoney}

Ogni riga segue le sue regole: quella con l'E-Money token genera plusvalenza, l'altra no. Il costo si divide allo stesso modo.

**Fra le monete ricevute.** Gli stessi 2 LP dell'esempio di prima danno 1 ETH e 2.000 EURC.

| | Spenta | Accesa |
|---|---|---|
| 2024: 1 LP in 2.000 EURC | 2.000 − 500 = **1.500 €** | 2.000 − 1.000 = **1.000 €** |
| 2025: vendi 1 ETH a 2.500 € | 2.500 − 1.500 = **1.000 €** | 2.500 − 1.000 = **1.500 €** |
| Totale | 2.500 € | 2.500 € |

**Fra le monete cedute.** 1 ETH costato 1.000 € e 2.000 EURC costati 2.000 € danno 2 LP. Il costo è di 3.000 €, quindi 1.500 € l'uno.

| Vendite del 2025 | Spenta | Accesa |
|---|---|---|
| 1 LP a 2.200 € | 2.200 − 2.000 = **200 €** | 2.200 − 1.500 = **700 €** |
| 1 LP a 2.200 € | 2.200 − 1.000 = **1.200 €** | 2.200 − 1.500 = **700 €** |
| Totale | 1.400 € | 1.400 € |

### Da sapere sul costo unico {#da-sapere-costo-unico}

- Riguarda le righe che ha diviso il programma, anche quelle importate prima. Due scambi diversi nello stesso secondo restano separati
- Nei file di Binance le operazioni dello stesso secondo non si distinguono: il programma le legge come uno scambio solo, e lo stesso fa il
  costo unico
- Più cripto vendute insieme in euro, o comprate insieme con euro, hanno già ognuna il suo costo: lì non cambia niente
- Se manca una parte degli acquisti, manca in proporzione su ogni riga
- Le commissioni da dedurre che le monete portano con sé si dividono come il costo
- *Giacenze a data* e il quadro T/RT usano i costi divisi. Il W/RW non cambia
- La scheda del movimento in *Transazioni*, il suo dettaglio e il *Dettaglio LiFo* dicono da dove viene il costo: i lotti di tutte le monete
  cedute, il totale e quanto ne va a quella riga. Se una delle righe ha realizzato, il conto ha anche la sua plusvalenza, perché quella parte
  entra al valore e non al costo di prima. In tabella uno scambio con più monete si riconosce anche con l'opzione spenta, vedi
  [Gli scambi con più monete](transazioni-crypto.html#scambi-piu-monete)

## Deduzione delle commissioni {#deduzione-commissioni}

Una commissione ha due effetti distinti:

- **pagarla in cripto** è una vendita di quella cripto, con la sua plusvalenza. Lo decide l'opzione *Le commissioni non generano
  plusvalenza*
- **dedurla** vuol dire togliere il suo valore dalla plusvalenza dell'operazione per cui è stata pagata. Lo decide la sezione
  *Deduzione delle commissioni* di **Opzioni – Opzioni di calcolo**

Le scelte sono cinque:

- **Mai**: nessuna commissione riduce la plusvalenza
- **Fino al 2022**: è quella di norma. Contano le operazioni fino al 31/12/2022. Una moneta comprata prima e venduta dal 2023 torna al costo senza
  commissione
- **Fino al 2022, anche se vendi dopo**: la commissione di un acquisto fatto entro il 31/12/2022 si toglie anche se vendi dal 2023. Le
  commissioni pagate dal 2023 non contano
- **Sempre**: in tutti gli anni
- **Solo scambi senza plusvalenza**: in tutti gli anni, ma solo le commissioni degli scambi che non generano plusvalenza. Quelle di acquisti,
  vendite e altri scambi non contano mai. Vedi [Solo gli scambi senza plusvalenza](#solo-scambi)

**Un'installazione nuova parte da *Fino al 2022***, perché per quegli anni le fonti qui sotto mettono le commissioni nel costo. Lo stesso
vale per un profilo nuovo, se non copi le opzioni di calcolo da un altro.

**Chi usava già il programma resta su *Mai***, anche dopo un aggiornamento o il ripristino di un backup di prima. Così gli anni già dichiarati
non cambiano da soli. La pagina lo dice, e prima di scegliere mostra come cambierebbe la plusvalenza di ogni anno.

Se in un'installazione nuova rimetti i movimenti di un backup di prima **senza le sue opzioni di calcolo**, la scelta torna su *Mai* lo stesso,
e il programma lo dice. Se invece la deduzione l'avevi già scelta tu, resta la tua.

Una commissione pagata in cripto si deduce al suo valore. Se hai scelto che le commissioni non generano plusvalenza si deduce invece quello
che ti è costata la moneta usata, vedi [Valore o costo di carico](#valore-o-costo).

Se scegli di dedurle si può accendere anche **Anche le commissioni dei trasferimenti**, per quelle pagate per spostare le monete fra i tuoi
wallet. Vale per gli stessi anni, e di norma è spenta. Vedi [I trasferimenti fra i tuoi wallet](#commissioni-trasferimenti).

### Che cosa dicono le fonti {#fonti-commissioni}

I testi sono nella pagina **Normative** del programma, dove si possono leggere e cercare.

**Operazioni fino al 31/12/2022**

| Fonte | Che cosa dice |
|---|---|
| Legge 197/2022 (Legge di Bilancio 2023), articolo 1, comma 127 | Per le operazioni su cripto-attività eseguite prima del 2023, la plusvalenza si calcola con l'articolo 68, comma 6, del TUIR |
| TUIR (D.P.R. 917/1986), articolo 68, comma 6 | Il costo di acquisto è «aumentato di ogni onere inerente alla loro produzione», esclusi gli interessi passivi |
| Circolare 30/E del 27/10/2023, pagina 50 | Fra i costi inerenti del comma 6 indica «bolli, commissioni, imposte» |

**Operazioni dal 2023**

| Fonte | Che cosa dice |
|---|---|
| TUIR, articolo 68, comma 9-bis | La plusvalenza è la differenza fra il corrispettivo e «il costo o il valore di acquisto» |
| Circolare 30/E del 27/10/2023, pagina 50 | Il comma 9-bis «non consente di tener conto nella determinazione dei redditi diversi derivanti dalle cripto-attività dei costi inerenti l'acquisto e la cessione» |
| Istruzioni di Redditi Persone fisiche 2024, fascicolo 2, pagina 36 | Il comma 9-bis si applica alle plusvalenze «realizzate a decorrere dal 1° gennaio 2023» |

**Come si applica il comma 6 ai titoli.** La prassi che lo spiega parla di titoli e valute, non di cripto-attività:

| Fonte | Che cosa dice |
|---|---|
| Circolare 165/E del 24/06/1998 (Ministero delle finanze), paragrafo 2.3.2 | Il contribuente può portare ad aumento del costo di acquisto gli oneri strettamente inerenti all'acquisto, fra cui «le commissioni d'intermediazione» |
| Circolare 165/E del 24/06/1998, paragrafo 3.3.4 | Non rilevano gli oneri non strettamente inerenti, in particolare quelli del «rapporto di custodia ed amministrazione dei titoli» |
| Risposta a interpello 344 dell'11/09/2020, pagina 6 | Le commissioni di vendita sono «costi inerenti all'operazione in quanto incidenti in diminuzione del corrispettivo effettivamente percepito», e aumentano il costo delle azioni vendute |
| Istruzioni di Redditi Persone fisiche 2023, fascicolo 2, pagina 30 | Fra gli oneri che aumentano il costo ci sono «le commissioni d'intermediazione» |

**Che cosa le fonti non dicono.** In questi punti il programma fa una scelta:

- **Comprato entro il 2022 e venduto dopo**: nessuna fonte parla di questo caso, e ci sono due letture. Con la prima conta la data della
  vendita, che segue già il comma 9-bis: è la scelta *Fino al 2022*. Con la seconda la commissione è entrata nel costo quando è stata
  pagata, con le regole di allora, e ci resta: è la scelta *Fino al 2022, anche se vendi dopo*.
- **Sempre**: per le operazioni dal 2023 è il contrario di quello che dice la circolare 30/E. La pagina delle opzioni lo scrive in un
  riquadro, prima e dopo la scelta.
- **Solo scambi senza plusvalenza**: la circolare 30/E non parla delle commissioni di questi scambi. Dice che la moneta ricevuta prende il
  valore di carico di quella ceduta (pagina 47), e che dal 2023 i costi inerenti l'acquisto e la cessione non si considerano (pagina 50).
  Dedurle dal 2023 non segue questa regola, come per *Sempre*. Fino al 2022 il comma 6 ammette anche gli oneri di acquisti e vendite, che
  questa scelta lascia fuori.
- **Scambi**: nessuna fonte dice se la commissione segue la moneta ceduta o quella ricevuta.
- **Trasferimenti fra i tuoi wallet**: nessuna fonte dice come trattare le loro commissioni. La circolare 165/E lascia fuori gli oneri non
  strettamente inerenti, come quelli di custodia, e di norma il programma fa lo stesso. Chi le considera un costo delle monete spostate può
  aggiungerle con *Anche le commissioni dei trasferimenti*.

### Dove si toglie la commissione {#dove-si-toglie}

Per acquisti e vendite il programma fa come per i titoli. Per gli scambi segue la moneta con cui la commissione è pagata:

| Commissione pagata per | Quando riduce la plusvalenza |
|---|---|
| Una vendita in euro | In quella vendita |
| Un acquisto in euro | Quando vendi quello che hai comprato, in proporzione alla quantità |
| Uno scambio che genera plusvalenza | Nello scambio, insieme alla moneta che cedi |
| Uno scambio che genera plusvalenza, se un exchange la prende nella moneta che cedi | Quando vendi la moneta ricevuta |
| Uno scambio che non genera plusvalenza | Quando vendi la moneta ricevuta |
| Un trasferimento fra i tuoi wallet, con la scelta accesa | Quando vendi le monete spostate |

Il gas di una transazione su un wallet DeFi riduce sempre la plusvalenza dello scambio, in qualunque moneta sia pagato.

**Esempio 1: comprato e venduto entro il 2022.** Nel 2021 compri 1 ETH a 1.000 € e paghi 10 € di commissione. Nel 2022 lo vendi a
1.500 € e ne paghi 15.

| | Mai | Fino al 2022 | Fino al 2022, anche se vendi dopo | Sempre |
|---|---|---|---|---|
| Ricavo | 1.500 € | 1.500 € | 1.500 € | 1.500 € |
| Costo di carico | 1.000 € | 1.000 € | 1.000 € | 1.000 € |
| Commissione dell'acquisto | non conta | 10 € | 10 € | 10 € |
| Commissione della vendita | non conta | 15 € | 15 € | 15 € |
| **Plusvalenza** | **500 €** | **475 €** | **475 €** | **475 €** |

**Esempio 2: comprato entro il 2022 e venduto dopo.** Gli stessi importi, ma la vendita è del 2024.

| | Mai | Fino al 2022 | Fino al 2022, anche se vendi dopo | Sempre |
|---|---|---|---|---|
| Ricavo | 1.500 € | 1.500 € | 1.500 € | 1.500 € |
| Costo di carico | 1.000 € | 1.000 € | 1.000 € | 1.000 € |
| Commissione dell'acquisto | non conta | non conta | 10 € | 10 € |
| Commissione della vendita | non conta | non conta | non conta | 15 € |
| **Plusvalenza** | **500 €** | **500 €** | **490 €** | **475 €** |

Con *Solo scambi senza plusvalenza* questi due esempi danno i numeri di *Mai*, perché non ci sono scambi.

### Solo gli scambi senza plusvalenza {#solo-scambi}

Con questa scelta la commissione di uno scambio che non genera plusvalenza segue la moneta ricevuta, come il costo di carico. Si toglie
quando quella moneta esce con una vendita, o con uno scambio che genera plusvalenza. Le altre commissioni non riducono niente, in nessun anno.

**Esempio 3.** Nel 2023 compri 1 ETH a 1.000 € e paghi 10 € di commissione. Nel 2024 lo scambi con 0,05 BTC, con uno scambio che non genera
plusvalenza, e ne paghi 15. Nel 2025 vendi i BTC a 2.500 € e ne paghi 25.

| | Mai | Solo scambi senza plusvalenza | Sempre |
|---|---|---|---|
| Ricavo | 2.500 € | 2.500 € | 2.500 € |
| Costo di carico | 1.000 € | 1.000 € | 1.000 € |
| Commissione dell'acquisto | non conta | non conta | 10 € |
| Commissione dello scambio | non conta | 15 € | 15 € |
| Commissione della vendita | non conta | non conta | 25 € |
| **Plusvalenza del 2025** | **1.500 €** | **1.485 €** | **1.450 €** |

- **Quali scambi**: lo decidono le opzioni sugli scambi e la tabella degli E-Money token. Di norma fino al 2022 ogni scambio fra cripto
  genera plusvalenza, quindi le commissioni di quegli anni non contano.
- **Una commissione per più scambi**, come il gas di una transazione che ne contiene due, si divide in base al valore. Se uno dei due genera
  plusvalenza, la sua parte non si deduce.
- **I trasferimenti** hanno la loro scelta, che vale anche con questa.

### I trasferimenti fra i tuoi wallet {#commissioni-trasferimenti}

Con *Anche le commissioni dei trasferimenti* accesa, la commissione segue le monete spostate e si toglie quando le vendi. Vale per il gas,
per la commissione di prelievo di un exchange e per quella che il programma ricava quando arriva meno di quanto è partito.

**Esempio 4: sposti tutto.** Compri 1 ETH a 1.000 €, lo sposti su un altro wallet pagando 8 € e lo vendi a 1.500 €.

| | Spenta | Accesa |
|---|---|---|
| Ricavo | 1.500 € | 1.500 € |
| Costo di carico | 1.000 € | 1.000 € |
| Commissione del trasferimento | non conta | 8 € |
| **Plusvalenza** | **500 €** | **492 €** |

**Esempio 5: ne sposti una parte.** Compri 10 monete a 100 € l'una e ne sposti 1 pagando 8 €. Vendi prima 1 moneta a 150 € e poi le altre 9
a 1.350 €. Gli 8 € sono della moneta spostata, e il LiFo la usa per prima.

| | Vendita di 1 moneta | Vendita delle altre 9 | Totale |
|---|---|---|---|
| Ricavo | 150 € | 1.350 € | 1.500 € |
| Costo di carico | 100 € | 900 € | 1.000 € |
| Commissione del trasferimento | 8 € | 0 € | 8 € |
| **Plusvalenza** | **42 €** | **450 €** | **492 €** |

Quali monete hai spostato lo dice il LiFo: sono le ultime comprate, per la quantità del trasferimento. Vale sia con i wallet insieme sia con il
costo di carico separato per gruppo. Se mancano gli acquisti di quelle monete la commissione non si può legare a niente, e non si deduce.

### Valore o costo di carico {#valore-o-costo}

Quanto si deduce di una commissione pagata in cripto dipende dall'opzione *Le commissioni non generano plusvalenza*:

- **Spenta**: pagare è una vendita, e la differenza fra il valore e il costo della moneta usata è una plusvalenza. Si deduce il valore
- **Accesa**: pagare non è una vendita. Si deduce il costo di carico della moneta usata, cioè quello che hai speso davvero

In tutti e due i casi il totale è quello degli euro entrati meno quelli usciti. Cambia l'anno in cui si vede.

**Esempio 6.** Nel 2023 compri 1 ETH a 1.000 € e 0,1 BNB a 10 €. Nel 2024 scambi l'ETH con 0,05 BTC, con uno scambio che non genera
plusvalenza, e paghi la commissione con gli 0,1 BNB, che ora valgono 20 €. Nel 2025 vendi i BTC a 2.500 €. La deduzione è su *Sempre*.

| | Spenta | Accesa |
|---|---|---|
| 2024: plusvalenza sui BNB, 20 € − 10 € | 10 € | 0 € |
| 2025: ricavo dei BTC | 2.500 € | 2.500 € |
| Costo di carico | 1.000 € | 1.000 € |
| Commissione dedotta | 20 € | 10 € |
| Plusvalenza del 2025 | 1.480 € | 1.490 € |
| **Totale dei due anni** | **1.490 €** | **1.490 €** |

Gli euro usciti sono 1.010, quelli entrati 2.500: la differenza è 1.490 €.

**Quando costo e valore coincidono** le due strade sono uguali. Succede con le commissioni in euro, e con quelle pagate nella moneta appena
comprata in euro o ricevuta con uno scambio che genera plusvalenza.

**Se la moneta usata è in perdita** il costo è più alto del valore, e con l'opzione accesa si deduce di più: i BNB pagati 30 € e usati quando
ne valgono 20 riducono la plusvalenza di 30 €.

**Se manca l'acquisto della moneta usata** il suo costo è zero, e con l'opzione accesa non c'è niente da dedurre.

### Da sapere sulla deduzione {#da-sapere-deduzione}

- Contano solo le commissioni **collegate** alla loro operazione. Le importazioni le collegano da sole. Quelle importate con le prime
  versioni si collegano da *Opzioni – Pulizie* o in *Transazioni*, con il tasto destro. La pagina dice quante se ne deducono e quante
  restano fuori.
- Quelle dei trasferimenti si deducono solo con la loro scelta accesa. Serve che i due movimenti siano classificati come trasferimento.
- Quelle dei prelievi non classificati, o classificati in un altro modo, non si deducono.
- Quelle dei derivati sono già un onere dei derivati, e questa opzione non le tocca.
- Se manca il prezzo di una commissione da dedurre, il quadro T/RT la segnala. Quando si deduce il costo il prezzo non serve, e non la
  segnala.
- I costi di carico non cambiano, quindi *Giacenze a data* e il W/RW restano uguali. Nel quadro T/RT le commissioni dedotte sono
  comprese nei costi. In *Transazioni* il conto della plusvalenza le mostra in una riga loro.
- Negli anni in cui l'opzione ha tolto qualcosa, la scelta e quanto si è tolto sono scritti nei PDF dei quadri T e RT, nella pagina delle
  opzioni. Se si deduce il costo, c'è scritto. La scelta è anche nell'archivio della dichiarazione e nel report in HTML. I PDF dei quadri W e RW non ne parlano, perché i loro
  valori non cambiano.

### Da dove viene una commissione dedotta {#origine-commissioni}

Una moneta venduta può portare con sé le commissioni di acquisti e scambi precedenti, anche molti. Il programma le elenca una per una.

**Da una vendita.** In *Transazioni* la scheda del movimento ha la riga *Commissioni dedotte*, e **Da dove vengono le commissioni** apre
l'elenco. Lo stesso pulsante è nella finestra *Dettaglio LiFo*. Per ogni commissione si legge quando e per che cosa è stata pagata,
quanto è costata e quanto se n'è tolto in quella vendita, dalla parte più grande. Quando si deduce il costo la colonna si chiama *Costo*.
Il totale è quello tolto dalla plusvalenza.

![Le commissioni dedotte in una vendita](immagini/calcolo-plusvalenze-opzioni/14.png)

**Da una commissione.** Sulla riga di una commissione il pulsante è **Dove si deduce**, e nell'elenco di una vendita è **Segui la
commissione**. Si vede dove è andata, divisa in parti che sommano sempre a quanto è stato pagato:

- **Già dedotta**: tolta dalla plusvalenza di una vendita
- **Ancora con la moneta**: si toglierà quando venderai quello che resta
- **Non si deduce più**: la moneta è uscita senza plusvalenza, per esempio con una donazione, oppure la scelta è *Fino al 2022* e la
  vendita è di dopo. Per un trasferimento può anche dire che mancano gli acquisti delle monete spostate. *La moneta era già uscita* vuol
  dire che l'avevi già venduta tutta quando è arrivata la commissione. Con *Solo scambi senza plusvalenza* c'è anche la parte di una
  commissione pagata insieme per un'altra operazione
- **Nel costo di altre commissioni**: compare solo quando si deduce il costo. La moneta che portava questa commissione è servita a pagarne
  un'altra, e ora fa parte del suo costo

![Dove è andata una commissione](immagini/calcolo-plusvalenze-opzioni/15.png)

Se una commissione non si deduce, la finestra dice perché.

**Esempio.** Compri A pagando 10 € di commissione. Poi scambi tutta A con 4 B, con uno scambio che non genera plusvalenza, e ne paghi
15. Vendi 1 B e più avanti le altre 3.

| Commissione | Pagata | Tolta vendendo 1 B | Tolta vendendo 3 B |
|---|---|---|---|
| Acquisto di A | 10,00 € | 2,50 € | 7,50 € |
| Scambio di A con B | 15,00 € | 3,75 € | 11,25 € |
| **Totale** | **25,00 €** | **6,25 €** | **18,75 €** |

**Nell'Excel del quadro T/RT** il foglio *Commissioni dedotte* ha una riga per commissione, con quanto se n'è tolto in quell'anno.
L'ultima riga è l'arrotondamento, perché ogni plusvalenza si arrotonda al centesimo. Il totale coincide con le commissioni comprese nei
costi del quadro.

## Derivati: come vengono calcolati {#derivati}

> **Funzione in bozza.** La gestione dei derivati è ancora in versione di prova e può cambiare con le prossime
> versioni, anche nei valori calcolati.

Una visione d'insieme, con i rimandi a tutte le parti dei manuali che riguardano i derivati, è in
[I derivati nel programma](derivati.html).

I redditi da contratti derivati (perpetui, futures), anche quando il sottostante è una cripto-attività, sono redditi
diversi di natura finanziaria (art. 67, comma 1, lettera c-quater, del TUIR, circolare 30/E del 27/10/2023, paragrafo
2.3.2). Non si compensano con le plusvalenze da cripto-attività.

Il programma gestisce i perpetui e i futures. Le opzioni non sono ancora gestite (vedi più sotto).

**Come si classificano.**

- Profitti, perdite, funding, commissioni e bonus dei derivati appena importati nascono già **classificati come
  derivati** (accredito o addebito da derivati).
- Quelli già in archivio si classificano con la voce *Classifica come derivato* del menu dei movimenti.
- Un movimento importato con la data in un anno che ha una dichiarazione presentata resta da classificare,
  per non cambiare i valori di quell'anno. Alla fine dell'importazione il programma chiede se classificarlo comunque.

**Dove va il risultato.**

- Nella colonna *Derivati* della tabella dei movimenti, separato dalle plusvalenze delle cripto-attività.
- Nel **quadro T/RT** (vedi [Derivati nei quadri T e RT](#derivati-quadri)).
- Il valore del conto derivati va invece nel quadro W/RW, con il codice 9 (vedi [Il conto derivati](#conto-derivati)).

**LIFO o profitto dell'exchange.** Per i perpetui e i futures di OKX e di Bybit (conto Derivati e Unified Trading
Account) il reddito è il differenziale calcolato in LIFO sulla chiusura di ogni posizione. Vale per le posizioni in cui i
prezzi di esecuzione ricostruiscono il profitto che l'exchange dichiara.

Altrimenti resta il profitto dell'exchange: per esempio con prezzi in un'unità diversa, o con la chiusura di una
posizione aperta prima del primo file. Per Bybit serve reimportare i file: i token dei contratti si aggiungono ai
movimenti già importati.

**Derivati regolati in valuta.** Un derivato regolato in euro o in un'altra valuta FIAT (il profitto o la perdita
accreditati o addebitati direttamente in valuta) si classifica allo stesso modo. Il suo risultato è il valore in euro del
movimento e va nella colonna *Derivati* e nel quadro T/RT, senza nessun effetto sulle cripto-attività.

Per una valuta diversa dall'euro il valore è quello del giorno del movimento. Un eventuale guadagno sul cambio dopo
l'accredito non fa parte dei derivati.

**Il funding** pagato o incassato su una posizione aperta conta nell'anno in cui è pagato o incassato, anche se la
posizione si chiude in un anno successivo. Passa davvero da un trader all'altro e non torna indietro, a differenza del
margine e del risultato non ancora realizzato.

È una scelta del programma, perché nessuna fonte ufficiale parla del funding, ed è dichiarata nelle note del quadro T/RT.

**Vedere tutto il giro.** La voce *Mostra il giro del movimento* del menu dei movimenti (sottomenu *Analizza*) elenca i
movimenti legati a quello scelto, ciascuno con una riga che dice cos'è:

- per una posizione su derivati sono tutti i movimenti dall'apertura alla chiusura: token del contratto, margine
  parcheggiato e restituito, profitti, perdite, commissioni, funding, conguagli e rientri del margine,
- per gli altri movimenti sono quelli della stessa operazione e quelli collegati da una classificazione (trasferimenti,
  scambi differiti, commissioni collegate).

È solo consultazione: dal menu delle righe non si modifica nulla. Le posizioni ancora aperte a una data si vedono con il
pulsante *Contratti aperti* della scheda [Giacenze a data](giacenze-a-data.html#contratti-aperti).

**Le opzioni (call e put) non sono ancora gestite**, da nessun exchange: saranno integrate in una versione futura. Le
righe delle opzioni scaricate dalle API di OKX entrano marcate come derivati, ma:

- nessuna è stata verificata su dati reali,
- la scadenza e l'esercizio non diventano movimenti,
- il premio non segue un calcolo per contratto.

Il risultato delle opzioni che compare nel programma può quindi essere incompleto o sbagliato.

**Il doppio effetto.** Ogni movimento classificato come derivato ha due effetti:

1. **lato derivati**: il provento o l'onere vale la quantità di moneta accreditata o addebitata al suo **valore
   in euro nel momento** del movimento. Il costo di carico non entra in questo calcolo.
2. **lato cripto**: la moneta accreditata entra nel LIFO al valore del momento, quindi senza plusvalenza. La moneta
   addebitata esce come una **cessione**, con plusvalenza o minusvalenza cripto pari al valore del momento meno il
   suo costo di carico LIFO.

Negli esempi 7 e 8 il margine resta una cripto-attività: è denaro dell'utente vincolato a garanzia della posizione. Una
perdita si paga con il margine, e alla chiusura ne torna solo la parte non consumata. Quando il margine passa a un conto
derivati separato valgono le regole di [Il conto derivati](#conto-derivati).

### Esempio 7 – Perdita pagata con il proprio margine {#esempio-7--perdita-margine}

1. Acquisto di **100 USDC** a **0,95 €** l'uno, per **95,00 €**.
2. Apertura di una posizione con i 100 USDC come margine.
3. Chiusura in perdita di **50 USDC**, quando 1 USDC vale **0,90 €**. Tornano 50 USDC.

Al punto **3**:

- onere dei derivati: 50 × 0,90 € = **−45,00 €**
- cessione cripto dei 50 USDC usati per pagare la perdita: valore 50 × 0,90 € = 45,00 €, costo di carico
  50 × 0,95 € = 47,50 €, minusvalenza cripto 45,00 € − 47,50 € = **−2,50 €**

Le due voci insieme danno −47,50 €, cioè quanto erano costati i 50 USDC persi. I 50 USDC che tornano non
sono ceduti: restano nel LIFO con il loro costo di carico, 50 × 0,95 € = 47,50 €.

Con una stablecoin il lato cripto è quasi sempre piccolo: è la sola variazione del cambio dollaro/euro fra
l'acquisto e la perdita. Il grosso è l'onere dei derivati.

### Esempio 8 – Perdita pagata con un bonus dell'exchange {#esempio-8--perdita-bonus}

Stessi prezzi dell'esempio 7, ma i 100 USDC di margine sono un **bonus** accreditato dall'exchange, che lo
usa per pagare perdite, commissioni e funding prima dei fondi dell'utente. Il programma tratta il bonus come un
provento quando arriva e il suo recupero da parte dell'exchange come un onere.

1. Accredito di un bonus di **100 USDC**, quando 1 USDC vale **0,95 €**.
2. Apertura di una posizione con il bonus come margine.
3. Chiusura in perdita di **50 USDC**, pagata dal bonus, quando 1 USDC vale **0,90 €**.
4. L'exchange riprende i **50 USDC** di bonus rimasti, quando 1 USDC vale ancora **0,90 €**.

Al punto **1**: provento dei derivati 100 × 0,95 € = **+95,00 €**. I 100 USDC entrano nel LIFO al valore del
momento, con costo di carico 95,00 €, senza plusvalenza cripto.

Al punto **3**: onere dei derivati 50 × 0,90 € = **−45,00 €**. Cessione cripto: valore 45,00 €, costo di
carico 50 × 0,95 € = 47,50 €, minusvalenza cripto **−2,50 €**.

Al punto **4**: onere dei derivati 50 × 0,90 € = **−45,00 €**. Cessione cripto: valore 45,00 €, costo di
carico 47,50 €, minusvalenza cripto **−2,50 €**.

| Movimento | Derivati | Cripto-attività |
|---|---|---|
| 1. Accredito del bonus | +95,00 € | 0,00 € |
| 3. Perdita pagata dal bonus | −45,00 € | −2,50 € |
| 4. Recupero del bonus rimasto | −45,00 € | −2,50 € |
| **Totale** | **+5,00 €** | **−5,00 €** |

Insieme le due colonne danno **0,00 €**: l'utente non aveva niente e non ha niente. Il +5,00 € e il −5,00 €
nascono solo dal cambio del dollaro fra l'accredito (0,95 €) e le uscite (0,90 €). Con il prezzo fermo a
0,95 € sarebbe tutto a zero: derivati +95,00 € − 47,50 € − 47,50 € = 0, cripto 0.

Le due colonne stanno in categorie di reddito diverse, quindi nel calcolo non si compensano fra loro.

Se la perdita consuma tutto il bonus non c'è recupero. Al punto **3** la perdita è di 100 USDC: onere dei
derivati 100 × 0,90 € = −90,00 €, cessione cripto con valore 90,00 € e costo di carico 95,00 €, minusvalenza
cripto −5,00 €. I totali sono gli stessi: derivati +95,00 € − 90,00 € = +5,00 €, cripto −5,00 €.

Fra la chiusura e il recupero i 50 USDC di bonus restano nel LIFO e nelle giacenze, anche se non sono
prelevabili.

### Il conto derivati {#conto-derivati}

Il programma tratta il conto derivati come **parte del derivato**, e non c'è un'opzione per cambiare.

Un'altra lettura considera il margine con cui si apre una posizione una **cripto-attività**, denaro dell'utente vincolato a
garanzia (circolare 165/E sui margini), con il passaggio al conto derivati senza effetti fiscali. Il programma la sa
calcolare ma per ora non la offre, perché dà un quadro W/RW più difficile da sostenere.

Il conto derivati conta come parte del derivato così:

- il passaggio di cripto-attività dal conto spot al conto derivati è una **cessione** al valore del momento, con la sua
  plusvalenza o minusvalenza cripto,
- dentro il conto le cripto-attività hanno un costo proprio, quello del momento in cui sono entrate,
- il rientro nel conto spot dà un **reddito da derivati** pari al valore del momento meno quel costo, e le monete
  rientrano nello spot al valore del momento,
- una perdita, una commissione o un funding pagati dal conto derivati sono un onere da derivati pari al costo delle
  monete che escono dal conto, senza nessuna cessione cripto,
- un movimento su derivati del conto ancora da classificare (per esempio uno importato in un anno con la dichiarazione
  presentata, che il programma lascia da classificare) conta già come accredito o addebito da derivati, perché il conto
  è parte del derivato e quello che vi entra o esce non è una cripto-attività.

Per i movimenti ancora da classificare del conto:

- una commissione conta sempre,
- un deposito o un prelievo conta solo se i movimenti non classificati entrano nel calcolo, come ogni altro movimento da
  classificare.

Fuori dal conto un movimento da classificare resta una cripto-attività.

**Esempio.** I dati:

- 1.000 USDT comprati a 0,92 € (920 €),
- il 1° marzo 500 USDT passano al conto derivati come margine, quando 1 USDT vale 0,90 €,
- il 31 maggio la posizione si chiude con un profitto di 300 USDT, quando 1 USDT vale 0,88 €, e il margine rientra,
- il 30 giugno si vendono tutti i 1.300 USDT a 0,88 € (1.144 €).

| | Se il margine restasse una cripto-attività (non usato) | Metodo del programma |
|---|---|---|
| 1° marzo, margine al conto | nessun effetto | cessione: 500 USDT valgono 450 € e costano 460 €, minusvalenza cripto di 10 € |
| 31 maggio, profitto | reddito da derivati di 264 € (300 × 0,88), i 300 USDT entrano a 264 € | uguale, i 300 USDT entrano nel conto a 264 € |
| 31 maggio, rientro dal conto | nessun effetto | reddito da derivati: tornano 800 USDT, valgono 704 € e nel conto costano 714 € (450 + 264), quindi −10 € |
| 30 giugno, vendita | 1.144 € meno 1.184 € (300 USDT a 264 €, 1.000 a 920 €): −40 € | 1.144 € meno 1.164 € (800 a 704 €, 500 a 460 €): −20 € |
| **Totale derivati** | **+264 €** | **+254 €** |
| **Totale cripto-attività** | **−40 €** | **−30 €** |

In tutti e due i casi il totale è 1.144 − 920 = **+224 €**. Cambia dove cade l'effetto del cambio sul margine:

- se il margine restasse una cripto-attività, cade tutto fra le cripto-attività,
- con il metodo del programma, durante la permanenza nel conto cade fra i derivati.

Dal 2023 le due parti non si compensano fra loro, quindi l'imposta può essere diversa.

**La stessa posizione chiusa in perdita.** Alla chiusura la perdita è di 200 USDT: esce dal conto e tornano 300 USDT.

Con il metodo del programma:

- la perdita vale il costo dei 200 USDT nel conto, 180 € (200 × 0,90), senza cessione cripto,
- il rientro dei 300 USDT dà 264 € − 270 € = −6 €,
- derivati: −180 € − 6 € = **−186 €**,
- cripto-attività: −10 € al passaggio al conto e −20 € alla vendita (704 € contro 460 € + 264 €), in tutto **−30 €**.

Se il margine restasse una cripto-attività:

- la perdita varrebbe 176 € (200 × 0,88) fra i derivati,
- i 200 USDT sarebbero anche una cessione cripto (176 € contro un costo di 184 €),
- derivati: **−176 €**, cripto-attività: **−40 €**.

In tutti e due i casi il totale è **−216 €**.

**Dove si applica.**

- **OKX**: il margine di ogni posizione passa dal wallet principale al sotto-wallet **Derivati**, e lì stanno anche
  profitti, perdite, commissioni e funding della posizione, come nei conti futures di Bybit e Binance. Il giroconto fra
  i due wallet porta solo quello che OKX toglie o aggiunge al saldo: all'apertura il margine più la commissione, alla
  chiusura il margine con il profitto o meno la perdita e la commissione. Così una perdita non esce mai da un conto spot
  che non ha più la moneta.
- **OKX, i casi che restano sul wallet principale** con il loro doppio effetto: profitto e commissione delle operazioni
  di cui OKX non dà il margine (margine cross, archivio trimestrale in CSV) e delle posizioni aperte con la versione
  1.0.66, e il funding quando sono aperti insieme un long e uno short dello stesso contratto.
- **Bybit** (conto Derivati) e **Binance** (conti futures): dalla versione 1.0.67 il conto è il sotto-wallet
  **Derivati**, e i giroconti con gli altri conti diventano trasferimenti interni. I movimenti importati con le versioni
  precedenti stanno sul wallet principale: la voce *Marca come derivato* (menu dei movimenti, *Altre modifiche*) li
  sposta sul sotto-wallet, e reimportando **dopo** gli stessi file entrano i giroconti. L'ordine conta: il controllo dei
  doppioni non guarda il sotto-wallet, quindi reimportando prima dello spostamento i movimenti vecchi resterebbero sul
  wallet principale.
- **Bybit Unified Trading Account**: il margine resta una cripto-attività. Nel conto unificato il collaterale non si
  sposta mai, e il file non dice quanto margine impegna ogni posizione.
- Le posizioni aperte con la versione 1.0.66 e abbinate al loro rientro (*Abbina rientro del margine*) seguono la
  stessa regola: il collaterale di allora fa da conto derivati.

Questo metodo vale anche per il quadro W/RW: il conto derivati esce dai righi delle cripto-attività e diventa un rigo con
codice 9 (vedi [Contratti derivati](opzioni-calcolo-rw.html#contratti-derivati-codice-9)).

### Dual Investment {#dual-investment}

I Dual Investment di Binance sono trattati come **cripto-attività** (lettera c-sexies), non come derivati.
Alla scadenza il contratto consegna una cripto-attività al prezzo fissato alla sottoscrizione: è una cessione a termine di
cripto-attività, che la circolare 30/E del 2023 elenca espressamente fra le operazioni della lettera c-sexies. La lettera
c-quater dei derivati riguarda invece i contratti su strumenti finanziari, valute, metalli o merci e quelli regolati per
differenza, come i perpetui. Così, con il file di dettaglio del Dual Investment:

- se la liquidazione è in una moneta diversa da quella sottoscritta, acquisto e liquidazione sono uno **scambio** fra le
  due monete, con la sua plusvalenza o minusvalenza,
- se la liquidazione è nella stessa moneta, l'importo sottoscritto torna con il suo costo di carico e l'eccedenza è un
  **provento** (una ricompensa), come lo staking.

Nessuna fonte ufficiale parla dei Dual Investment: è una **scelta del programma**. Una lettura diversa vede nel contratto
un deposito più un'opzione venduta, e tratta il premio come reddito da derivati, separato dalla cripto-attività e non
compensabile con le sue minusvalenze. Il programma non la applica, e la voce *Classifica come derivato* non vale per questi
movimenti. Per gli anni fino al 2022 le due letture danno lo stesso netto, perché cripto-attività e derivati si sommavano
fra loro.

### Derivati nei quadri T e RT {#derivati-quadri}

> **Funzione in bozza.** La gestione dei derivati è ancora in versione di prova e può cambiare con le prossime
> versioni, anche nei valori calcolati.

I redditi da derivati vanno nella **sezione II-A del quadro RT** (modello Redditi Persone fisiche) e nella **sezione II
del quadro T** (modello 730), insieme agli altri redditi diversi di natura finanziaria tassati al 26%. Il programma
riporta i movimenti classificati come derivati. Quelli non classificati restano cripto-attività.

**Il criterio: movimento per movimento.** Ogni movimento dell'anno con un valore nella colonna *Derivati* va
nella colonna 1 (differenziali positivi e altri proventi) se è positivo, e nella colonna 2 (costi) senza segno se è
negativo. Il criterio è uguale per ogni exchange, perché le singole posizioni non sempre si possono individuare: gli
export di alcuni exchange non riportano il contratto. Il risultato, cioè la somma algebrica di differenziali, proventi e
oneri, non dipende dal modo di raggruppare. Le due colonne sono arrotondate all'euro sul totale.

Esempio con cifre inventate, anno 2025:

| Movimento | Derivati |
|---|---|
| OKX chiusura 1 (LIFO) | +300 |
| OKX chiusura 2 (LIFO) | −100 |
| OKX funding | −15 |
| OKX commissioni | −10 |
| OKX chiusura di un altro contratto | −250 |
| OKX funding | +5 |
| OKX commissioni | −5 |
| Bybit profitto | +80 |
| Bybit perdita | −30 |
| Bybit funding | −2 |

Il calcolo:

- colonna 1 = 300 + 5 + 80 = **385**,
- colonna 2 = 100 + 15 + 10 + 250 + 5 + 30 + 2 = **412**,
- risultato = 385 − 412, una minusvalenza di **27**.

Per una chiusura di OKX calcolata in LIFO il valore sta sulla riga del token, mentre la riga del profitto di OKX vale 0,00
e non sposta nulla.

Una perdita pagata dal conto derivati vale il costo delle monete nel conto, mentre il LIFO la valuta al valore del
momento. La differenza resta sulla riga della perdita: nell'esempio del conto derivati −4 €, cioè 180 € di costo contro
176 € di valore.

**Righi compilati, che cambiano con il modello dell'anno:**

| Anno d'imposta | Quadro | Colonna 1 | Colonna 2 | Risultato | Perdita dell'anno |
|---|---|---|---|---|---|
| fino al 2022 | RT | RT21 | RT22 col. 3 | RT23 | RT93 col. 5 |
| 2023 | RT | RT21 | RT22 col. 3 | RT23 | RT93 col. 5 |
| dal 2024 | RT | RT11 col. 1 | RT11 col. 2 | RT52 | RT102 col. 5 |
| dal 2024 | T | T11 col. 1 | T11 col. 2 | (nessun rigo) | (dal prospetto 730-3) |

Fino al 2022 il programma non ha il modulo di quell'anno: i valori sono solo nelle note, da riportare a mano. Il quadro T
esiste dal 730/2025 (anno 2024), e non ha il rigo del risultato: la differenza e un'eventuale perdita risultano dal
prospetto di liquidazione. Per il 2023 e gli anni prima il report del quadro T si stampa comunque, come ausilio al
calcolo, e una riga sul modulo ricorda che quell'anno il 730 non aveva il quadro T e che i valori vanno nel quadro RT.

**Cosa resta da compilare.** Il programma non conosce gli altri redditi della stessa sezione (azioni, ETF o altri derivati
in regime dichiarativo), che vanno sommati negli stessi righi, né le perdite degli anni precedenti (RT13, T13, RT24 fino
al 2023) e le eccedenze certificate dagli intermediari. Compensazioni e imposta non sono compilate. Le note del report
elencano le perdite dei derivati che risultano dal programma nei quattro anni prima, senza tenere conto di quanto già
usato in compensazione.

**La vista *Derivati*.** Nella scheda [Plusvalenze (T/RT)](#funzione-rt--analisi-pl) il pulsante *Derivati*
mostra per l'anno scelto le due colonne, il risultato, i righi in cui vanno e le perdite dei derivati dei quattro anni prima. Sotto, un movimento per riga: data,
exchange, tipo (risultato realizzato, funding, commissione, chiusura del contratto in LIFO, con l'indicazione del
conguaglio quando c'è), contratto, risultato in euro e colonna in cui va. Il tasto destro su una riga apre il menu dei
movimenti, il doppio clic il dettaglio.

Il dettaglio movimento per movimento è anche nel foglio *Derivati* dell'Excel archiviato con la dichiarazione, e la sua
somma dà i righi del quadro. Nell'archivio delle dichiarazioni i redditi da derivati sono tre totali in più, scritti solo per
gli anni che ne hanno: una dichiarazione già presentata di un anno con derivati, stampata prima di questa versione, risulta diversa, e il
confronto dice che non comprendeva i redditi da derivati.

## Situazione ante Legge di bilancio 2023 {#situazione-ante-legge-di-bilancio-2023}

### Scambi cripto-cripto {#scambi-cripto-cripto}

Fino al 31/12/2022 le criptovalute erano equiparate a valute estere. Secondo il comma 1-ter
dell'articolo 67 del TUIR:

> *Le plusvalenze derivanti dalla cessione a titolo oneroso di valute estere rivenienti da depositi e
> conti correnti concorrono a formare il reddito a condizione che nel periodo d'imposta la giacenza dei
> depositi e conti correnti complessivamente intrattenuti dal contribuente, calcolata secondo il cambio
> vigente all'inizio del periodo di riferimento, sia superiore a cento milioni di lire (51.645,69 euro)
> per almeno sette giorni lavorativi continui.*

La [circolare 30/E](https://www.agenziaentrate.gov.it/portale/documents/20143/5589638/Circolare+criptoattivita+del+27+ottobre+2023.pdf)
aggiunge che:

> *Applicando tali principi alle cripto-valute, consegue che cessioni a "termine" di tali attività
> rilevano sempre fiscalmente, mentre le cessioni a "pronti" generalmente non danno origine a redditi
> imponibili mancando la finalità speculativa, salva l'ipotesi in cui la valuta ceduta derivi da prelievi
> da wallet, per i quali la giacenza media superi un controvalore di euro 51.645,69 per almeno sette
> giorni lavorativi continui nel periodo d'imposta.*

e precisa inoltre che *"il trasferimento da una tipologia di wallet ad un'altra di proprietà del medesimo
contribuente non costituisce una fattispecie fiscalmente rilevante"*, indicando anche il LIFO come metodo
di calcolo.

**Chiarimenti operativi:**

- la **cessione a pronti** corrisponde a uno scambio spot;
- la **cessione a termine** si riferisce, ad esempio, a operazioni con futures e derivati.

Questo significa che la tassazione sulle plusvalenze derivanti dallo scambio o dalla vendita a pronti di
criptovalute era applicata **solo se** la giacenza complessiva di tutti i wallet, valorizzata al cambio del
1° gennaio, superava la soglia di 51.645,69 € per almeno sette giorni lavorativi continui nel periodo d'imposta. Gli scambi sotto
soglia generavano comunque plusvalenza, che semplicemente non concorreva alla formazione del reddito
imponibile.

> **NB** — se si hanno movimentazioni antecedenti al 2023 è necessario verificare la relativa opzione in
> **Opzioni – Opzioni di calcolo**, nella sezione *Anni fino al 2022*.

![Opzione sugli scambi ante 2023](immagini/calcolo-plusvalenze-opzioni/05.png)

Questo permette di adeguare il comportamento del software alle regole appena descritte e di portarsi
dietro i costi di carico corretti negli anni successivi. **Dalla versione 1.0.31 l'opzione è attiva per
impostazione predefinita.**

L'opzione resta comunque disattivabile perché in
[questo documento](https://blog.moneyviz.it/criptovalute-superamento-soglia-51-64569-e-guida/593/) c'è un
passaggio non chiaro, ovvero *"questo superamento* (della soglia dei 51K) *fa diventare fiscalmente
rilevante tutti gli altri scambi effettuati in tutti i wallet del contribuente nell'anno fiscale di
riferimento"*. Dalle ricerche svolte sembrerebbe invece che diventino rilevanti i guadagni derivanti da
questi scambi, non gli scambi stessi. Chi ritiene che gli scambi cripto-cripto non vadano considerati
rilevanti neanche ante Legge di bilancio può quindi spegnerla. La circolare 30/E, a pagina 33, tratta però la conversione di una
cripto-valuta con un'altra come quella in euro, e quando l'opzione è spenta la pagina lo scrive in un riquadro.

### La soglia dei 51.645,69 euro nel quadro RT {#soglia-51645}

Fino al 2022 le plusvalenze da cessione a pronti e da prelievo di cripto concorrevano al reddito solo se
la giacenza complessiva superava 51.645,69 euro per almeno **sette giorni lavorativi continui** nel periodo
d'imposta (art. 67, comma 1-ter, TUIR, richiamato dalla circolare 30/E). Il programma può verificarlo per ogni
anno fino al 2022 nel quadro T/RT, con la voce *Verifica della soglia dei 51.645,69 euro*
di **Opzioni – Opzioni di calcolo** (accesa di norma).

![Le opzioni sugli anni fino al 2022](immagini/calcolo-plusvalenze-opzioni/08.png)

Come viene calcolata la giacenza:

- **Tutti i wallet insieme.** Si sommano tutti i movimenti di tutti i gruppi wallet. Un trasferimento fra
  wallet propri non cambia la somma, purché i due lati cadano nello stesso giorno.
- **Saldo a fine giornata**, non il massimo raggiunto durante il giorno.
- **Solo i giorni lavorativi**: lunedì-venerdì senza le festività nazionali italiane. Sabato, domenica e
  festivi non contano e non interrompono la serie: sette giorni lavorativi di fila con un fine settimana in
  mezzo sono continui.
- **Cosa conta**: cripto, stablecoin, NFT e dollari. Non contano l'euro, le altre valute e i token
  marcati SCAM. Un saldo negativo (movimento mancante) vale zero.
- **Conto derivati**: il margine e il saldo sul sotto-wallet *Derivati* di un exchange contano nella soglia, perché la
  circolare 30/E parla di giacenza di tutti i wallet. È la lettura prudenziale, e la voce *La soglia conta anche il conto derivati*,
  in *Opzioni di calcolo*, è accesa di norma. Se la spegni quel conto resta fuori dalla soglia.
  La scelta è tua: la circolare non dice nulla sul conto di un derivato.
- **Valore al 1° gennaio**: ogni token è valorizzato per tutto l'anno al prezzo delle 00:00 del 1° gennaio, mai
  al prezzo del giorno, anche se quel giorno non lo avevi in portafoglio. I dollari sono convertiti col cambio
  della Banca d'Italia di quel giorno (o dell'ultimo giorno utile prima).
- **Token senza prezzo del 1° gennaio**: la circolare 30/E ammette il cambio rilevato sul sito dove si è
  acquistata la cripto-valuta, ma non dice nulla per un token che quel giorno non esisteva o non era quotato.
  Il programma, per scelta propria, usa in quel caso il **prezzo di acquisto**, cioè il valore in euro del primo
  movimento di ingresso diviso la quantità. Il token resta identificabile: compare nell'elenco di
  *Prezzi del 1° gennaio* con la dicitura «Prezzo di acquisto» e la data del movimento, e la nota lo dichiara.
  Un prezzo del 1° gennaio assegnato a mano, o trovato su una fonte, ha sempre la precedenza.
- La soglia è superata solo se il valore è **strettamente maggiore** di 51.645,69 euro.

L'effetto sul quadro RT, anno per anno:

- **Soglia non superata**: la scheda *Plusvalenze (T/RT)* mostra comunque i valori calcolati, con lo stato *Sotto soglia*
  sull'anno e una nota («Plusvalenza non riportata in RT», o «Minusvalenza» se il risultato è negativo). Nel quadro RT stampato
  (PDF) i costi, i corrispettivi e la plusvalenza sono invece a zero. L'**archivio delle
  dichiarazioni** e l'**Excel con i dettagli** riportano i valori calcolati: nell'archivio la plusvalenza è evidenziata in
  giallo, con una nota breve nell'elenco e la nota completa nel dettaglio, e l'Excel ha sotto il riepilogo la nota con i riferimenti normativi (circolare
  30/E del 27 ottobre 2023, paragrafo 2.3.1, che richiama l'art. 67, comma 1, lettera c-ter), e comma 1-ter, del
  TUIR). Le plusvalenze latenti e il valore di fine anno non cambiano. Le plusvalenze di quell'anno non concorrono al
  reddito e, come precisa la circolare, «non si rendono deducibili neppure le minusvalenze eventualmente realizzate».
  Se nell'anno ci sono anche movimenti su **derivati**, la nota lo dice: quelli non classificati come derivati sono
  trattati come cripto-attività e azzerati insieme al resto, di quelli classificati si azzera solo l'effetto sulle
  cripto-attività (il risultato dei derivati non è nel quadro RT), mentre per la circolare le cessioni a termine
  rilevano sempre (paragrafo 2.3.1) e i redditi da derivati sono redditi diversi di natura finanziaria (paragrafo 2.3.2).
- **Soglia superata**: l'anno non cambia e la nota dice in quali giorni è stata superata.
- **Soglia non verificabile**: se uno o più token o NFT erano in giacenza ma non hanno né un prezzo al 1° gennaio
  né un movimento di ingresso con un valore, valgono zero e l'anno **non viene azzerato**, perché con il loro
  valore la soglia potrebbe risultare superata. La nota li elenca.
- **Prezzi del 1° gennaio**: il pulsante, accanto alla nota dell'anno scelto, elenca sia i token
  senza alcun prezzo sia quelli valorizzati al prezzo di acquisto, e permette di assegnare il prezzo del
  1° gennaio a ciascuno: *Assegna prezzo* (un token alla volta) propone le quotazioni trovate o permette di
  inserirne una, *Valore zero* è per i token tecnici o senza valore e vale per tutte le righe selezionate
  (Ctrl+A le seleziona tutte). Il prezzo è salvato come prezzo
  personalizzato delle 00:00 del 1° gennaio, nel database personale (*personale.mv.db*), e vale anche per gli altri
  calcoli che lo usano: il valore iniziale di quell'anno e il valore di fine anno del precedente nei quadri
  RW e RT, le giacenze a quella data e i movimenti prezzati entro un'ora da quell'istante. Dopo averlo assegnato
  il programma ricalcola l'anno.
- **Giorno per giorno**: il pulsante, accanto al precedente, apre la giacenza di ogni giorno
  lavorativo dell'anno con il valore, se sta sopra soglia e da quanti giorni lo è di fila. I giorni della serie
  che ha fatto scattare la condizione sono evidenziati.

Un esempio con dati inventati. Nel 2021 un token senza alcun prezzo (ZZDEMO) rende l'anno non verificabile,
mentre un secondo (ZZNUOVO) è calcolato al prezzo di acquisto, come dice l'ultima riga della nota. Il 2022 ha la soglia superata:

![Il 2021 con la soglia non verificabile](immagini/calcolo-plusvalenze-opzioni/09.png)

Il pulsante *Prezzi del 1° gennaio* li elenca entrambi, con il prezzo che il calcolo sta usando:

![Finestra Prezzi del 1° gennaio](immagini/calcolo-plusvalenze-opzioni/10.png)

Dopo aver assegnato il valore zero a ZZDEMO l'anno è verificabile e la soglia risulta non superata. I valori calcolati
restano a video, e nel quadro RT stampato vanno a zero:

![Il 2021 sotto soglia](immagini/calcolo-plusvalenze-opzioni/11.png)

Nel 2022 due BTC restano in giacenza per oltre due mesi e la soglia è superata. *Giorno per giorno* mostra
la giacenza di ogni giorno lavorativo e evidenzia i sette giorni che hanno fatto scattare la condizione:

![La finestra con la giacenza giorno per giorno](immagini/calcolo-plusvalenze-opzioni/12.png)

La soglia agisce solo sulla riga mostrata e stampata. Il LIFO e i costi di carico non cambiano, quindi gli
anni successivi partono dagli stessi costi di prima. Il programma non riporta le minusvalenze da un anno
all'altro. Dopo aver cambiato l'opzione va premuto di nuovo *Calcola* (compare l'avviso rosso). Gli scambi
cripto-cripto restano regolati dall'opzione descritta sopra, indipendente dalla soglia.

### Staking e altre rendite passive {#staking-e-altre-rendite-passive}

Sui proventi da staking l'Agenzia delle Entrate si esprime così:

> *Dette remunerazioni, se percepite da soggetti residenti senza l'intervento di una società italiana che
> ha applicato la ritenuta a titolo d'acconto, devono essere indicate in dichiarazione nella medesima
> Sezione I-A "Redditi di capitale" del Quadro RL del Modello Redditi 2023.*

In sostanza generavano reddito esattamente come succede ora, ma andavano inserite in un quadro diverso.

Il programma non compila il quadro RL: conta questi premi nel T/RT, insieme al resto. Con la verifica della soglia accesa, in un anno sotto soglia
anche loro valgono zero nel quadro. Se nei tuoi movimenti ce ne sono, la pagina *Rewards* lo scrive in un riquadro, con quanti sono e quanto
valevano.

L'Agenzia non specifica però se anche le altre forme di rendita passiva debbano essere trattate allo
stesso modo.

Nella confusione precedente all'avvento della nuova normativa molti preferivano caricare questo tipo di
provento a costo di carico zero, valutando l'eventuale tassazione in fase di vendita. Per seguire questa
interpretazione il programma prevede la seguente opzione, sempre in **Opzioni – Opzioni di calcolo**:

![Opzione sulle rendite passive ante 2023](immagini/calcolo-plusvalenze-opzioni/06.png)

Se l'opzione resta spenta, il programma applica anche agli anni precedenti le impostazioni valide
dal 2023, seguendo quindi le regole impostate in **Opzioni – Rewards**.

## La scheda Plusvalenze (T/RT) {#funzione-rt--analisi-pl}

La scheda si trova in **Dichiarazioni – Plusvalenze (T/RT)**. Mostra le plusvalenze realizzate e quelle latenti di ogni
anno, da quali token vengono, e serve a correggere gli errori prima della dichiarazione, che si prepara nella scheda
[Le mie dichiarazioni](le-mie-dichiarazioni.html). Il pulsante **Vai alla dichiarazione** ci porta, sull'anno scelto.

**Plusvalenza latente e realizzata.** La plusvalenza **latente** indica un incremento di valore non
ancora realizzato attraverso una vendita o una cessione: se compro 1 BTC a inizio anno per 10.000 € e a
fine anno vale 100.000 €, ho una plusvalenza latente di 90.000 €. Non è tassabile: è solo un'indicazione
di quanto si potrebbe realizzare vendendo in quel momento. La plusvalenza diventa **realizzata** nel
momento in cui la vendita genera un evento fiscalmente rilevante.

![La scheda Plusvalenze (T/RT)](immagini/calcolo-plusvalenze-opzioni/07.png)

Premendo **Calcola** il programma calcola tutti gli anni insieme. Dopo un calcolo restano scelti l'anno e il token che
stavi guardando.

**Gli anni in alto.** C'è un riquadro per anno, dal più recente, con la plusvalenza realizzata, quella latente e lo stato:

- **A posto**: nessun errore nei movimenti e nei prezzi.
- **2 da sistemare**: quante cose ci sono da correggere.
- **In corso**: è l'anno di adesso.
- **Sotto soglia** e **Soglia incerta**: solo fino al 2022, vedi [la soglia dei 51.645,69 euro](#soglia-51645).

Con un clic su un riquadro si sceglie l'anno. Sotto compare il conto: corrispettivi meno costi uguale plusvalenza, e a
destra la plusvalenza latente e il valore di tutti i wallet al 31/12. Si ricorda che *plusvalenza latente totale = valore
di fine anno − totale dei costi di carico*. Se nell'anno ci sono derivati, il loro risultato è a parte e non si somma.

**Le cose da sistemare.** L'avviso arancione dice che cosa manca e che effetto ha sui numeri:

- **Movimenti non classificati**: costi e plusvalenze possono cambiare. Contano anche quelli degli anni prima, perché i
  costi di carico arrivano da lì.
- **Movimenti senza prezzo**: per i costi e i corrispettivi valgono zero.
- **Token senza prezzo al 31/12**: nel valore e nella plusvalenza latente valgono zero.
- **Token con giacenza negativa**: manca qualche movimento in entrata.

**Correggi gli errori** apre l'elenco degli errori di tutto l'archivio. Per correggerli uno alla volta basta la tabella
dei token: la colonna **Da sistemare** dice quale errore ha ogni token, e **Solo da sistemare** nasconde gli altri.

**Il token scelto, a destra.** Selezionando un token compaiono i suoi numeri dell'anno, il prezzo medio di carico, il
prezzo di fine anno e il pulsante per la correzione che gli serve:

- **Classifica il movimento** apre la classificazione del deposito o del prelievo.
- **Scrivi il prezzo al 31/12** apre la scelta del prezzo del token. Con un prezzo già presente il pulsante
  si chiama *Modifica il prezzo al 31/12*. Vanno corretti i token con la segnalazione *Senza prezzo*, non quelli che valgono
  davvero zero.
- **Correggi la giacenza** porta a *Giacenze a data*, dove è possibile creare un movimento correttivo.

**Giacenze a data** apre invece la funzione *Giacenze a data* sul token, a fine anno.

**Le altre viste.** I pulsanti sopra la tabella cambiano il dettaglio dell'anno scelto:

- **Per token**: la vista di partenza. Se è attivo il calcolo per gruppo wallet c'è anche la colonna del gruppo.
- **Per gruppo wallet**: gli stessi totali divisi per gruppo wallet.
- **Per tipologia**: le plusvalenze per tipo di movimento e per mese, con i movimenti e il grafico della riga scelta.
- **Derivati**: i redditi da derivati dell'anno, vedi [i redditi da derivati](#derivati-quadri).
- **Tutti gli anni**: la tabella con una riga per anno, utile per confrontarli o per esportarla in Excel con il tasto destro.

**L'anno in corso.** L'anno in corso non è un anno chiuso: la sua plusvalenza latente e il suo valore
usano i prezzi di adesso di Binance e DefiLlama, scaricati quando si preme **Calcola**
e mai salvati fra i prezzi del programma. Un prezzo personalizzato vale più di quello di adesso, e le monete che non hanno un
prezzo di adesso (per esempio gli NFT di posizione) usano l'ultimo prezzo salvato. Passando il mouse sul conto dell'anno si vede a
che ora sono i prezzi usati. Senza connessione si usano i prezzi salvati. Poiché i valori cambiano a ogni calcolo, l'anno in
corso **non si può stampare né archiviare** e non viene confrontato con una dichiarazione presentata. Spegnendo
**Anche l'anno in corso** l'anno resta fuori dal calcolo, e il programma non scarica i prezzi di tutte le monete in giacenza, che
è la parte più lenta dell'elaborazione.

**Gli anni dal 2026.** Dal 2026 il quadro T/RT divide le cripto-attività in due sezioni, una con l'aliquota del 33% e una con quella
del 26%. Il programma ha i moduli fino all'anno d'imposta 2025, che hanno una sezione sola. Per questo il 2026
**non si può stampare né archiviare** neanche ad anno finito, finché una versione del programma non avrà il modulo nuovo.
I valori calcolati restano nella scheda.

**I lotti in giacenza.** Sotto il token scelto ci sono i lotti che restano nella pila LIFO a fine anno (o adesso, per l'anno
in corso), a partire dall'ultimo entrato, con il costo e la plusvalenza latente di ognuno. **Tabella completa** li mostra tutti in
una tabella, con la quantità e la plusvalenza latente progressive.

Supponendo questa situazione:

- 01/01/2023 compro 100 CRO per 10 €;
- 01/02/2023 compro 50 CRO per 15 €;
- 01/03/2023 compro 200 CRO per 220 €;
- a fine anno 1 CRO vale 1 €.

lo stack LIFO mostrato a fine anno sarà:

| Acquisto | Moneta | Gruppo wallet | Quantità | Costo | Valore 31/12 | Latente | Quantità progressiva | Latente progressiva |
|---|---|---|---|---|---|---|---|---|
| 01/03/2023 | CRO | Globale | 200 | 220 | 200 | −20 | 200 | −20 |
| 01/02/2023 | CRO | Globale | 50 | 15 | 50 | 35 | 250 | 15 |
| 01/01/2023 | CRO | Globale | 100 | 10 | 100 | 90 | 350 | 105 |

La tabella rappresenta la totalità dei token posseduti, in ordine, a partire dall'ultimo entrato: è
esattamente l'ordine che il programma utilizzerà per il calcolo delle plusvalenze in caso di vendita.
Dall'esempio si capisce che vendendo tutti i 350 token si genererebbe una plusvalenza di 105 €, mentre
vendendone soltanto 200 si genererebbe una minusvalenza di 20 € — un'informazione utile per un'eventuale
pianificazione fiscale.

### Lotti per cessione nell'Excel dell'archivio {#lotti-per-cessione}

Quando archivi la dichiarazione RT di un anno, l'Excel di dettaglio ha anche il foglio *Lotti per cessione*. Elenca le vendite dell'anno con una cripto in uscita e la plusvalenza calcolata. Per ognuna mette accanto la quantità, il costo e la plusvalenza scritti sulla riga e quelli dei lotti che il programma ha tolto dalla pila LIFO.

I controlli sono tre, uno per colonna:

- **Quantità**: la quantità venduta è uguale alla somma delle quantità dei lotti usciti.
- **Costo**: il costo registrato è uguale alla somma dei costi dei lotti usciti.
- **Guadagno**: corrispettivo meno costo registrato è uguale alla plusvalenza registrata, con uno scarto massimo di 1,5 centesimi.

Ogni cessione ha un esito. *Quadra* vuol dire che i tre controlli coincidono. *Non quadra* vuol dire che almeno uno non coincide, e la colonna *Dettaglio* dice quale e di quanto. *Non verificabile* vuol dire che una parte della vendita non ha un lotto in pila (la stessa situazione segnalata come «parte del LiFo mancante») o che il motore non ha registrato i lotti. In quel caso la quantità non può quadrare e la cessione non è contata né fra quelle che quadrano né fra quelle che non quadrano.

Il foglio è un riscontro e basta. Legge i lotti che il motore ha già registrato, non li ricalcola e non cambia nessun valore del quadro. Non entra nel confronto con le dichiarazioni presentate. Controlla che i numeri di una riga stiano in piedi con i suoi lotti, ma non può dire se il motore ha scelto i lotti giusti, perché li legge dal motore stesso.

## Note importanti {#note-importanti}

Affinché i calcoli risultino corretti è necessario:

1. correggere tutti gli errori che si presentano nella schermata principale del programma;
2. caricare tutte le movimentazioni cripto di tutti i wallet posseduti **fin dal primo possesso**: non è
   sufficiente caricare i dati del solo anno fiscale di interesse;
3. controllare le giacenze di fine anno con gli screenshot degli exchange e sistemare le anomalie;
4. leggere la documentazione e selezionare le opzioni adeguate secondo la propria interpretazione e la
   propria propensione al rischio.

Si ricorda inoltre che:

1. derivati, futures e simili seguono altre regole: il risultato di quelli classificati compare nel quadro T/RT, quelli
   non classificati restano cripto-attività, e le opzioni non sono ancora gestite (vedi
   [Derivati: come vengono calcolati](#derivati));
2. quanto scritto in questa documentazione, così come il funzionamento del programma, è frutto di
   ricerche e di un'interpretazione personale, quindi soggetto a possibili errori.

## Bibliografia {#bibliografia}

**Leggi e circolari**

- [Circolare 30/E dell'Agenzia delle Entrate](https://www.agenziaentrate.gov.it/portale/documents/20143/5589638/Circolare+criptoattivita+del+27+ottobre+2023.pdf)
- [Legge di Bilancio 2023](https://www.gazzettaufficiale.it/atto/serie_generale/caricaDettaglioAtto/originario?atto.dataPubblicazioneGazzetta=2022-12-29&atto.codiceRedazionale=22G00211&elenco30giorni=false)
- [Legge di Bilancio 2025](https://www.normattiva.it/atto/caricaDettaglioAtto?atto.dataPubblicazioneGazzetta=2024-12-31&atto.codiceRedazionale=24G00229&atto.articolo.numero=0&atto.articolo.sottoArticolo=1&atto.articolo.sottoArticolo1=0&qId=8adc1507-825e-48dc-8e45-bf015a494974)

**Commissioni e oneri inerenti**

- [Circolare 165/E del 1998 del Ministero delle finanze, Gazzetta Ufficiale](https://www.gazzettaufficiale.it/eli/gu/1998/07/20/167/so/126/sg/pdf) e
  [il suo testo nella banca dati del Ministero](https://def.finanze.it/DocTribFrontend/getPrassiDetail.do?id=%7B223C9DB9-C064-4DDA-84B2-819A66817892%7D)
- [Risposta a interpello 344 del 2020 dell'Agenzia delle Entrate](https://www.agenziaentrate.gov.it/portale/documents/20143/2665720/Risposta+all%27interpello+n.+344+del+2020.pdf/db2715bf-b54c-711b-2326-b8cc55f59887)
- [Istruzioni di Redditi Persone fisiche 2023, fascicolo 2](https://www.agenziaentrate.gov.it/portale/documents/20143/5084961/PF2_2023_Istruzioni_rett.pdf/f959ac12-a98d-3b0c-32af-2ec93e628569)
- [Istruzioni di Redditi Persone fisiche 2024, fascicolo 2](https://www.agenziaentrate.gov.it/portale/documents/20143/5933817/PF2_Istruzioni_2024+agg+19+04+2024.pdf/e62f23d0-67db-0b19-5057-3397445ec7bd)

**Interpretazioni omnicomprensive**

- [FAQ Cripto Attività FinanzaOnline](https://forum.finanzaonline.com/threads/faq-tassazione-cripto-attivita.2058741/)

**Interpretazioni specifiche sulle stablecoin (questione E-Money Token)**

- [CryptoBooks](https://cryptobooks.tax/it/blog/pagare-meno-tasse-crypto-2024)
- [Koinly](https://koinly.io/guides/guida-fiscale-italia/)
- [Blockpit.io](https://www.blockpit.io/tax-guides/guida-fiscale-sulle-criptovalute-italia)
- [Studio Tibaldo](https://www.studiotibaldo.com/stable-coin-tassazione/)
- [Studio Teruzzi](https://www.studioteruzzi.it/cripto-quando-si-tassa-la-plusvalenza-nel-quadro-rt/)
- [Agendadigitale.eu](https://www.agendadigitale.eu/mercati-digitali/criptovalute-nella-dichiarazione-dei-redditi-2024-linee-guida-per-non-sbagliare/)
- [The Crypto Gateway](https://thecryptogateway.it/tasse-su-criptovalute-2023/)
- [Filippo Angeloni](https://youtu.be/pDRzvLjlgB0?si=MR5GU2aWmftNWXUK)

[Torna all'indice della documentazione](./)
