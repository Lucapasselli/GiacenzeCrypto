package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Il resoconto di fine importazione senza la finestra ({@link GUI_ResocontoImport}, 26/12/2026): che cosa è entrato, che cosa resta da fare, che cosa ha fatto il
 * programma da solo.
 *
 * <p>I contatori delle importazioni sono statici e {@link Importazioni#AzzeraContatori} li azzera a ogni file: {@link Dati#Aggiungi} li raccoglie subito dopo ognuno,
 * e da lì in poi il resoconto legge solo i {@link Dati}. <b>Una nota nuova di un importatore va raccolta lì</b> e poi detta in {@link #DaFare} o in {@link #Fatto}.</p>
 *
 * <p>Quali movimenti sono nuovi si sa confrontando l'archivio di prima ({@link #Fotografa}) con quello di dopo. Una classificazione cambia l'ID di un movimento che c'era
 * già (la categoria, i prefissi di uno scambio differito, la tilde): il confronto usa {@link #ChiaveStabile}, o risulterebbe nuovo.</p>
 */
final class Principale_ResocontoImport {

    private Principale_ResocontoImport() {
    }

    /** Dove si va dopo il resoconto. */
    enum Uscita { CHIUDI, SALVA, VEDI_NUOVI, CLASSIFICA, SENZA_PREZZO, ALTRO_FILE }

    /** Che cosa dice una riga del resoconto, per trovarla senza guardare il testo. */
    enum Cosa {
        SCONOSCIUTI, CLASSIFICARE, SENZA_PREZZO, POOL, DERIVATI_DICHIARATI, MARGINE, TORNATI, OPZIONI_SCONOSCIUTE, TIPI_SCONOSCIUTI, POOL_NON_RICOSTRUITI, DERIVATI,
        TRASFERIMENTI, GIROCONTI, SCAMBI, NEXO, NON_ABBINATI
    }

    /**
     * Una riga del resoconto.
     *
     * @param azione il testo del pulsante, {@code null} se non c'è niente da premere
     * @param elenco le voci da mostrare sotto la riga, vuoto se non ce ne sono
     */
    record Riga(Cosa cosa, long quanti, Colore colore, String titolo, String testo, String azione, String icona, List<String> elenco) {
    }

    /** Un riquadro in cima. */
    record Numero(String nome, long quanti, String sotto, Colore colore) {
    }

    // ------------------------------------------------------------------------------------------------ l'archivio prima e dopo

    /** L'archivio di prima: quali movimenti c'erano e quanto c'era di ogni moneta in ogni wallet. */
    record Foto(Set<String> chiavi, Map<String, Map<String, BigDecimal>> quantita) {
    }

    static Foto Fotografa() {
        return Fotografa(Principale.MappaCryptoWallet.values());
    }

    static Foto Fotografa(Collection<String[]> movimenti) {
        Set<String> chiavi = new HashSet<>(movimenti.size() * 2);
        for (String[] v : movimenti) chiavi.add(ChiaveStabile(v));
        return new Foto(chiavi, Quantita(movimenti));
    }

    /** L'ID senza quello che una classificazione gli cambia: la tilde del deposito spostato dopo il prelievo, i prefissi dello scambio differito, la categoria. */
    static String ChiaveStabile(String[] v) {
        String id = v[0].startsWith("~") ? v[0].substring(1) : v[0];
        String[] p = id.split("_");
        if (p.length < 5) return id;
        if (v[18] != null && v[18].contains("Scambio Differito") && (p[1].startsWith("00") || p[1].startsWith("04"))) p[1] = p[1].substring(2);
        return String.join("_", p[0], p[1], p[2], p[3]);
    }

    /** Per wallet (campo 3) e per moneta. Senza le valute, gli NFT, i contratti su derivati e i token SCAM: non sono saldi da confrontare con quello che l'exchange mostra. */
    private static Map<String, Map<String, BigDecimal>> Quantita(Collection<String[]> movimenti) {
        Map<String, Map<String, BigDecimal>> m = new HashMap<>();
        for (String[] v : movimenti) {
            Somma(m, v, 8);
            Somma(m, v, 11);
        }
        return m;
    }

    private static void Somma(Map<String, Map<String, BigDecimal>> m, String[] v, int c) {
        if (Funzioni.noData(v[c]) || Funzioni.noData(v[c + 2]) || v[c + 1] == null || !v[c + 1].trim().equalsIgnoreCase("Crypto") || Funzioni.isSCAM(v[c])) return;
        try {
            m.computeIfAbsent(v[3] == null ? "" : v[3].trim(), k -> new HashMap<>()).merge(v[c].trim(), new BigDecimal(v[c + 2].trim()), BigDecimal::add);
        } catch (NumberFormatException ex) {
            //una quantità che non è un numero non si somma
        }
    }

    // ------------------------------------------------------------------------------------------------ dati

    /** Quello che è successo in un'importazione, anche di più file o di più exchange. */
    static final class Dati {
        final Foto prima;
        /** Le righe del file hanno sostituito i movimenti che c'erano già: lo fanno «Sovrascrivi» e gli scaricamenti dalle API. */
        final boolean sostituisce;
        /** Da dove arrivano i movimenti, per il titolo. */
        String origine = "";
        String nomeFile = "";
        /** L'importatore o il file di configurazione, per una segnalazione all'autore. */
        String tipoImport = "";
        boolean interrotto, errore;
        int scritti, scartati, sconosciuti, file;
        String righeSconosciute = "";
        int girocontiFiat, nexoPrestiti, nexoRestituzioni, nexoTolte, poolNonRicostruiti, tornati;
        final List<String> scambiUniti = new ArrayList<>(), trasferimenti = new ArrayList<>();
        final Set<String> opzioniSconosciute = new TreeSet<>(), tipiSconosciuti = new TreeSet<>(), causaliDerivati = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        /** L'avviso fiscale sui derivati, in HTML, vuoto se non ce ne sono. */
        String avvisoDerivati = "";
        /** I movimenti entrati, senza quelli generati dal programma. */
        final List<String[]> nuovi = new ArrayList<>();
        Map<String, Map<String, BigDecimal>> dopo = Map.of();
        /** Un movimento per ogni posizione OKX che rientra con il suo margine ({@link Principale_RientroMargine#DaAbbinareDopoImportazione}, che li dice una volta sola). */
        List<String> margine = List.of();

        /** Un file che completa movimenti già importati: titolo, riquadri e righe non abbinate li dice chi lo ha letto. */
        String titolo, spiegazioneNonAbbinati;
        List<Numero> numeri;
        List<String> nonAbbinati = List.of();

        Dati(Foto prima, boolean sostituisce) {
            this.prima = prima;
            this.sostituisce = sostituisce;
        }

        /**
         * Raccoglie i contatori dell'importazione appena finita, prima che la prossima li azzeri.
         *
         * @param nome il file, o l'exchange: con più file fa da titolo alle sue righe sconosciute
         */
        void Aggiungi(String nome) {
            Conta(nome, Importazioni.TransazioniAggiunte, Importazioni.TrasazioniScartate, Importazioni.TrasazioniSconosciute, Importazioni.Sconosciuti());
        }

        /** Lo scaricamento dalle API conta per conto suo. */
        void Aggiungi(Importazioni.Esito e) {
            Conta(e.Origine, e.Aggiunte, e.Scartate, e.Sconosciute, e.MovimentiSconosciuti);
        }

        private void Conta(String nome, int aggiunte, int lasciate, int ignote, String righe) {
            file++;
            if (!Funzioni.noData(DocumentiFonte.UltimaDescrizioneImport)) tipoImport = DocumentiFonte.UltimaDescrizioneImport;
            nomeFile = file == 1 ? nome : "";
            scritti += aggiunte;
            scartati += lasciate;
            sconosciuti += ignote;
            if (righe != null && !righe.isBlank()) righeSconosciute += (righeSconosciute.isEmpty() ? "" : "\n") + (nome == null || nome.isBlank() ? "" : "----- " + nome + " -----\n") + righe.strip();
            girocontiFiat += GirocontiFiat.AbbinatiImportazione;
            nexoPrestiti += NexoCreditLine.PrestitiImportazione;
            nexoRestituzioni += NexoCreditLine.RestituzioniImportazione;
            nexoTolte += NexoCreditLine.TolteImportazione;
            //ogni passata conta i ritiri di tutto l'archivio dell'exchange: vale la più recente con delle pool
            if (PoolInterne.NonRicostruitiImportazione > 0) poolNonRicostruiti = PoolInterne.NonRicostruitiImportazione;
            tornati += Importazioni.ClassificazioniAnnullate;
            synchronized (Importazioni.ScambiDifferitiAutomatici) {
                scambiUniti.addAll(Importazioni.ScambiDifferitiAutomatici);
            }
            synchronized (Principale_GirocontiAutomatici.Abbinati) {
                trasferimenti.addAll(Principale_GirocontiAutomatici.Abbinati);
            }
            opzioniSconosciute.addAll(Importazioni.ChiaviConfigSconosciute);
            tipiSconosciuti.addAll(Importazioni.TipiConfigSconosciuti);
            causaliDerivati.addAll(Importazioni.CausaliDerivatiSegnalate);
        }

        /** Da chiamare a importazioni finite: confronta l'archivio con quello di prima. */
        Dati Chiudi() {
            Importazioni.CausaliDerivatiSegnalate.clear();
            Importazioni.CausaliDerivatiSegnalate.addAll(causaliDerivati);
            avvisoDerivati = Importazioni.TestoAvvisoDerivati();
            margine = Principale_RientroMargine.DaAbbinareDopoImportazione();
            nuovi.clear();
            for (String[] v : Principale.MappaCryptoWallet.values()) if (!"AU".equalsIgnoreCase(v[22]) && !prima.chiavi().contains(ChiaveStabile(v))) nuovi.add(v);
            dopo = Quantita(Principale.MappaCryptoWallet.values());
            return this;
        }

        /** Senza sostituzioni ogni riga scritta è nuova. Con le sostituzioni lo dice il confronto con l'archivio di prima. */
        int Nuovi() {
            return sostituisce ? Math.min(scritti, nuovi.size()) : scritti;
        }

        /** I movimenti che c'erano già e che le righe del file hanno riscritto. */
        int Riscritti() {
            return scritti - Nuovi();
        }

        Set<Integer> Documenti() {
            Set<Integer> d = new LinkedHashSet<>();
            for (String[] v : nuovi) if (DocumentiFonte.IdDaCampo41(v[41]) > 0) d.add(DocumentiFonte.IdDaCampo41(v[41]));
            return d;
        }

        /** Il giorno del primo e dell'ultimo movimento nuovo, {@code null} se non ce ne sono. */
        String[] Periodo() {
            if (nuovi.isEmpty()) return null;
            Comparator<String> c = Comparator.naturalOrder();
            return new String[] {nuovi.stream().map(v -> v[1].substring(0, 10)).min(c).get(), nuovi.stream().map(v -> v[1].substring(0, 10)).max(c).get()};
        }

        /** Niente è cambiato nell'archivio. */
        boolean Vuoto() {
            return numeri == null && scritti == 0 && sconosciuti == 0 && !interrotto && !errore && trasferimenti.isEmpty() && scambiUniti.isEmpty() && girocontiFiat == 0
                    && nexoPrestiti + nexoRestituzioni + nexoTolte == 0;
        }
    }

    // ------------------------------------------------------------------------------------------------ testata

    static Principale_RT_Vista.StatoAnno Stato(Dati d) {
        if (d.errore) return new Principale_RT_Vista.StatoAnno("Importazione non riuscita", Colore.ROSSO, "");
        if (d.interrotto) return new Principale_RT_Vista.StatoAnno("Importazione interrotta", Colore.ROSSO, "");
        if (d.numeri != null) return new Principale_RT_Vista.StatoAnno("Lettura finita", Colore.VERDE, "");
        if (d.Vuoto()) return new Principale_RT_Vista.StatoAnno("Niente di nuovo", Colore.GRIGIO, "");
        return new Principale_RT_Vista.StatoAnno("Importazione finita", Colore.VERDE, "");
    }

    static String Titolo(Dati d) {
        if (d.titolo != null) return d.titolo;
        int n = d.Nuovi();
        if (n > 0) return Principale_CaricaFile.Quanti(n, "movimento nuovo", "movimenti nuovi");
        if (d.interrotto || d.errore) return "Non è entrato nessun movimento";
        if (d.Riscritti() > 0) return Principale_CaricaFile.Quanti(d.Riscritti(), "movimento riscritto", "movimenti riscritti");
        return d.scartati > 0 && d.sconosciuti == 0 ? "Avevi già tutto" : "Nessun movimento nuovo";
    }

    static String Sottotitolo(Dati d) {
        String f = d.file > 1 && d.numeri == null ? d.file + (d.sostituisce && d.nomeFile.isEmpty() ? " letture" : " file") : d.nomeFile;
        return f.isEmpty() || f.equalsIgnoreCase(d.origine) ? d.origine : d.origine.isEmpty() ? f : d.origine + ", " + f;
    }

    /** Una frase per quando non c'è altro da mostrare, o l'importazione si è fermata. Vuota se non serve. */
    static String Spiegazione(Dati d) {
        if (d.errore) return "Il dettaglio è nel file di log.\nI file letti prima dell'errore sono entrati per intero, quello dell'errore può non esserlo.";
        if (d.interrotto) return "I numeri riguardano solo la parte letta fino a quel momento.\nPer completarla ripeti l'importazione: i movimenti già entrati non si ripetono.";
        if (!d.Vuoto()) return "";
        return d.scartati > 0 ? (d.scartati == 1 ? "L'unico movimento letto era già nei tuoi movimenti" : "I " + Principale_CaricaFile.Numero(d.scartati) + " movimenti letti erano già nei tuoi movimenti")
                + ", non è cambiato niente." : "Non c'erano movimenti da leggere, non è cambiato niente.";
    }

    static List<Numero> Numeri(Dati d) {
        if (d.numeri != null) return d.numeri;
        if (d.Vuoto()) return List.of();
        List<Numero> l = new ArrayList<>();
        l.add(new Numero("Nuovi", d.Nuovi(), "aggiunti ai movimenti", d.Nuovi() > 0 ? Colore.VERDE : Colore.GRIGIO));
        if (d.Riscritti() > 0) l.add(new Numero("Riscritti", d.Riscritti(), "li avevi già, ora sono come nel file", Colore.BLU));
        if (d.scartati > 0 || d.Riscritti() == 0) l.add(new Numero("Già presenti", d.scartati, "lasciati come sono", Colore.GRIGIO));
        l.add(new Numero("Non riconosciuti", d.sconosciuti, d.sconosciuti == 1 ? "riga rimasta fuori" : "righe rimaste fuori", d.sconosciuti > 0 ? Colore.ARANCIO : Colore.GRIGIO));
        return l;
    }

    // ------------------------------------------------------------------------------------------------ le due liste

    /** Quello che aspetta l'utente, a cominciare da ciò che manca nei movimenti. */
    static List<Riga> DaFare(Dati d) {
        List<Riga> l = new ArrayList<>();
        if (d.sconosciuti > 0 || !d.righeSconosciute.isBlank()) {
            List<String> righe = d.righeSconosciute.lines().toList();
            String perche = String.join(", ", Principale_CaricaFile.Motivi(righe, 3));
            l.add(new Riga(Cosa.SCONOSCIUTI, Math.max(d.sconosciuti, 1), Colore.ARANCIO, d.sconosciuti == 1 ? "Riga non riconosciuta" : "Righe non riconosciute",
                    (perche.isEmpty() ? "" : perche.substring(0, 1).toUpperCase() + perche.substring(1) + ".\n")
                    + (d.sconosciuti == 1 ? "Non è fra i movimenti" : "Non sono fra i movimenti") + ": giacenze e plusvalenze possono non tornare.", d.sconosciuti == 1 ? "Guardala" : "Guardale", "Occhio", righe));
        }
        if (!d.nonAbbinati.isEmpty()) {
            l.add(new Riga(Cosa.NON_ABBINATI, d.nonAbbinati.size(), Colore.ARANCIO, "Righe del file senza il loro movimento", d.spiegazioneNonAbbinati, "Guardale", "Occhio",
                    d.nonAbbinati.stream().map(FunzioniDate::DataItaliana).toList()));
        }
        long classificare = Principale_CaricaFile.DaClassificare(d.nuovi);
        if (classificare > 0) {
            boolean contano = !"NO".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi("PL_CosiderareMovimentiNC"));
            l.add(new Riga(Cosa.CLASSIFICARE, classificare, Colore.ARANCIO, classificare == 1 ? "Deposito o prelievo da classificare" : "Depositi e prelievi da classificare",
                    contano ? "Finché non li classifichi i prelievi contano come vendite, e i depositi entrano a costo zero." : "Finché non li classifichi restano fuori dal calcolo delle plusvalenze.",
                    "Classifica", "Classifica", List.of()));
        }
        long prezzo = d.nuovi.stream().filter(Principale_Errori::SenzaPrezzo).count();
        if (prezzo > 0) {
            l.add(new Riga(Cosa.SENZA_PREZZO, prezzo, Colore.ARANCIO, prezzo == 1 ? "Movimento senza prezzo" : "Movimenti senza prezzo", "Nessuna fonte ha un prezzo per quel momento, per adesso valgono zero.",
                    "Vedi", "Prezzo", List.of()));
        }
        if (d.tornati > 0) {
            l.add(new Riga(Cosa.TORNATI, d.tornati, Colore.ARANCIO, d.tornati == 1 ? "Movimento tornato da classificare" : "Movimenti tornati da classificare",
                    "Le righe del file hanno preso il posto di movimenti già classificati.\nGli scambi uniti dal programma si ricreano da soli, i contratti Dual Investment con il loro file, gli altri vanno classificati di nuovo.",
                    null, null, List.of()));
        }
        int pool = PoolInterne.InAttesa().size();
        if (pool > 0) {
            l.add(new Riga(Cosa.POOL, pool, Colore.BLU, pool == 1 ? "Scambio di una pool da confermare" : "Scambi delle pool da confermare",
                    (pool == 1 ? "Lo ha ricavato" : "Li ha ricavati") + " il programma dalle quantità dei ritiri, nel file non " + (pool == 1 ? "c'è" : "ci sono") + ".\nSe chiudi senza guardare, te "
                    + (pool == 1 ? "lo" : "li") + " chiede alla prossima importazione.", "Guarda", "FrecceContrapposte", List.of()));
        }
        int dichiarati = Principale_Derivati.InAttesa().size();
        if (dichiarati > 0) {
            l.add(new Riga(Cosa.DERIVATI_DICHIARATI, dichiarati, Colore.BLU, dichiarati == 1 ? "Movimento su derivati in un anno già dichiarato" : "Movimenti su derivati in anni già dichiarati",
                    (dichiarati == 1 ? "È rimasto" : "Sono rimasti") + " da classificare, per non cambiare i valori di quegli anni (" + String.join(", ", Principale_Derivati.AnniInAttesa()) + ").\nSe chiudi restano così.",
                    "Decidi", "Classifica", List.of()));
        }
        int margine = d.margine.size();
        if (margine > 0) {
            l.add(new Riga(Cosa.MARGINE, margine, Colore.BLU, margine == 1 ? "Rientro del margine da abbinare" : "Rientri del margine da abbinare",
                    "Posizioni OKX aperte con la versione 1.0.66 e chiuse adesso.\nSi può fare anche dopo, dal menu dei movimenti.", "Abbina", "Catena", List.of()));
        }
        if (d.poolNonRicostruiti > 0) {
            l.add(new Riga(Cosa.POOL_NON_RICOSTRUITI, d.poolNonRicostruiti, Colore.GRIGIO, d.poolNonRicostruiti == 1 ? "Ritiro da una pool non ricostruito" : "Ritiri dalle pool non ricostruiti",
                    "Lo scambio fatto dalla pool non si ricava dalle righe del file.\nLa differenza si vede in Saldi negativi.", null, null, List.of()));
        }
        if (!d.opzioniSconosciute.isEmpty()) {
            l.add(new Riga(Cosa.OPZIONI_SCONOSCIUTE, d.opzioniSconosciute.size(), Colore.ARANCIO, "Opzioni della configurazione che questa versione non conosce",
                    "Le ha ignorate: " + String.join(", ", d.opzioniSconosciute)
                    + ".\nSe la configurazione è del programma serve una versione più recente. Se è tua, controlla il nome delle opzioni.", null, null, List.of()));
        }
        if (!d.tipiSconosciuti.isEmpty()) {
            l.add(new Riga(Cosa.TIPI_SCONOSCIUTI, d.tipiSconosciuti.size(), Colore.ARANCIO, "Tipi di movimento che il programma non conosce",
                    "Li scrive la configurazione: " + String.join(", ", d.tipiSconosciuti) + ".\nQuelle righe sono entrate come movimenti generici, e un premio può risultare un deposito da classificare.", null, null, List.of()));
        }
        if (!d.avvisoDerivati.isBlank()) {
            l.add(new Riga(Cosa.DERIVATI, d.causaliDerivati.size(), Colore.BLU, "Ci sono strumenti derivati", "Il loro risultato si calcola a parte dalle plusvalenze delle cripto-attività.", "Leggi", "Info", List.of()));
        }
        return l;
    }

    /** Quello che il programma ha deciso da solo, da poter controllare. */
    static List<Riga> Fatto(Dati d) {
        List<Riga> l = new ArrayList<>();
        if (!d.trasferimenti.isEmpty()) {
            l.add(new Riga(Cosa.TRASFERIMENTI, d.trasferimenti.size(), Colore.GRIGIO, d.trasferimenti.size() == 1 ? "Trasferimento fra wallet tuoi collegato" : "Trasferimenti fra wallet tuoi collegati",
                    "Il prelievo e il deposito sono la stessa transazione, o il file dell'exchange dice l'indirizzo dell'altro wallet.\nSe non è così, annulla la classificazione di uno dei due.",
                    "Mostra", "FrecciaGiu", d.trasferimenti.stream().map(t -> FunzioniDate.DataItaliana(t.replaceAll(" \\(regola \\w+\\)$", ""))).toList()));
        }
        if (d.girocontiFiat > 0) {
            l.add(new Riga(Cosa.GIROCONTI, d.girocontiFiat, Colore.GRIGIO, d.girocontiFiat == 1 ? "Giroconto in euro collegato" : "Giroconti in euro collegati",
                    "Soldi spostati fra due tuoi conti, per esempio da Coinbase a Coinbase Pro: non sono versamenti dalla banca.\nIl numero comprende i movimenti che avevi già.", null, null, List.of()));
        }
        if (!d.scambiUniti.isEmpty()) {
            l.add(new Riga(Cosa.SCAMBI, d.scambiUniti.size(), Colore.GRIGIO, d.scambiUniti.size() == 1 ? "Scambio unito" : "Scambi uniti",
                    "Nel file l'uscita e l'entrata sono separate.\nIl programma ha unito un prelievo e un deposito a pochi minuti l'uno dall'altro, con valori che differiscono al massimo del 10%.\nSe non è così, annulla la classificazione di uno dei due.",
                    "Mostra", "FrecciaGiu", d.scambiUniti.stream().map(FunzioniDate::DataItaliana).toList()));
        }
        int nexo = d.nexoPrestiti + d.nexoRestituzioni;
        if (nexo + d.nexoTolte > 0) {
            l.add(new Riga(Cosa.NEXO, nexo, Colore.GRIGIO, "Credit Line di Nexo: " + Principale_CaricaFile.Quanti(d.nexoPrestiti, "prestito", "prestiti") + " e "
                    + Principale_CaricaFile.Quanti(d.nexoRestituzioni, "restituzione", "restituzioni"),
                    "Ogni rimborso salda prima il debito più vecchio, spese della carta comprese.\nIl numero comprende i movimenti che avevi già."
                    + (d.nexoTolte == 0 ? "" : "\n" + (d.nexoTolte == 1 ? "Una restituzione di prima non tocca più nessun prestito ed è tornata un prelievo da classificare."
                            : d.nexoTolte + " restituzioni di prima non toccano più nessun prestito e sono tornate prelievi da classificare.")), null, null, List.of()));
        }
        return l;
    }

    // ------------------------------------------------------------------------------------------------ le quantità

    /** Quanto c'era e quanto c'è di una moneta. */
    record Quantita(String moneta, BigDecimal prima, BigDecimal adesso) {
    }

    /** Solo le monete che l'importazione ha cambiato, per ogni wallet dei movimenti nuovi: prima quello che ne ha di più. */
    static Map<String, List<Quantita>> Quantita(Dati d) {
        Map<String, Integer> quanti = new HashMap<>();
        for (String[] v : d.nuovi) quanti.merge(v[3] == null ? "" : v[3].trim(), 1, Integer::sum);
        Map<String, List<Quantita>> r = new java.util.LinkedHashMap<>();
        quanti.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).forEach(e -> {
            Map<String, BigDecimal> p = d.prima.quantita().getOrDefault(e.getKey(), Map.of());
            List<Quantita> l = new ArrayList<>();
            new TreeMap<>(d.dopo.getOrDefault(e.getKey(), Map.of())).forEach((m, q) -> {
                BigDecimal era = p.getOrDefault(m, BigDecimal.ZERO);
                if (era.compareTo(q) != 0) l.add(new Quantita(m, era, q));
            });
            if (!l.isEmpty()) r.put(e.getKey(), l);
        });
        return r;
    }
}
