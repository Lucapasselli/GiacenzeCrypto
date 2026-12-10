package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link PosizioniLiquidita#Aperte} e {@link PosizioniLiquidita#ClassificaAMano}: ritiro con la quota e aggiunta con il valore della
 * posizione prima (decisioni D-P5 e D-P11 del 06/12/2026), per i protocolli senza automazione (Orca con ritiri parziali, Meteora,
 * Raydium) o quando la rete non risponde. Dati inventati.
 */
class PosizioniLiquiditaManoTest {

    private static final String WALLET = "WalletProva (SOL)";
    private static final String NFT = "OWP (MintPosizioneInventato)";
    private static final String POOL = "PoolInventata";

    private static String[] riga(String id, String hash, String monetaU, String tipoU, String qtaU, String nomeU,
            String monetaE, String tipoE, String qtaE, String nomeE, String valore) {
        String[] v = new String[Importazioni.ColonneTabella];
        v[0] = id;
        v[1] = id.substring(0, 4) + "-" + id.substring(4, 6) + "-" + id.substring(6, 8) + " 10:00";
        v[2] = "1 di 1";
        v[3] = WALLET;
        v[4] = "Wallet";
        v[5] = monetaU.isEmpty() ? "DEPOSITO CRYPTO" : monetaE.isEmpty() ? "PRELIEVO CRYPTO" : "ACQUISTO NFT";
        v[8] = monetaU; v[9] = tipoU; v[10] = qtaU; v[25] = nomeU;
        v[11] = monetaE; v[12] = tipoE; v[13] = qtaE; v[27] = nomeE;
        v[15] = valore;
        v[24] = hash;
        v[30] = POOL;
        v[34] = "SOL";
        Importazioni.RiempiVuotiArray(v);
        return v;
    }

