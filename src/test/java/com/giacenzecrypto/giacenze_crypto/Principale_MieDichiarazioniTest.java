package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * {@link Principale_MieDichiarazioni}: i riquadri della scheda «Le mie dichiarazioni», con archivi inventati e senza database. Le
 * risposte si simulano scrivendo i valori dichiarati nella mappa, come farebbe {@link Principale_RiportiGuida#Applica}.
 */
class Principale_MieDichiarazioniTest {

    private static final LocalDate OGGI = LocalDate.of(2026, 5, 10);
    private static final Principale_RiportiGuida.Tipo PERDITA = Principale_RiportiGuida.Tipo.PERDITA;

    private final List<Dichiarazioni.Dichiarazione> archivio = new ArrayList<>();
    private final List<Principale_Riporti.Minusvalenza> minus = new ArrayList<>();
    private final Map<String, BigDecimal> dichiarati = new HashMap<>();
    private List<Principale_Riporti.Utilizzo> utilizzi = List.of();
    private final List<Principale_Versamenti.Versamento> versamenti = new ArrayList<>();

    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    private void rt(int anno, String netto) {
        Dichiarazioni.Dichiarazione x = new Dichiarazioni.Dichiarazione();
        x.Fam = Dichiarazioni.Famiglia.RT;
        x.Anno = String.valueOf(anno);
        x.Totali.put(Principale_Dichiarazioni.TOT_RT_PLUS, netto);
        x.Creata = anno + 1 + "-05-01 10:00";
        archivio.add(x);
    }

    private void rw(int anno, String ic) {
        Dichiarazioni.Dichiarazione x = new Dichiarazioni.Dichiarazione();
        x.Fam = Dichiarazioni.Famiglia.RW;
        x.Anno = String.valueOf(anno);
        x.Totali.put(Principale_Dichiarazioni.TOT_RW_IC, ic);
        x.Creata = anno + 1 + "-05-01 10:00";
        archivio.add(x);
    }

    private void dichiara(String chiave, int anno, String valore) {
        dichiarati.put(chiave + "|" + anno, d(valore));
    }

    private Principale_MieDichiarazioni.Dati dati() {
        return new Principale_MieDichiarazioni.Dati(archivio, minus, utilizzi, (k, a) -> dichiarati.get(k + "|" + a), versamenti, OGGI);
    }

    private Principale_MieDichiarazioni.Riquadro riquadro(int anno) {
        for (Principale_MieDichiarazioni.Riquadro r : Principale_MieDichiarazioni.Esamina(dati())) {
            if (r.anno() == anno) return r;
        }
        return null;
    }

    private static boolean chiede(Principale_MieDichiarazioni.Riquadro r, Principale_RiportiGuida.Tipo t) {
        return r.domande().stream().anyMatch(q -> q.tipo() == t);
    }

    @Test
    void gliAnniVannoDalPrimoAllUltimoArchiviato() {
        assertTrue(Principale_MieDichiarazioni.Anni(dati()).isEmpty());
        rt(2023, "100");
        rw(2025, "8");
        rt(2026, "100");
        assertEquals(List.of(2023, 2024, 2025), Principale_MieDichiarazioni.Anni(dati()), "il 2026 non si calcola, il 2024 sta in mezzo");
        Principale_MieDichiarazioni.Riquadro r = riquadro(2024);
        assertEquals(Principale_MieDichiarazioni.Stato.MANCA_DICHIARAZIONE, r.stato());
        assertTrue(r.domande().isEmpty(), "senza dichiarazione non si chiede niente");
    }

    @Test
    void unaPerditaSiChiedeNelSuoAnnoENonInQuelliDopo() {
        rt(2024, "-5000");
        rt(2025, "6000");
        //non ancora nel registro: la chiede la guida dell'archiviazione
        assertTrue(chiede(riquadro(2024), PERDITA));
        //nel registro da una dichiarazione non definitiva: si chiede nel 2024, non come conferma nel 2025
        minus.add(new Principale_Riporti.Minusvalenza(7, Principale_Riporti.Gruppo.CRIPTO, 2024, d("5000"), d("3000"), false,
                Principale_Riporti.PROVENIENZA_DICHIARAZIONE, ""));
        Principale_MieDichiarazioni.Riquadro r24 = riquadro(2024);
        assertEquals(1, r24.domande().stream().filter(q -> q.tipo() == PERDITA).count());
        assertEquals(7, r24.domande().stream().filter(q -> q.tipo() == PERDITA).findFirst().get().minus().id(),
                "si aggiorna la riga del registro, non se ne scrive una nuova");
        assertFalse(chiede(riquadro(2025), Principale_RiportiGuida.Tipo.CONFERMA));
    }

    @Test
    void unNoNonSiChiedePiu() {
        rt(2024, "-5000");
        rt(2025, "6000");
        minus.add(new Principale_Riporti.Minusvalenza(7, Principale_Riporti.Gruppo.CRIPTO, 2024, d("5000"), d("3000"), false,
                Principale_Riporti.PROVENIENZA_RISPOSTA, ""));
        assertFalse(chiede(riquadro(2024), PERDITA));
        assertFalse(chiede(riquadro(2025), Principale_RiportiGuida.Tipo.CONFERMA));
    }

    @Test
    void ilRimborsoSiChiedeSoloSeCeUnCredito() {
        rt(2024, "1000");
        rt(2025, "6500");
        //nel 2024 la plusvalenza sotto i 2.000 euro non dà imposta: senza credito non c'è niente da chiedere
        assertFalse(chiede(riquadro(2025), Principale_RiportiGuida.Tipo.RIMBORSO));
        //un credito di 400 nel 2024 che non si usa: resta 400, e nel 2025 si chiede quanto ne è stato chiesto a rimborso
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "400");
        Principale_MieDichiarazioni.Riquadro r = riquadro(2025);
        Principale_RiportiGuida.Domanda q = r.domande().stream().filter(x -> x.tipo() == Principale_RiportiGuida.Tipo.RIMBORSO).findFirst().orElse(null);
        assertNotNull(q);
        assertEquals(0, d("400").compareTo(q.credito()));
        //con l'anno prima archiviato il credito non si chiede a mano
        assertFalse(chiede(r, Principale_RiportiGuida.Tipo.CREDITO_RT45));
    }

    @Test
    void ilCreditoDiUnaDichiarazioneCheIlProgrammaNonHaSiChiedeDal2024() {
        rt(2025, "6500");
        assertTrue(chiede(riquadro(2025), Principale_RiportiGuida.Tipo.CREDITO_RT45));
        archivio.clear();
        rt(2023, "6500");
        assertFalse(chiede(riquadro(2023), Principale_RiportiGuida.Tipo.CREDITO_RT45), "l'imposta sulle cripto c'è dal 2023");
    }

    @Test
    void lImpostaSiConfermaSoloDopoLeDomandeDaCuiDipende() {
        rt(2025, "6500");
        rw(2025, "8");
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2025, "0");
        //manca il credito dell'anno prima: l'imposta non si propone ancora
        assertFalse(chiede(riquadro(2025), Principale_RiportiGuida.Tipo.IMPOSTA_RT90));
        dichiara(VersamentiF24.CHIAVE_RT45, 2025, "0");
        Principale_MieDichiarazioni.Riquadro r = riquadro(2025);
        Principale_RiportiGuida.Domanda q = r.domande().stream().filter(x -> x.tipo() == Principale_RiportiGuida.Tipo.IMPOSTA_RT90).findFirst().orElse(null);
        assertNotNull(q);
        //6.500 per il 26% = 1.690
        assertEquals(0, d("1690").compareTo(q.rimborsoNoto()), "il campo si apre con l'imposta calcolata");
        assertEquals(Principale_MieDichiarazioni.Stato.DA_COMPLETARE, r.stato());
    }

    @Test
    void conTutteLeRisposteRestaSoloDaVersare() {
        rt(2025, "6500");
        rw(2025, "8");
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2025, "0");
        dichiara(VersamentiF24.CHIAVE_RT45, 2025, "0");
        dichiara(VersamentiF24.CHIAVE_RT90, 2025, "1690");
        dichiara(VersamentiF24.CHIAVE_RW8_ACCONTI, 2025, "1");
        Principale_MieDichiarazioni.Riquadro r = riquadro(2025);
        assertTrue(r.domande().isEmpty());
        assertEquals(Principale_MieDichiarazioni.Stato.DA_VERSARE, r.stato());
        assertEquals(0, d("1690").compareTo(r.daVersare()));
        versamenti.add(new Principale_Versamenti.Versamento(1, "1715", 2025, LocalDate.of(2026, 5, 2), d("1690"), "", 0));
        assertEquals(Principale_MieDichiarazioni.Stato.COMPLETA, riquadro(2025).stato());
    }

    @Test
    void ilBolloChiedeIlCreditoInizialeELaParteCompensata() {
        rw(2025, "300");
        assertTrue(chiede(riquadro(2025), Principale_RiportiGuida.Tipo.CREDITO_RW8));
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2025, "40");
        Principale_MieDichiarazioni.Riquadro r = riquadro(2025);
        assertFalse(chiede(r, Principale_RiportiGuida.Tipo.CREDITO_RW8));
        assertTrue(chiede(r, Principale_RiportiGuida.Tipo.COMPENSATO_RW8));
        dichiara(VersamentiF24.CHIAVE_RW8_COL3, 2025, "0");
        assertFalse(chiede(riquadro(2025), Principale_RiportiGuida.Tipo.COMPENSATO_RW8), "zero è una risposta");
        archivio.clear();
        rw(2023, "300");
        assertFalse(chiede(riquadro(2023), Principale_RiportiGuida.Tipo.CREDITO_RW8), "il 2023 è il primo anno del bollo");
    }

    @Test
    void chiNonHaVersatoGliAccontiDelBolloLoDice() {
        rt(2025, "6500");
        rw(2024, "300");
        rw(2025, "320");
        dichiara(VersamentiF24.CHIAVE_RT45, 2025, "0");
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2024, "0");
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2025, "0");
        Principale_MieDichiarazioni.Riquadro r = riquadro(2025);
        Principale_RiportiGuida.Domanda q = r.domande().stream().filter(x -> x.tipo() == Principale_RiportiGuida.Tipo.ACCONTI_BOLLO).findFirst().orElseThrow();
        assertTrue(q.testo().contains("non risultano acconti"), q.testo());
        assertEquals("Non li ho versati", GUI_RiportiGuida.SceltaAcconti(q));
        //riguarda solo il bollo: l'imposta sulle plusvalenze si conferma lo stesso e l'anno dopo non aspetta
        assertTrue(chiede(r, Principale_RiportiGuida.Tipo.IMPOSTA_RT90));
        assertTrue(chiede(riquadro(2024), Principale_RiportiGuida.Tipo.ACCONTI_BOLLO));
        assertTrue(r.attesa() == null);

        //versato solo il primo dei due: la domanda è se ce ne sono altri
        versamenti.add(new Principale_Versamenti.Versamento(1, "1728", 2025, LocalDate.of(2025, 6, 30), d("120"), "", 0));
        q = riquadro(2025).domande().stream().filter(x -> x.tipo() == Principale_RiportiGuida.Tipo.ACCONTI_BOLLO).findFirst().orElseThrow();
        assertTrue(q.testo().contains("120") && q.testo().contains("altri"), q.testo());
        assertEquals("Non ne ho versati altri", GUI_RiportiGuida.SceltaAcconti(q));

        //la risposta chiude la domanda e si ritrova fra quelle date
        dichiara(VersamentiF24.CHIAVE_RW8_ACCONTI, 2025, "1");
        r = riquadro(2025);
        assertFalse(chiede(r, Principale_RiportiGuida.Tipo.ACCONTI_BOLLO));
        assertTrue(r.date().domande().stream().anyMatch(x -> x.tipo() == Principale_RiportiGuida.Tipo.ACCONTI_BOLLO));
        //con tutti e due versati non c'è niente da chiedere
        dichiarati.remove(VersamentiF24.CHIAVE_RW8_ACCONTI + "|2025");
        versamenti.add(new Principale_Versamenti.Versamento(2, "1729", 2025, LocalDate.of(2025, 12, 1), d("180"), "", 0));
        assertFalse(chiede(riquadro(2025), Principale_RiportiGuida.Tipo.ACCONTI_BOLLO));
    }

    @Test
    void gliAccontiSiChiedonoSoloAdAnnoFinito() {
        rw(2025, "320");
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2025, "0");
        Principale_MieDichiarazioni.Dati inCorso = new Principale_MieDichiarazioni.Dati(archivio, minus, utilizzi, (k, a) -> dichiarati.get(k + "|" + a), versamenti,
                LocalDate.of(2025, 12, 23));
        assertTrue(Principale_MieDichiarazioni.Esamina(inCorso).get(0).domande().isEmpty(), "si possono ancora versare");
        assertTrue(chiede(riquadro(2025), Principale_RiportiGuida.Tipo.ACCONTI_BOLLO));
        //il 2023 aveva solo le colonne 1 e 5
        archivio.clear();
        rw(2023, "300");
        assertFalse(chiede(riquadro(2023), Principale_RiportiGuida.Tipo.ACCONTI_BOLLO));
    }

    @Test
    void unaCorrezioneDiUnAnnoCambiaQuelliDopo() {
        rt(2024, "-5000");
        rt(2025, "9000");
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "0");
        //la perdita del 2024 risulta non indicata: nel 2025 non si usa
        minus.add(new Principale_Riporti.Minusvalenza(7, Principale_Riporti.Gruppo.CRIPTO, 2024, d("5000"), d("3000"), false,
                Principale_Riporti.PROVENIENZA_RISPOSTA, ""));
        List<Principale_MieDichiarazioni.Riquadro> prima = Principale_MieDichiarazioni.Esamina(dati());
        //corretta: è indicata, e nel 2025 si usano 3.000 euro
        minus.set(0, new Principale_Riporti.Minusvalenza(7, Principale_Riporti.Gruppo.CRIPTO, 2024, d("5000"), d("3000"), true,
                Principale_Riporti.PROVENIENZA_DICHIARAZIONE, ""));
        List<Principale_MieDichiarazioni.Riquadro> dopo = Principale_MieDichiarazioni.Esamina(dati());
        assertEquals(List.of(2025), Principale_MieDichiarazioni.Cambiati(prima, dopo, 2024));
        assertTrue(Principale_MieDichiarazioni.Cambiati(dopo, dopo, 2024).isEmpty());
    }

    @Test
    void cambiareSoloLeDomandeNonDiceCheINumeriSonoCambiati() {
        rt(2024, "1000");
        rt(2025, "6500");
        dichiara(VersamentiF24.CHIAVE_RX21_COL4, 2024, "0");
        List<Principale_MieDichiarazioni.Riquadro> prima = Principale_MieDichiarazioni.Esamina(dati());
        //un credito nel 2024: nel 2025 nasce la domanda sul rimborso, ma i numeri del 2025 non cambiano finché non c'è la risposta
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "400");
        List<Principale_MieDichiarazioni.Riquadro> dopo = Principale_MieDichiarazioni.Esamina(dati());
        assertTrue(chiede(dopo.get(1), Principale_RiportiGuida.Tipo.RIMBORSO));
        assertTrue(Principale_MieDichiarazioni.Cambiati(prima, dopo, 2024).isEmpty());
    }

    @Test
    void i_righiDel2023HannoINomiDelSuoModulo() {
        rt(2023, "6500");
        Principale_MieDichiarazioni.Riquadro r = riquadro(2023);
        List<String> righi = r.risultato().stream().map(Principale_MieDichiarazioni.Riga::rigo).toList();
        assertTrue(righi.contains("RT33 col. 2"), righi.toString());
        assertTrue(righi.contains("RT39"), righi.toString());
        //2023: si tassa solo la parte oltre i 2.000 euro, 4.500 per il 26% = 1.170
        assertEquals(0, d("1170").compareTo(r.risultato().stream().filter(x -> x.rigo().equals("RT39")).findFirst().get().importo()));
    }

    @Test
    void ilRiassuntoDiceLoStatoInParoleSemplici() {
        rt(2025, "6500");
        Principale_MieDichiarazioni.Riquadro r = riquadro(2025);
        String t = Principale_MieDichiarazioni.Riassunto(r);
        assertTrue(t.startsWith("Da completare."), t);
        assertTrue(t.contains("Manca il W/RW."), t);
        assertFalse(t.contains(";"));
    }

    @Test
    void ilRiassuntoDiceQualeDichiarazioneManca() {
        rw(2023, "100");
        rt(2025, "6500");
        assertTrue(Principale_MieDichiarazioni.Riassunto(riquadro(2023)).contains("Manca il T/RT."));
        assertEquals("Il T/RT e il W/RW del 2024 sono ancora da preparare.", Principale_MieDichiarazioni.Riassunto(riquadro(2024)));
        assertTrue(Principale_MieDichiarazioni.Riassunto(riquadro(2025)).contains("Manca il W/RW."));
    }

    @Test
    void unAnnoAspettaQuelloPrimaAncoraDaCompletare() {
        rt(2024, "-5000");
        rt(2025, "9000");
        Principale_MieDichiarazioni.Riquadro r = riquadro(2025);
        assertEquals(Integer.valueOf(2024), r.attesa(), "la perdita del 2024 non ha ancora una risposta");
        assertFalse(chiede(r, Principale_RiportiGuida.Tipo.IMPOSTA_RT90), "l'imposta del 2025 dipende da quella risposta");
        assertTrue(r.usoProposto().isEmpty());
        assertTrue(Principale_MieDichiarazioni.Riassunto(r).contains("Prima va completata la dichiarazione del 2024"));
        //la risposta data: il 2025 non aspetta più e propone l'uso dei 3.000 euro riportabili
        minus.add(new Principale_Riporti.Minusvalenza(7, Principale_Riporti.Gruppo.CRIPTO, 2024, d("5000"), d("3000"), true,
                Principale_Riporti.PROVENIENZA_DICHIARAZIONE, ""));
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "0");
        Principale_MieDichiarazioni.Riquadro dopo = riquadro(2025);
        assertEquals(null, dopo.attesa());
        assertEquals(0, d("3000").compareTo(Principale_RiportiGuida.Totale(dopo.usoProposto())));
        //(9.000 - 3.000) per il 26% = 1.560
        assertEquals(0, d("1560").compareTo(dopo.domande().stream().filter(q -> q.tipo() == Principale_RiportiGuida.Tipo.IMPOSTA_RT90)
                .findFirst().get().rimborsoNoto()));
    }

    @Test
    void unAnnoInPerditaMostraLaPerditaENonChiedeUnImpostaZero() {
        rt(2024, "-5000");
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "0");
        minus.add(new Principale_Riporti.Minusvalenza(7, Principale_Riporti.Gruppo.CRIPTO, 2024, d("5000"), d("3000"), true,
                Principale_Riporti.PROVENIENZA_DICHIARAZIONE, ""));
        Principale_MieDichiarazioni.Riquadro r = riquadro(2024);
        assertFalse(chiede(r, Principale_RiportiGuida.Tipo.IMPOSTA_RT90));
        assertTrue(r.risultato().stream().noneMatch(x -> x.nome().startsWith("Plusvalenza")), "non una plusvalenza zero");
        Principale_MieDichiarazioni.Riga riporto = r.risultato().stream().filter(x -> x.nome().startsWith("Perdita da riportare")).findFirst().get();
        //nel 2024 si riporta la parte oltre i 2.000 euro, come stampa il PDF
        assertEquals(0, d("3000").compareTo(riporto.importo()));
        assertEquals("RT57 col. 1 e RT105 colonna 5", riporto.rigo());
        archivio.clear();
        rt(2023, "-5000");
        assertTrue(riquadro(2023).risultato().stream().anyMatch(x -> "RT33 col. 1 e RT94 colonna 5".equals(x.rigo())));
    }

    @Test
    void soloPerIl2024SiChiedeQuantoCreditoEGiaStatoUsatoInF24() {
        rt(2024, "9000");
        rt(2025, "9000");
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "400");
        dichiara(VersamentiF24.CHIAVE_RT45, 2025, "100");
        assertTrue(chiede(riquadro(2024), Principale_RiportiGuida.Tipo.COMPENSATO_RT112));
        assertFalse(chiede(riquadro(2025), Principale_RiportiGuida.Tipo.COMPENSATO_RT112), "il modulo del 2025 non ha la colonna 2");
        dichiara(VersamentiF24.CHIAVE_RT112_COL2, 2024, "150");
        assertFalse(chiede(riquadro(2024), Principale_RiportiGuida.Tipo.COMPENSATO_RT112));
        //7.000 oltre la soglia per il 26% = 1.820, meno i 250 euro di credito che restano
        assertTrue(riquadro(2024).risultato().stream().anyMatch(x -> "1715".equals(x.codice()) && x.importo().compareTo(new java.math.BigDecimal("1570")) == 0),
                riquadro(2024).risultato().toString());
    }

    // ------------------------------------------------------------------------------------------ correggere le risposte già date

    private static Principale_RiportiGuida.Domanda data(Principale_MieDichiarazioni.Riquadro r, Principale_RiportiGuida.Tipo t) {
        return r.date().domande().stream().filter(q -> q.tipo() == t).findFirst().orElse(null);
    }

    private static Principale_Riporti.Minusvalenza perdita2024(boolean indicata, String provenienza) {
        return new Principale_Riporti.Minusvalenza(7, Principale_Riporti.Gruppo.CRIPTO, 2024, d("5000"), d("3000"), indicata, provenienza, "");
    }

    @Test
    void leRisposteDateSiRitrovanoConIlLoroValore() {
        rt(2024, "9000");
        rw(2024, "20");
        assertTrue(riquadro(2024).date().domande().isEmpty(), "senza risposte non c'è niente da correggere");
        assertFalse(riquadro(2024).date().Correggibili());
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "400");
        dichiara(VersamentiF24.CHIAVE_RT112_COL2, 2024, "150");
        dichiara(VersamentiF24.CHIAVE_RT90, 2024, "1570");
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2024, "0");
        Principale_MieDichiarazioni.Riquadro r = riquadro(2024);
        assertTrue(r.date().Correggibili());
        assertEquals(List.of(Principale_RiportiGuida.Tipo.CREDITO_RT45, Principale_RiportiGuida.Tipo.COMPENSATO_RT112, Principale_RiportiGuida.Tipo.CREDITO_RW8,
                Principale_RiportiGuida.Tipo.IMPOSTA_RT90), r.date().domande().stream().map(Principale_RiportiGuida.Domanda::tipo).toList());
        assertEquals(0, d("400").compareTo(data(r, Principale_RiportiGuida.Tipo.CREDITO_RT45).rimborsoNoto()));
        assertEquals(0, d("400").compareTo(data(r, Principale_RiportiGuida.Tipo.COMPENSATO_RT112).credito()), "il credito che non può superare");
        assertEquals(0, d("0").compareTo(data(r, Principale_RiportiGuida.Tipo.CREDITO_RW8).rimborsoNoto()), "zero è una risposta");
        assertTrue(r.date().diverse().isEmpty(), r.date().diverse().toString());
        //quello che non ha ancora una risposta resta fra le domande, non fra le risposte
        for (Principale_RiportiGuida.Domanda q : r.domande()) assertEquals(null, data(r, q.tipo()));
    }

    @Test
    void unaPerditaRispostaSiCorreggeNelSuoAnnoUnaScrittaAManoNo() {
        rt(2024, "-5000");
        rt(2025, "9000");
        minus.add(perdita2024(false, Principale_Riporti.PROVENIENZA_DICHIARAZIONE));
        assertEquals(null, data(riquadro(2024), PERDITA), "da confermare: è ancora una domanda");
        minus.set(0, perdita2024(false, Principale_Riporti.PROVENIENZA_RISPOSTA));
        assertEquals(7, data(riquadro(2024), PERDITA).minus().id());
        assertEquals(Boolean.FALSE, Principale_RiportiGuida.RispostaNota(data(riquadro(2024), PERDITA).minus()));
        assertEquals(null, data(riquadro(2025), PERDITA));
        assertEquals(null, data(riquadro(2025), Principale_RiportiGuida.Tipo.CONFERMA), "si corregge una volta sola, nel suo anno");
        minus.set(0, perdita2024(true, Principale_Riporti.PROVENIENZA_MANUALE));
        assertEquals(null, data(riquadro(2024), PERDITA), "scritta a mano: sta in Prima di cominciare");
        //di un anno che la scheda non mostra: nella prima sezione
        minus.set(0, new Principale_Riporti.Minusvalenza(8, Principale_Riporti.Gruppo.FINANZIARIO, 2022, d("900"), d("900"), true,
                Principale_Riporti.PROVENIENZA_DICHIARAZIONE, ""));
        assertNotNull(data(riquadro(2024), Principale_RiportiGuida.Tipo.CONFERMA));
        assertEquals(null, data(riquadro(2025), Principale_RiportiGuida.Tipo.CONFERMA));
    }

    @Test
    void ilRimborsoSiCorreggeFincheIlCreditoCoincide() {
        rt(2024, "1000");
        rt(2025, "6500");
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "400");
        dichiara(VersamentiF24.CHIAVE_RX21_COL4, 2024, "40");
        dichiara(VersamentiF24.CHIAVE_RT45, 2025, "360");
        Principale_MieDichiarazioni.Riquadro r = riquadro(2025);
        Principale_RiportiGuida.Domanda q = data(r, Principale_RiportiGuida.Tipo.RIMBORSO);
        assertEquals(0, d("40").compareTo(q.rimborsoNoto()));
        assertEquals(0, d("400").compareTo(q.credito()));
        assertTrue(r.date().diverse().isEmpty());
        //il credito del 2024 corretto a 200: nel 2025 restano scritti 360, e si corregge l'importo partendo da quello scritto
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "200");
        r = riquadro(2025);
        assertEquals(null, data(r, Principale_RiportiGuida.Tipo.RIMBORSO));
        q = data(r, Principale_RiportiGuida.Tipo.CREDITO_RT45);
        assertEquals(0, d("360").compareTo(q.rimborsoNoto()), "salvare senza toccarlo non lo cambia");
        assertTrue(q.testo().contains("Da riportare risultano 160,00 euro"), q.testo());
        assertEquals(1, r.date().diverse().size());
        //nessun credito nel 2024: quello scritto resta da rivedere, uno zero no
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "0");
        assertTrue(riquadro(2025).date().diverse().get(0).endsWith("risulta zero."), riquadro(2025).date().diverse().toString());
        dichiara(VersamentiF24.CHIAVE_RT45, 2025, "0");
        assertTrue(riquadro(2025).date().diverse().isEmpty());
        assertEquals(null, data(riquadro(2025), Principale_RiportiGuida.Tipo.CREDITO_RT45));
    }

    @Test
    void unaCorrezioneDiUnAnnoPrimaSegnaGliAnniConUnaRispostaCheNonCoincidePiu() {
        rt(2024, "1000");
        rt(2025, "6500");
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "400");
        dichiara(VersamentiF24.CHIAVE_RX21_COL4, 2024, "0");
        dichiara(VersamentiF24.CHIAVE_RT45, 2025, "400");
        List<Principale_MieDichiarazioni.Riquadro> prima = Principale_MieDichiarazioni.Esamina(dati());
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "100");
        //i righi del 2025 partono dal credito scritto e non cambiano, ma quel credito non è più quello del 2024
        assertEquals(List.of(2025), Principale_MieDichiarazioni.Cambiati(prima, Principale_MieDichiarazioni.Esamina(dati()), 2024));
    }

    @Test
    void lUsoRegistratoSiConfrontaConQuelloCheRisulta() {
        rt(2024, "-5000");
        rt(2025, "9000");
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "0");
        minus.add(perdita2024(true, Principale_Riporti.PROVENIENZA_DICHIARAZIONE));
        assertEquals(null, riquadro(2025).date().usoNuovo(), "niente di registrato: si propone, non si corregge");
        utilizzi = List.of(new Principale_Riporti.Utilizzo(1, 7, 2025, d("3000.00"), ""));
        assertEquals(null, riquadro(2025).date().usoNuovo(), "3.000 registrati, 3.000 che risultano");
        assertEquals(0, d("3000").compareTo(riquadro(2025).date().usoRegistrato()));
        //la perdita non era indicata: non si usa, e quello registrato va tolto
        minus.set(0, perdita2024(false, Principale_Riporti.PROVENIENZA_RISPOSTA));
        Principale_MieDichiarazioni.Riquadro r = riquadro(2025);
        assertNotNull(r.date().usoNuovo());
        assertTrue(r.date().usoNuovo().isEmpty());
        assertTrue(r.date().Correggibili());
        assertEquals(1, r.date().diverse().size());
    }

    @Test
    void dopoUnaCorrezioneSiRichiedeLImpostaSoloSeECambiata() {
        rt(2025, "6500");
        dichiara(VersamentiF24.CHIAVE_RT45, 2025, "0");
        dichiara(VersamentiF24.CHIAVE_RT90, 2025, "1690");
        Principale_MieDichiarazioni.Riquadro prima = riquadro(2025);
        Principale_RiportiGuida.Domanda credito = data(prima, Principale_RiportiGuida.Tipo.CREDITO_RT45), imposta = data(prima, Principale_RiportiGuida.Tipo.IMPOSTA_RT90);
        List<Principale_RiportiGuida.Risposta> risposte = List.of(new Principale_RiportiGuida.Risposta(credito, null, d("100")),
                new Principale_RiportiGuida.Risposta(imposta, null, d("1690")));
        assertTrue(Principale_MieDichiarazioni.DaChiedereDopo(prima, prima, risposte).isEmpty(), "niente di cambiato, niente da chiedere");
        dichiara(VersamentiF24.CHIAVE_RT45, 2025, "100");
        Principale_MieDichiarazioni.Riquadro dopo = riquadro(2025);
        List<Principale_RiportiGuida.Domanda> nuove = Principale_MieDichiarazioni.DaChiedereDopo(prima, dopo, risposte);
        assertEquals(1, nuove.size());
        assertEquals(0, d("1590").compareTo(nuove.get(0).rimborsoNoto()), "si apre con l'imposta che risulta adesso");
        //l'utente ha riscritto l'imposta nella stessa finestra: vale la sua
        dichiara(VersamentiF24.CHIAVE_RT90, 2025, "1600");
        assertTrue(Principale_MieDichiarazioni.DaChiedereDopo(prima, riquadro(2025), List.of(risposte.get(0),
                new Principale_RiportiGuida.Risposta(imposta, null, d("1600")))).isEmpty());
        assertEquals(1, riquadro(2025).date().diverse().size(), "ma la sezione dice che è diversa da quella calcolata");
        //una risposta tolta apposta non si richiede subito, resta nella sezione
        dichiarati.remove(VersamentiF24.CHIAVE_RT45 + "|2025");
        assertTrue(Principale_MieDichiarazioni.DaChiedereDopo(prima, riquadro(2025), List.of(new Principale_RiportiGuida.Risposta(credito, null, null)))
                .stream().noneMatch(q -> q.tipo() == Principale_RiportiGuida.Tipo.CREDITO_RT45));
        assertTrue(chiede(riquadro(2025), Principale_RiportiGuida.Tipo.CREDITO_RT45));
    }

    @Test
    void iTestiDelleRisposteNonHannoPuntoEVirgola() {
        rt(2024, "1000");
        rt(2025, "6500");
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "100");
        dichiara(VersamentiF24.CHIAVE_RT45, 2025, "400");
        dichiara(VersamentiF24.CHIAVE_RT90, 2025, "1");
        for (Principale_MieDichiarazioni.Riquadro r : Principale_MieDichiarazioni.Esamina(dati())) {
            for (String t : r.date().diverse()) assertFalse(t.contains(";"), t);
            for (Principale_RiportiGuida.Domanda q : r.date().domande()) assertFalse(q.testo().contains(";"), q.testo());
        }
        assertEquals(2, riquadro(2025).date().diverse().size());
    }

    @Test
    void gliAnniDaPreparareSiVedonoSenzaCambiareGliAltri() {
        rt(2024, "9000");
        rw(2024, "100");
        List<Principale_MieDichiarazioni.Riquadro> soli = Principale_MieDichiarazioni.Esamina(dati());
        List<Principale_MieDichiarazioni.Riquadro> tutti = Principale_MieDichiarazioni.ConAnniDaPreparare(dati(), List.of(2021, 2022, 2023, 2024, 2025, 2026));
        //2021 e 2022 stanno nella loro sezione, per il 2026 non ci sono ancora i moduli
        assertEquals(List.of(2023, 2024, 2025), tutti.stream().map(Principale_MieDichiarazioni.Riquadro::anno).toList());
        assertEquals(Principale_MieDichiarazioni.Stato.MANCA_DICHIARAZIONE, tutti.get(0).stato());
        assertEquals(soli.get(0), tutti.get(1), "gli anni vuoti non cambiano quelli che ci sono");
        assertEquals(Principale_MieDichiarazioni.Stato.MANCA_DICHIARAZIONE, tutti.get(2).stato());
    }
}
