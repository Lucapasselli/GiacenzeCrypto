---
layout: default
title: Pulizie, backup e ripristino
---

# Pulizie, backup e ripristino

- [Togliere dei movimenti](#togliere-movimenti)
- [Togliere i movimenti di un elenco CSV](#elenco-csv)
- [Togliere le righe di carta e Fiat Wallet Crypto.com](#righe-crypto-com)
- [Che cosa c'è da sistemare](#da-sistemare)
- [Lo spazio su disco](#spazio-su-disco)
- [I backup](#backup)
- [Fare un backup](#fare-un-backup)
- [Ripristinare un backup](#ripristinare)
- [Tornare a com'era prima di un ripristino](#tornare-indietro)
- [Le copie dei movimenti](#copie-dei-movimenti)
- [Domande frequenti](#domande)

> Gli screenshot di questo manuale usano **dati inventati**.

Le due pagine sono in *Opzioni*: *Pulizie* per togliere quello che non serve, *Backup e ripristino* per tenerne una copia e tornarci.

## Togliere dei movimenti {#togliere-movimenti}

In *Pulizie* il primo riquadro, **Movimenti**, elenca i wallet dell'archivio. Scegli un wallet e a destra leggi che cosa cambierebbe
togliendo i suoi movimenti, prima di farlo.

![I movimenti di un wallet, con quello che cambierebbe togliendoli](immagini/pulizie-backup/01.png)

- **Il periodo** si sceglie con gli anni in alto o con le due date. Gli estremi sono compresi. Una data vuota vuol dire nessun limite da
  quella parte.
- **Più wallet insieme** si scelgono con Ctrl o Maiusc, o tutti con *Scegli tutti i wallet*.
- **Vedi i movimenti** li apre in *Transazioni*. Con più wallet è spento, perché quel filtro ne conosce uno solo.

Sotto *Che cosa cambia* il programma mostra il risultato di una prova vera: toglie i movimenti, rifà i calcoli, legge i numeri e rimette tutto
com'era.

| Che cosa leggi | Che cosa vuol dire |
|---|---|
| **Plusvalenza**, adesso e dopo | Solo gli anni che cambiano. |
| **Movimenti che tornano da classificare** | Sono l'altra parte di un trasferimento, su un altro wallet. Senza la loro coppia tornano prelievi e depositi da spiegare. |
| **Movimenti creati dal programma** | Quelli nati classificando, per esempio la commissione di un trasferimento. Spariscono insieme al loro. |
| **Hai già presentato** | Gli anni già dichiarati, dal primo anno toccato in avanti. I numeri in archivio non cambiano, ma un quadro rifatto dopo può essere diverso. |

Con un archivio molto grande la prova non parte da sola: c'è un pulsante, con il tempo che ci vuole.

Due caselle decidono che cosa succede prima:

- **Fai prima un backup** è accesa. Se il backup non riesce non si toglie niente.
- **Salva prima quello che non è salvato** compare solo se ci sono altre modifiche in sospeso. Salvandole prima, *Annulla* toglie solo la
  pulizia.

**Fino al Salva si può annullare**, dalla striscia in alto o dal menu a sinistra. Dopo il Salva i movimenti si riprendono da un backup, o
importandoli di nuovo.

## Togliere i movimenti di un elenco CSV {#elenco-csv}

**Elimina da un elenco CSV**, a destra nel riquadro *Movimenti*, toglie i movimenti scritti in un file. Fino alla versione 1.0.67 era nella scheda
*Varie*.

Il file ha una riga di intestazione e poi una riga per ogni movimento da cercare. L'intestazione dice quali campi confrontare: `ID` per il codice
del movimento, oppure il numero del campo, per esempio `[3]` per il wallet. Le righe possono avere più campi, e devono corrispondere tutti.

Prima di eliminare il programma mostra i movimenti trovati e le righe del file che non corrispondono a niente. Poi chiede conferma. **Fino al Salva
si può annullare.**

## Togliere le righe di carta e Fiat Wallet Crypto.com {#righe-crypto-com}

Il riquadro **Crypto.com** riguarda i due conti in euro dell'app, che non sono movimenti in cripto. Il periodo funziona come sopra.

![Le righe della carta Crypto.com di un anno](immagini/pulizie-backup/02.png)

Qui **il file cambia subito**, senza il Salva. Le righe tolte però restano da parte: *Rimetti le righe* le riporta, finché non ne togli altre
dallo stesso conto. Se nel frattempo hai ricaricato il CSV non si raddoppia niente.

Se togli la prima riga di un conto, la [giacenza iniziale](carta-fiat-wallet-cryptocom.html#giacenza-iniziale) torna a zero, perché valeva prima
di quella riga. La pagina lo dice prima, e rimettendo le righe torna anche lei.

**Tipi di movimento scelti da te** toglie le scelte che hai fatto sui movimenti del Fiat Wallet che il programma non conosceva.

## Che cosa c'è da sistemare {#da-sistemare}

Il riquadro **Da sistemare** raccoglie tre cose che il programma sa trovare da solo. Per ognuna mostra l'elenco e l'effetto.

![I bonus Binance importati due volte](immagini/pulizie-backup/03.png)

**Bonus Binance importati due volte.** Nei file del 2026 Binance scrive ogni bonus di Simple Earn due volte, sul conto Earn e sul conto Spot.
Le importazioni meno recenti li prendevano tutti e due, e contavano come reddito in più. Si toglie solo la riga del conto Earn che ha la sua gemella.
Dopo può comparire un saldo negativo: alcune ricompense Binance non sono in nessun file, e i doppioni coprivano una parte di quel buco. La
casella *Avvisami all'avvio* decide se il programma te lo dice da solo.

**Commissioni da collegare.** Le commissioni importate con le prime versioni non sanno a quale movimento appartengono. Il collegamento si vede
nel dettaglio del movimento. Cambia la plusvalenza solo se hai scelto la
[deduzione delle commissioni](calcolo-plusvalenze-opzioni.html#deduzione-commissioni). Quelle che nello stesso secondo hanno più movimenti si collegano a mano, in
*Transazioni*, con il tasto destro.

**Prezzi non trovati.** Quando un prezzo non si trova da nessuna parte il programma lo segna e non lo chiede più. Con *Riprova* il segno si
toglie, per tutte le monete o solo per quelle scelte, e il prezzo si richiede la prossima volta che serve.

## Lo spazio su disco {#spazio-su-disco}

Il riquadro **Spazio su disco** dice che cosa occupa posto nella cartella di lavoro.

![Che cosa occupa posto](immagini/pulizie-backup/04.png)

**Compatta i database** recupera lo spazio delle pagine che il database non usa più. Non cancella nessun dato. Il programma lo fa anche da solo
alla chiusura, quando conviene.

**Tieni solo le ultime 3** elimina le [copie dei movimenti](#copie-dei-movimenti) più vecchie.

## I backup {#backup}

Un backup è un file solo con tutto l'archivio: movimenti, documenti di origine, dichiarazioni, gruppi, opzioni, prezzi scritti a mano e i dati
Crypto.com. Sta nella cartella `ArchivioBackup` e resta finché non lo elimini tu.

![I backup, e che cosa è cambiato da allora](immagini/pulizie-backup/05.png)

I riquadri in alto dividono quelli **fatti da te** da quelli **fatti dal programma**, che ne fa uno da solo prima di un ripristino, di una
pulizia o di un aggiornamento.

Per il backup scelto leggi:

- **Da allora**: quanti movimenti hai adesso in più o in meno, anche wallet per wallet,
- **Che cosa contiene**, con le quantità,
- **Controllo**: il programma legge il file fino in fondo ogni volta che lo scegli, e dice se è rovinato e se questa versione lo può
  ripristinare. Se la dichiarazione di un anno presentato cita quel backup, è scritto qui.

*Copia altrove* lo copia in un'altra cartella, per esempio su un disco esterno. *Importa un backup* fa il contrario: copia qui un file fatto su
un altro computer, senza cambiare i tuoi dati.

> Un backup sullo stesso disco non serve se si rompe il disco. Tienine una copia anche fuori da questo computer.

## Fare un backup {#fare-un-backup}

![La finestra per fare un backup](immagini/pulizie-backup/06.png)

- **Una nota** serve a riconoscerlo dopo. Si può scrivere o cambiare anche più tardi.
- **Tutti i prezzi di mercato**: senza, il backup contiene solo i prezzi che servono ai quadri. Con, il file è molto più grande.
- **Le chiavi API** di solito restano fuori: nel file sono scritte in chiaro, e chi ha il file può usarle.
- **I token già controllati** evita di richiederli uno per uno dopo un ripristino.

Se ci sono modifiche non salvate la finestra lo dice e propone di salvarle prima. Il backup copia quello che è salvato: se scegli di non
salvarle il backup si fa lo stesso, e dopo è scritto quante ne mancano.

## Ripristinare un backup {#ripristinare}

![La finestra che dice che cosa rimettere](immagini/pulizie-backup/07.png)

La finestra mette a confronto adesso e il backup, voce per voce. Scegli che cosa rimettere:

- i dati scelti **prendono il posto** di quelli di adesso,
- i **prezzi di mercato** si aggiungono a quelli che hai già,
- le **dichiarazioni archiviate** restano tutte, si aggiungono solo quelle che ti mancano,
- le **chiavi API** sono spente anche se il backup le contiene, perché quelle in uso di solito sono più recenti.

Prima di cambiare qualcosa il programma controlla il file e fa un backup di com'è adesso. **Se uno dei due non riesce si ferma, e non cambia
niente.**

Alla fine rifà i calcoli e li confronta con quelli registrati nel backup. Se coincidono, i quadri rifatti danno gli stessi numeri di allora. Se
non coincidono, di solito è un prezzo trovato da un'altra parte. Il confronto non si può fare se hai rimesso i movimenti ma non le opzioni, i
gruppi o i prezzi scritti a mano.

Se una parte non è tornata, la striscia in alto dice quale.

In un'installazione nuova la [deduzione delle commissioni](calcolo-plusvalenze-opzioni.html#deduzione-commissioni) parte da *Fino al 2022*. Se
rimetti i movimenti di un backup che non l'aveva, e lasci fuori le opzioni di calcolo, torna su *Mai* come allora. La finestra lo dice prima, e
la striscia dopo. Una scelta fatta da te non cambia.

## Tornare a com'era prima di un ripristino {#tornare-indietro}

Dopo un ripristino la striscia ha il pulsante **Torna a com'era prima**: rimette il backup fatto un attimo prima. Anche questo è un ripristino,
quindi il programma ne fa un altro di com'era, e puoi cambiare idea di nuovo.

Se hai chiuso il programma il pulsante non c'è più, ma il backup sì: è fra quelli fatti dal programma, con la nota *Prima di ripristinare il
backup del* e la data.

## Le copie dei movimenti {#copie-dei-movimenti}

Oltre ai backup il programma tiene da solo delle copie dei **soli movimenti**:

- una di com'erano **prima dell'ultimo Salva**,
- una ogni volta che **una versione nuova** sistema l'archivio. Queste si eliminano da sole dopo sei mesi.

![Le copie dei movimenti](immagini/pulizie-backup/08.png)

**Torna a questi movimenti** li mette al posto di quelli di adesso. Gruppi, opzioni, prezzi e documenti non cambiano, e niente è definitivo fino
al Salva.

## Domande frequenti {#domande}

**Ho salvato e mi sono accorto di aver tolto troppo.** Se è stato l'ultimo Salva, in *Backup e ripristino* apri *Copie dei movimenti* e torna a
quella di prima dell'ultimo Salva. Altrimenti usa il backup che il programma ha fatto prima della pulizia.

**Ho tolto i movimenti di un wallet, come li riprendo?** Da un file basta caricarlo di nuovo. Da un exchange o da una blockchain il programma
riparte dall'ultimo movimento che trova: riscarica quelli tolti alla fine, o tutti se non ne è rimasto nessuno, ma non quelli tolti nel mezzo.
Le classificazioni fatte a mano non tornano: quelle sono solo nel backup.

**Il backup dice che dentro ci sono più movimenti di quelli dichiarati.** È stato fatto con una versione precedente mentre c'erano modifiche non
salvate. I movimenti che contiene sono quelli salvati, e il numero giusto è quello del controllo.

**Con più profili che cosa cambia?** Backup e pulizie riguardano solo il profilo aperto. I prezzi invece sono in comune, vedi
[Profili](profili.html#backup).

[Torna alla documentazione](index.html)
