package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_Carte.Tipo;
import com.giacenzecrypto.giacenze_crypto.Principale_Carte.Voce;
import com.giacenzecrypto.giacenze_crypto.Principale_CarteVista.*;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** I conti e i testi della pagina <i>Tutte le carte</i> ({@link Principale_CarteVista}): gruppi, confronto fra anni, spese che si ripetono, che cosa manca. Righe inventate. */
class Principale_CarteVistaTest {

    static final Principale_CarteCategorie.Regole REGOLE = Principale_CarteCategorie.Interpreta("""
            {"categorie": [{"nome": "Abbonamenti", "parole": ["streamflix"]}, {"nome": "Supermercati", "parole": ["supermarket"]}, {"nome": "Ristoranti", "parole": ["pizzer*"]}]}""", "prova");

    static Voce v(String carta, String data, Tipo tipo, String descrizione, String importo) {
        return new Voce(carta, data, tipo, descrizione, new BigDecimal(importo), "", null);
    }

    static Voce s(String data, String esercente, String importo) {
        return v(Principale_Carte.CARTA_CRYPTOCOM, data + " 10:00:00", Tipo.SPESA, esercente, importo);
    }

    /** Una spesa in cripto, con le note del file della carta o senza. */
    static Voce c(String carta, String data, String id, String note, String importo, boolean senzaPrezzo) {
        return new Voce(carta, data + " 10:00", Tipo.SPESA, "Pagamento con carta " + carta, new BigDecimal(importo), note, id, senzaPrezzo);
    }

    static Archivio a(Voce... l) {
        return new Archivio(List.of(l), Map.of(), REGOLE, Map.of());
    }

    private static void uguale(String atteso, BigDecimal b) {
        assertEquals(0, new BigDecimal(atteso).compareTo(b), "atteso " + atteso + ", trovato " + b);
    }

    @Test
    void iGruppiFannoSempreIlTotaleERimborsiEScrittureDiverseStannoConLaLoroSpesa() {
        Archivio a = a(s("2026-02-01", "Supermarket Rossi", "-30"), s("2026-03-01", "SUPERMARKET  ROSSI", "-20"), v("Crypto.com", "2026-03-02 09:00:00", Tipo.RIMBORSO, "Refund: Supermarket Rossi", "5"),
                v("Crypto.com", "2026-03-03 09:00:00", Tipo.CONTANTI, "ATM", "-50"), v("Crypto.com", "2026-03-03 09:00:01", Tipo.COMMISSIONE, "ATM Fee", "-1"), v("Crypto.com", "2026-03-04 09:00:00", Tipo.RICARICA, "EUR Deposit", "500"),
                c("ether.fi", "2026-03-05", "ID1", "Carta ether.fi: Supermarket Rossi, 05/03/2026, addebito 10,00 EUR", "-10", false), c("OKX", "2026-03-06", "ID2", "", "-7", false));
        BigDecimal tutto = Principale_CarteVista.Speso(a.voci);
        uguale("113", tutto);
        List<Gruppo> e = Principale_CarteVista.PerEsercente(a, a.voci);
        assertEquals(List.of("Supermarket Rossi", Principale_CarteVista.CONTANTI, Principale_CarteVista.SENZA_ESERCENTE), e.stream().map(Gruppo::nome).toList());
        assertEquals(List.of("Crypto.com", "ether.fi"), e.get(0).Carte());
        uguale("55", e.get(0).Speso());
        uguale("20", e.get(0).Media());
        assertEquals("Supermercati", e.get(0).categoria());
        assertTrue(e.get(0).Esercente());
        assertFalse(e.get(1).Esercente() || e.get(2).Esercente());
        for (List<Gruppo> l : List.of(e, Principale_CarteVista.PerCategoria(a, a.voci), Principale_CarteVista.PerMese(a, a.voci))) uguale(tutto.toPlainString(), l.stream().map(Gruppo::Speso).reduce(BigDecimal.ZERO, BigDecimal::add));
        assertEquals("49%", Principale_CarteVista.InPercento(Principale_CarteVista.Quota(e.get(0).Speso(), tutto)));
        assertEquals("<1%", Principale_CarteVista.InPercento(Principale_CarteVista.Quota(BigDecimal.ONE, new BigDecimal("900"))));
        assertNull(Principale_CarteVista.Quota(BigDecimal.ZERO, tutto));
        assertEquals(List.of("Marzo 2026", "Febbraio 2026"), Principale_CarteVista.PerMese(a, a.voci).stream().map(Gruppo::nome).toList());
    }

