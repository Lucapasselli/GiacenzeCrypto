package com.giacenzecrypto.giacenze_crypto;

/**
 * Criteri di filtro della tabella dei movimenti crypto, e la decisione se un movimento li superi.
 *
 * <p>Sono i filtri <b>di caricamento</b>: quelli che decidono quali righe la tabella contiene, e che
 * quindi richiedono di ricostruirla quando cambiano. Non vanno confusi con i filtri <b>di riga</b>
 * ({@code Tabelle.tableFilters} e il campo di ricerca), che agiscono su un modello già costruito e sono
 * ricomposti a ogni caricamento da {@code Tabelle_FiltroColonne}. La distinzione è raccontata per esteso in
 * {@code nocommit/Documentazione/Analisi_Filtri_Movimenti.md}.
 *
 * <p>Fino al 2026-08-13 questi sette criteri erano un {@code if} a sette condizioni dentro
 * {@code Principale.TransazioniCrypto_Funzioni_CaricaTabellaCryptoDaMappa}, letti direttamente dalle
 * caselle e dalle combo della barra. Erano perciò <b>non verificabili senza schermo</b>, pur decidendo
 * cosa l'utente vede. Qui sono un record e una funzione pura, e la GUI si limita a comporre il record.
 *
 * <p><b>{@link FiltriMovimenti#Passa} non legge nulla per conto proprio</b>: data convertita, gruppo
 * wallet, presenza del prezzo e LiFo mancante arrivano dal chiamante perché il ciclo di caricamento li
 * calcola già per altri motivi (conteggio errori, totali), e ricalcolarli qui significherebbe una query
 * su {@code personale.mv.db} e una scansione dei prezzi per ogni movimento.
 */
public class Principale_FiltriMovimenti {

    /** Voce delle combo che vale "nessun filtro". */
    public static final String TUTTI = "Tutti";

    /** Filtro documento: nessun filtro. */
    public static final String DOC_TUTTI = "";
    /** Filtro documento: solo i movimenti che hanno un documento di origine, quale che sia. */
    public static final String DOC_CON = "CON";
    /** Filtro documento: solo i movimenti che <b>non</b> hanno un documento di origine. */
    public static final String DOC_SENZA = "SENZA";

