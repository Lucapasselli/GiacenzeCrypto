package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Le opzioni di calcolo che il T/RT non diceva (28/12/2026): gli scambi fino al 2022, che la stampa dava per non rilevanti anche quando il calcolo li realizzava, le
 * reward a costo zero fino al 2022, i movimenti non classificati esclusi e le commissioni che non generano plusvalenza. Dal 29/12/2026 anche il costo unico degli
 * scambi con più monete ({@link ScambiMultipli}).
 *
 * <p>Da non rompere:</p>
 * <ul>
 * <li>Le scelte si leggono dal database, mai da una casella (B24, B25).</li>
 * <li><b>Si dicono solo negli anni in cui contano</b>, cioè se l'archivio ha movimenti che la scelta riguarda.</li>
 * <li>Le voci del manifest stanno in {@link #VOCI}, quindi in {@code Dichiarazioni.OPZIONI_SOLO_CON_I_VALORI} e fuori dall'impronta dei dati: una dichiarazione
 * archiviata prima, che non le ha, non deve risultare cambiata con gli stessi numeri.</li>
 * </ul>
 */
final class Principale_RT_Opzioni {

    private Principale_RT_Opzioni() {
    }

    /** La voce di sempre del manifest. Fino al 2022 diceva la regola degli anni dopo. */
    static final String SCAMBI = "Scambi fra cripto-attività con medesime caratteristiche", RILEVANTI = "fiscalmente rilevanti", NON_RILEVANTI = "non rilevanti";
    static final String SCAMBI_2022 = "Scambi fra cripto-attività fino al 2022", REWARD_2022 = "Reward ricevute fino al 2022", NON_CLASSIFICATI = "Depositi e prelievi non classificati",
            COMMISSIONI = "Commissioni pagate in cripto-attività", SCAMBI_MULTIPLI = "Scambi con più cripto-attività insieme";
    static final String COSTO_ZERO = "caricate a costo zero", ESCLUSI = "esclusi dal calcolo", SENZA_PLUSVALENZA = "non generano plusvalenza", COSTO_UNICO = "costo di carico unico per unità";
    /** Le voci nuove del manifest. */
    static final Set<String> VOCI = Set.of(SCAMBI_2022, REWARD_2022, NON_CLASSIFICATI, COMMISSIONI, SCAMBI_MULTIPLI);

    /** @return vero se in quell'anno uno scambio fra cripto con le stesse caratteristiche genera plusvalenza, come nel motore */
    static boolean ScambiRilevanti(int anno) {
        return Accesa(Principale_OpzioniVista.SCAMBI) || anno < 2023 && Accesa(Principale_OpzioniVista.SCAMBI_2022);
    }

    private static boolean Accesa(String voce) {
        return Principale_OpzioniVista.Valore(voce).equals(Principale_OpzioniVista.SI);
    }

    /** Le voci da aggiungere al manifest di un anno. */
    static Map<String, String> Archivio(int anno) {
        Map<String, String> m = new LinkedHashMap<>();
        if (ContanoGliScambiDel2022(anno)) m.put(SCAMBI_2022, ScambiRilevanti(2022) ? RILEVANTI : NON_RILEVANTI);
        if (ContanoLeReward(anno)) m.put(REWARD_2022, COSTO_ZERO);
        if (ContanoINonClassificati(anno)) m.put(NON_CLASSIFICATI, ESCLUSI);
        if (ContanoLeCommissioni(anno)) m.put(COMMISSIONI, SENZA_PLUSVALENZA);
        if (ScambiMultipli.InfluisceFinoAllAnno(anno)) m.put(SCAMBI_MULTIPLI, COSTO_UNICO);
        return m;
    }

    /** La frase sugli scambi, per la stampa: quella vera per l'anno, e dal 2023 anche quella degli anni prima se i costi vengono da lì. */
    static String FraseScambi(int anno) {
        String tutti = "ogni scambio genera quindi una plusvalenza o minusvalenza, e il nuovo costo di carico è pari al valore della cripto-attività ricevuta";
        if (ScambiRilevanti(anno)) return "Tutti gli scambi tra cripto-attività " + (Accesa(Principale_OpzioniVista.SCAMBI) ? "" : "fino al 31/12/2022 ")
                + "sono considerati fiscalmente rilevanti, compresi quelli tra monete aventi medesime caratteristiche e funzioni<br>(" + tutti + ")";
        return "Gli scambi tra cripto-attività aventi medesime caratteristiche e funzioni non sono considerati fiscalmente rilevanti<br>"
                + "(non generano plusvalenza e il costo di carico della cripto-attività ceduta viene trasferito a quella ricevuta)"
                + (anno >= 2023 && ScambiRilevanti(2022) && ContanoGliScambiDel2022(anno) ? "<br>(quelli fino al 31/12/2022 sono invece considerati tutti rilevanti, e i costi di carico che arrivano da quegli anni ne tengono conto)" : "");
    }

    /** Le altre frasi per la stampa, vuoto se non c'è niente da dire. */
    static List<String> Frasi(int anno) {
        List<String> l = new ArrayList<>();
        if (ScambiMultipli.InfluisceFinoAllAnno(anno)) l.add("Negli scambi in cui si cedono o si ricevono più cripto-attività insieme ogni unità ha lo stesso costo di carico<br>(il costo totale di quelle cedute si divide in base alla quantità)");
        if (ContanoLeCommissioni(anno)) l.add("Le commissioni pagate in cripto-attività non generano plusvalenza<br>(escono dal LiFo con il loro costo di carico)");
        if (ContanoINonClassificati(anno)) l.add("I depositi e i prelievi non classificati sono esclusi dal calcolo<br>(non entrano nel LiFo e non generano plusvalenza)");
        if (ContanoLeReward(anno)) l.add("Le Reward ricevute fino al 31/12/2022 sono caricate con costo di carico Zero, di qualunque tipologia" + (Principale_OpzioniVista.Valore(Principale_OpzioniVista.CASHBACK).equals(Principale_OpzioniVista.EURO)
                ? ", tranne il Cashback trattato come Fiat" : "") + "<br>(" + (anno < 2023 ? "questa scelta prevale sulle tipologie elencate qui sotto" : "le tipologie elencate qui sotto valgono dal 2023") + ")");
        return l;
    }

    // ------------------------------------------------------------------------------------------------ negli anni in cui contano

    private static boolean ContanoLeCommissioni(int anno) {
        return Accesa(Principale_OpzioniVista.COMMISSIONI) && Esiste(anno, v -> v[1].startsWith("" + anno) && CommissioniCollegate.isCommissione(v) && MovimentiCrypto.IsCampo5Commissione(v[5])
                && !v[8].isBlank() && !"FIAT".equalsIgnoreCase(v[9]) && !DeduzioneCommissioni.DeiDerivati(v) && Euro(v[15]).signum() != 0);
    }

    /** Un deposito escluso cambia anche le vendite degli anni dopo. */
    private static boolean ContanoINonClassificati(int anno) {
        return Accesa(Principale_OpzioniVista.NON_CLASSIFICATI) && Esiste(anno, Principale_Errori::NonClassificato);
    }

    /** Il costo di carico di una reward conta quando si vende. */
    private static boolean ContanoLeReward(int anno) {
        return Accesa(Principale_OpzioniVista.PREMI_2022) && Esiste(anno, v -> v[1].compareTo("2023") < 0 && Reward(v) && Funzioni.RewardRilevante(v[0]) && Euro(v[15]).signum() != 0);
    }

    private static boolean Reward(String[] v) {
        String[] id = v[0].split("_");
        return !v[11].isBlank() && (id.length > 4 && id[4].equals("RW") || v[18] != null && v[18].split("-")[0].trim().equals("DAI"));
    }

    private static boolean ContanoGliScambiDel2022(int anno) {
        return Esiste(anno, v -> {
            if (v[1].compareTo("2023") >= 0 || v[8].isBlank() || v[11].isBlank() || "FIAT".equalsIgnoreCase(v[9]) || "FIAT".equalsIgnoreCase(v[12])) return false;
            return Funzioni.RitornaTipoCrypto(v[8].trim(), v[1].trim(), v[9].trim()).equalsIgnoreCase(Funzioni.RitornaTipoCrypto(v[11].trim(), v[1].trim(), v[12].trim()));
        });
    }

    private static boolean Esiste(int anno, Predicate<String[]> quale) {
        String dopo = "" + (anno + 1);
        for (String[] v : Principale.MappaCryptoWallet.values())
            if (v != null && v.length > 22 && v[1] != null && v[1].length() >= 4 && v[1].compareTo(dopo) < 0 && quale.test(v)) return true;
        return false;
    }

    private static BigDecimal Euro(String s) {
        return Principale_OpzioniVista.Numero(s);
    }
}
