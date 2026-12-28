/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

public class AppDialog extends JDialog {

    /**
     * Il tema dell'applicazione è stato letto ({@code Principale.tema}): prima (dialoghi d'avvio, database danneggiato) chi mostra un
     * dialogo senza sapere quando ({@link Dialoghi}) non chiama {@link Builder#theme()}, così non carica {@code Principale} e non
     * tocca la cartella di lavoro.
     */
    static volatile boolean TemaPronto = false;

    /** Altezza sotto cui il riquadro dei dettagli non si accorcia. */
    private static final int DETTAGLI_MINIMI = 100;
    /** Il riquadro dei dettagli che scorre, {@code null} se i dettagli non ci sono o non scorrono. */
    private JScrollPane detailsScroll;
    private JTextField inputField;
    private JTextArea textArea;
    private JComboBox<String> comboBox;
    /** Le caselle di {@link Builder#checkBoxField}, nell'ordine in cui sono state aggiunte. */
    private final List<JCheckBox> checkBoxes = new ArrayList<>();
    /** I campi di {@link Builder#extraInputField}, nell'ordine in cui sono stati aggiunti. */
    private final List<JTextField> extraInputs = new ArrayList<>();

    public enum ThemeMode {
        LIGHT, DARK
    }

    public enum DialogType {
        INFO, WARNING, ERROR, SUCCESS
    }

    public enum ActionRole {
        PRIMARY, SECONDARY, DANGER, NEUTRAL
    }

    public enum CloseReason {
        ACTION, WINDOW_CLOSE
    }
    
    
    
    

    /** Come comincia l'id di un pulsante che ha per testo un numero scritto dall'utente ({@link NumeroDubbio}): nel log non si scrive. */
    static final String ID_NUMERO = "numero-";

    public static final class DialogResult {
    private final String actionId;
    private final CloseReason closeReason;
    private final String inputValue;
    /** Stato della casella di {@link Builder#checkBoxField}, letto alla chiusura con qualunque azione o con la X. */
    private boolean checked;
    /** Stato di tutte le caselle, nell'ordine di aggiunta (vedi {@link #isChecked(int)}). */
    private boolean[] checkedAll = new boolean[0];
    /** Testo dei campi di {@link Builder#extraInputField}, nell'ordine di aggiunta, letto alla chiusura. */
    private String[] extraInputs = new String[0];
    /** Testo dell'area di {@link Builder#textAreaField}, letto alla chiusura anche se c'è un campo di input. */
    private String textAreaValue;

    public DialogResult(String actionId, CloseReason closeReason) {
        this(actionId, closeReason, null);
    }

    public DialogResult(String actionId, CloseReason closeReason, String inputValue) {
        this.actionId = actionId;
        this.closeReason = closeReason;
        this.inputValue = inputValue;
    }

    /** @return l'ID dell'azione con cui il dialog è stato chiuso, oppure {@code null} se chiuso dalla finestra */
    public String getActionId() {
        return actionId;
    }

    

    /** @return il valore inserito nel campo di input del dialog, oppure {@code null} se non presente */
    public String getInputValue() {
        return inputValue;
    }

    /**
     * @param id ID di azione da confrontare
     * @return {@code true} se il dialog è stato chiuso con l'azione avente questo ID
     */
    public boolean isAction(String id) {
        return Objects.equals(this.actionId, id);
    }

    /** @return {@code true} se il dialog è stato chiuso tramite la chiusura della finestra invece che con un'azione */
    public boolean isClosedByWindow() {
        return closeReason == CloseReason.WINDOW_CLOSE;
    }

    

    /** @return {@code true} se la casella di {@link Builder#checkBoxField} era spuntata alla chiusura del dialog */
    public boolean isChecked() {
        return checked;
    }

    /**
     * @param indice posizione della casella, nell'ordine in cui le ha aggiunte {@link Builder#checkBoxField}
     * @return {@code true} se quella casella era spuntata alla chiusura del dialog, {@code false} se non esiste
     */
    public boolean isChecked(int indice) {
        return indice >= 0 && indice < checkedAll.length && checkedAll[indice];
    }

    /**
     * @param indice posizione del campo, nell'ordine in cui li ha aggiunti {@link Builder#extraInputField}
     * @return il testo di quel campo alla chiusura del dialog, {@code ""} se non esiste
     */
    public String getExtraInputValue(int indice) {
        return indice >= 0 && indice < extraInputs.length && extraInputs[indice] != null ? extraInputs[indice] : "";
    }

    /** @return il testo dell'area di {@link Builder#textAreaField} alla chiusura, anche con un campo di input, {@code ""} se non c'è */
    public String getTextAreaValue() {
        return textAreaValue == null ? "" : textAreaValue;
    }
    
    
    
    
    
}

    public static final class DialogAction {
        private final String id;
        private final String text;
        private final ActionRole role;
        private final boolean closeOnClick;
        private final Consumer<AppDialog> handler;

        private DialogAction(Builder builder) {
            this.id = builder.id;
            this.text = builder.text;
            this.role = builder.role;
            this.closeOnClick = builder.closeOnClick;
            this.handler = builder.handler;
        }

        /** @return l'identificativo di questa azione */
        public String getId() {
            return id;
        }

        /** @return il testo mostrato sul pulsante di questa azione */
        public String getText() {
            return text;
        }

        /** @return il ruolo visivo di questa azione (primaria, secondaria, pericolosa, neutra) */
        public ActionRole getRole() {
            return role;
        }

        /** @return {@code true} se cliccando il pulsante il dialog si chiude automaticamente */
        public boolean isCloseOnClick() {
            return closeOnClick;
        }

        /** @return il gestore da eseguire al click sul pulsante, oppure {@code null} se non impostato */
        public Consumer<AppDialog> getHandler() {
            return handler;
        }

        /**
         * @param id identificativo dell'azione
         * @param text testo del pulsante
         * @return un nuovo {@link Builder} per costruire questa {@link DialogAction}
         */
        public static Builder builder(String id, String text) {
            return new Builder(id, text);
        }
        
        
        

        public static final class Builder {
            private final String id;
            private final String text;
            private ActionRole role = ActionRole.NEUTRAL;
            private boolean closeOnClick = true;
            private Consumer<AppDialog> handler;

            public Builder(String id, String text) {
                this.id = Objects.requireNonNull(id, "id");
                this.text = Objects.requireNonNull(text, "text");
            }
            
            

            /** @param role ruolo visivo da assegnare all'azione @return questo builder, per il chaining */
            public Builder role(ActionRole role) {
                this.role = Objects.requireNonNull(role);
                return this;
            }

            /** @param closeOnClick se {@code true}, il dialog si chiude automaticamente al click su questa azione @return questo builder, per il chaining */
            public Builder closeOnClick(boolean closeOnClick) {
                this.closeOnClick = closeOnClick;
                return this;
            }

            

