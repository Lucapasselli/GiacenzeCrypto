package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.TreeMap;

/**
 * Il ravvedimento operoso di un versamento fatto in ritardo: la sanzione ridotta e gli interessi da versare insieme all'imposta
 * ({@link Principale_Versamenti}). Solo il caso del <b>mancato o tardivo pagamento di un tributo o di un acconto</b>, spontaneo,
 * cioè prima che la violazione sia stata constatata o siano iniziati controlli. Informativo come tutta la scheda.
 *
 * <p>Regole lette il 17/12/2026 sulle fonti primarie:
 * <ul>
 * <li><b>sanzione piena</b> (art. 13 del d.lgs. 471/1997, dal 1° gennaio 2027 art. 38 del testo unico delle sanzioni, d.lgs.
 * 173/2024, stesso testo): 25% dell'imposta non versata, la metà (12,5%) se il ritardo non supera 90 giorni, e per ritardi fino a 15
 * giorni un quindicesimo di quest'ultima (0,83%) per ogni giorno. Prima del 1° settembre 2024 era 30%, 15% e 1% al giorno;</li>
 * <li><b>riduzioni del ravvedimento</b> (art. 13 del d.lgs. 472/1997, dal 2027 art. 14 del testo unico, stesso testo): un decimo
 * della sanzione se si paga entro 30 giorni, un nono entro 90, un ottavo oltre ma entro il termine della dichiarazione «relativa
 * all'anno nel corso del quale è stata commessa la violazione» ({@link #TermineDichiarazione}), un settimo oltre. Per le violazioni
 * precedenti al 1° settembre 2024 un settimo vale fino al termine della dichiarazione dell'anno successivo, poi un sesto. La scheda
 * dell'Agenzia delle entrate sul ravvedimento le applica alla sanzione già dimezzata fino a 90 giorni e a quella piena dopo: 0,083%
 * al giorno nei primi 14 giorni, 1,25% da 15 a 30, 1,39% da 31 a 90, poi 3,125% e 3,57%. Per le violazioni precedenti 0,1% al
 * giorno, 1,5%, 1,67%, poi 3,75%, 4,29% e 5%;</li>
 * <li><b>interessi</b> al tasso legale annuo: imposta x tasso x giorni di ritardo / 36500, calcolati per ogni anno con il suo tasso
 * (tabella dell'Agenzia, fino al 2027);</li>
 * <li><b>codici tributo</b> della tabella ufficiale dell'Agenzia (24/11/2026): 8945 «sanzione per ravvedimento, altre imposte sui
 * redditi e altre imposte sostitutive» e 1945 «interessi per ravvedimento, altre imposte sui redditi e altre imposte sostitutive»,
 * senza rateazione e con l'anno d'imposta del tributo. Per il bollo sulle cripto-attività non c'è un codice dedicato: la Circolare
 * 30/E del 2023 applica al bollo le disposizioni per le imposte sui redditi anche per le sanzioni, ma l'abbinamento a 8945 e 1945
 * non è confermato da una fonte ufficiale.</li>
 * </ul>
 *
 * <p>Il limite dell'ottavo è il termine della dichiarazione e non un anno dalla scadenza: l'articolo 13 usa l'anno solo «quando non è
 * prevista dichiarazione periodica», e qui la dichiarazione c'è. Per il saldo di giugno il termine arriva dopo un anno, per l'acconto di
 * novembre prima. Non è coperto: il ravvedimento dopo una constatazione, la sanzione unica, il cumulo, il ravvedimento parziale.
 *
 * <p>Il chiamante passa <b>la data da cui si conta il ritardo e l'imposta su cui si calcola</b>: di norma la scadenza ordinaria e il
 * tributo. Per il saldo e il primo acconto, se il primo versamento era stato fatto nei 30 giorni dopo la scadenza con lo 0,40%, sono il
 * termine lungo e la somma maggiorata (Circolare 27/E del 2013 dell'Agenzia delle entrate, vedi
 * {@link Principale_Versamenti#TermineLungo}).
 *
 * <p>Nello stile delle estrazioni recenti: metodi {@code static}, nessun campo Swing, nessun riferimento a {@link Principale}.
 */
public final class Principale_Ravvedimento {

    private Principale_Ravvedimento() {
    }

