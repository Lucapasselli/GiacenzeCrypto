package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.toedter.calendar.JTextFieldDateEditor;
import java.awt.Color;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.UIManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Le date scritte dall'utente: {@link FunzioniDate#DataDigitata}, {@link FunzioniDate#GiornoDigitato} e {@link SelettoreData}. */
class SelettoreDataTest {

    private static final Path SORGENTI = Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto");

    private static String iso(SelettoreData s) {
        return s.getDate() == null ? null : new SimpleDateFormat("yyyy-MM-dd HH:mm").format(s.getDate());
    }

    /** Scrive nel campo ed esce, come fa l'utente. */
    private static SelettoreData scritto(String testo) {
        SelettoreData s = new SelettoreData();
        JTextFieldDateEditor campo = (JTextFieldDateEditor) s.getDateEditor();
        campo.setText(testo);
        campo.focusLost(null);
        return s;
    }

    /** La libreria scrive la data in nero fisso: sul fondo scuro del tema Scuro prende il colore del tema, sui fondi chiari resta nera. */
    @Test
    void laDataSiLeggeSuUnFondoScuro() {
        Object prima = UIManager.get("TextField.foreground");
        UIManager.put("TextField.foreground", new Color(0xE8E8E8));
        try {
            SelettoreData s = new SelettoreData();
            JTextFieldDateEditor campo = (JTextFieldDateEditor) s.getDateEditor();
            campo.setBackground(new Color(0x232323));
            s.setDate(new java.util.Date());
            assertEquals(new Color(0xE8E8E8), campo.getForeground(), "scelta dal calendario");
            campo.setText("30/02/2024");
            campo.caretUpdate(null);
            assertEquals(Color.RED, campo.getForeground(), "una data che non esiste resta rossa");
            s.setDate(new java.util.Date());
            campo.setBackground(Color.LIGHT_GRAY);
            assertEquals(Color.BLACK, campo.getForeground(), "il fondo chiaro messo dopo la data");
            s.setDate(new java.util.Date(0));
            assertEquals(Color.BLACK, campo.getForeground());
            campo.setBackground(new Color(0x232323));
            assertEquals(new Color(0xE8E8E8), campo.getForeground(), "il fondo scuro messo dopo la data");
        } finally {
            UIManager.put("TextField.foreground", prima);
        }
    }

