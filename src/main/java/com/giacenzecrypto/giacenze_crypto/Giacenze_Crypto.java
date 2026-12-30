/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Project/Maven2/JavaApp/src/main/java/${packagePath}/${mainClassName}.java to edit this template
 */

package com.giacenzecrypto.giacenze_crypto;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.Color;
import java.awt.Font;
import java.io.File;
import java.net.URISyntaxException;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.plaf.FontUIResource;

public class Giacenze_Crypto {

    private static final float DEFAULT_FONT_SIZE = Principale_AspettoVista.NORMALI;
    /** Il programma è partito con {@code --fontSize}: vale più della scelta fatta nella pagina <i>Aspetto e programma</i>. */
    static boolean CaratteriDaComando = false;
    /** Il font incluso nel jar: vedi {@link FontApplicazione} per il perché non è un nome di sistema. */
    private static final String DEFAULT_FONT_FAMILY = FontApplicazione.FAMIGLIA;

    /**
     * Punto di ingresso dell'applicazione: interpreta gli argomenti a riga di comando (vedi {@code CLAUDE.md}
     * per l'elenco completo — {@code --NoJarPath}, {@code --workdir}, {@code --workInRisorse}, {@code --risorse},
     * {@code --debug}, {@code --fontSize}, {@code --fontFamily}), imposta i percorsi in {@link VarStatiche},
     * applica il tema FlatLaf e le impostazioni di font globali, quindi apre la finestra {@link Principale}.
     * @param args argomenti a riga di comando
     */
    public static void main(String[] args) {

        //Il programma ragiona in ora italiana: ID, date e importazioni da API usano Europe/Rome (FunzioniDate), ma l'import
        //CSV generico, CcxtInterop e Principale.Funzioni_Date_ConvertiDatainLong usavano il fuso del PC. Su un PC con un altro
        //fuso lo stesso scambio arrivava dal CSV e dall'API con ore diverse (doppioni, anno sbagliato vicino al 31/12, bug M23).
        //Per primo, prima di qualunque data: su un PC italiano non cambia nulla
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Rome"));

        System.out.println("user.dir : " + System.getProperty("user.dir"));
        //Dopo un riavvio chiesto dall'utente (cambio di tema) il processo precedente sta ancora chiudendo i database: si
        //aspetta la sua fine prima di toccare la directory di lavoro (vedi RiavvioProgramma), ma dopo aver mostrato lo splash,
        //che legge solo font e logo dalle risorse. Senza, la chiusura può durare decine di secondi senza niente a video
        RiavvioProgramma.Avvio avvio = RiavvioProgramma.Leggi(args);
        VarStatiche.ArgomentiAvvio = avvio.puliti();
        VarStatiche.setPathRisorse(getJarPath() + "/");

        //Prima passata: solo gli argomenti che servono a localizzare il logo. Tutto il resto (--debug,
        //--workdir, i font...) è rimandato alla seconda passata, perché lo splash deve comparire il
        //prima possibile e queste opzioni costano tempo (attese, creazione di cartelle, dialoghi).
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--risorse") && i + 1 < args.length
                    && args[i + 1].charAt(args[i + 1].length() - 1) == '/') {
                VarStatiche.setPathRisorse(args[i + 1]);
            }