    /** Codice tributo della sanzione da ravvedimento (altre imposte sui redditi e altre imposte sostitutive). */
    public static final String CODICE_SANZIONE = "8945";
    /** Codice tributo degli interessi da ravvedimento (altre imposte sui redditi e altre imposte sostitutive). */
    public static final String CODICE_INTERESSI = "1945";
    /** Le violazioni commesse da questa data hanno la sanzione del 25%, prima del 30%. */
    static final LocalDate RIFORMA_SANZIONI = LocalDate.of(2024, 9, 1);

    /** Il tasso di interesse legale annuo in percentuale, per anno (tabella della scheda dell'Agenzia delle entrate). */
    private static final TreeMap<Integer, BigDecimal> TASSI_LEGALI = new TreeMap<>(Map.ofEntries(
            Map.entry(2019, new BigDecimal("0.8")), Map.entry(2020, new BigDecimal("0.05")), Map.entry(2021, new BigDecimal("0.01")),
            Map.entry(2022, new BigDecimal("1.25")), Map.entry(2023, new BigDecimal("5")), Map.entry(2024, new BigDecimal("2.5")),
            Map.entry(2025, new BigDecimal("2")), Map.entry(2026, new BigDecimal("1.6")), Map.entry(2027, new BigDecimal("3.4"))));

    /** @return l'ultimo anno di cui il programma conosce il tasso legale */
    public static int UltimoAnnoConTasso() {
        return TASSI_LEGALI.lastKey();
    }

    private static final java.time.format.DateTimeFormatter GIORNO = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
    /** Il primo anno di scadenze che il calcolo copre: prima i termini della dichiarazione erano altri. */
    static final int PRIMO_ANNO = 2024;

    /**
     * Il termine per presentare la dichiarazione di un anno d'imposta: il 31 ottobre dell'anno dopo (istruzioni Redditi PF 2025 e 2026),
     * che se cade di sabato o in un giorno festivo slitta al primo giorno feriale, quindi oltre il 1° novembre.
     *
     * @param annoImposta l'anno in cui è stata commessa la violazione, cioè quello della scadenza saltata
     */
    static LocalDate TermineDichiarazione(int annoImposta) {
        LocalDate d = LocalDate.of(annoImposta + 1, 10, 31);
        while (d.getDayOfWeek() == java.time.DayOfWeek.SATURDAY || d.getDayOfWeek() == java.time.DayOfWeek.SUNDAY
                || (d.getMonthValue() == 11 && d.getDayOfMonth() == 1)) d = d.plusDays(1);
        return d;
    }

    /** Un ravvedimento calcolato: sanzione e interessi in euro e centesimi, con la fascia che ha deciso la sanzione. */
    public record Calcolo(BigDecimal imposta, LocalDate scadenza, LocalDate pagamento, long giorni, String fascia,
            BigDecimal sanzione, BigDecimal interessi) {

        public BigDecimal totale() {
            return imposta.add(sanzione).add(interessi);
        }
    }

