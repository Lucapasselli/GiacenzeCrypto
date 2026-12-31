# Licenze di terze parti

Giacenze Crypto è distribuito sotto licenza MIT (vedi `LICENSE`). Il jar
eseguibile (`jar-with-dependencies`) include però anche il codice delle
librerie di terze parti elencate qui sotto, ciascuna con la propria licenza
originale, che resta invariata indipendentemente dalla licenza scelta per il
codice proprio dell'applicazione.

Elenco verificato sui metadati POM ufficiali in data 2026-07-24 (versione
1.0.58) — dettagli e metodo di verifica in
`Documentazione/Analisi_Compatibilita_GPL.md`.

## Dipendenze dirette

| Libreria | Versione | Licenza |
|---|---|---|
| okhttp (Square) | 4.9.3 | Apache License 2.0 |
| flatlaf / flatlaf-extras | 3.5.4 / 3.6 | Apache License 2.0 |
| gson (Google) | 2.12.1 | Apache License 2.0 |
| jcalendar (Toedter) | 1.4 | GNU Lesser General Public License 2.1 |
| json (org.json / JSON-java) | 20250107 | Public Domain |
| openpdf (LibrePDF) | 2.0.3 | GNU Lesser General Public License 2.1 |
| fastexcel (dhatim) | 0.18.4 | Apache License 2.0 |
| H2 Database | 2.2.224 | Mozilla Public License 2.0 (opzione scelta tra MPL 2.0 / EPL 1.0 dual-license) |
| jsoup | 1.13.1 | MIT License |

`org.junit.jupiter:junit-jupiter` (Eclipse Public License 2.0) è usato solo in
fase di test (`scope=test`) e non viene distribuito nel jar finale.
Lo stesso vale per `bcprov-jdk15to18` (Bouncy Castle Licence), che fino alla
versione 1.0.65 entrava nel jar insieme a bitcoinj-core: dal 2026-10-22
bitcoinj, guava, protobuf e le loro dipendenze non fanno più parte del
programma (gli indirizzi Bitcoin si ricavano con il solo JDK), e jdatepicker,
che non era usato, è stato tolto.

## Dipendenze transitive incluse nel jar-with-dependencies

| Libreria | Versione | Trascinata da | Licenza |
|---|---|---|---|
| okio (Square) | 2.8.0 | okhttp | Apache License 2.0 |
| kotlin-stdlib / kotlin-stdlib-common | 1.4.10 / 1.4.0 | okio | Apache License 2.0 |
| org.jetbrains:annotations | 13.0 | kotlin-stdlib | Apache License 2.0 |
| error_prone_annotations (Google) | 2.36.0 | gson | Apache License 2.0 |
| opczip (rzymek) | 1.2.0 | fastexcel | Apache License 2.0 |
| jsvg (weisj) | 1.4.0 | flatlaf-extras | MIT License |

## Componenti scaricati a runtime (non bundlati nel jar)

Al primo utilizzo delle funzioni CCXT, `CcxtInterop.java` scarica un binario
Node.js e installa il pacchetto npm `ccxt`, eseguendoli come processo esterno
separato (non linkati nel jar Java):

| Componente | Licenza |
|---|---|
| Node.js | MIT License |
| ccxt | MIT License |

## Contributi di altri sviluppatori

| Contributo | Origine | Licenza |
|---|---|---|
| Idea del *Raccordo documentale* (leggere un estratto con l'importatore, riconoscere i movimenti già in archivio con la stessa chiave della deduplica, collegare il file come documento): `Principale_RaccordoDocumentale`, `Importazioni.F_riconosciMovimenti` | Tax Rebirth, fork indipendente di Giacenze Crypto 1.0.66.09, sorgenti condivisi dal suo sviluppatore nel dicembre 2026 | MIT License |
| Idea della *Copertura per rapporto* (per ogni conto indicato sugli estratti, i giorni dell'anno coperti dai periodi attestati e le lacune): `Principale_CoperturaRapporti`, `GUI_CoperturaRapporti`. Il periodo è quello scritto dall'utente sul documento | Tax Rebirth, fork indipendente di Giacenze Crypto 1.0.66.09, sorgenti condivisi dal suo sviluppatore nel dicembre 2026 | MIT License |
| Idea della *Quadratura per cessione* (per ogni vendita, quantità, costo e guadagno scritti sulla riga confrontati con i lotti usciti dalla pila): `Principale_QuadraturaCessioni`, foglio *Lotti per cessione* di `Principale_Dichiarazioni.RT_CreaExcel`. Riscritta sulle strutture di questo programma, che legge i lotti già registrati dal motore | Tax Rebirth, fork indipendente di Giacenze Crypto 1.0.66.09, sorgenti condivisi dal suo sviluppatore nel dicembre 2026 | MIT License |
| Idea della scheda *Versamenti* (i righi dell'F24 delle imposte sulle cripto-attività, residuo dopo i versamenti già fatti, PDF del modello sopra il modulo ufficiale, ravvedimento): `Principale_Versamenti`, `VersamentiF24`, `GUI_Versamenti_Pannello`, `Principale_F24Pdf`, `Principale_Ravvedimento`. Percentuali, tassi e codici riverificati sulle fonti ufficiali | Tax Rebirth, fork indipendente di Giacenze Crypto 1.0.66.09, sorgenti condivisi dal suo sviluppatore nel dicembre 2026 | MIT License |
| Idea del *Report in HTML* (un fascicolo dell'anno con riepilogo, riconciliazioni e lotti, da aprire fuori dal programma): `Principale_ReportHtml`, `Principale_ReportHtml_Dati`, `src/main/resources/ReportHtml/`. Scritta da zero in un solo file con stile e script propri, senza la conversione in PDF e senza le strutture del suo calcolo fiscale | Tax Rebirth, fork indipendente di Giacenze Crypto 1.0.66.09, sorgenti condivisi dal suo sviluppatore nel dicembre 2026 | MIT License |
| Idea del *registro dei riporti delle minusvalenze* (perdita per anno di origine, utilizzi per anno, residuo, scadenza a quattro anni): `Principale_Riporti`, `RiportiFiscali`, `GUI_Riporti_Pannello`, `GUI_Riporto`. Riscritta da zero sui profili, sulle tabelle e sulle dichiarazioni archiviate di questo programma, con le regole generalizzate per anno e verificate sulle fonti in `Normativa/` | Tax Rebirth, fork indipendente di Giacenze Crypto 1.0.66.09, sorgenti condivisi dal suo sviluppatore nel dicembre 2026 | MIT License |
| Idea della relazione breve dell'anno in testa al riepilogo (*L'anno in breve*): `Principale_AnnoInBreve`, `GUI_AnnoInBreve`. Contenuto, testi e calcoli sono di questo programma | Tax Rebirth, fork indipendente di Giacenze Crypto 1.0.66.09, sorgenti condivisi dal suo sviluppatore nel dicembre 2026 | MIT License |

Il codice è riscritto sulle strutture di questo programma.