    /**
     * I criteri attivi sulla tabella dei movimenti.
     *
     * @param Wallet voce scelta nella combo dei wallet: {@link #TUTTI}, un nome di wallet, oppure la
     *               forma {@code "Wallet : Gruppo (n)"} che seleziona l'intero gruppo
     * @param SottoWallet sotto-wallet (campo {@code [4]}) oppure {@link #TUTTI}; ha senso solo con un wallet
     *                    scelto, quindi con "Tutti" o con un gruppo viene riportato a {@link #TUTTI}
     * @param Token simbolo della moneta, oppure {@link #TUTTI}; combacia sia in entrata sia in uscita
     * @param Documento {@link #DOC_TUTTI}, {@link #DOC_CON}, {@link #DOC_SENZA} oppure l'id di un
     *                  documento di origine ({@code "3"}), confrontato con il campo {@code [41]}
     * @param DataInizio estremo inferiore, nella forma numerica di {@code Funzioni_Date_ConvertiDatainLong}
     * @param DataFine estremo superiore, stessa forma
     * @param NascondiTrasferimentiInterni toglie i movimenti di tipo "Trasferimento Interno"
     * @param NascondiTokenScam toglie i movimenti di soli token marcati SCAM
     * @param SoloSenzaPrezzo tiene i soli movimenti non valorizzati
     * @param SoloLifoMancante tiene i soli movimenti con giacenza insufficiente nel LiFo
     */
    public record FiltriMovimenti(
            String Wallet,
            String SottoWallet,
            String Token,
            String Documento,
            long DataInizio,
            long DataFine,
            boolean NascondiTrasferimentiInterni,
            boolean NascondiTokenScam,
            boolean SoloSenzaPrezzo,
            boolean SoloLifoMancante) {

        /** Costruttore compatto: normalizza i {@code null} così che {@link #Passa} non debba difendersene. */
        public FiltriMovimenti {
            if (Wallet == null || Wallet.isBlank()) Wallet = TUTTI;
            //Il sotto-wallet appartiene a un wallet: senza, o con un gruppo intero, non esiste
            if (SottoWallet == null || SottoWallet.isBlank() || Wallet.equalsIgnoreCase(TUTTI)
                    || !GruppoDaVoceWallet(Wallet).isEmpty()) SottoWallet = TUTTI;
            if (Token == null || Token.isBlank()) Token = TUTTI;
            if (Documento == null) Documento = DOC_TUTTI;
        }

        /** Senza sotto-wallet: la forma che il record aveva prima dei tre selettori. */
        public FiltriMovimenti(String Wallet, String Token, String Documento, long DataInizio, long DataFine,
                boolean NascondiTrasferimentiInterni, boolean NascondiTokenScam,
                boolean SoloSenzaPrezzo, boolean SoloLifoMancante) {
            this(Wallet, TUTTI, Token, Documento, DataInizio, DataFine, NascondiTrasferimentiInterni,
                    NascondiTokenScam, SoloSenzaPrezzo, SoloLifoMancante);
        }

        /**
         * Decide se un movimento debba comparire in tabella.
         *
         * @param v il movimento, nel formato a {@code Importazioni.ColonneTabella} campi
         * @param dataMovimento data del movimento, già convertita dal chiamante
         * @param gruppoWallet gruppo di appartenenza del wallet del movimento, già letto dal chiamante
         * @param haPrezzo esito di {@code Prezzi.isMovimentoPrezzato}, già calcolato dal chiamante
         * @param lifoMancante {@code true} se il campo {@code [38]} segnala giacenza insufficiente
         * @return {@code true} se il movimento supera tutti i criteri
         */
        public boolean Passa(String[] v, long dataMovimento, String gruppoWallet,
                             boolean haPrezzo, boolean lifoMancante) {

            if (SoloLifoMancante && !lifoMancante) return false;
            if (SoloSenzaPrezzo && haPrezzo) return false;

            if (NascondiTrasferimentiInterni && v[5].trim().equalsIgnoreCase("Trasferimento Interno")) return false;

            if (dataMovimento < DataInizio || dataMovimento > DataFine) return false;

            if (!Wallet.equalsIgnoreCase(TUTTI)) {
                String gruppoVoluto = GruppoDaVoceWallet(Wallet);
                if (gruppoWallet == null) gruppoWallet = "";
                if (!v[3].equalsIgnoreCase(Wallet) && !gruppoWallet.equalsIgnoreCase(gruppoVoluto)) return false;
            }

            if (!SottoWallet.equalsIgnoreCase(TUTTI) && !v[4].trim().equalsIgnoreCase(SottoWallet.trim())) return false;

            if (!Token.equalsIgnoreCase(TUTTI) && !v[11].equals(Token) && !v[8].equals(Token)) return false;

            //Un movimento è scartato come SCAM solo quando il token marcato è l'unico che muove: uno
            //scambio fra un token buono e uno SCAM resta visibile, altrimenti sparirebbe anche la gamba
            //buona. È la regola che c'era prima ed è stata riportata tale e quale.
            if (NascondiTokenScam && SoloScam(v)) return false;

            return PassaDocumento(Documento, v.length > 41 ? v[41] : "");
        }

        /**
         * Quanti criteri sono attivi, cioè diversi dal loro valore neutro. È il numero mostrato sul
         * pulsante dei filtri: senza, chiudendo i criteri in un dialogo si perderebbe il colpo d'occhio
         * su "sto guardando tutto oppure una fetta?" che oggi danno le caselle sempre visibili.
         *
         * <p>Le date <b>non</b> contano come criterio: sono sempre valorizzate (le imposta la scheda
         * Crypto.com) e conteggiarle mostrerebbe un filtro attivo anche quando non si è filtrato nulla.
         *
         * @return il numero di criteri attivi, da 0 a 8
         */
        public int Attivi() {
            int n = 0;
            if (!Wallet.equalsIgnoreCase(TUTTI)) n++;
            if (!SottoWallet.equalsIgnoreCase(TUTTI)) n++;
            if (!Token.equalsIgnoreCase(TUTTI)) n++;
            if (!Documento.equals(DOC_TUTTI)) n++;
            if (NascondiTrasferimentiInterni) n++;
            if (NascondiTokenScam) n++;
            if (SoloSenzaPrezzo) n++;
            if (SoloLifoMancante) n++;
            return n;
        }

        /**
         * I criteri attivi scritti per esteso, una riga ciascuno, nello stesso ordine di {@link #Attivi()}.
         *
         * <p>&Egrave; l'elenco mostrato nel tooltip del pulsante "Filtri": il numero da solo dice
         * <i>quanti</i> criteri sono accesi ma non <i>quali</i>, e i criteri non sono pi&ugrave; in vista da
         * nessuna parte finch&eacute; non si riapre il dialogo.
         *
         * <p><b>La lista ha sempre {@code Attivi()} elementi</b> — il pulsante mostra quel numero e il
         * tooltip questo elenco: se i due divergessero il tooltip sarebbe peggio che inutile.
         * {@code Principale_FiltriMovimentiTest} lo verifica.
         *
         * <p>Le date non compaiono qui per lo stesso motivo per cui {@link #Attivi()} non le conta: sono
         * sempre valorizzate e non sono un filtro che l'utente ha scelto. Chi vuole mostrarle le passa a
         * parte a {@link Principale_FiltriMovimenti#Tooltip}.
         *
         * @param NomeDocumento risolutore facoltativo da id di documento a nome leggibile ({@code null}
         *                      per mostrare il solo id); viene interrogato <b>solo</b> se il criterio sul
         *                      documento &egrave; un id, cos&igrave; la lettura del registro non pesa sui casi
         *                      in cui non serve
         * @return le righe dei soli criteri attivi, lista vuota se non ce n'&egrave; nessuno
         */
        public java.util.List<String> Descrizione(java.util.function.UnaryOperator<String> NomeDocumento) {
            java.util.List<String> righe = new java.util.ArrayList<>();
            for (Criterio c : Criteri(NomeDocumento)) righe.add(c.Testo());
            return righe;
        }

        /**
         * Un criterio attivo, per la scheda "Filtri" dei movimenti: cosa si legge in tabella e cosa diventa
         * il record se lo si toglie.
         *
         * @param Nome nome del criterio ("Moneta", "Documento di origine"...)
         * @param Valore il valore scelto, o la modalità per i criteri sì/no ("nascosti", "solo quelli")
         * @param Testo la riga intera, quella che finisce nel tooltip del pulsante
         * @param SenzaQuesto il record identico a questo ma con <b>quel solo</b> criterio al valore neutro;
         *                    il chiamante lo rimette in {@code FiltriCorrenti} e ricarica la tabella
         */
        public record Criterio(String Nome, String Valore, String Testo, FiltriMovimenti SenzaQuesto) {
        }

        /**
         * I criteri attivi, uno per elemento, nello stesso ordine di {@link #Attivi()}.
         *
         * <p><b>Ne ha sempre {@code Attivi()}</b>, e {@link #Descrizione} è costruita da qui: tooltip del
         * pulsante, contatore e scheda "Filtri" leggono quindi la stessa lista e non possono divergere.
         * Le date non sono criteri, per lo stesso motivo per cui {@code Attivi()} non le conta.
         *
         * @param NomeDocumento risolutore facoltativo da id di documento a nome, interrogato <b>solo</b> se
         *                      il criterio sul documento è un id
         */
        public java.util.List<Criterio> Criteri(java.util.function.UnaryOperator<String> NomeDocumento) {
            java.util.List<Criterio> r = new java.util.ArrayList<>();

            if (!Wallet.equalsIgnoreCase(TUTTI)) {
                //La voce della combo ha due forme: un nome di wallet, oppure "Wallet : Gruppo (n)" che
                //seleziona l'intero gruppo. Ripetere la voce grezza non sarebbe "scritto bene".
                String gruppo = GruppoDaVoceWallet(Wallet);
                String nome = gruppo.isEmpty() ? "Wallet" : "Gruppo di wallet";
                String valore = gruppo.isEmpty() ? Wallet : gruppo;
                r.add(new Criterio(nome, valore, nome + " : " + valore, new FiltriMovimenti(TUTTI, TUTTI, Token, Documento,
                        DataInizio, DataFine, NascondiTrasferimentiInterni, NascondiTokenScam, SoloSenzaPrezzo, SoloLifoMancante)));
            }
            if (!SottoWallet.equalsIgnoreCase(TUTTI)) {
                r.add(new Criterio("Sottowallet", SottoWallet, "Sottowallet : " + SottoWallet,
                        new FiltriMovimenti(Wallet, TUTTI, Token, Documento, DataInizio, DataFine,
                                NascondiTrasferimentiInterni, NascondiTokenScam, SoloSenzaPrezzo, SoloLifoMancante)));
            }
            if (!Token.equalsIgnoreCase(TUTTI)) {
                r.add(new Criterio("Moneta", Token, "Moneta : " + NomiNFT.InRiga(Token), new FiltriMovimenti(Wallet, SottoWallet, TUTTI, Documento,
                        DataInizio, DataFine, NascondiTrasferimentiInterni, NascondiTokenScam, SoloSenzaPrezzo, SoloLifoMancante)));
            }
            if (!Documento.equals(DOC_TUTTI)) {
                String valore = DescrizioneDocumento(Documento, NomeDocumento);
                r.add(new Criterio("Documento di origine", valore, "Documento di origine : " + valore,
                        ConDocumento(DOC_TUTTI)));
            }
            if (NascondiTrasferimentiInterni) {
                r.add(new Criterio("Trasferimenti interni", "nascosti", "Trasferimenti interni nascosti",
                        new FiltriMovimenti(Wallet, SottoWallet, Token, Documento, DataInizio, DataFine, false,
                                NascondiTokenScam, SoloSenzaPrezzo, SoloLifoMancante)));
            }
            if (NascondiTokenScam) {
                r.add(new Criterio(NOME_SCAM, "nascosti", "Token SCAM nascosti", ConScam(false)));
            }
            if (SoloSenzaPrezzo) {
                r.add(new Criterio("Movimenti senza prezzo", "solo quelli", "Solo i movimenti senza prezzo",
                        new FiltriMovimenti(Wallet, SottoWallet, Token, Documento, DataInizio, DataFine,
                                NascondiTrasferimentiInterni, NascondiTokenScam, false, SoloLifoMancante)));
            }
            if (SoloLifoMancante) {
                r.add(new Criterio("LiFo mancante", "solo quelli", "Solo i movimenti con LiFo mancante",
                        new FiltriMovimenti(Wallet, SottoWallet, Token, Documento, DataInizio, DataFine,
                                NascondiTrasferimentiInterni, NascondiTokenScam, SoloSenzaPrezzo, false)));
            }
            return r;
        }

        /** @return lo stesso record con un altro criterio sul documento di origine */
        public FiltriMovimenti ConDocumento(String NuovoDocumento) {
            return new FiltriMovimenti(Wallet, SottoWallet, Token, NuovoDocumento, DataInizio, DataFine,
                    NascondiTrasferimentiInterni, NascondiTokenScam, SoloSenzaPrezzo, SoloLifoMancante);
        }

        /** @return lo stesso record con i token SCAM nascosti oppure no */
        public FiltriMovimenti ConScam(boolean Nascondi) {
            return new FiltriMovimenti(Wallet, SottoWallet, Token, Documento, DataInizio, DataFine,
                    NascondiTrasferimentiInterni, Nascondi, SoloSenzaPrezzo, SoloLifoMancante);
        }

        /** @return lo stesso record con un altro criterio sulla moneta */
        public FiltriMovimenti ConToken(String NuovoToken) {
            return new FiltriMovimenti(Wallet, SottoWallet, NuovoToken, Documento, DataInizio, DataFine,
                    NascondiTrasferimentiInterni, NascondiTokenScam, SoloSenzaPrezzo, SoloLifoMancante);
        }

        /** @return lo stesso record con un altro intervallo di date */
        public FiltriMovimenti ConPeriodo(long NuovaDataInizio, long NuovaDataFine) {
            return new FiltriMovimenti(Wallet, SottoWallet, Token, Documento, NuovaDataInizio, NuovaDataFine,
                    NascondiTrasferimentiInterni, NascondiTokenScam, SoloSenzaPrezzo, SoloLifoMancante);
        }

        /** @return come {@link #Descrizione(java.util.function.UnaryOperator)}, con il solo id del documento */
        public java.util.List<String> Descrizione() {
            return Descrizione(null);
        }
    }

