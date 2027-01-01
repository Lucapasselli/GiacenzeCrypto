package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.IntFunction;
import javax.swing.JTable;

/**
 * Il dettaglio di un movimento ({@link GUI_DettaglioTransazione}) senza la finestra: tutti i campi in parole, quanto ce n'era prima e dopo, e l'elenco da scorrere con
 * Precedente e Successivo. Il conto della plusvalenza e la provenienza sono gli stessi della scheda di <i>Transazioni</i> ({@link Principale_TransazioniVista}).
 */
final class Principale_DettaglioVista {

    private Principale_DettaglioVista() {
    }

    /** Il nome da mostrare di un wallet: l'exchange com'è, un indirizzo con il nome del suo gruppo e la rete. */
    static String NomeWallet(String wallet) {
        if (wallet == null || DatabaseH2.connectionPersonale == null || Principale_DepositiPrelievi_Vista.WalletCorto(wallet).equals(wallet)) return wallet == null ? "" : wallet;
        TreeSet<String> tutti = new TreeSet<>(Principale.Mappa_Wallet.keySet());
        tutti.add(wallet);
        Map<String, String> nomi = Principale_SituazioneImport.NomiDi(tutti, w -> DatabaseH2.Pers_GruppoWallet_Leggi(w, true), Calcoli_ISEE::aliasDi);
        return nomi.getOrDefault(wallet, wallet);
    }

    // ------------------------------------------------------------------------------------------------ tutti i dati

    private static void Metti(List<String[]> l, String nome, String valore) {
        if (valore != null && !valore.isBlank()) l.add(new String[] {nome, FunzioniDate.DataItaliana(valore.trim())});
    }

    private static String Euro(String s) {
        BigDecimal b = Principale_TransazioniVista.NumeroDi(s);
        return b == null ? s : Principale_TransazioniVista.Euro(b);
    }

    /** Il prezzo di una moneta con le cifre che ha, qui non si arrotonda al centesimo. */
    private static String Preciso(BigDecimal b) {
        return Principale_RW_Vista.Quantita(b.setScale(Math.max(2, Math.min(b.scale(), 12)), RoundingMode.HALF_UP)) + " €";
    }

