package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Quello che la scheda <i>Classificazione Depositi/Prelievi</i> mostra di un movimento, senza Swing: i testi in formato italiano,
 * quanti movimenti restano da classificare, le controparti probabili. La disposizione è in
 * {@link Principale_DepositiPrelievi_Maschera}, la classificazione vera in {@code Principale} e {@link Principale_DepositiPrelievi}.
 *
 * <p>È <b>solo lettura</b>: nessun metodo tocca le righe dei movimenti. In particolare non si chiede a
 * {@code Prezzi.isMovimentoPrezzato} se un movimento ha un prezzo, perché quella funzione può cercarlo in rete e scrive nella riga.</p>
 */
final class Principale_DepositiPrelievi_Vista {

    private Principale_DepositiPrelievi_Vista() {
    }

    // ------------------------------------------------------------------------------------------------ testi

    /** @return vero per un prelievo, cripto o FIAT, dalla categoria dell'ID: il campo 5 cambia con la classificazione, l'ID no */
    static boolean Prelievo(String id) {
        return GUI_ClassificazioneMovimento.isPrelievo(id);
    }

    /** Il verso del movimento, anche dopo la classificazione, con {@code FIAT} o {@code NFT} quando lo è. */
    static String Tipo(String id, String campo5) {
        String nome = Prelievo(id) ? "Prelievo" : "Deposito";
        if (GUI_ClassificazioneMovimento.isFiat(id)) return nome + " FIAT";
        return campo5 != null && campo5.toUpperCase(Locale.ROOT).endsWith(" NFT") ? nome + " NFT" : nome;
    }

    /** La data nell'ordine italiano ({@code 12/03/2025 14:02:31}); un testo che non comincia con una data resta com'è. */
    static String DataItaliana(String data) {
        if (data == null || !data.matches("\\d{4}-\\d{2}-\\d{2}.*")) return data == null ? "" : data;
        return data.substring(8, 10) + "/" + data.substring(5, 7) + "/" + data.substring(0, 4) + data.substring(10);
    }

    /** Un wallet on-chain ({@code 0x… (ETH)}) con l'indirizzo accorciato al centro, un exchange com'è. */
    static String WalletCorto(String wallet) {
        if (wallet == null) return "";
        int spazio = wallet.indexOf(' ');
        String indirizzo = spazio < 0 ? wallet : wallet.substring(0, spazio);
        if (indirizzo.length() < 26 || !indirizzo.matches("[0-9A-Za-z]+")) return wallet;
        return indirizzo.substring(0, 6) + "…" + indirizzo.substring(indirizzo.length() - 4) + (spazio < 0 ? "" : wallet.substring(spazio));
    }

    /**
     * La classificazione ({@code [18]}) come la legge una persona: senza il codice davanti e senza la parentesi sull'effetto
     * fiscale. Il testo intero resta nel suggerimento.
     */
    static String Classificazione(String campo18) {
        if (campo18 == null) return "";
        String t = campo18.trim().replaceFirst("^[A-Z]{3} - ", "").replaceFirst("\\s*\\([^()]*\\)$", "").replaceFirst("\\s*etc\\.*$", "")
                .replaceAll(",(?=\\S)", ", ").trim();
        if (t.isEmpty()) return campo18.trim();
        if (t.equals(t.toUpperCase(Locale.ROOT))) t = t.charAt(0) + t.substring(1).toLowerCase(Locale.ROOT);
        return t;
    }

    /** Quantità con segno e moneta della gamba del movimento, per esempio {@code -0,25 BTC}. */
    static String Quantita(String[] v) {
        String qta = GUI_ClassificazioneMovimento.QtaGamba(v);
        String testo;
        try {
            testo = FormatoNumeri.Formatta(new BigDecimal(qta.trim()).stripTrailingZeros().toPlainString(), FormatoNumeri.Tipo.QUANTITA);
        } catch (NumberFormatException e) {
            testo = qta;
        }
        return testo + " " + GUI_ClassificazioneMovimento.MonetaGamba(v);
    }

    static final String SENZA_PREZZO = "senza prezzo";

    /**
     * Il valore in euro di una riga. Uno zero si dice «senza prezzo», tranne quando il movimento è segnato come prezzato
     * ({@code [32]} = SI): lì lo zero è stato confermato.
     */
    static String Valore(String valore, String prezzato) {
        BigDecimal v = Numero(valore);
        if (v.signum() == 0 && !"SI".equalsIgnoreCase(prezzato)) return SENZA_PREZZO;
        return Principale_GiacenzeaData_Maschera.Euro(v);
    }

