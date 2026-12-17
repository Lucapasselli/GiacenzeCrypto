package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Il testo del dettaglio di una riga di carta senza movimento ({@link GUI_CarteDettaglio#Testo}). Dati inventati. */
class GUI_CarteDettaglioTest {

    @Test
    void ilDettaglioElencaTuttoQuelloCheLaRigaSa() {
        Principale_Carte.Voce v = new Principale_Carte.Voce(Principale_Carte.CARTA_CRYPTOCOM, "2026-03-05 10:30:00",
                Principale_Carte.Tipo.SPESA, "Negozio di prova", new BigDecimal("-12.50"), "", null);
        String t = GUI_CarteDettaglio.Testo(v, "Supermercati");
        assertTrue(t.contains("Carta: Crypto.com"));
        assertTrue(t.contains("Descrizione: Negozio di prova"));
        assertTrue(t.contains("Categoria: Supermercati"));
        assertTrue(t.contains("file CSV della carta Crypto.com"));
        assertFalse(t.contains("Dettaglio:"), "senza dettaglio la voce non compare");
    }

    @Test
    void ilDettaglioConPiuPartiVaUnaPerRiga() {
        Principale_Carte.Voce v = new Principale_Carte.Voce(Principale_Carte.CARTA_NEXO, "2026-03-05 10:30:00",
                Principale_Carte.Tipo.COMMISSIONE, "Commissione", new BigDecimal("-0.10"), "prima parte | seconda parte", null);
        String t = GUI_CarteDettaglio.Testo(v, null);
        assertTrue(t.contains("\n    prima parte\n    seconda parte\n"));
        assertFalse(t.contains("Categoria:"));
    }

    @Test
    void ilMovimentoDelRegistroAggiungeCriptoPrezzoValoreECommissioni() {
        String[] v = new String[48];
        java.util.Arrays.fill(v, "");
        v[0] = "20260310100000_ABC_1_1_PC";
        v[3] = "Wallet di prova";
        v[5] = "SPESA CON CARTA";
        v[8] = "USDC";
        v[10] = "-20";
        v[15] = "18.00";
        v[24] = "rif-di-prova";
        java.util.List<String[]> extra = Principale_Carte.DettagliMovimento(v, id -> null);
        java.util.Map<String, String> m = new java.util.HashMap<>();
        for (String[] e : extra) m.put(e[0], e[1]);
        assertTrue(m.get("Cripto spesa").equals("20 USDC"));
        assertTrue(m.get("Prezzo unitario nel registro (euro)").equals("0.9"));
        assertTrue(m.get("Wallet").equals("Wallet di prova"));
        assertTrue(m.get("Classificazione").equals("SPESA CON CARTA"));
        assertTrue(m.get("Identificativo esterno").equals("rif-di-prova"));
        assertFalse(m.containsKey("Commissioni collegate"), "senza chiave di gruppo non c'e' nessuna commissione");

        Principale_Carte.Voce voce = new Principale_Carte.Voce("Carta di prova", "2026-03-10 10:00:00",
                Principale_Carte.Tipo.SPESA, "Negozio di prova", new BigDecimal("-18.00"),
                "addebito 18.50 EUR | spread 0.50 EUR", v[0]);
        String t = GUI_CarteDettaglio.Testo(voce, null, extra);
        assertTrue(t.contains("Cripto spesa: 20 USDC"));
        assertTrue(t.contains("\n    spread 0.50 EUR\n"), "le note con lo spread restano una per riga");
        assertTrue(t.contains("movimento del registro"));
    }

    @Test
    void leNoteSonoUnaPerParteEVuoteSenzaDettaglio() {
        Principale_Carte.Voce con = new Principale_Carte.Voce(Principale_Carte.CARTA_NEXO, "2026-03-05 10:30:00",
                Principale_Carte.Tipo.COMMISSIONE, "Commissione", new BigDecimal("-0.10"), "addebito 1 EUR |  spread 0.5 EUR ", null);
        org.junit.jupiter.api.Assertions.assertArrayEquals(new String[]{"addebito 1 EUR", "spread 0.5 EUR"}, GUI_CarteDettaglio.Note(con));
        assertTrue(GUI_CarteDettaglio.Note(con.ConDettaglio("")).length == 0);
        assertTrue(GUI_CarteDettaglio.Note(con.ConDettaglio(null)).length == 0);
    }

    @Test
    void idatiDelRegistroSiDividonoInCriptoEMovimento() {
        java.util.List<String[]> extra = java.util.List.of(new String[]{"Wallet", "w"}, new String[]{"Cripto spesa", "1 BTC"},
                new String[]{"Prezzo unitario nel registro (euro)", "2"}, new String[]{"Valore in euro nel registro", "2,00"},
                new String[]{"Commissioni collegate", "x"}, new String[]{"Identificativo esterno", "id"});
        assertTrue(GUI_CarteDettaglio.Gruppo(extra, true).size() == 4);
        assertTrue(GUI_CarteDettaglio.Gruppo(extra, false).size() == 2);
    }

    @Test
    void unMovimentoNulloNonDaDettagliAggiuntivi() {
        assertTrue(Principale_Carte.DettagliMovimento(null, id -> null).isEmpty());
    }
}