            /** @return la {@link DialogAction} costruita con i parametri impostati su questo builder */
            public DialogAction build() {
                return new DialogAction(this);
            }
        }
    }
    
    public static String showTextInputDialog(
        Window owner,
        String windowTitle,
        String bodyTitle,
        String message,
        String inputLabel,
        String initialValue) {

    DialogResult result = AppDialog.builder(owner)
            .windowTitle(windowTitle)
            .bodyTitle(bodyTitle)
            .showTitleInBody(bodyTitle != null && !bodyTitle.isBlank())
            .theme()
            .type(DialogType.INFO)
            .message(message)
            .inputField(inputLabel, initialValue)
            .action(DialogAction.builder("cancel", "Annulla")
                    .role(ActionRole.SECONDARY)
                    .build())
            .action(DialogAction.builder("ok", "Conferma")
                    .role(ActionRole.PRIMARY)
                    .build())
            .showDialog();

    if (!result.isAction("ok")) {
        return null;
    }

    return result.getInputValue();
}

    public static String showComboBoxDialog(
        Window owner,
        String windowTitle,
        String bodyTitle,
        String message,
        String comboLabel,
        String... options) {

    DialogResult result = AppDialog.builder(owner)
            .windowTitle(windowTitle)
            .bodyTitle(bodyTitle)
            .showTitleInBody(bodyTitle != null && !bodyTitle.isBlank())
            .theme()
            .type(DialogType.WARNING)
            .message(message)
            .comboField(comboLabel, options)
            .action(DialogAction.builder("cancel", "Annulla")
                    .role(ActionRole.SECONDARY)
                    .build())
            .action(DialogAction.builder("ok", "Conferma")
                    .role(ActionRole.PRIMARY)
                    .build())
            .showDialog();

    if (!result.isAction("ok")) {
        return null;
    }

    return result.getInputValue();
}


    public static final class UiTheme {
        public final Color background;
        public final Color surface;
        public final Color border;
        public final Color textPrimary;
        public final Color textSecondary;
        public final Color accent;
        public final Color warning;
        public final Color success;
        public final Color error;
        public final Color neutralButton;
        public final Color neutralButtonText;
        public final Color primaryButtonText;
        public final Color focusRing;
        public final Font titleFont;
        public final Font messageFont;
        public final Font detailsFont;
        public final Font buttonFont;

        private UiTheme(Color background,
                        Color surface,
                        Color border,
                        Color textPrimary,
                        Color textSecondary,
                        Color accent,
                        Color warning,
                        Color success,
                        Color error,
                        Color neutralButton,
                        Color neutralButtonText,
                        Color primaryButtonText,
                        Color focusRing,
                        Font titleFont,
                        Font messageFont,
                        Font detailsFont,
                        Font buttonFont) {
            this.background = background;
            this.surface = surface;
            this.border = border;
            this.textPrimary = textPrimary;
            this.textSecondary = textSecondary;
            this.accent = accent;
            this.warning = warning;
            this.success = success;
            this.error = error;
            this.neutralButton = neutralButton;
            this.neutralButtonText = neutralButtonText;
            this.primaryButtonText = primaryButtonText;
            this.focusRing = focusRing;
            this.titleFont = titleFont;
            this.messageFont = messageFont;
            this.detailsFont = detailsFont;
            this.buttonFont = buttonFont;
        }

        /**
         * @param mode {@link ThemeMode#LIGHT} o {@link ThemeMode#DARK}
         * @return la palette colori/font predefinita per il tema indicato
         */
        public static UiTheme of(ThemeMode mode) {
            Font title = new Font(FontApplicazione.FAMIGLIA, Font.BOLD, 18);
            Font message = new Font(FontApplicazione.FAMIGLIA, Font.PLAIN, 13);
            Font details = new Font(FontApplicazione.FAMIGLIA, Font.PLAIN, 12);
            Font button = new Font(FontApplicazione.FAMIGLIA, Font.BOLD, 13);

            if (mode == ThemeMode.DARK) {
                return new UiTheme(
                        new Color(28, 28, 28),
                        new Color(37, 37, 37),
                        new Color(62, 62, 62),
                        new Color(235, 235, 235),
                        new Color(170, 170, 170),
                        new Color(74, 144, 226),
                        new Color(214, 154, 43),
                        new Color(46, 160, 67),
                        new Color(211, 58, 44),
                        new Color(50, 50, 50),
                        new Color(235, 235, 235),
                        Color.WHITE,
                        new Color(140, 190, 255),
                        title, message, details, button
                );
            }

            return new UiTheme(
                    new Color(247, 247, 247),
                    Color.WHITE,
                    new Color(221, 221, 221),
                    new Color(34, 34, 34),
                    new Color(102, 102, 102),
                    new Color(52, 120, 246),
                    new Color(214, 154, 43),
                    new Color(46, 160, 67),
                    new Color(211, 58, 44),
                    new Color(245, 245, 245),
                    new Color(34, 34, 34),
                    Color.WHITE,
                    new Color(102, 163, 255),
                    title, message, details, button
            );
        }
    }

    public static final class Builder {
        private final Window owner;

        private String windowTitle = "Messaggio";
        private String bodyTitle = "Messaggio";
        private boolean showTitleInBody = true;

        private String message = "";
        private String details;
        private boolean detailsScrollable = false;
        private int bodyWidth = 380;

        private DialogType type = DialogType.INFO;
        private UiTheme theme = UiTheme.of(ThemeMode.LIGHT);

        private boolean modal = true;
        private boolean resizable = false;
        private int maxButtons = 8;
        private int minWidth = 540;
        
        private boolean inputEnabled = false;
        /** Etichette e valori iniziali dei campi aggiunti da {@link #extraInputField}. */
        private final List<String[]> extraInputFields = new ArrayList<>();
        private String inputLabel;
        private String inputInitialValue = "";
        private int inputColumns = 28;

        private boolean textAreaEnabled = false;
        private String textAreaLabel;
        private String textAreaInitialValue = "";
        private int textAreaRows = 8;
        private int textAreaColumns = 34;

        private boolean comboEnabled = false;
        private String comboLabel;
        private String[] comboOptions = new String[0];

        private final List<String> checkBoxLabels = new ArrayList<>();
        private final List<Boolean> checkBoxSelected = new ArrayList<>();

        private final List<DialogAction> actions = new ArrayList<>();

        /**
         * Aggiunge al dialog una tendina a scelta singola.
         * @param label etichetta della tendina
         * @param options opzioni selezionabili
         * @return questo builder, per il chaining
         */
        public Builder comboField(String label, String... options) {
            this.comboEnabled = true;
            this.comboLabel = label;
            this.comboOptions = options != null ? options : new String[0];
            return this;
        }