            if (args[i].equals("--NoJarPath")) {
                VarStatiche.setPathRisorse("./");
            }
        }

        //Prima di qualunque cosa vada a video: lo splash disegna il proprio testo da sé, con il font
        //dell'applicazione, e la finestra principale lo eredita dal Look&Feel più avanti.
        FontApplicazione.Registra();

        //Prima operazione visibile del programma: da qui in poi l'utente ha qualcosa a video mentre
        //proseguono l'apertura del database e la costruzione della finestra principale.
        SplashAvvio.mostra();
        if (avvio.pid() > 0) {
            //Il testo deve stare nella barra (220 px): "Riavvio in corso... 120 s" ci sta, le frasi più lunghe no
            RiavvioProgramma.Attendi(avvio.pid(), RiavvioProgramma.ATTESA_MASSIMA_SECONDI,
                    s -> SplashAvvio.messaggio(s == 0 ? "Riavvio in corso..." : "Riavvio in corso... " + s + " s"));
        }

        float fontSize = DEFAULT_FONT_SIZE;
        String fontFamily = DEFAULT_FONT_FAMILY;

        //Seconda passata: tutti gli altri argomenti.
        for (int i = 0; i < args.length; i++) {
            System.out.println(args[i]);

            if (args[i].equals("--debug")) {
                apriFinestraLog();
            }

            if (args[i].equalsIgnoreCase("--workdir") && i + 1 < args.length
                    && args[i + 1].charAt(args[i + 1].length() - 1) == '/') {
                setWorkDir(args[i + 1]);
            }

            if (args[i].equalsIgnoreCase("--workInRisorse")) {
                setWorkDir(VarStatiche.getPathRisorse());
            }

            if (args[i].equalsIgnoreCase("--fontSize") && i + 1 < args.length) {
                try {
                    fontSize = Float.parseFloat(args[i + 1].replace(",", "."));
                    CaratteriDaComando = true;
                } catch (NumberFormatException ex) {
                    System.err.println("Valore non valido per --fontSize: " + args[i + 1]);
                }
            }

            if (args[i].equalsIgnoreCase("--fontFamily") && i + 1 < args.length) {
                fontFamily = args[i + 1];
            }
        }

        //Il profilo utente (ProfiliUtente) va scelto qui, prima di Fase.DATABASE: lo splash legge avvio.tempi.db dalla
        //cartella del profilo e subito dopo si aprono i database. Un profilo chiesto con --profilo che non esiste ferma il
        //programma: ripiegare sul predefinito aprirebbe in silenzio il contribuente sbagliato
        ProfiliUtente.Scelta sceltaProfilo = ProfiliUtente.Risolvi(VarStatiche.getCartellaComune(), ProfiliUtente.DaArgomenti(avvio.puliti()));
        if (sceltaProfilo.errore() != null) {
            SplashAvvio.chiudi();
            Dialoghi.showMessageDialog(null, sceltaProfilo.errore(), "Profilo", JOptionPane.WARNING_MESSAGE);
            System.exit(0);
        }
        VarStatiche.setCartellaProfilo(ProfiliUtente.CartellaDi(VarStatiche.getCartellaComune(), sceltaProfilo.profilo()));
        ProfiliUtente.ImpostaAperto(sceltaProfilo.profilo(), sceltaProfilo.avviso());

        System.out.println("Path Risorse : " + VarStatiche.getPathRisorse());
        System.out.println("Cartella comune : " + VarStatiche.getCartellaComune());
        //Solo l'id: il nome di un profilo può essere quello di una persona e il log si invia all'autore
        System.out.println("Profilo : " + sceltaProfilo.profilo().id());

        //Da qui in poi la barra dello splash segue le fasi dell'avvio. La prima fase va dichiarata
        //dopo la lettura degli argomenti: solo adesso la directory di lavoro è quella definitiva, ed
        //è da lì che SplashAvvio legge i tempi dell'avvio precedente per pesare la barra.
        SplashAvvio.fase(SplashAvvio.Fase.DATABASE);

        //Un file .mv.db danneggiato non termina più la sessione da solo: RecuperoDatabase chiede se spostarlo
        //e ne crea uno nuovo. Il dialogo qui sotto resta per tutti gli altri errori (lock, versione, tabelle)
        RecuperoDatabase.Esito esitoDatabase = RecuperoDatabase.apri();
        if (esitoDatabase == RecuperoDatabase.Esito.RIFIUTATO || esitoDatabase == RecuperoDatabase.Esito.SEGNALATO) {
            SplashAvvio.chiudi();
            System.exit(0);
        }
        if (esitoDatabase != RecuperoDatabase.Esito.APERTO) {
            //Lo splash va chiuso prima del dialogo, altrimenti resterebbe sospeso sopra di esso.
            SplashAvvio.chiudi();
            //Con i profili il blocco su prezzi.mv.db arriva dopo che i database del profilo si sono aperti: si chiudono
            //prima di uscire, invece di lasciarli al System.exit
            DatabaseH2.ChiudiConnessioniAperte();
            //C5: distingue il lock da un'altra sessione (H2 error code 90020) da qualsiasi altro
            //errore di connessione (DB corrotto, disco pieno, versione H2 incompatibile...), che
            //altrimenti veniva mascherato dallo stesso messaggio fuorviante
            String messaggio;
            if (DatabaseH2.isErroreDatabaseGiaAperto()) {
                //I database del profilo si aprono prima di prezzi.mv.db, che è comune: se il blocco è su prezzi, il
                //programma è aperto con un altro profilo (si apre un profilo per volta)
                messaggio = RecuperoDatabase.FILE_PREZZI.equals(DatabaseH2.getFileDatabaseInErrore())
                        ? "Attenzione, il programma è già aperto con un altro profilo.\nSi può aprire un profilo per volta, questa sessione verrà terminata."
                        : "Attenzione, è già aperta un'altra sessione del programma, questa verrà terminata!!";
            } else {
                messaggio = "Attenzione, non è stato possibile aprire il database, questa sessione verrà terminata!!\n"
                        + "Dettaglio errore: " + DatabaseH2.getUltimaEccezioneConnessione();
            }
            Dialoghi.showConfirmDialog(
                    null,
                    messaggio,
                    "Attenzione",
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null
            );
            System.exit(0);
        }

        //Da qui in poi lo splash è a video: se il main thread muore per un'eccezione non c'è più nessuno
        //che possa chiuderlo e, siccome una JWindow visibile tiene viva la JVM, il programma resterebbe
        //appeso su uno splash non chiudibile. Prima di questa modifica non esisteva ancora nessuna
        //finestra e un'eccezione qui terminava semplicemente il processo.
        try {
            SplashAvvio.fase(SplashAvvio.Fase.AMBIENTE);
            LoggerGC.init();
            LoggerGC.installaLogPulsantiGlobale();
            LoggerGC.installaLogFinestre();

            //Profilo appena creato come copia o da un backup: prima il backup iniziale (movimenti, opzioni, documenti...),
            //poi le preferenze copiate dal profilo di origine, che aggiungono solo quello che il backup non ha (il tema
            //compreso, quindi prima di leggerlo). Poi lo si segna come ultimo aperto: solo qui, a database aperti, perché un
            //processo che perde il lock non deve cambiarlo
            if (ProfiliUtente.HaRipristinoIniziale(VarStatiche.getCartellaProfilo())) {
                //Il ripristino allunga questo avvio: i suoi tempi non devono pesare la barra dei prossimi
                SplashAvvio.tempiNonAttendibili();
                ProfiliUtente.AggiungiAvvisoAvvio(ProfiliUtente.ApplicaRipristinoIniziale(VarStatiche.getCartellaProfilo()));
            }
            //Va chiesto prima delle preferenze copiate, che riempiono le opzioni, e la scelta va scritta dopo, per non passare davanti a quella copiata
            boolean archivioNuovo = DeduzioneCommissioni.ArchivioNuovo();
            ProfiliUtente.ApplicaSemina(VarStatiche.getCartellaProfilo());
            if (archivioNuovo) DeduzioneCommissioni.ScegliPerUnArchivioNuovo();
            ProfiliUtente.SegnaAperto(VarStatiche.getCartellaComune(), ProfiliUtente.Aperto().id());

            Principale.tema = DatabaseH2.Opzioni_Leggi("Tema");
            if (Principale.tema == null) {
                Principale.tema = "Chiaro";
            }
            AppDialog.TemaPronto = true;

            if (!CaratteriDaComando) fontSize = Principale_AspettoVista.CaratteriScelti();
            impostaFontGlobale(fontFamily, fontSize);
        } catch (Throwable t) {
            SplashAvvio.chiudi();
            t.printStackTrace();
            Dialoghi.showConfirmDialog(
                    null,
                    "Attenzione, errore durante l'avvio del programma, questa sessione verrà terminata!!\n"
                            + "Dettaglio errore: " + t,
                    "Attenzione",
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null
            );
            System.exit(1);
        }

        //A6: la costruzione della GUI Swing va fatta sull'Event Dispatch Thread, non sul main thread
        SwingUtilities.invokeLater(() -> {
            try {
                //Va registrata PRIMA di installare il Look&Feel, e una volta sola: è un registro
                //statico globale di FlatLaf, quindi vale anche per il cambio tema a caldo di
                //Principale. Carica src/main/resources/Temi/FlatDarkLaf.properties, che alza il
                //contrasto rispetto al tema di serie (sfondo #3c3f41 e testo #bbb, grigio su grigio).
                FlatLaf.registerCustomDefaultsSource("Temi");
                //Le etichette (anche quelle dei dialoghi e dei renderer) disegnano le emoji, che Noto Sans non ha
                UIManager.put("LabelUI", EtichettaEmojiUI.class.getName());
                if (Principale.tema.equalsIgnoreCase("Scuro")) {
                    UIManager.setLookAndFeel(new FlatDarkLaf());
                    Tabelle.verdeScuro = new Color(145, 255, 143);
                    Tabelle.rosso = new Color(255, 133, 133);
                    Tabelle.Rosso = "FFA07A";
                    Tabelle.Verde = "9ACD32";
                    ImpostaColoriSelezione(Tabelle.selezioneScura, Color.WHITE);
                } else if (FlatTemaBluLaf.is(Principale.tema)) {
                    //Tema chiaro con la tavolozza blu notte: per icone, righe e dialoghi vale come
                    //il chiaro (nessun confronto nel codice è con "Chiaro", solo con "Scuro")
                    UIManager.setLookAndFeel(new FlatTemaBluLaf());
                    FlatTemaBluLaf.ImpostaColoriTabelle();
                    ImpostaColoriSelezione(Tabelle.selezione, Color.WHITE);
                } else {
                    UIManager.setLookAndFeel(new FlatLightLaf());
                    Tabelle.verdeScuro = new Color(27, 94, 32);
                    Tabelle.rosso = new Color(198, 40, 40);
                    ImpostaColoriSelezione(Tabelle.selezione, Color.WHITE);
                }
                //Le icone dell'applicazione sono nere: sullo sfondo scuro vanno ridisegnate in chiaro
                Icone.InizializzaTema(Principale.tema.equalsIgnoreCase("Scuro"));
            } catch (UnsupportedLookAndFeelException ex) {
                LoggerGC.ScriviErrore(ex);
            }

            //Il finally garantisce che lo splash sparisca anche se la costruzione della finestra
            //principale fallisce (il costruttore di Principale intercetta e ingoia le eccezioni):
            //senza, resterebbe a video uno splash impossibile da chiudere.
            try {
                Principale g = new Principale();

                String finestraLarghezza = DatabaseH2.Opzioni_Leggi("Finestra_Larghezza");
                String finestraAltezza = DatabaseH2.Opzioni_Leggi("Finestra_Altezza");
                String finestraMassimizzata = DatabaseH2.Opzioni_Leggi("Finestra_Massimizzata");

                if (finestraLarghezza != null && finestraAltezza != null) {
                    try {
                        g.setSize(Integer.parseInt(finestraLarghezza), Integer.parseInt(finestraAltezza));
                    } catch (NumberFormatException ex) {
                        g.pack();
                    }
                } else {
                    g.pack();
                }

                //La finestra può risultare più grande dello schermo per due strade diverse, ed entrambe
                //si vedono davvero: le dimensioni salvate vengono da un monitor più grande (o da un'altra
                //macchina, via ripristino di un backup), oppure è pack() a chiederne più di quante ce ne
                //siano — il layout di questa finestra è largo, e su uno schermo piccolo o su una macchina
                //virtuale non ci sta. In tutti e due i casi il risultato era una finestra con i bordi e i
                //pulsanti fuori dallo schermo, quindi non ridimensionabile con il mouse.
                //getMaximumWindowBounds è la misura giusta perché toglie già la barra delle applicazioni.
                java.awt.Rectangle schermo =
                        java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
                boolean nonCiSta = g.getWidth() > schermo.width || g.getHeight() > schermo.height;
                if (nonCiSta) {
                    //Si riduce comunque la dimensione "da finestra", non solo lo stato: è quella che
                    //l'utente si ritrova quando toglie la massimizzazione.
                    g.setSize(Math.min(g.getWidth(), schermo.width), Math.min(g.getHeight(), schermo.height));
                }

                g.setLocationRelativeTo(null);

                //Se non ci sta si massimizza e se ne occupa il sistema, che sa gestire barra delle
                //applicazioni, scalatura e monitor multipli meglio di qualunque calcolo fatto qui.
                if (nonCiSta || "true".equalsIgnoreCase(finestraMassimizzata)) {
                    g.setExtendedState(java.awt.Frame.MAXIMIZED_BOTH);
                }

                g.setVisible(true);
            } finally {
                SplashAvvio.chiudi();
            }
        });
    }

    private static void impostaFontGlobale(String fontFamily, float size) {
        Font uiFont = new Font(fontFamily, Font.PLAIN, Math.round(size));

        //new Font() su una famiglia assente non lancia niente: ripiega in silenzio sul font logico
        //Dialog, che il sistema risolve come gli pare. Era esattamente il difetto che FontApplicazione
        //è nata per chiudere, quindi qui va reso visibile invece che intercettato con un catch che
        //non scatta mai. Non è un errore fatale: succede solo con un --fontFamily inesistente.
        if (!fontFamily.equalsIgnoreCase(uiFont.getFamily(java.util.Locale.ROOT))) {
            System.err.println("Attenzione: il font '" + fontFamily + "' non è disponibile, "
                    + "il sistema userà al suo posto '" + uiFont.getFamily(java.util.Locale.ROOT) + "'");
        }

        UIManager.put("defaultFont", new FontUIResource(uiFont));
        System.out.println("Font globale impostato: " + uiFont.getFontName() + " size=" + size);
    }

    /**
     * Imposta i colori di selezione (il blu accent dei dialog) a livello di Look&amp;Feel per
     * tabelle, liste e combobox, così da avere un'unica evidenziazione coerente in tutta l'interfaccia.
     * Per le tabelle vale anche su quelle senza renderer personalizzato; i renderer di {@link Tabelle}
     * usano comunque {@link Tabelle#SfondoSelezione(int)} per lo sfondo (che alterna riga pari/dispari),
     * quindi qui per loro conta soprattutto il <em>foreground</em>, che il {@code super} legge da qui.
     * Le varianti {@code selectionInactive*} evitano che una tabella non a fuoco sbiadisca la selezione.
     */
    private static void ImpostaColoriSelezione(Color sfondo, Color testo) {
        UIManager.put("Table.selectionBackground", sfondo);
        UIManager.put("Table.selectionForeground", testo);
        UIManager.put("Table.selectionInactiveBackground", sfondo);
        UIManager.put("Table.selectionInactiveForeground", testo);
        UIManager.put("List.selectionBackground", sfondo);
        UIManager.put("List.selectionForeground", testo);
        UIManager.put("List.selectionInactiveBackground", sfondo);
        UIManager.put("List.selectionInactiveForeground", testo);
        UIManager.put("ComboBox.selectionBackground", sfondo);
        UIManager.put("ComboBox.selectionForeground", testo);
    }

    private static String getHomeUtente() {
        String home = System.getProperty("user.home");
        System.out.println("Trovata Home user.home : " + home);
        if (home == null || home.isBlank()) {
            home = System.getenv("HOME");
            System.out.println("Trovata Home HOME : " + home);
        }
        if (home == null || home.isBlank()) {
            home = new File(".").getAbsolutePath();
            System.out.println("Home non trovata : " + home);
        }
        return home;
    }

    private static void setWorkDir(String workingDir) {

        workingDir = workingDir.replace("HOME", getHomeUtente());

        File dir = new File(workingDir);

        if (dir.getPath().contains("..") || dir.getPath().contains(";") || dir.getPath().contains("|")) {
            SplashAvvio.chiudi();
            Dialoghi.showConfirmDialog(
                    null,
                    "Attenzione! il parametro passato a --workdir '" + workingDir + "' non è valido!\n Il Programma verrà terminato.",
                    "Attenzione",
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null
            );
            System.exit(1);
        }

        if (dir.isFile()) {
            SplashAvvio.chiudi();
            Dialoghi.showConfirmDialog(
                    null,
                    "Attenzione! il parametro passato a --workdir '" + workingDir + "' non è un file e non una directory!\n Il Programma verrà terminato.",
                    "Attenzione",
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null
            );
            System.exit(1);
        }

        if (!dir.exists()) {
            boolean created = dir.mkdirs();
            if (!created) {
                SplashAvvio.chiudi();
                Dialoghi.showConfirmDialog(
                        null,
                        "Attenzione! non è possibile creare la directory specificata : '" + workingDir + "'\n Il Programma verrà terminato.",
                        "Attenzione",
                        JOptionPane.DEFAULT_OPTION,
                        JOptionPane.INFORMATION_MESSAGE,
                        null
                );
                System.exit(1);
            }
        }

        if (!dir.canWrite()) {
            System.err.println("La directory specificata non è scrivibile: " + dir.getAbsolutePath());
            SplashAvvio.chiudi();
            Dialoghi.showConfirmDialog(
                    null,
                    "Attenzione! La directory specificata : '" + workingDir + "' non è scrivibile\n Il Programma verrà terminato.",
                    "Attenzione",
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null
            );
            System.exit(1);
        }

        VarStatiche.setWorkingDirectory(workingDir);
    }

    private static String getJarPath() {
        try {
            return new File(
                    Funzioni.class.getProtectionDomain()
                            .getCodeSource()
                            .getLocation()
                            .toURI()
            ).getParentFile().toPath().toString();
        } catch (URISyntaxException e) {
            Dialoghi.showConfirmDialog(
                    null,
                    "Attenzione! non è possibile recuperare la path del file Jar principale!\n Il Programma verrà terminato.",
                    "Attenzione",
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null
            );
            System.exit(1);
            return null;
        }
    }

    /**
     * Apre la finestra dei log dell'opzione {@code --debug}, e ritorna solo quando è a video:
     * quello che l'opzione serve a mostrare è il log dell'avvio che segue (connessione al
     * database, tema, font, costruzione della finestra principale).
     */
    private static void apriFinestraLog() {
        try {
            //A6: Download è un JDialog, quindi va costruito e mostrato sull'Event Dispatch Thread.
            //Qui siamo nel ciclo di lettura degli argomenti di main(), cioè sul main thread e
            //prima dell'invokeLater che avvolge il resto della GUI: senza questo blocco l'intera
            //costruzione avveniva fuori dall'EDT. Residuo sfuggito alla correzione A6 originale.
            //
            //invokeAndWait e non invokeLater: con invokeLater main() proseguirebbe subito e la
            //finestra potrebbe aprirsi dopo che l'avvio ha già prodotto il log da mostrare.
            //Non blocca a lungo perché NoModale() rende il dialogo MODELESS: se non lo fosse
            //(Download nasce modale) setVisible bloccherebbe l'EDT e l'avvio si pianterebbe.
            SwingUtilities.invokeAndWait(() -> {
                Download progress = new Download();
                progress.Titolo("Finestra dei Log");
                progress.SetLabel("Finestra dei Log");
                progress.NascondiInterrompi();
                progress.NascondiBarra();
                progress.NoModale();
                progress.setVisible(true);
            });
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            LoggerGC.ScriviErrore(ex);
        } catch (java.lang.reflect.InvocationTargetException ex) {
            //LoggerGC.init() non è ancora stato chiamato: ScriviErrore scrive comunque su System.err
            LoggerGC.ScriviErrore(ex);
        }
    }
}