---
layout: default
title: Dettaglio, prezzo e versioni di un movimento
---

# Dettaglio, prezzo e versioni di un movimento

- [Aprire il dettaglio](#dettaglio)
- [Che cosa si legge](#che-cosa-si-legge)
- [Quanto ne avevi, prima e dopo](#prima-e-dopo)
- [Il prezzo](#prezzo)
- [Scrivere un prezzo a mano](#prezzo-a-mano)
- [Un token senza prezzo](#senza-prezzo)
- [Il prezzo di una moneta a una data](#prezzo-a-una-data)
- [Le versioni precedenti](#versioni-precedenti)
- [Rimettere com'era prima](#rimettere)
- [Domande frequenti](#domande)

> Gli screenshot di questo manuale usano **dati inventati**.

## Aprire il dettaglio {#dettaglio}

Il dettaglio di un movimento si apre con un doppio clic sulla sua riga, o con il tasto destro e *Analizza – Dettagli Movimento*. Funziona
in *Transazioni* e nelle altre pagine che elencano movimenti.

![Il dettaglio di uno scambio](immagini/dettaglio-movimento/01.png)

**Precedente** e **Successivo** seguono l'elenco da cui sei partito, con i suoi filtri e il suo ordine. Accanto c'è il posto nell'elenco, per
esempio *13 di 360*. Se il dettaglio non viene da una tabella si scorre tutto l'archivio, dal movimento più vecchio.

| Pulsante | Che cosa fa |
|---|---|
| **Modifica il movimento** | Apre la maschera del movimento. Quando la chiudi il dettaglio torna, già aggiornato. |
| **Prezzo** | Apre la finestra del [prezzo](#prezzo). |
| **Versioni** | Mostra le [versioni precedenti](#versioni-precedenti). È spento se il movimento non ha mai avuto modifiche a mano. |
| **LiFo** o **Blockchain** | I lotti del calcolo LIFO, o la transazione nel sito che mostra la blockchain. |
| **Altre azioni** | Il menu dei movimenti, con le voci che si possono usare da qui. |

Se il dettaglio si apre sopra un'altra finestra che sta lavorando sui movimenti, si può solo guardare: i pulsanti che modificano non ci sono.

## Che cosa si legge {#che-cosa-si-legge}

In alto ci sono quanto esce e quanto entra, con il tipo della moneta, il valore e la plusvalenza. Sotto si sceglie fra due viste.

**In breve** mostra:

- **Come nasce la plusvalenza**: il corrispettivo, il costo dei lotti usati e la differenza. Se la plusvalenza non c'è, dice perché. Per uno
  [scambio con più monete](transazioni-crypto.html#scambi-piu-monete) a costo unico dice anche da dove viene il costo,
- quanto avevi di ogni moneta, [prima e dopo](#prima-e-dopo),
- a destra, i movimenti della **stessa operazione** e **da dove viene** il movimento.

**Tutti i dati** elenca ogni campo del movimento, anche quelli tecnici come l'hash o gli indirizzi. Le celle si selezionano e si copiano con
Ctrl+C.

## Quanto ne avevi, prima e dopo {#prima-e-dopo}

Per ogni moneta una tabella dice la quantità, il valore e il costo di carico prima e dopo il movimento, su tre livelli: tutti i wallet, il gruppo e
il wallet. Per un movimento su una blockchain *Tutti i wallet* conta solo quella rete.

Se il wallet è su una blockchain che il programma sa leggere c'è una riga in più, **Sulla blockchain**: è in verde se coincide con l'archivio, in
rosso se è diversa. Quel numero è a fine blocco, quindi comprende anche gli altri movimenti dello stesso secondo, per esempio la commissione.

Se il costo ha accanto *solo informativo*, è un costo che il calcolo delle plusvalenze non scrive sul movimento: succede per esempio con un
trasferimento dentro lo stesso gruppo.

## Il prezzo {#prezzo}

La finestra si apre da **Prezzo** nel dettaglio, da **Scrivi il prezzo** nella scheda di un movimento che non ce l'ha, o dal menu del tasto destro con
*Prezzi – Modifica Prezzo*.

![La finestra del prezzo con una riga scelta](immagini/dettaglio-movimento/02.png)

A sinistra ci sono i prezzi trovati nell'ora prima e nell'ora dopo il movimento, i più vicini per primi:

- **Quando** dice quanto è lontana la quotazione. Oltre i 5 minuti è in arancio,
- **Per una** è il prezzo di una moneta, **Valore** quello di tutto il movimento,
- **Differenza** è rispetto al valore di adesso,
- **In uso** segna il prezzo che il movimento ha già.

Con uno scambio i prezzi sono di tutte e due le monete. I pulsanti sopra la tabella ne mostrano una sola.

Scegli una riga, e a destra vedi il valore che avrà il movimento e **che cosa cambia nelle plusvalenze**: quella del movimento, quella dell'anno e gli
altri movimenti che cambiano. Se hai già presentato la dichiarazione di quell'anno, c'è scritto. Niente si salva finché non premi
**Usa questo prezzo**.

**Cerca ancora** scarica i prezzi da tutte le fonti. **Pool e liquidità**, per i token con un indirizzo, mostra le
[pool dei DEX](calcolo-plusvalenze-opzioni.html#prezzi-pool-dex) senza cambiare niente.

## Scrivere un prezzo a mano {#prezzo-a-mano}

Sotto la tabella scegli che cosa stai scrivendo, **Tutto il movimento** o il prezzo di **1** moneta, poi l'importo e se è in euro o in dollari.

Accanto il programma dice subito come lo ha letto, per esempio *1.715,00 € in tutto, cioè 2.858,33 € per 1 ETH*. Il punto e la virgola
separano tutti e due i decimali, quindi i numeri da mille in su si scrivono senza punto. Se scrivi `1.710`, che si può leggere in due modi, alla conferma il
programma chiede se intendi 1,71 o 1710.

Per i dollari vale il cambio di Banca d'Italia di quel giorno.

## Un token senza prezzo {#senza-prezzo}

Se nessuna fonte conosce il token in quel momento la tabella è vuota. Hai tre possibilità:

- **Cerca in tutte le fonti**, che guarda anche le pool dei DEX,
- scrivere tu il prezzo,
- **Non vale niente**, se il token non ha davvero un valore. Il movimento prende un prezzo di zero e non è più fra gli errori da correggere.

## Il prezzo di una moneta a una data {#prezzo-a-una-data}

La stessa finestra si apre da *Giacenze a data*, *Valori e bollo* e *Plusvalenze* quando il prezzo non è di un movimento ma di una moneta in un certo
giorno. In quel caso vale ovunque serva il prezzo di quella moneta a quell'ora. I movimenti che hanno già un prezzo non cambiano.

## Le versioni precedenti {#versioni-precedenti}

Ogni volta che modifichi un movimento a mano, il programma conserva com'era prima. **Versioni** nel dettaglio le mostra in ordine di tempo.

![Le versioni precedenti di un acquisto](immagini/dettaglio-movimento/03.png)

A sinistra ci sono le modifiche, dalla più recente. A destra, per quella scelta, solo i campi che ha cambiato, prima e dopo. **Tutto il movimento** mostra
anche gli altri.

- **Adesso** confronta il movimento di oggi con quello dell'inizio.
- **Com'era all'inizio** è il movimento prima di ogni modifica.
- Se il movimento nasce da un'**unione**, si vedono tutti i movimenti di partenza.

Le classificazioni non lasciano una versione: si annullano dalla finestra di [classificazione](classificazioni-movimenti.html).

## Rimettere com'era prima {#rimettere}

**Rimetti il prezzo di prima**, la quantità o le note riporta il movimento a com'era prima di quella modifica. Tornano solo i campi che quella modifica aveva cambiato, e
prima di premere vedi che cosa cambia nelle plusvalenze.

Anche questo passaggio entra nell'elenco, quindi puoi tornare indietro di nuovo.

Non si può fare da qui quando la modifica ha cambiato la data, il wallet, il tipo o la moneta, o quando la quantità è legata ad altri movimenti. In quei casi la finestra
lo dice, e si usa **Modifica**.

Come ogni altra modifica, diventa definitiva con *Salva*.

## Domande frequenti {#domande}

**Il pulsante Versioni è spento.**
Il movimento non ha mai avuto modifiche a mano, oppure sono state fatte prima che il programma le conservasse.

**Ho cambiato il prezzo e la plusvalenza è la stessa.**
Succede con un movimento che non realizza, per esempio uno scambio fra due cripto-attività: il suo valore non entra nel conto. La finestra lo dice prima di confermare.

**Perché cambia anche un altro movimento?**
Il valore di quello che entra può diventare il costo di carico della moneta. Quando la vendi, la plusvalenza parte da quel costo.

**Posso cambiare il prezzo di più movimenti insieme?**
Da qui no. Con più righe scelte, il menu del tasto destro ha *Ricalcola Prezzi* e *Conferma che il token non ha prezzo*.

[Torna alla documentazione](index.html)
