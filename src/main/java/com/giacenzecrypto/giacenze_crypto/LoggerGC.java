package com.giacenzecrypto.giacenze_crypto;

import java.awt.AWTEvent;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Deque;
import java.util.logging.*;
import javax.swing.AbstractButton;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;

public class LoggerGC {
    private static final Logger logger = Logger.getLogger(LoggerGC.class.getName());

    //Nome dell'operazione "grossa" avviata dall'utente (RW, Aggiorna Tutto, ...) attualmente in corso
    //sul thread chiamante, usato da ScriviErrore per dire da dove viene un errore anche quando il
    //chiamante diretto (poche righe più su nello stack) non lo dice da solo. E' un ThreadLocal, non uno
    //stato globale: ogni thread di sfondo lanciato da un'operazione deve aprirla di nuovo lui stesso
    //(non si propaga da solo dal thread che lo lancia), ed è uno stack (non un singolo valore) per
    //permettere a un'operazione di aprirne un'altra annidata senza perdere quella esterna alla chiusura.
    private static final ThreadLocal<Deque<String>> operazioneCorrente = ThreadLocal.withInitial(ArrayDeque::new);

    /**
     * Segna l'inizio, sul thread corrente, di un'operazione "grossa" avviata dall'utente (es. "RW",
     * "Aggiorna Tutto"), cosi' che {@link #ScriviErrore} possa citarla. Va sempre accoppiata a una
     * {@link #chiudiOperazione()} in un blocco {@code finally}. Un thread di sfondo lanciato da
     * un'operazione non la eredita automaticamente: va aperta di nuovo esplicitamente all'inizio del
     * suo {@code run()}.
     * @param nome nome dell'operazione, mostrato cosi' com'e' nei log di errore
     */
    public static void apriOperazione(String nome) {
        operazioneCorrente.get().push(nome);
    }

    /** Chiude l'operazione piu' recente aperta con {@link #apriOperazione} sul thread corrente. */
    public static void chiudiOperazione() {
        Deque<String> pila = operazioneCorrente.get();
        if (!pila.isEmpty()) pila.pop();
    }

    /** @return l'operazione piu' recente aperta sul thread corrente, o {@code null} se nessuna e' aperta */
    private static String operazioneCorrenteStringa() {
        Deque<String> pila = operazioneCorrente.get();
        return pila.isEmpty() ? null : pila.peek();
    }