        /**
         * Aggiunge al dialog una casella di spunta sotto il messaggio, per esempio "Non mostrare più questo avviso".
         * Il suo stato si legge da {@link DialogResult#isChecked()} ed è registrato comunque si chiuda il dialog,
         * anche con la X della finestra.
         * @param label testo della casella
         * @return questo builder, per il chaining
         */
        public Builder checkBoxField(String label) {
            return checkBoxField(label, false);
        }

        /**
         * Aggiunge una casella di spunta, gia' spuntata se {@code selected}. Chiamato piu' volte aggiunge piu'
         * caselle, una sotto l'altra: lo stato di ognuna si legge da {@link DialogResult#isChecked(int)}, quello
         * della prima anche da {@link DialogResult#isChecked()}.
         * @param label testo della casella
         * @param selected stato iniziale
         * @return questo builder, per il chaining
         */
        public Builder checkBoxField(String label, boolean selected) {
            this.checkBoxLabels.add(label);
            this.checkBoxSelected.add(selected);
            return this;
        }

        /**
         * Aggiunge al dialog un campo di testo per l'input.
         * @param label etichetta del campo
         * @return questo builder, per il chaining
         */
        public Builder inputField(String label) {
            this.inputEnabled = true;
            this.inputLabel = label;
            return this;
        }

        /**
         * Come {@link #inputField(String)}, con un valore iniziale precompilato.
         * @param label etichetta del campo
         * @param initialValue valore iniziale del campo (usato {@code ""} se {@code null})
         * @return questo builder, per il chaining
         */
        public Builder inputField(String label, String initialValue) {
            this.inputEnabled = true;
            this.inputLabel = label;
            this.inputInitialValue = initialValue != null ? initialValue : "";
            return this;
        }

        /**
         * Aggiunge un campo di testo sotto quello principale di {@link #inputField(String)} (il nome più qualche dato
         * facoltativo, per esempio). Chiamato più volte aggiunge più campi: il testo di ognuno si legge da
         * {@link DialogResult#getExtraInputValue(int)}, registrato comunque si chiuda il dialog. Il campo principale resta
         * quello di {@link DialogResult#getInputValue()} e del fuoco iniziale.
         * @param label etichetta del campo
         * @param initialValue valore iniziale ({@code ""} se {@code null})
         * @return questo builder, per il chaining
         */
        public Builder extraInputField(String label, String initialValue) {
            this.extraInputFields.add(new String[]{label, initialValue != null ? initialValue : ""});
            return this;
        }

        /** @param inputColumns larghezza del campo di input in colonne (minimo 10) @return questo builder, per il chaining */
        public Builder inputColumns(int inputColumns) {
            this.inputColumns = Math.max(10, inputColumns);
            return this;
        }

        /**
         * Aggiunge al dialog un'area di testo multiriga, per i testi in cui i ritorni a capo contano
         * (le note di un movimento, per esempio). A differenza di {@link #inputField(String)} il tasto Invio
         * va a capo nel testo invece di premere il pulsante di default: l'area consuma il tasto prima che
         * arrivi alle scorciatoie del dialog. Il Tab, al contrario, sposta il fuoco sui pulsanti come nel
         * resto dei dialoghi, invece di inserire una tabulazione.
         * @param label etichetta mostrata sopra l'area ({@code null} o vuota per non mostrarla)
         * @return questo builder, per il chaining
         */
        public Builder textAreaField(String label) {
            this.textAreaEnabled = true;
            this.textAreaLabel = label;
            return this;
        }

        /**
         * Come {@link #textAreaField(String)}, con un testo iniziale precompilato.
         * @param label etichetta mostrata sopra l'area ({@code null} o vuota per non mostrarla)
         * @param initialValue testo iniziale dell'area (usato {@code ""} se {@code null})
         * @return questo builder, per il chaining
         */
        public Builder textAreaField(String label, String initialValue) {
            this.textAreaEnabled = true;
            this.textAreaLabel = label;
            this.textAreaInitialValue = initialValue != null ? initialValue : "";
            return this;
        }

        /**
         * @param rows righe visibili dell'area di testo (minimo 2)
         * @param columns larghezza dell'area in colonne (minimo 10)
         * @return questo builder, per il chaining
         */
        public Builder textAreaSize(int rows,int columns) {
            this.textAreaRows = Math.max(2, rows);
            this.textAreaColumns = Math.max(10, columns);
            return this;
        }

        private Builder(Window owner) {
            this.owner = owner;
        }

        /** @param title titolo usato sia per la finestra sia per il corpo del dialog @return questo builder, per il chaining */
        public Builder title(String title) {
            this.windowTitle = title;
            this.bodyTitle = title;
            return this;
        }

        /** @param windowTitle titolo della finestra del dialog @return questo builder, per il chaining */
        public Builder windowTitle(String windowTitle) {
            this.windowTitle = windowTitle;
            return this;
        }

        /** @param bodyTitle titolo mostrato nel corpo del dialog @return questo builder, per il chaining */
        public Builder bodyTitle(String bodyTitle) {
            this.bodyTitle = bodyTitle;
            return this;
        }

        /** @param showTitleInBody se {@code true} mostra il titolo anche nel corpo del dialog @return questo builder, per il chaining */
        public Builder showTitleInBody(boolean showTitleInBody) {
            this.showTitleInBody = showTitleInBody;
            return this;
        }

        

        

        /** @param message messaggio principale del dialog (usato {@code ""} se {@code null}) @return questo builder, per il chaining */
        public Builder message(String message) {
            this.message = message != null ? message : "";
            return this;
        }

        /** @param details testo di dettaglio, mostrato sotto il messaggio principale @return questo builder, per il chaining */
        public Builder details(String details) {
            this.details = details;
            return this;
        }

        /**
         * Larghezza in pixel a cui va a capo il testo del messaggio (e, di 20 in più, quello del dettaglio). Predefinita 380:
         * si allarga per un testo già impaginato a righe lunghe.
         * @return questo builder, per il chaining
         */
        public Builder bodyWidth(int pixel) {
            this.bodyWidth = Math.max(200, pixel);
            return this;
        }

        /**
         * Mette il testo di dettaglio in un'area a scorrimento verticale alta al massimo metà schermo, così un dettaglio
         * lungo (una tabella con molte righe) non spinge i pulsanti fuori dallo schermo.
         * @return questo builder, per il chaining
         */
        public Builder detailsScrollable() {
            this.detailsScrollable = true;
            return this;
        }

        /** @param type tipo di dialog (icona/stile), usato {@link DialogType#INFO} se {@code null} @return questo builder, per il chaining */
        public Builder type(DialogType type) {
            this.type = type != null ? type : DialogType.INFO;
            return this;
        }

