package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Le categorie delle spese con carta ({@link Principale_CarteCategorie}): esercente, precedenza fra scelta dell'utente, MCC e parole
 * chiave, rimborsi nella categoria della spesa, elenco da classificare. Esercenti inventati.
 */
class Principale_CarteCategorieTest {

    private static final String REGOLE = """
            {"categorie": [
              {"nome": "Abbonamenti", "mcc": ["5815"], "parole": ["prime video", "streamflix"]},
              {"nome": "Supermercati", "mcc": ["5411"], "parole": ["supermarket", "ipermercat*"]},
              {"nome": "Ristoranti", "mcc": ["5812"], "parole": ["bar", "pizzer*"]},
              {"nome": "Acquisti online", "parole": ["shopzon"]}
            ]}""";

    private static Principale_CarteCategorie.Regole regole() {
        Principale_CarteCategorie.Regole r = Principale_CarteCategorie.Interpreta(REGOLE, "prova");
        assertNotNull(r);
        return r;
    }

    private static Principale_Carte.Voce cryptoCom(String descrizione, String importo) {
        BigDecimal i = new BigDecimal(importo);
        return new Principale_Carte.Voce("Crypto.com", "2024-03-05 10:00", i.signum() < 0 ? Principale_Carte.Tipo.SPESA : Principale_Carte.Tipo.RIMBORSO,
                descrizione, i, "", null);
    }

    private static Principale_Carte.Voce cripto(String id, String note, String importo) {
        return new Principale_Carte.Voce("MiniPay", "2024-03-06 11:00", Principale_Carte.Tipo.SPESA, "Pagamento con carta MiniPay",
                new BigDecimal(importo), note, id);
    }

    @Test
    void lEsercenteDiCryptoComPerdeIPrefissiDiRimborsoEDelCircuito() {
        assertEquals("Supermarket Rossi", Principale_CarteCategorie.Esercente(cryptoCom("Crv*Supermarket Rossi", "-10")));
        assertEquals("Supermarket Rossi", Principale_CarteCategorie.Esercente(cryptoCom("Refund: Crv*Supermarket Rossi", "3")));
        assertEquals("Supermarket Rossi", Principale_CarteCategorie.Esercente(cryptoCom("Refund reversal: Crv*Supermarket  Rossi", "-3")));
    }

    @Test
    void laChiaveTogliePunteggiaturaEParoleConCifreMaNonFondeNomiDiversi() {
        assertEquals("shopzon mktp it", Principale_CarteCategorie.ChiaveEsercente("Shopzon Mktp It*Ab12345 X9"));
        assertEquals("shopzon mktp it", Principale_CarteCategorie.ChiaveEsercente("SHOPZON MKTP IT*ZZ777"));
        assertFalse(Principale_CarteCategorie.ChiaveEsercente("Bar Centrale").equals(Principale_CarteCategorie.ChiaveEsercente("Bar Central")));
        assertEquals("4you 24h", Principale_CarteCategorie.Chiave(cryptoCom("Crv*4You 24H", "-3")), "solo parole con cifre: il nome intero");
    }

    @Test
    void lEsercenteDelleCarteCriptoVieneDalleNoteDellAbbinamento() {
        String nota = "Carta MiniPay 2/3: Pizzeria Da Gino, Paese Inventato (IT), MCC 5812, 06/03/2024, addebito 12,50 EUR, rif. abc";
        Principale_Carte.Voce v = cripto("ID1", nota, "-12.50");
        assertEquals("Pizzeria Da Gino", Principale_CarteCategorie.Esercente(v));
        assertEquals("5812", Principale_CarteCategorie.Mcc(v));
        assertEquals("Pizzeria Da Gino", Principale_CarteCategorie.EsercenteDaNote(
                "Carta ether.fi: Pizzeria Da Gino, 06/03/2024, addebito 12,50 USD | Carta ether.fi: valore salvato 11,00 EUR"));
        assertEquals("", Principale_CarteCategorie.EsercenteDaNote("Carta ether.fi: valore salvato 11,00 EUR"));
        //MiniPay scrive il contatore fra parentesi quando un movimento copre più pagamenti (B35)
        assertEquals("Forno Uno", Principale_CarteCategorie.EsercenteDaNote("Carta MiniPay (1/2): Forno Uno, Paese Inventato (IT), MCC 5462 | Carta MiniPay (2/2): Bar Due, MCC 5812"));
        assertEquals("", Principale_CarteCategorie.EsercenteDaNote("Carta MiniPay aggiunta a mano: niente"));
        Principale_Carte.Voce senza = cripto("ID2", "", "-5");
        assertEquals("", Principale_CarteCategorie.Esercente(senza));
        assertEquals("movimento:ID2", Principale_CarteCategorie.Chiave(senza), "senza esercente si classifica il movimento");
    }