    static BigDecimal Numero(String testo) {
        try {
            return new BigDecimal(testo.trim());
        } catch (NumberFormatException | NullPointerException e) {
            return BigDecimal.ZERO;
        }
    }

    /** Un movimento a quantità zero (di solito uno SCAM) o senza quantità: non è in elenco e non si conta. */
    private static boolean SenzaQuantita(String[] v) {
        return Numero(GUI_ClassificazioneMovimento.QtaGamba(v)).signum() == 0;
    }

    /** Quanto tempo passa da un movimento all'altro: {@code 7 minuti dopo}, {@code 2 ore e 5 minuti prima}, {@code nello stesso minuto}. */
    static String Distanza(String[] da, String[] a) {
        long minuti = (FunzioniDate.ConvertiDatainLongMinuto(a[1]) - FunzioniDate.ConvertiDatainLongMinuto(da[1])) / 60000;
        if (minuti == 0) return "nello stesso minuto";
        String verso = minuti < 0 ? " prima" : " dopo";
        long m = Math.abs(minuti);
        long giorni = m / 1440;
        if (giorni > 0) return Conta(giorni, "giorno", "giorni") + verso;
        long ore = m / 60, resto = m % 60;
        return (ore == 0 ? "" : Conta(ore, "ora", "ore") + (resto == 0 ? "" : " e ")) + (resto == 0 ? "" : Conta(resto, "minuto", "minuti")) + verso;
    }

    static String Conta(long n, String uno, String tanti) {
        return n + " " + (n == 1 ? uno : tanti);
    }

    /** Di quanto differisce il valore in euro dei due movimenti, vuoto se uno dei due non ha un valore. */
    static String Scarto(String[] da, String[] a) {
        BigDecimal x = Numero(da[15]).abs(), y = Numero(a[15]).abs();
        if (x.signum() == 0 || y.signum() == 0) return "";
        BigDecimal perCento = y.subtract(x).abs().multiply(BigDecimal.valueOf(100)).divide(x, 2, RoundingMode.HALF_UP);
        return perCento.signum() == 0 ? "stesso valore" : "scarto di valore " + perCento.toPlainString().replace('.', ',') + "%";
    }

    // ------------------------------------------------------------------------------------------------ conteggi

    /**
     * Quanti depositi e prelievi cripto sono già classificati e quanti no, per il wallet e il token scelti nei filtri. I FIAT non si
     * contano: senza classificazione sono completi, si classificano solo per collegare un giroconto.
     */
    static final class Conteggi {
        int classificati;
        int daClassificare;
        /** Somma dei valori dei movimenti da classificare, alla data di ognuno. */
        BigDecimal valore = BigDecimal.ZERO;

        void Aggiungi(String[] v) {
            if (GUI_ClassificazioneMovimento.isFiat(v[0]) || SenzaQuantita(v)) return;
            if (!v[18].isBlank()) {
                classificati++;
                return;
            }
            daClassificare++;
            valore = valore.add(Numero(v[15]).abs());
        }

        int totale() {
            return classificati + daClassificare;
        }

        String testoFatti() {
            return totale() == 0 ? "Nessun deposito o prelievo" : "Classificati " + classificati + " di " + totale();
        }

        String testoResto() {
            if (totale() == 0) return "";
            return daClassificare == 0 ? "Niente da classificare"
                    : daClassificare + " da classificare, per " + Principale_GiacenzeaData_Maschera.Euro(valore);
        }
    }

    /** I totali di più righe scelte insieme. */
    record Totali(int prelievi, int depositi, BigDecimal valore) {

        int quanti() {
            return prelievi + depositi;
        }
    }

    static Totali Totali(Collection<String[]> scelti) {
        int prelievi = 0;
        BigDecimal valore = BigDecimal.ZERO;
        for (String[] v : scelti) {
            if (Prelievo(v[0])) prelievi++;
            valore = valore.add(Numero(v[15]).abs());
        }
        return new Totali(prelievi, scelti.size() - prelievi, valore);
    }

    // ------------------------------------------------------------------------------------------------ altri movimenti

    /** I movimenti collegati a {@code v} dal campo {@code [20]}, senza quelli che l'archivio non ha più e senza {@code v}. */
    static List<String[]> Collegati(String[] v, Map<String, String[]> mappa) {
        List<String> id = new ArrayList<>();
        if (v[20] != null) {
            for (String x : v[20].split(",")) {
                if (!x.isBlank() && !x.trim().equals(v[0]) && !id.contains(x.trim())) id.add(x.trim());
            }
        }
        Collections.sort(id);
        List<String[]> l = new ArrayList<>();
        for (String x : id) {
            String[] altro = mappa.get(x);
            if (altro != null) l.add(altro);
        }
        return l;
    }

