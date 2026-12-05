package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Regola dell'utente del 05/12/2026: ogni pulsante ha un'icona e il suo testo non finisce con i tre puntini. Controlla i pulsanti dei
 * {@code .form} (proprietà {@code icon} o {@code setIcon} nel codice) e quelli costruiti a codice ({@code Icone.Imposta}, {@code setIcon}
 * o un'icona passata al costruttore), più le icone dei pulsanti dei dialoghi di {@link AppDialog}.
 */
class PulsantiIconeTest {

    private static final Path SORGENTI = Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto");
    /** Il titolo in testa alla finestra principale (apre le informazioni) è un'intestazione, non un comando. */
    private static final Set<String> SENZA_ICONA = Set.of("Principale.form#Bottone_Titolo");
    /** Classi che danno l'icona a modo loro: i dialoghi per identificativo, la Dashboard copia icona e testo dell'originale. */
    private static final Set<String> CLASSI_A_PARTE = Set.of("AppDialog.java", "GUI_Dashboard.java");

    private static List<Path> File(String estensione) throws IOException {
        try (Stream<Path> s = Files.list(SORGENTI)) {
            return s.filter(p -> p.toString().endsWith(estensione)).sorted().toList();
        }
    }

    @Test
    void ipulsantiDeiFormHannoUnIconaETestoSenzaPuntini() throws IOException {
        List<String> Errori = new ArrayList<>();
        Pattern Bottone = Pattern.compile("<Component class=\"javax.swing.JButton\" name=\"([^\"]+)\">(.*?)</Component>", Pattern.DOTALL);
        Pattern Testo = Pattern.compile("<Property name=\"text\" type=\"java.lang.String\" value=\"([^\"]*)\"");
        int Controllati = 0;
        for (Path f : File(".form")) {
            String s = Files.readString(f, StandardCharsets.UTF_8);
            Path j = f.resolveSibling(f.getFileName().toString().replace(".form", ".java"));
            String codice = Files.exists(j) ? Files.readString(j, StandardCharsets.UTF_8) : "";
            Matcher m = Bottone.matcher(s);
            while (m.find()) {
                String nome = m.group(1), corpo = m.group(2), chiave = f.getFileName() + "#" + nome;
                Controllati++;
                boolean icona = corpo.contains("name=\"icon\"") || codice.matches("(?s).*\\b" + Pattern.quote(nome) + "\\.setIcon\\(.*");
                if (!icona && !SENZA_ICONA.contains(chiave)) Errori.add(chiave + ": senza icona");
                Matcher t = Testo.matcher(corpo);
                if (t.find() && (t.group(1).trim().endsWith("...") || t.group(1).trim().endsWith("…"))) Errori.add(chiave + ": testo con i puntini");
            }
        }
        assertTrue(Controllati > 150, "pulsanti dei form letti: " + Controllati);
        assertTrue(Errori.isEmpty(), String.join("\n", Errori));
    }

    @Test
    void ipulsantiCostruitiACodiceHannoUnIconaETestoSenzaPuntini() throws IOException {
        List<String> Errori = new ArrayList<>();
        int Controllati = 0;
        Pattern Nuovo = Pattern.compile("(?:(\\w+)\\s*=\\s*)?new (?:javax\\.swing\\.)?JButton\\(([^;]*?)\\)\\s*[;,)]");
        for (Path f : File(".java")) {
            if (CLASSI_A_PARTE.contains(f.getFileName().toString())) continue;
            String s = Files.readString(f, StandardCharsets.UTF_8);
            Matcher m = Nuovo.matcher(s);
            while (m.find()) {
                String var = m.group(1), arg = m.group(2);
                //initComponents: l'icona la controlla il .form, ma un pulsante vuoto in una classe senza .form si controlla qui
                if (arg.isBlank() && Files.exists(f.resolveSibling(f.getFileName().toString().replace(".java", ".form")))) continue;
                Controllati++;
                int riga = s.substring(0, m.start()).split("\n", -1).length;
                String dove = f.getFileName() + ":" + riga;
                if (arg.matches("(?s).*\\.\\.\\.\"\\s*(:.*)?") || arg.contains("...\" :")) Errori.add(dove + ": testo con i puntini");
                boolean icona = arg.contains("Icone.") || arg.contains("Icon(")
                        || var != null && Pattern.compile("Icone\\.Imposta\\(\\s*" + var + "\\b|\\b" + var + "\\.setIcon\\(|Icona\\(\\s*" + var + "\\b").matcher(s).find();
                if (!icona) Errori.add(dove + ": " + (var == null ? "pulsante senza nome" : var) + " senza icona");
            }
        }
        assertTrue(Controllati > 80, "pulsanti a codice letti: " + Controllati);
        assertTrue(Errori.isEmpty(), String.join("\n", Errori));
    }

    @Test
    void iDialoghiDannoUnIconaAOgniPulsante() {
        assertEquals("Annulla", AppDialog.IconaAzione("cancel", "Annulla", AppDialog.ActionRole.SECONDARY));
        assertEquals("Annulla", AppDialog.IconaAzione("ok", "Chiudi", AppDialog.ActionRole.PRIMARY));
        assertEquals("Cestino", AppDialog.IconaAzione("continua", "Elimina chiave API", AppDialog.ActionRole.DANGER));
        assertEquals("Banana", AppDialog.IconaAzione("mark-scam", "Segna come SCAM", AppDialog.ActionRole.PRIMARY));
        assertEquals("Conferma", AppDialog.IconaAzione("yes", "Sì", AppDialog.ActionRole.PRIMARY));
        assertEquals("Annulla", AppDialog.IconaAzione("mantieni", "No, mantieni i prezzi attuali", AppDialog.ActionRole.SECONDARY));
        assertEquals("FrecciaSotto", AppDialog.IconaAzione("installa", "Chiudi e installa", AppDialog.ActionRole.PRIMARY));
        assertEquals("Scegli", AppDialog.IconaAzione("euro", "EURO", AppDialog.ActionRole.SECONDARY));
        //Ogni nome restituito ha il suo file
        for (String n : List.of("Annulla", "Cestino", "Banana", "Salva", "FrecciaSotto", "Upload", "Classifica", "Ripristina", "Aggiorna", "Unisci",
                "Catena", "Separa", "Invia", "Cerca", "ApriLink", "Modifica", "Nuovo", "PrezzoZero", "TraslaOrario", "PDF", "Conferma", "Scegli"))
            assertNotNull(PulsantiIconeTest.class.getResource("/Images/24_" + n + ".png"), n);
    }
}
