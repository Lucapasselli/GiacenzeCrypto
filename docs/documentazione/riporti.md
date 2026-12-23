---
layout: default
title: Riporti delle minusvalenze
---

# Riporti delle minusvalenze

- [A cosa serve](#a-cosa-serve)
- [Come è fatta la scheda](#scheda)
- [Le regole](#regole)
- [Due gruppi che non si compensano](#gruppi)
- [Che cosa scrivi tu e che cosa legge il programma](#dati)
- [Leggere le perdite dalle dichiarazioni](#leggere)
- [Scrivere una minusvalenza](#scrivere)
- [Il conto di un anno e l'uso delle minusvalenze](#uso)
- [I righi RT43, RT88, RT89 e RT90](#rt90)
- [I redditi finanziari, RT52-RT74](#finanziari)
- [L'eccedenza d'imposta, RT45](#rt45)
- [Le domande sui riporti](#guida)
- [Un esempio con i numeri](#esempio)
- [Cosa la scheda non fa](#limiti)
- [Le fonti](#fonti)

## A cosa serve {#a-cosa-serve}

Quando in un anno le minusvalenze sulle cripto-attività superano le plusvalenze, la perdita si può portare in deduzione dalle plusvalenze degli anni dopo. La scheda **Riporti**, dentro *Dichiarazioni*, tiene l'elenco di queste perdite, dice fino a quando si possono usare e quanto ne resta, e propone quanto usare in ogni anno.

È una scheda informativa. Non cambia i movimenti, i calcoli e i valori dei quadri, né le dichiarazioni già presentate. I PDF di una dichiarazione in preparazione [seguono quello che scrivi qui](le-mie-dichiarazioni.html#archiviare). La scheda ti dà i numeri dei righi RT43, RT88, RT89 e RT90, e può scrivere l'RT90 nella scheda *Versamenti*. Quando non mancano risposte, il PDF del quadro RT li stampa sul modulo (vedi [I righi nei PDF dei quadri](le-mie-dichiarazioni.html#pdf)).

Per capire prima come funzionano i righi, i crediti e la compensazione, con esempi e casi studio, c'è la [Guida ai righi, ai crediti e al modello F24](guida-righi-crediti-f24.html).

## Come è fatta la scheda {#scheda}

**Minusvalenze da riportare.** La prima sezione elenca le perdite, una per riga: l'anno, contro quali redditi si usa, quanto se ne riporta, quanto resta e fino a quando. Una barra mostra quanto è già usato, quanto si userebbe nell'anno ancora da registrare e quanto resta per gli anni dopo. Chiusa, la sezione dice quanto resta per le cripto e quanto per i redditi finanziari.

**Una sezione per anno**, dal più recente, con lo stato, le minusvalenze usate e l'imposta da versare. Si apre e si chiude con un clic sull'intestazione, e *Apri tutto* e *Chiudi tutto* agiscono su tutte. Aperta, mostra il conto dell'anno, [spiegato più sotto](#uso). Il pulsante della cosa da fare, *Registra l'uso* o *Aggiungi la perdita*, è nell'intestazione e si usa senza aprire la sezione. *Come funziona questa scheda*, in alto, riassume le regole dentro il programma.

**La matita** accanto a un importo lo corregge. Accanto al credito dell'anno prima scrive un dato che resta, accanto al risultato dell'anno serve solo per provare.

**Che cosa vuol dire un rigo.** Accanto a ogni importo del conto c'è un'icona *Info*. Passandoci sopra con il mouse compare la spiegazione, e con un clic si apre in una finestra, con i nomi del modulo di quell'anno (per il 2023 RT33, RT34, RT36-RT39). L'icona di una minusvalenza dice contro che cosa si usa, da dove viene e quanto ne è stato usato in ogni anno. Anche la domanda dell'archiviazione su RX21 o RX27 colonna 4 ha la sua icona.

## Le regole {#regole}

- **Quattro anni.** Una minusvalenza si usa nei quattro anni dopo quello in cui è stata realizzata. Quella del 2022 si usa fino al 2026, quella del 2025 fino al 2029.
- **Solo se è indicata in dichiarazione.** Vale se è scritta nella dichiarazione dell'anno in cui è stata realizzata. Il programma non può saperlo: lo segni tu per ogni minusvalenza. Senza l'indicazione la scheda non la usa.
- **2023 e 2024: solo l'eccedenza oltre i 2.000 euro.** Con 2.500 euro di perdita si riportano 500 euro, come nell'esempio della Circolare 30/E del 2023. Anche le plusvalenze di quei due anni contano solo per la parte oltre i 2.000 euro.
- **Dal 2025 niente soglia.** Si riporta tutta la perdita e le plusvalenze contano per intero.
- **Fino al 2022.** Le perdite cripto realizzate prima del 2023 seguono la regola delle minusvalenze finanziarie dell'articolo 68, comma 5, richiamata dal comma 127 della legge di bilancio 2023, con lo stesso limite di quattro anni. Stanno in un gruppo a parte, [spiegato qui sotto](#gruppi).
- **Ordine di utilizzo.** Le fonti non dicono in che ordine usare le minusvalenze di anni diversi. La scheda propone la più vecchia per prima, perché è la prima a scadere.

Il testo di legge e le istruzioni del modello dicono che l'eccedenza si riporta «integralmente», e la Circolare 30/E fa l'esempio dei 500 euro su 2.500. La scheda segue la Circolare. L'importo riportabile resta però modificabile a mano, perché è quello che hai indicato nella dichiarazione.

## Due gruppi che non si compensano {#gruppi}

Le minusvalenze si dividono in due gruppi, e ogni gruppo si usa solo contro i redditi dello stesso gruppo.

| Gruppo | Che cosa contiene | Si usa contro | Rigo del modulo |
|---|---|---|---|
| **Cripto dal 2023** | le minusvalenze cripto della lettera c-sexies, dal 2023 | le plusvalenze cripto dal 2023 | RT43 (RT34 per il 2023) |
| **Redditi finanziari** | i derivati e le minusvalenze cripto fino al 2022 | i redditi diversi di natura finanziaria, come i derivati | RT13 (RT24 per il 2023) |

Le minusvalenze cripto fino al 2022 non si usano quindi contro le plusvalenze cripto dal 2023. Le istruzioni del rigo RT57 lo dicono per quelle dal 2023 («non possono essere portate in diminuzione delle plusvalenze indicate nelle altre sezioni»), e il comma 127 della legge di bilancio 2023 manda quelle fino al 2022 al comma 5 dell'articolo 68, che riguarda le lettere da c) a c-quinquies e non la c-sexies. Nel modulo le prime stanno nella sezione V, le altre nella sezione II.

Per questo la sezione di un anno ha due conti separati, uno per le plusvalenze cripto e uno per i redditi finanziari. Fino al 2022 il risultato cripto fa parte dei redditi finanziari e il conto è uno solo.

## Che cosa scrivi tu e che cosa legge il programma {#dati}

Il programma legge il risultato di ogni anno dalla dichiarazione T/RT archiviata, la definitiva se c'è. Quello che non può sapere lo scrivi tu:

- se la minusvalenza è stata davvero indicata nella dichiarazione dell'anno
- le perdite di anni in cui non avevi ancora il programma o che ha dichiarato qualcun altro
- l'importo riportabile, se hai indicato in dichiarazione un valore diverso da quello proposto
- l'eccedenza d'imposta sostitutiva dell'anno prima, cioè il rigo RT45, che la scheda può proporre dal T/RT dell'anno prima
- gli altri redditi finanziari oltre ai derivati, che si aggiungono al risultato del gruppo con una [prova](#uso)

## Leggere le perdite dalle dichiarazioni {#leggere}

Il pulsante **Leggi dalle dichiarazioni** aggiunge una minusvalenza per ogni anno e gruppo in cui il T/RT archiviato chiude in perdita e che il registro non ha ancora: la perdita cripto dal 2023 nel gruppo cripto, quella dei derivati nel gruppo finanziario, e fino al 2022 la perdita cripto, sommata ai derivati, nel gruppo finanziario. Se la dichiarazione è segnata *definitiva*, cioè presentata, la minusvalenza risulta indicata. Se non lo è, resta da confermare e non si usa finché non la modifichi. Prima di scrivere una finestra elenca le perdite trovate. *Aggiungi la perdita*, nell'intestazione di un anno in perdita, fa la stessa cosa.

Fino al 2022 una perdita cripto esisteva solo se la giacenza aveva superato 51.645,69 euro per sette giorni lavorativi continui. Se la dichiarazione archiviata dice che la soglia non è verificabile, la perdita di quell'anno resta da confermare anche se la dichiarazione è definitiva. Tutte le perdite fino al 2022 portano una nota che ricorda la soglia.

## Scrivere una minusvalenza {#scrivere}

Il pulsante **Aggiungi una minusvalenza** chiede il gruppo, l'anno di origine, la perdita netta dell'anno, l'importo riportabile e se è indicata nella dichiarazione di quell'anno. Il pulsante *Proponi* calcola l'importo riportabile dall'anno e dalla perdita. Un anno ha una sola minusvalenza per gruppo: scriverne un'altra per lo stesso anno e gruppo chiede se sostituire la prima, e l'uso già registrato resta.

**Modifica** corregge una minusvalenza, per esempio per segnare che è stata indicata, ed **Elimina** la toglie insieme al suo uso.

Ogni minusvalenza ha un'etichetta con il suo stato:

| Stato | Significato |
|---|---|
| Da usare | Resta una parte che si può usare negli anni dopo |
| Si usa nel 2025 | La scheda propone di usarla in quell'anno, e l'uso non è ancora registrato |
| Usata tutta | Non resta niente |
| Ultimo anno: 2026 | Resta una parte, ma quello è l'ultimo anno in cui si può usare |
| Scaduta nel 2025 | Sono passati i quattro anni, quello che resta non si usa più |
| Non indicata | Non è segnata come indicata nella dichiarazione, quindi non si usa |
| Niente da riportare | L'importo riportabile è zero, per esempio una perdita del 2024 sotto i 2.000 euro |

## Il conto di un anno e l'uso delle minusvalenze {#uso}

Ogni anno ha la sua sezione. Aperta, mostra due conti uno accanto all'altro, uno per le plusvalenze cripto e uno per i redditi finanziari, che non si compensano fra loro. Ogni conto parte dal risultato del T/RT archiviato (il totale dei derivati c'è solo se l'anno ne ha) e scende rigo per rigo: le minusvalenze degli anni prima, su cui si paga l'imposta, l'imposta, il credito dell'anno prima e l'imposta da versare. Per ogni gruppo la scheda calcola:

- la plusvalenza su cui agiscono i riporti: il risultato, o per le cripto del 2023 e del 2024 la parte oltre i 2.000 euro
- l'uso proposto, minusvalenza per minusvalenza, dalla più vecchia e senza superare quella plusvalenza

**Registra l'uso**, nell'intestazione dell'anno, scrive come usato quello che la scheda propone, così negli anni dopo la minusvalenza risulta ridotta. Conviene cominciare dall'anno più vecchio, e se un anno prima è ancora da registrare la conferma lo dice. **Togli l'uso dell'anno**, che compare dopo averlo registrato, lo cancella.

Lo stato dell'anno dice se c'è qualcosa da fare:

| Stato | Significato |
|---|---|
| Uso da registrare | Ci sono minusvalenze da usare in quell'anno, e l'uso non è ancora registrato |
| Uso da rivedere | L'uso registrato è diverso da quello che la scheda propone con i dati di adesso. Il conto parte da quello registrato |
| Perdita da aggiungere | Il T/RT archiviato chiude in perdita, e la perdita non è ancora fra le minusvalenze. Il pulsante *Aggiungi la perdita* la aggiunge |
| In attesa di un anno | La perdita di un anno prima, che quell'anno potrebbe usare, non è ancora fra le minusvalenze |
| A posto | Non c'è niente da registrare |
| Manca la dichiarazione | Non c'è un T/RT archiviato per quell'anno |

**Provare con un altro risultato.** La matita accanto a *Risultato dell'anno* cambia il risultato per vedere come cambia il conto, per esempio per aggiungere altri redditi finanziari o per un anno senza T/RT archiviato. È una prova: l'anno prende l'etichetta *Prova*, il risultato non si salva e si perde con *Aggiorna*, con *Togli la prova* o cambiando scheda. L'uso registrato e le imposte scritte partendo da una prova invece restano, e la conferma dice che il conto parte da un risultato scritto a mano.

**Gli anni che non si vedono.** La scheda mostra gli anni con un T/RT archiviato, un uso registrato o un credito scritto. *Mostra un altro anno*, in fondo, aggiunge la sezione di un altro anno.

## I righi RT43, RT88, RT89 e RT90 {#rt90}

Per le cripto dal 2023, fino al 2025, la scheda calcola la catena dei righi come nelle istruzioni del modello Redditi 2026, in euro interi:

- **RT57 colonna 2**: il risultato cripto, o per il 2023 e il 2024 la parte oltre i 2.000 euro
- **RT43**: le minusvalenze cripto usate. Se hai già registrato l'uso dell'anno vale quello, altrimenti la proposta. Non supera RT57
- **RT88**: RT57 meno RT43
- **RT89**: il 26% di RT88
- **RT45**: la parte del credito dell'anno prima che copre l'imposta. Non supera RT89. Tu scrivi il credito **per intero** con la matita accanto a *Credito dell'anno prima*, oppure usi la proposta (vedi [l'eccedenza d'imposta](#rt45)): quanto ne entra in RT45 lo calcola la scheda
- **RT90**: RT89 meno RT45. Se il credito supera RT89 il resto è il credito da riportare in RT112 colonna 3

Il risultato dei righi si rifà come lo stampa il quadro, con corrispettivi e costi arrotondati ciascuno all'euro e poi sottratti, quando il risultato è quello della dichiarazione archiviata.

I righi hanno nomi diversi per il 2023, che sta nella sezione II-B del modulo Redditi PF 2024: RT33 colonna 2, RT34 (le minusvalenze), RT36, RT37, RT38 e RT39 al posto di RT57, RT43, RT88, RT89, RT45 e RT90. La scheda usa i nomi di ogni anno.

Per le plusvalenze cripto del 2023 e del 2024 la Circolare 30/E e le istruzioni del Redditi PF 2025 e 2026 dicono che si tassa la parte oltre i 2.000 euro. Le istruzioni del rigo RT33 del Redditi PF 2024, per il 2023, dicono «non inferiore a 2.000 euro», che si può leggere come tutto o niente. La scheda segue la Circolare.

Il pulsante **Scrivi le imposte in Versamenti** porta l'RT90, e l'[RT74](#finanziari) quando è calcolato, nella scheda [Versamenti](versamenti.html), dove li puoi correggere. Prima mostra gli importi e dice se ne sostituisce uno già scritto. Quando sono già scritti uguali, al posto del pulsante la scheda lo dice.

Dal 2026 le aliquote sono due e la scheda non calcola i righi. Fino al 2022 le cripto erano nei redditi finanziari, con un'altra imposta, e la scheda non li calcola.

## I redditi finanziari, RT52-RT74 {#finanziari}

I derivati sono redditi diversi di natura finanziaria, e la loro imposta sostitutiva del 26% sta nella sezione II-B del quadro RT. Per il 2024 e il 2025, che hanno la stessa numerazione dei righi, la scheda calcola la catena in euro interi con le formule delle istruzioni Redditi PF 2025 e 2026:

- **RT52 colonna 2**: il risultato del gruppo finanziario, se positivo. Parte dai derivati del T/RT archiviato, e con la matita puoi provare il totale con gli altri redditi della sezione II-A, per esempio titoli e valute
- **RT71 colonna 3**: le minusvalenze del gruppo finanziario usate, compreso quanto sta in RT13. Se hai già registrato l'uso dell'anno vale quello, altrimenti la proposta. Non supera RT52
- **RT72**: RT52 meno RT71 colonna 3
- **RT73**: il 26% di RT72
- **RT15**: l'eccedenza d'imposta dell'anno prima, cioè l'RT111 colonna 1 meno la parte compensata con il modello F24 in colonna 2, fino a concorrenza di RT73. Le due colonne le scrivi tu con la matita accanto a *Credito dell'anno prima*
- **RT74**: RT73 meno RT15, l'imposta da versare con il codice tributo 1100
- **RT111 colonna 3**: il credito residuo, cioè colonna 1 meno colonna 2 meno RT15, da riportare in RX20

Il pulsante **Scrivi le imposte in Versamenti** porta anche l'RT74 nella scheda [Versamenti](versamenti.html), dove diventa la riga del codice 1100 e il modello F24 la prepara come le altre, con la proroga e il ravvedimento.

Non contano RT5 (l'eccedenza usata nella sezione I-B), RT14 (le eccedenze di minusvalenze certificate dagli intermediari) e la rideterminazione del valore: valgono zero e l'icona *Info* lo dice. La quota del 76,92% sulle minusvalenze non si applica, come spiegato più sotto. La scheda calcola anche per un anno in perdita: i righi sono zero e la perdita va nel registro delle minusvalenze.

## L'eccedenza d'imposta, RT45 {#rt45}

L'eccedenza di un anno è la parte del credito che non ha trovato abbastanza imposta da coprire: nelle istruzioni è il credito residuo del rigo RT112, colonna 3, uguale alla colonna 1 meno RT45 (e, solo per il 2024, meno la colonna 2). Un anno in perdita non ha imposta da coprire: il credito passa per intero all'anno dopo, e anche lì RT112 si compila. La scheda la ricava dal T/RT archiviato dell'anno prima, con le sue minusvalenze usate e il suo RT45, e sotto il credito dell'anno mostra **Usa la proposta** con l'importo. Prima di scriverla mostra un dialogo con il calcolo, dice se quel T/RT è una definitiva o una bozza e chiede la parte dell'eccedenza chiesta a rimborso.

Nel rigo RT112 colonna 1 dell'anno dopo entra solo quello che nel rigo RX21 era in colonna 5, cioè il credito da usare in compensazione o in diminuzione dell'imposta degli anni dopo. La parte chiesta a rimborso, in colonna 4, non si riporta. Per questo il dialogo chiede quanto era in colonna 4 e toglie quell'importo dalla proposta. Zero vuol dire che non hai chiesto niente. Il rimborso non può essere negativo, non può superare l'eccedenza e, se c'è, non può essere inferiore a 12 euro. La risposta si conserva per l'anno prima e la scheda non la richiede più. Quando il credito scritto è già quello proposto, il pulsante diventa **Cambia il rimborso** e apre la stessa finestra.

Se una parte del credito è già stata compensata con il modello F24, la proposta non la toglie. Come si indica dipende dall'anno:

- **Per il 2024** il rigo RT112 ha la colonna 2, «la parte dell'eccedenza compensata utilizzando il modello F24». La scrivi nella stessa finestra del credito, che ha quel campo solo per quell'anno. In RT45 entra al massimo la colonna 1 meno la colonna 2.
- **Per il 2025** la colonna non c'è più. La colonna 5 del rigo RX21 si scrive al lordo degli utilizzi già fatti, e le istruzioni non dicono come indicare la parte compensata. In quel caso l'importo proposto è da riscontrare, e il dialogo e l'icona *Info* lo dicono.

Le fonti non indicano nemmeno un codice tributo per compensare questo credito, come spiega la [guida ai righi e all'F24](guida-righi-crediti-f24.html#compensazione). Non conta nemmeno un versamento in eccedenza rispetto all'RT90, che nelle istruzioni è la colonna 3 di RX21. Se manca il T/RT dell'anno prima, o se quell'anno non è tra quelli con i righi calcolati, la proposta non c'è e il credito lo scrivi tu.

L'eccedenza dei redditi finanziari è un'altra: sta nei righi RT111, RT15 e RX20 (vedi [i redditi finanziari](#finanziari)).

## Le domande sui riporti {#guida}

Quando prepari la dichiarazione in [Le mie dichiarazioni](le-mie-dichiarazioni.html#domande) il programma controlla se gli mancano dei dati che non può avere e che servono ai righi del quadro. Se manca qualcosa mostra una finestra con una domanda per riquadro, e non mostra niente se non manca niente. Le domande sui riporti sono:

- **La perdita dell'anno.** Se il T/RT chiude in perdita e quell'anno non è ancora nel registro, chiede se la perdita sarà indicata nella dichiarazione. Da quello dipende se si riporta. Le risposte sono *Sì, è indicata*, *No, non è indicata* e *Lo decido dopo*.
- **Una minusvalenza di un anno prima ancora da confermare.** Si chiede solo se quest'anno ci sono plusvalenze su cui usarla e se non è stata già indicata o rifiutata. Finché non risulta indicata non si usa.
- **L'eccedenza dell'anno prima.** Si chiede quando l'RT45 dell'anno non è scritto e il T/RT dell'anno prima lascia un'eccedenza. La domanda è la parte chiesta a rimborso nel rigo RX21 colonna 4, e sotto il campo la finestra mostra l'RT45 che ne risulta. Con il campo vuoto non si scrive niente.
- **Un credito che viene da una dichiarazione che il programma non ha.** Si chiede quando manca il T/RT dell'anno prima, dal 2024. Se non c'era un credito si scrive zero.
- **La parte già usata con il modello F24.** Si chiede dopo aver scritto un credito, solo per il 2024.
- **Il credito sui redditi finanziari** e quanto ne è già stato usato, se l'anno ha redditi finanziari, nel 2024 e nel 2025.

Se alla fine manca ancora qualcosa, i PDF escono con la scritta *INCOMPLETA* e l'[elenco di quello che manca](le-mie-dichiarazioni.html#archiviare).

Il pulsante *Salva le risposte* scrive le risposte date e i PDF si aggiornano, mentre *Continua senza salvare* non scrive niente e le domande restano nella sezione dell'anno. Una risposta *No* resta nel registro come risposta dell'utente e non si richiede più. Una risposta *Lo decido dopo* non scrive niente.

Dopo le risposte, se per quell'anno c'è un uso di minusvalenze da registrare e non ne è già registrato uno, un secondo dialogo mostra l'importo. Registrarlo toglie quella parte da quello che resta da usare negli anni dopo. Non registrarlo lascia i residui com'erano. L'uso si calcola dopo le risposte, perché una minusvalenza appena indicata lo cambia.

Le risposte non entrano nei totali e nelle opzioni della dichiarazione. Resta quindi invariato il confronto con una dichiarazione già presentata. Il programma non chiede quello che non mette nei righi, come l'RT44, la rideterminazione del valore o gli altri redditi finanziari. Quelle si scrivono a mano nella scheda, dove servono.

## Un esempio con i numeri {#esempio}

Nel 2022 il T/RT archiviato chiude con una perdita cripto di 800 euro, dichiarazione definitiva. Il pulsante *Leggi dalle dichiarazioni* la aggiunge nel gruppo dei redditi finanziari: 800 euro riportabili, ultimo anno 2026.

Nel 2023 e nel 2024 le plusvalenze cripto sono 300 e 1.500 euro: sotto la soglia dei 2.000 euro non c'è plusvalenza su cui agire.

Nel 2025 la plusvalenza cripto è 2.400 euro. La perdita del 2022 **non** si usa contro di essa, perché sta nell'altro gruppo: nel gruppo cripto non c'è niente da usare e i righi sono RT57 2.400, RT88 2.400, RT89 624 e RT90 624. Se nel 2025 i derivati chiudessero con +300 euro, la perdita del 2022 ne userebbe 300 nel gruppo dei redditi finanziari, e ne resterebbero 500 per il 2026.

## Cosa la scheda non fa {#limiti}

- Non scrive sul modulo della dichiarazione che presenti, né i residui di RT105. Il PDF del quadro RT stampa RT43, RT88, RT89, RT45, RT90 e RT112 solo quando non mancano risposte (vedi [I righi nei PDF dei quadri](le-mie-dichiarazioni.html#pdf)).
- Per il 2023 e il 2024 il PDF stampa il risultato delle cripto (RT33 e RT94 colonna 5 nel 2023, RT105 colonna 5 nel 2024) solo per la parte oltre i 2.000 euro, con la stessa regola della scheda, e lascia vuoti i righi di un anno sotto soglia. Per il 2023 il testo del modulo si può leggere come tutto o niente, e il programma segue la Circolare 30/E. La nota in coda al PDF lo dice, e per il 2024 la riga «Plusvalenze Cripto-Attività» sotto il modulo riporta il risultato senza la soglia.
- Per i redditi finanziari calcola RT52, RT71, RT72, RT73, RT15, RT74 e il credito di RT111 solo per il 2024 e il 2025. Non conta RT5, RT14 né la rideterminazione del valore. Il rigo RT13 non lo calcola: tiene le minusvalenze del gruppo e propone quanto usare. Le istruzioni 2026 del rigo RT13 parlano di una quota del 76,92 per cento per le minusvalenze di RT102, mentre quelle del 2025 la riferiscono alle perdite del vecchio regime, realizzate fino al 30 giugno 2014: la scheda usa le minusvalenze per intero.
- Non calcola i righi dell'imposta dal 2026, per le due aliquote.
- Non conosce le minusvalenze certificate dagli intermediari, che vanno in un altro rigo.
- Non compensa le perdite fino al 2022 con altri redditi diversi di natura finanziaria.
- Non distingue, dentro lo stesso anno, le cessioni prima del 2025 da quelle dal 2025.
- Non conosce come si compensano le due aliquote dal 2026.
- Non sa se hai usato la rideterminazione del valore: le perdite che nascono da un valore rideterminato non si riportano.
- Non ha un controllo sulle dichiarazioni integrative.

## Le fonti {#fonti}

- Articolo 68, comma 9-bis, del TUIR, nel testo del 2023 e in quello dal 2025, e il comma 25 della legge di bilancio 2025
- Legge di bilancio 2023, commi 126, 127 e 136
- Circolare dell'Agenzia delle entrate 30/E del 2023, parte sul riporto delle minusvalenze e sul regime transitorio
- Istruzioni del modello Redditi Persone fisiche 2026, fascicolo 2, righi RT43, RT45, RT57, RT88, RT89, RT90 e RT105