    @Test
    void lAndamentoHaTuttiIMesiDellAnnoOTuttiGliAnni() {
        Archivio a = a(s("2025-04-01", "Uno", "-30"), s("2026-02-01", "Uno", "-10"));
        var m = Principale_CarteVista.Andamento(a, null, 2026);
        assertEquals(12, m.size());
        uguale("10", m.get("2026-02"));
        uguale("0", m.get("2026-04"));
        assertEquals(List.of("2025", "2026"), new ArrayList<>(Principale_CarteVista.Andamento(a, null, 0).keySet()));
    }

    @Test
    void lAnnoInCorsoSiConfrontaConGliStessiGiorniDellAnnoPrima() {
        LocalDate oggi = LocalDate.of(2026, 6, 15);
        Archivio a = a(s("2025-01-05", "Uno", "-60"), s("2025-06-15", "Uno", "-40"), s("2025-06-16", "Uno", "-900"), s("2026-03-01", "Uno", "-121"));
        assertEquals("21% in più che nello stesso periodo del 2025, quando erano 100,00 €.", Principale_CarteVista.Confronto(a, null, 2026, oggi));
        assertEquals("88% in meno che nel 2025, quando erano 1.000,00 €.", Principale_CarteVista.Confronto(a, null, 2026, LocalDate.of(2027, 1, 2)));
        assertEquals("", Principale_CarteVista.Confronto(a, null, 2025, oggi), "prima non c'è niente");
        assertEquals("", Principale_CarteVista.Confronto(a, null, 0, oggi));
        //un anno di cui manca l'inizio sembrerebbe più povero solo perché mancano i dati
        Archivio b = a(s("2025-08-05", "Uno", "-60"), s("2026-03-01", "Uno", "-121"));
        assertEquals("Nel 2025 i movimenti cominciano il 05/08/2025, quindi i due anni non si confrontano.", Principale_CarteVista.Confronto(b, null, 2026, LocalDate.of(2026, 12, 20)));
        //una riga di un anno ancora prima non riempie i mesi che mancano
        Archivio c = a(s("2024-02-01", "Uno", "-5"), s("2025-08-05", "Uno", "-60"), s("2026-03-01", "Uno", "-121"));
        assertTrue(Principale_CarteVista.Confronto(c, null, 2026, LocalDate.of(2026, 12, 20)).startsWith("Nel 2025 i movimenti cominciano"));
        //chi usa la carta di rado può non aver speso niente a gennaio
        Archivio d = a(s("2024-02-01", "Uno", "-5"), s("2025-02-20", "Uno", "-100"), s("2026-03-01", "Uno", "-121"));
        assertTrue(Principale_CarteVista.Confronto(d, null, 2026, LocalDate.of(2026, 12, 20)).startsWith("21% in più"));
    }

    @Test
    void siRipeteChiHaUnaSpesaAlMeseDelloStessoImportoOQuasi() {
        List<Voce> l = new ArrayList<>();
        for (int m = 1; m <= 6; m++) {
            String d = "2026-0" + m + "-12";
            l.add(s(d, "Streamflix", m < 5 ? "-9.99" : "-10.99"));
            l.add(s(d, "Mercato", "-" + (20 + 10 * m)));
            l.add(s(d, "Due Volte", "-5"));
            l.add(s("2026-0" + m + "-20", "Due Volte", "-5"));
            if (m != 4) l.add(s(d, "Saltato", "-8"));
            if (m < 5) l.add(s(d, "Smesso", "-12"));
        }
        Archivio a = new Archivio(l, Map.of(), REGOLE, Map.of());
        List<Ripetuta> r = Principale_CarteVista.Ripetute(a, null, 2026, LocalDate.of(2026, 6, 30));
        assertEquals(List.of("Streamflix Ogni mese", "Smesso Fino a 04/2026"), r.stream().map(x -> x.nome() + " " + x.InBreve()).toList());
        uguale("10.99", r.get(0).importo());
        //a luglio l'addebito può ancora dover arrivare, ad agosto no
        assertNull(Principale_CarteVista.Ripetute(a, null, 2026, LocalDate.of(2026, 7, 3)).get(0).finita());
        assertTrue(Principale_CarteVista.Ripetute(a, null, 2026, LocalDate.of(2026, 8, 3)).stream().allMatch(x -> x.finita() != null));
        //ad aprile «Smesso» andava ancora avanti, e l'anno dopo non se ne parla più. Con tutti gli anni sì
        assertEquals(List.of("Smesso Ogni mese", "Streamflix Ogni mese"), Principale_CarteVista.Ripetute(a, null, 2026, LocalDate.of(2026, 4, 30)).stream().map(x -> x.nome() + " " + x.InBreve()).toList());
        assertTrue(Principale_CarteVista.Ripetute(a, null, 2027, LocalDate.of(2027, 5, 1)).isEmpty());
        assertEquals(2, Principale_CarteVista.Ripetute(a, null, 0, LocalDate.of(2027, 5, 1)).size());
        //dopo un rincaro forte è sempre lo stesso abbonamento, con l'importo nuovo
        l.add(s("2026-07-12", "Streamflix", "-19.99"));
        r = Principale_CarteVista.Ripetute(new Archivio(l, Map.of(), REGOLE, Map.of()), null, 2026, LocalDate.of(2026, 7, 30));
        assertNull(r.get(0).finita());
        uguale("19.99", r.get(0).importo());
        assertEquals(LocalDate.of(2025, 12, 31), Principale_CarteVista.Fine(2025, LocalDate.of(2026, 6, 1)));
        assertEquals(LocalDate.of(2026, 6, 1), Principale_CarteVista.Fine(0, LocalDate.of(2026, 6, 1)));
    }

