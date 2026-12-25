package com.giacenzecrypto.giacenze_crypto;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Fino a quando sono stati letti i wallet che il programma scarica da solo (API degli exchange e blockchain), e quali l'utente ha segnato con
 * «Non aspetto altri movimenti» (25/12/2026, scheda <i>Situazione Import Crypto</i>). Tabella {@code SITUAZIONE_IMPORT} del database personale.
 * <b>Informativa</b>: nessun calcolo la legge.
 *
 * <p>Uno scarico che non trova niente butta via il suo documento ({@link DocumentiFonte#ChiudiRegistrazione}) e non lascerebbe traccia: un
 * wallet fermo da mesi ma controllato ieri sembrerebbe da controllare. Regole da non rompere:</p>
 * <ul>
 * <li>Si registra solo una lettura <b>arrivata in fondo</b>: chi non sa dirlo (errore, interruzione, tetto di pagine, storico oltre il limite
 * dell'API) non chiama {@link #Registra}.</li>
 * <li>La registrazione è <b>provvisoria finché i movimenti non sono salvati</b>, come le code di {@link MovimentiStorico} e
 * {@link DocumentiFonte}: dopo un <i>Annulla</i> i movimenti letti non ci sono più, e dire «letto fino a ieri» sarebbe falso.</li>
 * <li>Con la lettura si conserva l'ultimo movimento che il wallet aveva: se poi l'utente cancella i movimenti più recenti la lettura non vale
 * più ({@link Lettura#Vale}).</li>
 * </ul>
 */
final class ScarichiWallet {

    private static final ZoneId ROMA = ZoneId.of("Europe/Rome");

    private ScarichiWallet() {
    }

    /**
     * @param quando l'inizio dello scarico, millisecondi epoch: quello che è successo mentre leggeva può non esserci
     * @param ultimo data e ora ({@code yyyyMMddHHmmss}) dell'ultimo movimento che il wallet aveva quando la lettura è stata salvata
     */
    record Lettura(long quando, String ultimo) {

        LocalDate Giorno() {
            return Instant.ofEpochMilli(quando).atZone(ROMA).toLocalDate();
        }

        /** @param ultimoInArchivio l'ultimo movimento che il wallet ha adesso, stessa forma */
        boolean Vale(String ultimoInArchivio) {
            return ultimoInArchivio.compareTo(ultimo) >= 0;
        }
    }

    /** Letture in attesa del salvataggio dei movimenti: wallet, inizio dello scarico. */
    private static final Map<String, Long> InAttesa = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    /**
     * Ricorda che questi wallet sono stati letti fino in fondo. Con movimenti da salvare aspetta il <i>Salva</i>.
     *
     * @param wallet come sta nel campo {@code [3]} dei movimenti: {@code OKX}, {@code 0x… (ARB)}
     * @param inizio quando è cominciato lo scarico, millisecondi epoch
     * @param aggiunti quanti movimenti ha aggiunto tutto lo scarico
     */
    static synchronized void Registra(Collection<String> wallet, long inizio, int aggiunti) {
        for (String w : wallet) if (w != null && !w.isBlank()) InAttesa.merge(w.trim(), inizio, Math::max);
        //Se non c'è niente da salvare il pulsante Salva resta spento: si scrive adesso
        if (aggiunti == 0 && !Principale.TransazioniCrypto_DaSalvare && !Principale.TabellaCryptodaAggiornare) SalvaBuffer(Principale.MappaCryptoWallet);
    }

    /** Rende definitive le letture in attesa. Lo chiama {@code Importazioni.Scrivi_Movimenti_Crypto} a file scritto. */
    static synchronized void SalvaBuffer(Map<String, String[]> movimenti) {
        if (InAttesa.isEmpty() || DatabaseH2.connectionPersonale == null) return;
        Map<String, String> ultimi = new HashMap<>();
        for (String[] v : movimenti.values()) {
            String w = v[3].trim().toLowerCase();
            ultimi.merge(w, Istante(v), (a, b) -> a.compareTo(b) >= 0 ? a : b);
        }
        for (Map.Entry<String, Long> e : InAttesa.entrySet()) {
            try (PreparedStatement ps = DatabaseH2.connectionPersonale.prepareStatement(
                    "MERGE INTO SITUAZIONE_IMPORT (Wallet, LettoIl, UltimoMovimento) KEY (Wallet) VALUES (?, ?, ?)")) {
                ps.setString(1, Chiave(e.getKey()));
                ps.setLong(2, e.getValue());
                ps.setString(3, ultimi.getOrDefault(e.getKey().toLowerCase(), ""));
                ps.executeUpdate();
            } catch (SQLException ex) {
                LoggerGC.ScriviErrore(ex);
            }
        }
        InAttesa.clear();
    }

    /** Dopo un <i>Annulla</i>: i movimenti letti non ci sono più. */
    static synchronized void ScartaBuffer() {
        InAttesa.clear();
    }

    /** Data e ora del movimento al secondo, {@code yyyyMMddHHmmss}: dall'ID, o dalla data se l'ID non ne ha una. */
    static String Istante(String[] v) {
        String id = v[0].startsWith("~") ? v[0].substring(1) : v[0];
        int fine = id.indexOf('_');
        String cifre = fine < 0 ? id : id.substring(0, fine);
        if (cifre.length() == 14 && cifre.chars().allMatch(Character::isDigit)) return cifre;
        return (v[1].replaceAll("\\D", "") + "00000000000000").substring(0, 14);
    }

    /** La chiave primaria distingue le maiuscole, i nomi dei wallet no. */
    private static String Chiave(String wallet) {
        for (String k : Leggi().keySet()) if (k.equalsIgnoreCase(wallet)) return k;
        for (String k : NonAspettati()) if (k.equalsIgnoreCase(wallet)) return k;
        return wallet;
    }

    /** @return le letture salvate, dal nome del wallet (maiuscole e minuscole indifferenti) */
    static Map<String, Lettura> Leggi() {
        Map<String, Lettura> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (DatabaseH2.connectionPersonale == null) return m;
        try (PreparedStatement ps = DatabaseH2.connectionPersonale.prepareStatement("SELECT Wallet, LettoIl, UltimoMovimento FROM SITUAZIONE_IMPORT WHERE LettoIl IS NOT NULL");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) m.put(rs.getString(1), new Lettura(rs.getLong(2), rs.getString(3) == null ? "" : rs.getString(3)));
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return m;
    }

    /** @return i wallet segnati con «Non aspetto altri movimenti» */
    static Set<String> NonAspettati() {
        Set<String> s = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if (DatabaseH2.connectionPersonale == null) return s;
        try (PreparedStatement ps = DatabaseH2.connectionPersonale.prepareStatement("SELECT Wallet FROM SITUAZIONE_IMPORT WHERE NonAspetto = 'SI'");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) s.add(rs.getString(1));
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return s;
    }

    /** Segna un wallet, o toglie il segno. Scrive subito: non riguarda i movimenti. */
    static void ImpostaNonAspettato(String wallet, boolean si) {
        if (DatabaseH2.connectionPersonale == null) return;
        try (PreparedStatement ps = DatabaseH2.connectionPersonale.prepareStatement("MERGE INTO SITUAZIONE_IMPORT (Wallet, NonAspetto) KEY (Wallet) VALUES (?, ?)")) {
            ps.setString(1, Chiave(wallet));
            ps.setString(2, si ? "SI" : "NO");
            ps.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }
}