    /** Un movimento candidato con il suo istante, letto una volta sola. */
    private record Voce(long istante, String[] movimento) { }

    private static String Chiave(String categoria, String moneta) {
        return categoria + "|" + moneta;
    }

    /**
     * Le controparti probabili di ogni movimento da classificare: un movimento opposto, <b>anch'esso da classificare</b>, che la finestra
     * di classificazione proporrebbe e segnerebbe come più probabile per un trasferimento fra wallet. Le due regole sono le sue
     * ({@link GUI_ClassificazioneMovimento#CandidatoTrasferimento} e {@link GUI_ClassificazioneMovimento#ValutaCandidati}), qui c'è solo
     * l'indice per non rileggere tutto l'archivio a ogni riga. <b>È un'indicazione a video e non classifica niente.</b>
     *
     * @param movimenti l'archivio (una copia: gira fuori dal thread grafico)
     * @param daClassificare i movimenti di cui cercare la controparte
     * @param escursione escursione massima di quantità, la stessa salvata dalla finestra
     * @param superato vero quando è partito un calcolo più recente
     * @return ID del movimento → ID delle controparti, solo per chi ne ha almeno una; {@code null} se il calcolo è superato
     */
    static Map<String, List<String>> Controparti(Collection<String[]> movimenti, Collection<String[]> daClassificare,
            BigDecimal escursione, BooleanSupplier superato) {
        Map<String, List<Voce>> indice = new HashMap<>();
        for (String[] v : movimenti) {
            String[] id = v[0].split("_");
            if (id.length < 5 || !v[18].isBlank()) continue;
            String categoria = id[4].trim().toUpperCase(Locale.ROOT);
            //una quantità a zero o illeggibile non ha controparte: la regola qui sotto la leggerebbe come numero e fermerebbe la ricerca
            if (!categoria.matches("[DP][CF]") || SenzaQuantita(v)) continue;
            indice.computeIfAbsent(Chiave(categoria, GUI_ClassificazioneMovimento.MonetaGamba(v)), k -> new ArrayList<>())
                    .add(new Voce(FunzioniDate.ConvertiDatainLongMinuto(v[1]), v));
        }
        for (List<Voce> l : indice.values()) l.sort(Comparator.comparingLong(Voce::istante));

        Map<String, List<String>> esito = new LinkedHashMap<>();
        for (String[] a : daClassificare) {
            if (superato.getAsBoolean()) return null;
            if (SenzaQuantita(a)) continue;
            String opposta = (Prelievo(a[0]) ? "D" : "P") + (GUI_ClassificazioneMovimento.isFiat(a[0]) ? "F" : "C");
            List<Voce> voci = indice.get(Chiave(opposta, GUI_ClassificazioneMovimento.MonetaGamba(a)));
            if (voci == null) continue;
            long istante = FunzioniDate.ConvertiDatainLongMinuto(a[1]);
            List<String[]> candidati = new ArrayList<>();
            for (int i = Primo(voci, istante - GUI_ClassificazioneMovimento.FINESTRA_TRASFERIMENTO_MS); i < voci.size()
                    && voci.get(i).istante() < istante + GUI_ClassificazioneMovimento.FINESTRA_TRASFERIMENTO_MS; i++) {
                String[] v = voci.get(i).movimento();
                if (GUI_ClassificazioneMovimento.CandidatoTrasferimento(a, v, escursione)) candidati.add(v);
            }
            if (candidati.isEmpty()) continue;
            var probabili = GUI_ClassificazioneMovimento.ValutaCandidati(a, candidati, true,
                    GUI_ClassificazioneMovimento.FINESTRA_TRASFERIMENTO_MS).probabili();
            List<String> trovate = new ArrayList<>();
            for (String[] v : candidati) {
                if (probabili.contains(v[0])) trovate.add(v[0]);
            }
            if (!trovate.isEmpty()) esito.put(a[0], trovate);
        }
        return esito;
    }

    /** L'indice della prima voce dopo {@code istante} (escluso), in una lista ordinata. */
    private static int Primo(List<Voce> voci, long istante) {
        int basso = 0, alto = voci.size();
        while (basso < alto) {
            int meta = (basso + alto) >>> 1;
            if (voci.get(meta).istante() <= istante) basso = meta + 1;
            else alto = meta;
        }
        return basso;
    }
}
