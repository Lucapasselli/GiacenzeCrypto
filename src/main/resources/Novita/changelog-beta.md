# Novità delle versioni di prova

Una sezione per ogni versione di prova (beta), con ciò che è cambiato rispetto alla beta precedente. La mostra il
programma all'avvio di una beta, ed è la descrizione della beta su GitHub. L'elenco completo delle novità della versione
in preparazione è nella sezione "in lavorazione" di docs/documentazione/changelog.md, dove ogni voce di questo file
compare con lo stesso titolo. Questo file non è una pagina del sito.

## Versione 1.0.67.07

*Pubblicata il 1° gennaio 2027*

Questa versione fa riconoscere gli NFT dal nome della loro collezione. Le regole di calcolo non cambiano. È una versione di prova, meglio fare un backup prima di usarla. Anche i derivati restano in versione di prova e possono cambiare, pure nei valori calcolati. La prossima versione definitiva sarà la 2.0.

**Nuove implementazioni**

- **NFT con il nome della collezione**: di un NFT si vedevano solo il numero e il contratto, e per capire che cosa fosse bisognava aprire la transazione. Ora sopra c'è il nome della sua collezione, quando la blockchain lo dà, e sotto restano il numero e il contratto. Si legge nelle tabelle, nella scheda a destra e nelle finestre di un movimento, e si può usare per cercare e filtrare. Vale anche per gli NFT già in archivio, senza importare di nuovo.

## Versione 1.0.67.06

*Pubblicata il 1° gennaio 2027*

Questa versione legge anche l'Excel di Binance, riconosce anche le spese della carta OKX regolate insieme e spiega da dove viene il costo di una vendita. Le regole di calcolo non cambiano. È una versione di prova, meglio fare un backup prima di usarla. Anche i derivati restano in versione di prova e possono cambiare, pure nei valori calcolati. La prossima versione definitiva sarà la 2.0.

**Nuove implementazioni**

- **Da dove viene il costo**: nella scheda di un movimento e nel *Dettaglio LiFo* il pulsante *Origine del costo* dice in quali acquisti, premi o scambi con plusvalenza è nato il costo di una vendita o di uno scambio, anche molti passaggi prima, e quanti euro porta ognuno. Prima si vedevano solo i lotti, cioè un passo indietro. Nessun calcolo cambia.

- **Binance, transazioni in formato Excel**: il file delle transazioni si può caricare anche se lo hai scaricato in Excel invece che in CSV. Dà gli stessi movimenti, e chi ha già importato il CSV dello stesso periodo non si ritrova doppioni.

**Correzione di bug**

- **Estratto conto della carta OKX**: la carta può regolare più spese insieme, e queste restavano non abbinate. Ora il movimento si divide in uno per spesa, ognuno con il suo esercente e il suo addebito. Chi ha già caricato un estratto lo ricarica: si aggiungono solo le spese che mancavano. Nella pagina *Tutte le carte* una spesa uscita dal wallet in più volte è una riga sola.

- **Carica un file, al posto di Carica CSV**: prima di importare, il programma poteva contare come nuovi dei movimenti che avevi già. Succedeva con gli scambi di più monete nello stesso secondo. Sbagliava solo il conteggio, non l'importazione.

- **Raccordo di un estratto ai movimenti già importati**: gli stessi scambi di più monete risultavano senza corrispondenza, e il file non si collegava a quei movimenti. Ora si riconoscono. Per completare un raccordo già fatto si ripete con lo stesso file.

- **File Excel al posto del CSV**: un file Excel veniva letto come testo, con centinaia di righe sconosciute da segnalare. Ora quello delle transazioni di Binance si legge, e per gli altri *Carica un file* dice subito che serve il CSV e come scaricarlo.

- **Tutte le carte, tutti i dati di una spesa**: la finestra che si apre con un doppio clic tagliava le ultime note quando erano lunghe, e con i caratteri grandi lasciava fuori l'importo. Ora si legge tutto.

## Versione 1.0.67.05

*Pubblicata il 31 dicembre 2026*

Questa versione aggiunge una spiegazione dell'anno in parole semplici e rende molto più veloci i prezzi dalle pool DEX. È una versione di prova, meglio fare un backup prima di usarla. Anche i derivati restano in versione di prova e possono cambiare, pure nei valori calcolati. La prossima versione definitiva sarà la 2.0.

**Nuove implementazioni**

- **L'anno in breve**: il riepilogo per la compilazione comincia con una parte per chi non conosce i righi. Dice da dove viene il guadagno dell'anno, quanto valevano le cripto in ogni wallet a inizio e a fine anno, quanto hai investito e quanto cashout hai fatto, e che cosa manca prima di presentare la dichiarazione. Si apre anche a video, con *Da dove viene* nella scheda *Le mie dichiarazioni*.

**Correzione di bug**

- **Prezzi dalle pool DEX, calcoli lentissimi con gli NFT**: con l'opzione accesa il programma cercava nelle pool anche gli NFT, che lì non ci sono, e *Giacenze a data* poteva restare ferma a lungo. Ora gli NFT si saltano. La ricerca è più veloce anche per gli altri token, e i valori non cambiano.

- **Prezzi dalle pool DEX, primo calcolo di ogni giorno lento**: con la data di oggi i token senza una pool utile si cercavano di nuovo ogni giorno. Ora il programma ricorda per 7 giorni che non ce l'hanno. Vale solo per il valore di oggi. Il primo calcolo con questa versione può essere ancora lento.

- **Giacenze a data, prezzo scritto a mano con la data di oggi**: valeva solo per quel giorno, e il giorno dopo un NFT tornava a zero. Ora con la data di oggi il prezzo non si può scrivere, e il programma dice di scegliere un giorno passato. Lì il prezzo resta.

- **Bitget, depositi in euro**: le righe "Fiat balance increase from deposit" venivano scartate, e gli euro mancavano dal saldo. Ora sono depositi in euro. Chi ha già importato il file lo ricarica: entrano solo le righe che mancavano.

- **Deduzione delle commissioni, a scelta**: reinstallando il programma e rimettendo un backup di prima, la deduzione restava su *Fino al 2022* e cambiavano gli anni già calcolati. Ora torna com'era nel backup.

- **Che cosa c'è da salvare**: con *Nascondi SCAM* acceso, *Mostrali* non faceva vedere i token SCAM fra le modifiche da salvare. Ora ci sono.

## Versione 1.0.67.04

*Pubblicata il 30 dicembre 2026*

Questa versione permette di dedurre le commissioni dalla plusvalenza e di dare un costo unico agli scambi con più monete. Sono due scelte in *Opzioni di calcolo*: chi usa già il programma le trova spente, e nessun numero cambia finché non le attiva. Il resto riguarda la pagina *Transazioni*. È una versione di prova, meglio fare un backup prima di usarla. Anche i derivati restano in versione di prova e possono cambiare, pure nei valori calcolati.

**Nuove implementazioni**

- **Deduzione delle commissioni, a scelta**: le commissioni di acquisti, vendite e scambi possono ridurre la plusvalenza mai, fino al 2022, fino al 2022 anche se vendi dopo, sempre, o solo per gli scambi che non generano plusvalenza. Prima di scegliere vedi come cambia ogni anno. Di ogni vendita si può vedere da quali commissioni arriva la deduzione. Una scelta a parte aggiunge quelle dei trasferimenti fra i propri wallet. Un'installazione nuova parte da *Fino al 2022*, chi usa già il programma resta su *Mai*.

- **Opzioni, che cosa dicono le fonti**: in *Opzioni di calcolo* e *Rewards* un riquadro avvisa quando una scelta non è conforme alla Circolare 30/E del 2023, con la pagina da leggere. Dove le fonti non si pronunciano, una riga lo dice. Nessun numero cambia.

- **Scambi con più monete, costo unico a scelta**: quando cedi o ricevi più monete insieme, per esempio entrando e uscendo da una pool, le unità ricevute potevano avere costi diversi. Con la nuova opzione ogni unità ha lo stesso costo. Il totale delle plusvalenze non cambia, può cambiare in quale vendita si vede. Di norma è spenta. La scheda del movimento, il suo dettaglio e il *Dettaglio LiFo* dicono da dove viene il costo.

- **Scambi con più monete, riconoscibili in tabella**: in *Transazioni* le righe di uno stesso scambio hanno sopra un'intestazione con lo scambio intero e i totali in euro. Prima sembravano scambi diversi nello stesso secondo.

- **Commissioni nella riga del loro movimento**: un nuovo pulsante in *Transazioni* toglie le righe delle commissioni collegate a un movimento e le mette nella sua riga, con una colonna in più. La plusvalenza della riga le comprende, con scritto sotto quanto viene da loro. Di norma è spento, e calcoli e dichiarazioni non cambiano.

- **Token SCAM nascosti con un clic**: il pulsante *Nascondi SCAM* sta accanto ai filtri di *Transazioni*, dice quanti movimenti toglie e resta acceso anche al prossimo avvio. Prima era una casella dentro *Altri filtri*.

- **Scheda Transazioni Crypto, rinnovata**: la scheda del movimento sta ora in basso, così la tabella mostra più colonne. Chi l'aveva spostata a destra la ritrova lì. Dice anche se una moneta è una cripto, un NFT, un E-Money token, un derivato o una valuta, e un NFT si riconosce già nella tabella.

- **Dettaglio LiFo, riquadri più leggibili**: la moneta sta su una riga sua, con il suo tipo. Prima una quantità con molti decimali la nascondeva. Anche i numeri delle tabelle dei lotti sono in formato italiano.

- **Quadri T e RT, più opzioni scritte nel PDF**: la pagina delle opzioni dice anche se le commissioni non generano plusvalenza, se i premi fino al 2022 hanno costo di carico zero e se i movimenti non classificati sono rimasti fuori. Le dichiarazioni già presentate non risultano diverse.

- **Normative, due documenti in più**: la circolare 165/E del 1998 sul calcolo dei redditi finanziari e la risposta 344 del 2020 sulle commissioni di vendita. Arrivano con *Aggiorna da GitHub*.

**Correzione di bug**

- **Quadri T e RT fino al 2022, frase sugli scambi**: il PDF diceva che gli scambi fra cripto con le stesse caratteristiche non erano rilevanti, anche quando il calcolo li contava. I numeri erano giusti. Una dichiarazione già presentata resta com'è, per una ancora in preparazione si preme *Ricalcola*.

## Versione 1.0.67.03

*Pubblicata il 28 dicembre 2026*

Questa versione finisce di rinnovare il programma: un menu a sinistra al posto delle linguette, e le pagine rimaste, comprese quelle di *Opzioni*, con lo stesso schema delle altre. Le regole di calcolo delle plusvalenze e dei quadri non cambiano. Alcune correzioni riguardano però opzioni che tornavano al valore di prima e importi letti male: conviene leggerle. È una versione di prova, meglio fare un backup prima di usarla. Anche i derivati restano in versione di prova e possono cambiare, pure nei valori calcolati.

**Nuove implementazioni**

- **Menu a sinistra al posto delle linguette**: tutte le pagine sono in un menu solo, divise per gruppi e alcune con un nome più corto. Accanto a una voce c'è il numero degli errori che si correggono lì. In fondo ci sono i movimenti da salvare con *Salva* e *Annulla*, il profilo aperto e l'avviso di una versione nuova. Il menu si può ridurre alle sole icone. C'è una pagina di manuale, con la tabella dei nomi di prima.

- **Periodo in un pulsante, solo dove serve**: le due date in alto non ci sono più. Il periodo sta in *Transazioni* e nelle due pagine *Crypto.com*, le sole che lo usano, e si passa da un anno all'altro con le frecce. Decide che cosa si vede, i calcoli non cambiano.

- **Vai a**: con Ctrl+K, o dal menu, si cerca una pagina o una singola opzione scrivendo una parola. Trova anche i nomi che le schede avevano prima.

- **Lettura della tabella dei movimenti**: la moneta sta ora sotto la quantità, invece che accanto, e le due si distinguono meglio.

- **Carica un file, al posto di Carica CSV**: trascini i file nella finestra, anche di piattaforme diverse, e il programma riconosce da solo da dove arrivano. Prima di scrivere dice quanti movimenti sono nuovi, quanti hai già e quali righe non conosce.

- **Resoconto dell'importazione, rinnovato**: *Da fare* elenca quello che aspetta te, con il pulsante per farlo, e *Fatto dal programma* quello che ha deciso lui, da controllare. Mostra anche la quantità di ogni moneta prima e dopo. Le domande che comparivano alla chiusura sono ora righe di *Da fare*.

- **Exchange API, finestra rinnovata**: ogni exchange ha la sua scheda, con l'ultima lettura, che cosa non arriva da lì e la chiave, che ora si può cambiare senza toglierla. Il programma prova la chiave e avvisa se può anche comprare o prelevare.

- **Opzioni di calcolo, Rewards, Calcolo W/RW ed E-Money Token, pagine rinnovate**: ogni opzione dice che cosa succede nei due casi. Prima di scegliere si vede come cambierebbe la plusvalenza di ogni anno con i tuoi movimenti, e *Rimetti com'era* torna indietro. *Confronta i quattro modi* calcola i modi di chiudere un rigo del W/RW su un anno dei tuoi. Aggiungendo più E-Money Token insieme, quelli che ci sono già tengono la loro data.

- **Gruppi wallet, pagina rinnovata**: l'elenco è dei gruppi, con i righi che ognuno fa nel W/RW e chi paga il bollo. Per i wallet da classificare il programma propone un gruppo e dice perché. Prima di spostare un wallet si vede come cambierebbero righi, bollo e plusvalenze.

- **Periodi di detenzione, più semplici**: sono disegnati sugli anni. Con *Da un certo giorno è cambiato qualcosa* scegli che cosa è cambiato, e il programma divide il periodo da solo.

- **Prezzo di un movimento, finestra rinnovata**: i prezzi trovati partono dal più vicino, e nella stessa finestra puoi scriverne uno a mano, in euro o in dollari. Prima di confermare vedi che cosa cambia nella plusvalenza e se hai già presentato quell'anno.

- **Dettaglio di un movimento, rinnovato**: mostra come nasce la plusvalenza con i lotti usati, quanto ne avevi prima e dopo, da dove viene il movimento e gli altri della stessa operazione. *Precedente* e *Successivo* seguono l'elenco da cui sei partito.

- **Versioni precedenti di un movimento, rinnovate**: di ogni modifica fatta a mano vedi solo i campi cambiati, prima e dopo. *Rimetti com'era prima* riporta il prezzo, la quantità o le note a prima di una modifica. Ora lascia una versione anche *Modifica Note*.

- **Pagine Carta Crypto.com e Fiat Wallet Crypto.com, rinnovate**: il conto del periodo si legge come una somma, con il grafico del saldo e la giacenza media. *Carica un CSV* accetta più file insieme e avvisa se il file è quello sbagliato. Se il saldo va sotto zero la pagina dice da quando, e se nella carta manca una ricarica.

- **ISEE, giacenza iniziale della carta Crypto.com**: il saldo al 31/12 della carta comprende ora anche la giacenza iniziale scritta nella pagina *Carta Crypto.com*. Se non l'hai scritta non cambia niente. Se l'hai scritta, una DSU già segnata come presentata risulta con un valore diverso.

- **Pagina Tutte le carte, rinnovata**: un riquadro per ogni carta dice quanto hai speso nell'anno. Le spese si raggruppano per esercente, per categoria o per mese, un grafico confronta ogni mese con l'anno prima e gli abbonamenti si riconoscono da soli. C'è una pagina di manuale.

