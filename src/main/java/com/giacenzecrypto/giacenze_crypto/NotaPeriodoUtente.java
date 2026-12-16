package com.giacenzecrypto.giacenze_crypto;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Ricorda quale nota di un periodo FIAT predefinito è stata <b>scritta dall'utente</b>.
 *
 * <p>Il prospetto DSU stampa la nota di un periodo solo se è dell'utente: per un periodo seminato dal programma stampa il
 * campo {@code noteDsu} di {@code RW_Predefiniti.json}, mai la nota di lavoro (dubbi, date da verificare). Confrontare la
 * nota con quella <i>attuale</i> del JSON non basta: il JSON cambia fra una versione e l'altra, e una riga salvata
 * dall'utente (origine UTENTE) tiene la nota seminata con il testo di allora, che poi sembrerebbe scritta a mano.
 * Per questo una nota vale come dell'utente solo se il dialogo del periodo l'ha segnata come cambiata a mano:
 * nelle opzioni personali resta l'impronta del testo, per chiave del periodo predefinito. Senza segno la nota è del
 * programma, anche per le righe salvate prima di questa regola.
 */
final class NotaPeriodoUtente {

    private static final String PREFISSO_OPZIONE = "RW_NotaPeriodoUtente|";

    private NotaPeriodoUtente() {
    }

    /** Segna come scritta dall'utente la nota di quel periodo predefinito. Chiave o nota vuote: toglie il segno. */
    static void Segna(String chiavePredefinita, String nota) {
        String chiave = chiavePredefinita == null ? "" : chiavePredefinita.trim();
        if (chiave.isEmpty()) {
            return;
        }
        String testo = nota == null ? "" : nota.trim();
        DatabaseH2.Pers_Opzioni_Scrivi(PREFISSO_OPZIONE + chiave, testo.isEmpty() ? "" : Impronta(testo));
    }

    /** {@code true} se quella nota, per quel periodo predefinito, è stata segnata come scritta dall'utente. */
    static boolean Scritta(String chiavePredefinita, String nota) {
        String chiave = chiavePredefinita == null ? "" : chiavePredefinita.trim();
        String testo = nota == null ? "" : nota.trim();
        if (chiave.isEmpty() || testo.isEmpty()) {
            return false;
        }
        String segno = DatabaseH2.Pers_Opzioni_Leggi(PREFISSO_OPZIONE + chiave);
        return segno != null && segno.equals(Impronta(testo));
    }

    static String Impronta(String testo) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(testo.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : h) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