        /**
         * Applica il tema (chiaro/scuro) corrente dell'applicazione, letto da {@link Principale#tema}.
         * @return questo builder, per il chaining
         */
        public Builder theme() {
            this.theme = AppDialog.UiTheme.of(Principale.tema.equalsIgnoreCase("scuro")
                    ? AppDialog.ThemeMode.DARK
                    : AppDialog.ThemeMode.LIGHT);
            return this;
        }

        /** @param modal se {@code true} il dialog è modale @return questo builder, per il chaining */
        public Builder modal(boolean modal) {
            this.modal = modal;
            return this;
        }

        /** @param resizable se {@code true} il dialog è ridimensionabile @return questo builder, per il chaining */
        public Builder resizable(boolean resizable) {
            this.resizable = resizable;
            return this;
        }

        /** @param minWidth larghezza minima del dialog in pixel (minimo 360) @return questo builder, per il chaining */
        public Builder minWidth(int minWidth) {
            this.minWidth = Math.max(360, minWidth);
            return this;
        }

        /** @param maxButtons numero massimo di pulsanti azione consentiti (minimo 1) @return questo builder, per il chaining */
        public Builder maxButtons(int maxButtons) {
            this.maxButtons = Math.max(1, maxButtons);
            return this;
        }

        /**
         * Aggiunge un'azione (pulsante) al dialog.
         * @param action azione da aggiungere, ignorata se {@code null}
         * @return questo builder, per il chaining
         * @throws IllegalStateException se è già stato raggiunto il numero massimo di pulsanti ({@link #maxButtons})
         */
        public Builder action(DialogAction action) {
            if (action == null) {
                return this;
            }

            if (actions.size() >= maxButtons) {
                throw new IllegalStateException("Numero massimo di pulsanti superato: " + maxButtons);
            }

            actions.add(action);
            return this;
        }

        /** Aggiunge un'azione con ruolo {@link ActionRole#PRIMARY}. @param id identificativo @param text testo del pulsante @return questo builder, per il chaining */
        public Builder primaryAction(String id, String text) {
            return action(DialogAction.builder(id, text)
                    .role(ActionRole.PRIMARY)
                    .build());
        }

        /** Aggiunge un'azione con ruolo {@link ActionRole#SECONDARY}. @param id identificativo @param text testo del pulsante @return questo builder, per il chaining */
        public Builder secondaryAction(String id, String text) {
            return action(DialogAction.builder(id, text)
                    .role(ActionRole.SECONDARY)
                    .build());
        }

        

        

        /**
         * Costruisce il dialog con i parametri impostati su questo builder, aggiungendo un'azione "OK" di
         * default se non ne è stata specificata nessuna.
         * @return il nuovo {@link AppDialog} costruito
         */
        public AppDialog build() {
            if (actions.isEmpty()) {
                primaryAction("ok", "OK");
            }
            return new AppDialog(this);
        }

        /**
         * Costruisce il dialog (vedi {@link #build()}) e lo mostra subito.
         * @return il risultato dell'interazione dell'utente
         */
        public DialogResult showDialog() {
            return build().showDialog();
        }
    }

    private final Builder config;
    private DialogResult result = new DialogResult(null, CloseReason.WINDOW_CLOSE);

    private final List<JButton> actionButtons = new ArrayList<>();
    private int focusedButtonIndex = -1;

    private AppDialog(Builder builder) {
        super(builder.owner,
                FunzioniDate.DataItaliana(builder.windowTitle),
                builder.modal ? ModalityType.APPLICATION_MODAL : ModalityType.MODELESS);
        this.config = builder;
        initUI();
    }

    /**
     * @param owner finestra parent del dialog
     * @return un nuovo {@link Builder} per configurare e mostrare un {@link AppDialog}
     */
    public static Builder builder(Window owner) {
        return new Builder(owner);
    }

    /**
     * Mostra il dialog (bloccando se modale) e ne restituisce il risultato una volta chiuso.
     * @return il risultato dell'interazione dell'utente
     */
    public DialogResult showDialog() {
        setVisible(true);
        result.checkedAll = new boolean[checkBoxes.size()];
        for (int i = 0; i < checkBoxes.size(); i++) {
            result.checkedAll[i] = checkBoxes.get(i).isSelected();
        }
        result.checked = result.checkedAll.length > 0 && result.checkedAll[0];
        result.extraInputs = new String[extraInputs.size()];
        for (int i = 0; i < extraInputs.size(); i++) {
            result.extraInputs[i] = extraInputs.get(i).getText();
        }
        result.textAreaValue = textArea != null ? textArea.getText() : null;
        return result;
    }

    /**
     * Scrive nel log la risposta dell'utente, per ricostruire la storia delle scelte: titolo della finestra e del corpo, il
     * pulsante (anche premuto da tastiera, che il log globale dei pulsanti di {@link LoggerGC} non vede) o la chiusura con la X
     * o con Esc, e lo stato delle caselle. Mai il testo dei campi, delle tendine o dell'area di testo (possono contenere chiavi
     * o nomi), e il testo fra virgolette dei titoli è nascosto (nomi dei profili, dei wallet, dei file).
     *
     * @param scelta l'etichetta della risposta
     * @param azione l'azione scelta, {@code null} per una chiusura senza azione
     */
    private void RegistraRisposta(String scelta, DialogAction azione) {
        try {
            StringBuilder sb = new StringBuilder("[Dialogo] ");
            sb.append(SenzaVirgolette(config.windowTitle));
            String corpo = SenzaVirgolette(config.bodyTitle);
            if (!corpo.isEmpty() && !corpo.equals(SenzaVirgolette(config.windowTitle))) sb.append(" | ").append(corpo);
            sb.append(" -> ").append(azione != null ? "\"" + (azione.getId().startsWith(ID_NUMERO) ? "..." : SenzaVirgolette(azione.getText())) + "\"" : scelta);
            if (azione != null) sb.append(" (").append(azione.getId()).append(")");
            if (!checkBoxes.isEmpty()) {
                sb.append(" caselle:");
                for (JCheckBox c : checkBoxes) {
                    sb.append(" [").append(SenzaVirgolette(c.getText())).append("=").append(c.isSelected() ? "si" : "no").append("]");
                }
            }
            LoggerGC.logInfo(sb.toString());
        } catch (RuntimeException ex) {
            //Il log non deve mai impedire la chiusura del dialogo
        }
    }

    /** Il testo senza HTML né a capo, con le parti fra virgolette sostituite da {@code "..."}. */
    static String SenzaVirgolette(String testo) {
        if (testo == null) return "";
        return testo.replaceAll("<[^>]+>", " ")
                .replaceAll("\"[^\"]*\"", "\"...\"")
                .replaceAll("«[^»]*»", "«...»")
                .replaceAll("“[^”]*”", "“...”")
                .replaceAll("\\s+", " ").trim();
    }