- **Scheda Pool di liquidità, rinnovata**: di ogni posizione si legge il conto come una somma e il confronto con le monete tenute ferme. *Da controllare* dice che cosa non torna e ha il pulsante per sistemarlo.

- **Pulizie, pagina rinnovata**: prima di eliminare i movimenti di un wallet o di un periodo vedi quanti spariscono, come cambia la plusvalenza di ogni anno e se hai già presentato quegli anni. Il programma può fare prima un backup, e se non riesce non elimina niente. *Da sistemare* raccoglie i bonus Binance doppi, le commissioni da collegare e i prezzi non trovati.

- **Backup e ripristino, pagina rinnovata**: di ogni backup vedi quanti movimenti sono cambiati da allora, e puoi aggiungere una nota. Prima di ripristinare c'è il confronto fra adesso e il backup, e dopo *Torna a com'era prima* rimette tutto.

- **Copie dei movimenti**: il programma ne teneva già da solo, ma non si vedevano. Ora si può tornare a una di quelle, per esempio a prima dell'ultimo Salva, oppure eliminarle.

- **Token scam, pagina rinnovata**: di ogni token segnato vedi il motivo. *Forse SCAM* elenca quelli non ancora segnati, e può controllarli con GoPlusLabs mandando solo l'indirizzo del token e la rete. Più token si eliminano insieme, vedendo prima che cosa cambia.

- **Fallimenti piattaforme, pagina rinnovata**: un riquadro per ogni piattaforma dice quanto credito resta e com'è andata. *Registra un rimborso* e *Nuova procedura* mostrano il risultato prima di scrivere, e i dati del piano si possono correggere anche dopo.

- **Normative, pagina rinnovata**: leggi, circolari e istruzioni si leggono nella pagina, con i passaggi trovati evidenziati. *Com'era e com'è* mostra che cosa è cambiato in un articolo, e *Copia citazione* copia l'atto con l'articolo o la pagina.

- **Reti e chiavi, al posto di ApiKey e Provider DeFi**: per ogni blockchain dei tuoi wallet si vede chi la legge e se la chiave funziona. Le chiavi si provano una per una o tutte insieme, e prima di aggiungerne o toglierne una vedi quali reti cambiano.

- **Esportazioni, al posto di Export**: per i file di Tatax scegli il wallet e gli anni, e prima di crearli vedi quante righe ci saranno e che cosa resta fuori. Nella stessa pagina ci sono le modifiche fatte a mano, da salvare in un file e rimettere dopo una reimportazione.

- **Aspetto e programma, al posto di Temi e Varie**: i temi si scelgono da un disegno e valgono dal prossimo avvio. Ci sono anche gli aggiornamenti, la verifica dei servizi e l'invio di una segnalazione. *Cancella movimenti da un elenco CSV* è ora in *Pulizie*.

- **Grandezza dei caratteri**: in *Aspetto e programma* si sceglie fra quattro misure.

- **Numeri scritti a mano**: il punto e la virgola che scrivi separano sempre i decimali. Un importo come `1.234` si può leggere in due modi, e il programma ora chiede se intendi 1,234 o 1234. Prima ogni finestra decideva da sola: per esempio nei versamenti F24 e nei riporti diventava 1234, nel prezzo di un movimento 1,23. Se hai scritto importi così, conviene ricontrollarli. Le quantità di cripto non fanno la domanda.

- **Profili, pagina rinnovata**: di ogni profilo vedi quanti movimenti ha, l'ultimo backup, lo spazio che occupa e i dati che mancano per il modello F24. Un profilo nuovo si crea da una finestra sola.

- **Donazioni, pagina rinnovata**: un riquadro per ogni modo, con il codice da inquadrare e il pulsante per copiare l'indirizzo.

**Correzione di bug**

Da controllare, se ti riguardano:

- **Quadro W/RW, metodo di calcolo che tornava al D**: chi usa il programma dalle prime versioni poteva ritrovare il metodo *D* a ogni avvio, anche dopo averne scelto un altro. La vecchia opzione si applica un'ultima volta, al primo avvio con questa versione, poi resta il metodo che scegli.

- **Calcolo W/RW, gruppi con il bollo pagato dall'intermediario**: l'opzione che mostra solo le giacenze di inizio e fine anno si riaccendeva a ogni avvio. Ora resta come la lasci. Se la tieni spenta, i valori di quei gruppi seguono il calcolo scelto.

- **Gruppi wallet, tasto destro sul bollo**: aprire il menu sulla casella del bollo cambiava anche il bollo del gruppo, quindi l'imposta nel W/RW, senza dirlo. Conviene controllare che le scelte dei tuoi gruppi siano quelle giuste.

- **Fallimenti piattaforme, credito scritto con il punto e la virgola**: con un credito scritto `33.058,85` la procedura nasceva senza credito e senza avviso. Ora si legge.

- **Prezzo in dollari con il segno sbagliato**: scegliendo il cambio del dollaro per un acquisto pagato in dollari, il movimento prendeva un valore negativo. Ora è sempre positivo.

- **CoinTracking e Tatax, nome del wallet**: importando i movimenti di una blockchain l'indirizzo scritto non si usava, e due wallet sulla stessa rete finivano insieme. Ora il wallet ha il nome che scegli. Se ricarichi un file già importato con il nome di prima la finestra avvisa, perché gli stessi movimenti entrerebbero una seconda volta.

- **Esportazione per Tatax interrotta**: con una vecchia *Rettifica di Giacenza* in archivio l'esportazione si fermava senza dirlo, e i file restavano vuoti o a metà. Se hai usato uno di quei file, conviene rifarlo.

Opzioni e calcoli:

- **Calcolo W/RW, scelta sui trasferimenti fra wallet**: dopo un riavvio la pagina, e le opzioni scritte nei PDF, potevano mostrare una scelta diversa dalla tua. I calcoli usavano quella giusta, quindi i valori non cambiano.

- **Rewards, anno del cashback come euro**: a ogni avvio la pagina tornava al 2010, e l'anno sbagliato finiva nelle opzioni dei PDF. I calcoli usavano l'anno giusto.

- **Opzioni di calcolo, testi**: due spiegazioni erano tagliate, e quella dei prezzi condivisi di giacenzecrypto.it diceva che l'opzione è attiva di default mentre è spenta.

- **Gruppi wallet, nome di un exchange**: se avevi rinominato il gruppo di un exchange conosciuto, un aggiornamento dei dati del programma gli rimetteva il nome originale. Ora resta il tuo.

- **Periodi di detenzione eliminati**: quelli proposti dal programma tornavano al primo aggiornamento dei dati. Ora restano eliminati, e si rimettono con un pulsante.

Movimenti, pool e carte:

- **Prezzo scritto a mano in dollari**: il campo continuava a dire «in Euro». Ora dice la valuta scelta.

- **Modifica dal dettaglio, movimento sbagliato**: se dal dettaglio di un movimento ne aprivi un altro e lo chiudevi, *Modifica* e *Versioni precedenti* lavoravano sul secondo. Ora ogni finestra lavora sul suo.

- **Nome di un token con del codice dentro**: aprendo il dettaglio il programma poteva collegarsi all'indirizzo scritto nel nome del token. Ora il nome si mostra e basta.

- **Versioni precedenti dopo un'unione**: si vedeva solo il primo dei movimenti uniti, e i campi segnati come cambiati erano sbagliati.

- **Pool di liquidità, movimento senza prezzo**: contava zero, e la posizione sembrava in guadagno di tutto il suo valore. Ora il risultato è *n.d.* finché il prezzo non c'è.

- **Pool di liquidità, confronto con il tenere**: non toglieva i costi di rete, e sbagliava se il token della pool era entrato o uscito senza le monete. Le plusvalenze non cambiano.

- **Tutte le carte, spesa senza prezzo**: contava zero nei totali senza dirlo. Ora c'è scritto quante spese sono fuori dai totali.

- **Tutte le carte, avviso sulle ricariche**: segnalava come mancanti anche le ricariche di prima dell'inizio del file del Fiat Wallet. Ora dice solo quelle dei giorni che il file comprende.

- **Tutte le carte, esercenti di MiniPay**: quando un movimento della blockchain copriva più pagamenti l'esercente non si vedeva. Ora si vede il primo.

- **Carta e Fiat Wallet Crypto.com, giacenza iniziale**: il campo non accettava la virgola. Inoltre, caricando un file più vecchio, l'importo tornava a zero senza dirlo: ora la pagina avvisa.

- **Carta e Fiat Wallet Crypto.com, ripristino di un backup**: le righe di prima restavano insieme a quelle del backup fino al riavvio. Ora si vedono solo quelle ripristinate.

- **Carta e Fiat Wallet Crypto.com, giacenza media sul valore più alto del giorno**: la domenica in cui finisce l'ora legale non si contava, e la media risultava più bassa. W/RW e ISEE non cambiano.

Backup e pulizie:

- **Ripristino di un backup senza la copia di com'era**: se il backup automatico di prima non riusciva, il ripristino andava avanti lo stesso. Ora si ferma, e non cambia niente.

- **Ripristino di un backup riuscito a metà**: se una parte dei dati non si poteva rimettere, il programma diceva che era andato tutto bene. Ora dice quale.

- **Backup con modifiche non salvate**: al ripristino il programma diceva che i calcoli non coincidevano. Ora la finestra propone di salvare prima, e altrimenti resta scritto quante modifiche mancano. L'avviso c'è anche in *Segna come presentata*, che crea un backup.

- **Modifiche perse con un ripristino**: le modifiche non salvate restavano fra le *Versioni precedenti* dei movimenti. Ora no.

- **Ripristino di un backup di una versione vecchia**: i movimenti non passavano dalle sistemazioni che si fanno a ogni aggiornamento. Ora sì.

- **Backup rovinato**: si scopriva solo al ripristino. Ora lo dice la pagina.

- **Copie dei movimenti dopo un aggiornamento**: nella prima sessione dopo un aggiornamento ogni *Annulla* ne faceva un'altra. Ora se ne fa una sola.

- **Pulizia di carta e Fiat Wallet Crypto.com**: se il file non si poteva scrivere il programma diceva lo stesso *eliminati correttamente*. Ora lo dice, e il file resta com'era.

- **Pulizie con una data vuota**: i pulsanti non facevano niente. Ora una data vuota vuol dire nessun limite da quella parte.

Token scam, fallimenti e normative:

- **Token scam che non si vedevano**: alcuni token segnati, per esempio quelli di un exchange, non comparivano nella pagina. Ora ci sono tutti.

- **Token scam, NFT**: di una collezione si vedeva e si eliminava un pezzo solo. Ora la collezione è una riga sola con tutti i suoi pezzi.

- **Token scam, scambi pagati davvero**: eliminando i movimenti di un token comprato, la moneta spesa tornava nella giacenza senza dirlo. Ora lo scambio resta fuori finché non lo scegli.

- **Token scam, nome dato a mano**: segnando un token e togliendo poi il segno si perdeva il nome che gli avevi dato. Ora resta.

- **Fallimenti piattaforme, Elimina e poi Annulla**: i movimenti tornavano ma i dati della procedura no. Ora tornano insieme.

- **Normative, ricerca che non trovava**: accenti, apostrofi e parole divise a fine riga nascondevano molti documenti. Ora non contano.

- **Normative, documenti nascosti dal filtro per data**: il filtro toglieva senza dirlo i file senza una data. Ora ogni atto ha la sua data o il suo anno.

- **Normative, aggiornamento riuscito a metà**: ora il programma dice quanti documenti mancano, e lo scarico si può fermare e riprendere.

- **Normative, estratti delle leggi**: si aprivano come testo grezzo. Ora si aprono come una pagina.

Chiavi, esportazioni e resto:

- **Exchange API, prova della chiave**: per OKX il programma diceva che la chiave era valida senza averla provata, e per Binance che non lo era quando mancava la rete. Ora la prova con tutti e tre gli exchange, e se non ci riesce lo dice.

- **Chiave aggiunta ma non usata**: dopo aver aggiunto una chiave, *Salva* nella scheda dei provider fissava i servizi di prima. Ora il servizio cambia da solo, salvo dove l'hai scelto tu.

- **Chiave Blockscout non usata**: chi aveva scelto Blockscout prima di aggiungere la chiave restava sull'indirizzo pubblico, più lento.

- **Rettifica della moneta di rete con la chiave Blockscout**: il saldo di Optimism, Gnosis, Ink e Robinhood non si leggeva, e il programma non lo diceva. Ora si legge, e se un saldo non arriva il messaggio finale lo dice.

- **Etherscan su HyperEVM**: la scelta si perdeva senza dirlo. Ora resta, per chi ha un piano che la copre.

- **Chiave che non si poteva salvare**: spostando una chiave da un campo a quello accanto il pulsante *Salva* restava spento, e senza connessione nessuna chiave si salvava.

- **Esportazione per Tatax, token SCAM**: alcuni token segnati come SCAM entravano nei file. Ora restano fuori, insieme ai loro prelievi e ai contratti derivati.

- **Esportazione per Tatax, file sostituito**: un file con lo stesso nome si sostituiva senza chiedere, e un nome scritto con `.csv` diventava `.csv.csv`.

- **Profili, dati persi per un errore**: con un campo sbagliato la finestra si chiudeva e quello che avevi scritto andava perso. Ora l'errore si legge mentre scrivi.

- **Dashboard aperta a metà**: all'avvio poteva aprirsi già scorsa, con il titolo e i pulsanti in alto nascosti. Ora parte dall'inizio.

- **Data futura in Giacenze a data**: con un periodo che finiva nel futuro la pagina accettava una data dopo oggi senza avvisare. Ora avvisa sempre e torna alla data di oggi.

## Versione 1.0.67.02

*Pubblicata il 25 dicembre 2026*

Questa versione rinnova altre otto schede con lo stesso schema: in alto i riquadri, a sinistra l'elenco e a destra quello che hai selezionato, con i pulsanti che servono in quel momento. Il calcolo delle plusvalenze e dei quadri non cambia. È una versione di prova: conviene fare un backup prima di usarla. Anche i derivati restano in versione di prova e possono cambiare, pure nei valori calcolati.

**Nuove implementazioni**

- **Scheda Transazioni Crypto, rinnovata**: in alto un riquadro per ogni tipo di movimento, che con un clic filtra la tabella. Il movimento selezionato ha una scheda che dice come nasce la sua plusvalenza, da dove arriva e quali altri movimenti fanno parte della stessa operazione. La scheda si può mettere a destra o in basso, ridimensionare o nascondere, e il programma ricorda la scelta. La colonna *Da sistemare* dice che cosa manca a un movimento. Restano le colonne da scegliere, i filtri dalle intestazioni e il menu del tasto destro.

- **Lettura della tabella dei movimenti**: i movimenti più recenti sono in cima, i numeri sono in formato italiano, la quantità ha accanto la sua moneta e i wallet sulla blockchain hanno il nome del gruppo e la rete. I filtri attivi stanno sopra la tabella, ognuno con la sua croce, e i totali sotto. Alcune colonne hanno un titolo più breve, per esempio *Derivati* al posto di *PnL Derivati in Euro*. Chi aveva scelto le sue colonne le ritrova.

- **Che cosa c'è da salvare**: l'avviso delle modifiche non salvate dice quanti movimenti sono nuovi, modificati o eliminati, e *Mostrali* li fa vedere da soli, per esempio dopo un'importazione.

