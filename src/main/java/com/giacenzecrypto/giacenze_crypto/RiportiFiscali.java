package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Le minusvalenze da riportare e il loro uso anno per anno, scritti dall'utente nella scheda «Riporti» di Dichiarazioni
 * ({@link Principale_Riporti}), in {@code personale.mv.db}. Sono dati dell'utente: stanno nel backup, nel gruppo dei movimenti
 * insieme alle altre tabelle della scheda dei versamenti, e fuori dall'elenco di ciò che copia un nuovo profilo.
 *
 * <p>Un anno d'origine ha al più una minusvalenza per gruppo (la sua perdita netta): riscrivere lo stesso anno la sostituisce. L'unicità è nel
 * codice e non in una chiave del database, perché il ripristino di un backup unisce le righe per id. Togliere una minusvalenza toglie
 * anche i suoi utilizzi.
 */
public final class RiportiFiscali {

    private RiportiFiscali() {
    }

    static void CreaTabelle(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS RIPORTI_MINUSVALENZE ("
                    + "Id INT AUTO_INCREMENT PRIMARY KEY, Origine INT NOT NULL, Realizzata VARCHAR(40), Riportabile VARCHAR(40), "
                    + "Indicata BOOLEAN DEFAULT FALSE, Provenienza VARCHAR(40), Nota VARCHAR(400), Gruppo VARCHAR(20) DEFAULT 'CRIPTO')");
            //Il gruppo (cripto dal 2023 o redditi finanziari) è arrivato dopo la prima versione della tabella: una riga di prima con l'anno di
            //origine fino al 2022 è del gruppo finanziario, le cripto fino al 2022 non si compensano con quelle dal 2023
            st.execute("ALTER TABLE RIPORTI_MINUSVALENZE ADD COLUMN IF NOT EXISTS Gruppo VARCHAR(20) DEFAULT 'CRIPTO'");
            st.execute("UPDATE RIPORTI_MINUSVALENZE SET Gruppo = 'FINANZIARIO' WHERE Origine < " + Principale_Riporti.PRIMO_ANNO_CRIPTO
                    + " AND (Gruppo IS NULL OR Gruppo = 'CRIPTO')");
            st.execute("CREATE TABLE IF NOT EXISTS RIPORTI_UTILIZZI ("
                    + "Id INT AUTO_INCREMENT PRIMARY KEY, MinusId INT NOT NULL, Anno INT NOT NULL, Importo VARCHAR(40), Nota VARCHAR(400))");
        }
    }

    private static String Corto(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) : s;
    }

    /** @return le minusvalenze registrate, dal più vecchio anno di origine; vuoto se il database non è aperto */
    public static List<Principale_Riporti.Minusvalenza> LeggiMinusvalenze() {
        List<Principale_Riporti.Minusvalenza> out = new ArrayList<>();
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null) return out;
        try (Statement st = c.createStatement();
                ResultSet rs = st.executeQuery("SELECT Id, Origine, Realizzata, Riportabile, Indicata, Provenienza, Nota, Gruppo "
                        + "FROM RIPORTI_MINUSVALENZE ORDER BY Origine, Gruppo, Id")) {
            while (rs.next()) {
                try {
                    out.add(new Principale_Riporti.Minusvalenza(rs.getInt(1), Principale_Riporti.Gruppo.Da(rs.getString(8)), rs.getInt(2), new BigDecimal(rs.getString(3)),
                            new BigDecimal(rs.getString(4)), rs.getBoolean(5), rs.getString(6) == null ? "" : rs.getString(6),
                            rs.getString(7) == null ? "" : rs.getString(7)));
                } catch (NumberFormatException | NullPointerException e) {
                    // riga illeggibile: come se non ci fosse
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return out;
    }

    /** @return gli utilizzi registrati, dal più vecchio anno; vuoto se il database non è aperto */
    public static List<Principale_Riporti.Utilizzo> LeggiUtilizzi() {
        List<Principale_Riporti.Utilizzo> out = new ArrayList<>();
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null) return out;
        try (Statement st = c.createStatement();
                ResultSet rs = st.executeQuery("SELECT Id, MinusId, Anno, Importo, Nota FROM RIPORTI_UTILIZZI ORDER BY Anno, Id")) {
            while (rs.next()) {
                try {
                    out.add(new Principale_Riporti.Utilizzo(rs.getInt(1), rs.getInt(2), rs.getInt(3), new BigDecimal(rs.getString(4)),
                            rs.getString(5) == null ? "" : rs.getString(5)));
                } catch (NumberFormatException | NullPointerException e) {
                    // riga illeggibile: come se non ci fosse
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return out;
    }

    /**
     * Scrive una minusvalenza. Se l'anno di origine c'è già la sostituisce, tenendo l'id e gli utilizzi.
     *
     * @return l'id, {@code -1} se la scrittura non è riuscita
     */
    public static int ScriviMinusvalenza(Principale_Riporti.Minusvalenza m) {
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null) return -1;
        try {
            int esistente = -1;
            try (PreparedStatement ps = c.prepareStatement("SELECT Id FROM RIPORTI_MINUSVALENZE WHERE Origine = ? AND Gruppo = ?")) {
                ps.setInt(1, m.origine());
                ps.setString(2, m.gruppo().name());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) esistente = rs.getInt(1);
                }
            }
            if (esistente >= 0) {
                try (PreparedStatement ps = c.prepareStatement("UPDATE RIPORTI_MINUSVALENZE SET Realizzata = ?, Riportabile = ?, Indicata = ?, "
                        + "Provenienza = ?, Nota = ? WHERE Id = ?")) {
                    Imposta(ps, m);
                    ps.setInt(6, esistente);
                    ps.executeUpdate();
                }
                return esistente;
            }
            VersamentiF24.AllineaContatore(c, "RIPORTI_MINUSVALENZE");
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO RIPORTI_MINUSVALENZE (Realizzata, Riportabile, Indicata, Provenienza, Nota, Origine, Gruppo) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                Imposta(ps, m);
                ps.setInt(6, m.origine());
                ps.setString(7, m.gruppo().name());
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

    private static void Imposta(PreparedStatement ps, Principale_Riporti.Minusvalenza m) throws SQLException {
        ps.setString(1, m.realizzata().toPlainString());
        ps.setString(2, m.riportabile().toPlainString());
        ps.setBoolean(3, m.indicata());
        ps.setString(4, Corto(m.provenienza(), 40));
        ps.setString(5, Corto(m.nota(), 400));
    }

    /** Toglie una minusvalenza e i suoi utilizzi. @return {@code false} se la scrittura non è riuscita */
    public static boolean EliminaMinusvalenza(int id) {
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null) return false;
        try {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM RIPORTI_UTILIZZI WHERE MinusId = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM RIPORTI_MINUSVALENZE WHERE Id = ?")) {
                ps.setInt(1, id);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }

    /**
     * Sostituisce gli utilizzi di un anno con questi (anche nessuno): la proposta di un anno si registra tutta insieme.
     *
     * @return {@code false} se la scrittura non è riuscita, e in quel caso gli utilizzi di prima restano
     */
    public static boolean SostituisciUtilizzi(int anno, List<Principale_Riporti.Utilizzo> nuovi) {
        Connection c = DatabaseH2.connectionPersonale;
        if (c == null) return false;
        boolean autoCommit = true;
        try {
            autoCommit = c.getAutoCommit();
            //prima della transazione, che un ALTER TABLE chiuderebbe
            VersamentiF24.AllineaContatore(c, "RIPORTI_UTILIZZI");
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM RIPORTI_UTILIZZI WHERE Anno = ?")) {
                ps.setInt(1, anno);
                ps.executeUpdate();
            }
            for (Principale_Riporti.Utilizzo u : nuovi) {
                try (PreparedStatement ps = c.prepareStatement("INSERT INTO RIPORTI_UTILIZZI (MinusId, Anno, Importo, Nota) VALUES (?, ?, ?, ?)")) {
                    ps.setInt(1, u.minusId());
                    ps.setInt(2, anno);
                    ps.setString(3, u.importo().toPlainString());
                    ps.setString(4, Corto(u.nota(), 400));
                    ps.executeUpdate();
                }
            }
            c.commit();
            return true;
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            try {
                c.rollback();
            } catch (SQLException e) {
                LoggerGC.ScriviErrore(e);
            }
            return false;
        } finally {
            try {
                c.setAutoCommit(autoCommit);
            } catch (SQLException e) {
                LoggerGC.ScriviErrore(e);
            }
        }
    }
}
