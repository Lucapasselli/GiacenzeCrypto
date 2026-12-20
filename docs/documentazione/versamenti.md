---
layout: default
title: Versamenti con il modello F24
---

# Versamenti con il modello F24

- [A cosa serve](#a-cosa-serve)
- [I cinque righi](#righi)
- [Da dove vengono gli importi](#importi)
- [Le soglie sotto cui non si versa](#soglie)
- [Scadenze](#scadenze)
- [Scrivere RT90](#rt90)
- [Scrivere i versamenti già fatti](#versamenti)
- [Come si legge il residuo](#stati)
- [Preparare il modello F24](#f24)
  - [I dati del contribuente](#dati-contribuente)
  - [La maggiorazione dello 0,40%](#maggiorazione)
  - [Il ravvedimento](#ravvedimento)
- [Cosa la scheda non fa](#limiti)
- [Le fonti](#fonti)

## A cosa serve {#a-cosa-serve}

Le imposte sulle cripto-attività di una persona fisica si pagano con il modello F24, con codici tributo propri. La scheda **Versamenti**, dentro *Dichiarazioni*, mostra per un anno d'imposta quali righi servono, quanto risulta dovuto, quanto hai già versato e quanto resta.

È una scheda informativa. Non scrive nulla nelle dichiarazioni archiviate, nei movimenti o nei calcoli. Il pulsante **Prepara l'F24** crea il PDF del modello con i righi da versare, [come spiegato più sotto](#f24).

Per capire prima come funzionano i righi, i crediti, la compensazione e il modello F24, con esempi e casi studio, c'è la [Guida ai righi, ai crediti e al modello F24](guida-righi-crediti-f24.html).

## I cinque righi {#righi}

| Codice | Che cosa è | Anno di riferimento | Campo rateazione | Scadenza ordinaria |
|---|---|---|---|---|
| 1715 | Saldo dell'imposta sostitutiva sulle plusvalenze (rigo RT90, riportato in RX21) | l'anno d'imposta | non si compila | 30 giugno dell'anno dopo |
| 1100 | Saldo dell'imposta sostitutiva sui redditi finanziari, per esempio i derivati (rigo RT74, riportato in RX20) | l'anno d'imposta | `0101` se si paga in un'unica soluzione | 30 giugno dell'anno dopo |
| 1727 | Saldo dell'imposta sulle cripto-attività, il bollo (RW8 colonna 5, riportato in RX27) | l'anno d'imposta | `0101` se si paga in un'unica soluzione | 30 giugno dell'anno dopo |
| 1728 | Primo acconto del bollo | l'anno dopo | `0101` se si paga in un'unica soluzione | 30 giugno dell'anno dopo |
| 1729 | Secondo o unico acconto del bollo | l'anno dopo | non si compila | 30 novembre dell'anno dopo |

I codici sono quelli delle Risoluzioni dell'Agenzia delle entrate 36/E del 2023 e 10/E del 2024, e per il 1100 delle istruzioni Redditi PF 2026 del quadro RT (appendice sui versamenti), che lo indicano per l'imposta sostitutiva sulle plusvalenze dichiarate nel quadro RT. Il campo rateazione del 1715 non è indicato da nessuna fonte, per questo la scheda lo lascia vuoto. Per il 1100 la tabella dei codici tributo dell'Agenzia prevede il formato numero della rata e numero delle rate, e la scheda propone `0101` per un versamento in un'unica soluzione, come per il bollo.

Gli importi si espongono nella sezione *Erario*, nella colonna degli importi a debito versati, con l'anno di riferimento nel formato AAAA.

## Da dove vengono gli importi {#importi}

- **Bollo (1727, 1728, 1729)**: dal totale *IC dovuta complessiva* del W/RW archiviato per quell'anno. È la somma dei righi arrotondati all'unità di euro, la stessa che compare nel PDF, e corrisponde a RW8 colonna 1. Il saldo segue le istruzioni di RW8, colonna 1 meno colonna 2 più colonna 3 meno colonna 4, dove la colonna 4 sono gli acconti dell'anno che hai scritto nella scheda e le colonne 2 e 3 le scrivi tu (vedi [le colonne 2 e 3 di RW8](#rw8)). Un risultato positivo è la colonna 5 da versare a saldo, uno negativo è il credito della colonna 6. Il programma non conosce eventuali crediti per imposte pagate all'estero, quindi il totale è quello del programma.
- **Acconti (1728 e 1729)**: sono il 100% di RW8 colonna 1 dell'anno prima, come per l'imposta del valore degli immobili e delle attività finanziarie all'estero. Le istruzioni ufficiali rinviano per il bollo cripto alle regole dell'Irpef su acconto e saldo. La base dell'acconto per il bollo cripto resta da riscontrare su una fonte ufficiale: la indicano le istruzioni per l'IVAFE e alcune fonti professionali, ma non una norma o una risoluzione dedicate.
- **Imposta sostitutiva sulle plusvalenze (1715)**: la scrivi tu, copiandola dal rigo RT90 della dichiarazione presentata. Dipende da minusvalenze degli anni prima (RT43 e RT44) e da un'eccedenza d'imposta precedente (RT45): la scheda [Riporti](riporti.html) le tiene e può calcolare RT90, che da lì puoi scrivere qui.

- **Imposta sostitutiva sui redditi finanziari (1100)**: la scrivi tu, copiandola dal rigo RT74. La scheda [Riporti](riporti.html#finanziari) la calcola per il 2024 e il 2025 e il pulsante *Scrivi RT74 in Versamenti* la porta qui. Finché non è scritta la riga conta zero e non compare fra quelle escluse dal modello F24, perché chi non ha redditi finanziari non ha niente da versare.

Per ogni famiglia di dichiarazione si usa la definitiva dell'anno, se c'è, altrimenti la più recente archiviata. Sopra la tabella la scheda dice quale ha usato.

## Le soglie sotto cui non si versa {#soglie}

- **Bollo a saldo**: non si versa se RW8 colonna 5 non supera 12 euro.
- **Imposta sostitutiva sulle plusvalenze**: le istruzioni non danno questa soglia, vale solo l'importo minimo di 1,03 euro per ogni rigo del modello F24.
- **Imposta sostitutiva sui redditi finanziari**: come per l'RT90, vale solo l'importo minimo di 1,03 euro per ogni rigo del modello F24. Il versamento ha le stesse modalità e gli stessi termini del saldo delle imposte sui redditi, quindi anche la proroga di 30 giorni con la maggiorazione dello 0,40%.
- **Acconto del bollo**: non è dovuto se RW8 colonna 1 dell'anno prima, in unità di euro, è sotto 52 euro. Sotto 257,52 euro si versa in una sola rata con il codice 1729. Le fonti ufficiali non dicono in modo esplicito quale codice usa l'acconto unico, e il 1729 è una lettura (vedi la [guida ai righi](guida-righi-crediti-f24.html#saldo-acconti)). Da 257,52 euro in poi il 40% si versa con il codice 1728 e il resto, il 60%, con il 1729. Il 40% e il 60% si calcolano al centesimo.
- **Residuo sotto 1,03 euro**: la scheda lo segna *Da definire*, perché un rigo F24 non può essere inferiore.

## Scadenze {#scadenze}

La scheda mostra la scadenza ordinaria, cioè il 30 giugno per il saldo e il primo acconto e il 30 novembre per il secondo o unico acconto. Se cade di sabato o di domenica, slitta al lunedì.

Chi sceglie di versare entro il 30 luglio applica sul saldo e sul primo acconto la maggiorazione dello 0,40%, che *Prepara l'F24* calcola. Oltre il 30 luglio si calcola il ravvedimento.

## Scrivere RT90 {#rt90}

Scrivi nel campo *RT90 dichiarato* l'importo del rigo RT90 della dichiarazione presentata, in euro interi, e premi **Salva RT90**. Vuoto lo cancella.

La scheda [Riporti](riporti.html#rt90) calcola l'RT90 con le minusvalenze e l'eccedenza d'imposta che hai scritto, e il pulsante *Scrivi RT90 in Versamenti* lo porta qui: lo puoi correggere.

Finché non lo scrivi la riga del 1715 resta *Da definire*. Solo per il 2025 la nota mostra una stima sul risultato del T/RT archiviato, al 26%, e dice che non comprende le minusvalenze degli anni prima, l'eccedenza d'imposta e i redditi da derivati. Per gli altri anni la stima non c'è, perché nel 2023 e nel 2024 valevano soglie e condizioni diverse.

## Le colonne 2 e 3 di RW8 {#rw8}

Due colonne del rigo RW8 il programma non le può conoscere, e le scrivi tu sopra la tabella, in euro interi, con **Salva RW8** (un campo vuoto cancella il valore):

- **Colonna 2**, l'eccedenza della dichiarazione precedente: l'eventuale credito del bollo che risulta dalla dichiarazione dell'anno prima. Si toglie dal saldo.
- **Colonna 3**, l'eccedenza compensata con il modello F24: quanta eccedenza hai già usato in compensazione. Si aggiunge al saldo, come dicono le istruzioni.

Quello che non scrivi conta zero, e la nota del rigo lo dice. Il credito che nasce da un anno, cioè la colonna 6 di RW8, il programma lo calcola e lo propone come colonna 2 dell'anno dopo: **Usa la proposta** lo scrive. La proposta ricalcola il bollo dell'anno prima con i suoi acconti e le sue colonne 2 e 3, e dice se quel W/RW è una dichiarazione definitiva o una bozza. Se manca il W/RW archiviato dell'anno prima, la colonna 2 va scritta a mano.

**Usa la proposta** apre una finestra con il credito dell'anno prima e un campo: quanto di quel credito hai chiesto a rimborso nel rigo RX27, colonna 4. La colonna 2 che si scrive è il credito meno quella parte, perché un credito rimborsato non si riporta. Zero vuol dire che non hai chiesto niente, e il campo parte da zero. Il rimborso non può essere negativo, non può superare il credito e, se c'è, non può essere inferiore a 12 euro. Le istruzioni per il credito dell'imposta sostitutiva sulle plusvalenze (RT112) dicono esplicitamente che entra solo la colonna 5 del rigo RX21, mentre quelle di RW8 colonna 2 dicono solo «dichiarazione precedente»: il programma toglie il rimborso per analogia e la finestra lo dice.

La parte compensata con il modello F24 non si toglie dalla colonna 2: è quella della colonna 3, che scrivi tu. La compensazione in sé non si prepara, perché il modello F24 della scheda contiene solo versamenti.

### Le domande dell'archiviazione del W/RW {#guida-rw}

Quando archivi un W/RW, e per l'anno la colonna 2 non è ancora scritta, se l'anno prima ha lasciato un credito il programma lo chiede prima di archiviare, con la stessa finestra: quanto di quel credito è stato chiesto a rimborso in RX27 colonna 4. Sotto il campo mostra la colonna 2 che ne risulta. La risposta si scrive, insieme alla colonna 2, solo dopo che l'archiviazione è riuscita e non cambia i valori della dichiarazione. *Continua senza salvare* non scrive niente e con il campo vuoto la risposta resta rimandata. Una risposta data, anche zero, non si richiede più. Se l'anno prima non ha lasciato un credito, o manca il suo W/RW archiviato, non compare niente.

## Scrivere i versamenti già fatti {#versamenti}

Con **Aggiungi un versamento** scrivi un pagamento già fatto: il codice tributo, l'anno di riferimento, la data, l'importo e, se vuoi, una nota e la quietanza. Il codice propone da solo l'anno di riferimento e la data della scadenza.

Ogni riga della scheda toglie dal dovuto i versamenti con il suo codice e il suo anno di riferimento. Gli acconti del bollo versati nell'anno si tolgono anche dal saldo del bollo di quell'anno, come fa RW8 colonna 4.

La quietanza è un file che si conserva tra i documenti, con tutto ciò che ne consegue: sta nei backup così com'è. *Elimina* toglie il versamento ma lascia la quietanza nei documenti, dove si può togliere dalla *Gestione Documentale*.

I versamenti e l'importo RT90 sono dati del profilo aperto e sono inclusi nei backup insieme ai movimenti.

## Come si legge il residuo {#stati}

| Stato | Significato |
|---|---|
| Da versare | C'è un residuo e la scadenza ordinaria non è passata |
| Da versare con la maggiorazione dello 0,40% | La scadenza ordinaria è passata ma si è ancora nei trenta giorni di proroga del saldo e del primo acconto |
| Residuo oltre la scadenza | C'è un residuo e anche l'eventuale proroga è passata. Il ravvedimento si calcola da *Prepara l'F24* |
| Versato | I versamenti coprono l'importo dovuto |
| Versato in più | I versamenti superano il dovuto. L'eccedenza non è compensata con nulla |
| Non dovuto | Nulla da versare per quella riga, la nota dice perché |
| Da definire | Manca un dato, per esempio il W/RW archiviato o RT90, oppure il residuo è sotto il minimo del rigo |

## Preparare il modello F24 {#f24}

Il pulsante **Prepara l'F24** crea il PDF del modello F24 ordinario, stampato sopra il modulo ufficiale dell'Agenzia delle entrate. Il modulo è il file `F24_Ordinario.pdf` della cartella *Immagini*, scaricato così com'è dalla pagina «F24, modello e istruzioni» del sito dell'Agenzia. Il programma lo usa solo se è identico all'originale, perché le posizioni dei campi sono misurate su quel file.

Nel dialogo scegli il **giorno in cui versi**. Il modello dipende da quel giorno:

- **Entro la scadenza ordinaria** il modello porta i soli tributi, uno per scadenza: uno con i righi del 30 giugno e uno con il 1729 del 30 novembre.
- **Entro il trentesimo giorno dopo la scadenza**, per il saldo e il primo acconto (non per il secondo acconto di novembre), si versa **maggiorando la somma dello 0,40%**, come spiegato sotto. Non è un versamento tardivo e non c'è sanzione.
- **Dopo**, il rigo si regolarizza con il ravvedimento, descritto sotto. Il modello porta il tributo, la sanzione ridotta e gli interessi, e riguarda un solo anno di riferimento: i righi con un anno diverso stanno in modelli separati.

Sul modulo si stampano solo i dati del contribuente e i righi della sezione *Erario* con codice tributo, rateazione, anno di riferimento e importo a debito, più il totale e il saldo. Non c'è nessuna scritta aggiunta, perché una banca può rifiutare una delega che non sembri quella standard. Le tre copie del modulo (banca, contribuente e ente) sono compilate allo stesso modo. Il PDF si salva dove scegli e non entra nell'archivio delle dichiarazioni.

### I dati del contribuente {#dati-contribuente}

Codice fiscale, cognome e nome si propongono dal profilo aperto e si possono correggere nel dialogo senza salvarli. La data e il luogo di nascita, il sesso e il domicilio fiscale vengono dal profilo: si scrivono in *Opzioni*, *Profili*, *Modifica*. Quello che manca resta in bianco sul modulo, da scrivere a mano, e il dialogo dice cosa manca.

Questi dati stanno nel registro dei profili, come il codice fiscale. Non entrano nei backup, non vanno nelle dichiarazioni archiviate e il programma non li scrive nel log né nei metadati del PDF.

### La maggiorazione dello 0,40% {#maggiorazione}

Il saldo e il primo acconto si possono versare entro il trentesimo giorno dopo la scadenza ordinaria, quindi di norma entro il 30 luglio, **maggiorando le somme da versare dello 0,40%** a titolo di interesse corrispettivo (art. 17, comma 2, del DPR 435/2001). Il termine, se cade di sabato o di domenica, passa al lunedì.

Il programma la applica nel modello: una somma di 500,00 euro diventa 502,00 euro, arrotondata al centesimo. La maggiorazione è parte del tributo e si versa insieme a questo, **nello stesso rigo e con lo stesso codice tributo**, senza un codice a parte (Circolare 27/E del 2013 dell'Agenzia delle entrate). Se la somma versata è inferiore a quella maggiorata il versamento risulta insufficiente e non solo tardivo.

La proroga vale per il saldo dell'imposta sostitutiva sulle plusvalenze (1715), il saldo del bollo (1727) e il primo acconto (1728). Per il 1715 le istruzioni dicono che «tutti i versamenti a saldo che risultano dalla dichiarazione» si possono fare entro il 30 luglio con la maggiorazione, senza citare il rigo RT90 in modo esplicito. Non vale per il secondo acconto di novembre.

### Il ravvedimento {#ravvedimento}

Se versi dopo il termine, il programma calcola il ravvedimento operoso del tributo non versato. Per il saldo e il primo acconto il termine è quello con la maggiorazione (di norma il 30 luglio): **il ritardo si conta da quel giorno e sanzione e interessi si calcolano sulla somma già maggiorata dello 0,40%**, che resta nel rigo del tributo (Circolare 27/E del 2013). Per il secondo acconto il ritardo parte dal 30 novembre e non c'è maggiorazione. Vale solo se la violazione non è già stata constatata e non sono iniziati controlli. La sanzione piena è il 25% dell'imposta non versata, e la sanzione ridotta si calcola così:

| Giorni di ritardo | Sanzione sull'imposta |
|---|---|
| da 1 a 14 | 0,083% per ogni giorno di ritardo |
| da 15 a 30 | 1,25% |
| da 31 a 90 | 1,39% |
| da 91 a un anno | 3,125% |
| oltre un anno | 3,57% |

Sono le percentuali della scheda sul ravvedimento del sito dell'Agenzia delle entrate, che applica un decimo, un nono, un ottavo e un settimo della sanzione prevista. Per le violazioni precedenti al 1° settembre 2024 la sanzione piena era il 30% e le percentuali sono 0,1% al giorno, 1,5%, 1,67%, 3,75%, 4,29% da uno a due anni e 5% oltre.

Gli **interessi** sono al tasso legale annuo: imposta per tasso per giorni di ritardo diviso 36.500, con il tasso di ogni anno (1,6% nel 2026, 3,4% dal 2027). I giorni si contano dal giorno dopo la scadenza a quello del versamento. Il programma conosce i tassi fino al 2027, per un ritardo che arriva oltre non calcola gli interessi e lo dice.

Sanzione e interessi si versano con due righi in più nel modello, con l'anno d'imposta del tributo e senza rateazione:

- **8945**, sanzione per ravvedimento delle «altre imposte sui redditi e altre imposte sostitutive».
- **1945**, interessi per ravvedimento delle «altre imposte sui redditi e altre imposte sostitutive».

Sono i codici della tabella ufficiale dell'Agenzia. Per l'imposta sostitutiva sulle plusvalenze (1715) e per quella sui redditi finanziari (1100) la denominazione calza, ma nessuna fonte ufficiale abbina espressamente quei codici al 1100. Per il bollo sulle cripto-attività non c'è un codice dedicato: la Circolare 30/E del 2023 applica al bollo le disposizioni delle imposte sui redditi anche per le sanzioni, ma l'abbinamento a questi codici non è confermato da una fonte ufficiale.

**Sanzione o interessi sotto 1,03 euro.** Un rigo del modello F24 non può essere inferiore a 1,03 euro e nessuna fonte ufficiale dice come trattare una sanzione o degli interessi più piccoli, per esempio gli interessi di pochi giorni su un importo contenuto. Di norma il programma non prepara il modello e ne spiega il motivo. La casella **Scrivi anche sanzione e interessi sotto 1,03 euro** scrive comunque l'importo calcolato, che è la prassi più citata ma non è confermata.

Dal 1° gennaio 2027 le norme sulle sanzioni passano nel testo unico delle sanzioni tributarie (d.lgs. 173/2024) con gli stessi contenuti per questo caso, quindi il calcolo non cambia.

## Cosa la scheda non fa {#limiti}

La scheda riguarda una persona fisica residente, fuori dall'impresa, in regime dichiarativo ordinario, per gli anni d'imposta dal 2023 al 2025. Non considera:

- le compensazioni con il modello F24: le colonne 2 e 3 di RW8 le scrivi tu, ma la scheda non prepara i righi a credito.
- il metodo previsionale per gli acconti.
- la rateazione.
- il ravvedimento dopo una constatazione, la sanzione unica, il cumulo e il ravvedimento parziale: si calcola solo il ravvedimento spontaneo di un tributo non versato.
- il prospetto 730-3 del modello 730. Con il 730 le imposte dei quadri T e W le calcola chi presta l'assistenza fiscale, che prepara anche l'F24, e il sostituto d'imposta non le trattiene in busta paga (vedi la [guida ai righi](guida-righi-crediti-f24.html#730)).
- l'IVAFE dei conti in valuta e dei righi con codice 9.
- l'imposta sui redditi finanziari che non scrivi tu: RT74 lo calcola la scheda Riporti per il 2024 e il 2025, senza RT5, RT14 e rideterminazione del valore.
- i soggetti che esercitano attività economiche con ISA.

Il programma non dà consigli fiscali. Prima di un versamento conviene riscontrare gli importi con un professionista.

## Le fonti {#fonti}

Le regole sono state verificate sui documenti ufficiali della cartella *Normativa*:

- Risoluzione 36/E del 26 giugno 2023 e Risoluzione 10/E del 6 febbraio 2024, per i codici tributo e la compilazione.
- Circolare 30/E del 27 ottobre 2023, per il rinvio alle regole dell'Irpef su acconto e saldo.
- Istruzioni Redditi Persone fisiche 2026, fascicoli 1 e 2, per le soglie, le scadenze, i righi RX21 e RX27 e la regola degli importi in unità di euro.
- Scheda ufficiale dei codici tributo 1727, 1728 e 1729 sul sito dell'Agenzia delle entrate, per il campo rateazione.
- Il modulo F24 ordinario, scaricato dalla pagina «F24, modello e istruzioni» del sito dell'Agenzia delle entrate.
- Articolo 17 del DPR 435/2001 su Normattiva, e Circolare 27/E del 2 agosto 2013 dell'Agenzia delle entrate, per la maggiorazione dello 0,40% e per il ravvedimento che parte dal termine con la maggiorazione.
- Articolo 13 del d.lgs. 471/1997 e articolo 13 del d.lgs. 472/1997 nel testo vigente su Normattiva, e gli articoli 38 e 14 del testo unico delle sanzioni tributarie (d.lgs. 173/2024) che li sostituiscono dal 2027.
- Pagina «Ravvedimento, come regolarizzare» del sito dell'Agenzia delle entrate, per le percentuali, la formula degli interessi e i tassi legali.
- Tabella dei codici tributo erariali e regionali dell'Agenzia delle entrate (aggiornata al 24/11/2026), per i codici 8945, 1945 e 1100.
- Istruzioni Redditi Persone fisiche 2026, fascicolo 2, quadro RT e appendice sui versamenti, per il codice 1100 e i termini dei versamenti dell'imposta sostitutiva sulle plusvalenze.

L'idea della scheda nasce da quella che lo sviluppatore di Tax Rebirth, un fork di Giacenze Crypto con licenza MIT, ha reso disponibile.
