---
layout: default
title: Profili, più contribuenti nello stesso programma
---

# Profili, più contribuenti nello stesso programma

- [A cosa servono](#a-cosa-servono)
- [Cosa ha ogni profilo e cosa è in comune](#comune-e-profilo)
- [La pagina Profili](#scheda-profili)
- [Creare un profilo](#creare)
- [Aprire un altro profilo](#aprire)
- [Cambiare i dati e togliere dall'elenco](#rinominare-togliere)
- [Backup e ripristino con più profili](#backup)
- [Dichiarazioni archiviate](#dichiarazioni)
- [I prezzi in comune e gli anni già dichiarati](#prezzi-comuni)
- [Riservatezza](#riservatezza)
- [Dove stanno i file](#file)

## A cosa servono {#a-cosa-servono}

Un profilo è un contribuente. Con più profili lo stesso programma tiene separati i movimenti, le opzioni, i
wallet, i documenti di origine, le dichiarazioni archiviate e i backup di persone diverse, per esempio i
componenti di una famiglia.

I prezzi di mercato già scaricati restano invece in comune: un profilo nuovo non riscarica i prezzi che un
altro ha già trovato, e la cache dei prezzi, che è la parte più grande dell'archivio, non si duplica.

Si apre **un profilo per volta**. Chi non crea profili non vede nessuna differenza: l'archivio di sempre è il
*Profilo principale*.

## Cosa ha ogni profilo e cosa è in comune {#comune-e-profilo}

| Di ogni profilo | In comune fra tutti i profili |
|---|---|
| Movimenti, wallet, gruppi wallet e periodi di detenzione | Prezzi di mercato scaricati e prezzi irrecuperabili |
| Opzioni di calcolo e preferenze | Configurazioni di importazione (anche quelle scritte a mano) |
| Prezzi inseriti a mano | Node.js e le librerie per gli exchange |
| EMoney Token, token rinominati e token SCAM | Archivio della normativa |
| Chiavi API degli exchange e degli explorer | Elenco dei chatbot di *Chiedi a IA* |
| Documenti di origine, dichiarazioni archiviate, backup | |
| Dati di Crypto.com (Fiat Wallet e carta) | |
| Tema, caratteri, dimensioni delle finestre, colonne delle tabelle | |
| Log del programma | |

Un prezzo inserito a mano resta del suo profilo: è una scelta di quel contribuente e non entra nei calcoli
degli altri.

## La pagina Profili {#scheda-profili}

I profili si gestiscono da *Opzioni – Profili*.

![La pagina Profili, con un profilo chiuso scelto a destra](immagini/profili/01.png)

La tabella mostra per ogni profilo il contribuente, quanti movimenti ha, l'ultima apertura, l'ultimo backup e lo spazio che occupa, senza quello
che è in comune come i prezzi. I riquadri in alto filtrano l'elenco:

- **Aperto adesso**: il profilo su cui stai lavorando
- **Tutti i profili**
- **Senza backup**: quelli che non ne hanno nemmeno uno nella loro cartella. Una cartella di backup esterna si conosce solo per il profilo aperto
- **Dati che mancano**: quelli a cui manca qualcosa per compilare il modello F24

A destra c'è il profilo scelto, con i dati del contribuente e i pulsanti per aprirlo, aprire la sua cartella o toglierlo dall'elenco. Un doppio
clic su una riga apre quel profilo.

Con più di un profilo il nome di quello aperto compare anche nel titolo della finestra principale, dopo il nome del programma.

## Creare un profilo {#creare}

*Nuovo profilo* apre una finestra sola. A sinistra scegli da cosa parte:

- **Vuoto**: senza movimenti, wallet e documenti, con le preferenze scelte dal profilo aperto (qui
  sotto).
- **Copia di quello aperto**: una copia completa, per esempio per provare un'opzione senza toccare l'archivio
  vero (vedi [la copia](#copia)).
- **Da un backup**: un archivio di backup, anche di un altro profilo o di un'altra installazione (vedi
  [il profilo da un backup](#da-backup)).

A destra scrivi il nome. Se c'è già un profilo con quel nome, o un dato non va bene, lo leggi accanto al campo mentre scrivi, e quello che hai
scritto negli altri campi resta.

![La finestra Nuovo profilo](immagini/profili/02.png)

### Il profilo vuoto {#vuoto}

Quattro caselle decidono cosa prendere dal profilo aperto:

- **Aspetto e finestre**: il tema, la grandezza dei caratteri, le dimensioni delle finestre, le colonne scelte nelle tabelle, la disposizione della
  *Dashboard* e il canale degli aggiornamenti (stabile o beta).
- **Opzioni di calcolo**: le opzioni delle plusvalenze, dei rewards e dei quadri W/RW e T/RT, e le
  preferenze delle schede (per esempio i microsaldi di *Giacenze a data* o la tolleranza della
  classificazione).
- **E-Money Token**: l'elenco dei token di moneta elettronica con le loro date.
- **Chiavi delle reti**: le [chiavi](reti-e-chiavi.html#chiavi) di Etherscan, Helius, Moralis e degli altri fornitori di dati.

Quello che non si copia parte dai valori predefiniti, come in un'installazione nuova. Un profilo creato senza
copiare gli EMoney Token, alla prima apertura, avvisa che la tabella degli EMoney Token è vuota.

Non si copiano mai le chiavi degli exchange, i wallet, i gruppi wallet, le cartelle scelte per il backup
esterno e le esportazioni, e gli stati legati all'archivio di un contribuente (per esempio il punto da cui
riprende lo scaricamento dei movimenti di OKX).

Le preferenze scelte vengono applicate alla prima apertura del nuovo profilo. Alla fine il programma chiede se
aprirlo subito.

### La copia del profilo aperto {#copia}

La copia contiene quello che contiene un backup del profilo aperto: movimenti, opzioni di calcolo, wallet e
gruppi wallet, periodi di detenzione, prezzi inseriti a mano, EMoney Token, token SCAM, documenti di origine,
dichiarazioni archiviate, categorie delle spese con carta e saldi ISEE scritti a mano. Una casella decide se copiare anche le chiavi API degli exchange e degli explorer.
L'aspetto (tema, finestre, colonne delle tabelle) si copia sempre.

Il programma fa il backup del profilo aperto e lo mette nella cartella del nuovo profilo: i dati entrano alla
prima apertura della copia. Se ci sono movimenti non salvati, il dialogo avvisa che la copia prende quelli
salvati sul disco.

Le dichiarazioni archiviate della copia restano segnate come generate nel profilo di origine (vedi
[Dichiarazioni archiviate](#dichiarazioni)).

### Il profilo da un backup {#da-backup}

Si sceglie il file del backup (la cartella proposta è quella dei backup del profilo aperto). Il programma
controlla che il backup si possa ripristinare su questa versione, poi chiede il nome e se copiare dal profilo
aperto l'aspetto e le chiavi degli explorer. Le chiavi contenute nel backup hanno la precedenza su quelle
copiate.

Il file del backup resta dov'è: il programma ne mette una copia nella cartella del nuovo profilo e la ripristina
alla prima apertura, con tutto quello che contiene.

Se il ripristino alla prima apertura non riesce, il profilo si apre vuoto con un avviso, e il backup resta nella
sua cartella come `ripristino-iniziale.non-riuscito.zip`, da ripristinare a mano da *Backup e ripristino*.

## Aprire un altro profilo {#aprire}

*Apri questo profilo* chiude il programma e lo riapre con il profilo scelto. Prima della chiusura, se ci sono
movimenti non salvati, il programma chiede se salvarli, come alla chiusura con la X della finestra.

Alla riapertura successiva si torna all'ultimo profilo usato.

Nelle versioni flatpak e Microsoft Store il programma non può riaprirsi da solo: dopo la scelta va chiuso e
riaperto a mano, e si apre il profilo scelto.

Se si prova ad avviare il programma una seconda volta mentre è già aperto, un messaggio lo dice, anche quando
la seconda copia userebbe un altro profilo.

## Cambiare i dati e togliere dall'elenco {#rinominare-togliere}

*Cambia i dati*, o *Completa i dati* se ne manca qualcuno, cambia il nome mostrato del profilo e i dati del contribuente. La cartella del
profilo resta la stessa. Vale anche per il *Profilo principale*.

![I dati del profilo, con un errore da correggere prima di salvare](immagini/profili/03.png)

La data e il luogo di nascita, il sesso e il domicilio servono solo a compilare il [modello F24](versamenti.html#dati-contribuente). La pagina dice
quali mancano.

Nome, cognome, codice fiscale e note si possono scrivere anche quando si crea il profilo, in tutti e tre i modi
(vuoto, copia del profilo aperto, da un backup). Nella copia sono già compilati con i dati del profilo aperto:
si cambiano se la copia è per un'altra persona.

Nome, cognome, codice fiscale e note sono facoltativi e servono a riconoscere il contribuente a cui appartiene
il profilo. Nessun calcolo li usa e non entrano nei backup. Il codice fiscale si scrive senza spazi, in maiuscolo
o minuscolo, e il programma lo salva in maiuscolo.

Se il profilo aperto ha nome e cognome, o il codice fiscale, i dati compaiono anche nelle dichiarazioni che si
generano da quel momento:
- nella copertina dei PDF dei quadri W, RW, T, RT e del prospetto DSU, e nel piede di ogni pagina di quei PDF
- nel titolo del foglio di riepilogo degli Excel dei quadri W/RW e T/RT, e in un foglio *Contribuente* dell'Excel della DSU
- nella scheda della dichiarazione archiviata, che li ricorda come erano al momento della stampa

Le note non compaiono mai nelle dichiarazioni. Una dichiarazione già archiviata non cambia se si modificano i
dati del profilo: per avere i dati nuovi bisogna generarla di nuovo.

*Togli dall'elenco* toglie un profilo dalla tabella ma **non cancella la sua cartella**, che resta sul disco con
tutti i dati e si può cancellare a mano. Il *Profilo principale* e il profilo aperto non si tolgono.

## Backup e ripristino con più profili {#backup}

Il backup (*Opzioni*, *Backup e ripristino*) salva il profilo aperto, compresi i prezzi che servono ai suoi
calcoli.

Ripristinare il backup di un profilo non toglie niente agli altri:

- i prezzi di mercato e i prezzi irrecuperabili del backup si aggiungono a quelli già presenti
- con più di un profilo, le configurazioni di importazione e l'elenco dei chatbot già presenti non vengono
  sovrascritti, si aggiungono solo quelli mancanti

Per spostare un archivio in un profilo nuovo si usa [il profilo da un backup](#da-backup).

## Dichiarazioni archiviate {#dichiarazioni}

Ogni dichiarazione archiviata ricorda in quale profilo è stata generata, e il dettaglio nella scheda
*Dichiarazioni* lo mostra.

Una dichiarazione arrivata da un altro profilo, per esempio col ripristino del backup di un altro
contribuente, è segnalata:

- nel dettaglio della dichiarazione, con la scritta *diverso dal profilo aperto*
- alla fine del ripristino, con il numero di dichiarazioni generate in un altro profilo
- nel confronto con la dichiarazione presentata, quando è stata generata in un altro profilo

Le dichiarazioni archiviate prima dei profili valgono come generate nel *Profilo principale*.

## I prezzi in comune e gli anni già dichiarati {#prezzi-comuni}

I valori già scritti nei movimenti non si ricalcolano. Alcuni calcoli però leggono i prezzi al momento, per
esempio il valore al 31/12 dei quadri W/RW e T/RT. Se un profilo scarica un prezzo che prima mancava, un quadro
di un altro profilo ricalcolato dopo può cambiare, esattamente come se quel prezzo l'avesse scaricato il
profilo stesso.

Per gli anni con una dichiarazione presentata l'etichetta rossa del quadro dice quali valori sono diversi
da quella presentata.

## Riservatezza {#riservatezza}

I profili separano gli archivi, ma **non li proteggono** l'uno dall'altro: non c'è una password, e chi apre la
cartella del programma può leggere tutti i profili. Una password senza cifrare movimenti, documenti e backup
sarebbe solo apparente.

Per tenere davvero separati i dati di persone diverse si usa un utente del sistema operativo per persona.

## Dove stanno i file {#file}

Il *Profilo principale* è la cartella di lavoro di sempre. I profili aggiunti stanno nella sottocartella
`Profili`, una cartella per profilo con un nome generato dal programma (per esempio `p-20261206-1a2b`), non con
il nome scelto. Il nome sta nel file `profili.json` della cartella di lavoro.

I prezzi (`prezzi.mv.db`), le configurazioni di importazione e Node.js restano nella cartella di lavoro.

All'avvio si può scegliere il profilo con l'argomento `--profilo` seguito dal nome della sua cartella (per il
*Profilo principale* `--profilo predefinito`). Un profilo che non esiste ferma il programma invece di aprirne
un altro.
