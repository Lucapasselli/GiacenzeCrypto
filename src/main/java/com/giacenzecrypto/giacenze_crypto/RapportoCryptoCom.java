package com.giacenzecrypto.giacenze_crypto;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Il rapporto PDF della carta e del Fiat Wallet Crypto.com (26/12/2026): il conto del periodo, i totali e tutti i movimenti, qualunque filtro ci sia nella pagina.
 * Ha la veste dei manuali e non quella delle dichiarazioni, che porta i dati del contribuente. Nessun dialogo.
 */
final class RapportoCryptoCom {

    private RapportoCryptoCom() {
    }

    /** Il file in {@code Temporanei}: si apre subito, chi vuole tenerlo lo salva da lì. */
    static File File(ContoCryptoCom.Quale quale, Principale_Periodo periodo) {
        return new File(VarStatiche.getCartella_Temporanei(), "Rapporto_" + (quale == ContoCryptoCom.Quale.CARTA ? "Carta" : "Fiat_Wallet") + "_Crypto.com_" + periodo.dal() + "_" + periodo.al() + ".pdf");
    }

    static void Scrivi(ContoCryptoCom conto, Principale_Periodo periodo, java.util.function.Function<ContoCryptoCom.Riga, String> categoria, File f) throws IOException {
        ContoCryptoCom.Periodo p = conto.Del(periodo.dal(), periodo.al());
        String nome = conto.quale.nome, quando = "dal " + Giorno(p.dal()) + " al " + Giorno(p.al());
        Stampe s = new Stampe(f.getPath());
        s.AttivaVesteDocumento(nome.toUpperCase(java.util.Locale.ROOT));
        s.ApriDocumento();
        s.ContestoPagina(nome + " - " + quando, false);
        s.AggiungiTitoloSezione(nome, "Rapporto " + quando + ", importi in euro");
        List<String[]> r = new ArrayList<>();
        r.add(new String[] {"Saldo al " + Giorno(p.dal()), "", Euro(p.inizio())});
        for (ContoCryptoCom.Voce v : ContoCryptoCom.Voce.values()) if (v.quale == conto.quale && p.Quante(v) > 0) r.add(new String[] {v.nome, "" + p.Quante(v), Euro(p.Somma(v))});
        r.add(new String[] {"Saldo al " + Giorno(p.al()), "", Euro(p.fine())});
        r.add(new String[] {"Giacenza media" + (conto.massimoDelGiorno ? ", sul saldo più alto di ogni giorno" : ""), p.giorni() + " giorni", Euro(p.media())});
        s.AggiungiTabellaReport(new String[] {"Voce", "Movimenti", "Euro"}, new float[] {60, 20, 20}, new boolean[] {false, true, true}, r, Set.of(0, r.size() - 2, r.size() - 1));
        if (conto.SaldoIniziale().signum() != 0) {
            s.AggiungiParagrafoReport("I saldi comprendono " + Euro(conto.SaldoIniziale()) + " € di giacenza iniziale, scritti a mano, prima del " + FunzioniDate.DataItaliana(conto.dataSaldoIniziale) + ".", false, 8.5f);
        }
        long fuori = p.righe().stream().filter(x -> !x.tipo().Contato()).count();
        if (fuori > 0) s.AggiungiParagrafoReport((fuori == 1 ? "1 movimento non è contato" : fuori + " movimenti non sono contati") + ": nell'elenco non " + (fuori == 1 ? "ha" : "hanno") + " il segno.", true, 9f);

        boolean carta = conto.quale == ContoCryptoCom.Quale.CARTA;
        if (carta) Gruppi(s, "Per categoria", ContoCryptoCom.Gruppi(p.righe(), categoria, x -> ""));
        Gruppi(s, carta ? "Per esercente" : "Per causale di Crypto.com", ContoCryptoCom.Gruppi(p.righe(), carta ? ContoCryptoCom.Riga::Esercente : ContoCryptoCom.Riga::causale, x -> ""));

        s.AggiungiParagrafoReport("Movimenti", true, 11f);
        r = new ArrayList<>();
        for (ContoCryptoCom.Riga x : p.righe()) {
            r.add(new String[] {x.istante(), x.Nome(), carta ? categoria.apply(x) : x.causale(), x.importo() == null ? x.quanto() + ", non contato" : Euro(x.importo()), Euro(x.saldo())});
        }
        if (r.isEmpty()) s.AggiungiParagrafoReport("Nessun movimento nel periodo.", false, 8.5f);
        else s.AggiungiTabellaReport(new String[] {"Data (UTC)", carta ? "Esercente o causale" : "Che cos'è", carta ? "Categoria" : "Causale di Crypto.com", "Importo", "Saldo dopo"}, new float[] {18, 30, 26, 14, 12},
                new boolean[] {false, false, false, true, true}, r, null);
        if (!s.ScriviPDF(false)) throw new IOException("il PDF non risulta scritto: " + f);
    }

    private static void Gruppi(Stampe s, String titolo, List<ContoCryptoCom.Gruppo> gruppi) {
        if (gruppi.isEmpty()) return;
        s.AggiungiParagrafoReport(titolo, true, 11f);
        List<String[]> r = new ArrayList<>();
        for (ContoCryptoCom.Gruppo g : gruppi) r.add(new String[] {g.nome(), "" + g.righe().size(), Euro(g.totale())});
        s.AggiungiTabellaReport(new String[] {"Nome", "Movimenti", "Euro"}, new float[] {60, 20, 20}, new boolean[] {false, true, true}, r, null);
    }

    private static String Euro(BigDecimal b) {
        return SezioniUI.Euro(b);
    }

    private static String Giorno(LocalDate g) {
        return FunzioniDate.DataItaliana(g.toString());
    }
}