    /** Il nome del criterio dei token SCAM: ha il suo comando nella riga dei filtri, quindi non compare fra i filtri attivi sotto. */
    static final String NOME_SCAM = "Token SCAM";

    /** In {@code personale.mv.db}, {@code SI} o {@code NO}: la scelta dell'utente sui token SCAM, che vale anche al prossimo avvio (29/12/2026). */
    static final String OPZIONE_SCAM = "Transazioni_NascondiScam";

    static boolean ScamNascosti() {
        return "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_SCAM, "NO"));
    }

    /**
     * I token SCAM restano come li vuole l'utente, a meno che ce ne sia uno fra i movimenti da vedere: allora si mostrano, senza cambiare la sua scelta.
     *
     * @return vero se restano nascosti
     */
    static boolean ScamNascostiPer(java.util.Collection<String[]> DaVedere) {
        return ScamNascosti() && DaVedere.stream().noneMatch(Principale_FiltriMovimenti::SoloScam);
    }

    /** @return vero se il movimento muove solo token marcati SCAM */
    static boolean SoloScam(String[] v) {
        return Funzioni.isSCAM(v[11]) && v[8].isBlank() || Funzioni.isSCAM(v[8]) && v[11].isBlank();
    }

    /**
     * @param Movimenti i movimenti dell'ultimo caricamento
     * @return quanti movimenti di soli token SCAM passano gli altri criteri: quelli che il comando nasconde o mostra
     */
    static int QuantiScam(java.util.List<MovimentoFiltrabile> Movimenti, FiltriMovimenti F) {
        FiltriMovimenti f = F.ConScam(false);
        int n = 0;
        for (MovimentoFiltrabile m : Movimenti)
            if (SoloScam(m.V()) && f.Passa(m.V(), m.Data(), m.GruppoWallet(), m.HaPrezzo(), m.LifoMancante())) n++;
        return n;
    }

