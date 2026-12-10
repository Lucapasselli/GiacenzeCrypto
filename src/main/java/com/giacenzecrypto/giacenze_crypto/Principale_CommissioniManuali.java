package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Le commissioni scritte insieme a un movimento inserito o modificato a mano (maschera {@link GUI_ModificaMovimento}, righe di
 * {@link GUI_CommissioniManuali}): ogni riga diventa un movimento {@code CM} a sé, collegato al principale con la chiave di
 * {@link CommissioniCollegate}. Nessun Swing: chi la chiama ha già convalidato le righe e risolto i valori.
 *
 * <p><b>Le commissioni vengono dopo il movimento principale, a parità di secondo.</b> La mappa dei movimenti è ordinata sull'ID,
 * e a parità di data e wallet decide il resto dell'ID. Quello che crea {@code creaMovimento} da solo
 * ({@code <wallet>C_001_001_CM}) viene <i>prima</i> del principale, e per una commissione pagata nella moneta appena ricevuta (uno
 * scambio, un deposito) lascerebbe per un momento la giacenza negativa: nel motore diventa «parte del LiFo mancante». Qui l'ID
 * della commissione tiene data, wallet e terzo campo del principale e porta il <b>quarto campo più alto</b>: viene dopo qualunque
 * categoria, perché il confronto si decide sul quarto campo prima di arrivare al codice categoria in coda ({@code DC} sta dopo
 * {@code CM}, {@code AC} prima). Con più commissioni il quarto campo cresce, e con un ID già occupato si sale ancora
 * ({@link MovimentiCrypto#getIDUnivoco}). Test: {@code Principale_CommissioniManualiTest}.
 *
 * <p>Il collegamento è solo informativo e non cambia nessun calcolo (vedi {@link CommissioniCollegate}). Le commissioni sono
 * movimenti manuali ({@code [22] = M}) e non hanno {@code [20]}: nessuna classificazione le lega al principale, quindi annullare
 * una classificazione non le porta via.
 */
public final class Principale_CommissioniManuali {

    private Principale_CommissioniManuali() {
    }

    /**
     * Una commissione pronta da scrivere.
     * @param tipo     {@code Crypto} o {@code FIAT}
     * @param moneta   il simbolo
     * @param quantita la quantità, positiva
     * @param valore   il valore in euro, mai vuoto: uno zero confermato dall'utente è {@code 0.00}
     * @param info40   le informazioni del prezzo (campo 40) se il valore viene dal calcolo, vuoto se è scritto a mano
     * @param address  l'indirizzo del token ({@code [26]}), preso dalla gamba del principale nella stessa moneta, vuoto altrimenti.
     *                 Le monete native di una rete importata hanno per indirizzo il simbolo ({@code BNB} su BSC): con l'indirizzo
     *                 vuoto e la rete del principale la commissione finirebbe in Giacenze a data su una riga diversa
     *                 ({@link Principale_GiacenzeaData#ChiaveRiga}), e un token con indirizzo si prezzerebbe per simbolo
     */
    public record Voce(String tipo, String moneta, String quantita, String valore, String info40, String address) {

        public Voce(String tipo, String moneta, String quantita, String valore, String info40) {
            this(tipo, moneta, quantita, valore, info40, "");
        }
    }

    /**
     * Gli ID delle commissioni di un principale: dopo di lui, crescenti, liberi nella mappa.
     * @param quante quante commissioni
     * @return gli ID, oppure {@code null} se l'ID del principale non ha il formato atteso o il quarto campo arriva al limite (999)
     */
    static List<String> IDCommissioni(Map<String, String[]> mappa, String idPrincipale, int quante) {
        String[] p = idPrincipale == null ? new String[0] : idPrincipale.split("_");
        if (p.length != 5 || !Funzioni.isNumeric(p[3], false)) return null;
        List<String> ris = new ArrayList<>();
        int ultimo = Integer.parseInt(p[3]);
        for (int k = 0; k < quante; k++) {
            int candidato = ultimo + 1;
            if (candidato > 999) return null;
            String id = MovimentiCrypto.getIDUnivoco(mappa,
                    p[0] + "_" + p[1] + "_" + p[2] + "_" + String.format("%03d", candidato) + "_CM");
            if (id == null) return null;
            ris.add(id);
            ultimo = Integer.parseInt(id.split("_")[3]);
        }
        return ris;
    }

    /**
     * Costruisce i movimenti delle commissioni senza toccare la mappa: serve a controllare, prima di scrivere il principale,
     * che le righe siano costruibili, e a scriverle poi.
     *
     * @param principale il movimento principale: ne servono l'ID, i due nomi del wallet e la rete (campo 34). Prima di scrivere
     *                   il principale può essere una riga provvisoria con quei campi
     * @return le righe, in ordine, oppure {@code null} se una non si può costruire (nessuna è stata scritta)
     */
    public static List<String[]> Costruisci(Map<String, String[]> mappa, String[] principale, List<Voce> voci) {
        List<String[]> ris = new ArrayList<>();
        if (voci == null || voci.isEmpty()) return ris;
        List<String> id = IDCommissioni(mappa, principale[0], voci.size());
        if (id == null) return null;
        for (int k = 0; k < voci.size(); k++) {
            Voce v = voci.get(k);
            if (v.moneta() == null || v.moneta().isBlank() || !Funzioni.isNumeric(v.quantita(), false)
                    || new BigDecimal(v.quantita()).signum() <= 0
                    || !Funzioni.isNumeric(v.valore(), false) || new BigDecimal(v.valore()).signum() < 0) return null;
            Moneta m = new Moneta();
            m.Moneta = v.moneta();
            m.Tipo = v.tipo();
            //La quantità negativa è la direzione: una commissione esce sempre
            m.Qta = "-" + v.quantita();
            m.MonetaAddress = v.address() == null ? "" : v.address().trim();
            m.Rete = principale.length > 34 ? principale[34] : "";
            //Il valore c'è sempre, quindi creaMovimento non cerca prezzi (e non va in rete): lo scrive come personalizzato
            String[] riga = MovimentiCrypto.creaMovimento(m, null, principale[3], principale[4], 0, v.valore(), null, 1, 1, id.get(k),
                    "", "M", "", "COMMISSIONI", null);
            if (riga == null) return null;
            //Un valore calcolato porta le informazioni del suo prezzo, uno scritto a mano resta «Personalizzato»
            if (v.info40() != null && !v.info40().isBlank()) riga[40] = v.info40();
            ris.add(riga);
        }
        return ris;
    }

    /**
     * Scrive le commissioni in mappa e le collega al principale (già in mappa). Tutto o niente: se una riga non si costruisce
     * non ne viene scritta nessuna.
     * @return le righe scritte, {@code null} se non è stato scritto nulla
     */
    public static List<String[]> Scrivi(Map<String, String[]> mappa, String[] principale, List<Voce> voci) {
        List<String[]> righe = Costruisci(mappa, principale, voci);
        if (righe == null) return null;
        for (String[] r : righe) mappa.put(r[0], r);
        if (!righe.isEmpty()) CommissioniCollegate.Collega(principale, righe.toArray(new String[0][]));
        return righe;
    }
}
