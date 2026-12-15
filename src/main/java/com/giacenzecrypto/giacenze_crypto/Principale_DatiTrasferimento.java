package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * L'hash dei depositi e dei prelievi on-chain degli exchange che non lo portano nei movimenti (OKX, Binance da CSV), preso
 * dallo storico che l'exchange stesso espone via API, così che {@link Principale_GirocontiAutomatici} possa provare il
 * trasferimento (regola B).
 *
 * <p>I bills di OKX hanno un {@code billId} che non è un hash, e i CSV di Binance non hanno né hash né indirizzo. Lo storico
 * dei trasferimenti ({@code asset/deposit-history}, {@code capital/deposit/hisrec}...) ha {@code txId}. Qui ogni record si
 * abbina a un movimento <b>non classificato</b> già in archivio (solo quelli servono: un trasferimento già classificato non ha
 * bisogno di prove), e l'hash si scrive <b>solo nella nota {@code [21]}</b> come {@code Trans ID : <hash>}, la stessa forma del
 * Crypto.com App. Mai in {@code [24]} (per OKX è il {@code billId}, chiave della deduplica), mai un indirizzo.</p>
 *
 * <p>Abbinamento, tutto o niente per riga: stessa moneta, stesso exchange, verso uguale e <b>un solo</b> record compatibile
 * (e quel record compatibile con una sola riga). La quantità decide, il tempo è una finestra: deposito = quantità uguale;
 * prelievo = il record riporta il netto, quindi la riga vale fra il netto e il netto più la commissione di rete. Scrive solo
 * se la nota non ha già un hash: rilanciarlo non cambia nulla. La nota non entra in {@code Impronta()}: nessun ricalcolo.</p>
 */
public final class Principale_DatiTrasferimento {

    private Principale_DatiTrasferimento() {
    }

    /** Finestra fra l'istante del record dell'exchange e quello della riga: il bill e lo storico datano lo stesso fatto a pochi minuti. */
    static final long FINESTRA_MS = 2L * 60 * 60 * 1000;

    /** Testo che precede l'hash nella nota (stessa forma delle righe del Crypto.com App). */
    static final String PREFISSO_NOTA = "Trans ID : ";

    /** Lunghezza minima perché un {@code txId} sia un hash (esclude id interni dell'exchange, trasferimenti fra conti). */
    private static final int LUNGHEZZA_MIN_HASH = 40;

