---
layout: default
title: Guida ai righi, ai crediti e al modello F24
---

# Guida ai righi, ai crediti e al modello F24

- [A cosa serve questa guida](#a-cosa-serve)
- [Parte 1, i concetti](#parte-1)
  - [Le tre imposte](#imposte)
  - [Debito, credito e perdita](#debito-credito)
  - [Saldo, acconto e rata](#saldo-acconti)
  - [Il modello F24](#f24)
  - [La compensazione](#compensazione)
- [Parte 2, i righi](#parte-2)
  - [I righi, quadro per quadro](#righi)
  - [Da dove nascono debiti e crediti e dove vanno l'anno dopo](#origini)
- [Parte 3, i casi studio](#casi)
- [Parte 4, gestirli nel programma](#programma)
- [Parte 5, chi presenta il modello 730](#730)
- [Punti che le fonti non chiariscono](#aperti)
- [Glossario](#glossario)
- [Le fonti](#fonti)

## A cosa serve questa guida {#a-cosa-serve}

Il programma calcola le imposte sulle cripto-attività e tiene i dati che servono per versarle. Per usarlo bene conviene prima capire come funziona la catena dei righi, che cosa sono un debito, un credito e una compensazione, e quando serve il modello F24. Questa guida spiega prima i concetti e poi, nella parte 4, come si gestiscono nel programma. Le singole schede hanno il loro manuale: [Versamenti](versamenti.html) e [Riporti delle minusvalenze](riporti.html).

Tutti i numeri degli esempi sono inventati. I calcoli sono stati controllati con le funzioni del programma dove esistono, e a mano per il resto.

**Che cosa è una regola e che cosa è una lettura.** Quando la guida dice «le istruzioni dicono» riporta un testo ufficiale. Quando una regola è una deduzione dal testo la guida scrive **Lettura** e la ritrovi nei [punti che le fonti non chiariscono](#aperti).

**Ambito.** La guida riguarda una persona fisica residente che presenta il modello Redditi Persone fisiche, in regime dichiarativo, per gli anni d'imposta dal 2023 al 2025. Gli esempi usano il 2025, con la dichiarazione presentata nel 2026. Dal 2026 l'imposta sulle plusvalenze ha due aliquote e i righi cambiano: il programma non li calcola e la guida non li tratta. Chi presenta il modello 730 usa i quadri T e W al posto di RT e RW: le imposte, i codici e le scadenze sono gli stessi, e le differenze sono nella [parte 5](#730). Restano fuori i contribuenti con partita IVA soggetti agli ISA e la rateazione.

**Non è consulenza fiscale.** La guida descrive come funzionano le regole ufficiali e come le applica il programma. Prima di un versamento o di una compensazione conviene riscontrare gli importi con un professionista.

## Parte 1, i concetti {#parte-1}

### Le tre imposte {#imposte}

Per le cripto-attività una persona fisica può trovarsi davanti a tre imposte diverse. Ognuna ha il suo calcolo, il suo rigo finale e il suo codice tributo.

| Imposta | Che cosa colpisce | Rigo finale | Poi nel riepilogo | Codice F24 |
|---|---|---|---|---|
| **Imposta sostitutiva sulle plusvalenze** | le plusvalenze cripto realizzate nell'anno, al netto delle minusvalenze riportate. Il 26% fino al 2025 | RT90 (RT39 nel 2023) | RX21 | 1715 |
| **Imposta sul valore delle cripto-attività** (il «bollo») | il valore posseduto, lo 0,2% annuo per un anno intero di detenzione | RW8 colonna 5 | RX27 | 1727 per il saldo, 1728 e 1729 per gli acconti |
| **Imposta sostitutiva sui redditi finanziari** | i derivati, che sono redditi diversi di natura finanziaria. Il 26% | RT74 | RX20 | 1100 |

La prima e la terza si calcolano nel quadro **RT** (plusvalenze). Il bollo si calcola nel quadro **RW** (le attività all'estero). Il quadro **RX** raccoglie alla fine il risultato di tutte le imposte della dichiarazione: per ognuna dice quanto è a debito, quanto è a credito e che cosa si intende fare del credito.

### Debito, credito e perdita {#debito-credito}

Tre parole che si confondono spesso e che nel programma stanno in posti diversi.

- **Debito.** L'imposta che la dichiarazione dice di versare. Si versa con il modello F24.
- **Credito.** Un importo d'imposta che hai già versato in più, oppure che non era dovuto. È denaro. Si può chiedere a rimborso, usare per diminuire un'imposta della stessa specie oppure usare in compensazione con il modello F24.
- **Perdita**, o minusvalenza. Un risultato negativo dell'anno. Non è denaro: si può togliere dalle plusvalenze degli anni dopo, per quattro anni, e così fa pagare meno imposta.

| | Minusvalenza | Credito d'imposta |
|---|---|---|
| **Che cosa è** | un risultato negativo | un'imposta già versata in più |
| **Dove nasce** | RT57 colonna 1 o RT105 colonna 5 | RX colonna 3, RT112 colonna 3, RW8 colonna 6 |
| **Come si usa** | riduce la plusvalenza su cui si calcola l'imposta (RT43) | riduce l'imposta (RT45, RW8 colonna 2), si compensa con il modello F24 o si chiede a rimborso |
| **Per quanto tempo** | quattro anni dopo quello di origine | di dichiarazione in dichiarazione, finché si usa |
| **Nel programma** | scheda [Riporti](riporti.html), elenco delle minusvalenze | scheda Riporti per RT45 e RT111, scheda Versamenti per RW8 colonna 2 e 3 |

Un credito nasce in quattro modi:

1. **Hai versato più del dovuto a saldo.** La parte in eccesso è una *eccedenza di versamento* e va in RX colonna 3.
2. **Gli acconti del bollo superano l'imposta dell'anno.** Il risultato negativo di RW8 va in colonna 6 e poi in RX27 colonna 2.
3. **Hai un'eccedenza dell'anno prima che non hai usato tutta.** In RT112 la colonna 3 è il credito residuo dopo RT45, e passa in RX21 colonna 2. Succede anche in un anno in perdita, quando non c'è imposta da coprire.
4. **Hai compensato più di quanto spettava e hai riversato la differenza.** Lo dicono le istruzioni di RX colonna 3. Il caso è raro e la guida non lo sviluppa.

### Saldo, acconto e rata {#saldo-acconti}

- Il **saldo** è l'imposta dell'anno che si versa dopo la fine dell'anno, entro il 30 giugno dell'anno dopo.
- L'**acconto** è un anticipo sull'imposta dell'anno che sta per finire. Per le plusvalenze cripto non c'è acconto. Per il bollo ci sono due acconti, uno al 30 giugno e uno al 30 novembre.
- La **rata** è una parte di un versamento che si sceglie di spezzare. Il programma non gestisce la rateazione.

**L'anno di riferimento** nel modello F24 è l'anno d'imposta a cui si riferisce il versamento. Il saldo del 2025 si versa nel 2026 con anno di riferimento 2025. L'acconto del 2026 si versa nel 2026 con anno di riferimento 2026.

L'**acconto del bollo** si calcola sull'imposta dell'anno prima, cioè su RW8 colonna 1, in tre fasce (vedi [Versamenti](versamenti.html#soglie)):

| RW8 colonna 1 dell'anno prima | Acconto |
|---|---|
| sotto 52 euro | non è dovuto |
| da 52 euro a 257,51 euro | un solo acconto, il 100%, al 30 novembre con il codice 1729 |
| da 257,52 euro in poi | il 40% al 30 giugno con il codice 1728 e il 60% al 30 novembre con il codice 1729 |

**Lettura.** La Risoluzione 10/E del 2024 chiama il 1728 «Acconto I rata» e il 1729 «Acconto II rata», e non dice quale codice usa l'acconto versato in una sola volta. La guida e il programma usano il 1729, per due motivi:

- le istruzioni di RW8 dicono che il bollo si versa con le stesse modalità dell'Irpef, anche per l'acconto, e l'acconto unico dell'Irpef si versa al 30 novembre, la scadenza della seconda rata
- per l'Irpef il codice della seconda rata, il 4034, si chiama «Acconto seconda rata o unica soluzione»

La Risoluzione 10/E usa le parole «unica soluzione» anche per il 1728 e il 1727, con il campo rateazione `0101`. Lì vuol dire un versamento senza rate mensili, non un solo acconto al posto di due. Chi legge quella frase può concludere che l'acconto unico va con il 1728: è l'origine probabile delle fonti che lo dicono.

### Il modello F24 {#f24}

Il modello F24 è la delega di pagamento unica. Serve per versare le imposte e, nello stesso modello, per usare dei crediti in compensazione. Le istruzioni dicono che tutti i contribuenti usano l'F24 per pagare le imposte.

**Come si legge la sezione Erario.** Ogni rigo ha cinque campi che interessano:

| Campo | Che cosa contiene |
|---|---|
| **Codice tributo** | l'imposta che si versa, per esempio 1715 |
| **Rateazione, regione, provincia o mese di riferimento** | `0101` per un versamento in unica soluzione dove richiesto, `NNRR` se si rateizza. Per 1715 e 1729 non si compila |
| **Anno di riferimento** | l'anno d'imposta nel formato AAAA |
| **Importi a debito versati** | la somma che si paga |
| **Importi a credito compensati** | la somma di un credito che si usa per pagare |

Su ogni rigo può comparire **un solo importo**, a debito oppure a credito. In fondo alla sezione il *Totale A* somma i debiti, il *Totale B* somma i crediti e il *Saldo* è la differenza. Si paga il saldo.

**Le regole di compilazione**, tutte dalle istruzioni del modello Redditi 2026:

- Le imposte che risultano dalla dichiarazione si versano arrotondate **all'unità di euro**, come sono scritte nella dichiarazione. Quello che si elabora dopo, come una rata, si arrotonda al centesimo.
- L'importo minimo di un rigo è **1,03 euro**.
- L'imposta sul valore delle cripto-attività **non si versa se RW8 colonna 5 non supera 12 euro**. Per Irpef e addizionali valgono 12 euro anche per la compensazione.
- Gli importi si scrivono sempre con due decimali, anche se sono zero.

**Le scadenze.** Il saldo e il primo acconto si versano entro il **30 giugno**. Il secondo acconto del bollo si versa entro il **30 novembre**. Se la data cade di sabato, di domenica o in un giorno festivo slitta al primo giorno feriale dopo. Il saldo e il primo acconto si possono versare entro il trentesimo giorno dopo, di norma il **30 luglio**, **maggiorando la somma dello 0,40%** come interesse corrispettivo. Dopo si può regolarizzare con il [ravvedimento](versamenti.html#ravvedimento).

**Il canale.** Chi non ha partita IVA può versare con il modulo cartaceo o per via telematica. Se nel modello c'è anche solo una compensazione, le istruzioni dicono che il modello **va presentato solo per via telematica** con i servizi dell'Agenzia delle entrate, e che va presentato anche quando il saldo finale è zero.

**Quando serve fare un F24 e quando no:**

| Situazione | F24 |
|---|---|
| C'è un debito sopra il minimo (RT90, RT74, RW8 colonna 5, acconti del bollo) | sì, con il codice di quell'imposta |
| Il debito non supera 12 euro (bollo) o 1,03 euro (un rigo) | non si versa |
| Il debito è stato ridotto a zero da un credito della stessa imposta, esposto solo nella dichiarazione | non serve |
| Il debito è stato pagato in tutto o in parte con un credito in compensazione | sì, anche se il saldo è zero, e solo per via telematica |
| C'è un credito e nessun debito | non serve. Il credito si chiede a rimborso o si riporta |

### La compensazione {#compensazione}

Compensare vuol dire usare un credito per pagare un debito, invece di versare denaro. Le istruzioni distinguono tre usi di un credito che risulta dalla dichiarazione.

| Uso | Che cosa succede | Dove si vede |
|---|---|---|
| **In diminuzione della stessa imposta** | il credito riduce un debito dello stesso tipo, per esempio RT45 riduce RT89 | nei righi della dichiarazione. Le istruzioni dicono che si può esporre solo lì oppure anche nell'F24 |
| **In compensazione con il modello F24** | il credito paga un debito di un'altra imposta, di una ritenuta o di un contributo | nell'F24, nella colonna degli importi a credito compensati |
| **A rimborso** | l'Agenzia restituisce la somma | RX colonna 4 |

È consentito dividere un credito fra queste tre strade. Le istruzioni non obbligano a usare il credito prima di tutto per i debiti che risultano dalla stessa dichiarazione: si può usare anche per altre imposte.

**Il quadro RX, sezione I**, ha cinque colonne per ogni imposta:

| Colonna | Contenuto |
|---|---|
| 1 | il debito che risulta dalla dichiarazione, per esempio RT90 per le plusvalenze |
| 2 | il credito che risulta dalla dichiarazione, per esempio RT112 colonna 3 |
| 3 | l'eccedenza di versamento a saldo, cioè quanto versato in più del dovuto |
| 4 | la parte del credito di cui si chiede il rimborso. Non può essere inferiore a 12 euro e non può essere la parte già usata in compensazione |
| 5 | la parte da usare in compensazione o in diminuzione della stessa imposta negli anni dopo. Si scrive **al lordo degli utilizzi già fatti** |

La somma delle colonne 2 e 3 si divide fra la 4 e la 5. Le righe che interessano le cripto sono RX20 (redditi finanziari, dal rigo RT111), **RX21** (plusvalenze, dal rigo RT112) e **RX27** (bollo, dal rigo RW8).

**Come si espone in F24.** Le istruzioni dedicano un'appendice, «Scelta della compensazione», con un esempio sull'Irpef. Con le stesse parole: se il credito è inferiore al debito, si versa la differenza e nella colonna degli importi a debito versati va il debito, mentre nella colonna degli importi a credito compensati va il credito. Se il credito supera il debito, la parte che avanza si può usare per altri debiti.

Un rigo a credito dell'Agenzia, per il codice 4001 (saldo Irpef), ha lo stesso aspetto di uno a debito, con l'importo nell'ultima colonna. L'esempio ufficiale usa rateazione `0101` e come anno di riferimento l'anno d'imposta a cui si riferisce il credito.

**Le condizioni per compensare**, dalle istruzioni del modello Redditi 2026:

- I crediti che risultano dalla dichiarazione si possono usare dal giorno dopo la chiusura del periodo d'imposta a cui la dichiarazione si riferisce, quindi di norma da gennaio. Servono due condizioni: saper fare i conteggi, e che il credito usato sia quello **effettivamente spettante** in base alle dichiarazioni presentate dopo.
- Sopra **5.000 euro annui** la compensazione si può fare dal decimo giorno dopo la presentazione della dichiarazione da cui il credito emerge, e serve il **visto di conformità**.
- Il limite dei crediti compensabili o rimborsabili in conto fiscale è di **2.000.000 euro** per anno solare. I crediti usati contro debiti della stessa imposta non contano per il limite.
- Un credito d'imposta di **12 euro o meno** sulle imposte sostitutive non si rimborsa. Per Irpef e addizionali, 12 euro o meno non si rimborsano né si compensano.
- Il modello F24 con compensazione **si presenta solo per via telematica** e anche se il saldo è zero.

**Che cosa dicono le fonti sul credito delle cripto.** Qui le fonti non coprono tutto:

| Credito | Che cosa dicono le fonti |
|---|---|
| **Bollo, codice 1727** | la Risoluzione 10/E del 2024 dice che il codice 1727 «è utilizzabile anche in corrispondenza degli importi a credito compensati» |
| **Plusvalenze, codice 1715** | la Risoluzione 36/E del 2023 e la scheda dell'Agenzia mostrano solo il debito, con la colonna dei crediti da non compilare. Nessuna fonte indica un codice per usare in compensazione il credito di RT112 |
| **Redditi finanziari, codice 1100** | le fonti consultate non indicano come esporre il credito di RT111 nella colonna dei crediti |
| **RT111 e RT112 nel quadro RT** | RT111 ha la colonna 2, «la parte dell'eccedenza compensata con il modello F24». RT112 ce l'ha solo nel modulo dell'anno d'imposta 2024 (Redditi PF 2025), in quello del 2025 non c'è più |

Per questo la guida non mostra un rigo F24 a credito per il 1715 e il 1100, e per il 1727 non mostra l'anno di riferimento del rigo a credito. È l'[elenco dei punti aperti](#aperti).

## Parte 2, i righi {#parte-2}

### I righi, quadro per quadro {#righi}

**Le plusvalenze cripto, anno 2025** (Redditi PF 2026, quadro RT, sezioni V-A e V-B):

| Rigo | Che cosa contiene | Quando si compila |
|---|---|---|
| RT41 colonne 3 e 4 | corrispettivi e costi delle cessioni dal 1° gennaio al 31 dicembre 2025 | se ci sono state cessioni |
| RT57 colonna 2 | la differenza fra corrispettivi e costi, se positiva | se il risultato è positivo |
| RT57 colonna 1 | la perdita, se il risultato è negativo | se il risultato è negativo. La perdita si riporta poi in RT105 colonna 5 |
| RT43 | le minusvalenze degli anni prima che si usano. Non supera RT88 | se ci sono perdite riportabili |
| RT88 | RT57 colonna 2 meno RT43 | sempre, se c'è plusvalenza |
| RT89 | il 26% di RT88 | sempre, se c'è plusvalenza |
| RT45 | l'eccedenza d'imposta della dichiarazione precedente, fino a concorrenza di RT89 | se c'è un credito dell'anno prima |
| RT90 | RT89 meno RT45. È l'imposta da versare, che va in RX21 colonna 1 | sempre, se c'è plusvalenza |
| RT112 | colonna 1 il credito di RX21 colonna 5 dell'anno prima, colonna 3 il residuo dopo RT45. Solo per il 2024, colonna 2 la parte già compensata in F24 | se c'è un credito, anche in un anno in perdita |
| RT105 | le minusvalenze residue degli anni prima, e nella colonna 5 quelle dell'anno | se c'è una perdita |

Gli anni cambiano i nomi dei righi. Il **2023** sta nella sezione II-B del modulo Redditi PF 2024 e usa RT33 colonna 2, RT34, RT36, RT37, RT38 e RT39 al posto di RT57, RT43, RT88, RT89, RT45 e RT90. Il **2024** usa i nomi del 2025. La scheda *Riporti* mostra in ogni anno i nomi del suo modulo.

**La soglia dei 2.000 euro.** Per il 2023 e il 2024 si tassa solo la parte di plusvalenza che eccede 2.000 euro, e solo l'eccedenza di una perdita oltre 2.000 euro si riporta. Con una perdita di 2.500 euro si riportano 500 euro. Dal 2025 non c'è soglia. Il testo del modulo 2023 si può leggere in modo diverso, e la guida e il programma seguono la Circolare 30/E (vedi [Riporti](riporti.html#regole)).

**I due gruppi che non si compensano.** Le perdite cripto dal 2023 si usano solo contro le plusvalenze cripto (RT43). I derivati e le perdite cripto **fino al 2022** stanno nel gruppo dei redditi finanziari e si usano solo contro quello (RT71). Una perdita cripto del 2022 non si usa quindi contro le plusvalenze cripto del 2025.

**I redditi finanziari, anni 2024 e 2025** (sezione II-B):

| Rigo | Che cosa contiene |
|---|---|
| RT52 colonna 2 | il risultato del gruppo, se positivo |
| RT71 colonna 3 | le minusvalenze del gruppo usate. Non supera RT52 |
| RT72 | RT52 meno RT71 colonna 3 (meno RT14) |
| RT73 | il 26% di RT72 |
| RT15 | l'eccedenza d'imposta dell'anno prima, cioè RT111 colonna 1 meno la colonna 2, fino a concorrenza di RT73 |
| RT74 | RT73 meno RT15. È l'imposta da versare con il codice 1100, e va in RX20 colonna 1 |
| RT111 | colonna 1 l'eccedenza di RX20 colonna 5 dell'anno prima, colonna 2 la parte compensata in F24, colonna 3 il residuo: colonna 1 meno colonna 2 meno RT5 meno RT15 |

**Il bollo, rigo RW8:**

| Colonna | Contenuto |
|---|---|
| 1 | l'imposta dovuta, la somma dei righi del quadro RW |
| 2 | il credito che risulta dalla dichiarazione precedente |
| 3 | l'eccedenza compensata con il modello F24 |
| 4 | gli acconti versati con i codici 1728 e 1729 per quell'anno |
| 5 | l'imposta a debito: colonna 1 meno colonna 2 più colonna 3 meno colonna 4, se positiva. Va in RX27 colonna 1 |
| 6 | l'imposta a credito, se l'operazione è negativa. Va in RX27 colonna 2 |

**RX20, RX21 e RX27.** Nella colonna 1 vanno RT74, RT90 e RW8 colonna 5. Nella colonna 2 vanno RT111 colonna 3, RT112 colonna 3 e RW8 colonna 6. Le colonne 3, 4 e 5 le compili tu secondo quanto hai pagato e quello che vuoi fare del credito.

**Chi compila il quadro RX.** Il quadro RX fa parte del modello Redditi PF, e lo compila chi presenta la dichiarazione, tu o chi la prepara per te. Nessuno lo aggiunge dopo la presentazione. Le colonne 1 e 2 copiano righi di altri quadri, e un programma di compilazione può riportarle da solo. La colonna 3 dipende da quanto hai versato davvero, che la dichiarazione non conosce. Le colonne 4 e 5 sono una tua scelta. Nel modello 730 il quadro RX non c'è (vedi la [parte 5](#730)).

**Il quadro RX del 2023.** Nel modello Redditi PF 2024, per l'anno d'imposta 2023, i righi RX21 e RX27 hanno solo le colonne 1, 3 e 4: non ci sono la colonna 2 (credito) e la colonna 5 (credito da riportare). Dal modello 2025 le colonne sono cinque.

### Da dove nascono debiti e crediti e dove vanno l'anno dopo {#origini}

| Origine | Rigo dell'anno | Che cosa succede dopo |
|---|---|---|
| **Debito** sulle plusvalenze | RT90, RX21 colonna 1 | si versa con 1715 |
| **Debito** sui redditi finanziari | RT74, RX20 colonna 1 | si versa con 1100 |
| **Debito** del bollo a saldo | RW8 colonna 5, RX27 colonna 1 | si versa con 1727 |
| **Acconti** del bollo | calcolati su RW8 colonna 1 dell'anno prima | si versano con 1728 e 1729 e l'anno dopo diventano RW8 colonna 4 |
| **Credito** per versamento in eccesso | RX colonna 3 | passa a rimborso (colonna 4) o riporto (colonna 5) |
| **Credito** per acconti del bollo eccessivi | RW8 colonna 6, RX27 colonna 2 | l'anno dopo è RW8 colonna 2 |
| **Credito** di imposta sulle plusvalenze non usato | RT112 colonna 3, RX21 colonna 2 | l'anno dopo, la parte in RX21 colonna 5 è RT112 colonna 1 e riduce RT89 con RT45 |
| **Credito** sui redditi finanziari non usato | RT111 colonna 3, RX20 colonna 2 | l'anno dopo, la parte in RX20 colonna 5 è RT111 colonna 1 e riduce RT73 con RT15 |
| **Minusvalenza** | RT57 colonna 1 | per quattro anni riduce le plusvalenze, con RT43 |

**Il calendario di un anno.** Con l'anno d'imposta 2025:

- **Dal 1° gennaio 2026**, i crediti che risultano dalla dichiarazione 2026 si possono compensare alle condizioni viste sopra.
- **30 giugno 2026**: saldo 2025 (1715, 1100, 1727) e primo acconto del bollo 2026 (1728).
- **30 luglio 2026**: gli stessi versamenti con la maggiorazione dello 0,40%.
- **2 novembre 2026**: termine per la presentazione telematica del Redditi PF 2026 (il 31 ottobre è sabato).
- **30 novembre 2026**: secondo o unico acconto del bollo 2026 (1729).

Il saldo scade il 30 giugno e il termine per presentare la dichiarazione è il 2 novembre: di norma si versa **prima** di aver presentato, sulla base di conti già fatti. Nel programma quei conti sono il T/RT e il W/RW archiviati.

## Parte 3, i casi studio {#casi}

Tutti i numeri sono inventati. Gli importi sono in euro e in unità di euro come nella dichiarazione.

### Caso 1, una plusvalenza senza riporti {#caso-1}

Nel 2025 il contribuente ha ceduto cripto-attività per 48.000 euro. Il costo di acquisto era 41.500 euro. Non ha minusvalenze degli anni prima né crediti.

| Rigo | Calcolo | Importo |
|---|---|---|
| RT41 colonna 3 | corrispettivi | 48.000 |
| RT41 colonna 4 | costo | 41.500 |
| RT57 colonna 2 | 48.000 meno 41.500, nel 2025 senza soglia | 6.500 |
| RT43 | nessuna minusvalenza | 0 |
| RT88 | 6.500 meno 0 | 6.500 |
| RT89 | 26% di 6.500 | 1.690 |
| RT45 | nessuna eccedenza | 0 |
| RT90 | 1.690 meno 0 | **1.690** |
| RX21 colonna 1 | RT90 | 1.690 |

**L'F24 del 30 giugno 2026**:

| Codice | Rateazione | Anno | Importi a debito | Importi a credito |
|---|---|---|---|---|
| 1715 | | 2025 | 1.690,00 | |

Totale A 1.690,00, Totale B vuoto, saldo 1.690,00.

Se versa entro il 30 luglio 2026 la somma si maggiora dello 0,40%. La maggiorazione è 1.690,00 per 0,004, cioè 6,76. Si versa quindi **1.696,76** nello stesso rigo, con lo stesso codice 1715.

### Caso 2, con minusvalenze riportate {#caso-2}

Stessa plusvalenza del caso 1, ma con due perdite degli anni prima, indicate nelle rispettive dichiarazioni:

- **2023**: perdita di 2.500 euro. Con la soglia dei 2.000 euro si riportano 500 euro (2.500 meno 2.000).
- **2024**: perdita di 5.000 euro. Si riportano 3.000 euro (5.000 meno 2.000).

La perdita del 2023 si usa fino al 2027 e quella del 2024 fino al 2028, quindi nel 2025 sono ancora utilizzabili. Il programma propone di usare per prima la più vecchia, perché è la prima a scadere.

| Rigo | Calcolo | Importo |
|---|---|---|
| RT57 colonna 2 | come nel caso 1 | 6.500 |
| RT43 | 500 del 2023 più 3.000 del 2024 | 3.500 |
| RT88 | 6.500 meno 3.500 | 3.000 |
| RT89 | 26% di 3.000 | 780 |
| RT90 | 780 meno 0 | **780** |

L'imposta scende da 1.690 a 780, cioè di 910 euro, che è il 26% di 3.500.

**Se la plusvalenza fosse stata di 2.000 euro.** RT57 colonna 2 sarebbe 2.000 e RT43 non può superarlo, quindi RT43 = 2.000: 500 dalla perdita del 2023 e 1.500 da quella del 2024. RT88 e RT90 sarebbero zero. Della perdita del 2024 restano **1.500 euro** per il 2026, il 2027 e il 2028. Se l'uso si registra nella scheda *Riporti*, il residuo è già tenuto.

### Caso 3, perdite che non si compensano, e un debito sui derivati {#caso-3}

Nel 2022 il contribuente ha chiuso con una perdita cripto di 400 euro, indicata in dichiarazione. Essendo del 2022 sta nel **gruppo dei redditi finanziari**, non nel gruppo cripto. Nel 2025 ha le stesse plusvalenze cripto del caso 1 e un risultato positivo sui derivati di 1.000 euro.

- **Contro le plusvalenze cripto la perdita del 2022 non si usa.** RT43 resta zero e RT90 è ancora 1.690.
- **Contro i derivati sì.** Si usa fino al 2026 (2022 più quattro).

| Rigo | Calcolo | Importo |
|---|---|---|
| RT52 colonna 2 | risultato dei derivati | 1.000 |
| RT71 colonna 3 | la perdita del 2022 | 400 |
| RT72 | 1.000 meno 400 | 600 |
| RT73 | 26% di 600 | 156 |
| RT15 | nessuna eccedenza | 0 |
| RT74 | 156 meno 0 | **156** |

**F24:** codice 1100, rateazione `0101`, anno 2025, importo a debito 156,00. Con la maggiorazione dello 0,40% il versamento sarebbe 156,62.

### Caso 4, un credito che nasce e si usa in due anni {#caso-4}

**Anno 2024.** L'imposta sulle plusvalenze è 1.560 (RT88 6.000 per 26%). Il contribuente ha versato per sbaglio 1.960. Ha pagato **400 in più**.

- RX21 colonna 1: 1.560, il debito.
- RX21 colonna 3: 400, l'eccedenza di versamento.
- RX21 colonna 5: 400, che riporta tutta l'eccedenza.

**Anno 2025.** RT112 colonna 1 è 400 (RX21 colonna 5 dell'anno prima). Le plusvalenze danno RT88 1.000 e RT89 260.

| Rigo | Calcolo | Importo |
|---|---|---|
| RT45 | 400, ma fino a concorrenza di RT89 | 260 |
| RT90 | 260 meno 260 | **0** |
| RT112 colonna 3 | 400 meno 260 | 140 |
| RX21 colonna 2 | RT112 colonna 3 | 140 |

Non c'è nulla da versare, quindi **nessun F24**. Restano 140 euro di credito, e il contribuente decide che cosa farne in RX21:

- **Se non chiede nulla a rimborso**: colonna 4 vuota, colonna 5 uguale a 140. L'anno dopo RT112 colonna 1 è 140.
- **Se chiede 40 a rimborso** (la parte chiesta non può essere inferiore a 12): colonna 4 uguale a 40, colonna 5 uguale a 100. L'anno dopo RT112 colonna 1 è **100**, perché la parte rimborsata non si riporta.

Nella scheda *Riporti* la proposta di RT45 per l'anno dopo è proprio 140 meno il rimborso scritto, cioè 100.

**Lettura.** Nell'anno 2024 la colonna 1 resta il debito che risulta dai righi e la colonna 3 la parte versata in più. Le istruzioni non fanno un esempio con entrambe.

### Caso 5, il bollo: acconti e saldo {#caso-5}

L'imposta è lo 0,2% del valore per un anno intero. Le cifre sono l'imposta dovuta complessiva, cioè RW8 colonna 1.

| Anno | Valore a fine anno | RW8 colonna 1 |
|---|---|---|
| 2024 | 30.000 | 60 |
| 2025 | 150.000 | 300 |
| 2026 | 175.000 | 350 |

**Gli acconti 2025** si calcolano su RW8 colonna 1 del 2024, cioè 60. Sta fra 52 e 257,51, quindi c'è un solo acconto: **1729**, anno 2025, 60,00, entro il 30 novembre 2025.

**Il saldo 2025**, dopo la fine dell'anno:

| RW8 | Calcolo | Importo |
|---|---|---|
| colonna 1 | imposta dovuta | 300 |
| colonna 2 | nessun credito | 0 |
| colonna 3 | nessuna compensazione | 0 |
| colonna 4 | acconti versati (il 1729 del 2025) | 60 |
| colonna 5 | 300 meno 0 più 0 meno 60 | **240** |

**Gli acconti 2026** si calcolano su 300. Questa volta è almeno 257,52, quindi si divide: **40%** uguale a 120 con il 1728 e **60%** uguale a 180 con il 1729.

L'**F24 del 30 giugno 2026**, con tutti i debiti di quella scadenza (qui insieme al saldo del caso 1):

| Codice | Rateazione | Anno | Importi a debito |
|---|---|---|---|
| 1715 | | 2025 | 1.690,00 |
| 1727 | 0101 | 2025 | 240,00 |
| 1728 | 0101 | 2026 | 120,00 |

Totale A 2.050,00. Il **30 novembre 2026** un altro F24 con 1729, anno 2026, 180,00.

**Il saldo 2026**: RW8 colonna 1 uguale a 350, colonna 4 uguale a 300 (120 più 180), colonna 5 uguale a 50. Il saldo da versare nel 2027 è 50 con il 1727 e l'anno 2026. Gli acconti 2027, sul 350, sono 140 (1728) e 210 (1729).

**Le tre fasce** si vedono con tre imposte diverse. RW8 colonna 1 di 40 non dà acconto, 60 dà un solo acconto (1729) e 300 dà due acconti (1728 e 1729).

### Caso 6, il bollo con un credito {#caso-6}

Qui gli acconti pagati superano l'imposta dell'anno. L'imposta del 2024 era 340, quindi gli acconti 2025 sono stati 40% uguale a 136 e 60% uguale a 204, in tutto 340. L'imposta 2025 risulta 300.

| RW8 | Calcolo | Importo |
|---|---|---|
| colonna 1 | imposta dovuta | 300 |
| colonna 4 | acconti versati | 340 |
| colonna 5 | l'operazione è negativa, quindi non c'è debito | vuota |
| colonna 6 | 340 meno 300 | **40** |

RX27 colonna 2 riporta 40, che si può chiedere a rimborso (colonna 4, almeno 12) o riportare (colonna 5). Si riporta tutto, quindi RX27 colonna 5 è 40.

**Nel 2026** gli acconti dovuti sono 120 (1728, 30 giugno) e 180 (1729, 30 novembre), perché RW8 colonna 1 del 2025 è 300. L'imposta 2026 risulta 350. Ci sono due strade, che portano allo stesso esborso totale.

**Strada A, il credito si usa solo nella dichiarazione.** Gli acconti si pagano in contanti.

| RW8 2026 | Calcolo | Importo |
|---|---|---|
| colonna 1 | imposta | 350 |
| colonna 2 | il credito del 2025 | 40 |
| colonna 3 | nessuna compensazione in F24 | 0 |
| colonna 4 | 120 più 180 pagati in contanti | 300 |
| colonna 5 | 350 meno 40 più 0 meno 300 | 10 |

Il saldo è **10**, che non supera 12, quindi **non si versa**. Con un'imposta di 360 il saldo sarebbe 20 e si verserebbe.

**Strada B, il credito si usa in F24 contro il primo acconto.** L'F24 del 30 giugno 2026, presentato per via telematica:

| Codice | Rateazione | Anno | Importi a debito | Importi a credito |
|---|---|---|---|---|
| 1728 | 0101 | 2026 | 120,00 | |
| 1727 | | vedi punti aperti | | 40,00 |

Totale A 120,00, Totale B 40,00, saldo **80,00**. Nel 2027, nel RW8 2026:

| RW8 2026 | Calcolo | Importo |
|---|---|---|
| colonna 1 | imposta | 350 |
| colonna 2 | il credito del 2025, per intero | 40 |
| colonna 3 | la parte già compensata in F24 | 40 |
| colonna 4 | gli acconti per intero, 120 più 180 | 300 |
| colonna 5 | 350 meno 40 più 40 meno 300 | **50** |

**Perché tornano.** Nella strada A il contribuente versa 300 di acconti e 10 di saldo, in tutto 310. Nella strada B versa 80 e 180 di acconti e 50 di saldo, in tutto 310. La colonna 3 serve a non contare due volte il credito: la colonna 2 lo toglie per intero e la colonna 3 aggiunge la parte che si è già tolta pagando l'acconto.

**Lettura.** Le istruzioni di RW8 colonna 4 dicono «gli importi versati con il modello F24» con i codici 1728 e 1729, senza chiarire se un acconto pagato in parte con un credito si scrive per l'intero rigo a debito o solo per la parte in contanti. La guida usa l'intero rigo, perché è l'unica lettura per cui il totale dell'imposta torna.

### Caso 7, una compensazione in F24 con un credito Irpef {#caso-7}

Questo esempio non è del bollo: usa un credito Irpef perché è quello che le istruzioni stesse usano per spiegare la compensazione, e per il codice 4001 l'Agenzia pubblica anche un esempio del rigo a credito. Il meccanismo è lo stesso.

Il contribuente ha un credito Irpef di 200 euro nella dichiarazione 2026 (anno d'imposta 2025). Il saldo del bollo 2025 è 240 (caso 5). Sceglie di usare il credito per pagare il bollo.

| Codice | Rateazione | Anno | Importi a debito | Importi a credito |
|---|---|---|---|---|
| 1727 | 0101 | 2025 | 240,00 | |
| 4001 | 0101 | 2025 | | 200,00 |

Totale A 240,00, Totale B 200,00, saldo **40,00**. Si paga la differenza.

Se il credito fosse 240, il saldo sarebbe **zero**. Il modello va presentato lo stesso: le istruzioni dicono che chi compensa deve presentarlo anche con saldo zero, così gli enti conoscono la compensazione.

**Che cosa serve per farlo:**

- **Il canale.** Il modello si presenta con i servizi telematici dell'Agenzia delle entrate. Il PDF che prepara il programma è il modello ordinario cartaceo, adatto ai soli versamenti. Un modello con una compensazione è fuori da quello che il programma prepara.
- **I tempi.** Con 200 euro, sotto 5.000, il credito si usa da gennaio 2026. Sopra 5.000 si aspetta il decimo giorno dopo la presentazione e serve il visto di conformità.
- **La soglia.** Un credito Irpef di 12 euro o meno non si compensa.

### Caso 8, i derivati con un'eccedenza già compensata {#caso-8}

Nel 2025 i derivati chiudono a +2.000 euro, senza minusvalenze da usare. L'anno prima l'eccedenza riportata in RX20 colonna 5 era 100. Nel 2025 il contribuente ne ha già usati 30 in compensazione con un F24.

| Rigo | Calcolo | Importo |
|---|---|---|
| RT52 colonna 2 | risultato dei derivati | 2.000 |
| RT71 colonna 3 | nessuna minusvalenza | 0 |
| RT72 | 2.000 meno 0 | 2.000 |
| RT73 | 26% di 2.000 | 520 |
| RT111 colonna 1 | l'eccedenza dell'anno prima | 100 |
| RT111 colonna 2 | la parte compensata in F24 | 30 |
| RT15 | 100 meno 30, fino a concorrenza di RT73 | 70 |
| RT74 | 520 meno 70 | **450** |
| RT111 colonna 3 | 100 meno 30 meno 0 meno 70 | 0 |

**F24:** codice 1100, rateazione `0101`, anno 2025, importo a debito 450,00. A differenza di RT112 del 2025, RT111 ha la colonna 2: la parte già compensata si toglie da quella che può ridurre l'imposta, e l'eccedenza residua è zero.

### Caso 9, un versamento in ritardo {#caso-9}

Il saldo del caso 1 è 1.690 euro, con scadenza il 30 giugno 2026. Dipende dal giorno in cui si versa.

| Giorno del versamento | Che cosa si versa |
|---|---|
| fino al 30 giugno 2026 | 1.690,00 |
| dal 1° al 30 luglio 2026 | 1.690,00 più lo 0,40%, cioè **1.696,76**, senza sanzione |
| 1° settembre 2026 | ravvedimento, vedi sotto |

**Versamento del 1° settembre 2026.** Non è stato versato niente, né entro il 30 giugno né entro il 30 luglio. In questo caso vale la scadenza ordinaria (Circolare 27/E del 2013): il ritardo si conta dal 30 giugno, **63 giorni**, nella fascia da 31 a 90, e la maggiorazione dello 0,40% non c'entra:

| Voce | Calcolo | Importo |
|---|---|---|
| Tributo | il saldo del caso 1 | 1.690,00 |
| Sanzione ridotta | un nono di 12,5% su 1.690,00 | 23,47 |
| Interessi | 1.690,00 per 1,6% per 63 giorni diviso 36.500 | 4,67 |
| Totale | | **1.718,14** |

L'F24 ha tre righi:

| Codice | Rateazione | Anno | Importi a debito |
|---|---|---|---|
| 1715 | | 2025 | 1.690,00 |
| 8945 | | 2025 | 23,47 |
| 1945 | | 2025 | 4,67 |

Totale A 1.718,14. La sanzione, nella tabella del manuale [Versamenti](versamenti.html#ravvedimento), è l'1,39% arrotondato. Il calcolo esatto usa un nono di 12,5%, che dà 23,47. Il 4,67 è sopra il minimo di 1,03 euro, quindi il rigo si può scrivere.

**Se una parte era stata versata a luglio.** Il 20 luglio 2026 versa 1.004,00 euro, cioè 1.000 di imposta e 4,00 di maggiorazione. Il resto lo versa il 1° settembre. Ha scelto il termine lungo, quindi il ritardo si conta dal 30 luglio, **33 giorni**, e quello che resta si maggiora dello 0,40%:

| Voce | Calcolo | Importo |
|---|---|---|
| Tributo con la maggiorazione | 690 per 1,004 | 692,76 |
| Sanzione ridotta | un nono di 12,5% su 692,76 | 9,62 |
| Interessi | 692,76 per 1,6% per 33 giorni diviso 36.500 | 1,00 |
| Totale | | **703,38** |

Qui gli interessi sono sotto il minimo di 1,03 euro per rigo, e nessuna fonte dice come trattarli: vedi il manuale [Versamenti](versamenti.html#ravvedimento). Nel programma i 4,00 euro di luglio si scrivono nel campo *Di cui maggiorazione 0,40%* del versamento, perché non sono imposta versata.

## Parte 4, gestirli nel programma {#programma}

### Il giro dell'anno {#giro}

Il percorso, con le schede del tab **Dichiarazioni**:

1. **Importa e classifica i movimenti** e imposta le opzioni di calcolo, come sempre.
2. **Scheda Le mie dichiarazioni**, *Prepara la dichiarazione*. Il programma calcola insieme il T/RT e il W/RW dell'anno, scrive i PDF e chiede quello che non può sapere (vedi sotto). Se cambi una risposta, qui o nelle altre schede, i PDF si riscrivono da soli.
3. **Scheda Riporti.** Con *Leggi dalle dichiarazioni* il programma aggiunge le perdite che i T/RT archiviati chiudono in perdita. Ogni anno ha la sua sezione: guarda quanto si usa e registra l'uso con *Registra l'uso*. La scheda mostra RT43, RT88, RT89, RT45, RT90 per le cripto e RT52-RT74 per i derivati.
4. **Scheda Versamenti.** RT90 e RT74 arrivano dalla scheda Riporti con *Scrivi le imposte in Versamenti*. Le colonne 2 e 3 di RW8 si scrivono qui, nella sezione dell'anno. La scheda mostra le scadenze e una riga per ognuno dei cinque codici (1715, 1100, 1727, 1728, 1729), con il dovuto, il versato e il residuo.
5. **Prepara l'F24** quando il residuo c'è. Scegli il giorno in cui versi e il programma tiene conto di maggiorazione o ravvedimento.
6. **Dopo il versamento**, scrivilo con *Aggiungi un versamento*, con la quietanza se vuoi. Il residuo si aggiorna.
7. **Dopo aver inviato la dichiarazione**, premi *Segna come presentata* in *Le mie dichiarazioni*. Da lì i suoi PDF non cambiano più.
8. **L'anno dopo**, la scheda parte da quello che hai scritto: il credito di RW8 diventa la proposta per la colonna 2, l'eccedenza di RT112 diventa la proposta per RT45.

### Che cosa sa il programma e che cosa scrivi tu {#dati}

| Dato | Chi lo sa | Dove |
|---|---|---|
| Plusvalenze, costi, risultato delle cripto | il programma | dal T/RT archiviato |
| Imposta del bollo, RW8 colonna 1 | il programma | dal W/RW archiviato |
| Se una perdita è stata indicata in dichiarazione | tu | *Riporti*, elenco delle minusvalenze, o domanda in *Le mie dichiarazioni* |
| Perdite di anni prima del programma | tu | *Riporti*, *Aggiungi una minusvalenza* |
| RT45, l'eccedenza dell'anno prima | tu o la proposta | *Riporti*, la matita accanto al credito o *Usa la proposta* |
| RT90 | proposta del programma | *Riporti*, *Scrivi le imposte in Versamenti* |
| RT74 e RT111 | proposta e tu | *Riporti*, la matita accanto al credito per RT111 e *Scrivi le imposte in Versamenti* per RT74 |
| RW8 colonna 2 | proposta del programma | *Versamenti*, *Usa la proposta* |
| RW8 colonna 3 | tu | *Versamenti*, *Parte del credito già usata in F24* |
| Il rimborso chiesto in RX21 e RX27 colonna 4 | tu | domanda in *Le mie dichiarazioni*, o campo della proposta |
| I versamenti già fatti | tu | *Versamenti*, *Ho pagato* o *Aggiungi un versamento* |
| Le compensazioni già fatte in F24 | tu | RW8 colonna 3, RT111 colonna 2 e, solo per il 2024, RT112 colonna 2 |

### Le domande del programma {#domande}

Dopo aver preparato la dichiarazione il programma controlla se gli mancano dati che cambiano un numero. Se mancano, una finestra fa **una domanda per riquadro**. Le principali sono:

- se la **perdita dell'anno** sarà indicata in dichiarazione
- se una **minusvalenza di un anno prima** da confermare è stata indicata
- **quanto del credito dell'anno prima hai chiesto a rimborso**, in RX21 colonna 4 per il T/RT e in RX27 colonna 4 per il W/RW

*Continua senza salvare* non scrive niente, e la domanda resta nella sezione dell'anno con il pulsante *Rispondi*. L'elenco completo è nel manuale [Le mie dichiarazioni](le-mie-dichiarazioni.html#domande), il dettaglio nei manuali [Riporti](riporti.html#guida) e [Versamenti](versamenti.html#guida-rw).

### Dove ritrovi gli esempi nella scheda {#esempi-nel-programma}

| Caso | Scheda | Che cosa vedi |
|---|---|---|
| 1, 2 | Riporti | la catena RT57, RT43, RT88, RT89, RT90 |
| 3 | Riporti | i due gruppi separati, e RT52-RT74 per i derivati |
| 4 | Riporti | *Usa la proposta* con il campo del rimborso |
| 5, 6 | Versamenti | le righe 1727, 1728, 1729, il residuo e la proposta per RW8 colonna 2 |
| 7 | | fuori dal programma (compensazione) |
| 8 | Riporti e Versamenti | RT111 e la riga 1100 |
| 9 | Versamenti | *Prepara l'F24* con il giorno del versamento |

### Che cosa il programma non fa {#non-fa}

- **Il quadro RX lo compila solo in parte.** Nel PDF dei quadri e nel riepilogo per la compilazione scrive le colonne 1 e 2 di RX20, RX21 e RX27, la colonna 4 quando il rimborso chiesto è scritto nel programma e la colonna 5 quando si può ricavare. La colonna 3 (eccedenza di versamento a saldo) non la scrive mai: un versamento in più può comprendere la maggiorazione dello 0,40% o il ravvedimento, che non sono eccedenze. Vedi [I righi nei PDF dei quadri](le-mie-dichiarazioni.html#pdf).
- **Non prepara un F24 con righi a credito.** Il PDF contiene solo versamenti. Una compensazione si presenta per via telematica ed è fuori da quello che il programma prepara.
- **Non chiede il rimborso** e non compila la richiesta di accredito.
- **Non verifica il visto di conformità** né il limite di 5.000 euro o di 2.000.000 euro.
- **Non sa se l'Agenzia ha rettificato** una dichiarazione già presentata.
- **Non calcola il 2026**, con le due aliquote, né il prospetto 730-3 del modello 730 (vedi la [parte 5](#730)).

## Parte 5, chi presenta il modello 730 {#730}

Il modello 730 ha il quadro **T** al posto di RT e il quadro **W** al posto di RW. Le tre imposte, i codici tributo, le scadenze, la maggiorazione dello 0,40% e le regole dell'F24 della parte 1 restano gli stessi. Cambiano tre cose: chi fa i conti, dove finiscono i crediti, e il quadro RX, che nel 730 non c'è.

### Quale modello per quale anno {#730-anni}

| Anno d'imposta | Bollo | Plusvalenze cripto e derivati |
|---|---|---|
| 2023 (730/2024) | quadro W | il 730 non ha il quadro T. Le istruzioni dicono di presentare in aggiunta il quadro RT del modello Redditi PF 2024 |
| 2024 e 2025 (730/2025 e 730/2026) | quadro W | quadro T, sezione V per le cripto e sezione II per i derivati |

I righi hanno gli stessi numeri del modello Redditi PF: T41, T43, T45, T105, T111 e T112 corrispondono a RT41, RT43, RT45, RT105, RT111 e RT112, e W8 corrisponde a RW8.

### Chi fa i conti {#730-conti}

- **Nel quadro T scrivi solo i dati.** Per le cripto del 2025: T41 (corrispettivi e costi), T43 (le minusvalenze degli anni prima, da T105 del 730 o da RT105 del Redditi PF dell'anno prima) e T45 (l'eccedenza d'imposta dell'anno prima, con il rigo T112 che nel 730/2025 ha anche la colonna 2 per la parte già compensata in F24). Il quadro T non ha i righi RT88, RT89 e RT90.
- **L'imposta la calcola chi presta l'assistenza fiscale**, cioè il sostituto, il CAF o il professionista, e la mostra nel prospetto di liquidazione **730-3**. Con il 730 precompilato l'esito della liquidazione e il 730-3 li mostra l'Agenzia nella dichiarazione precompilata.
- **La perdita dell'anno non la scrivi tu.** La mostra il 730-3 (nel 730-3/2025 era il rigo 150 colonna 5), e l'anno dopo va in T105.
- **Nel rigo W8 scrivi solo le colonne 2, 3 e 4**: il credito dell'anno prima, la parte già compensata in F24 e gli acconti versati con il 1728 e il 1729. Il debito e il credito dell'anno li calcola il prospetto.

### Come si paga {#730-pagamento}

- **Il sostituto non trattiene queste imposte.** Le istruzioni elencano le somme che il datore di lavoro o l'ente pensionistico trattiene in busta paga: Irpef, addizionali, cedolare secca e poche altre. Le imposte sulle cripto non ci sono.
- **Si pagano con il modello F24**, anche se c'è un sostituto. Per le imposte dei quadri T e W, se c'è un debito, il CAF o il professionista trasmette l'F24 per via telematica oppure te lo consegna compilato entro il decimo giorno prima della scadenza. Le scadenze sono quelle del modello Redditi PF. Con il 730 precompilato presentato da solo, l'F24 si paga online o si stampa dal sito dell'Agenzia.
- **I crediti si usano prima contro gli stessi debiti.** Per pagare un debito delle imposte dei quadri T e W, chi presta l'assistenza usa prima i crediti di quelle stesse imposte, e per quello che resta i crediti di Irpef, addizionali e cedolare secca.
- **Gli acconti del bollo** seguono le stesse fasce e gli stessi codici della parte 1, e il 730-3 li calcola. Nel rigo **F6** la colonna 8 dice di non versare l'acconto dell'imposta sulle cripto-attività e la colonna 9 indica una somma minore da versare con l'F24.

### I crediti {#730-crediti}

- **Il credito paga prima i debiti delle stesse imposte.** Chi presta l'assistenza lo usa nell'F24 contro i debiti delle imposte dei quadri M, T e W, come visto sopra.
- **La parte che resta la rimborsa l'Agenzia delle entrate**, non il sostituto, se non la destini alla compensazione. Lo dicono le istruzioni per le imposte dei quadri M, T e W.
- **Per usare quella parte in F24 su altre imposte c'è il rigo I2.** Nella casella 1 scrivi quanto vuoi usare, oppure barri la casella 2 per usarlo tutto, e allora non si rimborsa. L'importo che puoi usare davvero è nel 730-3, nei righi da 507 a 529, con il codice tributo e l'anno di riferimento da scrivere nell'F24.
- **L'anno dopo, il credito del bollo** va in W8 colonna 2. Le istruzioni lo prendono dal rigo 301 colonna 7 del 730-3 dell'anno prima, oppure da RX27 colonna 5 del modello Redditi PF. La parte già usata in F24 va in colonna 3, come nel [caso 6](#caso-6).
- **Il credito delle plusvalenze cripto** va in T45 e in T112 colonna 1, ma per tutti e due le istruzioni citano solo RX21 colonna 5 del modello Redditi PF. Vedi i [punti aperti](#aperti).
- **Un versamento in eccesso** si indica nel rigo **F14**, con il codice 14 per le plusvalenze cripto e il codice 1, che le istruzioni chiamano «imposta sostitutiva su cripto-attività», per il bollo. Nel Redditi PF è RX colonna 3.

### I casi 5 e 6 con il 730 {#730-casi}

**Caso 5.** Nel 730/2026 il contribuente scrive in W8 colonna 4 i 60 euro dell'acconto 1729 del 2025. Il 730-3 mostra il saldo 2025 di 240 euro e gli acconti 2026 di 120 e 180 euro. L'F24 del 30 giugno 2026 ha gli stessi righi del caso 5 (1727 per 240,00 e 1728 per 120,00), più il 1715 se c'è un'imposta sulle plusvalenze. Lo prepara chi presta l'assistenza.

**Caso 6.** Il credito di 40 euro del 2025 è nel 730-3, e il 30 giugno 2026 c'è da versare il primo acconto del bollo, 120 euro con il 1728. Chi presta l'assistenza usa il credito contro quel debito, quindi l'F24 è quello della strada B: 120,00 a debito, 40,00 a credito, saldo 80,00. Non resta nulla da rimborsare. L'anno dopo W8 riporta 40 in colonna 2 e 40 in colonna 3, come nella strada B.

**Lettura.** Le istruzioni dicono che il credito paga prima «gli eventuali importi a debito» delle imposte dei quadri T e W, senza dire in modo esplicito se fra questi c'è l'acconto. La guida lo conta, perché l'acconto del bollo lo calcola il 730-3 e si versa con l'F24 (rigo F6 colonna 9).

### Nel programma {#730-programma}

- **Il programma prepara i PDF dei quadri W e T** accanto a quelli di RW e RT (vedi la [stampa del quadro W/RW](opzioni-calcolo-rw.html#stampa-del-quadro) e i [derivati nei quadri T e RT](calcolo-plusvalenze-opzioni.html#derivati-quadri)). Con le tue risposte compila anche T43, T45, T112 e W8, e se manca un dato lo scrive sulla copertina (vedi il [manuale](le-mie-dichiarazioni.html#archiviare)).
- **Le schede Riporti e Versamenti usano i nomi dei righi RT e RW.** Con il 730 i numeri sono gli stessi (T43, T45, W8 colonne 2 e 3). Il debito che la scheda Versamenti ricava da RT90 è quello che il 730-3 dovrebbe mostrare: riscontralo con il prospetto, che è il documento che conta.
- **Il riepilogo per la compilazione** della scheda *Le mie dichiarazioni* ha una versione per il 730, con i righi dei quadri T e W e quello da riscontrare nel 730-3 (vedi il [manuale](le-mie-dichiarazioni.html#riepilogo)).
- **L'F24 lo prepara chi presta l'assistenza.** Se te lo consegna o lo trasmette, non serve prepararne un altro con il programma. Scrivi il versamento con *Aggiungi un versamento*, così l'anno dopo il residuo e le proposte tornano.

## Punti che le fonti non chiariscono {#aperti}

Dove le fonti non dicono, la guida e il programma scelgono una lettura e lo dichiarano.

1. **Come si compensa in F24 il credito delle plusvalenze e dei redditi finanziari.** La Risoluzione 36/E e la scheda ufficiale del codice 1715 mostrano solo il debito. Nessuna fonte consultata indica un codice per la colonna dei crediti per RT112, né per RT111. Per questo la guida non mostra un rigo a credito per 1715 e 1100. Di conseguenza la proposta di RT45 della scheda *Riporti* **non toglie** una parte già compensata in F24: per il 2025 le istruzioni di RT112 non dicono come indicarla (RX colonna 5 si scrive al lordo degli utilizzi e RT112 non ha una colonna per la compensazione, a differenza di RT111). Il modulo dell'anno 2024 invece la colonna ce l'ha, e lì la parte compensata si scrive a parte. Se hai usato in F24 parte di quel credito nel 2025, l'importo proposto è da riscontrare, e la nota della scheda lo dice.
2. **L'anno di riferimento del rigo a credito del 1727.** La Risoluzione 10/E dice solo che il codice si può usare nella colonna dei crediti compensati. Per il 4001 l'Agenzia mostra l'anno d'imposta a cui si riferisce il credito, ma la guida non lo estende al 1727.
3. **La base dell'acconto del bollo.** La guida e il programma usano il 100% di RW8 colonna 1 dell'anno prima, come per l'imposta sul valore delle attività finanziarie all'estero. Le istruzioni rinviano alle regole dell'Irpef, e nessuna fonte ufficiale dice la base in modo diretto.
4. **Il rimborso e RW8 colonna 2.** Per RT112 le istruzioni dicono che entra solo RX21 colonna 5. Per RW8 colonna 2 dicono «il credito che risulta dalla dichiarazione precedente». La guida toglie anche per RW8 la parte chiesta a rimborso, per analogia.
5. **RW8 colonna 4 con un acconto pagato in parte con un credito.** Vedi il caso 6.
6. **La soglia dei 2.000 euro nel 2023.** Il modulo dice «non inferiore a 2.000 euro», che si può leggere come tutto o niente. Si segue la Circolare 30/E.
7. **I codici di sanzione e interessi.** I codici 8945 e 1945 sono quelli delle altre imposte sui redditi. Nessuna fonte li abbina in modo espresso al bollo sulle cripto-attività né al 1100.
8. **La norma sulla compensazione.** Le istruzioni 2026 citano ancora l'articolo 17 del d.lgs. 241/1997. Il testo vigente nella cartella *Normativa* lo indica come abrogato dal d.lgs. 33/2025. La guida riporta le parole delle istruzioni.
9. **Il codice dell'acconto unico del bollo.** La Risoluzione 10/E e la scheda ufficiale chiamano il 1729 «Acconto II rata» e non dicono quale codice usa l'acconto versato in una sola volta. La guida e il programma usano il 1729, per il rinvio alle regole dell'Irpef (vedi [Saldo, acconto e rata](#saldo-acconti)).
10. **Il credito delle plusvalenze cripto nel modello 730.** Per T45 e T112 colonna 1 le istruzioni del 730/2026 citano solo RX21 colonna 5 del modello Redditi PF, e nessun rigo del 730-3. Per il credito del bollo e per quello di T111 citano invece anche il 730-3. Le istruzioni non dicono da dove viene un credito delle plusvalenze cripto nato in un 730.
11. **Il credito del bollo contro l'acconto, nel modello 730.** Le istruzioni dicono che chi presta l'assistenza usa il credito prima contro i debiti delle stesse imposte, senza dire in modo esplicito se l'acconto è fra questi. La guida lo conta (vedi i [casi 5 e 6 con il 730](#730-casi)).
12. **Il ravvedimento di chi ha versato in due volte, a giugno e a luglio.** La Circolare 27/E del 2013 distingue chi non ha versato niente e chi ha scelto il termine lungo, ma non chi ha versato una parte entro il 30 giugno e una parte a luglio. Il programma guarda il primo versamento e conta dal 30 giugno, che è il ritardo più lungo.

## Glossario {#glossario}

- **Acconto.** Anticipo sull'imposta dell'anno che sta per finire.
- **Anno di riferimento.** L'anno d'imposta a cui si riferisce il versamento, nel formato AAAA.
- **Codice tributo.** Il codice che dice nell'F24 a quale imposta va la somma.
- **Compensazione.** L'uso di un credito per pagare un debito.
- **Credito.** Un'imposta versata in più o non dovuta, che si può rimborsare, riportare o compensare.
- **Eccedenza.** Un credito, specie se è il residuo che resta dopo averne usata una parte.
- **Eccedenza di versamento.** La parte versata in più del dovuto a saldo, in RX colonna 3.
- **Maggiorazione dello 0,40%.** L'interesse di chi versa il saldo o il primo acconto entro il trentesimo giorno dopo la scadenza.
- **Minusvalenza.** Un risultato negativo che si può togliere dalle plusvalenze degli anni dopo.
- **Quietanza.** La ricevuta del pagamento di un F24.
- **Ravvedimento.** La regolarizzazione spontanea di un versamento in ritardo, con sanzione ridotta e interessi.
- **Rateazione.** Il campo dell'F24 che indica la rata e il numero di rate, `NNRR`, o `0101` per un versamento unico.
- **Rimborso.** La restituzione di un credito da parte dell'Agenzia, chiesta in RX colonna 4.
- **Riporto.** L'uso di una perdita o di un credito in un anno successivo.
- **Saldo.** L'imposta di un anno che si versa dopo la sua chiusura.
- **Visto di conformità.** L'asseverazione di un professionista, richiesta dalle istruzioni per compensare crediti oltre 5.000 euro.

## Le fonti {#fonti}

Le regole vengono dai documenti ufficiali della cartella *Normativa*:

- **Istruzioni Redditi Persone fisiche 2026**, fascicolo 1 (versamenti, compensazione e quadro RX con le sue colonne e la sezione II), fascicolo 2 (quadro RT sezioni V-A, V-B, VII e VIII, e rigo RW8). Per gli anni 2023 e 2024 i fascicoli dei rispettivi anni.
- **Istruzioni del modello 730/2026**, per rimborsi, trattenute e pagamenti, il quadro T sezioni V, VII e VIII, il quadro W sezione IV, i righi F6, F14 e I2. **Istruzioni del modello 730/2024**, per il quadro RT da presentare insieme al 730 per l'anno 2023.
- **Risoluzione 36/E del 26 giugno 2023** e **Risoluzione 10/E del 6 febbraio 2024**, per i codici 1715, 1727, 1728 e 1729 e per l'uso del 1727 nella colonna dei crediti.
- **Circolare 30/E del 27 ottobre 2023**, per la soglia dei 2.000 euro e il rinvio all'Irpef per saldo e acconto.
- **Circolare 27/E del 2013** e **articolo 17 del DPR 435/2001**, per la maggiorazione dello 0,40% e per il giorno da cui parte il ravvedimento. **Articolo 13 del d.lgs. 472/1997**, per le riduzioni della sanzione.
- **Schede ufficiali dei codici tributo** sul sito dell'Agenzia delle entrate, per il campo rateazione dei codici 1715, 1727, 1728, 1729 e 4001 e per l'esempio del rigo a credito.
- **Articolo 17 del d.lgs. 241/1997** nel testo della cartella *Normativa*, che lo riporta come abrogato dal d.lgs. 33/2025.
- **Manuale del programma sul quadro W/RW**, per lo 0,2% del bollo.

Il programma non dà consulenza fiscale: la guida spiega come funzionano le regole e come le applica il programma. L'idea della scheda *Riporti* e della scheda *Versamenti* nasce da quelle che lo sviluppatore di Tax Rebirth, un fork di Giacenze Crypto con licenza MIT, ha reso disponibili.
