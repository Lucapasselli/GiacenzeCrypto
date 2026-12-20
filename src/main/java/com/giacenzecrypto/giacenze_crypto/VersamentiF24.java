package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * I versamenti con il modello F24 e gli importi dichiarati scritti dall'utente nella scheda «Versamenti» di Dichiarazioni
 * ({@link Principale_Versamenti}), in {@code personale.mv.db}. Sono dati dell'utente: stanno nel backup, nel gruppo dei movimenti
 * insieme al registro dei documenti, perché la quietanza è un documento di {@link DocumentiFonte} e il suo id non deve restare
 * appeso. Fuori dall'elenco di ciò che copia un nuovo profilo.
 */
public final class VersamentiF24 {

    private VersamentiF24() {
    }

    /** Tipo di documento della quietanza di un versamento, nel registro dei documenti. */
    public static final String TIPO_QUIETANZA = "QUIETANZA";
    /** Chiave dell'importo del rigo RT90 nella tabella dei valori dichiarati. */
    public static final String CHIAVE_RT90 = "RT90";
    /** Chiave dell'eccedenza d'imposta sostitutiva della dichiarazione precedente (rigo RT45), scritta dall'utente. */
    public static final String CHIAVE_RT45 = "RT45";
    /** RW8 colonna 2 (eccedenza della dichiarazione precedente) e colonna 3 (eccedenza compensata con il modello F24), scritte dall'utente. */
    public static final String CHIAVE_RW8_COL2 = "RW8_COL2", CHIAVE_RW8_COL3 = "RW8_COL3";
    /**
     * Quanto del credito d'imposta di un anno è stato chiesto a rimborso nel rigo RX21 colonna 4 della dichiarazione di quell'anno. Non si
     * riporta nell'RT112 colonna 1 dell'anno dopo, che accoglie solo la colonna 5. Zero è una risposta («niente a rimborso»), l'assenza
     * del valore vuol dire che non è stata data.
     */
    public static final String CHIAVE_RX21_COL4 = "RX21_COL4";

    /** Come {@link #CHIAVE_RX21_COL4} per il credito del bollo (RW8 colonna 6): la parte chiesta a rimborso nel rigo RX27 colonna 4. */
    public static final String CHIAVE_RX27_COL4 = "RX27_COL4";

    /**
     * I dati dei redditi finanziari (sezione II-B del quadro RT, {@link Principale_RedditiFinanziari}) scritti dall'utente per l'anno:
     * RT74, l'imposta da versare con il codice tributo 1100, e l'RT111 colonna 1 (eccedenza riportata dalla dichiarazione precedente, RX20
     * colonna 5) e colonna 2 (parte compensata con il modello F24).
     */
    public static final String CHIAVE_RT74 = "RT74", CHIAVE_RT111_COL1 = "RT111_COL1", CHIAVE_RT111_COL2 = "RT111_COL2";

    static void CreaTabelle(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS VERSAMENTI_F24 ("
                    + "Id INT AUTO_INCREMENT PRIMARY KEY, Codice VARCHAR(8), AnnoRiferimento INT, Data VARCHAR(10), "
                    + "Importo VARCHAR(40), Nota VARCHAR(400), Documento INT DEFAULT 0)");
            st.execute("CREATE TABLE IF NOT EXISTS VERSAMENTI_DICHIARATO ("
                    + "Chiave VARCHAR(20), Anno INT, Valore VARCHAR(40), PRIMARY KEY (Chiave, Anno))");
        }
    }

    /** @return tutti i versamenti, dal più vecchio; vuoto se il database non è aperto */
    public static List<Principale_Versamenti.Versamento> Leggi() {
        List<Principale_Versamenti.Versamento> out = new ArrayList<>();
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null) return out;
        try (Statement st = c.createStatement();
                ResultSet rs = st.executeQuery("SELECT Id, Codice, AnnoRiferimento, Data, Importo, Nota, Documento "
                        + "FROM VERSAMENTI_F24 ORDER BY Data, Id")) {
            while (rs.next()) {
                try {
                    out.add(new Principale_Versamenti.Versamento(rs.getInt(1), rs.getString(2), rs.getInt(3),
                            LocalDate.parse(rs.getString(4)), new BigDecimal(rs.getString(5)),
                            rs.getString(6) == null ? "" : rs.getString(6), rs.getInt(7)));
                } catch (DateTimeParseException | NumberFormatException | NullPointerException e) {
                    // riga illeggibile: come se non ci fosse
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return out;
    }

    /** @return l'id assegnato, {@code -1} se la scrittura non è riuscita */
    public static int Aggiungi(String codice, int annoRiferimento, LocalDate data, BigDecimal importo, String nota, int documento) {
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null) return -1;
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO VERSAMENTI_F24 (Codice, AnnoRiferimento, Data, Importo, Nota, Documento) "
                + "VALUES (?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            Imposta(ps, codice, annoRiferimento, data, importo, nota, documento);
            ps.executeUpdate();
            try (ResultSet k = ps.getGeneratedKeys()) {
                return k.next() ? k.getInt(1) : -1;
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            return -1;
        }
    }

    /** @return {@code false} se la scrittura non è riuscita */
    public static boolean Modifica(int id, String codice, int annoRiferimento, LocalDate data, BigDecimal importo, String nota,
            int documento) {
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null) return false;
        try (PreparedStatement ps = c.prepareStatement("UPDATE VERSAMENTI_F24 SET Codice = ?, AnnoRiferimento = ?, Data = ?, "
                + "Importo = ?, Nota = ?, Documento = ? WHERE Id = ?")) {
            Imposta(ps, codice, annoRiferimento, data, importo, nota, documento);
            ps.setInt(7, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }

    private static void Imposta(PreparedStatement ps, String codice, int annoRiferimento, LocalDate data, BigDecimal importo,
            String nota, int documento) throws SQLException {
        ps.setString(1, codice);
        ps.setInt(2, annoRiferimento);
        ps.setString(3, data.toString());
        ps.setString(4, importo.toPlainString());
        ps.setString(5, nota == null ? "" : nota.length() > 400 ? nota.substring(0, 400) : nota);
        ps.setInt(6, documento);
    }

    /** @return {@code false} se la scrittura non è riuscita. Il documento della quietanza resta nel registro. */
    public static boolean Elimina(int id) {
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null) return false;
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM VERSAMENTI_F24 WHERE Id = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }

    /** @return l'importo dichiarato di un anno, {@code null} se non è stato scritto */
    public static BigDecimal LeggiDichiarato(String chiave, int anno) {
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null) return null;
        try (PreparedStatement ps = c.prepareStatement("SELECT Valore FROM VERSAMENTI_DICHIARATO WHERE Chiave = ? AND Anno = ?")) {
            ps.setString(1, chiave);
            ps.setInt(2, anno);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Principale_Versamenti.Numero(rs.getString(1)) : null;
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            return null;
        }
    }

    /**
     * Scrive l'importo dichiarato di un anno, {@code null} lo cancella.
     *
     * @return {@code false} se la scrittura non è riuscita
     */
    public static boolean ScriviDichiarato(String chiave, int anno, BigDecimal valore) {
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null) return false;
        String sql = valore == null ? "DELETE FROM VERSAMENTI_DICHIARATO WHERE Chiave = ? AND Anno = ?"
                : "MERGE INTO VERSAMENTI_DICHIARATO (Chiave, Anno, Valore) KEY (Chiave, Anno) VALUES (?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, chiave);
            ps.setInt(2, anno);
            if (valore != null) ps.setString(3, valore.toPlainString());
            ps.executeUpdate();
            return true;
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }
}
