package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Giustificativi di spesa degli acquisti (16/12/2026). Difendono:
 * <ul>
 *   <li>la <b>regola di selezione è quella del Capitale investito</b> della Dashboard, non una copia: depositi FIAT e acquisti
 *       diretti, mai un {@code AC}, un giroconto o un rimborso su carta;</li>
 *   <li>un documento su N movimenti, e collegato alla <b>sola riga</b> (non al gruppo {@code [20]}): l'annullamento di una
 *       classificazione toglie dagli originali i supporti dei generati, e un estratto messo a mano deve restare;</li>
 *   <li>gli stati, con un periodo non indicato che non obietta mai;</li>
 *   <li>periodo e descrizione sul registro, e una nota identica che è lo stesso documento;</li>
 *   <li>l'archivio delle dichiarazioni: un giustificativo non entra fra i documenti di origine, ha la sua casella e la sua
 *       cartella e vale solo per l'anno;</li>
 *   <li>il fascicolo dell'anno.</li>
 * </ul>
 */
class Principale_GiustificativiTest {

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void puliscePartenza() {
        DocumentiFonte.ScartaBuffer();
        for (DocumentiFonte.Documento d : DocumentiFonte.Elenco()) {
            DocumentiFonte.Annulla(d.Id);
        }
        Principale.MappaCryptoWallet.clear();
    }

    private static int contatore = 0;