    /**
     * Rende leggibile il criterio sul documento di origine.
     *
     * @param Criterio {@link #DOC_TUTTI}, {@link #DOC_CON}, {@link #DOC_SENZA} o un id
     * @param NomeDocumento risolutore da id a nome, oppure {@code null}; se solleva un'eccezione (registro
     *                      illeggibile) si ripiega sul solo id, come fa la combo del dialogo
     * @return la descrizione del criterio
     */
    public static String DescrizioneDocumento(String Criterio, java.util.function.UnaryOperator<String> NomeDocumento) {
        if (Criterio == null || Criterio.equals(DOC_TUTTI)) return "tutti";
        if (Criterio.equals(DOC_CON)) return "solo i movimenti che ne hanno uno";
        if (Criterio.equals(DOC_SENZA)) return "solo i movimenti che non ne hanno";

        String nome = null;
        if (NomeDocumento != null) {
            try {
                nome = NomeDocumento.apply(Criterio);
            } catch (Exception e) {
                nome = null;
            }
        }
        return (nome == null || nome.isBlank()) ? "n. " + Criterio : "n. " + Criterio + " — " + nome;
    }

    /**
     * Compone il tooltip del pulsante "Filtri": la frase fissa che spiega cosa fa il pulsante e sotto
     * l'elenco dei criteri attivi in questo momento.
     *
     * <p>&Egrave; HTML perch&eacute; un tooltip Swing su pi&ugrave; righe non pu&ograve; essere altro, e per la stessa
     * ragione i valori (nomi di wallet, di monete e di file) vanno passati per {@link #EscapeHtml}: una
     * {@code &} in un nome di file troncherebbe il tooltip senza dire nulla.
     *
     * @param Testa la frase fissa del pulsante, mostrata sempre
     * @param F i criteri correnti
     * @param NomeDocumento risolutore da id di documento a nome, oppure {@code null}
     * @param Periodo intervallo di date gi&agrave; formattato, mostrato in fondo e fuori dall'elenco perch&eacute;
     *                non &egrave; un criterio scelto dall'utente; {@code null} o vuoto per ometterlo
     * @param AltriFiltri righe gi&agrave; formattate che descrivono i filtri <b>di riga</b> attivi (campo di
     *                    ricerca, filtri per colonna): non sono criteri di caricamento e stanno perci&ograve;
     *                    in una sezione a parte, ma vanno mostrati o il tooltip direbbe "nessun filtro"
     *                    con una colonna filtrata; {@code null} o vuota per ometterli
     * @return il testo HTML del tooltip
     */
    public static String Tooltip(String Testa, FiltriMovimenti F,
                                 java.util.function.UnaryOperator<String> NomeDocumento, String Periodo,
                                 java.util.List<String> AltriFiltri) {
        StringBuilder s = new StringBuilder("<html>");
        if (Testa != null && !Testa.isBlank()) s.append(EscapeHtml(Testa)).append("<br><br>");

        java.util.List<String> righe = (F == null) ? java.util.List.of() : F.Descrizione(NomeDocumento);
        if (righe.isEmpty()) {
            //"Nessun filtro" senza specificare quali sarebbe falso: i filtri di riga qui sotto possono
            //nascondere righe pur lasciando questo record neutro.
            s.append("<i>Nessun filtro di caricamento attivo.</i>");
        } else {
            s.append("<b>Filtri attivi (").append(righe.size()).append(") :</b>");
            s.append("<ul>");
            for (String r : righe) s.append("<li>").append(EscapeHtml(r)).append("</li>");
            s.append("</ul>");
        }

        if (Periodo != null && !Periodo.isBlank()) {
            if (righe.isEmpty()) s.append("<br>");
            s.append("Periodo : ").append(EscapeHtml(Periodo));
        }

        if (AltriFiltri != null && !AltriFiltri.isEmpty()) {
            s.append("<br><br><b>Sulle righe gi&agrave; caricate :</b><ul>");
            for (String r : AltriFiltri) s.append("<li>").append(EscapeHtml(r)).append("</li>");
            s.append("</ul>");
        }

        return s.append("</html>").toString();
    }