    /** Un abbonamento pagato ogni mese in due volte è una spesa al mese: contando le parti erano due, e non si ripeteva. */
    @Test
    void siRipeteAncheChiEscePerDueVolteDalWallet() {
        java.util.List<String[]> l = new java.util.ArrayList<>();
        for (int mese = 1; mese <= 4; mese++) {
            String spesa = "12403" + String.format("%02d", mese) + "10203077700001111", giorno = "2024-0" + mese + "-05";
            l.add(Principale_CarteTest.parte("20240" + mese + "05064000_X_1_1_PC", giorno + " 06:40", "USDG", "-" + mese, mese + ".00", "0", spesa, " 1/2"));
            l.add(Principale_CarteTest.parte("20240" + mese + "05072000_X_1_1_PC", giorno + " 07:20", "aXlrUSDG", "-9", 9 - mese + ".00", "0", spesa, " 2/2"));
        }
        Archivio x = a(Principale_Carte.DaMovimenti(l).toArray(Voce[]::new));
        assertEquals(4, x.voci.size());
        List<Principale_CarteVista.Ripetuta> r = Principale_CarteVista.Ripetute(x, null, 2024, LocalDate.of(2024, 4, 20));
        assertEquals(1, r.size());
        uguale("9", r.get(0).importo());
    }

    @Test
    void cheCosaMancaDiceSoloQuelloCheManca() {
        Voce ricarica = v("Crypto.com", "2026-02-01 09:00:00", Tipo.RICARICA, "EUR Deposit", "120");
        Archivio a = new Archivio(List.of(c("OKX", "2026-03-06", "ID1", "", "-7", false), c("OKX", "2026-03-07", "ID2", "", "0", true), c("ether.fi", "2026-03-05", "ID3", "Carta ether.fi: Bar Uno, 05/03/2026", "-10", false),
                c("Binance", "2026-03-08", "ID4", "", "-3", false), ricarica.ConDettaglio(Principale_Carte.DETTAGLIO_RICARICA_NON_ABBINATA), ricarica.ConDettaglio(Principale_Carte.DETTAGLIO_RICARICA_FUORI_DAL_FILE)),
                Map.of("Crypto.com", 2, "Nexo", 0), REGOLE, Map.of());
        Mancante m = Principale_CarteVista.CheCosaManca(a, null, 2026);
        assertEquals(List.of("Una spesa senza prezzo", "2 spese OKX senza esercente", "2 righe Crypto.com senza euro", "Una ricarica che nel Fiat Wallet non c'è"), m.fatti().stream().map(Fatto::titolo).toList());
        assertEquals("OKX", m.fornitore());
        assertTrue(m.daCaricare());
        assertEquals("ID2", m.senzaPrezzo().idMovimento());
        assertTrue(m.fatti().get(1).testo().contains("estratto conto mensile in PDF"));
        assertTrue(m.fatti().get(3).testo().contains("01/02/2026"));
        //Binance non ha un file che aggiunga l'esercente: non si chiede niente
        assertTrue(Principale_CarteVista.CheCosaManca(a, "Binance", 2026).fatti().isEmpty());
        assertTrue(Principale_CarteVista.CheCosaManca(a, "ether.fi", 2026).fatti().isEmpty());
        assertFalse(m.fatti().toString().contains(";"));
    }

