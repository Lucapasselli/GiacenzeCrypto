package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.table.TableModel;

/**
 * Testi e conteggi della scheda <i>Valori e bollo (W/RW)</i> ({@link Principale_RW_Maschera}), senza Swing. Non calcola il quadro: legge i
 * righi e il dettaglio come li ha lasciati {@code Principale.RW_CalcolaRW}.
 */
final class Principale_RW_Vista {

    /** Colonne della tabella dei righi. */
    static final int R_RIGO = 0, R_INIZIALE = 1, R_FINALE = 2, R_GIORNI = 3, R_ERRORI = 4, R_IMPOSTA = 5, R_CHIAVE = 6, R_BOLLO = 7,
            R_NATURA = 8, R_STATO = 9;
    /** Colonne della tabella del dettaglio. */
    static final int D_GRUPPO_INI = 1, D_MONETA_INI = 2, D_QTA_INI = 3, D_DATA_INI = 4, D_VALORE_INI = 5, D_GRUPPO_FIN = 6, D_MONETA_FIN = 7,
            D_QTA_FIN = 8, D_DATA_FIN = 9, D_VALORE_FIN = 10, D_GIORNI = 11, D_CAUSALE = 12, D_ID_INI = 13, D_ID_FIN = 14, D_ERRORE = 15, D_STATO = 17;

    private static final Pattern RIGO = Pattern.compile("^(\\d+) \\( (.*?) \\)(?: \\[(\\d{4}-\\d{2}-\\d{2}) / (\\d{4}-\\d{2}-\\d{2})\\])?(.*)$");

    private Principale_RW_Vista() {
    }

    /**
     * L'errore di una riga del dettaglio che si corregge per primo, e come si dice. L'ordine è quello in cui li corregge
     * {@code Principale.RW_Bottone_CorreggiErrore}: è una regola sola, il pulsante e la scheda leggono da qui.
     */
    enum Correzione {
        GIACENZA_NEGATIVA("giacenza negativa", "Giacenza negativa", "Il wallet ha ceduto più di quanto risulta ricevuto",
                "Di quella parte non si conoscono la data e il valore iniziale.", "Correggi la giacenza", "Numeri"),
        APERTURA("apertura non classificato", "Non classificato", "Il deposito non è classificato",
                "Se arriva da un altro tuo wallet, i giorni e il valore iniziale del rigo cambiano.", "Classifica il deposito", "Classifica"),
        CHIUSURA("chiusura non classificato", "Non classificato", "Il prelievo non è classificato",
                "Se va a un altro tuo wallet, i giorni e il valore finale del rigo cambiano.", "Classifica il prelievo", "Classifica"),
        VALORE_INIZIALE("iniziale non valorizzato", "Senza prezzo", "Manca il prezzo iniziale",
                "Il valore iniziale conta zero.", "Scrivi il valore iniziale", "Prezzo"),
        VALORE_FINALE("finale non valorizzato", "Senza prezzo", "Manca il prezzo finale",
                "Il valore finale conta zero, e quindi anche il bollo.", "Scrivi il valore finale", "Prezzo"),
        /** Un errore che il pulsante non sa correggere: la scheda ne mostra il testo. */
        ALTRO("error", "Da controllare", "", "", "", ""),
        NESSUNA("", "", "", "", "", "");

        private final String cerca;
        final String pastiglia, titolo, effetto, pulsante, icona;

        Correzione(String cerca, String pastiglia, String titolo, String effetto, String pulsante, String icona) {
            this.cerca = cerca;
            this.pastiglia = pastiglia;
            this.titolo = titolo;
            this.effetto = effetto;
            this.pulsante = pulsante;
            this.icona = icona;
        }

        /** @param errore il testo della colonna degli errori, anche HTML */
        static Correzione Di(String errore) {
            String e = errore == null ? "" : errore.toLowerCase();
            for (Correzione c : values()) if (c != NESSUNA && e.contains(c.cerca)) return c;
            return NESSUNA;
        }

        /** @return {@code true} se il pulsante sa portare alla correzione */
        boolean Guidata() {
            return !pulsante.isEmpty();
        }
    }