    /** Neutralizza i caratteri che romperebbero un tooltip HTML. */
    public static String EscapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * Criteri che non filtrano nulla, con l'intervallo di date passato dal chiamante.
     * @param dataInizio estremo inferiore
     * @param dataFine estremo superiore
     * @return un record neutro
     */
    public static FiltriMovimenti Nessuno(long dataInizio, long dataFine) {
        return new FiltriMovimenti(TUTTI, TUTTI, DOC_TUTTI, dataInizio, dataFine,
                false, false, false, false);
    }

    /**
     * Il periodo che comprende quello attuale e la data di ogni movimento, per mostrare anche i movimenti
     * fuori dalle date in alto. Non restringe mai il periodo di partenza.
     *
     * <p>Si legge solo la parte {@code yyyy-MM-dd} di {@code [1]}, come fa il confronto del filtro (che ignora
     * l'ora). Un movimento con la data illeggibile non entra nel calcolo: nessun intervallo lo comprenderebbe.
     *
     * @param Movimenti i movimenti, nel formato a {@code Importazioni.ColonneTabella} campi
     * @param Inizio data di inizio attuale, {@code yyyy-MM-dd}
     * @param Fine data di fine attuale, {@code yyyy-MM-dd}
     * @return {@code {inizio, fine}}, entrambi {@code yyyy-MM-dd}
     */
    public static String[] PeriodoCheComprendeTutto(java.util.Collection<String[]> Movimenti, String Inizio, String Fine) {
        String inizio = Inizio;
        String fine = Fine;
        for (String[] v : Movimenti) {
            if (v == null || v.length < 2 || v[1] == null || v[1].length() < 10) continue;
            String giorno = v[1].substring(0, 10);
            if (!giorno.matches("\\d{4}-\\d{2}-\\d{2}")) continue;
            if (giorno.compareTo(inizio) < 0) inizio = giorno;
            if (giorno.compareTo(fine) > 0) fine = giorno;
        }
        return new String[]{inizio, fine};
    }

