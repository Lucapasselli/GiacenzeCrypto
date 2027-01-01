package com.giacenzecrypto.giacenze_crypto;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

/**
 * Raccordo documentale (17/12/2026): collega un file (l'estratto CSV di un exchange) ai movimenti che l'archivio ha già, anche
 * quando sono arrivati da un'altra strada (l'API, un altro file), così il documento che li dimostra finisce fra gli originali di
 * una dichiarazione senza reimportare niente.
 *
 * <p>Il file si legge con la <b>stessa configurazione di importazione</b> ({@link ProvaConfigurazioneImport#LeggiMovimenti}: solo i
 * prezzi già salvati, che servono a dividere come l'importazione gli scambi con più monete, niente scritto in archivio) e ogni movimento che ne esce si cerca in archivio con la <b>stessa chiave
 * della deduplica</b> ({@link Importazioni#F_riconosciMovimenti}), uno a uno: una riga che porta a più movimenti, o più righe
 * che portano allo stesso, non collegano niente e si contano come ambigue. Per la stessa ragione il nome dell'exchange e il fuso
 * devono essere quelli usati importando: sono parte della chiave.
 *
 * <p>Il documento si collega come <b>supporto</b> alla sola riga riconosciuta ({@link DocumentiFonte#AggiungiSupporto}), mai
 * come origine e mai al suo gruppo {@code [20]}, come per i giustificativi ({@link Principale_Giustificativi}): si toglie quando
 * si vuole e non cambia chi è l'origine di un movimento. Il campo {@code [41]} è fuori da {@code Impronta()}, quindi niente
 * ricalcolo né golden master. Le modifiche restano in memoria fino a Salva.
 *
 * <p>L'idea (leggere l'estratto con lo stesso importatore e riconoscere i movimenti in archivio senza scrivere) viene dal
 * lavoro di Tax Rebirth (sorgenti condivisi con licenza MIT, vedi THIRD-PARTY-LICENSES.md): il codice è riscritto sulle strutture di
 * questo programma. Non si porta la prova del costo (se un acquisto è documentato nella quantità e nel costo) né il formato
 * nativo dell'app Crypto.com, solo le configurazioni JSON.
 *
 * <p>Nello stile delle estrazioni recenti: metodi {@code static}, nessun campo Swing, nessun riferimento a {@link Principale}
 * oltre alla mappa dei movimenti.
 */
public final class Principale_RaccordoDocumentale {

    private Principale_RaccordoDocumentale() {
    }

    /**
     * Cosa ha trovato l'analisi di un file. Non ha scritto niente.
     *
     * @param csv il file
     * @param errore perché il file non si è potuto analizzare, {@code null} se l'analisi è riuscita
     * @param righeLette righe del file lette dall'importatore
     * @param scartate righe che l'importatore ha scartato leggendo (le stesse che scarterebbe importando)
     * @param ricostruiti movimenti che l'importazione scriverebbe per questo file
     * @param daCollegare i movimenti dell'archivio riconosciuti uno a uno, già collegati o no
     * @param nuovi quanti di questi non hanno ancora il documento (né come origine né come supporto)
     * @param ambigui righe del file che non si possono abbinare a un solo movimento
     */
    public record Analisi(File csv, String errore, int righeLette, int scartate, int ricostruiti, List<String[]> daCollegare,
            int nuovi, int ambigui) {

        /** @return i movimenti riconosciuti che avevano già il documento */
        public int giaCollegati() {
            return daCollegare.size() - nuovi;
        }

        /** @return i movimenti ricostruiti senza nessun movimento in archivio a cui abbinarli (e non ambigui) */
        public int senzaCorrispondenza() {
            return Math.max(0, ricostruiti - daCollegare.size() - ambigui);
        }

        /** @return il resoconto in poche righe, che dice l'effetto */
        public String testo() {
            StringBuilder sb = new StringBuilder(csv == null ? "" : csv.getName()).append("\n");
            if (errore != null) return sb.append(errore).toString();
            sb.append("Righe lette ").append(righeLette).append(", scartate in lettura ").append(scartate)
                    .append(", movimenti ricostruiti ").append(ricostruiti).append("\n");
            sb.append("Riconosciuti in archivio ").append(daCollegare.size()).append(": da collegare ").append(nuovi)
                    .append(", già collegati ").append(giaCollegati()).append("\n");
            sb.append("Ambigui, non collegati ").append(ambigui).append(", senza corrispondenza in archivio ")
                    .append(senzaCorrispondenza());
            return sb.toString();
        }
    }

    /**
     * Cosa ha fatto il collegamento.
     *
     * @param idDocumento il documento, {@code 0} se non è stato possibile conservarlo
     * @param nuovoDocumento {@code true} se il file è stato archiviato adesso
     * @param collegati movimenti che hanno ricevuto il documento adesso
     */
    public record Collegamento(int idDocumento, boolean nuovoDocumento, int collegati) {
    }

