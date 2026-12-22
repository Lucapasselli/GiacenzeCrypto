package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Statement;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/** {@link RiportiFiscali}: il registro delle minusvalenze da riportare e del loro uso nel database personale. */
class RiportiFiscaliTest {

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        Principale.MappaCryptoWallet.clear();
        DatabaseH2.Mappa_Wallet_Gruppo.clear();
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void setUp() throws Exception {
        try (Statement st = DatabaseH2.connectionPersonale.createStatement()) {
            st.execute("DELETE FROM RIPORTI_UTILIZZI");
            st.execute("DELETE FROM RIPORTI_MINUSVALENZE");
        }
    }

    private static Principale_Riporti.Minusvalenza minus(Principale_Riporti.Gruppo g, int origine, String perdita, String riportabile, boolean indicata) {
        return new Principale_Riporti.Minusvalenza(0, g, origine, new BigDecimal(perdita), new BigDecimal(riportabile), indicata, "prova", "nota " + origine);
    }

    private static Principale_Riporti.Minusvalenza minus(int origine, String perdita, String riportabile, boolean indicata) {
        return minus(origine < 2023 ? Principale_Riporti.Gruppo.FINANZIARIO : Principale_Riporti.Gruppo.CRIPTO, origine, perdita, riportabile, indicata);
    }

    @Test
    void scrittaELettaComeSiDeve() {
        int id = RiportiFiscali.ScriviMinusvalenza(minus(2023, "2500.50", "500.50", true));
        assertTrue(id > 0);
        List<Principale_Riporti.Minusvalenza> letti = RiportiFiscali.LeggiMinusvalenze();
        assertEquals(1, letti.size());
        Principale_Riporti.Minusvalenza m = letti.get(0);
        assertEquals(id, m.id());
        assertEquals(2023, m.origine());
        assertEquals(new BigDecimal("2500.50"), m.realizzata());
        assertEquals(new BigDecimal("500.50"), m.riportabile());
        assertTrue(m.indicata());
        assertEquals("prova", m.provenienza());
        assertEquals("nota 2023", m.nota());
    }

    @Test
    void riscrivereLoStessoAnnoLaSostituisceETieneGliUtilizzi() {
        int id = RiportiFiscali.ScriviMinusvalenza(minus(2023, "2500", "500", false));
        assertTrue(RiportiFiscali.SostituisciUtilizzi(2025, List.of(new Principale_Riporti.Utilizzo(0, id, 2025, new BigDecimal("100"), ""))));
        int id2 = RiportiFiscali.ScriviMinusvalenza(minus(2023, "3000", "1000", true));
        assertEquals(id, id2, "stesso anno, stessa riga");
        List<Principale_Riporti.Minusvalenza> letti = RiportiFiscali.LeggiMinusvalenze();
        assertEquals(1, letti.size());
        assertEquals(new BigDecimal("1000"), letti.get(0).riportabile());
        assertTrue(letti.get(0).indicata());
        assertEquals(1, RiportiFiscali.LeggiUtilizzi().size(), "l'uso registrato resta");
    }

    @Test
    void leMinusvalenzeSonoInOrdineDiAnno() {
        RiportiFiscali.ScriviMinusvalenza(minus(2025, "100", "100", true));
        RiportiFiscali.ScriviMinusvalenza(minus(2022, "540", "540", true));
        List<Principale_Riporti.Minusvalenza> letti = RiportiFiscali.LeggiMinusvalenze();
        assertEquals(2022, letti.get(0).origine());
        assertEquals(2025, letti.get(1).origine());
    }

    @Test
    void sostituireGliUtilizziDiUnAnnoNonTocchiQuelliDegliAltri() {
        int id = RiportiFiscali.ScriviMinusvalenza(minus(2022, "1000", "1000", true));
        assertTrue(RiportiFiscali.SostituisciUtilizzi(2024, List.of(new Principale_Riporti.Utilizzo(0, id, 2024, new BigDecimal("200"), ""))));
        assertTrue(RiportiFiscali.SostituisciUtilizzi(2025, List.of(new Principale_Riporti.Utilizzo(0, id, 2025, new BigDecimal("300"), "uso del 2025"))));
        assertTrue(RiportiFiscali.SostituisciUtilizzi(2025, List.of(new Principale_Riporti.Utilizzo(0, id, 2025, new BigDecimal("350"), ""))));
        List<Principale_Riporti.Utilizzo> usi = RiportiFiscali.LeggiUtilizzi();
        assertEquals(2, usi.size());
        assertEquals(2024, usi.get(0).anno());
        assertEquals(new BigDecimal("200"), usi.get(0).importo());
        assertEquals(2025, usi.get(1).anno());
        assertEquals(new BigDecimal("350"), usi.get(1).importo(), "quello del 2025 è stato sostituito");
        assertTrue(RiportiFiscali.SostituisciUtilizzi(2025, List.of()));
        assertEquals(1, RiportiFiscali.LeggiUtilizzi().size(), "con nessun uso si cancella solo quello dell'anno");
    }

    @Test
    void togliereUnaMinusvalenzaTogliAncheIlSuoUso() {
        int a = RiportiFiscali.ScriviMinusvalenza(minus(2022, "1000", "1000", true));
        int b = RiportiFiscali.ScriviMinusvalenza(minus(2023, "3000", "1000", true));
        assertTrue(RiportiFiscali.SostituisciUtilizzi(2025, List.of(new Principale_Riporti.Utilizzo(0, a, 2025, new BigDecimal("100"), ""),
                new Principale_Riporti.Utilizzo(0, b, 2025, new BigDecimal("50"), ""))));
        assertTrue(RiportiFiscali.EliminaMinusvalenza(a));
        assertEquals(1, RiportiFiscali.LeggiMinusvalenze().size());
        List<Principale_Riporti.Utilizzo> usi = RiportiFiscali.LeggiUtilizzi();
        assertEquals(1, usi.size());
        assertEquals(b, usi.get(0).minusId());
    }

