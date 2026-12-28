---
layout: default
title: Esportazioni
---

# Esportazioni

- [I file per Tatax](#tatax)
- [Che cosa resta fuori](#resta-fuori)
- [Le modifiche fatte a mano](#modifiche-a-mano)
- [Rimettere le modifiche](#rimettere)
- [Domande frequenti](#domande)

> Gli screenshot di questo manuale usano **dati inventati**.

La pagina è in *Opzioni – Esportazioni*. Scrive due tipi di file: i movimenti nel formato di Tatax, e l'elenco di quello che hai modificato a mano.
Esportare non cambia niente nell'archivio.

Per portare una tabella in Excel usa invece il menu del tasto destro sulla tabella, voce *Esporta Tabella in Excel*. Per una copia completa
dell'archivio c'è il [backup](pulizie-backup.html#backup).

## I file per Tatax {#tatax}

![Che cosa ci sarà nei due file, prima di crearli](immagini/esportazioni/01.png)

1. Scegli il **wallet** e l'**anno**. La tabella dice subito quanti movimenti ci saranno, e quante righe fanno.
2. Accendi **Scrivi anche i prezzi** se vuoi il valore in euro di ogni movimento. Il programma scrive i valori che ci sono già e non ne cerca di
   nuovi: dove manca, la casella resta vuota.
3. Premi **Scegli dove e crea i file**.

Nascono due file CSV con lo stesso nome, uno per gli exchange e i wallet e uno, che finisce con `_DEFI`, per i movimenti sulle piattaforme DeFi.
Il formato è quello che Tatax usava prima del 2026. Uno scambio fa due righe, una per ogni moneta.

Se in quella cartella un file con lo stesso nome c'è già, il programma lo chiede prima di sostituirlo.

## Che cosa resta fuori {#resta-fuori}

| Voce | Perché |
|---|---|
| **Token SCAM** | I depositi e i prelievi dei [token segnati come SCAM](token-scam.html). |
| **Trasferimenti interni** | Fra due parti dello stesso wallet non entra e non esce niente. |
| **Contratti derivati** | Sono contratti e non monete: uscirebbero come depositi di una moneta che non esiste. |
| **Tipi non previsti** | Il formato non ha un nome per quei movimenti. |

> Fino alla versione 1.0.67 l'esportazione poteva fermarsi senza dirlo e lasciare i file vuoti o a metà, se nell'archivio c'era una vecchia
> *Rettifica di Giacenza*. Nei file entravano anche alcuni token SCAM. Se ne hai usato uno, conviene rifarlo.

## Le modifiche fatte a mano {#modifiche-a-mano}

![L'elenco delle modifiche, con il valore di prima e quello di adesso](immagini/esportazioni/02.png)

Il riquadro **Modifiche fatte a mano** elenca i movimenti che hai cambiato, dalla modifica più recente, con il valore di prima e quello di
adesso. I pulsanti sopra la tabella mostrano solo i prezzi, le quantità, gli orari o le note. Con il tasto destro si apre il movimento.

**Scrivi il file delle modifiche** le salva in un CSV. Serve se un giorno devi reimportare tutto da capo, perché con una reimportazione quello che
hai fatto a mano si perde. Nel file ci sono anche i movimenti che hai classificato e quelli inseriti a mano. Non ci sono le eliminazioni, che il
programma non registra.

## Rimettere le modifiche {#rimettere}

**Rimetti le modifiche da un file** legge quel CSV e lo confronta con l'archivio di adesso. Prima di cambiare qualcosa mostra quante modifiche ha
ritrovato, quante ci sono già e quali non tornano, con il motivo.

Una modifica si applica solo se il movimento è ancora com'era prima che tu lo cambiassi. Se nel frattempo è diverso il programma lo dice e lo
lascia com'è.

**Fino al Salva si può annullare.**

## Domande frequenti {#domande}

**Posso aprire il file delle modifiche con Excel e cambiarlo?**
Meglio di no: il programma ritrova i movimenti dai loro codici, e un foglio di calcolo può riscrivere date e numeri.

**Dov'è finito Cancella movimenti da un elenco CSV?**
In *Opzioni – Pulizie*, con il nome *Elimina da un elenco CSV*. Vedi il [manuale](pulizie-backup.html#elenco-csv).
