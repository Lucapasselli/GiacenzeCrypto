package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;

/**
 * Le regole della finestra <i>Gestione Portafogli</i> ({@link GUI_GestioneWallets}) e del dialogo che aggiunge un wallet
 * ({@link GUI_AggiungiWallet}), senza Swing: il controllo di un indirizzo mentre lo si scrive, quali azioni valgono
 * per la riga selezionata e perché, il testo delle colonne.
 * <p>Il controllo dell'indirizzo è la stessa catena di prima, ramo per ramo, spostata qui perché il dialogo la usa a
 * ogni tasto. Non tocca mai la rete: la verifica del conto ether.fi sui nodi resta all'inserimento
 * ({@code GUI_GestioneWallets.InserisciEtherFi}).
 */
final class GestioneWallets {

    private GestioneWallets() {
    }

    /** Colonne del modello della tabella: indirizzo, rete e blocco sono letti anche dalle azioni, non spostarli. */
    static final int COL_GRUPPO = 0;
    static final int COL_WALLET = 1;
    static final int COL_RETE = 2;
    static final int COL_DATA = 3;
    static final int COL_BLOCCO = 4;
    static final int COL_NOTE = 5;
    /** {@code Boolean}: il wallet non si scarica con "Scarica nuovi movimenti da tutti", l'unica colonna modificabile. */
    static final int COL_ESCLUSO = 6;

    /**
     * Una riga della tabella con il suo gruppo ({@code "Wallet 03"}), per aggiungerle ordinate: per numero del gruppo, poi
     * per nome mostrato del gruppo, rete e indirizzo.
     */
    record RigaOrdinata(String gruppo, Object[] valori) implements Comparable<RigaOrdinata> {

        @Override
        public int compareTo(RigaOrdinata o) {
            int c = Integer.compare(NumeroGruppo(gruppo), NumeroGruppo(o.gruppo));
            if (c == 0) c = Testo(valori[COL_GRUPPO]).compareToIgnoreCase(Testo(o.valori[COL_GRUPPO]));
            if (c == 0) c = Testo(valori[COL_RETE]).compareToIgnoreCase(Testo(o.valori[COL_RETE]));
            if (c == 0) c = Testo(valori[COL_WALLET]).compareToIgnoreCase(Testo(o.valori[COL_WALLET]));
            return c;
        }

        private static String Testo(Object o) {
            return o == null ? "" : o.toString();
        }
    }

    /** {@code "Wallet 03"} → 3; un gruppo senza numero va in fondo. */
    static int NumeroGruppo(String gruppo) {
        if (gruppo == null) return Integer.MAX_VALUE;
        String cifre = gruppo.replaceAll("\\D", "");
        if (cifre.isEmpty() || cifre.length() > 6) return Integer.MAX_VALUE;
        return Integer.parseInt(cifre);
    }

    /** Cosa si sta aggiungendo su Bitcoin: decide l'etichetta del campo e cosa succede dopo l'inserimento. */
    enum TipoBtc { INDIRIZZO, CHIAVE_ESTESA, NOME }

    /**
     * L'esito del controllo di un wallet da aggiungere.
     *
     * @param valido si può aggiungere
     * @param messaggio cosa dire sotto il campo, vuoto se il campo è vuoto
     * @param tipoBtc su Bitcoin cosa è stato riconosciuto, {@code null} sulle altre reti o se non valido
     * @param giaPresente il wallet è già in elenco (per ether.fi Cash vuol dire che verrà solo riconosciuto)
     */
    record Esito(boolean valido, String messaggio, TipoBtc tipoBtc, boolean giaPresente) {

        static Esito No(String messaggio) {
            return new Esito(false, messaggio, null, false);
        }
    }

    /**
     * Un'azione sulla riga selezionata.
     *
     * @param attiva si può usare
     * @param motivo perché non si può, vuoto se attiva
     */
    record Azione(boolean attiva, String motivo) {

        static final Azione SI = new Azione(true, "");

        static Azione No(String motivo) {
            return new Azione(false, motivo);
        }
    }

    /** {@code "Arbitrum (ARB)"} → {@code "ARB"}, {@code "ether.fi Cash (OP)"} → {@code "OP"}; una voce senza parentesi resta com'è. */
    static String CodiceRete(String etichetta) {
        if (etichetta == null) return "";
        int a = etichetta.lastIndexOf('(');
        int c = etichetta.lastIndexOf(')');
        if (a >= 0 && c > a) return etichetta.substring(a + 1, c).trim();
        return etichetta.trim();
    }