- **Scheda Giustificativi acquisti, rinnovata**: ogni anno ha un riquadro con la somma versata e quanti acquisti restano da giustificare. Gli estratti già archiviati che comprendono quei giorni compaiono a destra e si collegano con un clic. Un acquisto con la data fuori dal periodo del documento ora conta fra quelli da giustificare anche nei totali.

- **Copertura per rapporto dei giustificativi**: non è più una finestra a parte ma la vista *Conti ed estratti* della stessa scheda, con l'anno disegnato mese per mese e i periodi che mancano.

- **Scheda Archivio dichiarazioni, rinnovata**: ogni anno dice se è presentato, in preparazione o solo in bozza. Sotto l'elenco ci sono i valori della dichiarazione scelta, e ogni file ha il suo pulsante per aprirlo. Selezionandone due dello stesso quadro si vede subito che cosa cambia.

- **«Presentata» al posto di «Definitiva»**: la dichiarazione che hai presentato si chiama nello stesso modo in tutto il programma. Nell'archivio il segno si mette e si toglie solo con il pulsante. Le dichiarazioni già segnate restano segnate.

- **Scheda ISEE, rinnovata**: ogni rapporto dice se è a posto, da completare o incompleto, e a destra si legge che cosa manca, con il pulsante per sistemarlo. Il prezzo al 31/12 di una moneta che non ce l'ha si scrive da lì. Un wallet in autocustodia non risulta più con dei dati mancanti. *Prepara il prospetto* crea insieme il PDF e l'Excel.

- **Scheda Verifica saldi negativi, rinnovata**: l'elenco dice quanto manca, quanto vale circa e da quando. A destra si legge che cosa è successo, con un piccolo grafico del saldo. Gli arrotondamenti e i token SCAM sono nascosti e si vedono con un pulsante. C'è una pagina di manuale.

- **Correggi la giacenza**: è il nuovo nome del pulsante *Sistema Qta Residua* in *Giacenze a data* e in *Verifica Saldi Negativi*. La funzione è la stessa.

- **Scheda Situazione import crypto, rinnovata**: per ogni anno dice quali exchange e wallet hanno movimenti anche dopo e quali si fermano, da quando e con quali monete ancora dentro. Un clic su un mese apre i suoi movimenti, e un pulsante apre la finestra giusta per aggiornare quel wallet. C'è una pagina di manuale.

- **Data dell'ultimo scarico**: il programma ricorda quando uno scarico da API o dalla blockchain è arrivato in fondo, anche se non ha trovato movimenti nuovi. Vale per gli scarichi fatti da questa versione in poi.

- **Scheda Gestione documentale, rinnovata**: i documenti sono divisi per tipo, hanno un nome leggibile e il loro contenuto si legge senza aprire il file. A destra c'è scritto a che cosa serve il documento e che cosa succede eliminandolo. Il pulsante in *Opzioni – Export* porta a questa scheda. C'è una pagina di manuale.

- **Movimenti senza documento**: un riquadro della *Gestione Documentale* mostra, per ogni exchange e wallet, quanti movimenti importati non hanno il file di origine e di che periodo sono.

- **Scheda Prestiti, rinnovata**: di ogni prestito si legge la storia, con quanto restava aperto dopo ogni restituzione. Di ogni restituzione si vedono fianco a fianco il conto del corrispettivo e i lotti scaricati dal LiFo. La scheda mostra anche il collaterale bloccato e, per una chiusura che non trova il suo prestito, che cosa manca e il pulsante per correggerla.

- **Scambi delle pool interne, finestra dedicata**: gli scambi che il programma ricava dalle pool, come il Liquid Swap di Binance, hanno una riga ciascuno, con le monete, il valore, l'effetto sul calcolo e come nascono. Se ne possono registrare anche solo alcuni. *Lasciali così* si chiama ora *Non registrare*.

**Correzione di bug**

- **La dichiarazione si prepara dalla nuova scheda Le mie dichiarazioni**: nella versione di prova precedente, su una finestra stretta, i pulsanti di un passo andavano a capo e la seconda riga non si vedeva.

- **Quietanza di un versamento F24 eliminata**: eliminando la quietanza il programma non avvisava, e il versamento poteva poi aprire al suo posto il documento importato subito dopo. Ora la conferma lo dice e il versamento non cita più nessun documento. Per una quietanza eliminata in passato, controlla che *Quietanza* apra il file giusto.

- **Maschera del movimento, data nel tema Scuro**: il campo della data restava bianco in mezzo agli altri campi scuri. Ora ha i colori del tema.

- **Archivio dichiarazioni, eliminazione**: se una dichiarazione non si può eliminare, per esempio perché un suo file è aperto in un altro programma, ora il programma lo dice.

- **Scambi delle pool interne, spiegazione del costo**: i testi dicevano che il costo di carico passa sempre alla moneta ricevuta, mentre vale solo per gli scambi non rilevanti. I calcoli erano già giusti, cambia la spiegazione.

- **Classificazione, descrizione dello scambio differito**: per un deposito la finestra mostrava la spiegazione del prelievo, con le due parti invertite. Ora ogni verso ha la sua.

- **Messaggi lunghi su uno schermo basso**: una finestra di messaggio con molto testo poteva avere i pulsanti fuori dallo schermo. Ora si accorcia la parte che scorre.

## Versione 1.0.67.01

*Pubblicata il 24 dicembre 2026*

Questa versione cambia il modo di preparare le dichiarazioni: si parte dalla nuova scheda *Le mie dichiarazioni*, che accompagna anno per anno fino al modello F24. Ci sono anche i riporti delle minusvalenze, le schede dei calcoli rifatte e le date in formato italiano in tutto il programma. È una versione di prova: conviene fare un backup prima di usarla. Anche i derivati restano in versione di prova e possono cambiare, pure nei valori calcolati.

**Nuove implementazioni**

- **La dichiarazione si prepara dalla nuova scheda Le mie dichiarazioni**: è la prima scheda di *Dichiarazioni* e ha una sezione per ogni anno, con cinque passi: modello, quadri, dati da completare, documenti e presentazione. *Prepara la dichiarazione* calcola insieme il T/RT e il W/RW, elenca gli errori con il pulsante per correggerli e chiede solo i dati che il programma non può sapere. Le risposte date si riaprono con *Modifica le risposte*.

- **I PDF seguono le risposte fino alla presentazione**: finché non la segni come presentata, di una dichiarazione ce n'è una sola per anno e i suoi PDF si riscrivono da soli quando cambi una risposta. *Segna come presentata* crea un backup e blocca i PDF. Le dichiarazioni archiviate con le versioni precedenti restano come sono.

- **Le due schede dei calcoli solo per i numeri e gli errori**: i pulsanti *Stampa Report PDF* e *Crea Excel con i Dettagli* non ci sono più, e al loro posto c'è *Vai alla dichiarazione*. I PDF e gli Excel di un anno si preparano dal 1° gennaio dell'anno dopo.

- **Schede Plusvalenze (T/RT) e Valori e bollo (W/RW), rinnovate**: sono le schede che si chiamavano *RT & Analisi P&L* e *RW/W*. Si sceglie un anno e un token, o un rigo, e a destra compare il dettaglio. Un errore dice che effetto ha sui numeri e ha il pulsante per correggerlo, e *Solo da sistemare* nasconde il resto. I calcoli non cambiano.

- **Versamenti con il modello F24**: la nuova scheda *Versamenti* mostra per ogni anno il saldo dell'imposta sostitutiva, il saldo e gli acconti del bollo, le scadenze, quanto è già versato e quanto resta. *Prepara l'F24* crea il PDF sul modulo ufficiale, con la maggiorazione dello 0,40% o con la sanzione e gli interessi del ravvedimento se il termine è passato.

- **Riporti delle minusvalenze**: la nuova scheda *Riporti* tiene le perdite dei quattro anni precedenti in due gruppi che non si compensano, le cripto dal 2023 e i redditi finanziari. Propone quanto usare in ogni anno e fino al 2025 calcola i righi del quadro RT fino all'imposta da versare. È un registro informativo e non cambia nessun valore dei quadri.

- **Imposta sostitutiva sui redditi finanziari (derivati), con il modello F24**: per il 2024 e il 2025 la scheda *Riporti* calcola i righi RT52, RT71-RT74, RT15 e il credito di RT111, e porta l'importo nella scheda *Versamenti* con il codice tributo 1100. Non conta RT5, RT14 né la rideterminazione del valore.

- **Eccedenze del bollo e dell'imposta sostitutiva**: le colonne 2 e 3 di RW8 e l'eccedenza di RT45 si scrivono ed entrano nel conto. Il programma propone gli importi dall'anno prima e chiede la parte chiesta a rimborso, che non può sapere.

- **Righi compilati con le risposte nei PDF dei quadri, e quadro RX**: i PDF dei quadri RT, RW, T e W stampano anche i righi dei riporti, dei crediti e del saldo, quando il programma ha tutti i dati. Una pagina in più porta i righi del quadro RX. Una nota dice quali righi sono stampati e perché gli altri no.

- **Dichiarazioni complete o segnate come incomplete**: se manca un dato che serve ai righi, o ci sono movimenti con errori, i PDF hanno la scritta rossa *INCOMPLETA* con l'elenco di quello che manca. Quando completi i dati la scritta sparisce da sola.

- **Riepilogo per la compilazione**: un PDF per anno con tutti i righi che il programma conosce, quadri e modello F24, che dice per ognuno se è calcolato, se vale zero o se manca un dato. C'è una versione per il modello Redditi Persone fisiche e una per il 730.

- **Soglia dei 2.000 euro nel PDF del quadro RT 2023 e 2024**: il PDF stampa il risultato delle cripto solo per la parte oltre i 2.000 euro, come la Circolare 30/E, e lascia vuoti i righi di un anno sotto soglia. Una nota in coda lo spiega. I totali archiviati non cambiano.

- **Quadro T/RT dal 2026**: dal 2026 il quadro ha due sezioni, una al 33% e una al 26%, e il programma ha i moduli fino al 2025. Ad anno finito il rigo del 2026 non si può stampare né archiviare, così i valori non finiscono sul modulo sbagliato. Il calcolo nella tabella resta disponibile.

- **PDF dei quadri T e RT con la stessa veste dei quadri W e RW**: hanno ora la copertina, l'intestazione e il piede su ogni pagina, il modulo compilato e poi le note, nello stesso ordine degli altri quadri.

- **Note di compilazione dei quadri aggiornate**: le note stampate nei PDF spiegano come leggere una casella compilata e una vuota, al posto di dire di inserire a mano righi che ora il programma compila. Corrette anche due note del modello 730.

- **Report in HTML per ogni dichiarazione**: insieme ai PDF e all'Excel, ogni dichiarazione ha un file HTML che si apre con qualsiasi browser, senza internet, con ricerca, filtri e somme. Non contiene nome, codice fiscale o dati anagrafici. Per le dichiarazioni già archiviate lo crea il pulsante *Apri report* dell'archivio.

- **Lotti per cessione nell'Excel del quadro RT**: un nuovo foglio mette accanto a ogni vendita i lotti tolti dalla pila LIFO, con tre controlli e un esito. È un riscontro informativo e non cambia nessun valore.

- **Spiegazione dei righi e dei codici tributo**: accanto agli importi un'icona *Info* spiega che cosa contiene il rigo, da dove viene e dove va, con i nomi del modulo di quell'anno.

- **Guida ai righi, ai crediti e al modello F24**: un nuovo manuale spiega prima i concetti (debito, credito, compensazione, saldo e acconti) e poi come gestirli nel programma, con nove casi a numeri inventati e le differenze per chi presenta il 730.

- **Copertura per rapporto dei giustificativi**: nella scheda *Giustificativi acquisti* un pulsante mostra, per ogni conto, quali giorni dell'anno hanno un estratto e quali no.

- **Raccordo di un estratto ai movimenti già importati**: in *Gestione Documentale* il pulsante *Raccorda un estratto* collega un file CSV ai movimenti che l'archivio ha già, senza reimportare niente e senza cambiare nessun calcolo.

- **Estratto conto della carta OKX**: la nuova voce della finestra *Importazioni* legge l'estratto mensile in PDF della carta OKX e corregge le spese già scaricate dal wallet su X Layer con l'importo in euro addebitato, scrivendo esercente e spread nelle note. Niente si scrive prima della conferma nell'anteprima.

- **Classificazione depositi e prelievi, scheda rinnovata**: a sinistra c'è l'elenco, a destra il movimento selezionato con le azioni. L'elenco segnala una *Controparte probabile* quando nell'archivio c'è un movimento opposto simile entro 24 ore: è solo un'indicazione e non classifica niente.

- **Plusvalenze per aliquota, dialogo rinnovato**: quattro schede con i totali, guadagni e perdite separati, ricerca, filtri e somme nella tabella dei movimenti.

- **Date in formato italiano nelle tabelle**: le date si leggono come 23/12/2026. La ricerca le trova scritte in tutte e due le forme, l'ordine delle righe e i dati salvati non cambiano.

- **Date in formato italiano nei campi**: lo stesso vale per i selettori di data e i campi scritti a mano, dove si può usare anche l'anno di due cifre.

- **Date in formato italiano nei testi**: messaggi, avvisi, finestre di dettaglio, resoconti e testi dei PDF scrivono le date allo stesso modo.

- **Date vere negli Excel**: negli Excel le date sono celle data e non più testo, quindi si ordinano e si filtrano per anno o per mese. Chi rielabora questi file con un altro programma trova un tipo di cella diverso da prima.

**Correzione di bug**

- **Maschera del movimento, barra di scorrimento orizzontale**: aprendo un movimento in modifica poteva comparire una barra di scorrimento verso destra. Ora la finestra si apre un po' più larga, cresce se il wallet o il token hanno un nome lungo e non supera mai lo schermo.

- **Finestra dei prezzi, attesa che restava aperta**: la finestrella «Attendi scaricamento dei prezzi» restava aperta finché non si chiudeva quella dei prezzi. Ora si chiude appena i prezzi sono pronti.

- **Anno scritto con due cifre**: scrivendo 01/02/25 nella data di un movimento il programma leggeva l'anno 25 invece del 2025.

- **Dichiarazioni e prezzi dalle pool DEX, avviso falso**: con i prezzi dalle pool DEX attivi, l'avviso *Valori diversi dalla dichiarazione definitiva* poteva comparire anche a numeri identici.

- **Archivio dichiarazioni, pulsante Continuità**: il confronto fra due anni si fermava dicendo che le opzioni erano diverse anche quando non ne avevi cambiata nessuna. Ora il confronto si fa, e se i valori non coincidono la finestra indica i possibili motivi.

- **Quadro W/RW, correzione delle righe senza prezzo**: *Correggi Errore* su una riga senza valore iniziale o finale non faceva niente. Ora apre la scelta del prezzo che manca.

- **Quadro W/RW, anno di partenza**: la scheda si apriva sul 2017. Ora parte dall'ultimo anno chiuso.

- **Lotti LIFO delle rimanenze, somme sbagliate**: sotto i titoli delle colonne potevano restare le somme del token guardato prima.

- **Dettaglio del quadro W/RW, avvisi dei token SCAM**: l'avviso mostrava anche i codici di formattazione del testo.

- **Dettaglio del quadro W/RW, pulsante per i token SCAM**: *Rimuovi da SCAM* restava spento. Ora si accende e porta in *Giacenze a Data* sul token e sul gruppo wallet della riga.

- **OKX, premi accreditati sul conto Funding**: i movimenti *Rewards* scaricati dall'API finivano fra gli sconosciuti. Ora entrano come ricompense. La correzione arriva con la configurazione di importazione, quindi anche alle versioni già installate.