    /**
     * Un record dello storico dei trasferimenti di un exchange.
     * @param deposito vero per un deposito, falso per un prelievo
     * @param quantita importo netto ({@code amt}, {@code amount})
     * @param commissione commissione di rete del prelievo (zero per un deposito o se non indicata)
     * @param istanteMs istante del record in millisecondi
     */
    public record Trasferimento(boolean deposito, String moneta, BigDecimal quantita, BigDecimal commissione,
            long istanteMs, String hash) {
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Lettura delle risposte
    // ---------------------------------------------------------------------------------------------------------------

    /** I record di OKX ({@code okx_depositi}, {@code okx_prelievi} di {@code OKX_DepositiPrelievi.js}). */
    public static List<Trasferimento> DaOKX(JsonObject json) {
        List<Trasferimento> r = new ArrayList<>();
        if (json == null) return r;
        for (JsonElement e : Array(json, "okx_depositi")) {
            JsonObject o = e.getAsJsonObject();
            //state 2 = accreditato (OKX), gli altri stati non sono ancora o non sono mai entrati nel conto
            if (!"2".equals(Testo(o, "state"))) continue;
            aggiungi(r, true, Testo(o, "ccy"), Testo(o, "amt"), "0", Lungo(o, "ts"), Testo(o, "txId"));
        }
        for (JsonElement e : Array(json, "okx_prelievi")) {
            JsonObject o = e.getAsJsonObject();
            if (!"2".equals(Testo(o, "state"))) continue;
            //Per un prelievo con commissione in un'altra moneta la quantità della riga non la include: nessuna commissione
            String commissione = Testo(o, "feeCcy").isEmpty() || Testo(o, "feeCcy").equals(Testo(o, "ccy")) ? Testo(o, "fee") : "0";
            aggiungi(r, false, Testo(o, "ccy"), Testo(o, "amt"), commissione, Lungo(o, "ts"), Testo(o, "txId"));
        }
        return r;
    }

    private static final DateTimeFormatter FORMATO_BINANCE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * I record di Binance ({@code deposits}, {@code withdrawals} di {@code depositi.js} e {@code prelievi.js}). Solo i
     * depositi riusciti (stato 1 o 6) e i prelievi completati (stato 6).
     */
    public static List<Trasferimento> DaBinance(JsonArray depositi, JsonArray prelievi) {
        List<Trasferimento> r = new ArrayList<>();
        if (depositi != null) {
            for (JsonElement e : depositi) {
                JsonObject o = e.getAsJsonObject();
                String stato = Testo(o, "status");
                if (!stato.equals("1") && !stato.equals("6")) continue;
                aggiungi(r, true, Testo(o, "coin"), Testo(o, "amount"), "0", Lungo(o, "insertTime"), Testo(o, "txId"));
            }
        }
        if (prelievi != null) {
            for (JsonElement e : prelievi) {
                JsonObject o = e.getAsJsonObject();
                if (!"6".equals(Testo(o, "status"))) continue;
                long istante = Lungo(o, "insertTime");
                if (istante == 0 && !Testo(o, "applyTime").isEmpty()) {
                    try {
                        istante = LocalDateTime.parse(Testo(o, "applyTime"), FORMATO_BINANCE).toInstant(ZoneOffset.UTC).toEpochMilli();
                    } catch (RuntimeException ignorata) {
                        continue;
                    }
                }
                aggiungi(r, false, Testo(o, "coin"), Testo(o, "amount"), Testo(o, "transactionFee"), istante, Testo(o, "txId"));
            }
        }
        return r;
    }

    private static void aggiungi(List<Trasferimento> r, boolean deposito, String moneta, String qta, String commissione,
            long istante, String hash) {
        String h = hash == null ? "" : hash.trim();
        if (h.length() < LUNGHEZZA_MIN_HASH || moneta.isEmpty() || istante <= 0) return;
        try {
            BigDecimal q = new BigDecimal(qta);
            BigDecimal c = commissione == null || commissione.isEmpty() ? BigDecimal.ZERO : new BigDecimal(commissione);
            if (q.signum() <= 0) return;
            r.add(new Trasferimento(deposito, moneta.trim(), q, c.max(BigDecimal.ZERO), istante, h));
        } catch (NumberFormatException ignorata) {
            //un importo illeggibile non è un record
        }
    }

    private static JsonArray Array(JsonObject o, String chiave) {
        return o.has(chiave) && o.get(chiave).isJsonArray() ? o.getAsJsonArray(chiave) : new JsonArray();
    }

    private static String Testo(JsonObject o, String chiave) {
        return o.has(chiave) && !o.get(chiave).isJsonNull() ? o.get(chiave).getAsString().trim() : "";
    }

    private static long Lungo(JsonObject o, String chiave) {
        try {
            String t = Testo(o, chiave);
            return t.isEmpty() ? 0 : new BigDecimal(t).longValue();
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Abbinamento e scrittura
    // ---------------------------------------------------------------------------------------------------------------

    /**
     * Le righe di {@code exchange} a cui serve l'hash: deposito o prelievo crypto non classificato, non generato dal
     * programma, senza hash né in {@code [24]} né nella nota.
     */
    static List<String[]> Candidati(Map<String, String[]> mappa, String exchange) {
        List<String[]> r = new ArrayList<>();
        for (String[] v : mappa.values()) {
            if (v == null || v.length < Importazioni.ColonneTabella || v[0] == null) continue;
            if (!exchange.equalsIgnoreCase(v[3] == null ? "" : v[3].trim())) continue;
            String[] id = v[0].split("_");
            String tipo = id.length > 4 ? id[4].trim() : "";
            if (!tipo.equals("DC") && !tipo.equals("PC")) continue;
            if (!v[18].isBlank() || !Funzioni.isDepositoPrelievoClassificabile(v[0], v, false)) continue;
            if (v[24] != null && v[24].trim().length() >= LUNGHEZZA_MIN_HASH) continue;
            if (HaHashNellaNota(v[21])) continue;
            r.add(v);
        }
        return r;
    }

    private static boolean HaHashNellaNota(String nota) {
        return nota != null && nota.contains(PREFISSO_NOTA);
    }

    /** Il primo istante e l'ultimo delle righe, per sapere da quando scaricare lo storico. */
    static long PrimoIstanteMs(Collection<String[]> righe) {
        long minimo = Long.MAX_VALUE;
        for (String[] v : righe) minimo = Math.min(minimo, Istante(v));
        return minimo == Long.MAX_VALUE ? 0 : minimo;
    }

    private static long Istante(String[] v) {
        return FunzioniDate.ConvertiDataIDinLong(v[0].split("_")[0]);
    }

    /**
     * Scrive l'hash nella nota delle righe candidate di {@code exchange} che trovano un record unico.
     * @param mappa i movimenti
     * @param exchange il {@code [3]} dei movimenti
     * @param record lo storico dei trasferimenti dell'exchange
     * @return gli ID delle righe a cui è stato scritto l'hash
     */
    static Set<String> Arricchisci(Map<String, String[]> mappa, String exchange, Collection<Trasferimento> record) {
        Set<String> scritti = new LinkedHashSet<>();
        List<String[]> candidati = Candidati(mappa, exchange);
        for (String[] riga : candidati) {
            Trasferimento unico = null;
            boolean ambiguo = false;
            for (Trasferimento t : record) {
                if (!Compatibile(riga, t)) continue;
                if (unico != null) {
                    ambiguo = true;
                    break;
                }
                unico = t;
            }
            if (unico == null || ambiguo) continue;
            //Il record deve essere compatibile con quella riga soltanto
            int righe = 0;
            for (String[] altra : candidati) if (Compatibile(altra, unico)) righe++;
            if (righe != 1) continue;
            String hash = unico.hash().replace(";", "");
            String nota = riga[21] == null ? "" : riga[21];
            riga[21] = nota.isBlank() ? PREFISSO_NOTA + hash : PREFISSO_NOTA + hash + "<br>" + nota;
            scritti.add(riga[0]);
        }
        return scritti;
    }

    /** La riga è il movimento di questo record? */
    static boolean Compatibile(String[] v, Trasferimento t) {
        boolean deposito = v[0].split("_")[4].trim().equals("DC");
        if (deposito != t.deposito()) return false;
        String moneta = (deposito ? v[11] : v[8]);
        if (moneta == null || !moneta.trim().equals(t.moneta())) return false;
        if (Math.abs(Istante(v) - t.istanteMs()) > FINESTRA_MS) return false;
        try {
            BigDecimal qta = new BigDecimal((deposito ? v[13] : v[10]).trim()).abs();
            if (deposito) return qta.compareTo(t.quantita()) == 0;
            //Prelievo: il record dà il netto, la riga può includere la commissione di rete
            return qta.compareTo(t.quantita()) >= 0 && qta.compareTo(t.quantita().add(t.commissione())) <= 0;
        } catch (RuntimeException e) {
            return false;
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Completamento all'aggiornamento via API
    // ---------------------------------------------------------------------------------------------------------------

    /**
     * Dopo lo scaricamento via API di {@code exchange}: se ci sono righe non classificate senza hash, scarica lo storico dei
     * trasferimenti, scrive gli hash e classifica le coppie che ora sono provate. Non lancia mai eccezioni: l'importazione
     * è già riuscita e questo è un di più.
     * @param exchange il {@code [3]} dei movimenti: {@code "OKX"} o {@code "Binance"}
     * @param exchangeId l'identificativo CCXT con cui l'exchange è stato scaricato
     * @param apiKey chiave API
     * @param secret segreto API
     * @param passphrase passphrase (solo OKX)
     * @param hostnameOKX dominio OKX già riconosciuto, o stringa vuota
     * @return quante righe hanno ricevuto l'hash
     */
    public static int CompletaDaApi(String exchange, String exchangeId, String apiKey, String secret, String passphrase, String hostnameOKX) {
        try {
            List<String[]> candidati = Candidati(Principale.MappaCryptoWallet, exchange);
            if (candidati.isEmpty()) return 0;
            long da = PrimoIstanteMs(candidati) - 24L * 3600 * 1000;
            List<Trasferimento> record;
            if (exchange.equalsIgnoreCase("OKX")) {
                JsonObject json = CcxtInterop.fetchMovimento(exchangeId, apiKey, secret, Math.max(da, 0), "",
                        "OKX_DepositiPrelievi", passphrase, hostnameOKX);
                if (json == null) return 0;
                record = DaOKX(json);
            } else if (exchange.equalsIgnoreCase("Binance")) {
                JsonObject d = CcxtInterop.fetchMovimento(exchangeId, apiKey, secret, Math.max(da, 0), "", "depositi");
                JsonObject p = CcxtInterop.fetchMovimento(exchangeId, apiKey, secret, Math.max(da, 0), "", "prelievi");
                if (d == null || p == null) return 0;
                record = DaBinance(Array(d, "deposits"), Array(p, "withdrawals"));
            } else {
                return 0;
            }
            Set<String> scritti = Arricchisci(Principale.MappaCryptoWallet, exchange, record);
            if (scritti.isEmpty()) return 0;
            LoggerGC.logInfo("[DatiTrasferimento] " + exchange + ": hash scritto nella nota di " + scritti.size() + " movimenti");
            Principale.TabellaCryptodaAggiornare = true;
            List<String[]> righe = new ArrayList<>();
            for (String id : scritti) righe.add(Principale.MappaCryptoWallet.get(id));
            Principale_GirocontiAutomatici.ClassificaDopoImport(righe);
            return scritti.size();
        } catch (RuntimeException e) {
            LoggerGC.ScriviErrore(e);
            return 0;
        }
    }
}