    /**
     * Controlla un wallet da aggiungere, con le stesse regole e nello stesso ordine dell'inserimento.
     *
     * @param wallet il testo scritto dall'utente
     * @param codiceRete il codice della rete ({@code "BTC"}, {@code "OP"}...), vuoto se non è stata scelta
     * @param etherFi è stata scelta la voce <i>ether.fi Cash (OP)</i>
     * @param walletPresenti i wallet in elenco ({@link DatabaseH2#Pers_Wallets_LeggiTabella}, chiave {@code indirizzo_RETE})
     * @param indirizziBtc gli indirizzi dei wallet BTC multi-indirizzo ({@link DatabaseH2#Pers_WalletBtcIndirizzi_LeggiTutti})
     */
    static Esito Verifica(String wallet, String codiceRete, boolean etherFi,
            Map<String, String> walletPresenti, Map<String, String> indirizziBtc) {
        String w = wallet == null ? "" : wallet.trim();
        String rete = codiceRete == null ? "" : codiceRete.trim();
        if (rete.isEmpty() || Reti.Get(rete) == null) return Esito.No("Scegli una rete");
        if (w.isEmpty()) return Esito.No("");
        boolean presente = walletPresenti != null && walletPresenti.get(w + "_" + rete) != null;
        boolean btc = rete.equalsIgnoreCase(WalletBtcMultiIndirizzo.RETE);

        if (btc && !Funzioni_WalletDeFi.isValidAddress(w, rete)) {
            //Su Bitcoin un testo che non è un indirizzo né una chiave estesa è il nome di un wallet multi-indirizzo
            String motivo = Trans_Bitcoin.isNomeWalletValido(w);
            if (motivo != null) return Esito.No(motivo.replace("e' ", "è ").replace("puo' ", "può "));
            if (presente) return Esito.No("Wallet già presente nell'elenco");
            return new Esito(true, "Nome valido", TipoBtc.NOME, false);
        }
        if (btc && indirizziBtc != null && indirizziBtc.get(w) != null) {
            return Esito.No("L'indirizzo fa già parte del wallet \"" + indirizziBtc.get(w) + "\"");
        }
        if (!Funzioni_WalletDeFi.isValidAddress(w, rete)) return Esito.No("Indirizzo non valido per questa rete");
        //Su Algorand, XRP e Tron isValidAddress accetta anche un token
        if ((rete.equalsIgnoreCase(Trans_Algorand.RETE) && !Trans_Algorand.isIndirizzoConto(w))
                || (rete.equalsIgnoreCase(Trans_XRPL.RETE) && !Trans_XRPL.isIndirizzoConto(w))
                || (rete.equalsIgnoreCase(Trans_Tron.RETE) && !Trans_Tron.isIndirizzo(w))) {
            return Esito.No("Non è l'indirizzo di un conto: un token non si aggiunge come wallet");
        }
        if (etherFi) {
            //Un wallet OP già in elenco non è un doppione: viene solo riconosciuto come conto ether.fi Cash
            return new Esito(true, presente
                    ? "Il wallet è già in elenco su Optimism: verrà solo riconosciuto come conto ether.fi Cash."
                    : "Indirizzo valido. Prima di aggiungerlo si verifica che sia un conto ether.fi Cash.", null, presente);
        }
        if (presente) return Esito.No("Wallet già presente nell'elenco");
        if (btc) {
            return Trans_Bitcoin.isExtendedKey(w)
                    ? new Esito(true, "Chiave estesa valida", TipoBtc.CHIAVE_ESTESA, false)
                    : new Esito(true, "Indirizzo Bitcoin valido", TipoBtc.INDIRIZZO, false);
        }
        return new Esito(true, "Indirizzo valido", null, false);
    }

    /** Un wallet BTC dell'elenco che ha un nome al posto dell'indirizzo, vedi {@link WalletBtcMultiIndirizzo}. */
    static boolean isWalletBtcMultiIndirizzo(String wallet, String rete) {
        return rete != null && rete.equalsIgnoreCase(WalletBtcMultiIndirizzo.RETE) && !Trans_Bitcoin.isValidBitcoinAddress(wallet);
    }

    /** <i>Indirizzi del wallet BTC</i> vale solo per un wallet Bitcoin con un nome al posto dell'indirizzo. */
    static Azione IndirizziBtc(String wallet, String rete) {
        return isWalletBtcMultiIndirizzo(wallet, rete) ? Azione.SI
                : Azione.No("Solo per un wallet Bitcoin con un nome al posto dell'indirizzo");
    }

    /** <i>Cerca token mai spostati</i> vale solo per i wallet letti dai nodi pubblici. */
    static Azione CercaToken(boolean lettoDaiNodiPubblici) {
        return lettoDaiNodiPubblici ? Azione.SI : Azione.No("Solo per i wallet Base o Ethereum letti dai nodi pubblici");
    }

    /**
     * <i>Importa una transazione</i> ({@link ImportaTransazioneSingola}) vale per un wallet già importato su una rete che
     * si importa: per uno mai importato la transazione arriva col primo aggiornamento.
     */
    static Azione ImportaTransazione(String rete, boolean maiImportato) {
        if (!ImportaTransazioneSingola.ReteGestita(rete)) return Azione.No("La rete non permette l'importazione di una transazione singola");
        return maiImportato ? Azione.No("Il wallet non ha ancora movimenti importati") : Azione.SI;
    }