    @ParameterizedTest
    @CsvSource({
        "01/02/2025, 2025-02-01", "1/2/2025, 2025-02-01", "01/02/25, 2025-02-01", "01-02-2025, 2025-02-01", "01.02.25, 2025-02-01",
        "2025-02-01, 2025-02-01", "' 01/02/2025 ', 2025-02-01", "29/02/2024, 2024-02-29", "31/12/9999, 9999-12-31"})
    void leFormeAccettate(String testo, String atteso) {
        assertEquals(atteso, FunzioniDate.GiornoDigitato(testo));
        SelettoreData s = scritto(testo);
        assertEquals(atteso + " 00:00", iso(s));
        assertEquals(FunzioniDate.DataItaliana(atteso), ((JTextFieldDateEditor) s.getDateEditor()).getText(),
                "uscendo dal campo si vede la data letta, con l'anno intero");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "30/02/2024", "01/02/0025", "0025-02-01", "01/02/2", "01/02/202", "13/13/2024", "2024-13-01", "01/02", "gennaio 2024",
        "01/02/2025 e oltre"})
    void leFormeRifiutate(String testo) {
        assertEquals("", FunzioniDate.GiornoDigitato(testo));
        assertNull(FunzioniDate.DataDigitata(testo));
        assertNull(iso(scritto(testo)), "mai un'altra data al posto di quella scritta");
    }

    @Test
    void lOra() {
        assertEquals("2024-01-15T10:05", FunzioniDate.DataDigitata("15/01/2024 10:05").toString());
        assertEquals("2024-01-15T10:05", FunzioniDate.DataDigitata("15/1/24 10.05").toString());
        assertEquals("2024-01-15T10:05", FunzioniDate.DataDigitata("2024-01-15 10:05:59").toString());
        assertEquals("2024-01-15T00:00", FunzioniDate.DataDigitata("15/01/2024").toString());
        assertNull(FunzioniDate.DataDigitata("15/01/2024 25:00"));
        assertNull(FunzioniDate.DataDigitata(null));
        assertEquals("", FunzioniDate.GiornoDigitato("15/01/2024 10:05"), "dove serve solo il giorno l'ora non si scarta in silenzio");
        assertEquals("", FunzioniDate.GiornoDigitato("15/01/2024 10.05"));
        assertEquals("", FunzioniDate.GiornoDigitato(null));
    }

    @Test
    void ilSelettoreMostraLaDataItalianaETieneLOra() throws Exception {
        SelettoreData s = new SelettoreData();
        assertNull(s.getDate(), "nasce vuoto");
        s.setDate(new SimpleDateFormat("yyyy-MM-dd HH:mm").parse("2025-12-31 18:30"));
        JTextFieldDateEditor campo = assertInstanceOf(JTextFieldDateEditor.class, s.getDateEditor());
        assertEquals("31/12/2025", campo.getText());
        assertEquals("2025-12-31 18:30", iso(s), "il giorno scelto non cambia, e l'ora che c'era resta");
        assertEquals("gg/mm/aaaa", campo.getToolTipText());
        s.setDateFormatString("dd/MM/yyyy");
        campo.setText("01/02/25");
        campo.focusLost(null);
        assertEquals("2025-02-01", iso(s).substring(0, 10), "anche dopo il formato impostato dalle maschere");
        s.setDateFormatString(null);
        campo.setText("01/02/25");
        campo.focusLost(null);
        assertEquals("2025-02-01", iso(s).substring(0, 10), "un formato nullo non rimette il lettore della libreria");
    }

    @Test
    void lUscitaDalCampoAvvisaUnaVoltaConLaDataGiusta() {
        SelettoreData s = new SelettoreData();
        List<Object> date = new ArrayList<>();
        s.addPropertyChangeListener("date", e -> date.add(new SimpleDateFormat("yyyy-MM-dd").format(e.getNewValue())));
        JTextFieldDateEditor campo = (JTextFieldDateEditor) s.getDateEditor();
        campo.setText("01/02/25");
        assertTrue(date.isEmpty(), "mentre si scrive non parte niente");
        campo.focusLost(null);
        assertEquals(List.of("2025-02-01"), date);
    }

    /** In una finestra di dialogo la data ha lo stesso carattere degli altri campi: una volta cresceva il doppio e si vedeva tagliata. */
    @Test
    void nelleFinestreLaDataHaIlCarattereDegliAltriCampi() {
        SelettoreData data = new SelettoreData();
        javax.swing.JTextField campo = new javax.swing.JTextField("prova");
        javax.swing.JPanel p = new javax.swing.JPanel();
        p.add(data);
        p.add(campo);
        MascheraUI.CaratteriDaDialogo(p);
        java.awt.Component scritta = data.getDateEditor().getUiComponent();
        assertEquals(campo.getFont().getSize2D(), scritta.getFont().getSize2D(), 0.6f);
        assertTrue(data.getPreferredSize().height >= scritta.getFontMetrics(scritta.getFont()).getHeight());
    }

    /** Un {@code JDateChooser} creato direttamente riporterebbe l'anno 25 e, nei form, NetBeans riscriverebbe il codice senza questa classe. */
    @Test
    void nessunSelettoreDellaLibreriaCreatoDirettamente() throws Exception {
        List<String> fuori = new ArrayList<>();
        int selettori = 0;
        try (Stream<Path> file = Files.list(SORGENTI)) {
            for (Path f : file.toList()) {
                String nome = f.getFileName().toString();
                if (nome.endsWith(".java")) {
                    for (String riga : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                        String r = riga.strip();
                        if (r.startsWith("*") || r.startsWith("/*") || r.startsWith("//")) continue;
                        if (r.matches(".*new (com\\.toedter\\.calendar\\.)?JDateChooser\\(.*")) fuori.add(nome + ": " + r);
                        if (r.contains("setDateFormatString(\"") && !r.contains("\"dd/MM/yyyy\"")) fuori.add(nome + ": " + r);
                    }
                } else if (nome.endsWith(".form")) {
                    String testo = Files.readString(f, StandardCharsets.UTF_8);
                    String[] pezzi = testo.split("<Component class=\"com\\.toedter\\.calendar\\.JDateChooser\"", -1);
                    for (int i = 1; i < pezzi.length; i++) {
                        selettori++;
                        String c = pezzi[i].substring(0, pezzi[i].indexOf("</Component>"));
                        if (!c.contains("new com.giacenzecrypto.giacenze_crypto.SelettoreData()") || c.contains("yyyy-MM-dd")) {
                            fuori.add(nome + ": " + c.substring(0, c.indexOf('>')));
                        }
                    }
                }
            }
        }
        assertTrue(selettori >= 4, "i selettori dei form non sono stati trovati: " + selettori);
        assertTrue(fuori.isEmpty(), String.join("\n", fuori));
    }
}
