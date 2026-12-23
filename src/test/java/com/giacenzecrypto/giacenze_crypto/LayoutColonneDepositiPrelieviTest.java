package com.giacenzecrypto.giacenze_crypto;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Layout delle colonne della tabella dei depositi/prelievi da classificare ({@link LayoutColonneMovimenti#PROFILO_DEPOSITI_PRELIEVI}).
 */
class LayoutColonneDepositiPrelieviTest {

    private static final LayoutColonneMovimenti.Profilo PROFILO = LayoutColonneMovimenti.PROFILO_DEPOSITI_PRELIEVI;

    private static JTable tabella() {
        return new JTable(new DefaultTableModel(new Object[0][0], new String[]{
            "ID", "Data", "Exchange", "Tipo", "Moneta", "Qta", "Dettaglio", "Prezzo", "Defi/CSV", "Controparte",
            "Gruppo Wallet", "Note"}));
    }

    private static List<Integer> modelliInVista(JTable t) {
        List<Integer> l = new ArrayList<>();
        for (int v = 0; v < t.getColumnModel().getColumnCount(); v++) {
            l.add(t.getColumnModel().getColumn(v).getModelIndex());
        }
        return l;
    }

    @Test
    void ilDefaultHaSetteColonne_leAltreStannoNellaSchedaDelMovimento() {
        JTable t = tabella();
        LayoutColonneMovimenti.applica(t, null, PROFILO);
        assertEquals(List.of(1, 2, 3, 4, 5, 7, 6), modelliInVista(t));
    }

    private static String salvato(List<Integer> ordine) {
        return new LayoutColonneMovimenti(PROFILO, ordine, Map.of(1, 260, 4, 180)).toJson();
    }

    @Test
    void layoutDiPrima_seEraIlPredefinitoSiUsaQuelloNuovo() {
        assertNull(LayoutColonneMovimenti.DepositiPrelieviSalvato(null, null));
        assertNull(LayoutColonneMovimenti.DepositiPrelieviSalvato(null, salvato(List.of(1, 2, 10, 3, 4, 5, 6, 7, 8, 9, 11))),
                "il layout si salva a ogni chiusura: il vecchio predefinito non è una scelta dell'utente");
    }

    @Test
    void layoutDiPrima_seSceltoDallUtenteRestaSenzaLeLarghezze() {
        LayoutColonneMovimenti l = LayoutColonneMovimenti.DepositiPrelieviSalvato(null, salvato(List.of(1, 3, 4, 5, 11)));
        assertNotNull(l);
        assertEquals(List.of(1, 3, 4, 5, 11), l.ordine());
        JTable t = tabella(), predefinita = tabella();
        LayoutColonneMovimenti.applica(t, l, PROFILO);
        LayoutColonneMovimenti.applica(predefinita, null, PROFILO);
        assertEquals(predefinita.getColumnModel().getColumn(0).getPreferredWidth(), t.getColumnModel().getColumn(0).getPreferredWidth(),
                "la larghezza salvata per l'elenco a tutta pagina non vale più");
    }

    @Test
    void layoutNuovo_vinceSuQuelloDiPrima() {
        LayoutColonneMovimenti l = LayoutColonneMovimenti.DepositiPrelieviSalvato(salvato(List.of(1, 3, 4, 5)), salvato(List.of(1, 3, 4, 5, 11)));
        assertNotNull(l);
        assertEquals(List.of(1, 3, 4, 5), l.ordine());
    }

    @Test
    void unaColonnaNascostaSparisceEIFissiRestano() {
        JTable t = tabella();
        //L'utente ha tenuto solo Data, Note e Moneta, e ha provato a togliere Tipo e Qta (fisse)
        LayoutColonneMovimenti.applica(t, new LayoutColonneMovimenti(PROFILO, List.of(1, 11, 4), Map.of(11, 300)), PROFILO);
        assertEquals(List.of(1, 11, 4, 3, 5), modelliInVista(t));
        LayoutColonneMovimenti letto = LayoutColonneMovimenti.fromJson(LayoutColonneMovimenti.daTabella(t, PROFILO).toJson(), PROFILO);
        assertNotNull(letto);
        assertEquals(List.of(1, 11, 4, 3, 5), letto.ordine());
        //L'ID salvato per errore viene scartato
        assertEquals(List.of(1, 11), LayoutColonneMovimenti.fromJson("{\"v\":1,\"col\":[{\"m\":0},{\"m\":1},{\"m\":11}]}", PROFILO).ordine());
    }
}
