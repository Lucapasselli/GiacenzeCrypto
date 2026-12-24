---
layout: default
title: Giustificativi di spesa degli acquisti
---

# Giustificativi di spesa degli acquisti

- [A cosa serve](#a-cosa-serve)
- [Quali movimenti compaiono](#quali-movimenti)
- [La scheda](#la-scheda)
- [Collegare un estratto conto a molti acquisti](#estratto-conto)
- [Un deposito che non viene da una banca](#nota)
- [Il periodo coperto e il controllo della data](#periodo)
- [La copertura per rapporto](#copertura)
- [Scollegare, correggere, salvare](#scollegare)
- [Il fascicolo dell'anno](#fascicolo)
- [I giustificativi nell'archivio delle dichiarazioni](#archivio)
- [Riservatezza e dimensioni](#riservatezza)
- [Cosa il programma non fa](#limiti)

## A cosa serve {#a-cosa-serve}

In un controllo l'Agenzia delle entrate può chiedere i documenti che dimostrano le somme spese per comprare le
cripto-attività: estratti conto, bonifici, ricevute di acquisto con carta. La scheda **Giustificativi acquisti**, dentro
*Dichiarazioni*, elenca tutti i movimenti per i quali può servire un documento e permette di collegarne uno a ciascuno.

Un documento si collega anche a **molti movimenti insieme**: un solo estratto conto annuale può giustificare tutti i bonifici
dell'anno. Al contrario un movimento può avere più documenti, per esempio l'estratto e la ricevuta dell'exchange.

La scheda è solo informativa. Non cambia nessuna plusvalenza, nessun quadro e nessun totale.

## Quali movimenti compaiono {#quali-movimenti}

Sono gli stessi movimenti che la Dashboard somma nel **Capitale investito**:

- i **depositi FIAT**, cioè gli euro arrivati da fuori su un exchange.
- gli **acquisti diretti** con carta o contanti, registrati come deposito di cripto con *DAC* nel campo 18.

Non compaiono i giroconti fra i tuoi wallet, le commissioni, i prestiti, i prelievi e i rimborsi su carta.

Non compaiono nemmeno gli scambi di euro contro cripto (*Acquisto Crypto*): sono pagati con euro già depositati, e il bonifico
della banca corrisponde al **deposito**. Per questo il giustificativo si collega al deposito e non allo scambio.

## La scheda {#la-scheda}

La tabella ha una riga per movimento, con data, wallet, tipo, importo in euro, stato e documenti collegati. In alto si
filtrano per anno e per stato, e una riga di riepilogo dice quanti sono, quanto valgono e quanti restano senza giustificativo.

Gli stati sono quattro:

| Stato | Significa |
|---|---|
| Coperto | Ha almeno un giustificativo, e la data del movimento rientra nel suo periodo (o il documento non ha un periodo) |
| Coperto, ma fuori periodo | Ha un giustificativo, ma nessuno dei suoi periodi comprende la data del movimento |
| Non richiesto | Ha solo una nota *Non richiede giustificativo* |
| Non coperto | Non ha né un giustificativo né una nota |

Il filtro *Da giustificare* mostra insieme i non coperti e i coperti ma fuori periodo.

Col tasto destro su una riga si apre il menu dei movimenti, come nelle altre tabelle.

## Collegare un estratto conto a molti acquisti {#estratto-conto}

Esempio completo. Hai versato sull'exchange cinque bonifici nel 2024 e hai l'estratto conto annuale della banca in PDF.

1. Apri *Dichiarazioni*, scheda *Giustificativi acquisti*, e scegli l'anno **2024** nel filtro.
2. Premi *Seleziona i non coperti*: le cinque righe si selezionano insieme. In alternativa seleziona le righe a mano, con
   Ctrl o Maiusc.
3. Premi *Allega un file* e scegli il PDF dell'estratto conto.
4. Scrivi la descrizione, per esempio *Estratto conto banca 2024*, e il periodo che il documento copre, per esempio dal
   01/01/2024 al 31/12/2024. Le date si scrivono nella forma gg/mm/aaaa.
5. Conferma. Le cinque righe passano a *Coperto* e nella colonna *Documenti* compare *Estratto conto banca 2024*.
6. Premi *Salva* nella scheda *Transazioni Crypto*: finché non salvi, il collegamento è provvisorio come ogni modifica ai movimenti.

Il file viene copiato nell'archivio del programma, compresso. Se carichi lo stesso file una seconda volta il programma lo
riconosce e non ne conserva una seconda copia.

Per i bonifici del 2025 puoi collegare un documento che hai già archiviato con *Collega un documento già archiviato*, oppure
caricare l'estratto del 2025.

## Un deposito che non viene da una banca {#nota}

Non tutti i depositi FIAT arrivano da un bonifico. Gli euro possono arrivare dalla vendita di cripto su un altro exchange, da
un rimborso, da un'altra carta. Questi restano *Non coperti* per sempre e il totale degli scoperti non arriva mai a zero.

Per distinguerli dai buchi veri seleziona le righe e premi *Non richiede giustificativo*: scrivi il motivo, per esempio
*Arrivato dalla vendita su un altro exchange*. La nota diventa un piccolo documento collegato alle righe, e il loro stato diventa
*Non richiesto*. Una nota identica scritta due volte è un solo documento, e si ritrova fra quelli che si possono collegare.

La nota è solo un promemoria tuo: il programma non verifica che il motivo sia vero e non decide se un documento serva.

## Il periodo coperto e il controllo della data {#periodo}

Quando colleghi un file puoi indicare il **primo e l'ultimo giorno che il documento copre**, come sta scritto sul documento.
Il programma lo usa per un solo controllo: se la data di un movimento cade fuori dal periodo, la riga passa a *Coperto, ma
fuori periodo*.

Esempio. L'estratto conto copre dal 01/01/2024 al 31/12/2024 ed è collegato a un deposito del 15 marzo 2025. La riga mostra
*Coperto, ma fuori periodo*: o hai collegato il documento sbagliato, o il periodo del documento è scritto male.

Se lasci vuoto il periodo il controllo non si fa, e il documento vale per qualunque data. Se una riga ha più documenti, basta che
uno comprenda la data perché sia *Coperto*.

*Periodo e descrizione* cambia i dati di un documento già collegato. Nella stessa finestra c'è anche il campo *Rapporto*, che serve alla copertura per rapporto descritta qui sotto e si può lasciare vuoto.

## La copertura per rapporto {#copertura}

Il pulsante *Copertura per rapporto* apre una finestra che risponde a una domanda diversa: per ogni conto, **quali giorni dell'anno hanno un estratto e quali no**.

Per usarla scrivi, sugli estratti conto, il **rapporto** a cui appartengono (per esempio *Conto corrente Banca X*) e il periodo che coprono, come sta scritto sul documento. Il rapporto si scrive nella finestra *Periodo e descrizione* e in quella con cui si aggiunge un file. Due scritture che differiscono solo per maiuscole o spazi doppi sono lo stesso rapporto.

In alto, per l'anno scelto, ci sono quattro schede con i totali e una tabella con una riga per rapporto:

| Colonna | Significa |
|---|---|
| Estratti nell'anno | Quanti estratti hanno un periodo che tocca l'anno |
| Periodo atteso | L'anno intero, o fino a oggi per l'anno in corso |
| Giorni coperti, scoperti | Quanti giorni del periodo atteso hanno almeno un estratto, e quanti nessuno |
| Stato | *Coperto*, *Con lacune*, *Nessun estratto nell'anno* o *Estratti senza periodo* |
| Lacune | I tratti scoperti, e quanti estratti del rapporto non hanno un periodo valido |

Esempio. *Conto Banca X* ha tre estratti del 2025: dal 1° gennaio al 31 marzo, dal 1° aprile al 30 giugno e dal 1° agosto al 31 dicembre. Gli ultimi due si toccano, quindi non c'è un buco fra loro. I giorni coperti sono 334 su 365 e la lacuna è dal 1° al 31 luglio, cioè 31 giorni.

Sotto la tabella ci sono gli estratti del rapporto scelto, o tutti i giustificativi se non ne scegli nessuno (con Ctrl togli la scelta). Da lì puoi *Aggiungere un estratto* senza collegarlo ad acquisti, cambiare *Rapporto e periodo* di un estratto e aprirlo. Gli estratti senza rapporto compaiono nell'elenco ma non contano nel calcolo. Come per gli altri elenchi, la ricerca e i filtri per colonna valgono per la tabella in cui li usi.

Cose da sapere:

- Il periodo è **quello che scrivi tu**: il programma non lo ricava dai movimenti né dal contenuto del file. Un estratto senza periodo, o con un solo estremo, non copre niente.
- Un conto chiuso prima dell'anno scelto compare con tutti i giorni scoperti, perché il programma non sa quando un conto si chiude.
- Per l'anno in corso gli ultimi giorni mancano di solito perché l'estratto non è ancora uscito.
- È un controllo di completezza dei documenti, non una verifica del patrimonio, e non entra in nessun calcolo né nell'archivio delle dichiarazioni.
- Il rapporto sta nel registro dei documenti, quindi segue i backup. Gli estratti aggiunti da questa finestra si scrivono subito, senza passare dal *Salva* dei movimenti.

## Scollegare, correggere, salvare {#scollegare}

- *Scollega* toglie un documento dalle righe selezionate. Il documento resta archiviato e i movimenti non cambiano. Per
  eliminarlo del tutto usa *Gestione Documentale*.
- *Apri il documento* lo apre col programma predefinito del sistema.
- I collegamenti sono modifiche ai movimenti come le altre: *Annulla* in *Transazioni Crypto* li fa tornare indietro.
  In quel caso il file resta comunque archiviato, come documento senza movimenti, e si elimina da *Gestione Documentale*.
- Il collegamento sta su ogni riga scelta, mai sui movimenti collegati ad essa. Annullare la classificazione di un movimento non
  toglie un giustificativo che hai collegato a mano.

## Il fascicolo dell'anno {#fascicolo}

*Fascicolo dell'anno* scrive in una cartella a tua scelta tutto quello che serve per rispondere a una richiesta:

- un Excel **Elenco acquisti** con due fogli: i movimenti dell'anno con lo stato e i documenti, e l'elenco dei documenti con
  descrizione, periodo e numero di movimenti.
- la sottocartella **Documenti** con i file collegati, scompattati e con il loro nome originale.

Se hai scelto *Tutti gli anni* il programma chiede di quale anno. A fine lavoro dice quanti acquisti dell'anno sono ancora senza
giustificativo né nota.

## I giustificativi nell'archivio delle dichiarazioni {#archivio}

Quando generi una dichiarazione (quadro W/RW o RT) il programma chiede quali documenti includere nell'archivio. I giustificativi
**non sono documenti di origine**: hanno una casella a parte, *Giustificativi di spesa con movimenti del 2024* (l'anno della dichiarazione), **spenta**
di default. Se la spunti entrano solo quelli collegati a movimenti di quell'anno, in una sottocartella *Giustificativi 2024*
dentro *Documenti di origine*, elencati nell'indice.

Un giustificativo collegato a movimenti di più anni entra in tutte le dichiarazioni di quegli anni in cui lo scegli.

## Riservatezza e dimensioni {#riservatezza}

- Un estratto conto contiene **anche le altre operazioni del conto**, i saldi e l'IBAN. Se serve, collega una copia con le sole
  pagine utili.
- I file sono conservati compressi, **non cifrati**, nella cartella *DocumentiFonte* del profilo, e finiscono in ogni backup
  così come sono.
- Il programma chiede conferma prima di conservare un file sopra i 20 MB, perché i backup crescono della stessa misura.
- Le segnalazioni e l'invio dei log non includono i documenti. *Chiedi a IA* non li apre.
- Con più profili ogni profilo ha i suoi documenti.

## Cosa il programma non fa {#limiti}

- Non legge il contenuto dei documenti: non confronta importi e date dell'estratto con quelli dei movimenti. Il collegamento lo
  decidi tu.
- Non stabilisce quali documenti l'Agenzia delle entrate accetti né quanti ne servano.
- Non propone da solo l'abbinamento fra un bonifico e un deposito.
- Non sa a quale conto appartiene un estratto: il rapporto lo scrivi tu, e un errore di battitura crea un rapporto in più.
