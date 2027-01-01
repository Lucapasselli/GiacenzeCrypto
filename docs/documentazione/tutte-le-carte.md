---
layout: default
title: Tutte le carte
---

# Tutte le carte

- [A cosa serve](#a-cosa-serve)
- [Da dove arrivano le spese](#da-dove)
- [Carta e anno](#carta-e-anno)
- [I movimenti](#movimenti)
- [Per esercente, per categoria, per mese](#viste)
- [Le spese che si ripetono](#ripetono)
- [Classificare le spese](#classificare)
- [Che cosa manca](#che-cosa-manca)
- [Domande frequenti](#domande)

## A cosa serve {#a-cosa-serve}

La pagina *Tutte le carte*, nel menu sotto *Carte*, mette insieme le spese di tutte le tue carte: quanto spendi, dove e con quale carta.

È una pagina **informativa**. I suoi totali non entrano nelle plusvalenze né nelle dichiarazioni, e scegliere una categoria non cambia nessun movimento.

> Gli screenshot di questo manuale usano **dati inventati**.

## Da dove arrivano le spese {#da-dove}

| Carta | Che cosa caricare | L'esercente |
|---|---|---|
| **Crypto.com** | Il file della carta esportato dall'app | È nel file |
| **ether.fi** | I movimenti del wallet della carta, da *Gestione portafogli* | Lo aggiunge il file delle spese dell'app |
| **MiniPay** | I movimenti del wallet MiniPay, da *Gestione portafogli* | Lo aggiunge il file delle spese dell'app |
| **OKX** | I movimenti del wallet della carta su X Layer, da *Gestione portafogli* | Lo aggiunge l'estratto conto mensile in PDF |
| **Nexo** | Il file delle transazioni di Nexo | È nel file |
| **Binance** | Il file delle transazioni di Binance | Il file non lo dice |

Compare anche una spesa di un altro wallet, se il movimento è classificato come *spesa con carta*.

**Carica un file** in alto apre la finestra da cui si caricano tutti. Per i dettagli di ogni carta c'è il
[manuale delle particolarità](particolarita-exchange.html). La carta Crypto.com ha anche [una pagina sua](carta-fiat-wallet-cryptocom.html), con il saldo e la
giacenza media.

## Carta e anno {#carta-e-anno}

![La pagina Tutte le carte](immagini/tutte-le-carte/01.png)

In alto c'è un riquadro per carta, con quanto hai speso e in quante spese. Con un clic si vede solo quella carta, con **Tutte** tornano tutte insieme.

A destra dei pulsanti si sceglie l'anno. **Sempre** mette insieme tutti gli anni. Se la finestra è stretta gli anni diventano un menu.

**Speso** è sempre la somma di spese, contanti prelevati e commissioni, meno i rimborsi. Le ricariche della carta non sono una spesa e non ci sono.

A destra **Quanto hai speso** mostra il conto e un grafico, mese per mese:

- la barra blu è l'anno che stai guardando, quella grigia lo stesso mese dell'anno prima,
- passandoci sopra si leggono gli importi, con un clic si apre quel mese,
- sotto c'è il confronto con l'anno prima. Per l'anno in corso si contano solo gli stessi giorni. Se dell'anno prima mancano i primi
  mesi, il confronto non si fa.

**Dove vanno** elenca le categorie dalla più costosa, con la loro parte sul totale. Con un clic si apre la categoria.

## I movimenti {#movimenti}

L'elenco comincia dal più recente. Le uscite sono negative, i rimborsi e le ricariche hanno il più e sono in verde.

Il campo **Cerca** trova un esercente, una carta o una categoria. Sotto l'elenco si legge quanti movimenti restano e quanto hai speso in tutto. La ricerca non
cambia i riquadri in alto e le schede a destra. Anche il titolo di ogni colonna ha un filtro, con il tasto destro.

A destra c'è il movimento selezionato, con la categoria e quanto hai speso in tutto da quell'esercente. **Tutti i** apre i suoi movimenti. Con un doppio clic
su una riga si vede tutto quello che il file o il movimento dicono.

Quando la spesa è in cripto ci sono anche:

- **È uscito**: la moneta e la quantità uscite dal wallet,
- **Plusvalenza**: quella che il programma ha calcolato per il movimento. Una spesa in cripto è una vendita,
- **Costo del cambio**: quanto valeva la cripto uscita in più dell'importo addebitato. C'è solo se hai caricato il file della carta. Se è negativo il cambio è
  stato a tuo favore,
- **Movimento**: apre il dettaglio completo.

Con la carta OKX una spesa può uscire dal wallet in più volte: prima l'USDG libero, poi il resto in aXlrUSDG. Se hai caricato l'estratto conto è comunque
**una riga sola**, con l'importo intero, e conta come una spesa. A destra **Uscita dal wallet in 2 volte** elenca i movimenti, ognuno con il suo orario, la
moneta e il valore: con un clic si apre il dettaglio. Plusvalenza e costo del cambio sono la somma. Nella pagina *Transazioni* i movimenti restano separati,
perché sono monete diverse, ognuna con il suo costo.

## Per esercente, per categoria, per mese {#viste}

![Le spese raggruppate per esercente](immagini/tutte-le-carte/02.png)

I pulsanti sopra l'elenco raggruppano le spese. Sotto ci sono i movimenti del gruppo selezionato.

- **Per esercente**: dal più costoso, anche quando hai pagato con carte diverse. A destra c'è quanto spendi in media e con quale carta. Un rimborso sta con le
  spese dello stesso esercente e le riduce.
- **Per categoria**: sotto si vedono gli esercenti della categoria o i suoi movimenti. Con un doppio clic su un esercente si aprono i suoi.
- **Per mese**: spese, rimborsi, contanti e ricariche di ogni mese. *Dove vanno* diventa quello del mese selezionato.

Le spese di cui non si conosce l'esercente stanno insieme, in *Esercente non indicato*. I prelievi e le commissioni stanno in *Contanti e commissioni*.

## Le spese che si ripetono {#ripetono}

In *Per esercente* un abbonamento ha l'etichetta **Ogni mese**, e a destra c'è quanto fanno in tutto al mese. Se è finito durante l'anno che stai guardando,
l'etichetta dice fino a quando, per esempio **Fino a 07/2026**, e nel totale al mese non c'è.

Il programma riconosce una spesa che si ripete quando:

- ce n'è una sola al mese, per almeno quattro mesi di fila,
- l'importo è sempre uguale o quasi: fra la più bassa e la più alta delle quattro c'è al massimo il 15%.

È finita quando un mese viene saltato, o quando l'ultima è di prima del mese scorso. Guardando un anno passato, conta la fine di quell'anno.

Per esempio un abbonamento a 9,99 € al mese che sale a 10,99 € resta un abbonamento. La spesa settimanale al supermercato non lo è.

## Classificare le spese {#classificare}

![Gli esercenti da classificare](immagini/tutte-le-carte/03.png)

Il programma riconosce da solo le catene più comuni e, quando il file della carta lo dice, il tipo di negozio. Quello che resta è in **Da classificare**, dal più
costoso. Sopra si legge quanta parte della spesa ha già una categoria.

1. A sinistra è già selezionato il primo esercente.
2. A destra fai clic sulla categoria. Vale per tutti i movimenti di quell'esercente, anche futuri e con altre carte.
3. Il programma passa da solo al prossimo.

**Altra categoria** ne crea una tua, che poi si trova anche per gli altri. **Salta** lascia l'esercente com'è. **Annulla** toglie l'ultima categoria data. Si può
fare tutto anche dalla tastiera, con Tab e Invio.

Se l'esercente non si conosce, la categoria vale solo per quella spesa.

Per cambiare una categoria già data c'è **Cambia categoria**, a destra, oppure il tasto destro su un movimento. *Torna alla categoria automatica* toglie la tua
scelta. Le categorie sono le stesse della pagina *Carta Crypto.com*.

## Che cosa manca {#che-cosa-manca}

Il riquadro **Che cosa manca**, a destra, compare solo se c'è qualcosa da sapere:

| Che cosa dice | Che cosa vuol dire |
|---|---|
| **Una spesa senza prezzo** | Il movimento non ha un valore in euro. Nell'elenco c'è scritto *senza prezzo*, e la spesa è fuori da tutti i totali. *Scrivi il prezzo che manca* apre la scelta del prezzo. Cambia il movimento, quindi può cambiare anche le plusvalenze |
| **Spese senza esercente** | Il movimento viene dalla blockchain, che non dice dove hai speso. *Carica un file* apre la finestra con il file giusto già scelto |
| **Righe senza euro** | Nel file della carta c'è una riga senza un importo in euro. Il programma non la conta |
| **Una ricarica che nel Fiat Wallet non c'è** | La carta Crypto.com ha ricevuto una ricarica in un giorno compreso nel file del Fiat Wallet, che però non ha un'uscita di quell'importo. Delle ricariche fuori da quei giorni il programma non dice niente |

## Domande frequenti {#domande}

**Perché una carta manca?**
Perché non ci sono movimenti di quella carta. Carica il suo file, o scarica i movimenti del suo wallet.

**Perché il totale di Crypto.com è diverso da quello della sua pagina?**
Le due pagine leggono le stesse righe, ma contano cose diverse. *Carta Crypto.com* mostra entrate, uscite e saldo di un periodo, qui ci sono solo le spese,
con i rimborsi già tolti.

**Le spese in cripto cambiano le tasse?**
Il movimento sì, come ogni vendita di cripto, ed è già nelle plusvalenze. Questa pagina lo mostra soltanto.