## Versione 1.0.66.16

*Pubblicata il 16 dicembre 2026*

Questa versione aggiunge la scheda per collegare ai depositi e agli acquisti i documenti che ne provano la spesa. Per i derivati vale ancora quanto detto nella 1.0.66.07: sono in versione di prova e possono cambiare, anche nei valori calcolati.

**Nuove implementazioni**

- **Giustificativi di spesa degli acquisti**: la nuova scheda *Giustificativi acquisti* in *Dichiarazioni* elenca i depositi FIAT e gli acquisti diretti con carta o contanti, gli stessi del *Capitale investito* della Dashboard, e permette di collegare a ciascuno il documento che lo dimostra. Un documento si collega a più acquisti insieme, per esempio un estratto conto annuale per tutti i bonifici dell'anno. Per un deposito che non viene da una banca si scrive una nota *Non richiede giustificativo*. Ogni documento può avere una descrizione e il periodo che copre, e una riga con la data fuori dal periodo è segnalata. *Fascicolo dell'anno* scrive in una cartella l'elenco degli acquisti in Excel e i documenti collegati. Nell'archivio delle dichiarazioni i giustificativi hanno una casella a parte, spenta di default.

## Versione 1.0.66.15

*Pubblicata il 16 dicembre 2026*

Questa versione rifà la finestra di classificazione dei movimenti e la scheda *Giacenze a data*, classifica da sola i trasferimenti fra i tuoi wallet quando ne ha la prova, completa la scheda *Carte* e aggiunge i dati degli operatori al prospetto DSU. Per i derivati vale ancora quanto detto nella 1.0.66.07: sono in versione di prova e possono cambiare, anche nei valori calcolati.

**Nuove implementazioni**

- **Finestra di classificazione dei movimenti ridisegnata**: la lista dei tipi diventa una fila di tessere con icona, e sotto una scheda spiega cosa fa la scelta, che effetto ha sul calcolo e cosa serve per confermare. La tabella dei movimenti da abbinare compare solo per le tessere che collegano un altro movimento. Il filtro in percentuale si chiama ora *Differenza massima di quantità (%)*. Su uno schermo piccolo la finestra scorre e OK e Annulla restano sempre in vista.

- **Date del periodo che si adeguano da sole**: se scegli una data iniziale dopo la finale, o una finale prima dell'iniziale, l'altra data si sposta sullo stesso giorno, senza la finestra di errore. Il resoconto dell'importazione mostra ora le note dall'inizio.

- **Trasferimenti fra i tuoi wallet classificati da soli**: alla fine di ogni importazione il programma classifica come trasferimento fra wallet di proprietà le coppie prelievo e deposito di cui ha la prova, cioè lo stesso hash di transazione su entrambi i lati con gli indirizzi che coincidono, l'hash della blockchain scritto nel file dell'exchange, oppure l'indirizzo del tuo wallet indicato nel file di Binance. Le coppie solo somiglianti restano da classificare, come i passaggi fra reti diverse e gli anni con una dichiarazione definitiva. Il resoconto elenca le coppie classificate.

- **Carte**: *Da classificare* permette ora di creare una categoria nuova con *Nuova categoria*. Scegliendo una riga della tabella in alto (un anno, un mese o una categoria) i movimenti sotto si limitano a quelli, e *Azzera filtri* toglie tutto in una volta. Con il doppio clic su una spesa si apre il suo dettaglio, con il pulsante *Apri il movimento* per le carte che spendono cripto.

- **Prospetto DSU, dati dell'operatore**: nel dettaglio dei rapporti del PDF compaiono lo Stato estero, i dati societari (ragione sociale, registro, partita IVA, licenza) e la fonte da cui sono stati ricavati, per gli exchange noti e per quelli che hai compilato tu. Gli stessi dati sono in due colonne nuove dell'Excel.

- **Tab ISEE, finestra dei dati del rapporto**: rifatta con un riquadro per l'identificazione, uno per il periodo e, per una carta, uno per il saldo dell'anno. Mostra come l'identificativo e il codice operatore compariranno nel prospetto, avvisa se hanno una forma non ammessa e ha il nuovo pulsante *Torna ai valori calcolati*. Valori troppo lunghi, che prima facevano fallire il salvataggio, ora sono rifiutati con un messaggio.

- **Giacenze a data, scheda rifatta**: titolo con gli strumenti in alto a destra, barra dei selettori con *Azzera filtri* e *Calcola*, cinque riquadri di riepilogo (totale in euro con sotto i valori *Cripto* e *FIAT*, costo di carico, plus/minus latente, totale derivati e token da controllare), elenco dei token e dettaglio dei movimenti sotto, con un divisore da trascinare. Le tabelle e i pulsanti sono gli stessi di prima, le caselle diventano interruttori a pillola e i numeri sono in formato italiano. I riquadri non seguono i filtri per colonna.

**Correzione di bug**

- **Maschera del movimento, sempre intera e con la misura ricordata**: la finestra per inserire o modificare un movimento si apriva più bassa del suo contenuto su alcuni schermi. Ora usa tutta l'altezza disponibile, ricorda la misura se la cambi a mano e su uno schermo troppo basso tiene i pulsanti sempre raggiungibili.

- **Importazione da Coinbase, interessi ALGO e miglioramenti di prezzo**: le righe "Inflation Reward" e "Retail Simple Price Improvement" venivano scartate come causali sconosciute. Ora sono ricompense di staking e ricompense, con il valore in euro del file. Reimportando il file entrano solo le righe mancanti.

- **Binance, commissione di chiusura del servizio UE dal file delle transazioni**: la riga *MiCA Winddown Fee Debit* non è più scartata come causale sconosciuta ed entra come commissione. La correzione arriva con la configurazione di importazione, quindi anche alle versioni già installate.

## Versione 1.0.66.14

*Pubblicata il 14 dicembre 2026*

Questa versione porta Solana molto più vicina alla blockchain (staking nativo, affitto dei conti e delle posizioni, confronto dei saldi), le commissioni delle posizioni di Orca, i token a saldo variabile come stETH, i prezzi di adesso per i valori informativi dell'anno in corso e il grafico a torta dei possedimenti nella Dashboard. Per i derivati vale ancora quanto detto nella 1.0.66.07: sono in versione di prova e possono cambiare, anche nei valori calcolati.

**Nuove implementazioni**

- **Dashboard, grafico a torta dei possedimenti**: nuovo grafico in fondo alla *Dashboard* con ciò che possiedi alla fine del periodo scelto, moneta per moneta e con tutti i wallet insieme. Le monete più grandi hanno una fetta ciascuna, le altre stanno insieme in *Altri*, e con un clic si apre l'elenco completo con quantità, valore e quota. Il totale è quello del riquadro *Valore a fine anno*. Si mostra, si nasconde e si sposta da *Personalizza*.

- **Prezzi di adesso per l'anno in corso**: dove i prezzi servono solo a far vedere un valore e non a dichiarare qualcosa, il programma usa il prezzo del momento (Binance e DefiLlama) invece di quello di stamattina. Vale per la *Dashboard*, per le posizioni aperte della sezione *Pool di liquidità* e per il quadro *RT* dell'anno in corso. I prezzi restano in memoria per dieci minuti e non vengono mai salvati. In *Giacenze a data* ora si può scegliere la data di oggi, e con quella la tabella e i *Costi netti* usano i prezzi di adesso.

- **Quadro RT, anno in corso**: il rigo dell'anno in corso non si può più stampare né archiviare, perché i suoi valori seguono i prezzi di adesso e cambiano a ogni calcolo.

- **Pool di liquidità, ricerca e filtri**: la tabella delle posizioni ha ora 9 colonne invece di 19 (il resto è nel dettaglio), il campo *Cerca*, il filtro per colonna col tasto destro sull'intestazione e un pulsante *Info* per mostrare o nascondere la spiegazione. Il confronto col tenere fermi si chiama *Pool contro tenere fermi*: non è la perdita impermanente, perché comprende i rendimenti dei vault e le commissioni già nel token LP.