    /**
     * Estrae il nome del gruppo dalla voce della combo dei wallet, che nella forma
     * {@code "Wallet : Gruppo (12)"} indica un gruppo e non un singolo wallet.
     *
     * @param voce la voce selezionata nella combo
     * @return il nome del gruppo, oppure stringa vuota se la voce non ne indica uno
     */
    public static String GruppoDaVoceWallet(String voce) {
        if (voce == null || !voce.contains(":")) return "";
        String[] p = voce.split(" : ");
        if (p.length < 2) return "";
        return p[1].split("\\(")[0].trim();
    }

    /**
     * Applica il criterio sul documento di origine al campo {@code [41]} di un movimento.
     *
     * <p>Il campo contiene <b>solo id</b>, mai un percorso: l'origine e, dopo una barra, i documenti di supporto
     * (vedi {@link DocumentiFonte#IdDaCampo41}). Con / senza documento guardano la sola origine, un id scelto passa
     * se il movimento nasce da quel documento o ne è collegato. Senza origine è lo stato legittimo dei movimenti
     * inseriti a mano, delle rettifiche di giacenza DeFi e di tutto ciò che era già in archivio prima che la
     * funzione esistesse.
     *
     * @param criterio {@link #DOC_TUTTI}, {@link #DOC_CON}, {@link #DOC_SENZA} o un id
     * @param campo41 contenuto del campo {@code [41]} del movimento
     * @return {@code true} se il movimento supera il criterio
     */
    public static boolean PassaDocumento(String criterio, String campo41) {
        if (criterio == null || criterio.equals(DOC_TUTTI)) return true;
        boolean haDocumento = DocumentiFonte.IdDaCampo41(campo41) > 0;
        if (criterio.equals(DOC_CON)) return haDocumento;
        if (criterio.equals(DOC_SENZA)) return !haDocumento;
        return DocumentiFonte.Collegato(campo41, DocumentiFonte.IdDaCampo41(criterio));
    }

    // =================================================================================================
    // ELENCO DEI FILTRI ATTIVI (scheda "Filtri") E FILTRO DA UNA RIGA DI DETTAGLIO
    // =================================================================================================

    /** Origine di un filtro nell'elenco: i criteri della finestra "Filtri", che ricaricano la tabella. */
    public static final String ORIGINE_CARICAMENTO = "Finestra Filtri";
    /** Origine di un filtro nell'elenco: il campo di ricerca libero. */
    public static final String ORIGINE_RICERCA = "Ricerca";
    /** Origine di un filtro nell'elenco: il filtro di una colonna (header, tasto destro, o dal dettaglio). */
    public static final String ORIGINE_COLONNA = "Colonna";

    /** Valore di {@link FiltroRiga#Colonna} per il criterio sul documento di origine, che non è una colonna. */
    public static final int COLONNA_DOCUMENTO = -1;

    /**
     * Una riga della scheda "Filtri": un filtro attivo e il modo di toglierlo.
     *
     * @param Origine {@link #ORIGINE_CARICAMENTO}, {@link #ORIGINE_RICERCA} o {@link #ORIGINE_COLONNA}
     * @param Nome cosa si sta filtrando (il nome del criterio o della colonna)
     * @param Valori i valori scelti, già leggibili
     * @param Rimuovi toglie quel filtro e <b>solo</b> quello, ed esegue ciò che serve perché la tabella lo
     *                rifletta (un ricaricamento per i criteri, il solo ricalcolo del filtro per il resto)
     */
    public record RigaFiltro(String Origine, String Nome, String Valori, Runnable Rimuovi) {
        /** Una riga di elenco copiata dalla tabella non deve portarsi dietro l'oggetto. */
        @Override
        public String toString() {
            return Nome + " : " + Valori;
        }
    }

    /**
     * Cosa fa l'icona imbuto di una riga della tabella dei dettagli: quale colonna della tabella movimenti
     * filtrare, e su quale valore.
     *
     * <p>Il valore è <b>quello che sta nel model della tabella movimenti</b>, letto da lì dal chiamante, e non
     * il testo mostrato nei dettagli (che può essere HTML, composto o accorciato): il filtro per colonna
     * confronta il testo della cella, quindi un valore ricostruito dai campi del movimento non
     * combacerebbe per le colonne derivate (40-42).
     *
     * @param Colonna indice di <b>model</b>, oppure {@link #COLONNA_DOCUMENTO}
     * @param Valore il valore da filtrare; per il documento è il suo id
     * @param Tooltip cosa farà il clic, già scritto per l'utente
     */
    public record FiltroRiga(int Colonna, String Valore, String Tooltip) {
        /** La cella non deve finire negli appunti quando si copia la selezione della tabella. */
        @Override
        public String toString() {
            return "";
        }
    }