    /** Una moneta SCAM porta un avviso e non un errore: il quadro non la conta. */
    static boolean Scam(String errore) {
        return errore != null && errore.contains("Avviso (Token");
    }

    /** Il testo della colonna degli errori senza HTML, una frase per riga. */
    static String TestoErrore(String errore) {
        return errore == null ? "" : errore.replaceAll("(?i)<br>", "\n").replaceAll("<[^>]*>", "").replaceAll("[ \\t]*\\n\\s*", "\n").trim();
    }

    /** Il nome del rigo come si legge: il gruppo wallet, e il periodo se il gruppo ne ha più di uno. */
    static String NomeRigo(String etichetta) {
        String t = etichetta == null ? "" : etichetta.trim();
        Matcher m = RIGO.matcher(t);
        if (!m.matches() || m.group(2).isBlank() || m.group(2).equals("null")) return t;
        return m.group(2) + (m.group(3) == null ? "" : ", " + Periodo(m.group(3), m.group(4)));
    }

    /** Come {@link #NomeRigo}, col periodo senza l'anno: nell'elenco l'anno è quello scelto in alto e le due date devono vedersi tutte. */
    static String NomeRigoBreve(String etichetta) {
        return NomeRigo(etichetta).replaceAll("(\\d{2}/\\d{2})/\\d{4}", "$1");
    }

    /** Il gruppo wallet del rigo, senza il periodo. */
    static String NomeGruppo(String etichetta) {
        Matcher m = RIGO.matcher(etichetta == null ? "" : etichetta.trim());
        return !m.matches() || m.group(2).isBlank() || m.group(2).equals("null") ? (etichetta == null ? "" : etichetta.trim()) : m.group(2);
    }

    /** Che cosa contiene un rigo, dalla colonna della natura. */
    static String CheCosa(String natura) {
        if ("FIAT".equalsIgnoreCase(natura)) return "Liquidità";
        return Principale.NATURA_DERIVATI.equalsIgnoreCase(natura) ? "Derivati" : "Cripto-attività";
    }

    /** {@code dall'11/07/2025 al 31/12/2025}, dalle due date ISO (l'ora non si scrive). */
    static String Periodo(String da, String a) {
        return Articolo("dal", da) + " " + Articolo("al", a);
    }

    private static String Articolo(String preposizione, String iso) {
        String g = Giorno(iso);
        return preposizione + (g.startsWith("08") || g.startsWith("11") ? "l'" : " ") + g;
    }

    /** Il giorno di una data ISO in formato italiano, il testo com'è se non è una data. */
    static String Giorno(String iso) {
        if (iso == null) return "";
        return FunzioniDate.DataItaliana(iso.length() > 10 ? iso.substring(0, 10) : iso);
    }

    /** Somme e conteggi dei righi del quadro. */
    record Totali(int righi, int conErrori, BigDecimal iniziale, BigDecimal finale, BigDecimal bollo, BigDecimal ivafe, boolean conIvafe) {

        int APosto() {
            return righi - conErrori;
        }

        String TestoStato() {
            if (righi == 0) return "";
            if (conErrori == 0) return "Tutti i righi sono a posto";
            return conErrori + " da sistemare, i valori e l'imposta possono cambiare";
        }
    }