- **Pool di liquidità, commissioni di Orca**: su Solana la chiusura di una posizione di Orca restituisce capitale e commissioni insieme. Nelle importazioni da adesso in poi le commissioni diventano movimenti a parte (*REWARD POOL DI LIQUIDITA'*, come per Uniswap versione 3) e il capitale resta sullo scambio dell'NFT. I movimenti già in archivio non cambiano, la sezione *Pool di liquidità* le separa solo a video. Serve la chiave Helius.

- **Pool di liquidità, il SOL dell'affitto delle posizioni Orca**: l'affitto dei conti di una posizione non finisce più dentro lo scambio contro l'NFT. Nelle transazioni importate da adesso due giroconti lo portano nel sottowallet *Deposito cauzionale* e lo riportano indietro alla chiusura, senza effetti fiscali.

- **Pool di liquidità, l'affitto delle posizioni di Raydium e Meteora**: lo stesso vale per Raydium CLMM e Meteora DLMM. Il *Deposito cauzionale* è uno solo per tutti i protocolli e si tiene per conto della posizione. Sono riconosciute solo le forme verificate su transazioni vere.

- **Staking nativo di Solana**: nelle transazioni importate da adesso la delega porta il SOL nel sottowallet *Staking SOL* e il prelievo lo riporta nel wallet, con due giroconti senza effetti fiscali. Quello che torna in più del capitale è una ricompensa *STAKING REWARD*, valutata al prezzo del momento del prelievo. Lo staking liquido (Jito, Marinade e simili) resta come prima.

- **Token a saldo variabile (stETH, AMPL)**: nelle transazioni importate da adesso l'interesse di questi token si registra al primo movimento successivo, come *STAKING REWARD*, leggendo sulla blockchain il saldo a fine del blocco prima. Se il saldo è più basso si scrive un prelievo da classificare con una nota. Una differenza che non può essere un interesse non si scrive.

- **Giacenze a data, confronto con la blockchain anche per Solana**: scegliendo un singolo wallet Solana la tabella mostra la colonna *Qta Blockchain* con il saldo di oggi di SOL e dei token letto da Helius con la tua ApiKey. Vale solo per la data di oggi. Se la differenza si spiega con l'affitto dei conti token, la cella lo dice e non si colora.

- **Binance, avviso sui file Auto-Invest**: prima di scegliere i file di dettaglio Auto-Invest il programma spiega cosa scrive da solo e cosa ricostruisce.

- **Scambi differiti abbinati all'importazione, elencati nel resoconto**: il resoconto dell'importazione elenca gli scambi che il programma ha formato da solo unendo un prelievo e un deposito vicini nel tempo e nel valore.

- **Le risposte ai messaggi nel log**: ogni risposta data a un messaggio del programma finisce nel file di log, così con *Invia log* si ricostruisce la storia delle scelte. Tutti i messaggi hanno la stessa veste, con le icone e il tema del programma. Il testo scritto nei campi non viene mai registrato.

**Correzione di bug**

- **Binance, lo scambio fatto dalle pool del Liquid Swap**: alla fine dell'importazione il programma ricava lo scambio fatto dalla pool, uno per ogni ritiro, e chiede se registrarlo: nessuno scambio si scrive senza conferma. Da *Verifica Saldi Negativi* il pulsante *Scambi delle pool* ripropone quelli che mancano ed elenca i ritiri che il programma non sa ricostruire.

- **Solana, transazioni con la sola commissione**: una transazione che apre un conto token o una delega di staking, senza altre gambe, non è più segnalata come «Transazione non contemplata» e scrive la riga della commissione. Il SOL del programma torna così con quello della blockchain.

- **Solana, SOL dei conti token che rendono lamport in eccesso**: nelle transazioni importate da adesso il programma tiene conto, per ogni conto token, di quanto affitto ha lasciato fuori, e dal deposito toglie al massimo quello. Il SOL non viene più contato due volte.

- **Giacenze a data, conti ether.fi Cash**: la colonna *Qta Blockchain* non confronta più i conti ether.fi Cash, i cui fondi stanno nel collaterale del protocollo e che mostravano differenze inesistenti.

## Versione 1.0.66.13

*Pubblicata il 12 dicembre 2026*

Questa versione porta la nuova sezione delle pool di liquidità, molte reti in più importabili senza ApiKey dai nodi pubblici e le pool del Liquid Swap di Binance. Per i derivati vale ancora quanto detto nella 1.0.66.07: sono in versione di prova e possono cambiare, anche nei valori calcolati.

**Nuove implementazioni**

- **Pool di liquidità, la nuova sezione**: in *Analisi Crypto* la nuova scheda *Pool di liquidità* raccoglie le posizioni aperte e chiuse: NFT delle posizioni, token LP e vault, pool interne degli exchange. Per ogni posizione si vedono versato, ritirato, commissioni, costi di rete, valore attuale, risultato economico e il confronto col tenere fermi i token versati, con le plusvalenze fiscali in una colonna a parte. È solo informativa e non cambia nessun calcolo.

- **Nuova versione e movimenti non salvati, visibili dalla Dashboard**: il pulsante della nuova versione sta in coda alla riga delle schede e si vede da tutte. Quando ci sono movimenti non salvati, la *Dashboard* lo dice in testa, con i pulsanti per salvarli o annullarli.

- **Altre reti senza ApiKey, dai nodi pubblici**: Unichain, Berachain, Linea, Taiko, Sonic, Monad, Katana, Gnosis, Ink e Robinhood si importano anche senza la chiave dell'explorer, dai nodi pubblici gratuiti.

- **Arbitrum e OP senza ApiKey, dai nodi pubblici**: senza la ApiKey dell'explorer i movimenti si leggono dai nodi pubblici, che hanno la storia dal passaggio a Nitro (Arbitrum) e a Bedrock (OP). Il saldo che un wallet aveva in quel momento diventa un deposito da classificare con una nota.

- **Polygon, Mantle, Abstract e Cronos senza ApiKey, dai nodi pubblici**: anche su queste reti chi non ha la ApiKey dell'explorer legge i movimenti dai nodi pubblici gratuiti.

- **HyperEVM importabile**: HyperEVM si legge dai nodi pubblici per tutti, compresi HYPE e i token arrivati da HyperCore.

- **Saldo iniziale dai nodi pubblici**: alla prima importazione dai nodi pubblici, il saldo che il wallet ha già al primo blocco leggibile diventa un deposito da classificare, con una nota che lo spiega.

- **Un token, un nome**: un contratto che ha già un nome in archivio lo tiene anche nei movimenti importati dopo, così lo stesso token non si divide più in due righe di giacenza e in due LiFo quando cambia la fonte.

- **Gnosis senza ApiKey Blockscout**: senza la ApiKey Blockscout, Gnosis si legge dai nodi pubblici.

- **Importazione dai nodi pubblici più robusta**: con i nodi che accettano poche richieste alla volta il programma divide le richieste invece di fermarsi, e un nodo senza le ricevute di un blocco non interrompe più il wallet.

- **Confronto con la blockchain su Monad e World Chain**: su Monad le quantità alle date passate si leggono, su World Chain il nodo che non esiste più è stato sostituito.

- **Giacenze passate su BSC con la ApiKey NodeReal**: chi ha inserito nel proprio programma una sua ApiKey NodeReal (*Opzioni - ApiKey*) ha le quantità passate di BSC in *Giacenze a data* anche quando i nodi pubblici non rispondono. La chiave resta nell'installazione di chi la inserisce.

- **Rete Blast chiusa**: la rete Blast non compare più per un wallet nuovo e importando un wallet Blast il programma avvisa che la rete è chiusa. I movimenti già in archivio restano.

**Correzione di bug**

- **Binance, pool del Liquid Swap dal file delle transazioni**: versamenti e ritiri delle pool del Liquid Swap non sono più scartati come causali sconosciute, passano dal sotto-wallet *Liquid Swap* dello stesso exchange.

- **Binance, lo scambio fatto dalle pool del Liquid Swap**: alla fine dell'importazione il programma registra lo scambio fatto dalla pool, uno per ogni ritiro. Il sotto-wallet *Liquid Swap* non resta più con una moneta negativa e la moneta ricevuta in più ha il suo costo di carico.

- **Preferenze Provider DeFi salvate**: premendo *Salva* si registrano solo i provider cambiati davvero, così i cambi automatici continuano a valere per le altre reti.

- **Importazione dai nodi pubblici, token arrivati da un altro conto**: un token arrivato da un altro conto e poi spostato dal wallet ora si importa anche quando il saldo prima e dopo è lo stesso.

- **Nodi pubblici: importazione più veloce dopo un limite di richieste**: dopo un minuto sul nodo di riserva il programma riprova il primo nodo, molto più veloce.

- **Nodi pubblici: un errore passeggero non fa più saltare le ricevute del blocco**: un metodo conta come assente solo se lo dicono tutti i nodi, così non si perde più la moneta mandata al wallet da un contratto.

- **Moneta mandata dal wallet a se stesso**: il valore di una transazione dal wallet al wallet stesso non è più un movimento, e la moneta non esce più due volte.

- **Nodi pubblici che rispondono con un saldo sbagliato**: prima di segnalare moneta entrata senza transazione il programma rilegge i saldi in un altro modo.

- **ApiKey nel file di log**: le chiavi vengono tolte da ogni riga del log e dai messaggi d'errore.

- **Explorer che non risponde**: con un errore 502, 503 o 504 il messaggio dice che il server dell'explorer è in errore o non ha risposto in tempo.

- **Importazione ferma senza il file dei cambi dollaro-euro**: se il file dei cambi manca, il prezzo in euro di un movimento in dollari resta vuoto invece di fermare l'importazione.

## Versione 1.0.66.12

*Pubblicata il 10 dicembre 2026*

Questa versione porta le posizioni di liquidità di Uniswap versione 3 classificate da sole, i profili per più contribuenti, la nuova maschera dei movimenti con le commissioni, il fido e la carta di Nexo e i prezzi dalle pool DEX. Per i derivati vale ancora quanto detto nella 1.0.66.07: sono in versione di prova e possono cambiare, anche nei valori calcolati.

**Nuove implementazioni**

- **Profili, più contribuenti nello stesso programma**: in *Opzioni* la nuova scheda *Profili* tiene più contribuenti, ognuno con i suoi movimenti, opzioni, documenti, dichiarazioni e backup, con i prezzi già scaricati in comune. Un profilo nuovo parte vuoto, come copia di quello aperto o da un backup. Nome, cognome e codice fiscale del contribuente, se scritti, compaiono nelle dichiarazioni.

- **Inserimento e modifica di un movimento, la nuova maschera**: la finestra è ridisegnata a schede. In alto i pulsanti del tipo di operazione impostano i tipi di moneta e nascondono il lato che non serve, in fondo una riga dice cosa verrà creato o cosa manca per salvare.

- **Commissioni insieme al movimento**: la nuova scheda *Commissioni* della maschera permette di scrivere le commissioni con lo stesso inserimento. Ogni riga diventa un movimento *COMMISSIONI* collegato al principale.

- **Finestra del LiFo di un movimento ridisegnata**: in alto i dati del movimento e se è rilevante, a sinistra la spiegazione sempre leggibile per intero, a destra i riquadri con valore, costo uscito e plusvalenza e le due pile con lo stato di ogni lotto.

- **Posizioni di liquidità di Uniswap versione 3**: aggiunte, ritiri e raccolte di commissioni si classificano da soli leggendo gli eventi dalla blockchain, all'importazione e con *Assegnazione Automatica*. L'NFT della posizione resta 1 finché la posizione è aperta e il costo si scarica in LIFO sulle quote della posizione. Per gli altri protocolli ci sono le voci *Ritiro da posizione di liquidità* e *Versamento in posizione di liquidità*.

- **Valore delle posizioni di liquidità**: l'NFT di una posizione senza prezzo messo a mano prende il valore dei token che contiene alla data, in *Giacenze a data* e nei quadri W/RW e RT.

- **NFT delle posizioni di liquidità come cripto-attività**: la nuova opzione in *Opzioni - Calcolo Plusvalenze*, spenta di default, tratta negli scambi l'NFT di una posizione come una cripto-attività. Versare o ritirare cripto non è più rilevante, E-Money token e FIAT restano rilevanti. Cambia i valori anche degli anni già dichiarati con scambi sulle posizioni.

- **Posizioni di liquidità, ordine delle righe di una transazione**: quando in una posizione entrano o escono più token, gli E-Money token (o, se mancano, le stablecoin) entrano per ultimi ed escono per primi. Vale per le righe importate o classificate da questa versione, quelle già in archivio restano come sono.

- **Prezzi dalle pool DEX**: la nuova opzione *Prezzi dei token DeFi anche dalle pool DEX*, spenta di default, dà un prezzo ai token che DefiLlama, CoinGecko e gli exchange non quotano, leggendolo dalle pool dei DEX principali della rete. Vale solo una pool con almeno 10.000 euro di liquidità.

- **Prestiti, da dove viene la plusvalenza di una restituzione**: la scheda *Restituzioni e liquidazioni* ha le colonne *Costo di carico* e *Plusvalenza*, e il dettaglio della riga mostra i lotti che il LiFo scarica.

- **Prestiti, restituzione pagata in euro**: un prelievo di euro che rimborsa un prestito ricevuto in cripto si classifica come *PRESTITO - RESTITUZIONE pagata in euro*, anche su più prelievi insieme. Il prestito si chiude, senza plusvalenza.

- **Nexo, Credit Line e carta in modalità credito**: l'export CSV di chi usa il fido e la Nexo Card in credito finiva quasi tutto fra le righe scartate. Ora cashback, scambi sulla garanzia ed euro che saldano il debito diventano movimenti.

- **Nexo, prestiti dal fido classificati da soli**: importando un CSV di Nexo i fondi di un prestito preso dal fido diventano *PRESTITO - RICEZIONE FONDI* e gli euro che saldano il debito una restituzione pagata in euro.

- **Carte**: la scheda *Carte* mostra anche le spese della Nexo Card in credito, lette dai file CSV di Nexo importati e convertite in euro.

**Correzione di bug**

- **Posizioni Orca su Solana, SOL dell'affitto**: i circa 0,007 SOL di affitto versati all'apertura di una posizione Orca, che tornano alla chiusura, entravano nello scambio con l'NFT. Ora restano SOL del wallet.

- **Sblocco del collaterale e rientro da piattaforma rifiutati**: la classificazione si fermava se in tutto l'archivio c'era un prelievo non classificato della stessa moneta, anche su un altro wallet. Ora lo sblocco non si ferma più e il rientro guarda solo lo stesso wallet, elencando i prelievi.

- **Backup, dati che mancavano**: il backup non salvava le categorie delle spese con carta scelte a mano, i saldi della carta Crypto.com scritti nel tab *ISEE*, gli indirizzi dei wallet Bitcoin con più indirizzi e le scelte sui movimenti scartati. Ora li comprende.

- **Finestra del LiFo, pile vuote alla seconda apertura**: riaprendo la finestra del LiFo di un movimento le pile con i lotti rimasti comparivano vuote. Ora si vedono a ogni apertura.

- **Computer con un fuso orario diverso da quello italiano**: su un computer con un altro fuso l'importazione da CSV generico usava l'ora del computer e un movimento poteva entrare due volte, dal CSV e dalle API. Ora tutto il programma lavora con l'ora italiana.

- **Node.js su Linux e macOS**: un'installazione interrotta di Node.js restava rotta, e sui processori ARM veniva scaricata la versione per Intel. Ora un'installazione incompleta si rifà da sola e sui processori ARM si scarica la versione giusta.

- **Quantità in notazione scientifica, ultimi casi**: nel quadro W/RW e nell'importazione dall'app Crypto.com una quantità piccolissima scritta in notazione scientifica poteva essere letta male. Ora è letta correttamente anche lì.

## Versione 1.0.66.11

*Pubblicata il 5 dicembre 2026*

Questa versione porta il giro completo dei prestiti in cripto, con la restituzione al valore del prestito e AAVE versione 3 classificato da solo, dà un nome a ogni NFT e aggiunge l'importazione di una transazione singola dalla blockchain. Per i derivati vale ancora quanto detto nella 1.0.66.07: sono in versione di prova e possono cambiare, anche nei valori calcolati.

**Nuove implementazioni**

- **Prestiti, restituzione e liquidazione dal collaterale**: nuova classificazione *Prestito – restituzione* per i prelievi. Il pagamento va prima agli interessi, al valore di mercato, poi al capitale, che vale quanto i fondi ricevuti con il prestito. Una finestra chiede gli interessi maturati, proponendo quelli rimasti aperti, e propone i prestiti da chiudere, dal più vecchio, con l'anteprima del corrispettivo, e si possono scegliere altri prestiti. Si può restituire anche un'altra moneta, per esempio BTC per un prestito in USDC, indicando il debito estinto. Alla liquidazione forzata il programma chiede il debito estinto, e la liquidazione di cripto messe a collaterale le riprende dal wallet *Collaterale Bloccato*. Nella tabella dei movimenti la nuova colonna *Corrispettivo fiscale* mostra il corrispettivo usato.

- **AAVE versione 3, tutto il giro da solo**: all'importazione del wallet, e con *Assegnazione Automatica* per i movimenti già importati, il programma classifica borrow, repay, liquidazioni, rimborsi col collaterale e swapDebt, una transazione alla volta, con gli interessi del debito pagati prima del capitale. Gli interessi degli aToken diventano reward *INTERESSI ATOKEN AAVE*. Non si toccano AAVE versione 2, gli anni con una dichiarazione definitiva e i movimenti classificati a mano.

- **Sezione Prestiti**: nuova scheda *Prestiti* in *Analisi Crypto* con i prestiti aperti e chiusi, le restituzioni e liquidazioni che li consumano e i problemi da correggere. Sotto le tabelle un riquadro spiega la riga selezionata. *Correggi la chiusura* riapre la finestra della classificazione.

- **Interessi fra le opzioni delle reward**: in *Opzioni – Opzioni Rewards* la nuova casella *Interessi*, spuntata di default, decide se le reward di interessi sono proventi oppure entrano a costo di carico zero.

- **Nuovo manuale sui prestiti in cripto**: il manuale *Prestiti in cripto* spiega ogni passaggio di un prestito, il registro dei prestiti aperti, il giro di AAVE versione 3 con esempi completi e la classificazione a mano dei prestiti che il programma non riconosce da solo.

- **Importare una transazione singola dalla blockchain**: conoscendo wallet, rete e hash si importa una sola transazione, dal pulsante *Importa da blockchain* dell'inserimento manuale o dal menu *Altro* di *Gestione Portafogli*. Non si importa una transazione più recente dell'ultima importata per quel wallet: quelle arrivano scaricando i nuovi movimenti.

- **NFT, dividere un contratto per numero del token**: gli NFT dei giochi importati prima di questa versione sono una moneta sola per tutto il contratto. Il pulsante *Dividi NFT per numero* in *Giacenze a data*, e la voce nel menu dei movimenti, danno a ogni token il suo nome e la sua giacenza.

- **Token SCAM dal menu dei movimenti**: la nuova voce *Identifica il token come SCAM*, sotto *Altre modifiche*, marca come SCAM i token dei depositi e prelievi selezionati, con le stesse regole del pulsante di *Depositi e Prelievi*.

- **ISEE, carta prepagata Crypto.com**: il tab *ISEE* mostra la carta Crypto.com in un rapporto 99 a parte, con il saldo al 31/12 ricavato dalle righe della carta. Con *Modifica dati* si può scrivere il saldo vero di un anno.

- **Icone su tutti i pulsanti**: ogni pulsante ha la sua icona, anche nelle finestre di conferma. I testi dei pulsanti non finiscono più con i tre puntini.

**Correzione di bug**

- **Scambio differito fra la stessa moneta**: classificare come *Scambio crypto differito* un prelievo e un deposito della stessa moneta creava uno scambio della moneta con se stessa, con una giacenza negativa e un movimento con il LiFo mancante. Ora il programma lo dice e lascia i due movimenti come sono. Gli scambi di questo tipo già classificati non cambiano.

- **Prestiti, classificazione e Dashboard**: riaprendo un deposito classificato come *Prestito – ricezione fondi* la finestra proponeva *Acquisto crypto*, e un prestito senza valore in euro non si riusciva a classificare. Nella *Dashboard* i fondi presi in prestito non contano più come capitale investito, né la liquidazione forzata come cashout.

- **NFT, un nome per ogni token**: gli NFT delle reti compatibili con Ethereum si chiamano ora con il numero del token, la rete e l'indirizzo del contratto. Più NFT dello stesso contratto nella stessa transazione non diventano più un movimento solo, e rinominare o segnare come SCAM un NFT non dà più lo stesso nome a tutti i token del contratto. I nomi dei movimenti già in archivio si aggiornano da soli.

- **Stessa moneta con e senza spazio nel nome**: una moneta con uno spazio all'inizio del nome e la stessa scritta a mano senza spazio erano due monete diverse, con LiFo mancante e giacenze negative. Ora gli spazi ai bordi del nome si tolgono sempre, anche in archivio, e negli archivi che avevano entrambe le forme i calcoli degli anni passati possono cambiare.

## Versione 1.0.66.10

*Pubblicata il 1° dicembre 2026*

Questa versione apre il programma sulla Dashboard, con l'elenco dei movimenti dietro ogni scheda e la disposizione personalizzabile, ridisegna la gestione dei wallet e riunisce le schede di Crypto.com. Per i derivati vale ancora quanto detto nella 1.0.66.07: sono in versione di prova e possono cambiare, anche nei valori calcolati.

**Nuove implementazioni**

- **Dashboard**: con un clic su una scheda (costi di carico, corrispettivi, plusvalenza netta, plusvalenze, minusvalenze, redditi da derivati, capitale investito, cashout e spese) si apre l'elenco dei movimenti che la compongono, con la somma delle righe visibili, il filtro per colonna e la ricerca. Sotto la tabella degli anni c'è l'andamento mese per mese del capitale e della plusvalenza.

- **La Dashboard all'apertura**: il programma si apre sulla Dashboard, sul totale di tutti gli anni, con in alto i pulsanti per caricare i dati e accanto all'anno il pulsante *Costi netti*. Con *Personalizza* si sceglie quali riquadri e grafici mostrare e in che ordine. La pagina è più compatta.

- **Finestra principale più piccola**: con la finestra bassa o stretta le schede restano dentro la finestra e, quando lo spazio non basta, compaiono le barre di scorrimento invece del taglio. Le descrizioni vanno a capo alla larghezza della finestra.

- **Gestione Portafogli**: il pulsante *Inserisci Wallet* si chiama ora *Gestione Portafogli* e la sua finestra è ridisegnata. Un dialogo nuovo aggiunge un wallet scegliendo la rete da una griglia di loghi e controlla l'indirizzo mentre lo si scrive. La casella *Escludi* toglie un wallet non più usato da *Scarica nuovi movimenti da tutti*.

- **Carte**: ogni spesa ha una categoria (supermercati, ristoranti, trasporti e altre), riconosciuta dal nome dell'esercente oppure scelta con il tasto destro, e la tabella in alto si può raggruppare per categoria. Il pulsante *Da classificare* elenca gli esercenti senza categoria. Le categorie sono informative.

- **Scheda Crypto.com**: *Carta Crypto.com* e *Fiat Wallet Crypto.com* sono ora due sotto-schede della scheda *Crypto.com*. Il contenuto non cambia.

- **Fiat Wallet e carta Crypto.com dalla finestra di importazione**: in *Carica CSV*, fra le voci di Crypto.com, ci sono *Fiat Wallet CSV* e *Carta CSV*. Le righe vanno negli stessi archivi dei pulsanti della scheda, senza doppioni, e non diventano movimenti.

- **Commissioni con una descrizione sola**: tutte le commissioni si chiamano ora *COMMISSIONI*, anche quelle già importate come *COMMISSIONE*. Il filtro della colonna le mostra sotto una voce sola.

- **Giroconti del margine dei derivati con il loro nome**: gli spostamenti del margine verso il sotto-wallet *Derivati* e da esso si chiamano ora *VERSAMENTO MARGINE DERIVATI* e *RIENTRO MARGINE DERIVATI*, anche quelli già importati. Cambia solo la descrizione.

- **Contratti derivati aperti**: l'elenco dice ora che comprende anche i perpetui e i futures dei file di Bybit, con il margine a zero perché i file non lo riportano.

- **Manuale dei derivati**: nuovo manuale *I derivati nel programma*, con tutto quello che il programma fa sui derivati in un posto solo. Le parti sui derivati degli altri manuali sono state riordinate, senza cambiare il contenuto.

**Correzione di bug**

- **Menu del tasto destro anche nelle altre finestre**: negli elenchi aperti dalla Dashboard, e negli altri dialoghi che bloccano la finestra principale, una voce del menu dei movimenti scelta con il mouse chiudeva il menu senza fare nulla. Con la tastiera funzionava.

- **Scambio differito con il deposito prima del prelievo**: nella finestra di classificazione i movimenti proposti arrivano ora fino ai giorni indicati anche prima del movimento (prima solo 24 ore), con *(prima)* o *(dopo)* accanto al tipo. Senza questo uno scambio OTC di qualche giorno non si poteva abbinare. *Trasla Orario* non sposta un movimento se lo spostamento invertirebbe deposito e prelievo.

- **Tema Blu**: con i pacchetti Linux il riavvio dopo il cambio di tema poteva chiudere il programma senza riaprirlo. Ora durante il riavvio la finestra di avvio compare subito e mostra l'attesa della chiusura del programma precedente.

- **Finestra di avvio, scritta sovrapposta**: durante il caricamento la scritta «Caricamento in corso...» si intravedeva sotto il messaggio di ogni fase.

- **Colonne dei PnL nella tabella dei movimenti**: chi toglieva la colonna *PnL Derivati in Euro* dalla sua prima disposizione delle colonne la ritrovava al riavvio. Anche l'esportazione delle modifiche manuali e il foglio dei derivati dell'Excel del quadro T/RT usano ora il nome nuovo.

- **Dashboard**: dopo *Ricalcola Plusvalenze* la Dashboard poteva restare sui valori di prima, e dopo un aggiornamento l'anno scelto tornava a quello del periodo in alto.

- **Carte**: con una colonna spostata, la somma delle righe visibili poteva leggere un'altra colonna.

## Versione 1.0.66.09

*Pubblicata il 29 novembre 2026*

Questa versione aggiunge la scheda Carte, completa la Dashboard con il capitale investito e cambia i nomi di alcune colonne della tabella dei movimenti. Per i derivati vale ancora quanto detto nella 1.0.66.07: sono in versione di prova e possono cambiare, anche nei valori calcolati.

**Nuove implementazioni**

- **Carte**: nuova scheda *Carte*, prima della *Carta Crypto.com*, con le spese di tutte le carte in un elenco solo: schede riassuntive, totali per anno o per mese, ricerca per descrizione e somma delle righe che si vedono. La carta Crypto.com si legge dal suo file CSV, le altre carte (Binance, ether.fi, MiniPay, OKX) dai movimenti classificati come spesa con carta. È un quadro informativo: non entra nei calcoli delle plusvalenze né nelle dichiarazioni.

- **Dashboard**: tre schede nuove, *Capitale investito*, *Cashout e spese* e *Capitale a rischio* (investito meno cashout dal primo anno fino a fine anno), con le commissioni escluse. I depositi e prelievi cripto non classificati non sono nel conto e la scheda li dichiara. Le schede si dispongono in base alla larghezza della finestra, così non escono più dal monitor, e il valore a fine anno coincide ora con quello a inizio dell'anno dopo. Sono numeri informativi, senza effetto sui calcoli.

- **Derivati nella tabella dei movimenti**: la colonna *Derivato* si chiama ora *Natura* e dice cosa è davvero il movimento (margine versato, margine rientrato, apertura contratto, PnL pagato, funding incassato, commissione), perché il suffisso dell'ID dice solo la forma, deposito o prelievo. Il filtro della colonna segue il nuovo nome.

- **Colonne dei PnL nella tabella dei movimenti**: *Plusvalenza in EURO* si chiama ora *PnL Crypto in Euro* e *Risultato derivati* si chiama *PnL Derivati in Euro*, in vista di default. Nuova colonna *PnL Crypto e Derivati*, da attivare in *Colonne*, che somma le due. I due totali sotto la tabella si chiamano *PnL Crypto in Tabella* e *PnL Derivati in Tabella*. I PnL sono in verde se positivi e in rosso se negativi.

**Correzione di bug**

- **Giacenze a data, "Qta OKX" con le posizioni pagate con voucher**: la quantità letta dai saldi di OKX risultava più alta di quella vera quando una posizione su derivati era pagata con un voucher. Ora il voucher non conta come contante. Solo visualizzazione.

- **Gestione Wallet, wallet MiniPay nel gruppo «Wallet da Classificare»**: il wallet MiniPay su Celo compariva ancora fra quelli da classificare. Ora la tabella trova il gruppo giusto. Solo visualizzazione.

## Versione 1.0.66.08

*Pubblicata il 28 novembre 2026*

Questa versione aggiunge la scheda Dashboard e il tema Blu, cambia la tipologia dei contratti derivati e corregge un avviso dopo l'importazione OKX. Per i derivati vale ancora quanto detto nella 1.0.66.07: sono in versione di prova e possono cambiare, anche nei valori calcolati.

**Nuove implementazioni**

- **Dashboard**: nuova scheda *Dashboard*, la prima fra le schede principali, con il riepilogo di ogni anno del registro: costi di carico, corrispettivi, plusvalenze e minusvalenze, redditi da derivati, movimenti, errori e valore delle cripto-attività a inizio e fine anno. Una tabella di tutti gli anni e un grafico a barre permettono di scegliere l'anno, e con un doppio clic si aprono le *Transazioni Crypto* di quell'anno. È un quadro informativo: il quadro RT ha la sua elaborazione.

- **Totale dei derivati nella tabella dei movimenti**: in basso a destra nella scheda *Transazioni Crypto* c'è un secondo riquadro con il reddito da derivati delle righe mostrate, a parte dalla plusvalenza delle cripto-attività. I riquadri dei costi di carico e dei corrispettivi sono stati tolti, gli stessi numeri sono nel dialogo che si apre cliccando il riquadro della plusvalenza.

- **Contratti derivati non più "Crypto"**: il token di un contratto derivato ha ora la tipologia *Derivato* e non *Crypto*. I movimenti già in archivio si portano da soli alla nuova forma al primo avvio, con la copia di sicurezza del file dei movimenti, e nessun calcolo cambia. In *Modifica movimento* i menu della tipologia hanno la voce *Derivato*, ammessa solo per i token dei contratti. Per questi token la *Rettifica di giacenza* di *Giacenze a data* non è più offerta.

- **Avviso sui derivati**: l'avviso dopo l'importazione di movimenti su derivati non dice più che il programma li gestisce "solo in parte". Dice che li classifica come derivati e ne calcola il risultato a parte, e che il valore del conto derivati va nel quadro W/RW con il codice 9.

- **Tema Blu**: in *Opzioni – Temi* c'è un terzo tema, chiaro, con una tavolozza blu e le schede staccate come pastiglie arrotondate. Dopo ogni cambio di tema il programma chiede se riavviarsi subito per applicarlo del tutto. Il pulsante con il nome e la versione in alto segue il tema, anche con il tema Scuro.

**Correzione di bug**

- **Recupero dei movimenti dai documenti: penale di liquidazione OKX**: dopo uno scaricamento OKX con liquidazioni il dialogo dei movimenti recuperabili proponeva come mancante la penale di liquidazione, anche se era già stata importata. Ora non compare più per questo caso.

## Versione 1.0.66.07

*Pubblicata il 27 novembre 2026*

Questa versione porta i derivati (OKX, Bybit, Binance) nei calcoli e nei quadri. La parte dei derivati è ancora in versione di prova e può cambiare con le prossime versioni, anche nei valori calcolati.

**Nuove implementazioni**

- **Derivati segnati come bozza**: la parte dei derivati è in versione di prova e può cambiare con le prossime versioni, anche nei valori calcolati. La scheda del quadro RT si chiama *Redditi da derivati (bozza)* e le stampe lo dicono.

- **Derivati nella tabella dei movimenti**: due colonne nuove, *Derivato* (il tipo: contratto, margine, profitto o perdita, funding, commissione) e *Risultato derivati*, nascoste di default, e il totale dei redditi da derivati accanto al numero di righe.

- **Derivati, classificazione e risultato separato**: la voce *Classifica come derivato* del menu dei movimenti (*Altre modifiche*) dà ai movimenti già marcati come derivati un risultato calcolato a parte, senza toccare le plusvalenze delle cripto-attività, e si può annullare.

- **Derivati, marcatura dei movimenti vecchi**: la voce *Marca come derivato* riconosce come derivati i movimenti importati prima, dai file dei conti di derivati di OKX, Bybit e Binance.

- **Derivati, i movimenti nuovi nascono già classificati**: profitti, perdite, funding, commissioni, rimborsi e bonus sui derivati importati da ora in poi sono già classificati, tranne quelli datati in un anno con dichiarazione definitiva archiviata, che attendono la scelta dell'utente.

- **Derivati in anni già dichiarati**: un movimento su derivati con la data in un anno che ha una dichiarazione definitiva archiviata non nasce più classificato. Al termine dell'importazione il programma chiede se classificarlo.

- **Derivati, quando conta il funding**: le note dei quadri T e RT e il manuale dichiarano che il funding conta nell'anno in cui è pagato o incassato.

- **Derivati OKX, riepilogo di un contratto**: sotto *Analizza* la voce *Riepilogo contratto derivato* mostra il riepilogo di un contratto con il reddito calcolato in LIFO.

- **Il giro di un movimento**: la voce *Mostra il giro del movimento* apre l'elenco dei movimenti legati a quello selezionato, con la spiegazione di ogni riga. È di sola consultazione.

- **Contratti derivati aperti**: in *Giacenze a data* il pulsante *Contratti aperti* elenca le posizioni su derivati ancora aperte alla data scelta, con contratti, prezzo medio e margine.

- **Derivati regolati in euro o in altre valute FIAT**: un profitto, una perdita o una commissione di un derivato accreditati o addebitati in valuta sono ora classificabili come derivati e ne seguono il risultato, senza effetti sulle cripto-attività.

- **Bybit, LIFO dei contratti derivati**: dai file del conto Derivati e dell'Unified Trading Account di Bybit ogni apertura e chiusura di perpetuo diventa anche il token del contratto, e il reddito è calcolato in LIFO.

- **Bybit, derivati: profitti e perdite un movimento per riga**: nei file di Bybit profitti e perdite non sono più sommati per giorno, ma importati un movimento per riga.

- **Binance, futures dal file delle transazioni**: profitto o perdita, funding, commissioni e rimborsi dei conti *USD-M* e *COIN-M Futures* sono importati come derivati.

- **Binance, file CSV e API insieme senza doppioni**: sullo stesso conto si possono usare le due fonti senza duplicare i movimenti già presenti. L'esistente non viene mai modificato.

- **OKX, liquidazioni, ADL e consegna dei futures**: una posizione chiusa da una liquidazione, da una riduzione automatica (ADL) o dalla consegna di un future è ora importata, con la penale della liquidazione e il recupero del deficit come righe a parte.

- **Conto derivati come parte del derivato e righi con codice 9 nel quadro W/RW**: il programma tratta il conto derivati come parte del derivato. Il quadro W/RW ha un rigo con codice 9 per exchange, con l'IVAFE, e il non realizzato si valuta con il mark price dell'exchange. L'altra lettura (margine come cripto-attività) non si può più scegliere.

- **Quadro RT, conto derivati separato dal conto spot**: nel quadro RT le monete del conto derivati hanno pila e giacenza proprie, righe distinte e totali separati *Cripto* e *Derivati*, con tre colonne in più nella tabella degli anni.

- **Soglia dei 51.645,69 euro e conto derivati**: la nuova casella *Fino al 31-12-2022 nella verifica della soglia conta anche la giacenza sul conto derivati* in *Opzioni – Opzioni di calcolo* (attiva di default) decide se il saldo del conto derivati entra nella giacenza confrontata con la soglia. Agisce solo sulla riga stampata del quadro RT fino al 2022.

- **Giacenze a data, conto derivati su righe separate**: le monete del conto derivati hanno una riga propria (simbolo seguito da *.DERIVATI*), con due totali e il costo di carico della pila del conto.

- **Quadri T e RT, redditi da derivati**: i movimenti classificati come derivati entrano nella sezione dei redditi diversi di natura finanziaria, e la scheda *Redditi da derivati* mostra righi, risultato e perdite dei quattro anni prima.

- **Quadro RT dell'anno 2023 sul modello giusto**: il quadro RT del 2023 usa ora il modello di quell'anno e non più quello dell'anno dopo.

- **Archivio delle dichiarazioni, avviso sui derivati**: l'avviso salvato con una dichiarazione dice quanti movimenti su derivati sono classificati e quanti trattati come cripto-attività.

- **Guida, come vengono calcolati i derivati**: la pagina *Calcolo delle plusvalenze e opzioni* ha una sezione nuova su doppio effetto, LIFO dei contratti e conto derivati.

- **Dual Investment trattati come cripto-attività, per scelta dichiarata**: i Dual Investment restano cripto-attività e non compaiono più fra gli avvisi sui derivati non classificati.

- **Cancellazione di movimenti da un elenco CSV**: in *Opzioni – Varie* il pulsante *Cancella movimenti da un elenco CSV* legge un file che indica quali movimenti togliere, mostra l'anteprima e chiede conferma.

- **Normative, ricerca di un atto dal numero**: nel tab *Normative* basta scrivere «circolare 12/E» per trovare l'atto, senza ricopiare la frase esatta del testo.

- **Costi netti, le donazioni ricevute contano al costo di carico**: nel dialogo *Costi netti* una donazione ricevuta entra ora al costo di carico indicato in classificazione e non più a zero. Il dialogo è informativo.

**Correzione di bug**

- **OKX dalle API, futures e perpetui**: i trade del conto Trading su perpetui, futures e opzioni non sono più importati come prelievo e deposito del margine, ma come profitto o perdita e commissione marcati come derivati.

- **OKX, perpetui e futures: posizione e margine visibili**: di ogni operazione con i dati del margine l'importazione crea anche il token del contratto e il margine parcheggiato, per vedere la posizione aperta.

- **Derivati OKX, il LIFO si applica solo dove i dati lo reggono**: prima del LIFO il programma ricostruisce il profitto di OKX con il suo metodo e usa il LIFO solo per le posizioni che tornano.

- **Derivati OKX, la verifica dei prezzi vale per posizione**: una chiusura il cui profitto non torna toglie il LIFO solo alla sua posizione e non a tutto il token.

- **Derivati OKX, valore del contratto**: se all'importazione il valore di un contratto non si legge, il primo scaricamento OKX successivo lo completa.

- **Derivati OKX, posizioni aperte prima dell'aggiornamento**: le posizioni aperte con le versioni precedenti e chiuse dopo l'aggiornamento sono gestite, e il margine rientrato si abbina al prelievo vecchio dalla voce *Abbina rientro del margine*.

- **Quadro W/RW e ISEE senza i token dei contratti**: il token che rappresenta una posizione su un derivato non è una cripto-attività e non compare più nei righi del W/RW né nell'ISEE.

- **Giacenze a data, il costo di carico dello stesso token su reti diverse**: un token presente su più righe (per esempio ETH su Ethereum e su Base) ha ora lo stesso costo unitario su ogni riga, quello del calcolo delle plusvalenze. Solo visualizzazione.

- **Scambio differito con il deposito prima del prelievo**: quando il deposito precede il prelievo (per esempio in uno scambio OTC) lo scambio resta alla data del deposito e la moneta ceduta è tenuta in vista dal token di possesso `X.DA_CONSEGNARE`, senza saldi negativi. Il LIFO non cambia.

- **Giacenze a data con il calcolo manuale delle plusvalenze**: con *Non ricalcolare automaticamente* attivo, un movimento nuovo portava nella tabella la quantità ma non il costo di carico, e il latente saliva come con costo zero. Ora tabella e dettaglio allineano le plusvalenze prima di leggerle, e *Raggruppa exchange noti* accende il pulsante *Ricalcola Plusvalenze*.

## Versione 1.0.66.06

*Pubblicata il 14 novembre 2026*

**Nuove implementazioni**

- **Secondi nella data dei movimenti**: la colonna *Data e Ora* delle schede *Transazioni Crypto*, *Giacenze a data* e *Classificazione Depositi/Prelievi* e la finestra *Classificazione Movimento* mostrano ora anche i secondi, utili per l'ordine dei movimenti dentro lo stesso minuto. Il dato salvato non cambia. La colonna è un po' più larga.

- **Verifica della disponibilità dei servizi**: il nuovo pulsante in *Opzioni – Varie* controlla che prezzi, exchange, explorer, nodi pubblici, GitHub e Node.js con ccxt rispondano e quanto ci mettono, e alla fine una diagnosi dice cosa non va. Il rapporto si copia per le segnalazioni e non contiene chiavi.

- **Plusvalenze divise per aliquota (26% e 33%)**: il dialogo ha ora una tabella sola con una riga per aliquota (26% e 33%) e il totale, con una colonna *Imposta* che è un'indicazione senza compensazioni. Scegliendo una riga, la tabella sotto elenca i movimenti che hanno determinato il calcolo. Il riquadro nella scheda *Transazioni Crypto* si chiama ora *Plusvalenze della tabella*.

- **Pulsante Errori, nuovo dialogo e nuovo controllo**: il dialogo è ora un elenco con una riga per ogni tipo di errore presente e la spiegazione sotto. Il nuovo controllo *Trasferimenti senza collegamento* segnala i trasferimenti fra wallet senza controparte e permette di annullarne la classificazione.

**Correzione di bug**

- **OKX Earn, primo giorno di interessi di una moneta appena sottoscritta**: il primo giorno di interessi di una moneta sottoscritta da poco non viene più scartato e sostituito da una stima.

- **OKX Earn, avviso sugli interessi**: l'avviso ha la casella *Non mostrare più questo elenco finché non cambia* e non compare a ogni importazione.

- **Spese della carta ether.fi e MiniPay da CSV, riepilogo troppo lungo**: il riepilogo prima dell'applicazione sta in un'area a scorrimento e i pulsanti *Annulla* e *Applica* restano raggiungibili.

- **Giacenze a data, costo di carico a zero su un token arrivato da un exchange**: il costo di carico si sposta ora con il token, invece di restare sulla riga dell'exchange. Solo visualizzazione.

- **Gestione Wallet, wallet MiniPay nel gruppo «Wallet da Classificare»**: un wallet MiniPay già assegnato al gruppo giusto non compare più fra quelli da classificare.

- **Trasferimenti fra wallet, deposito mostrato prima del prelievo**: nei nuovi abbinamenti il deposito segue sempre il prelievo anche con lo stesso secondo. Nessun valore fiscale cambia.

- **Classificazione automatica dei depositi e dei prelievi, errori a metà**: ogni classificazione è tutta o niente, un movimento che dà errore viene saltato e segnalato e il ricalcolo si fa sempre.

- **Importazione dall'app Crypto.com, abbonamento Level Up con Google Pay**: la riga del pagamento dell'abbonamento, solo in euro, viene ignorata e non finisce più fra i movimenti sconosciuti.

## Versione 1.0.66.05

*Pubblicata il 13 novembre 2026*

**Nuove implementazioni**

- **Plusvalenze divise per aliquota (26% e 33%)**: cliccando il riquadro della plusvalenza nella scheda *Transazioni Crypto* si apre un dialogo che divide le plusvalenze delle righe mostrate in tre gruppi: fino al 31/12/2025, dal 01/01/2026 se nascono da un token di moneta elettronica in euro, dal 01/01/2026 per tutto il resto. Per ogni gruppo e per anno mostra movimenti, vendite, costi di carico e plusvalenza, e il totale coincide con i riquadri della tabella. Segue il periodo, i filtri e il campo di ricerca della tabella. Il programma non calcola l'imposta.

**Correzione di bug**

- **Connessione agli exchange con errore «fetch failed»**: su alcuni computer lo scaricamento via API di OKX, Binance, KuCoin, Coinbase e Crypto.com e la ricerca dei prezzi sugli exchange fallivano con un errore di rete senza altre spiegazioni, anche con i servizi raggiungibili. Succedeva con reti Wi-Fi senza IPv6 e con un ping sopra una decina di millisecondi. Ora il tempo concesso a ogni tentativo di connessione è quello standard di Node.js. Non cambia nessun dato già importato.

- **Spese della carta MiniPay da CSV, pagamenti in attesa**: un pagamento ancora *pending* che era già uscito dalla Safe restava senza abbinamento per giorni. Ora si abbina per importo esatto come gli altri e il movimento riporta nelle note «pagamento in attesa di conferma», che si toglie alla prossima importazione se il file lo dà concluso con gli stessi importi.

- **Spese della carta MiniPay da CSV, data del pagamento**: il movimento della blockchain portava l'ora del giro del ponte e, con più pagamenti, restava un movimento solo. Ora, se i pagamenti sono tutti conclusi e la somma torna esatta, si divide in uno per pagamento, ognuno con l'ora e il valore reali del pagamento con la carta, oppure prende l'ora del pagamento se ce n'è uno solo. Rileggere lo stesso file non duplica nulla.

- **ether.fi, conto TradingSafe**: quando l'importazione scopre il secondo conto di ether.fi su Ethereum non mostra più il messaggio informativo. Il conto si importa da solo insieme al Safe, e resta traccia nel registro.

## Versione 1.0.66.04

*Pubblicata il 12 novembre 2026*

**Nuove implementazioni**

- **Quadro RT, verifica della soglia dei 51.645,69 euro per gli anni fino al 2022**: per ogni anno ante 2023 il programma controlla se la giacenza di tutti i wallet ha superato la soglia per almeno sette giorni lavorativi continui. Se non è superata, la tabella mostra comunque i valori calcolati, con la cella della plusvalenza in giallo e una nota («Plusvalenza non riportata in RT»), mentre nel quadro RT stampato costi, corrispettivi e plusvalenze sono a zero. L'archivio delle dichiarazioni e l'Excel con i dettagli riportano invece i valori calcolati, con la plusvalenza e la nota in giallo nell'archivio e i riferimenti normativi nell'Excel. Se qualche token non ha il prezzo del 1° gennaio, il nuovo pulsante *Prezzi del 1° gennaio* permette di assegnarlo, e *Dettaglio soglia* mostra la giacenza di ogni giorno lavorativo. Si disattiva con la casella in *Opzioni – Opzioni di calcolo*.

**Correzione di bug**

- **Spese della carta MiniPay da CSV, pagamenti conclusi**: i pagamenti conclusi del file hanno lo stato *settled* e venivano scartati tutti, senza abbinare nessuna spesa. Ora sono riconosciuti, e un trasferimento della catena può raccogliere più pagamenti dello stesso giorno.

## Versione 1.0.66.03

*Pubblicata l'11 novembre 2026*

**Nuove implementazioni**

- **Tab ISEE, il patrimonio per la DSU (in prova)**: l'identificativo di ogni rapporto si mostra ora sempre preceduto dall'alias del gruppo (per esempio *Binance - 0123456*), così nel prospetto si capisce di quale operatore si parla.

- **Filtro wallet a tre selettori in Giacenze a data e nei Filtri dei movimenti**: in *Giacenze a data* ci sono ora tre elenchi, *Gruppo Wallet*, *Wallet* e *Sottowallet*, che si influenzano a vicenda, e il nuovo pulsante *Azzera filtri*. Gli stessi tre elenchi sono nella finestra *Filtri* dei movimenti, dove il sottowallet è un criterio in più.

- **Abbinamenti: i movimenti più probabili sono evidenziati**: nella tabella dei movimenti da abbinare, per i trasferimenti tra wallet e per lo scambio cripto differito, il programma colora in giallo la riga dei candidati più probabili (data e valore insieme) e porta la tabella fino al primo. Il valore entro il 5% resta in verde, e la riga non viene mai selezionata da sola.

- **Database danneggiato all'avvio, con ripristino della copia di sicurezza**: se un file dei database risulta danneggiato il programma non si chiude più con un errore, ma dice cosa contiene il file e propone di spostarlo e ripartire con uno nuovo, o di rimettere la copia di sicurezza. Prima di compattare i database ne viene fatta una copia, tolta solo dopo aver riletto il file.

- **Esportazione in CSV delle modifiche manuali dei movimenti**: in *Opzioni – Varie* due nuovi pulsanti, uno scrive in un CSV le modifiche fatte a mano ai movimenti, l'altro le riapplica a un archivio reimportato da zero, lasciando scegliere quali. Un conflitto viene solo segnalato, mai applicato. Anche *Modifica Prezzo* ora registra lo storico del movimento.

- **Pulsanti senza puntini finali e maschera Opzioni – Varie riordinata**: i pulsanti che aprono una finestra non terminano più con «...», e *Opzioni – Varie* è divisa in tre sezioni con titolo.

**Correzione di bug**

- **Carta e Fiat Wallet Crypto.com, movimenti identici nello stesso file**: due righe con stessa data al secondo, descrizione e importo venivano contate una volta sola, e il saldo poteva diventare negativo. Ora ognuna è un movimento a sé. Per recuperare le righe già perse basta caricare di nuovo il file di quel periodo.

- **Annulla in Transazioni Crypto e storico delle modifiche**: premendo *Annulla* dopo una modifica a mano, lo storico di quella modifica restava in attesa e veniva scritto al Salva successivo. Ora *Annulla* lo scarta insieme alle modifiche.

- **OKX dalle API, conversione rapida del conto Trading**: le conversioni rapide (codice 27, per esempio da USDT a USDC) restavano fra i movimenti sconosciuti. Ora diventano scambi cripto/cripto, come quelle del conto Funding.

- **Maschera del LiFo, trasferimenti segnati come rilevanti**: nella finestra del LiFo un trasferimento tra wallet propri già classificato veniva segnato come rilevante anche quando non lo era. Ora conta solo il deposito o prelievo non ancora classificato. Il calcolo delle plusvalenze non cambia.

## Versione 1.0.66.02

*Pubblicata l'8 novembre 2026*

**Nuove implementazioni**

- **Tab ISEE, il patrimonio per la DSU (in prova)**: nuovo tab *Dichiarazioni – ISEE* che prepara i rapporti del Quadro FC2 della DSU per le cripto-attività e la liquidità presso gli exchange, con il valore al 31/12 e gli avvisi di ognuno. Ci sono la giacenza media giornaliera, la gestione dei prezzi mancanti e la stampa di un prospetto PDF e di un Excel, archiviati come i quadri W/RW e T/RT. Il manuale si apre dal pulsante *Guida...* del tab.

- **Importazione di MiniPay e della carta MiniPay (rete Celo)**: in Gestione Wallet la nuova voce *MiniPay (CELO)* legge dai nodi pubblici di Celo, senza chiavi, i movimenti del wallet e del conto della carta, che importa come wallet a parte. Commissioni in USDT, ricariche fra wallet propri, spese con la carta e ricompense Boost arrivano già classificate, e alla fine i saldi si confrontano con quelli della blockchain.

- **Spese della carta MiniPay da CSV**: la nuova voce *MiniPay > Spese della carta (CSV)* della finestra di importazione legge la cronologia della carta e sostituisce il valore in euro delle spese già scaricate con quello realmente addebitato. Nelle note finiscono commerciante, città, categoria e spread, e prima di scrivere si vede un'anteprima con i totali.

- **Spese della carta ether.fi da CSV**: la voce *ether.fi > Spese della carta (CSV)* fa lo stesso per il conto ether.fi Cash, abbinando le spese per vicinanza di tempo e importo coerente. Se due pagamenti sono ugualmente plausibili non sceglie, e rileggere il file non duplica niente.

- **Classificazione dei prelievi, nuova voce «Spesa con carta»**: per un pagamento con carta saldato in cripto. Per il calcolo è un cashout, come prima, ma ha un nome suo e chiede il valore in euro della spesa. I pagamenti importati da ether.fi, OKX X Layer e MiniPay arrivano già con questo nome.

- **Classificazione dei depositi, nuova voce «Annullo spesa carta»**: per il rimborso di un pagamento con la carta. Il pagamento resta un cashout, il token riaccreditato entra come un acquisto a costo di carico pari al valore del pagamento, senza plusvalenza, anche se arriva in un token diverso.

- **Menu del tasto destro sui movimenti, voci raggruppate**: in alto restano *Dettagli*, *Modifica*, *Classifica* ed *Elimina Movimento*, le altre voci sono raggruppate nei sottomenu *Analizza*, *Prezzi*, *Separa e unisci* e *Altre modifiche*. Un sottomenu senza voci utilizzabili è grigio, e le voci che non servono nel punto in cui si apre il menu non compaiono più.

- **Menu del tasto destro anche nelle altre finestre**: lo stesso menu si apre ora nella finestra del LiFo, nei movimenti di un rimborso in *Fallimenti piattaforme*, nel dettaglio del movimento e nella classificazione, e il doppio clic su un movimento apre il suo dettaglio. Dopo una modifica la finestra si aggiorna da sola, e dove una modifica non è prudente le voci di modifica non ci sono.

- **Più documenti su un movimento, e file di dettaglio Binance fra i documenti di origine**: un movimento può essere collegato, oltre al file da cui nasce, ad altri documenti che lo spiegano. I file di dettaglio di Dual Investment e Auto-Invest si conservano ora fra i documenti, e la gestione documenti ha la nuova colonna *Collegati*. Eliminando un documento solo collegato i movimenti restano.

**Correzione di bug**

- **Importazione dall'app Crypto.com, acquisti ricorrenti, reward del lockup CRO e delisting dal basket**: gli acquisti ricorrenti (*Recurring Buy*) degli export recenti diventano acquisti come gli altri, invece di lasciare euro in più e cripto mancanti. Entrano anche le reward del lockup CRO dei titolari di carta e il delisting di un token dal Crypto Basket. Reimportando un file già letto si aggiungono solo i movimenti mancanti.

- **Importazione da CSV generico, numeri con la virgola decimale**: un numero come `12,5` scritto senza virgolette in un CSV separato da virgole entrava con la quantità sbagliata, e uno come `1.234,56` faceva sparire la riga. Ora queste righe finiscono fra le scartate, con il motivo che spiega il problema.

- **Importazione, lentezza con molte righe scartate**: un file grande letto con la configurazione sbagliata, in cui ogni riga viene scartata, teneva fermo l'import a lungo. Ora il tempo cresce in proporzione alle righe: 40.000 righe scartate passano da 13 secondi a meno di mezzo.

- **Binance dalle API, trade spot più vecchi di due anni**: Binance restituisce via API solo i trade spot degli ultimi due anni circa, e prima i più vecchi si perdevano senza avviso. Ora a fine scaricamento il programma segnala la data da cui mancano, e per il periodo precedente gli scambi vanno importati dal CSV della cronologia delle transazioni.

- **Binance dalle API, pagamenti Binance Pay**: dei pagamenti Binance Pay si importavano solo i "Tax Payment", gli altri lasciavano sbagliata la giacenza. Ora entrano come depositi e prelievi di cripto da classificare. Binance li restituisce solo per gli ultimi 18 mesi, e se lo scaricamento parte da prima l'avviso dice da quando mancano.

## Versione 1.0.66.01

*Pubblicata il 2 novembre 2026*

**Nuove implementazioni**

- **Microsaldi in giallo in Giacenze a data**: la nuova spunta *Evidenzia microsaldi* colora in giallo le quantità minime, di solito residui e non giacenze vere. Chiede le soglie in euro e in quantità, non colora i saldi confermati dalle API e non cambia nessun calcolo.

- **RT e Analisi P&L, dettagli per gruppo wallet**: nuova scheda *Dettagli x Gruppo Wallet* con vendite, costi, plusvalenze e rimanenze di ogni gruppo. Con il LiFo globale i totali dell'anno non cambiano: il realizzato va al gruppo del wallet del movimento, rimanenze e latente sono ripartite in proporzione alla quantità del gruppo. Nell'Excel T/RT c'è il foglio *Gruppi wallet* e l'alias del gruppo, e *Movimenti rilevanti* mostra gruppo e alias.

- **Filtri di colonna, pulsante Seleziona filtrati**: dopo una ricerca nel popup di filtro spunta tutte e sole le voci che compaiono nell'elenco.

**Correzione di bug**

- **Importazione da Coinbase, addebiti (Debit)**: le righe "Debit" non vengono più scartate come causale sconosciuta, diventano prelievi di cripto da classificare a mano.

- **Importazione da CSV generico, riga di testa in più**: una riga di testa in più senza cifre non compare più fra le scartate come «DATA NON PARSABILE».

- **Movimenti senza prezzo e LiFo mancante, errori fuori periodo**: un prezzo scelto dalla tabella dei prezzi, anche zero, ora toglie il movimento dall'errore. Il dialogo *Errori* dice quanti movimenti stanno fuori dal periodo e propone di allargare le date per vederli.

- **Dettagli x Tipologia, ordinamento delle colonne numeriche**: nell'elenco dei movimenti quantità, corrispettivo, costo di carico e plusvalenza si ordinano ora per valore e non come testo.

## Versione 1.0.65.18

*Pubblicata il 1° novembre 2026*

**Nuove implementazioni**

- **Ethereum senza ApiKey Etherscan (in prova)**: se nelle opzioni non c'è nessuna chiave Etherscan, i wallet su Ethereum si scaricano ora dai nodi pubblici della rete, come già per Base, e non serve più creare un account. Chi ha già la chiave resta su Etherscan. Un token ricevuto senza fare nulla e mai spostato si recupera con la ricerca di token indicati.

- **ether.fi Cash, riscatti in due tempi e swap verso altre catene (in prova)**: il riscatto di quote Midas e il prelievo dalla coda di EtherFi Liquid, che pagano dopo ore o giorni, si uniscono da soli in uno scambio fra le due monete, grazie al numero di richiesta che richiesta e pagamento hanno in comune. Uno swap verso un'altra catena esce come prelievo, e si abbina all'entrata se si inserisce come wallet su Ethereum il TradingSafe di ether.fi.

- **Giacenze a data, costo medio netto**: le cinque colonne dei costi netti non sono più nella tabella. Il pulsante *Costi netti*, attivo solo con il wallet *Tutti*, apre un dialogo con una riga per token, compresi quelli a giacenza zero, dove il risultato è il profitto o la perdita realizzati.

- **Emoji nei nomi dei token**: un token con un'emoji nel nome non compare più come un quadratino nelle tabelle, nelle etichette, nelle liste e nei messaggi.

**Correzione di bug**

- **Somme nelle intestazioni delle colonne**: in *Giacenze a Data* la somma ora compare anche sulla tabella principale. Non si sommano più quantità di token diversi né le quantità residue, la somma di quantità piccole non si arrotonda più a due decimali e la riga della somma non viene più tagliata nelle finestre con l'intestazione bassa.

## Versione 1.0.65.17

*Pubblicata il 31 ottobre 2026*

**Nuove implementazioni**

- **Fallimenti delle piattaforme (in prova)**: in fondo alla scheda *Fallimenti piattaforme* c'è ora la casella *Tratta i rimborsi come scambi ordinari fra cripto-attività*, spenta di default. Di default ogni rimborso è un realizzo, con la sua plusvalenza o minusvalenza. Con la casella spuntata il rimborso segue le regole di ogni altro scambio fra cripto-attività: il credito di un BTC rimborsato in ETH non genera plusvalenza e passa il costo di carico all'ETH, quello di una stablecoin E-Money rimborsato in ETH realizza, secondo il tipo della moneta che era depositata alla data del rimborso e le opzioni sugli scambi. Vale anche per i rimborsi già registrati. Il blocco, la restituzione in natura, i rimborsi oltre il credito e la chiusura non cambiano. Negli anni in cui c'è un rimborso la scelta compare fra le opzioni stampate dei quadri RT e W/RW e nell'archivio delle dichiarazioni.

## Versione 1.0.65.16

*Pubblicata il 31 ottobre 2026*

**Nuove implementazioni**

- **Giacenze a data, costo medio netto**: spuntando la casella *Mostra costi netti* sotto la tabella compaiono cinque colonne, nascoste di default: *Costo totale*, *Vendite*, *Costo medio netto*, *Profitti/Perdite totali* e le *Note*. Il costo medio netto è (speso - incassato) diviso la quantità posseduta, come nella scheda *My Portfolio* di CoinGecko, e può scendere sotto zero. Non è il costo di carico LIFO e non entra nelle dichiarazioni. Il calcolo vale per tutti i wallet insieme e per simbolo e tipo del token. Un movimento senza valore in euro lascia vuote le colonne e le note lo segnalano.

- **Giacenze a data, manuale e pulsante Guida**: la scheda ha ora il pulsante *Guida...*, sopra il dettaglio dei movimenti, che apre un manuale completo con screenshot su dati inventati. Spiega la tabella, il costo di carico, il dettaglio dei movimenti, il grafico, la lettura di un solo wallet, *Sistema Qta Residua*, i token SCAM e il confronto con blockchain ed exchange. Le colonne dei costi netti hanno un manuale a parte, richiamato dal primo.

## Versione 1.0.65.15

*Pubblicata il 29 ottobre 2026*

**Nuove implementazioni**

- **Fallimenti delle piattaforme (in prova)**: nuova scheda *Analisi Crypto – Fallimenti piattaforme* per chi aveva monete su una piattaforma fallita, come Celsius o FTX. Alla data della domanda di fallimento le monete, e gli euro, diventano un credito che conserva il costo di carico, e ogni rimborso registrato è uno scambio dal credito alle monete ricevute, con la sua plusvalenza o minusvalenza. Ci sono anche la chiusura della procedura, l'annullamento dell'ultima operazione, la scelta del valore del credito nel quadro W/RW e una guida passo per passo con gli esempi di Celsius, FTX e Voyager.

- **Importazione da Exodus (in prova)**: nella finestra *Importazioni* c'è ora la voce *Exodus – Transazioni*, per l'export CSV delle transazioni del wallet Exodus. Depositi e prelievi diventano trasferimenti da classificare, e le ricompense di partecipazione di Algorand diventano premi.

- **Giacenze a data, tutte le colonne dei movimenti nel dettaglio**: nel dettaglio dei movimenti di una moneta il pulsante *Colonne...* propone anche tutte le colonne della tabella dei movimenti, per esempio *Causale originale*, *Hash Transazione* o *Note*.

**Correzione di bug**

- **Avviso di movimento in ingresso mancante sulla moneta sbagliata**: con la tabella dei movimenti filtrata o ordinata, il suggerimento dell'icona poteva descrivere il movimento di un'altra riga. Ora descrive sempre quello della riga su cui si trova il mouse.

- **Quadro T/RT, "Dettagli x Tipologia", e dettagli del quadro W/RW più veloci**: dal secondo caricamento in poi queste tabelle impiegavano qualche secondo a riempirsi quando le righe erano migliaia. Ora si riempiono subito.

## Versione 1.0.65.14

*Pubblicata il 25 ottobre 2026*

**Nuove implementazioni**

- **Prova di una configurazione di importazione**: nella finestra *Importazioni* il pulsante *Prova configurazione* legge un file CSV con una configurazione JSON e mostra cosa produrrebbe senza importare nulla: i movimenti, cosa esce da ogni causale, il saldo di ogni moneta e le righe scartate con il motivo. Il resoconto si copia in testo semplice per incollarlo in un chatbot.

- **Configurazioni della community**: il pulsante *Configurazioni della community...* della finestra *Importazioni* apre il catalogo delle configurazioni condivise dagli utenti, e quelle scaricate compaiono nelle tendine con il prefisso *Community:*. Dopo una prova senza problemi si può proporre la propria, che diventa scaricabile solo dopo il controllo dell'autore del programma.

- **Configurazioni di importazione scritte con un'IA**: il manuale *Configurazione JSON per le importazioni personalizzate* spiega cosa dare a un assistente come ChatGPT o Claude per fargli scrivere una configurazione corretta. Le regole sono pubblicate anche come schema JSON per gli editor, e il manuale documenta ora tutte le opzioni.

- **Tipi di movimento non riconosciuti nelle configurazioni**: se una configurazione di importazione assegna a una causale un tipo che il programma non conosce, per esempio `reward` in minuscolo, il resoconto dell'importazione lo segnala. Prima quelle righe venivano importate in silenzio come movimenti generici.

**Correzione di bug**

- **Equivalenze dei prezzi valide per tutti gli anni**: le monete prezzate come un'altra sugli exchange (WETH come ETH, USDC.e come USDC) usano l'equivalenza in tutti gli anni, e la casella *Prezzi dagli exchange anche per gli anni già dichiarati* non c'è più: un prezzo inserito a mano ha sempre la precedenza. Con la casella attiva, com'era sulle installazioni nuove, MATIC restava senza prezzo a fine 2022 e fine 2023: ora prima del 4 settembre 2024 MATIC si prezza come MATIC. Per chi aveva la casella spenta i valori degli anni passati nel quadro W/RW, ricalcolati, possono cambiare: di solito di pochi centesimi, ma una moneta che prima restava senza prezzo ora prende il suo valore intero.

## Versione 1.0.65.13

*Pubblicata il 25 ottobre 2026*

**Nuove implementazioni**

- **Una ricompensa riportata a deposito da classificare**: *Cambia Tipologia Reward* ha la scelta *Deposito da classificare*, per una moneta che l'exchange registra come ricompensa ma non lo è, per esempio il BTTC ricevuto su Binance nella ridenominazione di BTT del gennaio 2022. Il movimento diventa un deposito da classificare con lo stesso valore, e si può abbinare come scambio differito al prelievo della vecchia moneta.

**Correzione di bug**

- **Cambia Tipologia Reward su più movimenti**: con più movimenti selezionati la tipologia veniva assegnata solo al primo. Ora vale per tutte le ricompense selezionate, e il rimborso di una ricompensa non perde più "RIMBORSO" nella descrizione.

- **Prezzi di MATIC ed ETH2**: dopo la migrazione a POL nessun exchange quota più MATIC, ed ETH2 di Coinbase non ha mai avuto quotazioni in euro o dollari, quindi il loro valore al 31/12 (per esempio a fine 2024) restava senza prezzo. Ora MATIC prende il prezzo di POL dal 4 settembre 2024 ed ETH2 quello di ETH. Un prezzo inserito a mano resta valido e ha la precedenza.

## Versione 1.0.65.12

*Pubblicata il 24 ottobre 2026*

**Nuove implementazioni**

- **Wallet Algorand (in prova)**: in *Gestione Wallet* c'è la rete *Algorand (ALGO)*. I movimenti si scaricano dall'indexer pubblico di Nodely, senza ApiKey, compresi gli swap su Tinyman e Pact e le ricompense di partecipazione.

- **Wallet XRP Ledger (in prova)**: in *Gestione Wallet* c'è la rete *Ripple (XRP)*, letta da un nodo pubblico di Ripple con tutta la storia, senza ApiKey: XRP, token, NFT, ordini sul DEX e AMM.

- **Wallet Tron (in prova)**: in *Gestione Wallet* c'è la rete *Tron (TRX)*, letta da TronGrid e TronScan senza ApiKey: TRX, token TRC20 e TRC10, commissioni e ricompense di voto. I token che TronScan riconosce come truffa arrivano già marcati SCAM.

- **Conti ether.fi Cash (in prova)**: in *Gestione Wallet* c'è la voce *ether.fi Cash (OP)* per il conto ether.fi. I movimenti si leggono dagli eventi di ether.fi su Optimism: ricariche, scambi fatti dall'app, spese con la carta, interessi. Le ricariche da un proprio wallet si abbinano da sole al prelievo da cui partono.

- **Prezzi DefiLlama su Optimism**: su Optimism vale anche un prezzo DefiLlama con affidabilità esattamente 0,9, per esempio quello di liquidRWA di ether.fi.

- **Token truffa marcati SCAM all'importazione dei wallet DeFi**: scaricando un wallet letto da un explorer, i token che sono truffe con certezza arrivano già marcati SCAM. Sono i finti trasferimenti in uscita di un token mai entrato nel wallet, i simboli che imitano una moneta nota con lettere di altri alfabeti e i nomi con un link. Il messaggio di fine importazione li elenca. Si tolgono da *Analisi Crypto – Gestione Token Scam – Rimuovi da SCAM*.

- **Novità delle versioni di prova**: da questa versione all'avvio di una beta si vedono solo le sue novità, come queste, e anche quelle delle beta saltate. Il pulsante *Tutte le novità della 1.0.66* mostra l'elenco completo della versione in preparazione.

- **Simboli in alfabeti che il font del programma non ha**: nelle tabelle questi nomi si leggono con i font del sistema invece di comparire come quadratini. Le emoji restano come prima.