    /**
     * Ogni dato del movimento, in parole e senza interpretare niente di quello che viene da fuori. I vuoti non ci sono.
     *
     * @param informativi il costo di quello che esce e di quello che entra quando il motore non ne scrive uno ({@link Principale_GiacenzeaData.DettaglioGiacenze#CostoInformativo}),
     *        {@code null} finché non è calcolato
     */
    static List<String[]> TuttiIDati(String[] v, String[] informativi) {
        List<String[]> l = new ArrayList<>();
        BigDecimal valore = Principale_TransazioniVista.NumeroDi(v[15]);
        Prezzi.InfoPrezzo p = new Prezzi.InfoPrezzo(v[40]);
        Metti(l, "Data e ora", FunzioniDate.DataOraAlSecondo(v));
        Metti(l, "Wallet", v[3]);
        Metti(l, "Dettaglio del wallet", v[4]);
        Metti(l, "Rete", Funzioni.TrovaReteDaIMovimento(v));
        Metti(l, "Operazione", Principale_TransazioniVista.Tipo(v[5]));
        Metti(l, "Monete", v[6]);
        String[] w = GUI_DettaglioTransazione.WalletDelTrasferimento(v);
        if (!w[0].isBlank() || !w[1].isBlank()) Metti(l, "Trasferimento", "Da " + (w[0].isBlank() ? "non si sa" : w[0]) + " a " + (w[1].isBlank() ? "non si sa" : w[1]));
        Metti(l, "Fine del trasferimento", v[31]);
        Metti(l, "Classificazione", v[18]);
        Metti(l, "Causale originale", v[7]);
        for (boolean esce : new boolean[] {true, false}) {
            int m = esce ? 8 : 11, costo = esce ? 16 : 17;
            if (v[m].isBlank()) continue;
            String lato = esce ? "esce" : "entra";
            BigDecimal q = Principale_TransazioniVista.NumeroDi(v[m + 2]);
            Metti(l, esce ? "Esce" : "Entra", Principale_TransazioniVista.Gamba(v, esce, true, NomiNFT.Di(v[m]) == null ? Principale_TransazioniVista.Moneta(v[m]) : NomiNFT.Intero(v[m])));
            if (!v[esce ? 25 : 27].equalsIgnoreCase(v[m])) Metti(l, "Nome completo della moneta che " + lato, v[esce ? 25 : 27]);
            if (valore != null && valore.signum() != 0 && q != null && q.signum() != 0) Metti(l, "Prezzo di 1 " + NomiNFT.Uno(v[m]), Preciso(PrezzoDiUna(v, m, p, valore, q)));
            Metti(l, "Tipo della moneta che " + lato, v[m + 1]);
            Metti(l, "Indirizzo della moneta che " + lato, v[esce ? 26 : 28]);
            boolean informativo = v[costo].isBlank();
            String c = informativo ? informativi == null ? null : informativi[esce ? 0 : 1] : v[costo];
            if (c == null || c.isBlank()) continue;
            String nota = informativo ? ", solo informativo" : "";
            Metti(l, "Costo di carico che " + lato, Euro(c) + nota);
            BigDecimal una = Principale_TransazioniVista.NumeroDi(GUI_DettaglioTransazione.CostoUnitario(c, v[m + 2]));
            if (una != null) Metti(l, "Costo di carico di 1 " + NomiNFT.Uno(v[m]), Preciso(una) + nota);
        }
        if (valore != null) Metti(l, "Valore", valore.signum() == 0 && !"SI".equalsIgnoreCase(v[32]) ? "Manca" : Principale_TransazioniVista.Euro(valore));
        Metti(l, "Valore nel file", v[14]);
        if (Prestiti.IsChiusura(v)) {
            if (Prestiti.CorrispettivoDiverso(v)) Metti(l, "Corrispettivo fiscale", Euro(Prestiti.CorrispettivoFiscale(v)));
            for (String r : Prestiti.Spiegazione(v[0])) Metti(l, "Prestito", Principale_TransazioniVista.SenzaHtml(r));
        }
        Metti(l, "Plusvalenza", v[19].isBlank() ? "" : Euro(v[19]));
        BigDecimal derivati = Derivati.Risultato(v);
        if (derivati != null) Metti(l, "Reddito da derivati", Principale_TransazioniVista.Euro(derivati));
        Metti(l, "Conguaglio dei derivati", DerivatiLifo.TestoConguaglio(v));
        Metti(l, "Fonte del prezzo", Principale_PrezzoVista.NomeFonte(p.Fonte));
        if (p.prezzoUnitario != null) Metti(l, "Prezzo trovato", "1 " + p.MonetaConNome() + " a " + Preciso(p.prezzoUnitario));
        if (p.timestamp > 0) Metti(l, "Quotazione del", FunzioniDate.ConvertiDatadaLongAlSecondo(p.timestamp));
        Metti(l, "Blocco", v[23]);
        if (!v[24].isBlank() && Funzioni.isNumeric(v[29], false)) Metti(l, "Istante sulla blockchain", FunzioniDate.ConvertiDatadaLongAlSecondo(new BigDecimal(v[29].trim()).longValue()));
        Metti(l, "Hash della transazione", v[24]);
        Metti(l, "Indirizzo della controparte", v[30]);
        Metti(l, "Indirizzo di provenienza", v[36]);
        Metti(l, "Indirizzo di destinazione", v[37]);
        Metti(l, "Note", Principale_TransazioniVista.SenzaHtml(v[21]));
        for (String[] r : OperazioniCalcolate.RigheDettaglio(v[0])) Metti(l, r[0], Principale_TransazioniVista.SenzaHtml(r[1]));
        if (DatabaseH2.connectionPersonale != null) {
            Metti(l, "Documento di origine", DocumentiFonte.Descrizione(v[41]));
            for (String d : DocumentiFonte.DescrizioniSupporti(v[41])) Metti(l, "Documento collegato", d);
        }
        l.add(new String[] {"ID", v[0]});
        return l;
    }