    /**
     * Registra un listener AWT globale che logga (a INFO) la pressione di ogni pulsante/voce di menu/
     * checkbox dell'applicazione, senza dover agganciare ogni singolo {@code ActionListener}: passano
     * da qui anche i pulsanti delle finestre di dialogo ({@link AppDialog}, usata da {@link Messaggi}),
     * perche' sono {@link AbstractButton} veri. Va chiamato una sola volta, il prima possibile in avvio
     * (dopo {@link #init()}).
     * <p><b>Attenzione, non ovvio</b>: si aggancia su {@code AWTEvent.MOUSE_EVENT_MASK}, non
     * {@code ACTION_EVENT_MASK} — verificato empiricamente (non si trova nella documentazione
     * ufficiale) che gli {@code ActionEvent} di Swing (bottone premuto, voce di menu scelta) non
     * passano mai dal listener AWT globale: {@code AbstractButton.fireActionPerformed} chiama i
     * propri {@code ActionListener} direttamente, senza passare dalla coda eventi che il listener
     * globale osserva. Il rilascio del mouse (`MOUSE_RELEASED`), invece, e' un evento AWT vero e
     * passa sempre di li' — e per costruzione precede sempre l'{@code ActionEvent} che genera,
     * quindi e' un proxy affidabile. Copre i click col mouse (compresi i {@code JMenuItem} nei
     * popup) ma non l'attivazione da tastiera (Invio/Spazio su un pulsante con il focus, incluso il
     * pulsante di default di un {@link AppDialog}), che non genera nessun {@code MouseEvent}.
     */
    public static void installaLogPulsantiGlobale() {
        Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
            if (!(event instanceof MouseEvent me)) return;
            if (me.getID() != MouseEvent.MOUSE_RELEASED) return;
            if (!(me.getSource() instanceof AbstractButton pulsante)) return;
            if (!pulsante.contains(me.getPoint())) return;
            //Già registrato dal suo ActionListener (finestre aperte, vedi installaLogFinestre) o dal dialogo stesso (AppDialog)
            if (pulsante.getClientProperty(PROPRIETA_REGISTRATO) != null) return;
            if (SwingUtilities.getWindowAncestor(pulsante) instanceof AppDialog) return;
            String nome = pulsante.getText();
            //Molti pulsanti generati da NetBeans hanno l'etichetta in HTML (a-capo, grassetto): qui
            //serve solo il testo per il log, non la formattazione.
            if (nome != null) nome = nome.replaceAll("<[^>]+>", " ").trim().replaceAll("\\s+", " ");
            if (nome == null || nome.isBlank()) nome = pulsante.getClass().getSimpleName();
            logger.info("[Pulsante] " + nome);
        }, AWTEvent.MOUSE_EVENT_MASK);
    }

    /** Segna un pulsante a cui {@link #installaLogFinestre} ha già agganciato il suo listener. */
    private static final String PROPRIETA_REGISTRATO = "LoggerGC.registrato";

    /** Per un pulsante il cui testo non deve finire nel log, come quello con il nome di un profilo. */
    static void NonRegistrare(AbstractButton b) {
        b.putClientProperty(PROPRIETA_REGISTRATO, Boolean.TRUE);
    }

    /**
     * Le finestre fatte a mano ({@code GUI_*}, {@code Principale}) non passano da {@link AppDialog}, che registra da sé la risposta:
     * qui, all'apertura di ogni finestra, si aggancia a ogni pulsante e casella un {@code ActionListener} che scrive nel log il
     * titolo della finestra, il testo del pulsante e, per le caselle, lo stato. L'{@code ActionEvent} arriva anche da tastiera
     * (Invio sul pulsante predefinito, Spazio), che il log col mouse di {@link #installaLogPulsantiGlobale} non vede. Si registra
     * anche la chiusura con la X. I componenti aggiunti dopo l'apertura restano al log col mouse. Mai il testo dei campi, e il
     * testo fra virgolette dei titoli è nascosto ({@link AppDialog#SenzaVirgolette}).
     */
    public static void installaLogFinestre() {
        Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
            if (!(event instanceof WindowEvent we)) return;
            Window w = we.getWindow();
            if (w instanceof AppDialog) return;
            try {
                if (we.getID() == WindowEvent.WINDOW_OPENED) {
                    AgganciaPulsanti(w, w);
                } else if (we.getID() == WindowEvent.WINDOW_CLOSING) {
                    String t = TitoloFinestra(w);
                    if (!t.isEmpty()) logger.info("[Finestra] " + t + " -> chiusa con la X");
                }
            } catch (RuntimeException ex) {
                //Il log non deve mai disturbare la finestra
            }
        }, AWTEvent.WINDOW_EVENT_MASK);
    }

    private static void AgganciaPulsanti(java.awt.Container c, Window w) {
        for (java.awt.Component figlio : c.getComponents()) {
            if (figlio instanceof AbstractButton b && b.getClientProperty(PROPRIETA_REGISTRATO) == null) {
                b.putClientProperty(PROPRIETA_REGISTRATO, Boolean.TRUE);
                b.addActionListener(e -> {
                    try {
                        //Solo i clic e i tasti dell'utente: un doClick() fatto dal programma dentro un altro gestore non è una scelta
                        AWTEvent ev = java.awt.EventQueue.getCurrentEvent();
                        boolean utente = ev instanceof MouseEvent me ? me.getSource() == b
                                : ev instanceof java.awt.event.KeyEvent ke && (ke.getSource() == b
                                || (b instanceof javax.swing.JButton jb && jb.isDefaultButton()));
                        if (!utente) return;
                        String nome = b.getText();
                        if (nome != null) nome = nome.replaceAll("<[^>]+>", " ").trim().replaceAll("\\s+", " ");
                        if (nome == null || nome.isBlank()) nome = b.getToolTipText() != null ? b.getToolTipText() : b.getClass().getSimpleName();
                        String riga = "[Pulsante] " + TitoloFinestra(w) + " -> \"" + AppDialog.SenzaVirgolette(nome) + "\"";
                        if (b instanceof javax.swing.JToggleButton) riga += " = " + (b.isSelected() ? "si" : "no");
                        logger.info(riga);
                    } catch (RuntimeException ex) {
                        //niente
                    }
                });
            }
            if (figlio instanceof java.awt.Container sotto) AgganciaPulsanti(sotto, w);
        }
    }

    private static String TitoloFinestra(Window w) {
        //Il titolo della finestra principale contiene il nome del profilo aperto, che non va mai nel log
        if (w instanceof Principale) return "Finestra principale";
        String t = w instanceof java.awt.Dialog d ? d.getTitle() : w instanceof java.awt.Frame f ? f.getTitle() : null;
        return t == null ? "" : AppDialog.SenzaVirgolette(t);
    }

    private static FileHandler fileHandler;

    // Stream opzionali separati per out e err
    private static OutputStream textPaneOutStream = null;
    private static OutputStream textPaneErrStream = null;

    /**
     * Inizializza il logger applicativo: rimuove gli handler di default della console, configura un
     * {@link FileHandler} rotativo su {@code GiacenzeCrypto.log} (5MB max, 3 backup, in append), e reindirizza
     * {@link System#out}/{@link System#err} verso il file di log (oltre che verso i loro stream originali).
     */
    public static void init() {
        try {
            // Rimuove gli handler predefiniti della console di java.util.logging
            Logger rootLogger = Logger.getLogger("");
            Handler[] handlers = rootLogger.getHandlers();
            for (Handler handler : handlers) {
                rootLogger.removeHandler(handler);
            }

            // Log rotativo: 5 MB max, 3 file di backup, append attivo
            fileHandler = new FileHandler(
                    VarStatiche.getCartellaProfilo() + "GiacenzeCrypto.log",
                    5 * 1024 * 1024,
                    6,
                    true
            );
            fileHandler.setFormatter(new SimpleMessageFormatter());
            fileHandler.setLevel(Level.ALL);

            logger.addHandler(fileHandler);
            logger.setUseParentHandlers(false);
            logger.setLevel(Level.ALL);

            // Reindirizza System.out e System.err
            redirectSystemStreams();

        } catch (IOException e) {
            System.err.println("Errore nell'inizializzazione del logger: " + e.getMessage());
        }
    }

    /**
     * Attiva l'inoltro di {@link System#out} verso un {@link JTextPane} (usato dalla finestra di log a video).
     * @param textPane componente su cui mostrare l'output
     */
    public static void enableTextPaneOut(JTextPane textPane) {
        textPaneOutStream = new TextPaneOutputStream(textPane);
    }
    /** Disattiva l'inoltro di {@link System#out} verso il {@link JTextPane} eventualmente attivato con {@link #enableTextPaneOut}. */
    public static void disableTextPaneOut() {
        textPaneOutStream = null;
    }

    /**
     * Attiva l'inoltro di {@link System#err} verso un {@link JTextPane} (usato dalla finestra di log a video).
     * @param textPane componente su cui mostrare l'output
     */
    public static void enableTextPaneErr(JTextPane textPane) {
        textPaneErrStream = new TextPaneOutputStream(textPane);
    }
    /** Disattiva l'inoltro di {@link System#err} verso il {@link JTextPane} eventualmente attivato con {@link #enableTextPaneErr}. */
    public static void disableTextPaneErr() {
        textPaneErrStream = null;
    }

    private static void redirectSystemStreams() {
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;

        // STDOUT
        System.setOut(new PrintStream(new OutputStream() {
            /** Inoltra il byte allo stream originale e, se attivo, al {@link JTextPane} di output. */
            @Override
            public void write(int b) throws IOException {
                originalOut.write(b);
                //logger.info(String.valueOf((char) b));
                if (textPaneOutStream != null) textPaneOutStream.write(b);
            }
            /** Inoltra i byte allo stream originale, li registra nel log come {@code INFO} e, se attivo, li inoltra al {@link JTextPane} di output. */
            @Override
            public void write(byte[] b, int off, int len) throws IOException {
                originalOut.write(b, off, len);
                String msg = new String(b, off, len);
                logger.info(msg.trim());
                if (textPaneOutStream != null) textPaneOutStream.write(b, off, len);
            }
        }, true));

        // STDERR
        System.setErr(new PrintStream(new OutputStream() {
            /** Inoltra il byte allo stream originale e, se attivo, al {@link JTextPane} di errore. */
            @Override
            public void write(int b) throws IOException {
                originalErr.write(b);
                //logger.severe(String.valueOf((char) b));
                if (textPaneErrStream != null) textPaneErrStream.write(b);
            }
            /** Inoltra i byte allo stream originale, li registra nel log come {@code SEVERE} e, se attivo, li inoltra al {@link JTextPane} di errore. */
            @Override
            public void write(byte[] b, int off, int len) throws IOException {
                originalErr.write(b, off, len);
                String msg = new String(b, off, len);
                logger.severe(msg.trim());
                if (textPaneErrStream != null) textPaneErrStream.write(b, off, len);
            }
        }, true));
    }

    /**
     * Registra un messaggio informativo, prefissato dal nome della funzione chiamante.
     * @param message messaggio da registrare
     * @param funzione nome della funzione/contesto chiamante, mostrato tra parentesi quadre
     */
    public static void logInfo(String message, String funzione) {
        logger.log(Level.INFO, "[{0}] {1}", new Object[]{funzione, message});
    }
     /** @param message messaggio informativo da registrare */
     public static void logInfo(String message) {
        logger.info(message);
    }

    

    /**
     * Ricava nome classe e metodo a un dato livello dello stack trace del thread corrente, utile per
     * identificare il chiamante effettivo nei messaggi di errore generati da {@link #ScriviErrore}.
     * @param livello indice nello stack trace (0 = questo metodo, 1 = chiamante diretto, e così via)
     * @return la stringa {@code NomeClasse.nomeMetodo} corrispondente al livello indicato
     */
    public static String getCurrentClassAndMethod(int livello) {
    StackTraceElement element = Thread.currentThread().getStackTrace()[livello];
    return element.getClassName() + "." + element.getMethodName();
}
    /**
     * Stampa su {@link System#err} un messaggio di errore testuale, prefissato da classe/metodo del chiamante
     * e del chiamante del chiamante (utile per risalire rapidamente all'origine dell'errore nei log).
     * @param ex testo dell'errore da registrare
     */
    public static void ScriviErrore(String ex) {
        System.err.println("ERRORE in "+LoggerGC.getCurrentClassAndMethod(3)+" chiamato da "+getCurrentClassAndMethod(4)+suffissoOperazione()+"\n"+ex);
}
    /**
     * Come {@link #ScriviErrore(String)}, ma a partire da un'eccezione (ne stampa il solo messaggio, non lo stack trace).
     * @param ex eccezione da registrare
     */
    public static void ScriviErrore(Throwable ex) {
        //Una NullPointerException o simili puo' non avere messaggio: senza la classe il log direbbe solo "null"
        String causa = ex.getMessage() == null ? ex.toString() : ex.getMessage();
        System.err.println("ERRORE in "+LoggerGC.getCurrentClassAndMethod(3)+" chiamato da "+getCurrentClassAndMethod(4)+suffissoOperazione()+"\n"+causa);
}
    /** @return {@code " (operazione: NOME)"} se un'operazione e' aperta sul thread corrente, altrimenti stringa vuota */
    private static String suffissoOperazione() {
        String op = operazioneCorrenteStringa();
        return op == null ? "" : " (operazione: " + op + ")";
    }


    /** Chiude il {@link FileHandler} del log, se inizializzato. */
    public static void close() {
        if (fileHandler != null) {
            fileHandler.close();
        }
    }

    public static class SimpleMessageFormatter extends Formatter {
        private final SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        /**
         * @return la riga di log formattata come {@code [yyyy-MM-dd HH:mm:ss] [LIVELLO] messaggio}, senza le chiavi API
         *         degli indirizzi ({@link DocumentiFonte#UrlSenzaChiave}): un'eccezione di rete riporta spesso l'indirizzo
         *         intero della richiesta, chiave compresa, e il file di log parte con <i>Invia log</i>
         */
        @Override
        public String format(LogRecord record) {
            String timestamp = sdf.format(new Date(record.getMillis()));
            //formatMessage sostituisce i parametri ({0}, {1}) di logInfo(messaggio, funzione), che getMessage lasciava nel modello
            String messaggio = record.getMessage() == null ? "" : DocumentiFonte.UrlSenzaChiave(formatMessage(record));
            return "[" + timestamp + "] [" + record.getLevel() + "] " + messaggio + System.lineSeparator();
        }
    }




}





