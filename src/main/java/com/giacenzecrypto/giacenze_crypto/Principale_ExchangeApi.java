package com.giacenzecrypto.giacenze_crypto;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * La finestra <i>Exchange API</i> senza la finestra ({@link GUI_ExchangeAPI}, 26/12/2026): gli exchange che si possono collegare, che cosa non danno, e a che punto è lo
 * scaricamento di ognuno.
 */
final class Principale_ExchangeApi {

    private Principale_ExchangeApi() {
    }

    /**
     * Un exchange che si può collegare.
     *
     * @param passphrase    {@code null} se non esiste, altrimenti il suggerimento del campo
     * @param comeSiCrea    che chiave serve
     * @param nonDa         che cosa non arriva da qui, una riga per cosa. Vuoto se arriva tutto
     * @param serveIlFile   le cose che mancano si caricano da un file: il testo del pulsante
     * @param pagina        dove si crea la chiave
     */
    record Exchange(String nome, String passphrase, boolean passphraseObbligatoria, String comeSiCrea, String nonDa, String serveIlFile, String pagina) {
    }

    static final List<Exchange> EXCHANGE = List.of(
            new Exchange("Binance", null, false, "Creane una nuova e lascia solo il permesso di lettura.",
                    "Operazioni dei bot di trading, margin e futures.\nScambi spot più vecchi di circa due anni.\nPagamenti Binance Pay più vecchi di 18 mesi.", "Carica il file delle transazioni",
                    "https://www.binance.com/it/my/settings/api-management"),
            new Exchange("Bitget", "Solo se l'hai scelta creando la chiave", false, "Va creata nella pagina Tax API, non in quella delle API normali, con il solo permesso Tax in lettura.",
                    "Futures, margin e P2P: il programma dice quanti ce ne sono, senza importarli.", null, "https://www.bitget.com/"),
            new Exchange("OKX", "Quella scelta creando la chiave", true, "Creane una nuova con il solo permesso di lettura.",
                    "Gli interessi Simple Earn più vecchi di un mese: conviene scaricare almeno una volta al mese.\nLe opzioni non sono ancora gestite.", null, "https://www.okx.com/account/my-api"));

    static Exchange Di(String nome) {
        return EXCHANGE.stream().filter(e -> e.nome().equalsIgnoreCase(nome)).findFirst().orElse(null);
    }

    /**
     * Un exchange collegato.
     *
     * @param ultimo     data e ora dell'ultimo movimento che ha, vuota se non ne ha
     * @param riparteDa  l'istante da cui parte il prossimo scaricamento, {@code "0"} per l'inizio
     * @param letto      quando è finita l'ultima lettura completa, {@code null} se non si sa
     */
    record Collegato(String nome, String chiave, String segreto, String passphrase, String gruppo, int movimenti, String ultimo, String riparteDa, Long letto, VerificaChiaviApi.Provata provata) {
    }

    /** Da dove si riparte senza nessun movimento: 01/01/2017. */
    static final long INIZIO = 1483228800000L;

    static List<Collegato> Collegati() {
        Map<String, Integer> quanti = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Map<String, String> ultimi = new TreeMap<>(String.CASE_INSENSITIVE_ORDER), partenze = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Map<Integer, Boolean> origineCsv = new HashMap<>();
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (v[3] == null) continue;
            String ora = Funzioni.getOradaID(v[0]);
            quanti.merge(v[3], 1, Integer::sum);
            ultimi.merge(v[3], ora, (a, b) -> a.compareTo(b) >= 0 ? a : b);
            //Per Binance si riparte dall'ultimo movimento che non viene da un file: i CSV non dicono fin dove l'API è stata scaricata, e partire
            //dal loro ultimo movimento lascerebbe per sempre i buchi che l'API riempie. I movimenti già presenti non rientrano (RiconciliazioneBinance)
            if (!BinanceDaFileCsv(v, origineCsv)) partenze.merge(v[3], ora, (a, b) -> a.compareTo(b) >= 0 ? a : b);
        }
        Map<String, ScarichiWallet.Lettura> letture = ScarichiWallet.Leggi();
        List<Collegato> l = new ArrayList<>();
        for (String[] r : DatabaseH2.Pers_ExchangeApi_LeggiTabella().values()) {
            String gruppo = DatabaseH2.Pers_GruppoAlias_Leggi(DatabaseH2.Pers_GruppoWallet_Leggi(r[0], true))[1];
            l.add(new Collegato(r[1], r[2] == null ? "" : r[2], r[3] == null ? "" : r[3], r[4], gruppo == null ? "" : gruppo, quanti.getOrDefault(r[0], 0), ultimi.getOrDefault(r[0], ""), partenze.getOrDefault(r[0], "0"),
                    letture.containsKey(r[0]) ? letture.get(r[0]).quando() : null, VerificaChiaviApi.Ultima(r[1], r[2] == null ? "" : r[2])));
        }
        return l;
    }

    /** Movimento di Binance importato da un file CSV. Senza un'origine nota non lo è. */
    static boolean BinanceDaFileCsv(String[] v, Map<Integer, Boolean> cache) {
        return v != null && v.length > 3 && "Binance".equalsIgnoreCase(v[3]) && DocumentiFonte.EDaFileCsv(v, cache);
    }

    /** L'istante da cui chiedere i movimenti: un secondo dopo l'ultimo che c'è. */
    static long Partenza(Collegato c) {
        return "0".equals(c.riparteDa()) ? INIZIO : FunzioniDate.ConvertiDatainLongSecondo(c.riparteDa()) + 1000;
    }

    // ------------------------------------------------------------------------------------------------ parole

    static String Quando(Long istante) {
        return istante == null ? "Non ancora registrata" : DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("Europe/Rome")).format(Instant.ofEpochMilli(istante));
    }

    static String Istante(String d) {
        return FunzioniDate.DataItaliana(d.length() >= 16 ? d.substring(0, 16) : d);
    }

    static String RiparteDa(Collegato c) {
        return "0".equals(c.riparteDa()) ? "Dall'inizio" : Istante(c.riparteDa());
    }

    /** Che cosa può fare la chiave, dall'ultima volta che è stata provata. */
    static String CheCosaPuo(Collegato c) {
        VerificaChiaviApi.Provata p = c.provata();
        if (p == null) return "Il programma non l'ha ancora provata.";
        String quando = "Provata il " + FunzioniDate.DataItaliana(p.giorno()) + ".\n";
        if (p.SolaLettura()) return quando + "Non può comprare, vendere né prelevare.";
        return quando + (p.prelievi() ? "Può anche prelevare" + (p.operazioni() ? ", comprare e vendere" : "") : "Può anche fare operazioni sul conto") + ".\nAl programma basta la lettura: puoi crearne una nuova senza altri permessi.";
    }

    /** Le ultime cifre della API key, per riconoscerla. */
    static String Coperta(String chiave) {
        return "•".repeat(12) + (chiave.length() >= 12 ? " " + chiave.substring(chiave.length() - 4) : "");
    }
}
