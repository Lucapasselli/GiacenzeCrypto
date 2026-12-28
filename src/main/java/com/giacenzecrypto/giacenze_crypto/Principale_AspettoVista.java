package com.giacenzecrypto.giacenze_crypto;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Che cosa mostra la pagina <i>Aspetto e programma</i> di Opzioni (27/12/2026): i temi, la grandezza dei caratteri, gli aggiornamenti e il log. Senza Swing. */
final class Principale_AspettoVista {

    private Principale_AspettoVista() {
    }

    static final String OPZIONE_TEMA = "Tema", OPZIONE_CARATTERI = "Caratteri";

    // ------------------------------------------------------------------------------------------------ tema

    /** @param colori sfondo, menu, riquadri, testo, voce scelta e riga alternata del disegno */
    record Tema(String nome, String spiega, int... colori) {
    }

    static final List<Tema> TEMI = List.of(
            new Tema("Chiaro", "Sfondo chiaro, menu bianco", 0xF2F2F2, 0xFFFFFF, 0xFFFFFF, 0x9A9A9A, 0x1F6FC4, 0xF4F4F4),
            new Tema("Scuro", "Sfondo scuro", 0x1E1E1E, 0x262626, 0x2B2B2B, 0x9C9C9C, 0x4C93E0, 0x333333),
            new Tema(FlatTemaBluLaf.NOME_TEMA, "Sfondo chiaro, menu blu", 0xEEF2F8, 0x14284B, 0xFFFFFF, 0x8893A6, 0x2F7DE1, 0xF1F5FB));

    /** Il tema del prossimo avvio. */
    static String TemaScelto() {
        String t = DatabaseH2.Opzioni_Leggi(OPZIONE_TEMA);
        return TEMI.stream().map(Tema::nome).filter(n -> n.equalsIgnoreCase(t)).findFirst().orElse(TEMI.get(0).nome());
    }

    // ------------------------------------------------------------------------------------------------ caratteri

    /** Il corpo di sempre. */
    static final int NORMALI = 12;

    record Grandezza(String nome, int corpo) {
    }

    static final List<Grandezza> CARATTERI = List.of(new Grandezza("Piccoli", 11), new Grandezza("Normali", NORMALI), new Grandezza("Grandi", 14), new Grandezza("Molto grandi", 16));

    /** Il corpo del prossimo avvio. Un valore che non è fra quelli proposti vale come quello normale. */
    static int CaratteriScelti() {
        String v = DatabaseH2.connection == null ? null : DatabaseH2.Opzioni_Leggi(OPZIONE_CARATTERI);
        for (Grandezza g : CARATTERI) if (String.valueOf(g.corpo()).equals(v)) return g.corpo();
        return NORMALI;
    }

    // ------------------------------------------------------------------------------------------------ aggiornamenti

    /** Che cosa dire sotto la versione. */
    static String Aggiornamento(Aggiornamenti.Risultato r, long quando, LocalDate oggi) {
        if (!Aggiornamenti.Abilitati()) return "Gli aggiornamenti arrivano dal Microsoft Store";
        String ora = quando == 0 ? "" : ", controllato " + Quando(quando, oggi);
        if (r == null) return "Non ancora controllato in questa sessione";
        return switch (r.Stato()) {
            case DISPONIBILE -> "È uscita la " + r.Rilascio().Versione() + (r.Rilascio().Beta() ? ", una beta" : "");
            case AGGIORNATO -> "È l'ultima" + ora;
            case SCONOSCIUTO -> "Il controllo non è riuscito" + (quando == 0 ? "" : " " + Quando(quando, oggi));
        };
    }

    static String Quando(long millis, LocalDate oggi) {
        LocalDateTime t = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis), java.time.ZoneId.systemDefault());
        String ora = t.format(DateTimeFormatter.ofPattern("HH:mm"));
        return t.toLocalDate().equals(oggi) ? "oggi alle " + ora : "il " + FunzioniDate.DataItaliana(t.toLocalDate().toString()) + " alle " + ora;
    }

    // ------------------------------------------------------------------------------------------------ log

    /** Quanto occupa il log di questo profilo, con i file di scorta. */
    static long PesoLog(File cartella) {
        File[] f = cartella.listFiles(x -> x.isFile() && x.getName().startsWith("GiacenzeCrypto.log"));
        long n = 0;
        if (f != null) for (File x : f) n += x.length();
        return n;
    }
}