    private static String[] mov(String data, String categoria, String campo5, String campo18, String valore) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replace("-", "") + "1000" + String.format("%02d", contatore++ % 60) + "_Exchange_Principale_1_" + categoria;
        v[1] = data + " 10:00";
        v[3] = "Exchange";
        v[4] = "Principale";
        v[5] = campo5;
        v[8] = "USDC";
        v[10] = "-1";
        v[11] = "USDC";
        v[13] = "1";
        v[15] = valore;
        v[18] = campo18;
        Principale.MappaCryptoWallet.put(v[0], v);
        return v;
    }

    private static String[] deposito(String data, String valore) {
        return mov(data, "DF", "DEPOSITO FIAT", "", valore);
    }

    private File file(String nome, String contenuto) throws Exception {
        File f = new File(tempDir.toFile(), nome);
        Files.writeString(f.toPath(), contenuto, StandardCharsets.UTF_8);
        return f;
    }

    private static Principale_Giustificativi.Riga riga(List<Principale_Giustificativi.Riga> righe, String[] v) {
        return righe.stream().filter(r -> r.v() == v).findFirst().orElseThrow();
    }

    // ------------------------------------------------------------------
    // SELEZIONE
    // ------------------------------------------------------------------

    @Test
    void laSelezioneECapitaleInvestitoDellaDashboard() {
        String[] df = deposito("2024-01-10", "100");
        String[] dac = mov("2024-01-11", "DC", "DEPOSITO CRYPTO", "DAC - Acquisto con carta", "50");
        String[] ac = mov("2024-01-12", "AC", "ACQUISTO CRYPTO", "", "100");
        String[] giro = mov("2024-01-13", "DF", "TRASFERIMENTO TRA WALLET", "DTW - Trasferimento tra Wallet di proprieta", "30");
        String[] rimborso = mov("2024-01-14", "DF", "RIMBORSO SU CARTA", "", "4");
        String[] pf = mov("2024-01-15", "PF", "PRELIEVO FIAT", "", "20");
        //Il giustificativo serve al costo di carico: una vendita non ne ha bisogno
        String[] vc = mov("2024-01-16", "VC", "VENDITA CRYPTO", "", "80");

        List<Principale_Giustificativi.Riga> righe = Principale_Giustificativi.Righe();
        assertEquals(2, righe.size(), "solo deposito FIAT e acquisto diretto");
        assertEquals("Deposito FIAT", riga(righe, df).tipo());
        assertEquals("Acquisto diretto", riga(righe, dac).tipo());
        for (String[] escluso : List.of(ac, giro, rimborso, pf, vc)) {
            assertTrue(righe.stream().noneMatch(r -> r.v() == escluso), "non è un acquisto da giustificare: " + escluso[0]);
        }
        //La cifra coincide con quella della Dashboard
        BigDecimal dashboard = BigDecimal.ZERO;
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            dashboard = dashboard.add(Principale_Dashboard.Flusso(v).investito());
        }
        assertEquals(0, dashboard.compareTo(Principale_Giustificativi.Somma(righe).euro()));
    }

    // ------------------------------------------------------------------
    // COLLEGARE
    // ------------------------------------------------------------------

    @Test
    void unEstrattoSuPiuMovimenti_ripassarloNonDuplica() throws Exception {
        String[] a = deposito("2024-01-10", "100");
        String[] b = deposito("2024-06-10", "200");
        String[] c = deposito("2024-09-10", "300");
        a[41] = "7";
        DocumentiFonte.Registrazione r = DocumentiFonte.RegistraGiustificativo(file("estratto2024.pdf", "pdf finto"),
                "Estratto conto 2024", "2024-01-01", "2024-12-31");
        assertTrue(r.Id > 0);

        List<Principale_Giustificativi.Riga> righe = Principale_Giustificativi.Righe();
        assertEquals(3, Principale_Giustificativi.Allega(righe, r.Id));
        assertEquals(0, Principale_Giustificativi.Allega(righe, r.Id), "lo stesso documento ripassato non cambia niente");
        assertEquals("7|" + r.Id, a[41], "l'origine resta, il giustificativo è un supporto");
        assertEquals(String.valueOf(r.Id).length() + 1, b[41].length(), "senza origine il campo è |id");
        assertEquals(List.of(r.Id), DocumentiFonte.Supporti(c[41]));

        for (Principale_Giustificativi.Riga x : Principale_Giustificativi.Righe()) {
            assertEquals(Principale_Giustificativi.Stato.COPERTO, x.stato());
            assertEquals("Estratto conto 2024", x.nomiDocumenti());
        }
        assertEquals(1, Principale_Giustificativi.Scollega(List.of(riga(Principale_Giustificativi.Righe(), b)), r.Id));
        assertEquals("", b[41]);
        assertEquals(Principale_Giustificativi.Stato.NON_COPERTO, riga(Principale_Giustificativi.Righe(), b).stato());
    }

    @Test
    void siCollegaAllaSolaRiga_nonAlGruppo() throws Exception {
        String[] a = deposito("2024-01-10", "100");
        String[] b = deposito("2024-01-11", "100");
        a[20] = b[0];
        b[20] = a[0];
        DocumentiFonte.Registrazione r = DocumentiFonte.RegistraGiustificativo(file("ricevuta.pdf", "ricevuta"), "Ricevuta", "", "");
        Principale_Giustificativi.Allega(List.of(riga(Principale_Giustificativi.Righe(), a)), r.Id);
        assertEquals(List.of(r.Id), DocumentiFonte.Supporti(a[41]));
        assertEquals(List.of(), DocumentiFonte.Supporti(b[41]), "la riga collegata in [20] non riceve il documento");
    }

    @Test
    void annullareUnaClassificazioneNonToglieIlGiustificativoMessoAMano() throws Exception {
        String[] originale = deposito("2024-01-10", "100");
        DocumentiFonte.Registrazione estratto = DocumentiFonte.RegistraGiustificativo(file("e.pdf", "estratto"), "Estratto", "", "");
        Principale_Giustificativi.Allega(List.of(riga(Principale_Giustificativi.Righe(), originale)), estratto.Id);
        //Un generato AU porta il supporto della classificazione (id 5), non quello messo a mano sull'originale
        String[] generato = mov("2024-01-10", "DF", "DEPOSITO FIAT", "", "1");
        generato[41] = "|5";
        DocumentiFonte.AggiungiSupporto(originale, 5);
        java.util.Set<Integer> daTogliere = DocumentiFonte.SupportiDeiGenerati(java.util.Collections.singletonList(generato));
        DocumentiFonte.TogliSupporti(originale, daTogliere);
        assertEquals(List.of(estratto.Id), DocumentiFonte.Supporti(originale[41]));
    }

    // ------------------------------------------------------------------
    // STATI
    // ------------------------------------------------------------------

    @Test
    void gliStati() throws Exception {
        String[] coperto = deposito("2024-03-10", "100");
        String[] fuori = deposito("2025-03-10", "100");
        String[] senzaPeriodo = deposito("2025-04-10", "100");
        String[] nota = deposito("2024-05-10", "100");
        String[] niente = deposito("2024-06-10", "100");
        DocumentiFonte.Registrazione d2024 = DocumentiFonte.RegistraGiustificativo(file("e2024.pdf", "uno"), "E2024", "2024-01-01", "2024-12-31");
        DocumentiFonte.Registrazione libero = DocumentiFonte.RegistraGiustificativo(file("libero.pdf", "due"), "Libero", "", "");
        DocumentiFonte.Registrazione n = DocumentiFonte.RegistraNota("Arrivato dalla vendita su un altro exchange");
        List<Principale_Giustificativi.Riga> righe = Principale_Giustificativi.Righe();
        Principale_Giustificativi.Allega(List.of(riga(righe, coperto), riga(righe, fuori)), d2024.Id);
        Principale_Giustificativi.Allega(List.of(riga(righe, senzaPeriodo)), libero.Id);
        Principale_Giustificativi.Allega(List.of(riga(righe, nota)), n.Id);

        righe = Principale_Giustificativi.Righe();
        assertEquals(Principale_Giustificativi.Stato.COPERTO, riga(righe, coperto).stato());
        assertEquals(Principale_Giustificativi.Stato.FUORI_PERIODO, riga(righe, fuori).stato());
        assertEquals(Principale_Giustificativi.Stato.COPERTO, riga(righe, senzaPeriodo).stato(), "un periodo non indicato non obietta");
        assertEquals(Principale_Giustificativi.Stato.NON_RICHIESTO, riga(righe, nota).stato());
        assertEquals(Principale_Giustificativi.Stato.NON_COPERTO, riga(righe, niente).stato());

        //Un giustificativo che copre la data vince su uno che non la copre
        Principale_Giustificativi.Allega(List.of(riga(righe, fuori)), libero.Id);
        assertEquals(Principale_Giustificativi.Stato.COPERTO, riga(Principale_Giustificativi.Righe(), fuori).stato());

        Principale_Giustificativi.Totali t = Principale_Giustificativi.Somma(Principale_Giustificativi.Righe());
        assertEquals(5, t.movimenti());
        assertEquals(3, t.coperti());
        assertEquals(1, t.nonRichiesti());
        assertEquals(1, t.nonCoperti());
        assertEquals(0, new BigDecimal("100").compareTo(t.euroNonCoperti()));
    }

    // ------------------------------------------------------------------
    // REGISTRO
    // ------------------------------------------------------------------

    @Test
    void periodoEDescrizioneRestanoSulRegistro() throws Exception {
        DocumentiFonte.Registrazione r = DocumentiFonte.RegistraGiustificativo(file("banca.pdf", "banca"), "Intesa 2024", "2024-01-01", "2024-12-31");
        DocumentiFonte.Documento d = DocumentiFonte.Leggi(r.Id);
        assertEquals(DocumentiFonte.TIPO_GIUSTIFICATIVO, d.Tipo);
        assertEquals("Intesa 2024", d.Descrizione);
        assertEquals("2024-01-01", d.PeriodoDal);
        assertEquals("2024-12-31", d.PeriodoAl);
        assertTrue(d.CopreIlGiorno("2024-12-31"));
        assertFalse(d.CopreIlGiorno("2025-01-01"));

        //Lo stesso file senza ripetere i dati: stesso documento, i dati restano
        DocumentiFonte.Registrazione di_nuovo = DocumentiFonte.RegistraGiustificativo(file("banca.pdf", "banca"), "", "", "");
        assertEquals(r.Id, di_nuovo.Id);
        assertFalse(di_nuovo.Nuovo);
        assertEquals("2024-01-01", DocumentiFonte.Leggi(r.Id).PeriodoDal);

        assertTrue(DocumentiFonte.ModificaDatiGiustificativo(r.Id, "Intesa", "", ""));
        assertEquals("", DocumentiFonte.Leggi(r.Id).PeriodoDal, "la modifica dell'utente scrive anche i vuoti");
        assertTrue(DocumentiFonte.Leggi(r.Id).CopreIlGiorno("1999-01-01"), "senza periodo copre ogni giorno");
    }

    @Test
    void laStessaNotaEUnSoloDocumento() {
        DocumentiFonte.Registrazione a = DocumentiFonte.RegistraNota("Rimborso ricevuto");
        DocumentiFonte.Registrazione b = DocumentiFonte.RegistraNota("  Rimborso ricevuto ");
        assertTrue(a.Id > 0);
        assertEquals(a.Id, b.Id);
        assertEquals(DocumentiFonte.TIPO_NOTA, DocumentiFonte.Leggi(a.Id).Tipo);
        assertEquals(0, DocumentiFonte.RegistraNota("   ").Id, "una nota vuota non si registra");
        assertEquals(List.of(a.Id), Principale_Giustificativi.DocumentiDisponibili().stream().map(x -> x.Id).toList());
    }

    @Test
    void ilPeriodoProposto_annoIntero_oDalPrimoAllUltimo() {
        String[] a = deposito("2024-05-10", "10");
        String[] b = deposito("2024-11-28", "10");
        String[] c = deposito("2025-02-01", "10");
        List<Principale_Giustificativi.Riga> righe = Principale_Giustificativi.Righe();
        assertArrayEquals(new String[]{"2024-01-01", "2024-12-31"},
                Principale_Giustificativi.PeriodoProposto(List.of(riga(righe, a), riga(righe, b))), "stesso anno: l'anno intero");
        assertArrayEquals(new String[]{"2024-05-10", "2025-02-01"},
                Principale_Giustificativi.PeriodoProposto(List.of(riga(righe, a), riga(righe, c))), "anni diversi: dal primo all'ultimo");
        assertArrayEquals(new String[]{"", ""}, Principale_Giustificativi.PeriodoProposto(List.of()));
    }

    // ------------------------------------------------------------------
    // LA SCHEDA
    // ------------------------------------------------------------------

    @Test
    void laSchedaSiRiempieDallaMappaEIFiltriFunzionano() throws Exception {
        String[] a = deposito("2024-02-10", "10");
        deposito("2025-02-10", "20");
        deposito("2025-03-10", "30");
        DocumentiFonte.Registrazione e = DocumentiFonte.RegistraGiustificativo(file("scheda.pdf", "scheda"), "Estratto", "", "");
        Principale_Giustificativi.Allega(List.of(riga(Principale_Giustificativi.Righe(), a)), e.Id);

        int[] modifiche = {0};
        GUI_Giustificativi_Pannello p = new GUI_Giustificativi_Pannello(() -> modifiche[0]++);
        p.Ricarica();
        assertEquals(3, p.RigheMostrate());
        p.ImpostaFiltri("2025", "Tutti");
        assertEquals(2, p.RigheMostrate());
        p.ImpostaFiltri("Tutti gli anni", "Da giustificare");
        assertEquals(2, p.RigheMostrate(), "il 2024 è coperto, restano i due del 2025");
        p.ImpostaFiltri("Tutti gli anni", "Coperto");
        assertEquals(1, p.RigheMostrate());
        assertEquals(0, modifiche[0], "guardare la scheda non modifica i movimenti");
    }

    @Test
    void laColonnaImportoSegueLeRigheAlternateComeLeAltre() {
        deposito("2024-02-10", "10");
        deposito("2024-03-10", "20");
        GUI_Giustificativi_Pannello p = new GUI_Giustificativi_Pannello(() -> { });
        p.Ricarica();
        assertEquals(2, p.RigheMostrate());
        for (int riga = 0; riga < 2; riga++) {
            java.awt.Color primaColonna = p.SfondoCella(riga, 0);
            for (int colonna = 1; colonna < 6; colonna++) {
                assertEquals(primaColonna, p.SfondoCella(riga, colonna), "riga " + riga + " colonna " + colonna);
            }
        }
        assertNotEquals(p.SfondoCella(0, 3), p.SfondoCella(1, 3), "le righe si alternano anche nella colonna dell'importo");
    }

    // ------------------------------------------------------------------
    // ARCHIVIO DELLE DICHIARAZIONI
    // ------------------------------------------------------------------

    @Test
    void ilGiustificativoNonEUnDocumentoDiOrigine_haLaSuaListaESoloDellAnno() throws Exception {
        DocumentiFonte.Registrazione csv = DocumentiFonte.Registra(file("origine.csv", "a;b\n"), DocumentiFonte.TIPO_CSV, "Prova");
        DocumentiFonte.Registrazione e2024 = DocumentiFonte.RegistraGiustificativo(file("e24.pdf", "x24"), "E24", "", "");
        DocumentiFonte.Registrazione e2023 = DocumentiFonte.RegistraGiustificativo(file("e23.pdf", "x23"), "E23", "", "");
        String[] a = deposito("2024-02-10", "10");
        a[41] = String.valueOf(csv.Id);
        DocumentiFonte.AggiungiSupporto(a, e2024.Id);
        String[] b = deposito("2023-02-10", "10");
        b[41] = String.valueOf(csv.Id);
        DocumentiFonte.AggiungiSupporto(b, e2023.Id);

        Dichiarazioni.DocumentiDiOrigine d = Dichiarazioni.RaccogliDocumenti(Principale.MappaCryptoWallet.values(), "2024",
                w -> "Wallet 01", DocumentiFonte::Leggi);
        assertEquals(List.of(csv.Id), d.Anno.stream().map(x -> x.Id).toList(), "i documenti di origine non cambiano");
        assertEquals(List.of(), d.Precedenti, "il giustificativo del 2023 non è un documento di origine degli anni prima");
        assertEquals(List.of(e2024.Id), d.Giustificativi.stream().map(x -> x.Id).toList(), "solo i giustificativi dell'anno");

        //Senza la casella dei giustificativi non si copia niente di loro
        File senza = Files.createDirectory(tempDir.resolve("senza")).toFile();
        Map<String, String> scritti = Dichiarazioni.CopiaDocumenti(senza, d, "2024", false, a1 -> "", DocumentiFonte::FileConservato);
        assertTrue(scritti.keySet().stream().noneMatch(k -> k.contains(Dichiarazioni.CartellaGiustificativi("2024"))));

        File con = Files.createDirectory(tempDir.resolve("con")).toFile();
        scritti = Dichiarazioni.CopiaDocumenti(con, d, "2024", false, false, true, a1 -> "", DocumentiFonte::FileConservato);
        assertTrue(scritti.keySet().stream().anyMatch(k -> k.contains("/" + Dichiarazioni.CartellaGiustificativi("2024") + "/")),
                "i giustificativi dell'anno vanno nella loro cartella: " + scritti.keySet());
        assertTrue(scritti.keySet().stream().noneMatch(k -> k.contains("/" + Dichiarazioni.CartellaAnno("2024") + "/")),
                "i documenti di origine non sono stati richiesti");
    }

    // ------------------------------------------------------------------
    // FASCICOLO
    // ------------------------------------------------------------------

    @Test
    void ilFascicoloHaElencoEDocumentiDellAnno() throws Exception {
        String[] a = deposito("2024-02-10", "10");
        String[] b = deposito("2023-02-10", "20");
        DocumentiFonte.Registrazione e24 = DocumentiFonte.RegistraGiustificativo(file("estratto24.pdf", "x24"), "E24", "2024-01-01", "2024-12-31");
        DocumentiFonte.Registrazione e23 = DocumentiFonte.RegistraGiustificativo(file("estratto23.pdf", "x23"), "E23", "", "");
        List<Principale_Giustificativi.Riga> righe = Principale_Giustificativi.Righe();
        Principale_Giustificativi.Allega(List.of(riga(righe, a)), e24.Id);
        Principale_Giustificativi.Allega(List.of(riga(righe, b)), e23.Id);

        File cartella = new File(tempDir.toFile(), "fascicolo2024");
        int scritti = Principale_Giustificativi.EsportaFascicolo("2024", Principale_Giustificativi.Righe(), cartella);
        assertEquals(1, scritti);
        File excel = new File(cartella, "Elenco acquisti 2024.xlsx");
        assertTrue(excel.isFile());
        try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(excel)) {
            //45332 è il 10/02/2024, 45292 e 45657 sono il primo e l'ultimo giorno del 2024: date vere, non testi
            assertTrue(new String(z.getInputStream(z.getEntry("xl/worksheets/sheet1.xml")).readAllBytes()).contains("t=\"n\"><v>45332.00000</v>"));
            String documenti = new String(z.getInputStream(z.getEntry("xl/worksheets/sheet2.xml")).readAllBytes());
            assertTrue(documenti.contains("<v>45292.00000</v>") && documenti.contains("<v>45657.00000</v>"), documenti);
        }
        File doc = new File(cartella, "Documenti/estratto24.pdf");
        assertTrue(doc.isFile());
        assertEquals("x24", Files.readString(doc.toPath()), "il documento è scompattato com'era");
        assertFalse(new File(cartella, "Documenti/estratto23.pdf").exists(), "i documenti di un altro anno restano fuori");
        List<String> nomi = new ArrayList<>(Arrays.asList(new File(cartella, "Documenti").list()));
        assertEquals(List.of("estratto24.pdf"), nomi);
    }

    @Test
    void unFileGiaArchiviatoComeDocumentoDiImportazioneNonDiventaUnGiustificativo() throws Exception {
        File csv = file("movimenti.csv", "a;b;c");
        DocumentiFonte.Registrazione origine = DocumentiFonte.Registra(csv, DocumentiFonte.TIPO_CSV, "Prova");
        assertTrue(origine.Id > 0);
        assertEquals(0, DocumentiFonte.RegistraGiustificativo(csv, "Estratto", "", "").Id,
                "lo stesso file e' gia' un documento di origine: non si usa anche come giustificativo");
        assertEquals(DocumentiFonte.TIPO_CSV, DocumentiFonte.Leggi(origine.Id).Tipo);
        assertTrue(Principale_Giustificativi.DocumentiDisponibili().isEmpty());
    }

    @Test
    void ilRifiutoNonAnnullaLaCancellazioneProvvisoriaDelDocumentoDiImportazione() throws Exception {
        File csv = file("altro.csv", "d;e;f");
        DocumentiFonte.Registrazione origine = DocumentiFonte.Registra(csv, DocumentiFonte.TIPO_CSV, "Prova");
        DocumentiFonte.AccodaCancellazione(origine.Id);
        assertTrue(DocumentiFonte.InAttesaDiCancellazione(origine.Id));
        assertEquals(0, DocumentiFonte.RegistraGiustificativo(csv, "Estratto", "", "").Id);
        assertTrue(DocumentiFonte.InAttesaDiCancellazione(origine.Id), "la cancellazione in coda resta com'era");
        DocumentiFonte.ScartaBuffer();
    }

    @Test
    void ilFascicoloEsportatoDueVolteNonLasciaDuplicati() throws Exception {
        String[] a = deposito("2024-02-10", "10");
        DocumentiFonte.Registrazione e24 = DocumentiFonte.RegistraGiustificativo(file("estratto24.pdf", "x24"), "E24", "", "");
        Principale_Giustificativi.Allega(List.of(riga(Principale_Giustificativi.Righe(), a)), e24.Id);
        File cartella = new File(tempDir.toFile(), "fascicoloDueVolte");
        assertEquals(1, Principale_Giustificativi.EsportaFascicolo("2024", Principale_Giustificativi.Righe(), cartella));
        assertEquals(1, Principale_Giustificativi.EsportaFascicolo("2024", Principale_Giustificativi.Righe(), cartella));
        assertEquals(List.of("estratto24.pdf"), Arrays.asList(new File(cartella, "Documenti").list()));
    }

    @Test
    void ilRiepilogoDeiSoliGiustificativiNonContaIlIndiceNeDueVolteDaVerificare() {
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = Dichiarazioni.Famiglia.RW;
        d.Cartella = tempDir.toFile();
        d.Anno = "2024";
        d.GiustificativiInclusi = true;
        d.Documenti.put("Documenti di origine/" + Dichiarazioni.NOME_INDICE, "00");
        d.Documenti.put("Documenti di origine/" + Dichiarazioni.CartellaGiustificativi("2024") + "/e.pdf", "00");
        String testo = null;
        for (Object[] r : Principale_Dichiarazioni.RigheDettaglio(d)) {
            if (Principale_Dichiarazioni.RIGA_DOCUMENTI.equals(r[0])) testo = (String) r[1];
        }
        assertNotNull(testo);
        assertTrue(testo.startsWith("documenti di origine non inclusi, più 1 giustificativo di spesa"), testo);
        assertFalse(testo.contains("indice compreso"), testo);
        assertEquals(1, testo.split("da verificare", -1).length - 1, testo);
    }
}