    @Test
    void daClassificareTieneLeSpeseSenzaEsercenteUnaPerUna() {
        Archivio a = a(s("2026-02-01", "Bottega", "-30"), s("2026-02-09", "Bottega", "-20"), s("2026-02-03", "Supermarket Rossi", "-50"), c("OKX", "2026-03-06", "ID1", "", "-60", false), c("OKX", "2026-03-07", "ID2", "", "-1", false));
        List<DaDire> l = Principale_CarteVista.DaClassificare(a, a.voci);
        assertEquals(3, l.size());
        assertEquals(List.of(true, false, true), l.stream().map(DaDire::SoloQuesta).toList());
        assertEquals("Bottega", l.get(1).Nome());
        assertEquals("2026-02-09 10:00:00", l.get(1).esempio().data());
        assertEquals(31, Principale_CarteVista.Classificato(a, a.voci));
        assertEquals(100, Principale_CarteVista.Classificato(a, List.of(a.voci.stream().filter(x -> x.descrizione().startsWith("Super")).findFirst().orElseThrow())));
        //una categoria scritta dall'utente si propone anche per gli altri, e chi l'ha avuta esce dall'elenco
        Archivio b = a.Con(Map.of("bottega", "Regali"));
        assertEquals(List.of("Abbonamenti", "Supermercati", "Ristoranti", "Regali"), Principale_CarteVista.Categorie(b));
        assertEquals(2, Principale_CarteVista.DaClassificare(b, b.voci).size());
        //quasi tutto non è tutto
        Archivio quasi = a(s("2026-02-01", "Supermarket Rossi", "-9999"), s("2026-02-02", "Bottega", "-1"));
        assertEquals(99, Principale_CarteVista.Classificato(quasi, quasi.voci));
    }

    @Test
    void iDatiDiUnaSpesaInCripto() {
        String[] m = new String[Importazioni.ColonneTabella];
        java.util.Arrays.fill(m, "");
        m[8] = "USDC";
        m[10] = "-12.5";
        m[19] = "-0.42";
        Voce v = c("ether.fi", "2026-03-05", "ID1", "Carta ether.fi: Bar Uno, 05/03/2026 | Carta ether.fi: valore salvato 10,70 EUR, valore reale 10,64 EUR, spread " + MiniPay_SpeseCarta.Segno(new BigDecimal("0.06")) + " EUR (+0,56%)", "-10.64", false);
        assertEquals(List.of("È uscito", "Plusvalenza", "Costo del cambio"), Principale_CarteVista.InCripto(v, m).stream().map(x -> x[0]).toList());
        assertEquals(List.of("12,5 USDC", "-0,42 €", "0,06 €"), Principale_CarteVista.InCripto(v, m).stream().map(x -> x[1]).toList());
        assertTrue(Principale_CarteVista.InCripto(v, null).isEmpty());
        uguale("-1.2", Principale_CarteVista.Spread(c("OKX", "2026-03-05", "ID1", "spread " + MiniPay_SpeseCarta.Segno(new BigDecimal("-1.2")) + " EUR (-3,00%)", "-10", false)));
        //un rimborso è un deposito: torna la moneta, e non c'è una plusvalenza da dire
        String[] d = m.clone();
        d[8] = d[10] = "";
        d[11] = "USDC";
        d[13] = "3";
        assertEquals("È tornato", Principale_CarteVista.InCripto(c("ether.fi", "2026-03-05", "ID1", "", "3", false), d).get(0)[0]);
        assertEquals(1, Principale_CarteVista.InCripto(c("ether.fi", "2026-03-05", "ID1", "", "3", false), d).size());
    }

    @Test
    void iNomiDelleRighe() {
        assertEquals("Esercente non indicato", Principale_CarteVista.Nome(c("OKX", "2026-03-06", "ID1", "", "-7", false)));
        assertEquals("Rimborso, Bottega", Principale_CarteVista.Nome(v("Crypto.com", "2026-03-06", Tipo.RIMBORSO, "Refund: Bottega", "7")));
        assertEquals("Commissione sul prelievo", Principale_CarteVista.Nome(v("Crypto.com", "2026-03-06", Tipo.COMMISSIONE, "ATM Fee", "-2")));
        assertEquals("Commissione di cambio Bottega", Principale_CarteVista.Nome(v("Nexo", "2026-03-06", Tipo.COMMISSIONE, "Commissione di cambio Bottega", "-0.2")));
        assertEquals("Prelievo di contanti", Principale_CarteVista.Nome(v("Crypto.com", "2026-03-06", Tipo.CONTANTI, "ATM", "-20")));
    }
}