    /** La pagina del wallet nell'explorer, se la rete ne ha una e il wallet ha un indirizzo. */
    static Azione Explorer(String wallet, String rete, String url) {
        if (isWalletBtcMultiIndirizzo(wallet, rete)) return Azione.No("Un wallet con più indirizzi non ha una pagina sua");
        return url == null || url.isBlank() ? Azione.No("La rete non ha una pagina del wallet nell'explorer") : Azione.SI;
    }

    /**
     * Il wallet si legge dai nodi pubblici (Base, Ethereum senza ApiKey Etherscan): la stessa condizione con cui
     * prima <i>Token da cercare</i> rifiutava gli altri. Legge solo preferenze locali.
     */
    static boolean LettoDaiNodiPubblici(String rete) {
        return NodoPubblicoDefi.ReteSupportata(rete)
                && NodoPubblicoDefi.PROVIDER.equals(Importazioni.DeFi_ProviderEffettivo(rete));
    }

    /**
     * Quanti movimenti verrebbero cancellati insieme al wallet: la stessa regola di
     * {@link Funzioni#CancellaMovimentazioniXWallet} (maiuscole e minuscole indifferenti, MiniPay scrive in minuscolo).
     *
     * @param walletStringa il wallet come sta nel campo 3 dei movimenti, {@code "indirizzo (RETE)"}
     */
    static int ContaMovimenti(Collection<String[]> movimenti, String walletStringa) {
        if (movimenti == null || walletStringa == null) return 0;
        String w = walletStringa.trim();
        int n = 0;
        for (String[] v : movimenti) {
            if (v != null && v.length > 3 && v[3] != null && v[3].trim().equalsIgnoreCase(w)) n++;
        }
        return n;
    }

    /** La nota della riga: wallet multi-indirizzo, conto ether.fi Cash, MiniPay, letto dai nodi pubblici. */
    static String Nota(boolean multiBtc, int indirizziBtc, boolean etherFi, boolean miniPay, boolean nodiPubblici) {
        if (multiBtc) {
            return indirizziBtc == 0 ? "nessun indirizzo" : indirizziBtc == 1 ? "1 indirizzo" : indirizziBtc + " indirizzi";
        }
        if (etherFi) return "ether.fi Cash";
        if (miniPay) return "MiniPay";
        if (nodiPubblici) return "nodi pubblici";
        return "";
    }

    /**
     * L'indirizzo accorciato per la tabella ({@code 0x3f2a...0812}); il nome di un wallet e un testo corto restano
     * interi. Il testo completo sta nel tooltip.
     */
    static String Abbrevia(String wallet, boolean nome) {
        if (wallet == null) return "";
        String w = wallet.trim();
        if (nome || w.length() <= 18) return w;
        return w.substring(0, 6) + "..." + w.substring(w.length() - 4);
    }

    /** {@code "2026-11-02 14:31"} → {@code "02/11/2026 14:31"}; {@code "0"} o vuoto (mai importato) → vuoto. */
    static String DataLeggibile(String data) {
        if (data == null) return "";
        String d = data.trim();
        if (d.isEmpty() || d.equals("0")) return "";
        if (d.length() >= 10 && d.charAt(4) == '-' && d.charAt(7) == '-') {
            return d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4) + d.substring(10);
        }
        return d;
    }

    /** {@code "21345678"} → {@code "21.345.678"}; {@code "0"} o vuoto → vuoto; un testo non numerico resta com'è. */
    static String BloccoLeggibile(String blocco) {
        if (blocco == null) return "";
        String b = blocco.trim();
        if (b.isEmpty() || b.equals("0")) return "";
        try {
            return NumberFormat.getIntegerInstance(Locale.ITALY).format(new BigDecimal(b).toBigIntegerExact());
        } catch (NumberFormatException | ArithmeticException ex) {
            return b;
        }
    }

    /** Il wallet non ha ancora nessun movimento importato. */
    static boolean MaiImportato(String data) {
        return DataLeggibile(data).isEmpty();
    }

    /** Il riepilogo sotto la tabella. */
    static String Riepilogo(int wallet, int maiImportati, int esclusi) {
        String s = wallet == 1 ? "1 wallet" : wallet + " wallet";
        if (maiImportati == 1) s += ", 1 mai importato";
        else if (maiImportati > 1) s += ", " + maiImportati + " mai importati";
        if (esclusi == 1) s += ", 1 escluso da Scarica da tutti";
        else if (esclusi > 1) s += ", " + esclusi + " esclusi da Scarica da tutti";
        return s + ". Tasto destro su una riga: le stesse voci di Altro.";
    }
}
