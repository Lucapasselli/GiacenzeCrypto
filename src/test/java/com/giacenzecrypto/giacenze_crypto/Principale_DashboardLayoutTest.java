package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_DashboardLayout.Grafico.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.Principale_DashboardLayout.Grafico;
import com.giacenzecrypto.giacenze_crypto.Principale_DashboardLayout.Riquadro;
import com.giacenzecrypto.giacenze_crypto.Principale_DashboardLayout.Voce;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Lettura e scrittura della scelta degli elementi della Dashboard, e la disposizione a righe della parte bassa. */
class Principale_DashboardLayoutTest {

    @Test
    void vuotaONullaEIlPredefinito() {
        assertEquals(Principale_DashboardLayout.Predefinito(Grafico.class), Principale_DashboardLayout.Leggi(null, Grafico.class));
        assertEquals(Principale_DashboardLayout.Predefinito(Grafico.class), Principale_DashboardLayout.Leggi("", Grafico.class));
        assertEquals(Principale_DashboardLayout.Predefinito(Grafico.class), Principale_DashboardLayout.Leggi("SCONOSCIUTO", Grafico.class));
    }

    @Test
    void ordineENascostiSiConservano() {
        String s = "PLUSVALENZA_MESI,-TABELLA_ANNI,CAPITALE_MESI,-BARRE_ANNI";
        List<Voce<Grafico>> l = Principale_DashboardLayout.Leggi(s, Grafico.class);
        assertEquals(List.of(new Voce<>(PLUSVALENZA_MESI, true), new Voce<>(TABELLA_ANNI, false), new Voce<>(CAPITALE_MESI, true),
                new Voce<>(BARRE_ANNI, false)), l);
        assertEquals(s, Principale_DashboardLayout.Scrivi(l));
        assertEquals(List.of(PLUSVALENZA_MESI, CAPITALE_MESI), Principale_DashboardLayout.Visibili(l));
    }

    @Test
    void sconosciutiERipetutiIgnorati() {
        List<Voce<Grafico>> l = Principale_DashboardLayout.Leggi(" BARRE_ANNI , VECCHIO, -BARRE_ANNI,TABELLA_ANNI,CAPITALE_MESI,PLUSVALENZA_MESI",
                Grafico.class);
        assertEquals(List.of(new Voce<>(BARRE_ANNI, true), new Voce<>(TABELLA_ANNI, true), new Voce<>(CAPITALE_MESI, true),
                new Voce<>(PLUSVALENZA_MESI, true)), l);
    }

    @Test
    void tuttiNascostiEAmmesso() {
        List<Voce<Riquadro>> tutti = Principale_DashboardLayout.Predefinito(Riquadro.class).stream()
                .map(v -> new Voce<>(v.elemento(), false)).toList();
        List<Voce<Riquadro>> letti = Principale_DashboardLayout.Leggi(Principale_DashboardLayout.Scrivi(tutti), Riquadro.class);
        assertEquals(tutti, letti);
        assertTrue(Principale_DashboardLayout.Visibili(letti).isEmpty());
    }

    @Test
    void unElementoNuovoCompareDopoIlSuoPredecessore() {
        //Salvato da una versione che non aveva CAPITALE_MESI: compare visibile dopo BARRE_ANNI, che lo precede nel predefinito
        List<Voce<Grafico>> l = Principale_DashboardLayout.Leggi("-BARRE_ANNI,PLUSVALENZA_MESI,TABELLA_ANNI", Grafico.class);
        assertEquals(List.of(new Voce<>(BARRE_ANNI, false), new Voce<>(CAPITALE_MESI, true), new Voce<>(PLUSVALENZA_MESI, true),
                new Voce<>(TABELLA_ANNI, true)), l);
        //Senza predecessori salvati va in testa
        List<Voce<Grafico>> m = Principale_DashboardLayout.Leggi("PLUSVALENZA_MESI,CAPITALE_MESI,BARRE_ANNI", Grafico.class);
        assertEquals(TABELLA_ANNI, m.get(0).elemento());
        assertEquals(4, m.size());
    }

    @Test
    void righeDellaParteBassa() {
        //Predefinito: tabella e grafico per anno, poi i due grafici mese per mese (la disposizione di sempre)
        assertEquals(List.of(List.of(TABELLA_ANNI, BARRE_ANNI), List.of(CAPITALE_MESI, PLUSVALENZA_MESI)),
                Principale_DashboardLayout.Righe(List.of(TABELLA_ANNI, BARRE_ANNI, CAPITALE_MESI, PLUSVALENZA_MESI)));
        //Uno nascosto non lascia buchi: l'ultimo, dispari, sta da solo
        assertEquals(List.of(List.of(TABELLA_ANNI, CAPITALE_MESI), List.of(PLUSVALENZA_MESI)),
                Principale_DashboardLayout.Righe(List.of(TABELLA_ANNI, CAPITALE_MESI, PLUSVALENZA_MESI)));
        assertTrue(Principale_DashboardLayout.Righe(List.of()).isEmpty());
    }
}
