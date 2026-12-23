package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Quello che serve a stampare i PDF di un quadro senza le tabelle a video né i movimenti: i valori calcolati e i testi che dipendono dalle
 * opzioni (23/12/2026, {@code Analisi_Percorso_Dichiarazione.md} §5). Con la stessa fotografia i PDF si possono riscrivere quando cambiano
 * solo le risposte, che <b>non</b> stanno qui: i righi compilati li calcola {@link Principale_RighiStampa} al momento della stampa.
 *
 * <p>Va e torna da un testo JSON ({@link Rw#Json()}, {@link Rw#Da(String)}). I testi sono già quelli stampati: una fotografia vecchia
 * riscrive le opzioni con cui il quadro è stato calcolato, non quelle di adesso. Il contribuente non c'è: lo mette la stampa.
 */
public final class FotografiaQuadri {

    /** Il formato del testo JSON: si alza se una fotografia vecchia non basta più a stampare. */
    static final int FORMATO = 1;
    private static final String QUADRO_RW = "RW", QUADRO_RT = "RT";

    private FotografiaQuadri() {
    }

    /**
     * La parte di un rigo FIAT che viene dal calcolo della liquidità.
     *
     * @param ivafeDovuta {@code false} se il rigo è in solo monitoraggio
     * @param ivafe       l'importo come sta nella mappa del calcolo
     */
    public record Fiat(String codiceBene, boolean ivafeDovuta, String ivafe) {

        /** @return l'IVAFE del rigo, zero se non è un numero */
        BigDecimal Ivafe() {
            try {
                return new BigDecimal(ivafe);
            } catch (RuntimeException e) {
                return BigDecimal.ZERO;
            }
        }
    }

    /**
     * Un rigo del quadro W/RW, con i valori come stanno nella tabella (non arrotondati: i due quadri non arrotondano allo stesso modo).
     *
     * @param natura    CRYPTO, FIAT o DERIVATI
     * @param errori    il rigo ha movimenti da correggere
     * @param periodo   «dal gg/mm al gg/mm», vuoto per il rigo unico del gruppo
     * @param detenutoTuttoIlPeriodo con il bollo pagato i giorni del quadro RW restano vuoti
     * @param fiat      solo per i righi FIAT, {@code null} se il dettaglio del calcolo non si è trovato
     */
    public record RigoRw(String nome, String natura, String valoreIniziale, String valoreFinale, String giorni, boolean errori, String ic,
            boolean bolloPagato, String stato, String periodo, boolean detenutoTuttoIlPeriodo, Fiat fiat) {

        boolean Fiat() {
            return "FIAT".equalsIgnoreCase(natura);
        }

        boolean Cripto() {
            return !Fiat() && !Principale.NATURA_DERIVATI.equalsIgnoreCase(natura);
        }
    }

    /**
     * Il quadro W/RW di un anno.
     *
     * @param giorniVuotiConBollo nel quadro W i giorni restano vuoti per chi ha già pagato il bollo (dipende dalle opzioni)
     * @param avvisoDerivati      la pagina iniziale sui derivati, vuota se non serve
     * @param opzioni             i testi della pagina delle opzioni, nell'ordine di stampa
     * @param derivati            il testo dei righi codice 9, vuoto se non ce ne sono
     */
    public record Rw(int anno, List<RigoRw> righi, boolean giorniVuotiConBollo, String avvisoDerivati, List<String> opzioni, String derivati) {

        public Rw {
            righi = List.copyOf(righi);
            opzioni = List.copyOf(opzioni);
        }

        public String Json() {
            JSONObject o = Testata(QUADRO_RW, anno);
            o.put("giorniVuotiConBollo", giorniVuotiConBollo);
            o.put("avvisoDerivati", avvisoDerivati);
            o.put("opzioni", new JSONArray(opzioni));
            o.put("derivati", derivati);
            JSONArray a = new JSONArray();
            for (RigoRw r : righi) {
                JSONObject x = new JSONObject();
                x.put("nome", r.nome);
                x.put("natura", r.natura);
                x.put("valoreIniziale", r.valoreIniziale);
                x.put("valoreFinale", r.valoreFinale);
                x.put("giorni", r.giorni);
                x.put("errori", r.errori);
                x.put("ic", r.ic);
                x.put("bolloPagato", r.bolloPagato);
                x.put("stato", r.stato);
                x.put("periodo", r.periodo);
                x.put("detenutoTuttoIlPeriodo", r.detenutoTuttoIlPeriodo);
                if (r.fiat != null) {
                    x.put("fiat", new JSONObject().put("codiceBene", r.fiat.codiceBene).put("ivafeDovuta", r.fiat.ivafeDovuta).put("ivafe", r.fiat.ivafe));
                }
                a.put(x);
            }
            o.put("righi", a);
            return o.toString(1);
        }

        /**
         * @throws IllegalArgumentException se il testo non è una fotografia del W/RW leggibile da questa versione
         */
        public static Rw Da(String json) {
            JSONObject o = Leggi(json, QUADRO_RW);
            try {
                List<RigoRw> righi = new ArrayList<>();
                JSONArray a = o.getJSONArray("righi");
                for (int i = 0; i < a.length(); i++) {
                    JSONObject x = a.getJSONObject(i), f = x.optJSONObject("fiat");
                    righi.add(new RigoRw(x.getString("nome"), x.getString("natura"), x.getString("valoreIniziale"), x.getString("valoreFinale"),
                            x.getString("giorni"), x.getBoolean("errori"), x.getString("ic"), x.getBoolean("bolloPagato"), x.getString("stato"),
                            x.getString("periodo"), x.getBoolean("detenutoTuttoIlPeriodo"),
                            f == null ? null : new Fiat(f.getString("codiceBene"), f.getBoolean("ivafeDovuta"), f.getString("ivafe"))));
                }
                return new Rw(o.getInt("anno"), righi, o.getBoolean("giorniVuotiConBollo"), o.getString("avvisoDerivati"),
                        Testi(o.getJSONArray("opzioni")), o.getString("derivati"));
            } catch (org.json.JSONException e) {
                throw new IllegalArgumentException("fotografia del W/RW incompleta: " + e.getMessage(), e);
            }
        }
    }

    /**
     * Il quadro T/RT di un anno.
     *
     * @param vendite         i corrispettivi come vanno sul modulo (già a zero per un anno sotto la soglia dei 51.645,69 euro)
     * @param errori          ci sono movimenti da correggere
     * @param avvisoDerivati  la pagina iniziale sui derivati, vuota se non serve
     * @param derivati        i redditi da derivati dell'anno
     * @param notaDerivatiT   la nota sui derivati con i righi del quadro T, vuota se non serve
     * @param notaDerivatiRT  la stessa con i righi del quadro RT
     * @param opzioni         i testi della pagina delle opzioni, nell'ordine di stampa
     */
    public record Rt(int anno, String vendite, String costi, boolean errori, String avvisoDerivati, Principale_RT_Derivati.Esito derivati,
            String notaDerivatiT, String notaDerivatiRT, List<String> opzioni) {

        public Rt {
            opzioni = List.copyOf(opzioni);
        }

        public String Json() {
            JSONObject o = Testata(QUADRO_RT, anno);
            o.put("vendite", vendite);
            o.put("costi", costi);
            o.put("errori", errori);
            o.put("avvisoDerivati", avvisoDerivati);
            //Alla stampa servono solo i totali: le voci sono nell'Excel
            o.put("derivati", new JSONObject().put("presenti", derivati.presente()).put("positivi", derivati.positivi.toPlainString())
                    .put("negativi", derivati.negativi.toPlainString()));
            o.put("notaDerivatiT", notaDerivatiT);
            o.put("notaDerivatiRT", notaDerivatiRT);
            o.put("opzioni", new JSONArray(opzioni));
            return o.toString(1);
        }

        /**
         * @throws IllegalArgumentException se il testo non è una fotografia del T/RT leggibile da questa versione
         */
        public static Rt Da(String json) {
            JSONObject o = Leggi(json, QUADRO_RT);
            try {
                JSONObject d = o.getJSONObject("derivati");
                int anno = o.getInt("anno");
                return new Rt(anno, o.getString("vendite"), o.getString("costi"), o.getBoolean("errori"), o.getString("avvisoDerivati"),
                        Principale_RT_Derivati.Esito.DaiTotali(String.valueOf(anno), new BigDecimal(d.getString("positivi")),
                                new BigDecimal(d.getString("negativi")), d.getBoolean("presenti")),
                        o.getString("notaDerivatiT"), o.getString("notaDerivatiRT"), Testi(o.getJSONArray("opzioni")));
            } catch (org.json.JSONException | NumberFormatException e) {
                throw new IllegalArgumentException("fotografia del T/RT incompleta: " + e.getMessage(), e);
            }
        }
    }

    private static JSONObject Testata(String quadro, int anno) {
        return new JSONObject().put("formato", FORMATO).put("quadro", quadro).put("anno", anno);
    }

    private static JSONObject Leggi(String json, String quadro) {
        JSONObject o;
        try {
            o = new JSONObject(json);
        } catch (org.json.JSONException e) {
            throw new IllegalArgumentException("fotografia del quadro illeggibile", e);
        }
        if (o.optInt("formato", 0) > FORMATO || o.optInt("formato", 0) < 1) throw new IllegalArgumentException("formato della fotografia non gestito: " + o.opt("formato"));
        if (!quadro.equals(o.optString("quadro"))) throw new IllegalArgumentException("la fotografia non è del quadro " + quadro);
        return o;
    }

    private static List<String> Testi(JSONArray a) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        return out;
    }
}