    /** Il ripristino di un backup scrive le righe con i loro id: dopo si deve poter aggiungere una minusvalenza e registrarne l'uso. */
    @Test
    void dopoUnRipristinoSiPuoAncoraScrivere() throws Exception {
        int id = RiportiFiscali.ScriviMinusvalenza(minus(2022, "100", "100", true));
        assertTrue(RiportiFiscali.SostituisciUtilizzi(2024, List.of(new Principale_Riporti.Utilizzo(0, id, 2024, BigDecimal.ONE, ""))));
        int uso = RiportiFiscali.LeggiUtilizzi().get(0).id();
        try (Statement st = DatabaseH2.connectionPersonale.createStatement()) {
            st.execute("INSERT INTO RIPORTI_MINUSVALENZE (Id, Gruppo, Origine, Realizzata, Riportabile, Indicata, Provenienza, Nota) VALUES ("
                    + (id + 1) + ", 'CRIPTO', 2023, '3000', '1000', TRUE, 'x', '')");
            st.execute("INSERT INTO RIPORTI_UTILIZZI (Id, MinusId, Anno, Importo, Nota) VALUES (" + (uso + 1) + ", " + (id + 1) + ", 2024, '5', '')");
        }
        assertEquals(id + 2, RiportiFiscali.ScriviMinusvalenza(minus(2025, "700", "700", true)));
        assertTrue(RiportiFiscali.SostituisciUtilizzi(2025, List.of(new Principale_Riporti.Utilizzo(0, id, 2025, BigDecimal.TEN, ""))));
        assertEquals(3, RiportiFiscali.LeggiUtilizzi().size());
    }

    @Test
    void laNotaLungaSiTaglia() {
        String lunga = "x".repeat(500);
        RiportiFiscali.ScriviMinusvalenza(new Principale_Riporti.Minusvalenza(0, Principale_Riporti.Gruppo.FINANZIARIO, 2022, BigDecimal.TEN, BigDecimal.TEN, true, "prova", lunga));
        assertEquals(400, RiportiFiscali.LeggiMinusvalenze().get(0).nota().length());
    }

    @Test
    void lostessoAnnoInDueGruppiSonoDueMinusvalenze() {
        int a = RiportiFiscali.ScriviMinusvalenza(minus(Principale_Riporti.Gruppo.CRIPTO, 2024, "3000", "1000", true));
        int b = RiportiFiscali.ScriviMinusvalenza(minus(Principale_Riporti.Gruppo.FINANZIARIO, 2024, "300", "300", true));
        assertNotEquals(a, b);
        List<Principale_Riporti.Minusvalenza> letti = RiportiFiscali.LeggiMinusvalenze();
        assertEquals(2, letti.size());
        assertEquals(Principale_Riporti.Gruppo.CRIPTO, letti.get(0).gruppo());
        assertEquals(Principale_Riporti.Gruppo.FINANZIARIO, letti.get(1).gruppo());
        //Riscrivere una sola non tocca l'altra
        assertEquals(a, RiportiFiscali.ScriviMinusvalenza(minus(Principale_Riporti.Gruppo.CRIPTO, 2024, "4000", "2000", true)));
        assertEquals(2, RiportiFiscali.LeggiMinusvalenze().size());
    }

    @Test
    void unaTabellaDellaPrimaVersioneSenzaGruppoSiMigra() throws Exception {
        try (Statement st = DatabaseH2.connectionPersonale.createStatement()) {
            st.execute("DROP TABLE RIPORTI_MINUSVALENZE");
            st.execute("CREATE TABLE RIPORTI_MINUSVALENZE (Id INT AUTO_INCREMENT PRIMARY KEY, Origine INT NOT NULL, Realizzata VARCHAR(40), "
                    + "Riportabile VARCHAR(40), Indicata BOOLEAN DEFAULT FALSE, Provenienza VARCHAR(40), Nota VARCHAR(400))");
            st.execute("INSERT INTO RIPORTI_MINUSVALENZE (Origine, Realizzata, Riportabile, Indicata, Provenienza, Nota) VALUES (2022, '812.50', '812.50', TRUE, 'x', '')");
            st.execute("INSERT INTO RIPORTI_MINUSVALENZE (Origine, Realizzata, Riportabile, Indicata, Provenienza, Nota) VALUES (2024, '3000', '1000', TRUE, 'x', '')");
        }
        RiportiFiscali.CreaTabelle(DatabaseH2.connectionPersonale);
        List<Principale_Riporti.Minusvalenza> letti = RiportiFiscali.LeggiMinusvalenze();
        assertEquals(2, letti.size());
        assertEquals(Principale_Riporti.Gruppo.FINANZIARIO, letti.get(0).gruppo(), "una perdita cripto del 2022 sta nei redditi finanziari");
        assertEquals(Principale_Riporti.Gruppo.CRIPTO, letti.get(1).gruppo());
        //Rilanciare la migrazione non cambia niente
        RiportiFiscali.CreaTabelle(DatabaseH2.connectionPersonale);
        assertEquals(Principale_Riporti.Gruppo.FINANZIARIO, RiportiFiscali.LeggiMinusvalenze().get(0).gruppo());
    }
}
