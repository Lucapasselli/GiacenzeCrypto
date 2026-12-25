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
- [Conti ed estratti](#copertura)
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

**In alto** c'è un riquadro per ogni anno, con la somma versata, quanti acquisti sono giustificati e quanti restano da
giustificare. La scheda si apre sull'ultimo anno chiuso, e si cambia anno premendo il suo riquadro. Sotto ci sono i totali
dell'anno: quanto ha un documento, quanto ha una nota e quanto è da giustificare.

**A sinistra** c'è l'elenco, con tre viste:

- *Acquisti del 2025* (l'anno scelto): una riga per movimento, con data, wallet, tipo, importo in euro, stato e documento.
- *Tutti gli anni*: gli stessi dati per tutto l'archivio.
- *Conti ed estratti*: quali giorni dell'anno hanno un estratto conto, spiegata [più avanti](#copertura).

*Solo da giustificare* nasconde gli acquisti già a posto. Come nelle altre tabelle, il tasto destro sul titolo di una colonna
apre il suo filtro, e il tasto destro su una riga apre il menu dei movimenti.

**A destra** c'è l'acquisto selezionato, con quello che si può fare:

- *Allega un file*, *Collega un documento già archiviato* e *Non richiede giustificativo*.
- *Documenti collegati*: per ogni documento il conto, i giorni che copre, quanti acquisti lo usano, e i pulsanti per aprirlo,
  modificarlo o scollegarlo.
- *Estratti che comprendono i giorni scelti*: gli estratti che hai già archiviato e che coprono la data dell'acquisto, dal
  periodo più corto. *Collega* li collega con un clic. Il programma guarda solo le date, quindi può elencare anche l'estratto di
  un conto che non c'entra: scegli tu.

Se selezioni più acquisti, con Ctrl o Maiusc, a destra trovi la loro somma e le stesse azioni valgono per tutti.

Gli stati sono quattro:

| Stato | Significa |
|---|---|
| Coperto | Ha almeno un giustificativo, e la data del movimento rientra nel suo periodo (o il documento non ha un periodo) |
| Fuori periodo | Ha un giustificativo, ma nessuno dei suoi periodi comprende la data del movimento |
| Non richiesto | Ha solo una nota *Non richiede giustificativo* |
| Non coperto | Non ha né un giustificativo né una nota |

Sono *da giustificare* sia i non coperti sia i fuori periodo: contano insieme nei riquadri degli anni e nei totali. Nel fascicolo e
nel report delle dichiarazioni un fuori periodo si chiama *Coperto, ma fuori periodo*.

## Collegare un estratto conto a molti acquisti {#estratto-conto}

Esempio completo. Hai versato sull'exchange cinque bonifici nel 2024 e hai l'estratto conto annuale della banca in PDF.

1. Apri *Dichiarazioni*, scheda *Giustificativi acquisti*, e premi il riquadro del **2024**.
2. Premi *Seleziona i non coperti*: le cinque righe si selezionano insieme. In alternativa seleziona le righe a mano, con
   Ctrl o Maiusc.
3. Premi *Allega un file a tutti e 5* e scegli il PDF dell'estratto conto.
4. Scrivi la descrizione, per esempio *Estratto conto banca 2024*, e il periodo che il documento copre, per esempio dal
   01/01/2024 al 31/12/2024. Le date si scrivono nella forma gg/mm/aaaa.
5. Conferma. Le cinque righe passano a *Coperto* e nella colonna *Documento* compare *Estratto conto banca 2024*.
6. Premi *Salva* nell'avviso *Collegamenti da salvare* che compare in alto. È lo stesso *Salva* della scheda *Transazioni Crypto*:
   finché non salvi, il collegamento è provvisorio come ogni modifica ai movimenti.

Il file viene copiato nell'archivio del programma, compresso. Se carichi lo stesso file una seconda volta il programma lo
riconosce e non ne conserva una seconda copia.

Se per un bonifico hai già archiviato l'estratto, lo trovi a destra fra gli *Estratti che comprendono i giorni scelti*, oppure con
*Collega un documento già archiviato*, che li elenca tutti.

## Un deposito che non viene da una banca {#nota}

Non tutti i depositi FIAT arrivano da un bonifico. Gli euro possono arrivare dalla vendita di cripto su un altro exchange, da
un rimborso, da un'altra carta. Questi restano *Non coperti* per sempre e il totale degli scoperti non arriva mai a zero.

Per distinguerli dai buchi veri seleziona le righe e premi *Non richiede giustificativo*: scrivi il motivo, per esempio
*Arrivato dalla vendita su un altro exchange*. La nota diventa un piccolo documento collegato alle righe, e il loro stato diventa
*Non richiesto*. Una nota identica scritta due volte è un solo documento, e si ritrova fra quelli che si possono collegare.

La nota è solo un promemoria tuo: il programma non verifica che il motivo sia vero e non decide se un documento serva.

## Il periodo coperto e il controllo della data {#periodo}

Quando colleghi un file puoi indicare il **primo e l'ultimo giorno che il documento copre**, come sta scritto sul documento.
Il programma lo usa per controllare la data: se un movimento cade fuori dal periodo, la riga passa a *Fuori periodo*. Serve anche
a proporre gli estratti che comprendono un giorno e alla vista *Conti ed estratti*.

Esempio. L'estratto conto copre dal 01/01/2024 al 31/12/2024 ed è collegato a un deposito del 15 marzo 2025. La riga mostra
*Fuori periodo*: o hai collegato il documento sbagliato, o il periodo del documento è scritto male.

Se lasci vuoto il periodo il controllo non si fa, e il documento vale per qualunque data. Se una riga ha più documenti, basta che
uno comprenda la data perché sia *Coperto*.

*Modifica*, sotto il documento collegato, ne cambia la descrizione, il periodo e il conto. Il conto serve alla vista *Conti ed
estratti* descritta qui sotto e si può lasciare vuoto.

## Conti ed estratti {#copertura}

La vista *Conti ed estratti* risponde a una domanda diversa: per ogni conto, **quali giorni dell'anno hanno un estratto e quali no**.

Per usarla scrivi, sugli estratti, il **conto** a cui appartengono (per esempio *Conto corrente Banca X*) e il periodo che coprono,
come sta scritto sul documento. Si scrivono nella finestra con cui aggiungi un file e in quella che si apre con *Modifica*. Due
scritture che differiscono solo per maiuscole o spazi doppi sono lo stesso conto.

In alto a sinistra c'è una riga per conto, per l'anno scelto nei riquadri:

| Colonna | Significa |
|---|---|
| Giorni con un estratto | L'anno mese per mese: pieno dove c'è un estratto, rigato dove manca |
| Giorni coperti | Quanti giorni hanno almeno un estratto, sui giorni dell'anno (fino a oggi per l'anno in corso) |
| Estratti | Quanti estratti hanno un periodo che tocca l'anno |
| Stato | *Coperto*, *Con lacune*, *Nessun estratto* o *Senza periodo* |

A destra c'è il conto scelto, con i periodi che mancano scritti per esteso e il pulsante *Aggiungi un estratto*, che conserva un
file e lo assegna al conto senza collegarlo ad acquisti.

Esempio. *Conto Banca X* ha tre estratti del 2025: dal 1° gennaio al 31 marzo, dal 1° aprile al 30 giugno e dal 1° agosto al 31 dicembre. I primi due si toccano, quindi non c'è un buco fra loro. I giorni coperti sono 334 su 365 e manca il periodo dal 1° al 31 luglio, cioè 31 giorni.

Sotto i conti ci sono gli estratti di quello scelto, di tutti gli anni. *Tutti i conti* mostra anche quelli degli altri conti e
quelli su cui non hai scritto il conto, che non contano nel calcolo. Selezionando un estratto, a destra puoi aprirlo o modificarlo.

Cose da sapere:

- Il periodo è **quello che scrivi tu**: il programma non lo ricava dai movimenti né dal contenuto del file. Un estratto senza periodo, o con un solo estremo, non copre niente.
- Un anno compare fra i riquadri anche senza acquisti, se un estratto lo copre.
- Un conto chiuso prima dell'anno scelto compare con tutti i giorni scoperti, perché il programma non sa quando un conto si chiude.
- Per l'anno in corso gli ultimi giorni mancano di solito perché l'estratto non è ancora uscito.
- È un controllo di completezza dei documenti, non una verifica del patrimonio, e non entra in nessun calcolo né nell'archivio delle dichiarazioni.
- Il conto sta nel registro dei documenti, quindi segue i backup. Gli estratti aggiunti da questa vista si scrivono subito, senza passare dal *Salva* dei movimenti.

## Scollegare, correggere, salvare {#scollegare}

- *Scollega*, sotto il documento, lo toglie dagli acquisti selezionati. Il documento resta archiviato e i movimenti non cambiano.
  Per eliminarlo del tutto usa *Gestione Documentale*.
- *Apri* lo apre col programma predefinito del sistema.
- I collegamenti sono modifiche ai movimenti come le altre: *Annulla* in *Transazioni Crypto* li fa tornare indietro.
  In quel caso il file resta comunque archiviato, come documento senza movimenti, e si elimina da *Gestione Documentale*.
- Il collegamento sta su ogni riga scelta, mai sui movimenti collegati ad essa. Annullare la classificazione di un movimento non
  toglie un giustificativo che hai collegato a mano.

## Il fascicolo dell'anno {#fascicolo}

*Fascicolo del 2025* (l'anno scelto) scrive in una cartella a tua scelta tutto quello che serve per rispondere a una richiesta:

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
- Non abbina da solo un bonifico e un deposito: elenca gli estratti che comprendono il giorno, e il collegamento lo fai tu.
- Non sa a quale conto appartiene un estratto: il conto lo scrivi tu, e un errore di battitura crea un conto in più.
