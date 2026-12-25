---
layout: default
title: Gestione documentale
---

# Gestione documentale

- [A cosa serve](#a-cosa-serve)
- [Dove si trova](#dove-si-trova)
- [Che cosa conserva il programma](#che-cosa-conserva)
- [L'elenco dei documenti](#elenco)
- [Che cosa vuol dire lo stato](#stato)
- [Il documento scelto](#documento-scelto)
- [Contenuto e movimenti per wallet](#contenuto)
- [Eliminare un documento](#eliminare)
- [I movimenti senza documento](#senza-documento)
- [Domande frequenti](#domande)

## A cosa serve {#a-cosa-serve}

Ogni volta che importi un file o scarichi dei movimenti, il programma **conserva una copia** di quello che ha letto e la collega ai
movimenti. Questa scheda le elenca tutte. Serve a sapere da dove arriva un movimento, a riaprire il file di allora, a esportarlo e a
capire che cosa succede se lo elimini.

> Gli screenshot di questo manuale usano **dati inventati**.

## Dove si trova {#dove-si-trova}

Nella scheda **Analisi Crypto – Gestione Documentale**. Ci si arriva anche da *Opzioni – Export*, con il pulsante *Gestione dei
documenti di origine dei movimenti*. Il pulsante **Guida** in alto a destra apre questo manuale.

![La scheda con un file CSV selezionato](immagini/gestione-documentale/01.png)

- **In alto** c'è un riquadro per ogni tipo di documento, con quanti sono e quanti movimenti hanno. Con un clic l'elenco mostra solo
  quel tipo. L'ultimo riquadro, *Senza documento*, mostra invece i [movimenti senza documento](#senza-documento).
- **A sinistra** ci sono i documenti e, sotto, il contenuto di quello selezionato.
- **A destra** c'è il documento selezionato: i suoi dati, a che cosa serve e che cosa succede eliminandolo.

## Che cosa conserva il programma {#che-cosa-conserva}

| Riquadro | Che cosa contiene |
|---|---|
| **File caricati** | I CSV importati, gli estratti in PDF che il programma legge e i file [raccordati](export-import-csv.html#raccordare-un-estratto). |
| **Exchange** | Le risposte ricevute dagli exchange con la chiave API. La chiave non viene mai scritta nel documento. |
| **Blockchain** | Le letture dei wallet dalla blockchain. |
| **Giustificativi** | Gli estratti conto e le note dei [Giustificativi acquisti](giustificativi-acquisti.html), e le quietanze dei [Versamenti](versamenti.html). |

I file sono conservati compressi nella cartella `DocumentiFonte` e fanno parte dei backup.

## L'elenco dei documenti {#elenco}

| Colonna | Che cosa mostra |
|---|---|
| **Documento** | Il nome del file. Uno scarico ha per nome la sua data, e l'ora se ce n'è più di uno nello stesso giorno. |
| **Arriva da** | *CSV*, *PDF*, *API*, *Blockchain*, *Giustificativo*, *Nota* o *Quietanza*. |
| **Exchange o wallet** | Dove si trovano i suoi movimenti. Per un estratto conto senza movimenti è il conto che hai indicato. |
| **Importato il** | Quando è entrato nel programma. |
| **Dal** e **Al** | Il primo e l'ultimo movimento. Per un giustificativo è il periodo che hai scritto tu. |
| **Movimenti** | Quanti movimenti ne nascono. Se non ne nasce nessuno, quanti vi sono collegati. |
| **Stato** | A che cosa serve oggi. |

I pulsanti sopra l'elenco mostrano solo i documenti **con movimenti**, quelli **solo collegati** o quelli **senza movimenti**. *Cerca*
guarda il nome, il tipo e il wallet. Su una finestra stretta qualche colonna si nasconde: le stesse informazioni si leggono a destra.

**Movimenti e collegati** sono due cose diverse. Un movimento *nasce* da un documento quando è stato importato da lì. È solo
*collegato* quando arriva da un'altra parte e il documento lo spiega o lo conferma, come l'estratto di una carta, il dettaglio di un Dual
Investment o un estratto conto messo a giustificare un acquisto.

## Che cosa vuol dire lo stato {#stato}

| Stato | Che cosa vuol dire |
|---|---|
| **Ha movimenti** | Ne nasce almeno un movimento dell'archivio. |
| **Collegato** | Non ne nascono movimenti, ma ne spiega o ne conferma qualcuno. |
| **Versamento F24** | È la quietanza di un versamento. |
| **Estratto conto** | Copre un periodo di un conto, nella vista [Conti ed estratti](giustificativi-acquisti.html#copertura). |
| **Righe da recuperare** | Contiene righe che all'importazione non sono state riconosciute. Il programma può recuperarle solo da qui. |
| **Usato dal programma** | Non ha movimenti ma il programma lo legge ancora. Sono gli scarichi di OKX, da cui [Giacenze a data](giacenze-a-data.html) ricava i saldi, e i file di Nexo, da cui si leggono le spese della carta e la Credit Line. |
| **Senza movimenti** | Nessun movimento viene da qui e niente lo usa. |
| **Copia mancante** | Il file conservato non c'è più nella cartella. Restano solo i suoi dati. |

Un documento resta senza movimenti quando un'importazione è stata annullata o rifatta. A destra si legge quanti ne aveva dati allora.

## Il documento scelto {#documento-scelto}

- **Apri una copia** apre il documento con il programma del computer. È sempre una copia: l'originale non cambia. Funziona anche il
  doppio clic sull'elenco.
- **Vedi i movimenti** apre *Transazioni Crypto* con i soli movimenti di quel documento, compresi quelli collegati. Il pulsante *Azzera
  tutti*, accanto ai filtri attivi, riporta tutto com'era, comprese le date in alto.
- **Esporta** scrive una copia, non compressa, nella cartella che scegli.
- **Elimina** è spiegato [qui sotto](#eliminare).

Per una quietanza c'è *Vai a Versamenti*, per un giustificativo senza movimenti *Vai a Giustificativi acquisti*.

Con Ctrl o Maiusc si selezionano **più documenti**, da esportare o eliminare insieme.

## Contenuto e movimenti per wallet {#contenuto}

**Contenuto** mostra il documento senza aprirlo:

- di un file CSV le prime 200 righe, come sono scritte nel file, date e numeri compresi
- di uno scarico l'elenco delle richieste, con l'ora, il servizio e quante righe ha risposto. Per leggere le risposte si apre la copia
- di una nota il testo

I PDF e le immagini si aprono con *Apri una copia*.

**Per wallet** dice quanti movimenti ha il documento su ogni exchange o wallet, e di che periodo. Una lettura dalla blockchain ne ha
spesso più di uno. Con un doppio clic su una riga si vedono i movimenti di quel wallet.

![Una lettura della blockchain con tre reti](immagini/gestione-documentale/02.png)

## Eliminare un documento {#eliminare}

Il riquadro **Se lo elimini** dice che cosa succede prima di premere il pulsante, e la conferma lo ripete.

| Il documento | Che cosa succede |
|---|---|
| Ha dei movimenti suoi | Spariscono anche i movimenti, insieme a quelli che il programma ha generato da loro. Le conferme sono due. |
| Ha solo movimenti collegati | I movimenti restano e perdono solo il collegamento. |
| È la quietanza di un versamento | Il versamento resta, senza quietanza. |
| È un estratto di un conto | Il suo periodo non risulta più coperto da quell'estratto. |
| Contiene righe non riconosciute | Non si potranno più recuperare. |
| È uno scarico di OKX, o un file di Nexo | Il programma non lo legge più per i saldi di OKX o per le spese di Nexo. |
| Non lo usa niente | Non cambia nulla, il file non si può più recuperare dal programma. |

Se l'eliminazione tocca dei movimenti è **provvisoria**: con *Annulla*, in *Transazioni Crypto*, tornano i movimenti e il documento.
Diventa definitiva con *Salva*. Se non tocca nessun movimento è invece **immediata**.

Un documento con i suoi movimenti si elimina **uno alla volta**. Più documenti insieme si eliminano solo se da nessuno nascono
movimenti.

## I movimenti senza documento {#senza-documento}

Il riquadro **Senza documento** conta i movimenti importati che non dicono da quale file arrivano, wallet per wallet. Di solito sono
stati importati quando il programma non conservava ancora i documenti. I movimenti ci sono tutti e i calcoli non cambiano.

![I movimenti di cui non è conservato il documento](immagini/gestione-documentale/03.png)

La colonna *A mano o generati* conta a parte i movimenti scritti a mano e quelli creati dal programma, che un file non ce l'hanno.

Se hai ancora l'estratto CSV di quel periodo, **Raccorda un estratto** lo collega ai movimenti che ci sono già. Non cambia nessun valore
e non crea doppioni. Il [raccordo](export-import-csv.html#raccordare-un-estratto) funziona con i CSV degli exchange che si importano con
una configurazione. Non vale per i file di Crypto.com né per i wallet on-chain, i cui movimenti si controllano con il loro hash
nell'explorer.

## Domande frequenti {#domande}

**Ci sono molte letture della blockchain senza movimenti. Posso eliminarle?**
Se lo stato è *Senza movimenti* niente le usa, ed eliminandole non cambia nulla. Il pulsante *Senza movimenti* le mostra tutte: controlla
lo stato, perché nello stesso elenco ci sono anche quietanze ed estratti conto.

**Ho importato due volte lo stesso file e ne vedo uno solo.**
Il programma riconosce un file con lo stesso contenuto e non lo conserva due volte.

**Il numero dei movimenti è diverso da quello che diceva l'importazione.**
Qui si contano i movimenti che ci sono oggi. Se ne hai cancellati, uniti o separati, il numero cambia.

**I documenti entrano nella dichiarazione?**
Quando prepari una dichiarazione il programma chiede quali documenti di origine copiare nella sua cartella. Vedi [Le mie
dichiarazioni](le-mie-dichiarazioni.html).
