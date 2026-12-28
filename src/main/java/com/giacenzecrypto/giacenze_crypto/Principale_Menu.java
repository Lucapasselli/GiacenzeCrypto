package com.giacenzecrypto.giacenze_crypto;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Le voci del menu laterale (25/12/2026): una per ogni pagina della finestra principale, divise per sezione e per gruppo, con i numeri degli errori e
 * la ricerca di <i>Vai a</i>. Solo dati e regole, il disegno è in {@link GUI_Menu}.
 *
 * <p>Le pagine restano schede di {@code JTabbedPane} con le linguette nascoste ({@link LinguetteNascoste}): una voce le trova per
 * {@link Voce#linguetta}, che è il titolo della scheda nel programma e non si vede più. <b>Una scheda senza voce non si raggiungerebbe in nessun
 * modo</b>: {@code Principale_MenuTest} confronta le voci con le schede aggiunte in {@code Principale}.</p>
 */
final class Principale_Menu {

    private Principale_Menu() {
    }

    enum Sezione {
        DASHBOARD("Dashboard", "Dashboard"),
        TRANSAZIONI("Transazioni", "Transazioni"),
        ANALISI("Analisi", "Analisi"),
        CARTE("Carte", "Carta"),
        DICHIARAZIONI("Dichiarazioni", "Dichiarazioni"),
        OPZIONI("Opzioni", "Opzioni");

        final String nome, icona;

        Sezione(String nome, String icona) {
            this.nome = nome;
            this.icona = icona;
        }

        List<Voce> Voci() {
            List<Voce> l = new ArrayList<>();
            for (Voce v : Voce.values()) if (v.sezione == this) l.add(v);
            return l;
        }

        /** Le voci divise per gruppo, nell'ordine in cui si vedono. */
        Map<String, List<Voce>> Gruppi() {
            Map<String, List<Voce>> m = new LinkedHashMap<>();
            for (Voce v : Voci()) m.computeIfAbsent(v.gruppo, k -> new ArrayList<>()).add(v);
            return m;
        }

        /** Una sezione che è una pagina sola: non si apre, ci si va. */
        boolean UnaPagina() {
            return Voci().size() == 1;
        }

        int Errori(Principale_Errori.Contatori c) {
            return Voci().stream().mapToInt(v -> v.Errori(c)).sum();
        }
    }

    /** Il gruppo di schede in cui sta una pagina, con la scheda della finestra che lo contiene. */
    enum Schede {
        FINESTRA(null),
        ANALISI("Analisi Crypto"),
        CRYPTOCOM("Crypto.com"),
        DICHIARAZIONI("Dichiarazioni"),
        OPZIONI("Opzioni");

        /** Il titolo nella finestra della scheda che contiene queste, {@code null} per quelle della finestra stessa. */
        final String contenitore;

        Schede(String contenitore) {
            this.contenitore = contenitore;
        }
    }

    enum Voce {
        DASHBOARD(Sezione.DASHBOARD, "", Schede.FINESTRA, "Dashboard", "Dashboard", "Il riepilogo di ogni anno con valori, risultati e grafici",
                "torta possedimenti patrimonio investito cashout capitale a rischio costi netti plusvalenze"),
        TRANSAZIONI(Sezione.TRANSAZIONI, "", Schede.FINESTRA, "Transazioni Crypto", "Transazioni", "Tutti i movimenti, con i filtri e la scheda di quello scelto",
                "carica un file csv importa api exchange portafogli wallet nuovo movimento modifica elimina prezzo commissioni lifo colonne"),

        DEPOSITI_PRELIEVI(Sezione.ANALISI, "Da controllare", Schede.ANALISI, "Classificazione Depositi/Prelievi", "Depositi e prelievi", "Da dove arriva ogni deposito e dove va ogni prelievo",
                "classificazione classifica trasferimento giroconto reward assegnazione automatica"),
        SALDI_NEGATIVI(Sezione.ANALISI, "Da controllare", Schede.ANALISI, "Verifica Saldi Negativi", "Saldi negativi", "I token usciti in quantità maggiore di quella entrata",
                "giacenza negativa verifica pool scambi liquid swap movimenti mancanti"),
        SITUAZIONE_IMPORT(Sezione.ANALISI, "Da controllare", Schede.ANALISI, "Situazione Import Crypto", "Situazione import", "Fino a quando arrivano i movimenti di ogni wallet",
                "ultimo movimento scarico calendario fermo letto il"),
        TOKEN_SCAM(Sezione.ANALISI, "Da controllare", Schede.ANALISI, "Gestione Token Scam", "Token scam", "I token segnati come SCAM",
                "truffa spam forse scam sosia link nel nome goplus nft elimina airdrop"),
        GESTIONE_DOCUMENTALE(Sezione.ANALISI, "Da controllare", Schede.ANALISI, "Gestione Documentale", "Gestione documentale", "I file da cui nascono i movimenti e quelli che li spiegano",
                "documenti di origine csv quietanza raccordo estratto conto movimenti senza documento"),
        GIACENZE_A_DATA(Sezione.ANALISI, "Da consultare", Schede.ANALISI, "Giacenze a Data", "Giacenze a data", "Quanto c'era in ogni wallet in un giorno, con valore e costo di carico",
                "saldo quantità costi netti contratti aperti microsaldi blockchain"),
        PRESTITI(Sezione.ANALISI, "Da consultare", Schede.ANALISI, "Prestiti", "Prestiti", "Prestiti, restituzioni, liquidazioni e collaterale",
                "aave nexo credit line interessi debito garanzia"),
        POOL(Sezione.ANALISI, "Da consultare", Schede.ANALISI, "Pool di liquidità", "Pool di liquidità", "Le posizioni nelle pool, con commissioni e risultato",
                "uniswap orca lp vault nft liquidity token di pool tenere ferme"),
        FALLIMENTI(Sezione.ANALISI, "Da consultare", Schede.ANALISI, "Fallimenti piattaforme", "Fallimenti piattaforme", "I crediti verso le piattaforme fallite e i rimborsi",
                "celsius ftx voyager rimborso credito tranche procedura custody"),

        CARTE(Sezione.CARTE, "", Schede.FINESTRA, "Carte", "Tutte le carte", "Quanto spendi, dove e con quale carta",
                "spese esercente categoria classifica abbonamenti mese cashback bancomat prelievo contanti nexo okx binance minipay ether.fi crypto.com"),
        CARTA_CRYPTOCOM(Sezione.CARTE, "", Schede.CRYPTOCOM, "Carta", "Carta Crypto.com", "Saldi e giacenza media della carta prepagata",
                "giorni periodo stampa rapporto csv spese esercente categoria giacenza iniziale saldo ricarica prepagata"),
        FIAT_WALLET_CRYPTOCOM(Sezione.CARTE, "", Schede.CRYPTOCOM, "Fiat Wallet", "Fiat Wallet Crypto.com", "Saldi e giacenza media del conto in euro",
                "giorni periodo stampa rapporto csv iban bonifico giacenza iniziale saldo non riconosciuti"),

        LE_MIE_DICHIARAZIONI(Sezione.DICHIARAZIONI, "Preparazione", Schede.DICHIARAZIONI, "Le mie dichiarazioni", "Le mie dichiarazioni", "Un anno per volta: che cosa manca, che cosa risulta e i PDF",
                "prepara la dichiarazione modello 730 redditi persone fisiche presentata quadro rx report"),
        PLUSVALENZE(Sezione.DICHIARAZIONI, "Preparazione", Schede.DICHIARAZIONI, "Plusvalenze (T/RT)", "Plusvalenze (T/RT)", "Il calcolo delle plusvalenze di ogni anno",
                "quadro rt t minusvalenze soglia 51645 derivati corrispettivi aliquota tipologia"),
        VALORI_E_BOLLO(Sezione.DICHIARAZIONI, "Preparazione", Schede.DICHIARAZIONI, "Valori e bollo (W/RW)", "Valori e bollo (W/RW)", "Valori iniziali e finali di ogni wallet e il bollo dell'anno",
                "quadro rw w ivafe imposta monitoraggio rilevanza"),
        ISEE(Sezione.DICHIARAZIONI, "Preparazione", Schede.DICHIARAZIONI, "ISEE (bozza)", "ISEE (bozza)", "Saldi e giacenze medie per la DSU",
                "patrimonio mobiliare"),
        ARCHIVIO(Sezione.DICHIARAZIONI, "Dopo la dichiarazione", Schede.DICHIARAZIONI, "Archivio dichiarazioni", "Archivio dichiarazioni", "Le dichiarazioni preparate e quelle presentate, con i loro file",
                "pdf excel allegati continuità"),
        VERSAMENTI(Sezione.DICHIARAZIONI, "Dopo la dichiarazione", Schede.DICHIARAZIONI, "Versamenti", "Versamenti", "Gli F24 del bollo e delle altre imposte, versati e da versare",
                "ravvedimento acconto saldo 1715 1727 1728 1100 sanzione interessi quietanza"),
        RIPORTI(Sezione.DICHIARAZIONI, "Dopo la dichiarazione", Schede.DICHIARAZIONI, "Riporti", "Riporti", "Le minusvalenze che si possono usare negli anni dopo",
                "perdite compensazione eccedenza"),
        GIUSTIFICATIVI(Sezione.DICHIARAZIONI, "Documenti", Schede.DICHIARAZIONI, "Giustificativi acquisti", "Giustificativi acquisti", "I documenti che dimostrano gli acquisti",
                "estratto conto bonifico banca copertura"),
        NORMATIVE(Sezione.DICHIARAZIONI, "Documenti", Schede.DICHIARAZIONI, "Normative", "Normative", "Leggi, circolari e istruzioni ufficiali",
                "agenzia delle entrate risoluzione interpello legge di bilancio tuir istruzioni quadro rt rw 730 redditi mica dac8 citazione"),

        OPZIONI_CALCOLO(Sezione.OPZIONI, "Calcolo", Schede.OPZIONI, "Opzioni di Calcolo", "Opzioni di calcolo", "Come si calcolano le plusvalenze", ""),
        OPZIONI_REWARDS(Sezione.OPZIONI, "Calcolo", Schede.OPZIONI, "Opzioni Rewards", "Rewards", "Quali premi generano plusvalenza quando arrivano", "staking earn cashback airdrop"),
        OPZIONI_RW(Sezione.OPZIONI, "Calcolo", Schede.OPZIONI, "Opzioni Calcolo RW/W", "Calcolo W/RW", "Come si calcolano i valori e il bollo", "quadro rw w ivafe liquidità"),
        GRUPPI_WALLET(Sezione.OPZIONI, "Calcolo", Schede.OPZIONI, "Gruppi Wallet Crypto", "Gruppi wallet", "I wallet che contano come uno solo, chi paga il bollo e i periodi",
                "bollo pagato dall'intermediario periodi di detenzione stato estero alias rinomina identificativo fiscale dati fiscali società raggruppa exchange noti classificare conto corrente dividi"),
        EMONEY(Sezione.OPZIONI, "Calcolo", Schede.OPZIONI, "E-Money Token (EMT)", "E-Money Token (EMT)", "I token trattati come moneta elettronica", "eurc usdc stablecoin"),
        RETI(Sezione.OPZIONI, "Collegamenti", Schede.OPZIONI, "ApiKey", "Reti e chiavi", "Da dove si leggono le blockchain, e le chiavi dei servizi",
                "provider defi preferenze chiave api etherscan helius coingecko moralis cronos unisat blockscout nodo pubblico nodereal explorer"),
        ESPORTAZIONI(Sezione.OPZIONI, "Dati", Schede.OPZIONI, "Export", "Esportazioni", "I file per Tatax e le modifiche fatte a mano", "esporta csv tatax modifiche manuali ripristina reimportazione"),
        PULIZIE(Sezione.OPZIONI, "Dati", Schede.OPZIONI, "Pulizie", "Pulizie", "Che cosa c'è nell'archivio, e che cosa puoi togliere", "cancella elimina doppi compatta database spazio su disco prezzi non trovati commissioni"),
        BACKUP(Sezione.OPZIONI, "Dati", Schede.OPZIONI, "Backup / Ripristino", "Backup e ripristino", "Le copie dell'archivio, e come tornarci", "salva copia zip sicurezza copie dei movimenti"),
        PROFILI(Sezione.OPZIONI, "Programma", Schede.OPZIONI, "Profili", "Profili", "Un archivio separato per ogni contribuente", "codice fiscale contribuente anagrafica"),
        ASPETTO(Sezione.OPZIONI, "Programma", Schede.OPZIONI, "Varie", "Aspetto e programma", "Tema, caratteri, aggiornamenti e log",
                "temi scuro chiaro blu colori font grandezza beta versione segnalazione diagnosi servizi disclaimer avvertenze documentazione"),
        DONAZIONI(Sezione.OPZIONI, "Programma", Schede.OPZIONI, "Donazioni", "Donazioni", "Per sostenere il programma", "paypal ethereum solana offerta");

        final Sezione sezione;
        /** Il titolo sopra le voci vicine, vuoto se la sezione non ne ha. */
        final String gruppo;
        final Schede schede;
        /** Il titolo della scheda nel programma: serve solo a trovarla. */
        final String linguetta;
        final String nome, descrizione;
        /** Altre parole con cui la si cerca. */
        final String parole;

        Voce(Sezione sezione, String gruppo, Schede schede, String linguetta, String nome, String descrizione, String parole) {
            this.sezione = sezione;
            this.gruppo = gruppo;
            this.schede = schede;
            this.linguetta = linguetta;
            this.nome = nome;
            this.descrizione = descrizione;
            this.parole = parole;
        }

        /**
         * Gli errori che si correggono in questa pagina. Ogni contatore sta in una pagina sola, quindi la somma del menu è il numero di <i>Errori da
         * correggere</i>: un contatore nuovo va aggiunto qui ({@code Principale_MenuTest}).
         */
        int Errori(Principale_Errori.Contatori c) {
            if (c == null) return 0;
            return switch (this) {
                case TRANSAZIONI -> c.senzaPrezzo() + c.lifoMancante() + c.movimentiCollegati() + c.trasferimentiSenzaCollegamento();
                case DEPOSITI_PRELIEVI -> c.nonClassificati();
                case SALDI_NEGATIVI -> c.giacenzeNegative();
                case PRESTITI -> c.prestitiSenzaAbbinamento();
                default -> 0;
            };
        }

        /** {@code Analisi, Giacenze a data}, o il solo nome per una sezione di una pagina. */
        String Percorso() {
            return sezione.UnaPagina() ? nome : sezione.nome + ", " + nome;
        }
    }

    /**
     * Che cosa c'è da salvare, in poche parole. I movimenti possono essere gli stessi, per esempio dopo un'opzione che rifà i calcoli.
     *
     * @param d {@code null} se non si è potuto contare
     */
    static String TestoDaSalvare(MovimentiDaSalvare.Differenze d) {
        int n = d == null ? 0 : d.nuovi().size() + d.modificati().size() + d.eliminati();
        return n == 0 ? "Modifiche da salvare" : n == 1 ? "1 movimento da salvare" : Principale_SituazioneImport.Numero(n) + " movimenti da salvare";
    }

    // ------------------------------------------------------------------------------------------------ Vai a

    /**
     * Un'opzione o un pulsante delle pagine di <i>Opzioni</i>.
     *
     * @param testo      quello che si vede
     * @param parole     altre parole con cui si trova
     * @param componente il componente da mostrare, o un {@link Runnable} che lo mostra
     */
    record Opzione(Voce voce, String testo, String parole, Object componente) {

        Opzione(Voce voce, String testo, Object componente) {
            this(voce, testo, "", componente);
        }
    }

    /** Una pagina che dice da sola quali opzioni ha: i suoi pulsanti non si leggono uno per uno. */
    interface ConOpzioni {
        List<Opzione> Opzioni(Voce pagina);
    }

    /** @param opzione {@code null} se il risultato è la pagina stessa */
    record Risultato(Voce voce, String titolo, String sotto, Opzione opzione) { }

    /**
     * Le pagine e le opzioni che contengono tutte le parole scritte, senza badare a maiuscole e accenti. Prima quelle con le parole nel nome, poi nella
     * descrizione, poi nelle altre parole, infine le singole opzioni. Senza testo tutte le pagine, nell'ordine del menu.
     */
    static List<Risultato> Cerca(String testo, List<Opzione> opzioni) {
        String t = Normalizza(testo);
        List<Risultato> tutte = new ArrayList<>();
        if (t.isEmpty()) {
            for (Voce v : Voce.values()) tutte.add(DiPagina(v));
            return tutte;
        }
        String[] parole = t.split(" ");
        record Pesato(Risultato r, int peso) { }
        List<Pesato> l = new ArrayList<>();
        for (Voce v : Voce.values()) {
            String nome = Normalizza(v.nome + " " + v.linguetta), descritta = nome + " " + Normalizza(v.sezione.nome + " " + v.descrizione), intera = descritta + " " + Normalizza(v.parole);
            int peso = Normalizza(v.nome).startsWith(t) ? 0 : Contiene(nome, parole) ? 1 : Contiene(descritta, parole) ? 2 : Contiene(intera, parole) ? 3 : -1;
            if (peso >= 0) l.add(new Pesato(DiPagina(v), peso));
        }
        for (Opzione o : opzioni) {
            int peso = Contiene(Normalizza(o.testo()), parole) ? 4 : Contiene(Normalizza(o.testo() + " " + o.parole()), parole) ? 5 : -1;
            if (peso > 0) l.add(new Pesato(new Risultato(o.voce(), o.testo(), o.voce().Percorso(), o), peso));
        }
        l.sort(Comparator.comparingInt(Pesato::peso));
        for (Pesato p : l) tutte.add(p.r());
        return tutte;
    }

    private static Risultato DiPagina(Voce v) {
        return new Risultato(v, v.nome, v.sezione.UnaPagina() ? v.descrizione : v.sezione.nome + ". " + v.descrizione, null);
    }

    private static boolean Contiene(String dove, String[] parole) {
        for (String p : parole) if (!(" " + dove).contains(" " + p)) return false;
        return true;
    }

    /** Minuscole, senza accenti e con un solo spazio al posto di ogni altro segno: {@code W/RW} diventa {@code w rw}. */
    static String Normalizza(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ITALY).replaceAll("[^a-z0-9]+", " ").trim();
    }

    /** Il testo di un'opzione del {@code .form} (spesso HTML) su una riga sola. */
    static String TestoOpzione(String s) {
        return s == null ? "" : s.replaceAll("(?i)<br\\s*/?>", " ").replaceAll("<[^>]+>", "").replace("&nbsp;", " ").replaceAll("\\s+", " ").trim();
    }
}
