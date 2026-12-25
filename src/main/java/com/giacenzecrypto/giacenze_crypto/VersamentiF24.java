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
     * L'utente ha detto che gli acconti del bollo scritti in questa scheda per l'anno (1728 e 1729) sono tutti quelli versati, anche nessuno:
     * RW8 colonna 4 è la loro somma. Il valore è sempre 1, l'assenza vuol dire che la risposta non è stata data. Un acconto scritto dopo
     * entra comunque nella somma.
     */
    public static final String CHIAVE_RW8_ACCONTI = "RW8_ACCONTI";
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

    /**
     * RT112 colonna 2: la parte del credito dell'anno prima (RT112 colonna 1, chiave {@link #CHIAVE_RT45}) già compensata con il modello
     * F24. La colonna c'è solo nel modulo dell'anno d'imposta 2024 ({@link Principale_Riporti#HaRt112Colonna2}).
     */
    public static final String CHIAVE_RT112_COL2 = "RT112_COL2";

    /**
     * Il modello che l'utente presenta per l'anno: 1 il 730, 2 i Redditi PF. Decide solo quali PDF mostrare
     * ({@link Principale_DichiarazioneAnno#Modello}), nessun calcolo lo legge.
     */
    public static final String CHIAVE_MODELLO = "MODELLO";

    static void CreaTabelle(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS VERSAMENTI_F24 ("
                    + "Id INT AUTO_INCREMENT PRIMARY KEY, Codice VARCHAR(8), AnnoRiferimento INT, Data VARCHAR(10), "
                    + "Importo VARCHAR(40), Nota VARCHAR(400), Documento INT DEFAULT 0, Maggiorazione VARCHAR(40))");
            //La maggiorazione dello 0,40% compresa nell'importo è arrivata dopo la prima versione della tabella: vuota vuol dire zero
            st.execute("ALTER TABLE VERSAMENTI_F24 ADD COLUMN IF NOT EXISTS Maggiorazione VARCHAR(40)");
            st.execute("CREATE TABLE IF NOT EXISTS VERSAMENTI_DICHIARATO ("
                    + "Chiave VARCHAR(20), Anno INT, Valore VARCHAR(40), PRIMARY KEY (Chiave, Anno))");
        }
    }

    /**
     * Porta il contatore degli id di una tabella oltre l'id più alto che contiene. Il ripristino di un backup scrive le righe con il loro
     * id e il contatore di H2 non se ne accorge: senza questo, le prime scritture dopo un ripristino fallivano per chiave doppia. Si
     * chiama prima di ogni inserimento, perché un ripristino si può fare anche a programma aperto. Il contatore non torna mai
     * indietro: un id già usato e cancellato non si riusa, o un ripristino che unisce le righe per id sovrascriverebbe una riga nuova.
     *
     * <p>{@code ALTER TABLE} chiude la transazione aperta: va chiamata prima di cominciarne una.
     *
     * @param tabella il nome della tabella, con la colonna {@code Id} a contatore
     */
    static void AllineaContatore(Connection c, String tabella) throws SQLException {
        long prossimo, massimo;
        try (Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT IDENTITY_BASE FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = '" + tabella
                    + "' AND COLUMN_NAME = 'ID'")) {
                if (!rs.next()) return;
                prossimo = rs.getLong(1);
            }
            try (ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(Id), 0) FROM " + tabella)) {
                rs.next();
                massimo = rs.getLong(1);
            }
            if (prossimo <= massimo) st.execute("ALTER TABLE " + tabella + " ALTER COLUMN Id RESTART WITH " + (massimo + 1));
        }
    }

    /** @return tutti i versamenti, dal più vecchio; vuoto se il database non è aperto */
    public static List<Principale_Versamenti.Versamento> Leggi() {
        List<Principale_Versamenti.Versamento> out = new ArrayList<>();
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null) return out;
        try (Statement st = c.createStatement();
                ResultSet rs = st.executeQuery("SELECT Id, Codice, AnnoRiferimento, Data, Importo, Nota, Documento, Maggiorazione "
                        + "FROM VERSAMENTI_F24 ORDER BY Data, Id")) {
            while (rs.next()) {
                try {
                    out.add(new Principale_Versamenti.Versamento(rs.getInt(1), rs.getString(2), rs.getInt(3),
                            LocalDate.parse(rs.getString(4)), new BigDecimal(rs.getString(5)),
                            rs.getString(6) == null ? "" : rs.getString(6), rs.getInt(7), Principale_Versamenti.Numero(rs.getString(8))));
                } catch (DateTimeParseException | NumberFormatException | NullPointerException e) {
                    // riga illeggibile: come se non ci fosse
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return out;
    }

    /** Un versamento senza maggiorazione: vedi {@link #Aggiungi(String, int, LocalDate, BigDecimal, BigDecimal, String, int)}. */
    public static int Aggiungi(String codice, int annoRiferimento, LocalDate data, BigDecimal importo, String nota, int documento) {
        return Aggiungi(codice, annoRiferimento, data, importo, null, nota, documento);
    }

    /**
     * @param maggiorazione quanto di {@code importo} è la maggiorazione dello 0,40%, {@code null} se non c'è
     * @return l'id assegnato, {@code -1} se la scrittura non è riuscita
     */
    public static int Aggiungi(String codice, int annoRiferimento, LocalDate data, BigDecimal importo, BigDecimal maggiorazione, String nota,
            int documento) {
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null) return -1;
        try {
            AllineaContatore(c, "VERSAMENTI_F24");
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO VERSAMENTI_F24 (Codice, AnnoRiferimento, Data, Importo, Nota, Documento, "
                    + "Maggiorazione) VALUES (?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                Imposta(ps, codice, annoRiferimento, data, importo, maggiorazione, nota, documento);
                ps.executeUpdate();
                try (ResultSet k = ps.getGeneratedKeys()) {
                    return k.next() ? k.getInt(1) : -1;
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            return -1;
        }
    }

    /** Corregge un versamento senza maggiorazione. */
    public static boolean Modifica(int id, String codice, int annoRiferimento, LocalDate data, BigDecimal importo, String nota,
            int documento) {
        return Modifica(id, codice, annoRiferimento, data, importo, null, nota, documento);
    }

    /** @return {@code false} se la scrittura non è riuscita */
    public static boolean Modifica(int id, String codice, int annoRiferimento, LocalDate data, BigDecimal importo, BigDecimal maggiorazione,
            String nota, int documento) {
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null) return false;
        try (PreparedStatement ps = c.prepareStatement("UPDATE VERSAMENTI_F24 SET Codice = ?, AnnoRiferimento = ?, Data = ?, "
                + "Importo = ?, Nota = ?, Documento = ?, Maggiorazione = ? WHERE Id = ?")) {
            Imposta(ps, codice, annoRiferimento, data, importo, maggiorazione, nota, documento);
            ps.setInt(8, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }

    private static void Imposta(PreparedStatement ps, String codice, int annoRiferimento, LocalDate data, BigDecimal importo,
            BigDecimal maggiorazione, String nota, int documento) throws SQLException {
        ps.setString(1, codice);
        ps.setInt(2, annoRiferimento);
        ps.setString(3, data.toString());
        ps.setString(4, importo.toPlainString());
        ps.setString(5, nota == null ? "" : nota.length() > 400 ? nota.substring(0, 400) : nota);
        ps.setInt(6, documento);
        ps.setString(7, maggiorazione == null || maggiorazione.signum() <= 0 ? null : maggiorazione.toPlainString());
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

    /** Il documento della quietanza è stato eliminato: il versamento resta, senza quietanza. */
    static void TogliQuietanza(int documento) {
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null || documento <= 0) return;
        try (PreparedStatement ps = c.prepareStatement("UPDATE VERSAMENTI_F24 SET Documento = 0 WHERE Documento = ?")) {
            ps.setInt(1, documento);
            ps.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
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
     * @return il credito dell'anno prima che si può usare in RT45: quello scritto dall'utente meno la parte compensata con il modello F24
     *         (RT112 colonna 2, solo per il 2024), {@code null} se il credito non è stato scritto
     */
    public static BigDecimal LeggiEccedenzaRt45(int anno) {
        return Principale_Riporti.EccedenzaDisponibile(anno, LeggiDichiarato(CHIAVE_RT45, anno), LeggiDichiarato(CHIAVE_RT112_COL2, anno));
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
