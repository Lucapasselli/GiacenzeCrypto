---
layout: default
title: Le mie dichiarazioni
---

# Le mie dichiarazioni

- [A cosa serve](#a-cosa-serve)
- [Le sezioni degli anni](#riquadri)
- [Prima di cominciare](#prima)
- [Le domande](#domande)
- [Modificare le risposte](#modifica)
- [Che cosa risulta](#risultato)
- [Quando una risposta cambia gli anni dopo](#cascata)
- [Il riepilogo per la compilazione](#riepilogo)
- [I righi nei PDF dei quadri](#pdf)
- [Cosa la scheda non fa](#limiti)

## A cosa serve {#a-cosa-serve}

La scheda **Le mie dichiarazioni**, dentro *Dichiarazioni*, raccoglie in una sezione per anno tutto quello che serve per una dichiarazione: che cosa manca, che cosa risulta con i dati di adesso e che cosa resta da versare.

È pensata per chi non conosce i righi della dichiarazione. Il programma chiede solo i dati che non può sapere da solo e che cambiano un numero, con domande in parole semplici. Il nome del rigo resta scritto accanto a ogni domanda e a ogni risultato, per chi lo deve ricopiare sul modulo, con l'icona *Info* che spiega che cosa contiene.

La scheda non ha regole proprie. Le domande sono quelle che il programma fa già quando archivi una dichiarazione, e i calcoli sono quelli delle schede [Riporti](riporti.html) e [Versamenti](versamenti.html). Le risposte si scrivono negli stessi posti di quelle schede, e si possono [modificare](#modifica) da qui o da lì.

Per capire come funzionano i righi, i crediti e il modello F24, con esempi, c'è la [Guida ai righi, ai crediti e al modello F24](guida-righi-crediti-f24.html).

## Le sezioni degli anni {#riquadri}

C'è una sezione per ogni anno d'imposta dal primo all'ultimo con una dichiarazione archiviata, fra il 2023 e il 2025, con la più recente in cima.

Ogni sezione si apre e si chiude con un clic sulla sua intestazione. Chiusa resta una riga sola, con l'anno, lo stato e i numeri principali: l'imposta sulle plusvalenze (o la perdita da riportare), il bollo e quanto resta da versare. Così, anche dopo molti anni, le dichiarazioni stanno tutte a vista senza scorrere la pagina. Aperta mostra tutto il resto. All'apertura della scheda è aperta solo la sezione su cui c'è da fare qualcosa adesso, e finché il programma resta aperto ricorda quelle che apri o chiudi tu. *Apri tutto* e *Chiudi tutto* le aprono o le chiudono insieme. Anche *Prima di cominciare* e la descrizione della scheda sono sezioni che si aprono a richiesta. La descrizione, *Come funziona questa scheda*, riassume questa pagina: come si legge una sezione, gli stati con i loro colori, i passi per completare una dichiarazione e quello che conviene sapere.

Una dichiarazione si archivia con la stampa del quadro, dalla scheda *RT & Analisi P&L* per il T/RT e dalla scheda *RW/W* per il W/RW. Un anno in mezzo senza dichiarazione ha una sezione che lo dice.

Nell'intestazione c'è lo stato:

| Stato | Che cosa vuol dire |
|---|---|
| **Completa** | non manca niente e non resta niente da versare |
| **Da versare** | le risposte ci sono, resta da versare l'importo indicato |
| **Da completare** | manca una dichiarazione archiviata oppure mancano delle risposte |
| **In attesa** | va prima completato un anno precedente, da cui questo dipende |
| **Manca la dichiarazione archiviata** | per quell'anno non c'è né il T/RT né il W/RW |

Gli anni vanno dal più vecchio al più recente, perché ogni dichiarazione parte da quella prima: un credito, una perdita da riportare, gli acconti del bollo.

Quando ci sono delle domande, nell'intestazione c'è anche il pulsante **Rispondi**, che si usa senza aprire la sezione. Aperta, la sezione elenca che cosa manca, che cosa risulta, i versamenti con il modello F24 e le risposte che hai già dato, con il pulsante [Modifica le risposte](#modifica). I pulsanti *Apri Versamenti* e *Apri Riporti* portano alle due schede con tutti i dettagli.

## Prima di cominciare {#prima}

La sezione *Prima di cominciare* riguarda le minusvalenze di anni che il programma non conosce, per esempio di quando non lo usavi ancora. Il programma conosce solo le perdite delle dichiarazioni che hai archiviato qui: le altre, se non le scrivi, non le usa.

Con *Aggiungi una minusvalenza* si scrive l'anno, il gruppo, la perdita e la parte da riportare, come nella scheda [Riporti](riporti.html#scrivere). La sezione elenca quelle già scritte a mano, ognuna con il pulsante *Modifica*, e chiusa ne dice il numero.

I crediti avanzati da una dichiarazione che il programma non ha si chiedono invece nella sezione del primo anno, con le domande qui sotto.

## Le domande {#domande}

Il pulsante **Rispondi** apre la stessa finestra delle domande dell'archiviazione, con le domande che mancano per quell'anno. Un campo vuoto o *Lo decido dopo* non scrive niente, e la domanda resta nella sezione. Una risposta data, zero compreso, non si chiede più.

Le domande possibili:

| Domanda | Quando si fa | Dove va la risposta |
|---|---|---|
| La perdita dell'anno è indicata nella dichiarazione? | l'anno chiude in perdita | registro delle minusvalenze |
| Una minusvalenza di un anno prima è indicata nella sua dichiarazione? | quell'anno non ha una sezione qui, e quest'anno ci sono plusvalenze su cui usarla | registro delle minusvalenze |
| Del credito d'imposta sulle plusvalenze dell'anno prima, quanto hai chiesto a rimborso? | l'anno prima ha lasciato un credito | RX21 colonna 4 dell'anno prima e RT45 di quest'anno |
| Ti era avanzato un credito d'imposta sulle plusvalenze? | il programma non ha il T/RT dell'anno prima, dal 2024 | RT45 |
| Del credito d'imposta sulle plusvalenze, quanto hai già usato con il modello F24? | c'è un credito, solo per il 2024 | RT112 colonna 2 |
| Del credito del bollo dell'anno prima, quanto hai chiesto a rimborso? | l'anno prima ha lasciato un credito del bollo | RX27 colonna 4 dell'anno prima e RW8 colonna 2 |
| Ti era avanzato un credito del bollo? | il programma non ha il W/RW dell'anno prima, dal 2024 | RW8 colonna 2 |
| Del credito del bollo, quanto hai già usato con il modello F24? | c'è un credito del bollo | RW8 colonna 3 |
| Ti era avanzato un credito sui redditi finanziari, e quanto ne hai già usato? | l'anno ha redditi finanziari, per esempio derivati, nel 2024 o nel 2025 | RT111 colonne 1 e 2 |
| L'imposta sulle plusvalenze è questa? | le domande sopra hanno una risposta | RT90 |
| L'imposta sui redditi finanziari è questa? | le domande sopra hanno una risposta | RT74 |

Le ultime due arrivano per ultime perché l'imposta dipende dalle altre risposte, e non si chiedono quando l'imposta è zero. Il campo si apre con l'importo calcolato: se nella dichiarazione presentata hai scritto un altro importo, lo correggi lì. Dopo le risposte il programma propone anche di registrare l'uso delle minusvalenze degli anni prima, così gli anni dopo sanno quanto ne resta.

## Modificare le risposte {#modifica}

In fondo alla sezione di un anno, *Le risposte che hai dato* elenca quelle scritte fin qui con il loro valore, comprese quelle date archiviando una dichiarazione o scritte nelle schede *Riporti* e *Versamenti*. Il pulsante **Modifica le risposte** le riapre tutte nella stessa finestra delle domande, con i valori di adesso:

- cambia quelle che vuoi e premi *Salva le risposte*. Le altre restano come sono
- un campo vuoto, o *Togli la risposta, lo decido dopo*, cancella la risposta, e la domanda torna fra quelle da completare
- la parte di un credito già usata con il modello F24 non può superare il credito. Se porti un credito a zero, si toglie anche quella parte

Dopo una modifica il programma chiede solo quello che è cambiato. Se l'uso delle minusvalenze che avevi registrato non è più quello che risulta, propone di aggiornarlo. Se l'imposta calcolata è diversa da quella che avevi confermato, la chiede di nuovo, con il valore nuovo già scritto.

**Una risposta può non coincidere più** con quello che risulta, per esempio perché hai modificato l'anno prima. La sezione lo scrive sotto le risposte, con i due importi. Per esempio, con numeri inventati: nel 2025 hai scritto un credito di 400 euro dal 2024, poi correggi il 2024 e il credito diventa di 200 euro. Il programma non cambia da solo quello che hai scritto: la sezione del 2025 dice che il credito scritto è di 400 euro e che adesso ne risultano 200, e con *Modifica le risposte* lo aggiorni. La stessa frase compare anche quando hai scritto apposta un importo diverso da quello calcolato, perché nella dichiarazione presentata c'era quello, e in quel caso non c'è niente da fare.

Una modifica non cambia le dichiarazioni archiviate. I righi compilati si aggiornano archiviando di nuovo il quadro, oppure con il [riepilogo per la compilazione](#riepilogo).

## Che cosa risulta {#risultato}

Con i dati di adesso la sezione mostra i righi dell'anno, ognuno con il nome in parole semplici, il rigo del modulo e l'importo. Per esempio, per un 2025 con una plusvalenza di 6.500 euro e nessun credito o perdita (numeri inventati):

| Che cosa è | Rigo | Importo |
|---|---|---|
| Plusvalenza delle cripto-attività | RT57 col. 2 | 6.500,00 euro |
| Imposta sulle plusvalenze da versare | RT90 | 1.690,00 euro |
| Imposta sul valore delle cripto-attività dell'anno (bollo) | RW8 colonna 1 | 300,00 euro |

Sotto ci sono i versamenti con il modello F24 di quell'anno: che cosa si versa, il codice tributo, la scadenza, quanto hai già versato e quanto resta. Quello che resta da versare conta solo i versamenti scritti nella scheda [Versamenti](versamenti.html#versamenti): un versamento già fatto si scrive lì con *Ho pagato*, e la sezione si aggiorna. La stessa scheda prepara anche il PDF del modello. I pulsanti *Apri Versamenti* e *Apri Riporti* aprono le due schede già sull'anno della sezione.

Un anno chiuso in perdita mostra la perdita dell'anno e la parte che si riporta negli anni dopo, quella che va nel modulo (RT57 colonna 1 e RT105 colonna 5). Per il 2023 e il 2024 è solo la parte oltre i 2.000 euro, come nella stampa del quadro: con una perdita di 5.000 euro si riportano 3.000 euro.

Per il 2023 i righi hanno i nomi del modulo di quell'anno, per esempio RT39 al posto di RT90, RT33 colonna 1 e RT94 colonna 5 per la perdita.

## Quando una risposta cambia gli anni dopo {#cascata}

Una risposta di un anno può cambiare i numeri degli anni dopo: un credito chiesto a rimborso non si riporta, una perdita non indicata non si usa. Dopo le risposte la scheda ricalcola tutte le sezioni, e quelle cambiate lo dicono nell'intestazione: *Cambiata dopo le risposte del 2024*.

Per lo stesso motivo, finché un anno ha domande da cui dipendono i numeri degli anni dopo, quelli dopo aspettano. La loro sezione ha lo stato *In attesa del 2024*, mostra i numeri di adesso e non chiede ancora di confermare l'imposta, che con le risposte del 2024 può cambiare.

## Il riepilogo per la compilazione {#riepilogo}

Nella sezione di un anno, il pulsante **Riepilogo per la compilazione** chiede per quale modello lo vuoi, *Redditi Persone fisiche* o *730*, e prepara un PDF con i righi che il programma conosce per quella dichiarazione, da ricopiare sul modulo. Per il modello Redditi Persone fisiche contiene:

- **quadro RT**: corrispettivi, costi, risultato e la catena dell'imposta (RT43, RT88, RT89, RT45, RT90, RT112), e i redditi finanziari se ci sono. In un anno in perdita resta RT112, se c'è un credito dell'anno prima
- **quadro RW, rigo RW8**: le sei colonne
- **quadro RX**: i righi RX20, RX21 e RX27
- **modello F24**: i righi dell'anno, con il dovuto, il versato e quello che resta
- **note**: che cosa manca e da dove viene ogni numero.

Per ogni rigo il riepilogo dice se il valore è calcolato, se vale zero (sul modulo la casella resta vuota) o se il programma non lo sa ancora.

Per il **modello 730** contiene invece i righi che scrivi tu nei quadri T e W, perché l'imposta la calcola chi presta l'assistenza fiscale nel prospetto 730-3 (vedi la [guida ai righi](guida-righi-crediti-f24.html#730)):

- **quadro T, sezione V**: T41 (colonne 1 e 2 per il 2024, colonne 3 e 4 per il 2025), T43, T45 e T112 colonna 1 (per il 2024 anche la colonna 2), e i redditi da derivati in T11 con il credito di T111
- **quadro W, rigo W8**: le colonne 2, 3 e 4
- **da riscontrare nel 730-3**: l'imposta sulle plusvalenze, la perdita da riportare, il bollo dell'anno e il bollo a debito o a credito, calcolati con le stesse regole
- **altri righi del 730**: I2 (quanto credito usare in F24), F6 colonne 8 e 9 (acconto del bollo minore o non dovuto), F14 (eccedenza di versamento), che sono tue scelte o dati che il programma non calcola
- **modello F24**: gli stessi righi, che con il 730 prepara chi presta l'assistenza fiscale

Il 730 non ha il quadro RX. Per il 2023 il 730 non aveva il quadro T: il riepilogo mostra i righi del quadro RT del Redditi PF, che le istruzioni dicono di presentare insieme al 730, e il rigo W8 di quell'anno ha solo la colonna 7.

Il riepilogo si apre subito. Poi il programma propone di **allegarlo** alle dichiarazioni archiviate dello stesso anno, T/RT e W/RW: le dichiarazioni restano come sono, il riepilogo si aggiunge come allegato con la data di oggi nel nome e si vede nell'*Archivio dichiarazioni*. Così, quando aggiungi una risposta dopo aver archiviato, la dichiarazione archiviata non cambia e il riepilogo nuovo la accompagna.

## I righi nei PDF dei quadri {#pdf}

Quando archivi una dichiarazione, il PDF del quadro RT e quello del quadro RW stampano sul modulo anche i righi che dipendono dalle tue risposte, se il programma li conosce tutti:

| Quadro | Righi | Quando si stampano |
|---|---|---|
| RT | RT43, RT88, RT89, RT45, RT90, RT112 (per il 2023 RT34, RT36, RT37, RT38 e RT39) | quando per quell'anno, e per quelli prima da cui dipende, non mancano risposte. In un anno in perdita solo RT112, se c'è un credito |
| RT | RT71-RT74, RT15, RT111 (redditi finanziari, 2024 e 2025) | come sopra, con il credito dell'anno prima scritto |
| RW | RW8 colonne 2-6 (per il 2023 solo la colonna 5, uguale alla 1) | quando le colonne 2 e 3 si conoscono e gli acconti dell'anno risultano versati o non dovuti. La colonna 2 vale zero da sola se l'anno prima è completo e non ha lasciato un credito |
| RX | RX20 e RX21 nel PDF del RT, RX27 nel PDF del RW | quando c'è almeno un valore: colonne 1 e 2, la 4 se il rimborso chiesto è scritto, la 5 se si può ricavare |

Se nella cartella *Immagini* manca il modulo del quadro RX, la pagina lo dice e porta i valori come testo.

Valgono anche le risposte date nella finestra dell'archiviazione stessa, prima che si scrivano. Una casella a zero resta vuota. Una nota nelle pagine delle note del PDF dice quali righi sono stampati e da dove vengono, oppure perché non lo sono. La colonna 3 di RX non si stampa mai (vedi sopra). Nei PDF del quadro T e del quadro W, quelli del modello 730, questi righi non si stampano.

I valori stampati non entrano fra i totali archiviati: archiviare di nuovo con le stesse risposte non fa risultare diversa una dichiarazione. Se aggiungi una risposta dopo aver archiviato, puoi archiviare una nuova copia, che ha i righi nuovi nel PDF, oppure allegare il riepilogo.

## Cosa la scheda non fa {#limiti}

- Non compila il modulo della dichiarazione e non cambia le dichiarazioni archiviate.
- Non calcola il 2026 e gli anni dopo, che hanno due aliquote.
- Non chiede quello che non cambia un numero del programma.
- Ha gli stessi limiti delle schede [Riporti](riporti.html#limiti) e [Versamenti](versamenti.html#limiti), perché ne usa le regole.

Il programma non dà consulenza fiscale. Prima di un versamento conviene riscontrare gli importi con un professionista.