    /**
     * Dice se l'imbuto di una riga dei dettagli è "acceso": il filtro che farebbe è proprio quello attivo.
     * Acceso un secondo clic lo toglie. Per una colonna lo è solo se il filtro della colonna ammette
     * <b>esattamente</b> quel valore: con più valori scelti (dal popup dell'header) il clic li sostituirebbe
     * con uno solo, e l'imbuto resta vuoto per dirlo.
     *
     * @param F la riga dei dettagli
     * @param DocumentoCorrente il criterio sul documento di origine ora in {@code FiltriCorrenti}
     * @param FiltriColonna i filtri per colonna della tabella movimenti, come in {@code Tabelle.tableFilters}
     */
    public static boolean FiltroRigaAttivo(FiltroRiga F, String DocumentoCorrente,
            java.util.Map<Integer, javax.swing.RowFilter<javax.swing.table.DefaultTableModel, Integer>> FiltriColonna) {
        if (F == null) return false;
        if (F.Colonna() == COLONNA_DOCUMENTO) {
            return DocumentoCorrente != null && DocumentoCorrente.trim().equals(F.Valore().trim());
        }
        if (FiltriColonna == null) return false;
        javax.swing.RowFilter<javax.swing.table.DefaultTableModel, Integer> r = FiltriColonna.get(F.Colonna());
        return r instanceof Tabelle.FiltroValori fv && fv.valori().equals(java.util.List.of(F.Valore()));
    }

    /**
     * Le righe dell'elenco dovute ai criteri della finestra "Filtri".
     *
     * @param F i criteri correnti
     * @param NomeDocumento risolutore facoltativo da id a nome del documento
     * @param Imposta riceve il record senza il criterio tolto; il chiamante lo rimette in
     *                {@code FiltriCorrenti} e ricarica la tabella
     */
    public static java.util.List<RigaFiltro> RigheCaricamento(FiltriMovimenti F,
            java.util.function.UnaryOperator<String> NomeDocumento,
            java.util.function.Consumer<FiltriMovimenti> Imposta) {
        java.util.List<RigaFiltro> r = new java.util.ArrayList<>();
        if (F == null) return r;
        for (FiltriMovimenti.Criterio c : F.Criteri(NomeDocumento)) {
            r.add(new RigaFiltro(ORIGINE_CARICAMENTO, c.Nome(), c.Valore(), () -> Imposta.accept(c.SenzaQuesto())));
        }
        return r;
    }

    /** Valori mostrati per un filtro di colonna: oltre un certo numero si accorcia, il resto sta nel conteggio. */
    static final int VALORI_MAX_MOSTRATI = 6;

    /**
     * Le righe dell'elenco dovute ai filtri <b>di riga</b>: il campo di ricerca (se non vuoto) e una riga
     * per ogni colonna filtrata. Non interroga nessun registro, quindi si può chiamare a ogni tasto
     * premuto nel campo di ricerca.
     *
     * @param Ricerca testo del campo di ricerca
     * @param PulisciRicerca svuota il campo di ricerca e riapplica i filtri
     * @param FiltriColonna i filtri per colonna della tabella, come in {@code Tabelle.tableFilters}
     * @param NomeColonna da indice di model al nome leggibile della colonna
     * @param RimuoviColonna toglie il filtro della colonna indicata
     */
    public static java.util.List<RigaFiltro> RigheDiRiga(String Ricerca, Runnable PulisciRicerca,
            java.util.Map<Integer, javax.swing.RowFilter<javax.swing.table.DefaultTableModel, Integer>> FiltriColonna,
            java.util.function.IntFunction<String> NomeColonna,
            java.util.function.IntConsumer RimuoviColonna) {
        return RigheDiRiga(Ricerca, PulisciRicerca, FiltriColonna, NomeColonna, RimuoviColonna, (col, valore) -> valore);
    }

