package com.giacenzecrypto.giacenze_crypto;

import java.awt.Component;
import java.awt.Window;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.Icon;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/**
 * I dialoghi di {@link JOptionPane} mostrati con {@link AppDialog}: stesse firme e stessi valori di ritorno
 * ({@code YES_OPTION}, {@code NO_OPTION}, {@code CANCEL_OPTION}, {@code CLOSED_OPTION}, l'indice dell'opzione), così chi chiama
 * cambia solo {@code JOptionPane.show…} in {@code Dialoghi.show…} e i confronti con le costanti di {@code JOptionPane} restano
 * veri. Lo scopo è che ogni risposta finisca nel log ({@code [Dialogo]}, scritto da {@link AppDialog}) e che i dialoghi abbiano
 * il tema e le icone dell'applicazione.
 *
 * <p>Il pulsante predefinito è quello di {@code JOptionPane}: il primo (Sì, OK) per le conferme, {@code initialValue} per le
 * opzioni. La chiusura con la X o con Esc resta {@code CLOSED_OPTION}, mai un sì. Un messaggio che non è testo (un pannello,
 * un elenco di componenti) e ogni errore di {@link AppDialog} ripiegano sul {@code JOptionPane} vero, con la risposta scritta
 * nel log da qui. Chiamato fuori dall'EDT, il dialogo si mostra sull'EDT e il chiamante aspetta.</p>
 */
public final class Dialoghi {

    /** Oltre queste righe il messaggio va in un riquadro che scorre, sotto la prima riga. */
    private static final int RIGHE_MASSIME = 22;

    private Dialoghi() {
    }

    // ----------------------------------------------------------------------------------------------------------------- conferme

    public static int showConfirmDialog(Component parent, Object message) {
        return showConfirmDialog(parent, message, "Seleziona un'opzione", JOptionPane.YES_NO_CANCEL_OPTION);
    }

    public static int showConfirmDialog(Component parent, Object message, String title, int optionType) {
        return showConfirmDialog(parent, message, title, optionType, JOptionPane.QUESTION_MESSAGE);
    }

    public static int showConfirmDialog(Component parent, Object message, String title, int optionType, int messageType) {
        return showConfirmDialog(parent, message, title, optionType, messageType, null);
    }

    public static int showConfirmDialog(Component parent, Object message, String title, int optionType, int messageType, Icon icon) {
        String[][] pulsanti = PulsantiConferma(optionType);
        int[] valori = ValoriConferma(optionType);
        return SuEdt(() -> {
            if (!(message instanceof String) && message != null) {
                int r = JOptionPane.showConfirmDialog(parent, message, title, optionType, messageType, icon);
                RegistraClassico(title, r < 0 ? null : TestoDelValore(pulsanti, valori, r));
                return r;
            }
            try {
                AppDialog.Builder b = Costruttore(parent, String.valueOf(message == null ? "" : message), title, messageType);
                for (int i = 0; i < pulsanti.length; i++) {
                    b.action(AppDialog.DialogAction.builder(pulsanti[i][0], pulsanti[i][1])
                            .role(i == 0 ? AppDialog.ActionRole.PRIMARY : AppDialog.ActionRole.SECONDARY).build());
                }
                AppDialog.DialogResult r = b.showDialog();
                if (r == null || r.getActionId() == null) return JOptionPane.CLOSED_OPTION;
                for (int i = 0; i < pulsanti.length; i++) if (r.isAction(pulsanti[i][0])) return valori[i];
                return JOptionPane.CLOSED_OPTION;
            } catch (RuntimeException | LinkageError ex) {
                LoggerGC.ScriviErrore(ex);
                int r = JOptionPane.showConfirmDialog(parent, message, title, optionType, messageType, icon);
                RegistraClassico(title, r < 0 ? null : TestoDelValore(pulsanti, valori, r));
                return r;
            }
        });
    }

    public static int showInternalConfirmDialog(Component parent, Object message, String title, int optionType) {
        return showConfirmDialog(parent, message, title, optionType);
    }

    public static int showInternalConfirmDialog(Component parent, Object message, String title, int optionType, int messageType) {
        return showConfirmDialog(parent, message, title, optionType, messageType);
    }

    public static int showInternalConfirmDialog(Component parent, Object message, String title, int optionType, int messageType,
            Icon icon) {
        return showConfirmDialog(parent, message, title, optionType, messageType, icon);
    }

    // ---------------------------------------------------------------------------------------------------------------- messaggi

