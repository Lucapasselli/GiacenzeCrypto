package com.giacenzecrypto.giacenze_crypto;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * I movimenti nei due file CSV di Tatax, nel formato di prima del 2026: uno per exchange e wallet, uno per la DeFi (27/12/2026, prima stava in {@code Principale}). Senza Swing, senza rete e senza
 * toccare i movimenti.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>I secondi si leggono con {@link FunzioniDate#DataOraAlSecondo(String[])}: le rettifiche di giacenza di una volta hanno {@code 99} o {@code 60}, e fermavano l'esportazione a metà senza
 * dirlo (B67).</li>
 * <li>Se un token è SCAM lo dice il nome intero, non quello tagliato alla parentesi (B69).</li>
 * <li>Un file che c'è già non si tocca finché quello nuovo non è scritto per intero.</li>
 * </ul>
 */
final class EsportaTatax {

    static final String INTESTAZIONE = "\"Symbol\",\"TokenAddress\",\"TimeStamp\",\"MovementType\",\"Quantity\",\"Countervalue\",\"SymbolCountervalue\",\"UserCountervalue\","
            + "\"UserSymbolCountervalue\",\"SourceCountervalue\",\"SourceSymbolCountervalue\"";

    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private EsportaTatax() {
    }

    /** Le voci che entrano nei file. */
    enum Genere {
        SCAMBI("Acquisti, vendite e scambi"),
        DEPOSITI("Depositi"),
        PRELIEVI("Prelievi"),
        PREMI("Premi"),
        COMMISSIONI("Commissioni");

        final String nome;

        Genere(String nome) {
            this.nome = nome;
        }
    }

    /** I movimenti che restano fuori, con il motivo. */
    enum Fuori {
        SCAM("Token SCAM", "Depositi e prelievi dei token segnati come SCAM."),
        INTERNI("Trasferimenti interni", "Fra due parti dello stesso wallet non entra e non esce niente."),
        CONTRATTI("Contratti derivati", "Sono contratti e non monete: uscirebbero come depositi di una moneta che non esiste."),
        ALTRO("Tipi non previsti", "Il formato non ha un nome per questi movimenti.");

        final String nome, perche;

        Fuori(String nome, String perche) {
            this.nome = nome;
            this.perche = perche;
        }
    }

    /** Quanti movimenti di una voce, e quante righe fanno in ognuno dei due file. */
    record Conto(int movimenti, int righe, int righeDefi) {
        Conto Piu(int r, boolean defi) {
            return new Conto(movimenti + 1, righe + (defi ? 0 : r), righeDefi + (defi ? r : 0));
        }
    }

    /**
     * @param righe    il file degli exchange e dei wallet, senza intestazione
     * @param defi     il file della DeFi, senza intestazione
     * @param prezzate quanti dei movimenti che entrano hanno un prezzo
     */
    record Esito(List<String> righe, List<String> defi, Map<Genere, Conto> dentro, Map<Fuori, Integer> fuori, int prezzate) {
        int Movimenti() {
            return dentro.values().stream().mapToInt(Conto::movimenti).sum();
        }
    }

    /** @param movimenti quelli scelti, nell'ordine in cui vanno scritti */
    static Esito Costruisci(Collection<String[]> movimenti, boolean prezzi) {
        List<String> righe = new ArrayList<>(), defi = new ArrayList<>();
        Map<Genere, Conto> dentro = new EnumMap<>(Genere.class);
        for (Genere g : Genere.values()) dentro.put(g, new Conto(0, 0, 0));
        Map<Fuori, Integer> fuori = new EnumMap<>(Fuori.class);
        int prezzate = 0;
        for (String[] v : movimenti) {
            Fuori no = Escluso(v);
            if (no != null) {
                fuori.merge(no, 1, Integer::sum);
                continue;
            }
            boolean suDefi = Defi(v[4]), prezzato = Prezzato(v);
            Genere g = GenereDi(v);
            List<String> dove = suDefi ? defi : righe;
            String prezzo = prezzi && prezzato ? v[15] : "", moneta = prezzi && prezzato ? "EUR" : "", quando = Quando(v);
            int prima = dove.size();
            if (g == Genere.SCAMBI) {
                dove.add(Riga(v[8], v[26], quando, "DEBIT", v[10], prezzo, moneta));
                dove.add(Riga(v[11], v[28], quando, "CREDIT", v[13], prezzo, moneta));
            } else {
                boolean entra = g == Genere.DEPOSITI || g == Genere.PREMI;
                dove.add(Riga(v[entra ? 11 : 8], v[entra ? 28 : 26], quando, Tipo(g, v), v[entra ? 13 : 10], prezzo, moneta));
            }
            dentro.put(g, dentro.get(g).Piu(dove.size() - prima, suDefi));
            if (prezzato) prezzate++;
        }
        return new Esito(righe, defi, dentro, fuori, prezzate);
    }

    /** La categoria è il quinto pezzo dell'ID, come nel motore. */
    private static String Categoria(String[] v) {
        String[] id = v[0].split("_");
        return id.length > 4 ? id[4] : "";
    }

    /** @return {@code null} se il movimento entra in uno dei due file */
    static Fuori Escluso(String[] v) {
        if (Derivati.IsTokenContratto(v[8]) || Derivati.IsTokenContratto(v[11])) return Fuori.CONTRATTI;
        String c = Categoria(v);
        if (c.equals("TI")) return Fuori.INTERNI;
        Genere g = GenereDi(v);
        if (g == null) return Fuori.ALTRO;
        return g != Genere.SCAMBI && Funzioni.isSCAM(g == Genere.DEPOSITI || g == Genere.PREMI ? v[11] : v[8]) ? Fuori.SCAM : null;
    }

    private static Genere GenereDi(String[] v) {
        return switch (Categoria(v)) {
            case "VC", "SC", "AC" -> Genere.SCAMBI;
            case "CM" -> Genere.COMMISSIONI;
            case "DC", "DF" -> v[18].contains("DAI") ? Genere.PREMI : Genere.DEPOSITI;
            //un premio che esce, per esempio uno storno, è un prelievo
            case "RW" -> !v[13].isBlank() ? Genere.PREMI : MovimentiCrypto.IsCampo5Commissione(v[5]) ? Genere.COMMISSIONI : Genere.PRELIEVI;
            case "PC", "PF" -> MovimentiCrypto.IsCampo5Commissione(v[5]) ? Genere.COMMISSIONI : Genere.PRELIEVI;
            default -> null;
        };
    }

    private static String Tipo(Genere g, String[] v) {
        return switch (g) {
            case DEPOSITI -> "DEPOSIT";
            case PRELIEVI -> "WITHDRAWAL";
            case COMMISSIONI -> Funzioni.TrovaReteDaIMovimento(v) != null ? "BLOCKCHAIN_FEE" : "EXCHANGE_FEE";
            case PREMI -> v[5].equalsIgnoreCase("CASHBACK") ? "CASHBACK" : v[5].equalsIgnoreCase("STAKING REWARDS") ? "STAKING" : v[5].equalsIgnoreCase("AIRDROP") ? "AIRDROP" : "EARN";
            case SCAMBI -> throw new IllegalArgumentException("uno scambio ha due righe");
        };
    }

    private static boolean Defi(String parte) {
        String p = parte == null ? "" : parte.trim();
        return p.equalsIgnoreCase("Piattaforma/defi") || p.equalsIgnoreCase("Piattaforma di scambio");
    }

    /** Come {@code Prezzi.isMovimentoPrezzato}, ma senza cercare un prezzo che non c'è e senza scrivere nel movimento. */
    static boolean Prezzato(String[] v) {
        return "SI".equalsIgnoreCase(v[32]) || !"0.00".equals(v[15]) || Funzioni.isSCAM(v[8]) || Funzioni.isSCAM(v[11]);
    }

    /** Il momento del movimento in UTC. Senza secondi attendibili si scrivono a zero. */
    static String Quando(String[] v) {
        String t = FunzioniDate.DataOraAlSecondo(v);
        return LocalDateTime.parse(t.length() == 16 ? t + ":00" : t, FORMATO).atZone(ZoneId.of("Europe/Rome")).withZoneSameInstant(ZoneOffset.UTC).format(FORMATO);
    }

    private static String Riga(String moneta, String address, String quando, String tipo, String quantita, String prezzo, String monetaPrezzo) {
        String[] pezzi = {moneta.split("\\(")[0].trim(), address, quando, tipo, quantita, "", "", "", "", prezzo, monetaPrezzo};
        StringBuilder s = new StringBuilder();
        for (String p : pezzi) s.append(s.isEmpty() ? "\"" : ",\"").append(p == null ? "" : p.replace("\"", "\"\"")).append('"');
        return s.toString();
    }

    // ------------------------------------------------------------------------------------------------ i file

    /** I due file che nascono da un nome scelto dall'utente, con o senza {@code .csv} in fondo. */
    static File[] File(File scelto) {
        String n = scelto.getName();
        if (n.toLowerCase(java.util.Locale.ROOT).endsWith(".csv")) n = n.substring(0, n.length() - 4);
        if (n.isBlank()) n = "tatax";
        return new File[] {new File(scelto.getParentFile(), n + ".csv"), new File(scelto.getParentFile(), n + "_DEFI.csv")};
    }

    /** Scrive tutti e due i file, o nessuno se il primo non riesce. */
    static void Scrivi(Esito e, File[] dove) throws IOException {
        Path[] pronti = new Path[2];
        try {
            for (int i = 0; i < 2; i++) {
                //non createTempFile: il file resterebbe leggibile solo da chi l'ha creato
                pronti[i] = dove[i].getAbsoluteFile().getParentFile().toPath().resolve(".tatax-" + System.nanoTime() + ".tmp");
                List<String> l = new ArrayList<>(List.of(INTESTAZIONE));
                l.addAll(i == 0 ? e.righe() : e.defi());
                Files.write(pronti[i], String.join("\n", l).concat("\n").getBytes(StandardCharsets.UTF_8));
            }
            for (int i = 0; i < 2; i++) Files.move(pronti[i], dove[i].toPath(), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            for (Path p : pronti) if (p != null) Files.deleteIfExists(p);
        }
    }
}