    /** Quello della fonte se il prezzo è di questa moneta, altrimenti il valore diviso la quantità. */
    private static BigDecimal PrezzoDiUna(String[] v, int moneta, Prezzi.InfoPrezzo p, BigDecimal valore, BigDecimal q) {
        if (p.prezzoUnitario != null && v[moneta].equalsIgnoreCase(p.Moneta)) return p.prezzoUnitario;
        return valore.divide(q, 20, RoundingMode.HALF_UP).abs();
    }

    // ------------------------------------------------------------------------------------------------ prima e dopo

    /** Una riga: i testi sono pronti, {@code -} dove non c'è niente da dire. {@code uguale} vale solo per la blockchain, {@code null} se non si può confrontare. */
    record Livello(String nome, String prima, String dopo, String valore, String costoPrima, String costoDopo, String una, boolean catena, Boolean uguale) {
    }

    record Giacenza(String moneta, boolean fiat, List<Livello> righe, String nota) {
    }

    /**
     * Quanto ce n'era prima e dopo il movimento, in tutti i wallet, nel gruppo e nel wallet, e se c'è quello che dice la blockchain.
     *
     * @param monete {@link Principale_GiacenzeaData#CalcolaDettaglio}
     * @param saldi quelli letti o in lettura, {@code null} se il movimento non ne ha
     */
    static List<Giacenza> PrimaEDopo(String[] v, List<Principale_GiacenzeaData.GiacenzeMoneta> monete, GiacenzeBlockchain.SaldiMovimento saldi) {
        List<Giacenza> l = new ArrayList<>();
        String gruppo = v[3].isBlank() ? "" : DatabaseH2.Pers_GruppoWallet_Leggi(v[3], true), rete = Funzioni.TrovaReteDaIMovimento(v);
        //la stessa moneta su un'altra rete è un'altra riga di Giacenze a data, e qui non è compresa
        String[] nomi = {rete == null || rete.isBlank() ? "Tutti i wallet" : "Tutti i wallet, " + rete, gruppo == null || gruppo.isBlank() ? "" : "Gruppo " + Calcoli_ISEE.aliasDi(gruppo), NomeWallet(v[3])};
        for (Principale_GiacenzeaData.GiacenzeMoneta m : monete) {
            List<Livello> r = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                if (nomi[i].isBlank()) continue;
                BigDecimal costo = Principale_TransazioniVista.NumeroDi(m.CostoDopo[i]), dopo = m.QtaDopo[i];
                r.add(new Livello(nomi[i], Principale_RW_Vista.Quantita(m.QtaPrima[i]), Principale_RW_Vista.Quantita(dopo), m.PrezzoUnitario == null ? "n.d." : Principale_TransazioniVista.Euro(m.PrezzoUnitario.multiply(dopo)),
                        Costo(m.CostoPrima[i]), Costo(m.CostoDopo[i]), costo == null || dopo.signum() <= 0 ? "-" : Principale_PrezzoVista.Euro(costo.divide(dopo, 20, RoundingMode.HALF_UP)), false, null));
            }
            List<String> note = new ArrayList<>();
            if (v[18].contains("PTW") && !m.isFiat()) note.add("Se la destinazione è in un altro gruppo, il costo di carico lascia questo gruppo solo all'arrivo.");
            if (saldi != null && saldi.Contiene(m.Chiave)) {
                Boolean prima = saldi.inLettura() ? null : saldi.Coincide(m.Chiave, false), dopo = saldi.inLettura() ? null : saldi.Coincide(m.Chiave, true);
                Boolean uguale = prima == null || dopo == null ? null : prima && dopo;
                r.add(new Livello("Sulla blockchain", Principale_RW_Vista.Quantita(saldi.Testo(m.Chiave, false)), Principale_RW_Vista.Quantita(saldi.Testo(m.Chiave, true)), uguale == null ? "" : uguale ? "Uguale" : "Diverso", "", "", "", true, uguale));
                if (!saldi.inLettura()) note.add("La blockchain è a fine blocco " + (saldi.blocco() - 1) + " e " + saldi.blocco() + (saldi.altriMovimenti() > 0 ? ", quindi con " + (saldi.altriMovimenti() == 1 ? "l'altro movimento" : "gli altri "
                        + saldi.altriMovimenti() + " movimenti") + " dello stesso secondo" : "") + (Boolean.FALSE.equals(uguale) ? ".\nL'archivio agli stessi momenti ha " + Principale_RW_Vista.Quantita(saldi.Archivio(m.Chiave, false)) + " e " + Principale_RW_Vista.Quantita(saldi.Archivio(m.Chiave, true)) : "") + ".");
            }
            l.add(new Giacenza(NomiNFT.Breve(m.Moneta), m.isFiat(), r, String.join("\n", note)));
        }
        return l;
    }

    private static String Costo(String s) {
        BigDecimal b = Principale_TransazioniVista.NumeroDi(s);
        return b == null ? "-" : Principale_TransazioniVista.Euro(b);
    }

    // ------------------------------------------------------------------------------------------------ precedente e successivo

    /**
     * L'elenco da scorrere. Vale quello della tabella da cui si è partiti, nell'ordine e con i filtri che ha in quel momento, altrimenti tutto l'archivio dal più vecchio.
     * Un movimento che nel frattempo non c'è più si salta.
     */
    static final class Elenco {
        private final List<String> id;
        private int posto;

        private Elenco(List<String> id, String scelto) {
            this.id = id;
            posto = id.indexOf(scelto);
            //non è nell'elenco: si scorre comunque, partendo da lui
            if (posto < 0) {
                id.add(0, scelto);
                posto = 0;
            }
        }

        static Elenco Archivio(String scelto) {
            return new Elenco(new ArrayList<>(Principale.MappaCryptoWallet.keySet()), scelto);
        }

        /** @param idDaRiga dall'indice di riga del modello all'ID del movimento, {@code null} se la tabella non ha la colonna */
        static Elenco DallaTabella(JTable t, IntFunction<String> idDaRiga, String scelto) {
            if (t == null || idDaRiga == null) return Archivio(scelto);
            java.util.LinkedHashSet<String> l = new java.util.LinkedHashSet<>();
            for (int r = 0; r < t.getRowCount(); r++) {
                String x = idDaRiga.apply(t.convertRowIndexToModel(r));
                if (x != null && Principale.MappaCryptoWallet.get(x) != null) l.add(x);
            }
            //una tabella con un movimento solo, come un altro dettaglio, non è un elenco
            return l.size() < 2 || !l.contains(scelto) ? Archivio(scelto) : new Elenco(new ArrayList<>(l), scelto);
        }

        String Adesso() {
            return id.get(posto);
        }

        /** Una modifica può dare al movimento un altro ID. */
        void Cambia(String nuovo) {
            id.set(posto, nuovo);
        }

        /** Va a un movimento preciso. Se nell'elenco non c'è entra accanto a quello di adesso. */
        void VaiA(String altro) {
            int i = id.indexOf(altro);
            if (i < 0) id.add(i = posto + 1, altro);
            posto = i;
        }

        private int Vicino(int passo) {
            int i = posto + passo;
            while (i >= 0 && i < id.size() && Principale.MappaCryptoWallet.get(id.get(i)) == null) i += passo;
            return i >= 0 && i < id.size() ? i : -1;
        }

        boolean Ce(int passo) {
            return Vicino(passo) >= 0;
        }

        /** @return l'ID del movimento accanto, {@code null} se non ce n'è */
        String Vai(int passo) {
            int i = Vicino(passo);
            if (i < 0) return null;
            posto = i;
            return id.get(i);
        }

        /** {@code 13 di 360}. */
        String Posto() {
            return Principale_TransazioniVista.Numero(posto + 1) + " di " + Principale_TransazioniVista.Numero(id.size());
        }
    }
}