    public static void showMessageDialog(Component parent, Object message) {
        showMessageDialog(parent, message, "Messaggio", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void showMessageDialog(Component parent, Object message, String title, int messageType) {
        showMessageDialog(parent, message, title, messageType, null);
    }

    public static void showMessageDialog(Component parent, Object message, String title, int messageType, Icon icon) {
        showConfirmDialog(parent, message, title, JOptionPane.DEFAULT_OPTION, messageType, icon);
    }

    // ----------------------------------------------------------------------------------------------------------------- opzioni

    /**
     * @return l'indice dell'opzione scelta in {@code options} (o il valore della costante con {@code options == null}),
     *         {@code CLOSED_OPTION} se chiuso senza scegliere
     */
    public static int showOptionDialog(Component parent, Object message, String title, int optionType, int messageType, Icon icon,
            Object[] options, Object initialValue) {
        if (options == null || options.length == 0) return showConfirmDialog(parent, message, title, optionType, messageType, icon);
        return SuEdt(() -> {
            if (!(message instanceof String) && message != null) {
                int r = JOptionPane.showOptionDialog(parent, message, title, optionType, messageType, icon, options, initialValue);
                RegistraClassico(title, r >= 0 && r < options.length ? String.valueOf(options[r]) : null);
                return r;
            }
            try {
                AppDialog.Builder b = Costruttore(parent, String.valueOf(message == null ? "" : message), title, messageType);
                int predefinito = 0;
                for (int i = 0; i < options.length; i++) if (options[i] != null && options[i].equals(initialValue)) predefinito = i;
                for (int i = 0; i < options.length; i++) {
                    b.action(AppDialog.DialogAction.builder("opzione" + i, String.valueOf(options[i]))
                            .role(i == predefinito ? AppDialog.ActionRole.PRIMARY : AppDialog.ActionRole.SECONDARY).build());
                }
                AppDialog.DialogResult r = b.showDialog();
                if (r == null || r.getActionId() == null) return JOptionPane.CLOSED_OPTION;
                for (int i = 0; i < options.length; i++) if (r.isAction("opzione" + i)) return i;
                return JOptionPane.CLOSED_OPTION;
            } catch (RuntimeException | LinkageError ex) {
                LoggerGC.ScriviErrore(ex);
                int r = JOptionPane.showOptionDialog(parent, message, title, optionType, messageType, icon, options, initialValue);
                RegistraClassico(title, r >= 0 && r < options.length ? String.valueOf(options[r]) : null);
                return r;
            }
        });
    }

    // ------------------------------------------------------------------------------------------------------------------- input

    public static String showInputDialog(Component parent, Object message) {
        return showInputDialog(parent, message, "Input", JOptionPane.QUESTION_MESSAGE);
    }

    public static String showInputDialog(Component parent, Object message, Object initialSelectionValue) {
        return Input(parent, message, "Input", JOptionPane.QUESTION_MESSAGE,
                initialSelectionValue == null ? "" : String.valueOf(initialSelectionValue));
    }

    /** @return il testo inserito, {@code null} se annullato o chiuso (come {@code JOptionPane}) */
    public static String showInputDialog(Component parent, Object message, String title, int messageType) {
        return Input(parent, message, title, messageType, "");
    }

    /** Con il campo già compilato, nel corpo del dialogo e non solo nel titolo. */
    static String showInputDialog(Component parent, Object message, String title, int messageType, String iniziale) {
        return Input(parent, message, title, messageType, iniziale == null ? "" : iniziale);
    }

    private static String Input(Component parent, Object message, String title, int messageType, String iniziale) {
        AtomicReference<String> esito = new AtomicReference<>();
        SuEdt(() -> {
            try {
                AppDialog.Builder b = Costruttore(parent, "", title, messageType);
                b.inputField(String.valueOf(message == null ? "" : message), iniziale);
                b.action(AppDialog.DialogAction.builder("ok", "OK").role(AppDialog.ActionRole.PRIMARY).build());
                b.action(AppDialog.DialogAction.builder("cancel", "Annulla").role(AppDialog.ActionRole.SECONDARY).build());
                AppDialog.DialogResult r = b.showDialog();
                esito.set(r != null && r.isAction("ok") ? r.getInputValue() : null);
            } catch (RuntimeException | LinkageError ex) {
                LoggerGC.ScriviErrore(ex);
                String s = JOptionPane.showInputDialog(parent, message, title, messageType);
                //Il testo inserito non va mai nel log: può essere un nome o una chiave
                RegistraClassico(title, s == null ? null : "OK");
                esito.set(s);
            }
            return 0;
        });
        return esito.get();
    }

    // -------------------------------------------------------------------------------------------------------------- strumenti

    private static AppDialog.Builder Costruttore(Component parent, String testo, String title, int messageType) {
        Window owner = parent == null ? null : parent instanceof Window w ? w : SwingUtilities.getWindowAncestor(parent);
        AppDialog.Builder b = AppDialog.builder(owner)
                .windowTitle(title == null ? "" : title)
                .type(Tipo(messageType));
        //Nel corpo il titolo del dialogo, non il «Messaggio» generico di AppDialog
        if (title != null && !title.isBlank()) b.bodyTitle(title);
        //Prima dell'avvio di Principale il tema non c'è ancora (dialoghi d'avvio, database danneggiato): resta il chiaro
        if (AppDialog.TemaPronto) b.theme();
        String corpo = Corpo(testo);
        String[] righe = corpo.split("\n", -1);
        if (righe.length > RIGHE_MASSIME) {
            b.message(righe[0]);
            b.detailsScrollable();
            b.details(corpo.substring(righe[0].length() + 1));
        } else {
            b.message(corpo);
        }
        return b;
    }

    /** Il testo per {@link AppDialog}, che lo mette in un suo HTML: l'HTML del chiamante senza i tag esterni, il testo semplice protetto. */
    static String Corpo(String testo) {
        if (testo == null) return "";
        String t = testo.trim();
        if (t.regionMatches(true, 0, "<html>", 0, 6)) {
            t = t.substring(6);
            if (t.toLowerCase(java.util.Locale.ROOT).endsWith("</html>")) t = t.substring(0, t.length() - 7);
            return t.replace("\n", " ");
        }
        return testo.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    static AppDialog.DialogType Tipo(int messageType) {
        return switch (messageType) {
            case JOptionPane.ERROR_MESSAGE -> AppDialog.DialogType.ERROR;
            case JOptionPane.WARNING_MESSAGE -> AppDialog.DialogType.WARNING;
            default -> AppDialog.DialogType.INFO;
        };
    }

    /** Identificativo e testo dei pulsanti di una conferma, nell'ordine di {@code JOptionPane}. */
    static String[][] PulsantiConferma(int optionType) {
        return switch (optionType) {
            case JOptionPane.YES_NO_OPTION -> new String[][]{{"si", "Sì"}, {"no", "No"}};
            case JOptionPane.YES_NO_CANCEL_OPTION -> new String[][]{{"si", "Sì"}, {"no", "No"}, {"cancel", "Annulla"}};
            case JOptionPane.OK_CANCEL_OPTION -> new String[][]{{"ok", "OK"}, {"cancel", "Annulla"}};
            default -> new String[][]{{"ok", "OK"}};
        };
    }

    /** Il valore che {@code JOptionPane} restituisce per ogni pulsante di {@link #PulsantiConferma}. */
    static int[] ValoriConferma(int optionType) {
        return switch (optionType) {
            case JOptionPane.YES_NO_OPTION -> new int[]{JOptionPane.YES_OPTION, JOptionPane.NO_OPTION};
            case JOptionPane.YES_NO_CANCEL_OPTION -> new int[]{JOptionPane.YES_OPTION, JOptionPane.NO_OPTION, JOptionPane.CANCEL_OPTION};
            case JOptionPane.OK_CANCEL_OPTION -> new int[]{JOptionPane.OK_OPTION, JOptionPane.CANCEL_OPTION};
            default -> new int[]{JOptionPane.OK_OPTION};
        };
    }

    private static String TestoDelValore(String[][] pulsanti, int[] valori, int valore) {
        for (int i = 0; i < valori.length; i++) if (valori[i] == valore) return pulsanti[i][1];
        return String.valueOf(valore);
    }

    /** La risposta a un {@code JOptionPane} vero (messaggio non testuale o ripiego), nello stesso formato di {@link AppDialog}. */
    private static void RegistraClassico(String title, String scelta) {
        LoggerGC.logInfo("[Dialogo] " + AppDialog.SenzaVirgolette(title) + " -> "
                + (scelta == null ? "chiuso senza scelta" : "\"" + AppDialog.SenzaVirgolette(scelta) + "\""));
    }

    private interface Lavoro {
        int esegui();
    }

    private static int SuEdt(Lavoro lavoro) {
        if (SwingUtilities.isEventDispatchThread()) return lavoro.esegui();
        int[] r = {JOptionPane.CLOSED_OPTION};
        try {
            SwingUtilities.invokeAndWait(() -> r[0] = lavoro.esegui());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (java.lang.reflect.InvocationTargetException ex) {
            LoggerGC.ScriviErrore(ex.getCause() != null ? ex.getCause() : ex);
        }
        return r[0];
    }
}
