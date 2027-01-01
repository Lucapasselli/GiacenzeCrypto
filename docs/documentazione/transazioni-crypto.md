---
layout: default
title: Transazioni crypto
---

# Transazioni crypto

- [A cosa serve](#a-cosa-serve)
- [Com'è fatta la scheda](#come-e-fatta)
- [Scegliere dove sta la scheda del movimento](#posizione)
- [I riquadri in alto](#riquadri)
- [Cercare e filtrare](#filtri)
- [Nascondere i token SCAM](#nascondi-scam)
- [La tabella](#tabella)
- [Le commissioni nella riga del loro movimento](#commissioni-nella-riga)
- [Gli scambi con più monete](#scambi-piu-monete)
- [Il movimento selezionato](#movimento)
- [I movimenti da sistemare](#da-sistemare)
- [Più movimenti insieme](#piu-movimenti)
- [Salvare e annullare](#salvare)
- [Domande frequenti](#domande)

## A cosa serve {#a-cosa-serve}

È l'elenco di **tutti i movimenti**: quelli importati dagli exchange e dalla blockchain, quelli scritti a mano e quelli che il programma
crea quando classifichi un trasferimento. Da qui si importano, si leggono, si correggono e si **salvano**.

> Gli screenshot di questo manuale usano **dati inventati**.

## Com'è fatta la scheda {#come-e-fatta}

![La scheda con uno scambio selezionato](immagini/transazioni-crypto/01.png)

- **In alto a destra** ci sono i pulsanti per aggiungere movimenti: *Carica un file*, *Gestione portafogli* per i wallet sulla blockchain,
  *Exchange API* e *Nuovo movimento*.
- **Sotto** c'è un riquadro per ogni tipo di movimento, poi la riga con il periodo, la ricerca e i filtri.
- **La tabella** mostra i movimenti del periodo scelto, dal più recente. Sotto ci sono quanti sono e i totali.
- **La scheda del movimento**, in basso, racconta quello selezionato: quanto vale, come nasce la sua plusvalenza e da dove viene.

Se l'archivio è vuoto, al posto della tabella ci sono le strade per cominciare.

## Scegliere dove sta la scheda del movimento {#posizione}

Di norma sta in basso, così la tabella è larga quanto la finestra e mostra più colonne. Si può spostare a destra. I pulsanti sono sopra la
tabella, a destra.

| Pulsante | Che cosa fa |
|---|---|
| **Scheda a destra** | Sposta la scheda accanto alla tabella, che diventa più alta e mostra più righe. |
| **Scheda in basso** | La riporta sotto la tabella, che torna larga quanto la finestra. |
| **Allarga la tabella** | Nasconde la scheda e lascia tutto lo spazio alla tabella. *Mostra la scheda* la fa tornare dov'era. |

![La stessa scheda con il movimento a destra](immagini/transazioni-crypto/02.png)

Se la finestra non è abbastanza larga, questi pulsanti e *Colonne* mostrano solo l'icona. Passandoci sopra con il mouse compare che cosa fanno.

Trascinando la linea fra la tabella e la scheda ne cambi la misura. Il programma ricorda la posizione e le due misure, una per la
scheda a destra e una per quella in basso.

## I riquadri in alto {#riquadri}

| Riquadro | Che cosa contiene |
|---|---|
| **Tutti** | Tutti i movimenti che passano i filtri. |
| **Acquisti e vendite** | Quando si scambia una cripto con una valuta. |
| **Scambi e commissioni** | Gli scambi fra cripto e le commissioni. |
| **Premi** | Staking, earn, cashback, airdrop e simili. |
| **Depositi e prelievi** | Quello che entra e che esce, trasferimenti fra i tuoi wallet compresi. |
| **Derivati** | I movimenti dei contratti derivati, vedi il [manuale dei derivati](derivati.html). |
| **Da sistemare** | I movimenti a cui [manca qualcosa](#da-sistemare). Stanno anche nel loro riquadro. |

Con un clic la tabella mostra solo quelli. Ogni riquadro ha il numero dei movimenti e la loro plusvalenza, e segue gli altri filtri: se
scegli un wallet, i riquadri contano solo quel wallet. Su una finestra bassa, con la scheda in basso, resta solo il numero.

## Cercare e filtrare {#filtri}

- **Il periodo** è il primo della riga. Le frecce vanno all'anno prima e a quello dopo, il pulsante apre la scelta di un anno, un mese o due
  date. Vedi [il periodo](finestra-principale.html#periodo).
- **Cerca** guarda in tutte le colonne, anche in quelle che non si vedono.
- **Le due tendine** scelgono un wallet, o un gruppo di wallet, e una moneta.
- **Altri filtri** apre la finestra con tutti i criteri: anno, documento di origine, trasferimenti interni e altro.
- **Nascondi SCAM** e **Commissioni nella riga** sono due pulsanti che restano accesi finché non li spegni, anche al prossimo avvio. Sono spiegati
  [qui sotto](#nascondi-scam) e [più avanti](#commissioni-nella-riga).
- **Il tasto destro sull'intestazione** di una colonna ne sceglie i valori. Su *Esce* e *Entra* propone le monete.

I filtri attivi stanno in una riga sopra la tabella, ognuno con la sua croce per toglierlo. **Azzera tutti** li toglie tutti, compreso
il riquadro scelto, e riporta il periodo com'era se un filtro l'aveva cambiato.

## Nascondere i token SCAM {#nascondi-scam}

**Nascondi SCAM** toglie dalla tabella i movimenti dei token [segnati come SCAM](token-scam.html). Il numero accanto dice quanti ce ne sono nel periodo e
con i filtri di adesso. Uno scambio fra un token SCAM e una moneta vera resta nella tabella.

La scelta vale anche al prossimo avvio, e **Azzera tutti** non la cambia. Se da un'altra pagina apri proprio il movimento di un token SCAM, il programma lo mostra
lo stesso e il pulsante si spegne. Torna acceso con *Azzera tutti* o al prossimo avvio.

## La tabella {#tabella}

| Colonna | Che cosa mostra |
|---|---|
| **Data e ora** | Quando è avvenuto, al secondo. |
| **Exchange o wallet** | L'exchange, oppure il nome del gruppo e la rete per un wallet sulla blockchain. |
| **Tipo** | Acquisto, scambio, premio, trasferimento e così via. |
| **Esce** e **Entra** | La quantità, con la sua moneta scritta sotto. Se il numero è lungo la colonna lo accorcia, quello esatto compare passando il mouse. Un NFT ha accanto alla quantità il [nome della sua collezione](giacenze-a-data.html#nome-nft), e sotto il numero e il contratto. |
| **Valore** | Il valore in euro al momento del movimento. |
| **Costo di carico** | Il costo con cui entra la moneta ricevuta. |
| **Plusvalenza** | La plusvalenza o la minusvalenza calcolata. |
| **Derivati** | Il risultato dei [derivati](derivati.html), a parte dalle cripto. |
| **Da sistemare** | Che cosa manca al movimento. |

Sotto il titolo delle colonne in euro c'è la somma delle righe mostrate. Un clic sul titolo ordina la tabella, trascinandolo la colonna
si sposta. Il pulsante **Colonne** ne aggiunge altre, per esempio il sotto-wallet, le note, la causale originale o l'hash.

Se aggiungi *Moneta che esce* o *Moneta che entra*, la moneta passa nella sua colonna e sotto la quantità non si ripete. Con tutte e
due le righe diventano più basse, quindi se ne vedono di più.

Su una finestra stretta, con le colonne predefinite, *Costo di carico* e *Derivati* si nascondono: i loro valori sono nella scheda del
movimento.

**Dividi per aliquota**, sotto la tabella, apre le plusvalenze delle righe mostrate
[divise fra 26% e 33%](calcolo-plusvalenze-opzioni.html).

## Le commissioni nella riga del loro movimento {#commissioni-nella-riga}

Ogni commissione è un movimento a sé, quindi di norma occupa una riga. Con **Commissioni nella riga** acceso le commissioni collegate a un movimento stanno nella
sua riga, e nella tabella si vedono più movimenti insieme. Il numero sul pulsante dice quante sono. Di norma è spento.

![Le commissioni nella riga del loro movimento](immagini/transazioni-crypto/07.png)

- **La colonna Commissioni** ha il valore in euro, con sotto la quantità e la moneta. Se una riga ha commissioni in monete diverse c'è scritto quante sono.
- **La plusvalenza** della riga comprende quella delle sue commissioni, e sotto c'è scritto quanto viene da loro. Pagare una commissione in cripto è anche una
  cessione di quella moneta, quindi può dare una plusvalenza anche in un acquisto o in uno scambio che non ne ha una sua.
- **La scheda del movimento** separa le due parti nel conto e ha una voce per ogni commissione. Con un clic si apre la commissione, con il suo conto, *Modifica*,
  *Elimina* e *Altre azioni*. Un altro clic riporta al movimento.

Per esempio vendi 0,35 ETH a 998,30 € e paghi 0,00131 BNB di commissione, che valgono 1,00 € e ti erano costati 0,92 €. La vendita dà una plusvalenza di 60,96 €, la
commissione di 0,08 €. Con il pulsante spento sono due righe, con il pulsante acceso è una riga sola con 61,04 €.

Alcune commissioni si dividono o restano dove sono:

| Quale commissione | Dove sta |
|---|---|
| Una sola per più righe, per esempio il gas di uno [scambio con più monete](#scambi-piu-monete) | È divisa fra le righe in base al loro valore. |
| Quella di un trasferimento fra i tuoi wallet | Nella riga del prelievo. |
| Senza un movimento, per esempio una transazione non riuscita | Resta una riga. |
| Senza prezzo o senza il suo costo | Resta una riga finché non la sistemi, così l'errore si vede. |
| Il suo movimento è nascosto da un filtro | Torna una riga, se passa i filtri. |

I calcoli e le dichiarazioni non cambiano, cambia solo come si legge la tabella. I riquadri in alto contano le righe, e sotto la tabella c'è scritto quanti
movimenti sono, per esempio *62 movimenti in 47 righe*. Senza filtri i totali sono gli stessi. Con un filtro la plusvalenza comprende le commissioni delle righe
che vedi, anche quando da sole non passerebbero il filtro.

Le commissioni importate con le prime versioni non sanno a quale movimento appartengono, quindi restano righe. Si collegano tutte insieme da
[Opzioni – Pulizie](pulizie-backup.html), oppure con il tasto destro.

## Gli scambi con più monete {#scambi-piu-monete}

Quando cedi o ricevi più monete insieme, per esempio entrando in una pool o convertendo i piccoli saldi, il programma divide lo scambio in più
righe, ognuna con una moneta che esce e una che entra. In tabella si vede che sono uno scambio solo:

- **un'intestazione** sopra le sue righe dice lo scambio intero e il totale delle colonne in euro, per esempio *100 UNI + 10 AAVE per 2
  UNI-AAVE-LP*
- **parte 1 di 2**, sotto il tipo, dice quale riga è
- **di 2 UNI-AAVE-LP**, sotto una quantità, dice quanto è in tutto lo scambio una moneta divisa fra le righe

![Uno scambio con più monete e da dove viene il suo costo](immagini/transazioni-crypto/06.png)

L'intestazione non è un movimento: somme, conteggi e selezione restano quelli delle righe. Se un filtro nasconde una delle righe, o un altro
ordine le separa, l'intestazione non c'è e restano le altre due scritte.

Con l'opzione **Costo unico negli scambi con più monete** accesa la scheda ha la voce **Da dove viene il costo**: i lotti usati da tutto lo
scambio, quanto costano insieme, come si dividono fra le monete che entrano e quanto ne va alla riga selezionata. Se i lotti sono molti c'è una
riga per moneta, con il loro numero. Con l'opzione spenta ogni riga tiene il costo dei suoi lotti, e la scheda lo dice. Vedi
[Scambi con più monete insieme](calcolo-plusvalenze-opzioni.html#scambi-piu-monete).

## Il movimento selezionato {#movimento}

In cima ci sono il tipo, che cosa esce e che cosa entra, dove e quando, e i quattro numeri principali. Accanto a ogni quantità c'è che moneta è:
**Cripto**, **NFT**, **E-Money token**, **Derivato** o **Valuta**. Un token conta come E-Money solo dalla data scritta in *Opzioni – E-Money
Token*. Una quantità con molti decimali si accorcia se non ci sta, e quella esatta si legge passandoci sopra con il mouse o in *Tutti i dati*. Poi:

- **La commissione**: c'è con [Commissioni nella riga](#commissioni-nella-riga) acceso. Con un clic si apre la sua scheda.
- **Stessa operazione**: gli altri movimenti nati insieme, per esempio la commissione di uno scambio o l'altra metà di un
  trasferimento. Con un clic ci vai, anche se un filtro li nasconde: in quel caso i filtri si tolgono.
- **Come nasce la plusvalenza**: il corrispettivo, il costo dei lotti usati e la differenza. Sotto ci sono i lotti che il calcolo LIFO ha
  scaricato, dal più recente. **Dettaglio LiFo** li mostra tutti, e **Origine del costo** dice [dove è nato il loro costo](calcolo-plusvalenze-opzioni.html#origine-costo),
  anche molti scambi prima. Se la plusvalenza non c'è, la scheda dice perché.
- **Da dove viene**: il documento da cui è stato importato, la causale originale, la classificazione, la fonte del prezzo e le note.
  **Vedi sulla blockchain** apre la transazione, quando c'è.

**Tutti i dati** mostra ogni campo del movimento. L'imbuto accanto a un campo mostra solo i movimenti con lo stesso valore, e un secondo
clic toglie il filtro.

| Pulsante | Che cosa fa |
|---|---|
| **Modifica** | Apre la maschera del movimento. |
| **Elimina** | Lo elimina, dopo una conferma. |
| **Altre azioni** | Apre il menu con tutte le funzioni sui movimenti, lo stesso del tasto destro sulla riga. |

Con un doppio clic sulla riga si apre il [dettaglio](dettaglio-movimento.html), con le quantità prima e dopo il movimento, il prezzo e le versioni
precedenti. Da lì si passa al movimento sopra o sotto.

Dopo una modifica il movimento resta selezionato, anche se ne hai cambiato la data.

## I movimenti da sistemare {#da-sistemare}

![La scheda di un deposito da classificare](immagini/transazioni-crypto/03.png)

| Che cosa manca | Che effetto ha adesso | Come si sistema |
|---|---|---|
| **Da classificare** | Un deposito entra a costo zero, un prelievo conta come una cessione. Un'opzione può tenerli fuori dai calcoli. | **Classifica**, vedi la [guida](classificazioni-movimenti.html). |
| **Senza prezzo** | Il movimento vale zero euro. | **Scrivi il prezzo** ne cerca uno o lo fa scrivere a mano, vedi la [guida](dettaglio-movimento.html#prezzo). |
| **Manca il costo** | Di una parte della quantità ceduta non si trova l'arrivo. Quella parte conta a costo zero. | **Verifica i saldi negativi** dice quale moneta un wallet ha speso senza averla ricevuta, vedi la [guida](verifica-saldi-negativi.html). |

Il riquadro conta i movimenti del periodo mostrato. Il numero di **Errori da correggere**, nel menu, è di solito più alto, perché guarda tutto
l'archivio e conta anche altri controlli.

## Più movimenti insieme {#piu-movimenti}

Con **Ctrl** o **Maiusc** ne selezioni più di uno. La scheda mostra quanti sono, il valore e la plusvalenza in totale, e quanto esce e
quanto entra di ogni moneta.

![Sette movimenti selezionati](immagini/transazioni-crypto/04.png)

**Altre azioni** propone le funzioni che valgono per più movimenti, per esempio unirli o classificarli insieme.

## Salvare e annullare {#salvare}

Le modifiche restano in memoria finché non le salvi. Un avviso in alto dice che cosa cambia: quanti movimenti sono nuovi, modificati o
eliminati.

![L'avviso con le modifiche da salvare](immagini/transazioni-crypto/05.png)

- **Mostrali** fa vedere nella tabella solo i movimenti nuovi e quelli modificati, allargando il periodo se serve. È comodo dopo
  un'importazione.
- **Salva** scrive tutto nell'archivio.
- **Annulla** torna ai movimenti dell'ultimo salvataggio.

*Salva* e *Annulla* sono anche nel menu a sinistra, così li hai da qualunque pagina.

L'avviso può dire che i movimenti sono gli stessi: succede quando cambia un'opzione che rifà i calcoli.

Con il calcolo manuale delle plusvalenze un secondo avviso ricorda che sono da ricalcolare, con il suo pulsante.

## Domande frequenti {#domande}

**Non vedo un movimento che so di avere.**
Guarda il periodo e la riga dei filtri attivi. *Azzera tutti* li toglie.
Se è una commissione, o il movimento di un token SCAM, guarda anche i due pulsanti [Commissioni nella riga](#commissioni-nella-riga) e [Nascondi SCAM](#nascondi-scam).

**Prima avevo altre colonne.**
Se avevi scelto le colonne le ritrovi, tranne le due delle monete, che ora stanno sotto le quantità. Se non le avevi mai scelte vedi quelle
nuove. Con *Colonne* le aggiungi e le togli.

**La plusvalenza totale è cambiata senza che toccassi niente.**
È quella delle righe mostrate: cambia con il periodo, la ricerca, i filtri e il riquadro scelto.

**Come esporto la tabella?**
Con il tasto destro su una riga, *Esporta Tabella in Excel*. Esporta le righe mostrate con tutte le colonne principali, anche quelle nascoste.
Con *Commissioni nella riga* acceso c'è anche la colonna delle commissioni. Per avere una riga per ogni movimento spegnilo prima di esportare.

[Torna alla documentazione](index.html)