    /** @param Etichetta come si mostra un valore di una colonna (indice di model): il nome del wallet al posto dell'indirizzo */
    public static java.util.List<RigaFiltro> RigheDiRiga(String Ricerca, Runnable PulisciRicerca,
            java.util.Map<Integer, javax.swing.RowFilter<javax.swing.table.DefaultTableModel, Integer>> FiltriColonna,
            java.util.function.IntFunction<String> NomeColonna,
            java.util.function.IntConsumer RimuoviColonna,
            java.util.function.BiFunction<Integer, String, String> Etichetta) {
        java.util.List<RigaFiltro> r = new java.util.ArrayList<>();
        if (Ricerca != null && !Ricerca.isBlank()) {
            r.add(new RigaFiltro(ORIGINE_RICERCA, "Ricerca nel testo", Ricerca.trim(), PulisciRicerca));
        }
        if (FiltriColonna != null) {
            for (Integer col : new java.util.TreeSet<>(FiltriColonna.keySet())) {
                if (col == null || col < 0) continue;
                javax.swing.RowFilter<javax.swing.table.DefaultTableModel, Integer> f = FiltriColonna.get(col);
                String valori = (f instanceof Tabelle.FiltroValori fv) ? ElencaValori(fv.valori().stream().map(x -> Etichetta.apply(col, x)).toList()) : "(filtro attivo)";
                String nome = NomeColonna.apply(col);
                r.add(new RigaFiltro(ORIGINE_COLONNA, nome == null || nome.isBlank() ? "Colonna " + col : nome,
                        valori, () -> RimuoviColonna.accept(col)));
            }
        }
        return r;
    }

    /**
     * Un movimento con i dati che {@link FiltriMovimenti#Passa} vuole già calcolati, conservati dal ciclo di
     * caricamento della tabella. Servono al dialogo filtri per ricalcolare le monete a ogni criterio cambiato
     * con una passata solo in memoria: rileggere gruppo wallet, prezzo e data per ogni movimento costerebbe
     * quanto il caricamento. {@code V} &egrave; la riga della mappa, con i nomi personalizzati gi&agrave; applicati.
     */
    public record MovimentoFiltrabile(String[] V, long Data, String GruppoWallet, boolean HaPrezzo, boolean LifoMancante) {
    }

    /**
     * @param Movimenti i movimenti conservati dall'ultimo caricamento (anche {@code null})
     * @param F i criteri; quello sulla moneta viene <b>ignorato</b>, altrimenti con BTC scelto si vedrebbero
     *          solo BTC e le sue controparti e non si potrebbe passare a un'altra moneta
     * @return le monete (uscita ed entrata) dei movimenti che passano gli altri criteri
     */
    public static java.util.Set<String> MoneteFiltrabili(java.util.List<MovimentoFiltrabile> Movimenti, FiltriMovimenti F) {
        java.util.Set<String> s = new java.util.HashSet<>();
        if (Movimenti == null) return s;
        FiltriMovimenti senzaToken = F.ConToken(TUTTI);
        for (MovimentoFiltrabile m : Movimenti) {
            if (senzaToken.Passa(m.V(), m.Data(), m.GruppoWallet(), m.HaPrezzo(), m.LifoMancante())) {
                s.add(m.V()[8]);
                s.add(m.V()[11]);
            }
        }
        return s;
    }

    /**
     * Le voci della combo Token del dialogo filtri: solo le monete dei movimenti che gli <b>altri</b>
     * criteri lasciano passare (wallet, periodo, documento...), ordinate senza badare alle maiuscole,
     * con {@link #TUTTI} in testa.
     *
     * <p>La moneta scelta adesso entra sempre, anche se nessun movimento la porta più: senza, il dialogo
     * non la troverebbe fra le voci, resterebbe su "Tutti" e <i>Applica</i> toglierebbe il filtro sulla
     * moneta senza che l'utente l'abbia toccato.
     *
     * @param Monete simboli raccolti dal chiamante; i vuoti (movimenti a una gamba sola) si scartano
     * @param TokenCorrente la moneta del filtro attivo, oppure {@link #TUTTI}
     * @return l'elenco da mostrare, mai vuoto
     */
    public static java.util.List<String> VociToken(java.util.Collection<String> Monete, String TokenCorrente) {
        java.util.Set<String> s = new java.util.HashSet<>();
        if (Monete != null) {
            for (String m : Monete) if (m != null && !m.isBlank() && !m.equalsIgnoreCase(TUTTI)) s.add(m);
        }
        if (TokenCorrente != null && !TokenCorrente.isBlank() && !TokenCorrente.equalsIgnoreCase(TUTTI)) s.add(TokenCorrente);
        java.util.List<String> l = new java.util.ArrayList<>(s);
        l.sort(String.CASE_INSENSITIVE_ORDER);
        l.add(0, TUTTI);
        return l;
    }

    /** @return i valori separati da virgola, o i primi {@link #VALORI_MAX_MOSTRATI} più "(+n)"; vuoto diventa "(vuoto)" */
    static String ElencaValori(java.util.List<String> valori) {
        java.util.List<String> v = new java.util.ArrayList<>();
        for (String x : valori) v.add(x == null || x.isEmpty() ? "(vuoto)" : FunzioniDate.DataItaliana(x));
        if (v.size() <= VALORI_MAX_MOSTRATI) return String.join(", ", v);
        return String.join(", ", v.subList(0, VALORI_MAX_MOSTRATI)) + "  (+" + (v.size() - VALORI_MAX_MOSTRATI) + ")";
    }
}