    private TreeMap<String, String[]> archivio() {
        TreeMap<String, String[]> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : List.of(
                riga("20260101100000_W_001_001_SC", "h1", "USDC", "Crypto", "-31", "USDC", NFT, "NFT", "0.5", "OWP Mint...ato", "31.00"),
                riga("20260101100000_W_002_001_SC", "h1", "SOL", "Crypto", "-0.2", "SOL", NFT, "NFT", "0.5", "OWP Mint...ato", "31.00"),
                //Aggiunta: due prelievi nella stessa transazione
                riga("20260201100000_W_001_001_PC", "h2", "USDC", "Crypto", "-15", "USDC", "", "", "", "", "15.00"),
                riga("20260201100000_W_002_001_PC", "h2", "SOL", "Crypto", "-0.1", "SOL", "", "", "", "", "15.00"),
                //Ritiro parziale: due depositi nella stessa transazione
                riga("20260301100000_W_001_001_DC", "h3", "", "", "", "", "USDC", "Crypto", "20", "USDC", "20.00"),
                riga("20260301100000_W_002_001_DC", "h3", "", "", "", "", "SOL", "Crypto", "0.15", "SOL", "21.00")
        )) m.put(v[0], v);
        return m;
    }

    private static BigDecimal sommaNft(TreeMap<String, String[]> m, String campo5) {
        BigDecimal s = BigDecimal.ZERO;
        for (String[] v : m.values()) {
            if (!campo5.equals(v[5])) continue;
            s = s.add(new BigDecimal(PosizioniLiquidita.Gamba(v, true) ? v[10] : v[13]));
        }
        return s;
    }

    @Test
    void aggiuntaERitiroAMano_soloCostoEQuota() {
        TreeMap<String, String[]> m = archivio();
        String[] pc = m.get("20260201100000_W_001_001_PC");
        List<PosizioniLiquidita.PosizioneAperta> aperte = PosizioniLiquidita.Aperte(pc, m);
        assertEquals(1, aperte.size());
        PosizioniLiquidita.PosizioneAperta p = aperte.get(0);
        assertEquals(NFT, p.nft());
        assertTrue(p.stessaPool());
        assertEquals(0, p.quantita().compareTo(BigDecimal.ONE));
        assertEquals(0, p.valoreApertura().compareTo(new BigDecimal("62")), "valore dell'apertura proposto");

        //Aggiunta senza valore della posizione prima: la quantità resta 1, le quote si stimano dal valore versato
        assertEquals(2, PosizioniLiquidita.ClassificaAMano(pc[0], p, null, "nota", m));
        assertEquals(0, sommaNft(m, PosizioniLiquidita.CAMPO5_VERSAMENTO).signum());

        //Ritiro del 50%: l'NFT resta 1, entrambi i depositi della transazione portano le loro quote della posizione
        String[] dc = m.get("20260301100000_W_002_001_DC");
        PosizioniLiquidita.PosizioneAperta q = PosizioniLiquidita.Aperte(dc, m).get(0);
        assertEquals(0, q.quantita().compareTo(BigDecimal.ONE));
        assertEquals(2, PosizioniLiquidita.ClassificaAMano(dc[0], q, new BigDecimal("50"), "", m));
        assertEquals(0, sommaNft(m, PosizioniLiquidita.CAMPO5_RITIRO).signum());
        int conQuota = 0;
        for (String[] v : m.values()) {
            if (PosizioniLiquidita.CAMPO5_RITIRO.equals(v[5]) && Derivati.Dati(v).containsKey(PosizioniLiquidita.CHIAVE_QUOTE)) conQuota++;
        }
        assertEquals(2, conQuota);
        for (String[] v : m.values()) {
            if (PosizioniLiquidita.CAMPO5_RITIRO.equals(v[5])) assertEquals("SC", v[0].substring(v[0].length() - 2));
        }
    }

    @Test
    void versamentoAMano_suUnaPosizioneSvuotata_laRiapre() {
        TreeMap<String, String[]> m = archivio();
        //Ritiro di tutto (100%) con i depositi del 01/03, poi un nuovo prelievo verso lo stesso NFT il 01/04
        String[] dc = m.get("20260301100000_W_001_001_DC");
        assertEquals(2, PosizioniLiquidita.ClassificaAMano(dc[0], PosizioniLiquidita.Aperte(dc, m).get(0), new BigDecimal("100"), "", m));
        String[] pc = riga("20260401100000_W_001_001_PC", "h4", "USDC", "Crypto", "-12", "USDC", "", "", "", "", "12.00");
        m.put(pc[0], pc);

        assertTrue(PosizioniLiquidita.Aperte(pc, m).isEmpty(), "per il ritiro non c'è più nulla di aperto");
        List<PosizioniLiquidita.PosizioneAperta> svuotate = PosizioniLiquidita.PerVersamento(pc, m);
        assertEquals(1, svuotate.size(), "per il versamento la posizione svuotata si può scegliere");
        assertEquals(0, svuotate.get(0).quantita().signum());

        assertEquals(1, PosizioniLiquidita.ClassificaAMano(pc[0], svuotate.get(0), null, "", m));
        assertEquals(0, sommaNft(m, PosizioniLiquidita.CAMPO5_VERSAMENTO).compareTo(BigDecimal.ONE), "riapertura: rientra 1 NFT");
    }

    @Test
    void annullamentoDiUnRitiroAMano() {
        TreeMap<String, String[]> m = archivio();
        String[] dc = m.get("20260301100000_W_001_001_DC");
        String prima = String.join(";", dc);
        PosizioniLiquidita.PosizioneAperta p = PosizioniLiquidita.Aperte(dc, m).get(0);
        PosizioniLiquidita.ClassificaAMano(dc[0], p, new BigDecimal("100"), "", m);
        String[] nuova = null;
        for (String[] v : m.values()) if (PosizioniLiquidita.CAMPO5_RITIRO.equals(v[5])) nuova = v;
        assertNotNull(nuova);
        //La finestra di classificazione offre solo l'annullamento su uno scambio nato da qui
        assertNotNull(PosizioniLiquidita.Gruppo(nuova, m));

        List<String> parti = new ArrayList<>(List.of(nuova[0]));
        parti.addAll(List.of(nuova[20].split(",")));
        PosizioniLiquidita.Ripristina(parti.toArray(new String[0]), nuova[0], m);

        assertEquals(prima, String.join(";", m.get(dc[0])));
        assertEquals(0, sommaNft(m, PosizioniLiquidita.CAMPO5_RITIRO).signum());
    }

    @Test
    void loScambioDelRitiroNonEreditaIlCampo18DellaRigaScelta() {
        TreeMap<String, String[]> m = archivio();
        String[] dc = m.get("20260301100000_W_001_001_DC");
        //Residuo di una classificazione precedente: la finestra la toglie prima, ma lo scambio non deve comunque portarselo dietro
        dc[18] = "DAI - Reward da Piattaforma Defi";
        PosizioniLiquidita.PosizioneAperta p = PosizioniLiquidita.Aperte(dc, m).get(0);
        assertTrue(PosizioniLiquidita.ClassificaAMano(dc[0], p, new BigDecimal("100"), "", m) > 0);
        for (String[] v : m.values()) {
            if (PosizioniLiquidita.CAMPO5_RITIRO.equals(v[5])) assertEquals("", v[18], v[0]);
        }
    }

    @Test
    void niente_seLaQuotaNonValeOLeRigheNonSonoToken() {
        TreeMap<String, String[]> m = archivio();
        String[] dc = m.get("20260301100000_W_001_001_DC");
        PosizioniLiquidita.PosizioneAperta p = PosizioniLiquidita.Aperte(dc, m).get(0);
        assertEquals(0, PosizioniLiquidita.ClassificaAMano(dc[0], p, new BigDecimal("150"), "", m));
        assertEquals(0, PosizioniLiquidita.ClassificaAMano(dc[0], p, BigDecimal.ZERO, "", m));
        assertEquals("DEPOSITO CRYPTO", m.get(dc[0])[5]);
        //Nessuna posizione aperta prima dell'apertura
        assertTrue(PosizioniLiquidita.Aperte(m.get("20260101100000_W_001_001_SC"), m).isEmpty());
    }

    @Test
    void numeroScrittoAllItaliana() {
        assertEquals(0, GUI_PosizioneLiquidita.Numero("1.234,56").compareTo(new BigDecimal("1234.56")));
        assertEquals(0, GUI_PosizioneLiquidita.Numero("80").compareTo(new BigDecimal("80")));
        assertEquals(0, GUI_PosizioneLiquidita.Numero("62.5").compareTo(new BigDecimal("62.5")));
        assertNull(GUI_PosizioneLiquidita.Numero("abc"));
    }
}