    /**
     * I totali del quadro. Valori e bollo sono quelli dei soli righi delle cripto-attività, come nell'archivio delle dichiarazioni: la
     * liquidità e i derivati pagano l'IVAFE, che sta a parte. Un rigo con il bollo già pagato non ne ha altro da pagare.
     */
    static Totali Totali(TableModel m) {
        BigDecimal iniziale = BigDecimal.ZERO, finale = BigDecimal.ZERO, bollo = BigDecimal.ZERO, ivafe = BigDecimal.ZERO;
        int errori = 0;
        boolean altri = false;
        for (int r = 0; r < m.getRowCount(); r++) {
            if (ConErrori(m.getValueAt(r, R_ERRORI))) errori++;
            String natura = Testo(m.getValueAt(r, R_NATURA));
            BigDecimal imposta = Principale_RT_Vista.Numero(m.getValueAt(r, R_IMPOSTA));
            if ("FIAT".equalsIgnoreCase(natura) || Principale.NATURA_DERIVATI.equalsIgnoreCase(natura)) {
                ivafe = ivafe.add(imposta);
                altri = true;
                continue;
            }
            iniziale = iniziale.add(Principale_RT_Vista.Numero(m.getValueAt(r, R_INIZIALE)));
            finale = finale.add(Principale_RT_Vista.Numero(m.getValueAt(r, R_FINALE)));
            if (!"SI".equals(Testo(m.getValueAt(r, R_BOLLO)))) bollo = bollo.add(imposta);
        }
        return new Totali(m.getRowCount(), errori, iniziale, finale, bollo, ivafe, altri);
    }

    static boolean ConErrori(Object colonnaErrori) {
        return Testo(colonnaErrori).toUpperCase().contains("ERROR");
    }

    /** Quante righe del dettaglio di un rigo hanno un errore da correggere. */
    static int RigheConErrore(List<String[]> dettaglio) {
        int n = 0;
        for (String[] r : dettaglio) if (Correzione.Di(r[D_ERRORE]) != Correzione.NESSUNA) n++;
        return n;
    }

    /** Lo stato di un rigo: gli errori del rigo sono decisi dal calcolo, il numero viene dal dettaglio. */
    static String StatoRigo(boolean conErrori, int righeConErrore) {
        if (!conErrori) return "A posto";
        return righeConErrore == 0 ? "Da sistemare" : righeConErrore + " da sistemare";
    }

    /** Una riga del dettaglio si ritrova dopo un nuovo calcolo dai suoi movimenti, monete, quantità e date: i valori e gli errori cambiano. */
    static String Chiave(TableModel m, int riga) {
        StringBuilder sb = new StringBuilder();
        for (int c : new int[] {D_ID_INI, D_ID_FIN, D_MONETA_INI, D_MONETA_FIN, D_QTA_INI, D_QTA_FIN, D_DATA_INI, D_DATA_FIN}) {
            sb.append(Testo(m.getValueAt(riga, c))).append('|');
        }
        return sb.toString();
    }

    static String Testo(Object o) {
        return o == null ? "" : o.toString().trim();
    }

    /** La quantità in formato italiano senza zeri in fondo, il testo com'è se non è un numero (le voci dei derivati). */
    static String Quantita(Object o) {
        String t = Testo(o);
        try {
            BigDecimal b = new BigDecimal(t);
            return FormatoNumeri.Formatta(b.signum() == 0 ? "0" : b.stripTrailingZeros().toPlainString(), FormatoNumeri.Tipo.QUANTITA);
        } catch (NumberFormatException e) {
            return t;
        }
    }

    /** @return {@code true} se la quantità è un numero: solo allora il valore si può modificare */
    static boolean Modificabile(Object quantita) {
        try {
            return new BigDecimal(Testo(quantita)).signum() != 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** Una gamba dei movimenti coinvolti, {@code -180 DOT (Crypto)}, col numero in formato italiano e senza il tipo della moneta. Di un NFT si legge il nome. */
    static String Gamba(Object o) {
        String t = Testo(o).replaceAll("\\s*\\((?:Crypto|FIAT|NFT|Derivato|)\\)$", "");
        int i = t.indexOf(' ');
        return i < 0 ? t : Quantita(t.substring(0, i)) + " " + NomiNFT.Breve(t.substring(i + 1));
    }

    /** Il tipo di movimento con la sola iniziale maiuscola: nell'archivio è maiuscolo, a volte con una nota fra parentesi. */
    static String Tipo(String tipo) {
        String prima = tipo.split(" ")[0];
        if (prima.length() < 2 || !prima.equals(prima.toUpperCase())) return tipo;
        return tipo.charAt(0) + tipo.substring(1).toLowerCase().replace("nft", "NFT").replace("fiat", "FIAT").replace("defi", "DeFi");
    }
}