    @Test
    void laPrecedenzaEsceltaDellUtentePoiMccPoiParoleChiave() {
        Principale_CarteCategorie.Regole r = regole();
        //MCC dice ristorante anche se il nome conterrebbe una parola di un'altra categoria
        Principale_Carte.Voce mcc = cripto("ID3", "Carta MiniPay: Supermarket Bar, MCC 5812, rif. x", "-4");
        assertEquals("Ristoranti", Principale_CarteCategorie.Categoria(mcc, Map.of(), r));
        assertEquals("Supermercati", Principale_CarteCategorie.Categoria(cryptoCom("Crv*Ipermercato Verde", "-30"), Map.of(), r), "inizio di parola");
        assertEquals("Abbonamenti", Principale_CarteCategorie.Categoria(cryptoCom("Crv*Prime Video", "-5"), Map.of(), r),
                "la prima categoria che corrisponde, nell'ordine del file");
        Map<String, String> scelte = Map.of("supermarket rossi", "Casa");
        assertEquals("Casa", Principale_CarteCategorie.Categoria(cryptoCom("Crv*Supermarket Rossi", "-10"), scelte, r));
        assertTrue(Principale_CarteCategorie.SceltaDallUtente(cryptoCom("Crv*Supermarket Rossi", "-10"), scelte));
    }

    @Test
    void leParoleChiaveValgonoComeParoleIntereOInizioDiParola() {
        Principale_CarteCategorie.Regole r = regole();
        assertEquals("Ristoranti", Principale_CarteCategorie.DaRegole("Bar Sport", "", r));
        assertNull(Principale_CarteCategorie.DaRegole("Barbiere Mario", "", r), "bar non trova Barbiere");
        assertEquals("Ristoranti", Principale_CarteCategorie.DaRegole("Pizzeria Luna", "", r));
        assertNull(Principale_CarteCategorie.DaRegole("La Superpizzeria", "", r), "pizzer* vale come inizio di parola");
        assertEquals("Acquisti online", Principale_CarteCategorie.DaRegole("Shopzon.It*Ab1", "", r));
    }

    @Test
    void iRimborsiStannoNellaCategoriaDellaSpesaEGliAltriTipiNonHannoCategoria() {
        Principale_CarteCategorie.Regole r = regole();
        Principale_Carte.Voce spesa = cryptoCom("Crv*Pizzeria Luna", "-40");
        Principale_Carte.Voce rimborso = cryptoCom("Refund: Crv*Pizzeria Luna", "15");
        Principale_Carte.Voce ricarica = new Principale_Carte.Voce("Crypto.com", "2024-03-01 09:00", Principale_Carte.Tipo.RICARICA, "EUR Deposit",
                new BigDecimal("100"), "", null);
        assertEquals("Ristoranti", Principale_CarteCategorie.Categoria(rimborso, Map.of(), r));
        assertEquals("Ricarica", Principale_CarteCategorie.Categoria(ricarica, Map.of(), r));
        Map<String, Principale_Carte.Totali> g = Principale_CarteCategorie.Raggruppa(List.of(spesa, rimborso, ricarica),
                v -> Principale_CarteCategorie.Categoria(v, Map.of(), r));
        assertEquals(0, new BigDecimal("25").compareTo(g.get("Ristoranti").UscitaNetta()), "40 di spesa meno 15 di rimborso");
        assertEquals(0, new BigDecimal("100").compareTo(g.get("Ricarica").ricariche()));
    }

    @Test
    void lElencoDaClassificareParteDalPiuCostosoESiSvuotaConLaScelta() {
        Principale_CarteCategorie.Regole r = regole();
        List<Principale_Carte.Voce> voci = List.of(cryptoCom("Crv*Ferramenta Blu", "-20"), cryptoCom("Crv*Ferramenta Blu", "-25"),
                cryptoCom("Crv*Edicola Verde", "-60"), cryptoCom("Crv*Bar Sport", "-3"), cripto("ID9", "", "-8"));
        List<Principale_CarteCategorie.DaClassificare> d = Principale_CarteCategorie.DaClassificare(voci, Map.of(), r);
        assertEquals(3, d.size(), "il bar ha già la sua categoria");
        assertEquals("Edicola Verde", d.get(0).esercente());
        assertEquals("Ferramenta Blu", d.get(1).esercente());
        assertEquals(2, d.get(1).movimenti());
        assertEquals(0, new BigDecimal("45").compareTo(d.get(1).uscita()));
        assertTrue(d.get(2).esercente().startsWith("Pagamento con carta MiniPay del 2024-03-06"));
        Map<String, String> scelte = new HashMap<>();
        scelte.put("ferramenta blu", "Casa");
        scelte.put("movimento:ID9", "Svago");
        assertEquals(1, Principale_CarteCategorie.DaClassificare(voci, scelte, r).size());
    }

    @Test
    void ilFileDistribuitoSiLeggeEContieneSoloCategorieConRegole() throws Exception {
        Path f = Path.of("config/varie/" + Principale_CarteCategorie.NOME + ".json");
        Principale_CarteCategorie.Regole r = Principale_CarteCategorie.Interpreta(Files.readString(f), "file");
        assertNotNull(r);
        assertTrue(r.categorie().size() >= 10);
        for (Principale_CarteCategorie.Categoria c : r.categorie()) {
            assertFalse(c.parole().isEmpty() && c.prefissi().isEmpty() && c.mcc().isEmpty(), c.nome());
            assertFalse(c.nome().contains(";"), "niente punto e virgola nei testi");
        }
        assertEquals("Abbonamenti e servizi digitali", Principale_CarteCategorie.DaRegole("Crv*Prime Video", "", r));
        assertEquals("Acquisti online", Principale_CarteCategorie.DaRegole("Amzn Mktp*Zz123", "", r));
        assertEquals("Telefonia e utenze", Principale_CarteCategorie.DaRegole("Iliad", "", r));
        assertEquals("Supermercati e alimentari", Principale_CarteCategorie.DaRegole("", "5411", r));
    }
}