    /**
     * @param imposta   l'imposta non versata alla scadenza, maggiore di zero
     * @param scadenza  il termine da cui si conta il ritardo (già spostato al lunedì se cadeva nel fine settimana)
     * @param pagamento il giorno in cui si versa, dopo la scadenza
     * @throws IllegalArgumentException se i dati non sono validi o il tasso legale di un anno del ritardo non è noto, con un
     *                                  messaggio per l'utente
     */
    public static Calcolo Calcola(BigDecimal imposta, LocalDate scadenza, LocalDate pagamento) {
        if (imposta == null || imposta.signum() <= 0) {
            throw new IllegalArgumentException("L'imposta da regolarizzare deve essere maggiore di zero.");
        }
        if (scadenza == null || pagamento == null || !pagamento.isAfter(scadenza)) {
            throw new IllegalArgumentException("Il versamento è nei termini: il ravvedimento serve solo dopo la scadenza.");
        }
        long giorni = ChronoUnit.DAYS.between(scadenza, pagamento);
        if (scadenza.getYear() < PRIMO_ANNO) {
            throw new IllegalArgumentException("Il programma calcola il ravvedimento solo per le scadenze dal " + PRIMO_ANNO + " in poi.");
        }
        boolean riformata = !scadenza.isBefore(RIFORMA_SANZIONI);
        LocalDate dichiarazione = TermineDichiarazione(scadenza.getYear());
        //La sanzione ridotta come frazione dell'imposta: numeratore e denominatore interi, così non si accumulano arrotondamenti
        long num;
        long den;
        String fascia;
        if (riformata) {
            if (giorni <= 14) {
                num = giorni;
                den = 1200;
                fascia = "fino a 14 giorni: 0,083% per ogni giorno di ritardo (un decimo di 12,5% diviso 15)";
            } else if (giorni <= 30) {
                num = 1;
                den = 80;
                fascia = "da 15 a 30 giorni: 1,25% (un decimo di 12,5%)";
            } else if (giorni <= 90) {
                num = 1;
                den = 72;
                fascia = "da 31 a 90 giorni: 1,39% (un nono di 12,5%)";
            } else if (!pagamento.isAfter(dichiarazione)) {
                num = 1;
                den = 32;
                fascia = "oltre 90 giorni ed entro il " + dichiarazione.format(GIORNO) + ", termine della dichiarazione del "
                        + scadenza.getYear() + ": 3,125% (un ottavo di 25%)";
            } else {
                num = 1;
                den = 28;
                fascia = "oltre il " + dichiarazione.format(GIORNO) + ", termine della dichiarazione del " + scadenza.getYear()
                        + ": 3,57% (un settimo di 25%)";
            }
        } else {
            if (giorni <= 14) {
                num = giorni;
                den = 1000;
                fascia = "fino a 14 giorni: 0,1% per ogni giorno di ritardo (violazione precedente al 1° settembre 2024)";
            } else if (giorni <= 30) {
                num = 3;
                den = 200;
                fascia = "da 15 a 30 giorni: 1,5% (violazione precedente al 1° settembre 2024)";
            } else if (giorni <= 90) {
                num = 1;
                den = 60;
                fascia = "da 31 a 90 giorni: 1,67% (violazione precedente al 1° settembre 2024)";
            } else if (!pagamento.isAfter(dichiarazione)) {
                num = 3;
                den = 80;
                fascia = "oltre 90 giorni ed entro il " + dichiarazione.format(GIORNO) + ", termine della dichiarazione del "
                        + scadenza.getYear() + ": 3,75% (violazione precedente al 1° settembre 2024)";
            } else if (!pagamento.isAfter(TermineDichiarazione(scadenza.getYear() + 1))) {
                num = 3;
                den = 70;
                fascia = "entro il " + TermineDichiarazione(scadenza.getYear() + 1).format(GIORNO) + ", termine della dichiarazione dell'anno dopo: "
                        + "4,29% (violazione precedente al 1° settembre 2024)";
            } else {
                num = 1;
                den = 20;
                fascia = "oltre il " + TermineDichiarazione(scadenza.getYear() + 1).format(GIORNO) + ", termine della dichiarazione dell'anno dopo: "
                        + "5% (violazione precedente al 1° settembre 2024)";
            }
        }
        BigDecimal sanzione = imposta.multiply(BigDecimal.valueOf(num)).divide(BigDecimal.valueOf(den), 2, RoundingMode.HALF_UP);
        return new Calcolo(imposta, scadenza, pagamento, giorni, fascia, sanzione, Interessi(imposta, scadenza, pagamento));
    }

    /**
     * Gli interessi al tasso legale: ogni giorno di ritardo, dal giorno dopo la scadenza a quello del versamento compreso, ha il tasso
     * del suo anno. Formula dell'Agenzia: imposta x tasso x giorni / 36500.
     */
    static BigDecimal Interessi(BigDecimal imposta, LocalDate scadenza, LocalDate pagamento) {
        BigDecimal somma = BigDecimal.ZERO;
        for (int anno = scadenza.getYear(); anno <= pagamento.getYear(); anno++) {
            LocalDate da = scadenza.plusDays(1).isAfter(LocalDate.of(anno, 1, 1)) ? scadenza.plusDays(1) : LocalDate.of(anno, 1, 1);
            LocalDate a = pagamento.isBefore(LocalDate.of(anno, 12, 31)) ? pagamento : LocalDate.of(anno, 12, 31);
            long giorni = ChronoUnit.DAYS.between(da, a) + 1;
            if (giorni <= 0) continue;
            BigDecimal tasso = TASSI_LEGALI.get(anno);
            if (tasso == null) {
                throw new IllegalArgumentException("Il tasso di interesse legale del " + anno + " non è ancora noto al programma: "
                        + "il calcolo degli interessi arriva fino al " + UltimoAnnoConTasso() + ".");
            }
            somma = somma.add(imposta.multiply(tasso).multiply(BigDecimal.valueOf(giorni))
                    .divide(BigDecimal.valueOf(36500), 12, RoundingMode.HALF_UP));
        }
        return somma.setScale(2, RoundingMode.HALF_UP);
    }
}