    /** @return le configurazioni di importazione tra cui scegliere, ordinate per nome */
    public static List<File> Configurazioni() {
        return Importazioni_Gestione.elencoConfigurazioniImport();
    }

    /** @return il nome dell'exchange che la configurazione fissa, vuoto se lo sceglie chi importa */
    public static String ExchangeFissato(File configurazione) {
        try {
            String nome = ImportazioneGenerica.ConfigurazioneImport.carica(configurazione.getAbsolutePath()).nomeExchange;
            return nome == null ? "" : nome.trim();
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            return "";
        }
    }

    /**
     * Il fuso con cui l'importazione vera leggerebbe il file ({@link ProvaConfigurazioneImport#FusoPerFile}).
     *
     * @return il fuso, {@code null} se non è nella configurazione né nel nome del file e va chiesto
     */
    public static String FusoProposto(File configurazione, File csv) {
        try {
            String fuso = ImportazioneGenerica.ConfigurazioneImport.carica(configurazione.getAbsolutePath()).fuso;
            return ProvaConfigurazioneImport.FusoPerFile(fuso, csv.getName());
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            return null;
        }
    }

    /** @return i nomi dei wallet ({@code [3]}) dei movimenti in archivio, per suggerire quello da usare */
    public static List<String> NomiExchangeInArchivio() {
        TreeSet<String> nomi = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (v != null && v.length > 3 && !Funzioni.noData(v[3])) nomi.add(v[3].trim());
        }
        return new ArrayList<>(nomi);
    }

    /**
     * Legge il file come l'importazione e lo confronta con l'archivio. Non scrive niente.
     *
     * @param configurazione la configurazione con cui il file è stato importato
     * @param nomeExchange il nome dell'exchange usato importando, vuoto se lo fissa la configurazione
     * @param fuso il fuso usato importando, vuoto se lo fissa la configurazione
     */
    public static Analisi Analizza(File configurazione, File csv, String nomeExchange, String fuso) {
        ProvaConfigurazioneImport.Lettura lettura = ProvaConfigurazioneImport.LeggiMovimenti(configurazione, csv, nomeExchange, fuso, true);
        if (lettura.errore() != null) return new Analisi(csv, lettura.errore(), 0, 0, 0, List.of(), 0, 0);
        return Confronta(csv, lettura, Principale.MappaCryptoWallet.values(), DocumentiFonte.IdArchiviato(csv));
    }

    /**
     * Il confronto con i movimenti dati, separato dalla lettura per poterlo provare senza file.
     *
     * @param idDocumento il documento con il contenuto del file se è già archiviato, {@code 0} altrimenti: serve a contare i
     *        movimenti che lo hanno già
     */
    static Analisi Confronta(File csv, ProvaConfigurazioneImport.Lettura lettura, Collection<String[]> archivio, int idDocumento) {
        Importazioni.CorrispondenzeNative esito = Importazioni.F_riconosciMovimenti(lettura.movimenti(), archivio);
        List<String[]> riconosciuti = new ArrayList<>(esito.collegamenti().keySet());
        riconosciuti.sort((a, b) -> a[0].compareToIgnoreCase(b[0]));
        int nuovi = 0;
        for (String[] v : riconosciuti) {
            if (idDocumento <= 0 || v.length <= 41 || !DocumentiFonte.Collegato(v[41], idDocumento)) nuovi++;
        }
        return new Analisi(csv, null, lettura.righeLette(), lettura.scartate(), lettura.movimenti().size(), riconosciuti,
                nuovi, esito.righeAmbigue().size());
    }

    /**
     * Conserva il file fra i documenti e lo collega ai movimenti riconosciuti, come supporto. Ripetere il raccordo con lo stesso
     * file non duplica niente: il documento si riconosce dall'impronta e un movimento che lo ha già non cambia.
     *
     * @param analisi l'esito di {@link #Analizza}; se non riconosce nessun movimento non si archivia niente
     * @param configurazione la configurazione usata per leggerlo, descrive l'origine del documento
     */
    public static Collegamento Collega(Analisi analisi, File configurazione) {
        if (analisi.errore() != null || analisi.daCollegare().isEmpty()) return new Collegamento(0, false, 0);
        DocumentiFonte.Registrazione registrazione = DocumentiFonte.Registra(analisi.csv(), DocumentiFonte.TIPO_CSV,
                configurazione.getName());
        if (registrazione.Id <= 0) return new Collegamento(0, false, 0);
        int collegati = 0;
        for (String[] v : analisi.daCollegare()) {
            //L'archivio può essere cambiato fra l'analisi e il collegamento: si collega solo la riga che c'è ancora
            if (Principale.MappaCryptoWallet.get(v[0]) != v) continue;
            if (DocumentiFonte.AggiungiSupporto(v, registrazione.Id)) collegati++;
        }
        if (registrazione.Nuovo && collegati == 0) {
            DocumentiFonte.Annulla(registrazione.Id);
            return new Collegamento(0, false, 0);
        }
        return new Collegamento(registrazione.Id, registrazione.Nuovo, collegati);
    }
}