    private void initUI() {
        UiTheme theme = config.theme;

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(config.resizable);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(theme.background);
        root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(theme.border),
                new EmptyBorder(20, 20, 16, 20)
        ));

        JPanel contentPanel = new JPanel(new BorderLayout(16, 0));
        contentPanel.setOpaque(false);

        contentPanel.add(buildIconPanel(config.type, theme), BorderLayout.WEST);
        contentPanel.add(buildTextPanel(theme), BorderLayout.CENTER);

        root.add(contentPanel, BorderLayout.CENTER);
        root.add(buildButtonsPanel(theme), BorderLayout.SOUTH);

        setContentPane(root);
        installButtonNavigation();

        addWindowListener(new WindowAdapter() {
            /** Registra la chiusura del dialog tramite la finestra (nessuna azione selezionata). */
            @Override
            public void windowClosing(WindowEvent e) {
                result = new DialogResult(null, CloseReason.WINDOW_CLOSE);
                RegistraRisposta("chiuso con la X", null);
            }
        });

        pack();
        FaiStareNelloSchermo();
        setMinimumSize(new Dimension(config.minWidth, getPreferredSize().height));
        setLocationRelativeTo(getOwner());

        SwingUtilities.invokeLater(() -> {
            if (config.inputEnabled && inputField != null) {
                inputField.requestFocusInWindow();
                inputField.selectAll();
            } else if (config.textAreaEnabled && textArea != null) {
                //Caret in fondo e niente selectAll: qui il testo iniziale è spesso quello da correggere,
                //e selezionarlo tutto lo farebbe cancellare dal primo tasto premuto
                textArea.requestFocusInWindow();
                textArea.setCaretPosition(textArea.getDocument().getLength());
            } else if (config.comboEnabled && comboBox != null) {
                comboBox.requestFocusInWindow();
            } else if (!actionButtons.isEmpty()) {
                int index = focusedButtonIndex >= 0 ? focusedButtonIndex : 0;
                focusButtonAt(index);
                refreshButtonStyles();
            }
        });
    }

    /**
     * Con un messaggio lungo su uno schermo basso la metà concessa ai dettagli non basta e i pulsanti finivano fuori (768 pixel): se la
     * finestra è più alta dello schermo si accorcia il riquadro che scorre, il resto non cambia.
     */
    private void FaiStareNelloSchermo() {
        if (detailsScroll == null) return;
        int barra = Math.max(getInsets().top, 40);
        int troppo = getPreferredSize().height + barra - GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds().height;
        if (troppo <= 0) return;
        Dimension d = detailsScroll.getPreferredSize();
        detailsScroll.setPreferredSize(new Dimension(d.width, Math.max(DETTAGLI_MINIMI, d.height - troppo)));
        //setPreferredSize non basta: i contenitori tengono la misura calcolata dal primo pack()
        detailsScroll.invalidate();
        pack();
    }

    private JPanel buildTextPanel(UiTheme theme) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        boolean hasBodyTitle = config.showTitleInBody
                && config.bodyTitle != null
                && !config.bodyTitle.isBlank();

        if (hasBodyTitle) {
            JLabel titleLabel = new JLabel(FunzioniDate.DataItaliana(config.bodyTitle));
            titleLabel.setFont(theme.titleFont);
            titleLabel.setForeground(theme.textPrimary);
            titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(titleLabel);
            panel.add(Box.createVerticalStrut(10));
        }

        JLabel messageLabel = new JLabel(toHtml(FunzioniDate.DataItaliana(config.message), theme.textPrimary, 13, true, config.bodyWidth));
        messageLabel.setFont(theme.messageFont);
        messageLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(messageLabel);

        if (config.details != null && !config.details.isBlank()) {
            JLabel detailsLabel = new JLabel(toHtml(FunzioniDate.DataItaliana(config.details), theme.textSecondary, 12, false, config.bodyWidth + 20));
            detailsLabel.setFont(theme.detailsFont);
            detailsLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(Box.createVerticalStrut(10));
            if (config.detailsScrollable) {
                detailsScroll = new JScrollPane(detailsLabel,
                        ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
                detailsScroll.setBorder(BorderFactory.createLineBorder(theme.border));
                detailsScroll.setOpaque(false);
                detailsScroll.getViewport().setOpaque(false);
                detailsScroll.getVerticalScrollBar().setUnitIncrement(16);
                detailsScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
                //Altezza: quella del testo, ma mai oltre metà schermo (il resto del dialog e i pulsanti restano a vista)
                Rectangle schermo = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
                Dimension voluta = detailsLabel.getPreferredSize();
                int scrollBar = UIManager.getInt("ScrollBar.width") > 0 ? UIManager.getInt("ScrollBar.width") : 16;
                int altezza = Math.min(voluta.height + 4, schermo.height / 2);
                int larghezza = Math.min(voluta.width + scrollBar + 4, schermo.width - 160);
                detailsScroll.setPreferredSize(new Dimension(larghezza, altezza));
                panel.add(detailsScroll);
            } else {
                panel.add(detailsLabel);
            }
        }
        
        if (config.inputEnabled) {
    panel.add(Box.createVerticalStrut(12));

    if (config.inputLabel != null && !config.inputLabel.isBlank()) {
        JLabel inputLabel = new JLabel(FunzioniDate.DataItaliana(config.inputLabel));
        inputLabel.setFont(theme.messageFont);
        inputLabel.setForeground(theme.textPrimary);
        inputLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(inputLabel);
        panel.add(Box.createVerticalStrut(6));
    }

    inputField = new JTextField(config.inputInitialValue, config.inputColumns);
    inputField.setFont(theme.messageFont.deriveFont(16f));
    inputField.setForeground(theme.textPrimary);
    inputField.setBackground(theme.surface);
    inputField.setCaretColor(theme.textPrimary);
    inputField.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(theme.border),
            new EmptyBorder(8, 10, 8, 10)
    ));
    inputField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
    inputField.setAlignmentX(Component.LEFT_ALIGNMENT);

    panel.add(inputField);
}

        if (!config.extraInputFields.isEmpty()) {
            //Etichetta a sinistra e campo a destra: più campi in poca altezza, il dialogo deve stare anche su uno schermo basso
            panel.add(Box.createVerticalStrut(10));
            JPanel griglia = new JPanel(new GridBagLayout());
            griglia.setOpaque(false);
            griglia.setAlignmentX(Component.LEFT_ALIGNMENT);
            int riga = 0;
            for (String[] extra : config.extraInputFields) {
                GridBagConstraints gc = new GridBagConstraints();
                gc.gridy = riga++;
                gc.insets = new Insets(2, 0, 2, 8);
                gc.anchor = GridBagConstraints.WEST;
                if (extra[0] != null && !extra[0].isBlank()) {
                    JLabel extraLabel = new JLabel(FunzioniDate.DataItaliana(extra[0]));
                    extraLabel.setFont(theme.messageFont);
                    extraLabel.setForeground(theme.textPrimary);
                    gc.gridx = 0;
                    griglia.add(extraLabel, gc);
                }
                JTextField extraField = new JTextField(extra[1], 20);
                extraField.setFont(theme.messageFont.deriveFont(14f));
                extraField.setForeground(theme.textPrimary);
                extraField.setBackground(theme.surface);
                extraField.setCaretColor(theme.textPrimary);
                extraField.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(theme.border),
                        new EmptyBorder(5, 8, 5, 8)
                ));
                extraInputs.add(extraField);
                gc.gridx = 1;
                gc.weightx = 1;
                gc.fill = GridBagConstraints.HORIZONTAL;
                gc.insets = new Insets(2, 0, 2, 0);
                griglia.add(extraField, gc);
            }
            panel.add(griglia);
        }

        if (config.textAreaEnabled) {
            panel.add(Box.createVerticalStrut(12));

            if (config.textAreaLabel != null && !config.textAreaLabel.isBlank()) {
                JLabel areaLabel = new JLabel(FunzioniDate.DataItaliana(config.textAreaLabel));
                areaLabel.setFont(theme.messageFont);
                areaLabel.setForeground(theme.textPrimary);
                areaLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
                panel.add(areaLabel);
                panel.add(Box.createVerticalStrut(6));
            }

            textArea = new JTextArea(config.textAreaInitialValue, config.textAreaRows, config.textAreaColumns);
            textArea.setLineWrap(true);
            textArea.setWrapStyleWord(true);
            textArea.setFont(theme.messageFont.deriveFont(14f));
            textArea.setForeground(theme.textPrimary);
            textArea.setBackground(theme.surface);
            textArea.setCaretColor(theme.textPrimary);
            textArea.setBorder(new EmptyBorder(8, 10, 8, 10));

            //Il Tab dentro una JTextArea inserirebbe una tabulazione, intrappolando il fuoco: qui deve
            //spostarlo sui pulsanti come in tutti gli altri dialoghi. L'Invio invece resta all'area, che
            //lo consuma con la propria mappa WHEN_FOCUSED prima delle scorciatoie di finestra del dialog
            textArea.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS,
                    Set.of(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0)));
            textArea.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS,
                    Set.of(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK)));

            JScrollPane areaScroll = new JScrollPane(textArea);
            areaScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
            areaScroll.setBorder(BorderFactory.createLineBorder(theme.border));
            areaScroll.getViewport().setBackground(theme.surface);
            areaScroll.setBackground(theme.surface);

            panel.add(areaScroll);
        }

        if (config.comboEnabled) {
            panel.add(Box.createVerticalStrut(12));

            if (config.comboLabel != null && !config.comboLabel.isBlank()) {
                JLabel comboLabelComp = new JLabel(FunzioniDate.DataItaliana(config.comboLabel));
                comboLabelComp.setFont(theme.messageFont);
                comboLabelComp.setForeground(theme.textPrimary);
                comboLabelComp.setAlignmentX(Component.LEFT_ALIGNMENT);
                panel.add(comboLabelComp);
                panel.add(Box.createVerticalStrut(6));
            }

            comboBox = new JComboBox<>(config.comboOptions);
            //Le date in formato italiano sono solo disegno: chi apre il dialogo riceve la voce com'era
            ListCellRenderer<? super String> disegno = comboBox.getRenderer();
            comboBox.setRenderer((l, v, i, s, f) -> disegno.getListCellRendererComponent(l, FunzioniDate.DataItaliana(v), i, s, f));
            comboBox.setFont(theme.messageFont);
            comboBox.setAlignmentX(Component.LEFT_ALIGNMENT);
            comboBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            panel.add(comboBox);
        }

        for (int i = 0; i < config.checkBoxLabels.size(); i++) {
            panel.add(Box.createVerticalStrut(i == 0 ? 12 : 4));
            JCheckBox checkBox = new JCheckBox(FunzioniDate.DataItaliana(config.checkBoxLabels.get(i)), config.checkBoxSelected.get(i));
            checkBox.setFont(theme.messageFont);
            checkBox.setForeground(theme.textPrimary);
            checkBox.setOpaque(false);
            checkBox.setAlignmentX(Component.LEFT_ALIGNMENT);
            checkBoxes.add(checkBox);
            panel.add(checkBox);
        }

        return panel;
    }

    private JPanel buildButtonsPanel(UiTheme theme) {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(18, 0, 0, 0));

        JPanel buttonsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttonsPanel.setOpaque(false);

        actionButtons.clear();
        JButton defaultButton = null;

        for (DialogAction action : config.actions) {
            JButton button = createButton(action, theme);
            actionButtons.add(button);

            if (defaultButton == null && action.getRole() == ActionRole.PRIMARY) {
                defaultButton = button;
            }

            buttonsPanel.add(button);
        }

        if (defaultButton == null && !actionButtons.isEmpty()) {
            defaultButton = actionButtons.get(0);
        }

        if (defaultButton != null) {
            focusedButtonIndex = actionButtons.indexOf(defaultButton);
            getRootPane().setDefaultButton(defaultButton);
        }

        wrapper.add(buttonsPanel, BorderLayout.CENTER);
        return wrapper;
    }

    /**
     * Il nome dell'icona ({@code /Images/24_<nome>.png}) di un pulsante del dialogo, da identificativo e testo: prima le azioni
     * che tolgono qualcosa, poi annulla e chiudi, poi le altre per parola chiave. Una scelta fra voci (EURO, DOLLARI, REWARD...)
     * ha la freccia neutra, un'azione principale non riconosciuta la spunta.
     */
    static String IconaAzione(String id, String testo, ActionRole ruolo) {
        String i = id == null ? "" : id.toLowerCase(java.util.Locale.ROOT);
        String t = testo == null ? "" : testo.replaceAll("<[^>]*>", "").trim().toLowerCase(java.util.Locale.ROOT);
        String k = i + " " + t;
        if (k.contains("elimina") || k.contains("delete") || k.contains("rimuovi") || k.startsWith("togli") || i.equals("togli")
                || k.contains("scollega")) return k.contains("scam") ? "Banana" : "Cestino";
        if (i.equals("cancel") || i.startsWith("annulla") || i.equals("close") || i.equals("no") || i.equals("current-only")
                || t.equals("no") || t.startsWith("no,") || t.equals("chiudi") || t.startsWith("annulla") || t.startsWith("escludi")
                || t.startsWith("tieni") || t.startsWith("lascia")) return "Annulla";
        if (k.contains("scam")) return "Banana";
        if (i.equals("copia-profilo")) return "Copia";
        if (k.contains("salva") || k.contains("save")) return "Salva";
        if (k.contains("scarica") || k.contains("installa")) return "FrecciaSotto";
        if (k.contains("esporta") || k.contains("export")) return "Upload";
        if (k.contains("classific")) return k.contains("nessuna") || k.contains("riporta") ? "Annulla" : "Classifica";
        if (k.contains("ripristina") || k.contains("recupera")) return "Ripristina";
        if (k.contains("ricalcola") || k.contains("recalc") || k.contains("rigenera") || k.contains("ricostruisci") || k.contains("riavvia")
                || k.contains("rifai") || k.contains("compatta")) return "Aggiorna";
        if (k.contains("unisci") || k.contains("abbina") || k.contains("accoda") || k.contains("crea lo scambio")) return "Unisci";
        if (k.contains("collega")) return "Catena";
        if (k.contains("separa") || k.contains("split") || k.contains("dividi")) return "Separa";
        if (k.contains("invia") || k.contains("send")) return "Invia";
        if (k.contains("cerca") || k.contains("verifica")) return "Cerca";
        if (k.contains("apri") || k.contains("open") || k.contains("video") || k.contains("mostra")) return "ApriLink";
        if (k.contains("rinomina") || k.contains("rename") || k.contains("rettifica") || k.contains("correggi")) return "Modifica";
        if (k.contains("aggiungi") || k.contains("add-") || k.contains("nuova")) return "Nuovo";
        if (k.contains("zero") || k.contains("cost0")) return "PrezzoZero";
        if (k.contains("dopo") || k.contains("later") || k.contains("non ora") || k.contains("più tardi") || i.equals("mai")) return "TraslaOrario";
        if (k.contains("stampa")) return "PDF";
        if (i.equals("ok") || i.equals("yes") || i.equals("si") || k.contains("conferma") || k.contains("confirm") || k.contains("procedi")
                || k.contains("continua") || k.contains("prosegui") || k.contains("avanti") || k.contains("applica") || k.contains("attiva")
                || k.contains("ho capito") || t.equals("sì") || t.equals("si") || k.contains("includ") || k.contains("sostituisci")
                || k.contains("registra")) return "Conferma";
        return ruolo == ActionRole.PRIMARY ? "Conferma" : "Scegli";
    }

    private JButton createButton(DialogAction action, UiTheme theme) {
        JButton button = new JButton(action.getText());
        button.putClientProperty("dialog.role", action.getRole());
        button.setFont(theme.buttonFont);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setContentAreaFilled(true);

        applyNormalStyle(button, action.getRole(), theme);
        //Ogni pulsante ha un'icona, nel colore del suo testo (lo sfondo dei pulsanti principali è colorato)
        Icon icona = Icone.Colorata(IconaAzione(action.getId(), action.getText(), action.getRole()), button.getForeground());
        if (icona != null) {
            button.setIcon(icona);
            button.setIconTextGap(6);
        }

        button.addFocusListener(new FocusAdapter() {
            /** Aggiorna il pulsante di default e lo stile dei pulsanti quando questo pulsante riceve il focus. */
            @Override
            public void focusGained(FocusEvent e) {
                focusedButtonIndex = actionButtons.indexOf(button);
                getRootPane().setDefaultButton(button);
                refreshButtonStyles();
            }

            /** Aggiorna lo stile dei pulsanti quando questo pulsante perde il focus. */
            @Override
            public void focusLost(FocusEvent e) {
                SwingUtilities.invokeLater(AppDialog.this::refreshButtonStyles);
            }
        });

        button.addActionListener(e -> {
            String value;
            if (inputField != null) {
                value = inputField.getText();
            } else if (textArea != null) {
                value = textArea.getText();
            } else if (comboBox != null) {
                Object sel = comboBox.getSelectedItem();
                value = sel != null ? sel.toString() : null;
            } else {
                value = null;
            }
            result = new DialogResult(action.getId(), CloseReason.ACTION, value);
            RegistraRisposta("\"" + action.getText() + "\"", action);

            if (action.getHandler() != null) {
                action.getHandler().accept(AppDialog.this);
            }

            if (action.isCloseOnClick()) {
                dispose();
            }
        });

        return button;
    }

    private void applyNormalStyle(JButton button, ActionRole role, UiTheme theme) {
        button.setFont(theme.buttonFont);

        switch (role) {
            case PRIMARY -> {
                button.setBackground(theme.accent);
                button.setForeground(theme.primaryButtonText);
            }
            case DANGER -> {
                button.setBackground(theme.error);
                button.setForeground(theme.primaryButtonText);
            }
            case SECONDARY, NEUTRAL -> {
                button.setBackground(theme.neutralButton);
                button.setForeground(theme.neutralButtonText);
            }
        }

        button.setBorder(createNormalBorder(theme, role));
    }

    private void applyFocusedStyle(JButton button, ActionRole role, UiTheme theme) {
        button.setFont(theme.buttonFont);

        switch (role) {
            case PRIMARY -> {
                button.setBackground(theme.accent);
                button.setForeground(theme.primaryButtonText);
            }
            case DANGER -> {
                button.setBackground(theme.error);
                button.setForeground(theme.primaryButtonText);
            }
            case SECONDARY, NEUTRAL -> {
                button.setBackground(theme.neutralButton);
                button.setForeground(theme.neutralButtonText);
            }
        }

        button.setBorder(createFocusedBorder(theme, role));
    }

    private Border createButtonBorder(Color outerColor, Color innerColor, int outerThickness, Insets padding) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(outerColor, outerThickness),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(innerColor, 1),
                        new EmptyBorder(padding)
                )
        );
    }

    private Border createNormalBorder(UiTheme theme, ActionRole role) {
        Color inner = switch (role) {
            case PRIMARY -> theme.accent;
            case DANGER -> theme.error;
            case SECONDARY, NEUTRAL -> theme.border;
        };

        return createButtonBorder(inner, inner, 1, new Insets(9, 16, 9, 16));
    }

    private Border createFocusedBorder(UiTheme theme, ActionRole role) {
        Color roleColor = switch (role) {
            case PRIMARY -> theme.accent;
            case DANGER -> theme.error;
            case SECONDARY, NEUTRAL -> theme.border;
        };

        return createButtonBorder(theme.focusRing, roleColor, 2, new Insets(8, 15, 8, 15));
    }

    private void refreshButtonStyles() {
        UiTheme theme = config.theme;
        JButton focusedButton = getFocusedActionButton();

        for (JButton button : actionButtons) {
            ActionRole role = (ActionRole) button.getClientProperty("dialog.role");
            boolean focused = button == focusedButton;

            if (focused) {
                applyFocusedStyle(button, role, theme);
            } else {
                applyNormalStyle(button, role, theme);
            }
        }

        repaint();
    }

    private JPanel buildIconPanel(DialogType type, UiTheme theme) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        panel.setPreferredSize(new Dimension(52, 52));

        Color color = switch (type) {
            case INFO -> theme.accent;
            case WARNING -> theme.warning;
            case ERROR -> theme.error;
            case SUCCESS -> theme.success;
        };

        JPanel circle = new JPanel() {
            /** Disegna un cerchio pieno, con antialiasing, colorato in base al tipo di dialog. */
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(color);
                g2.fillOval(0, 0, getWidth(), getHeight());

                //La spunta è disegnata, non scritta: nessuno dei caratteri di spunta
                //(U+2713, U+2714) esiste in Noto Sans, il font incluso nel jar, e un carattere
                //mancante in un font fisico diventa un rettangolo vuoto invece di essere
                //cercato altrove come faceva il font logico. Vedi FontApplicazione.
                if (type == DialogType.SUCCESS) {
                    float l = getWidth(), h = getHeight();
                    java.awt.geom.GeneralPath spunta = new java.awt.geom.GeneralPath();
                    spunta.moveTo(l * 0.28f, h * 0.52f);
                    spunta.lineTo(l * 0.43f, h * 0.68f);
                    spunta.lineTo(l * 0.72f, h * 0.33f);
                    g2.setColor(Color.WHITE);
                    g2.setStroke(new BasicStroke(Math.max(2f, l * 0.09f),
                            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.draw(spunta);
                }

                g2.dispose();
            }
        };
        circle.setOpaque(false);
        circle.setPreferredSize(new Dimension(38, 38));
        circle.setLayout(new GridBagLayout());

        if (!getSymbol(type).isEmpty()) {
            JLabel symbol = new JLabel(getSymbol(type));
            symbol.setForeground(Color.WHITE);
            symbol.setFont(new Font(FontApplicazione.FAMIGLIA, Font.BOLD, 18));
            circle.add(symbol);
        }

        panel.add(circle);
        return panel;
    }

    private String getSymbol(DialogType type) {
        return switch (type) {
            case INFO -> "i";
            case WARNING -> "!";
            case ERROR -> "×";
            //SUCCESS non ha simbolo testuale: la spunta la disegna il cerchio, sopra.
            case SUCCESS -> "";
        };
    }

    private String toHtml(String text, Color color, int size, boolean bold, int width) {
        String hex = String.format("#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
        String weight = bold ? "font-weight:600;" : "";
        String safeText = text == null ? "" : text.replace("\n", "<br>");
        return "<html><div style='width:" + width + "px;color:" + hex + ";font-size:" + size + "px;" + weight + "'>"
                + safeText +
                "</div></html>";
    }

    private void installButtonNavigation() {
        JRootPane rootPane = getRootPane();
        InputMap inputMap = rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = rootPane.getActionMap();

        inputMap.put(KeyStroke.getKeyStroke("LEFT"), "dialog.prevButton");
        inputMap.put(KeyStroke.getKeyStroke("UP"), "dialog.prevButton");
        inputMap.put(KeyStroke.getKeyStroke("RIGHT"), "dialog.nextButton");
        inputMap.put(KeyStroke.getKeyStroke("DOWN"), "dialog.nextButton");
        inputMap.put(KeyStroke.getKeyStroke("ENTER"), "dialog.pressFocused");
        inputMap.put(KeyStroke.getKeyStroke("ESCAPE"), "dialog.close");

        actionMap.put("dialog.prevButton", new AbstractAction() {
            /** Sposta il focus sul pulsante precedente (frecce sinistra/su). */
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                focusPreviousButton();
            }
        });

        actionMap.put("dialog.nextButton", new AbstractAction() {
            /** Sposta il focus sul pulsante successivo (frecce destra/giù). */
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                focusNextButton();
            }
        });

        actionMap.put("dialog.pressFocused", new AbstractAction() {
            /** Attiva il pulsante attualmente a fuoco (tasto Invio). */
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                pressFocusedButton();
            }
        });

        actionMap.put("dialog.close", new AbstractAction() {
            /** Chiude il dialog senza selezionare alcuna azione (tasto Esc). */
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                result = new DialogResult(null, CloseReason.WINDOW_CLOSE);
                RegistraRisposta("chiuso con Esc", null);
                dispose();
            }
        });
    }

    private void focusPreviousButton() {
        if (actionButtons.isEmpty()) {
            return;
        }

        if (focusedButtonIndex < 0) {
            focusedButtonIndex = 0;
        } else {
            focusedButtonIndex = (focusedButtonIndex - 1 + actionButtons.size()) % actionButtons.size();
        }

        focusButtonAt(focusedButtonIndex);
    }

    private void focusNextButton() {
        if (actionButtons.isEmpty()) {
            return;
        }

        if (focusedButtonIndex < 0) {
            focusedButtonIndex = 0;
        } else {
            focusedButtonIndex = (focusedButtonIndex + 1) % actionButtons.size();
        }

        focusButtonAt(focusedButtonIndex);
    }

    private void focusButtonAt(int index) {
        if (index < 0 || index >= actionButtons.size()) {
            return;
        }

        JButton button = actionButtons.get(index);
        focusedButtonIndex = index;
        button.requestFocusInWindow();
        getRootPane().setDefaultButton(button);
        refreshButtonStyles();
    }

    private void pressFocusedButton() {
    if (config.inputEnabled || config.comboEnabled) {
        JButton defaultButton = getRootPane().getDefaultButton();
        if (defaultButton != null) {
            defaultButton.doClick();
        }
        return;
    }

    JButton button = getFocusedActionButton();

    if (button != null) {
        button.doClick();
        return;
    }

    JButton defaultButton = getRootPane().getDefaultButton();
    if (defaultButton != null) {
        defaultButton.doClick();
    }
}

    private JButton getFocusedActionButton() {
        Component focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();

        for (JButton button : actionButtons) {
            if (button == focusOwner) {
                return button;
            }
        }

        if (focusedButtonIndex >= 0 && focusedButtonIndex < actionButtons.size()) {
            return actionButtons.get(focusedButtonIndex);
        }

        return null;
    }
}

/*
ESEMPIO DI UTILIZZO CON MOLTI PULSANTI
AppDialog.DialogResult result = AppDialog.builder(frame)
        .title("Operazione disponibile")
        .type(AppDialog.DialogType.INFO)
        .theme()
        .message("Seleziona l'azione da eseguire sul set di dati corrente.")
        .neutralAction("preview", "Anteprima")
        .secondaryAction("export-csv", "Esporta CSV")
        .secondaryAction("export-pdf", "Esporta PDF")
        .secondaryAction("recalc", "Ricalcola")
        .secondaryAction("open-log", "Apri log")
        .neutralAction("copy", "Copia")
        .dangerAction("reset", "Reset")
        .primaryAction("confirm", "Conferma")
        .showDialog();


*/
