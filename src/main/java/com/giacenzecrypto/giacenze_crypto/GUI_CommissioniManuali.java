package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Le righe delle commissioni nella maschera di inserimento di un movimento: ogni riga è una moneta, una quantità e un valore in euro
 * facoltativo. Solo interfaccia: scrivere i movimenti che le righe descrivono è compito di
 * {@code Principale_CommissioniManuali}, e la maschera chiama {@link #Righe()} solo dopo che {@link #Problema()} ha dato via libera.
 *
 * <p>Una commissione è sempre in uscita e solo di tipo Crypto o FIAT: un NFT o un contratto derivato non si paga come commissione.
 * Il valore lasciato vuoto vuol dire "calcolalo tu", e così arriva a chi scrive i movimenti.
 *
 * <p><b>Anteprima del prezzo.</b> Il pulsante Calcola di una riga (o quello dell'intestazione, per tutte) chiede il prezzo alla maschera
 * ({@link CalcolaPrezzo}), scrive il valore nel campo e sotto la riga dice da dove viene. Un valore calcolato è <i>provvisorio</i>:
 * se poi cambiano moneta, tipo o quantità della riga, o la data del movimento ({@link #InvalidaCalcolati()}), torna vuoto, perché
 * non sarebbe più il valore di quella commissione. Un valore scritto a mano resta com'è e non porta informazioni di prezzo.
 */
final class GUI_CommissioniManuali extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final String[] TIPI = {"Crypto", "FIAT"};
    private static final String PLACEHOLDER = "JTextField.placeholderText";

    /** Chi sa trovare il prezzo di una commissione: la maschera, che conosce la data, la rete e la finestra di attesa. */
    @FunctionalInterface
    interface CalcolaPrezzo {

        /**
         * @param tipo     {@code Crypto} o {@code FIAT}
         * @param moneta   il simbolo della moneta
         * @param quantita la quantità, positiva
         * @return il prezzo trovato, {@code null} se non c'è (il messaggio all'utente lo dà chi calcola)
         */
        Prezzi.InfoPrezzo calcola(String tipo, String moneta, String quantita);
    }

    /** Una riga come la vede l'utente, già ripulita ma non ancora convalidata. */
    static final class RigaCommissione {
        final String tipo;
        final String moneta;
        /** La quantità positiva, con il punto come separatore decimale. */
        final String quantita;
        /** Il valore in euro, vuoto se va calcolato in automatico. */
        final String valore;
        /** Le informazioni sul prezzo (campo 40) se il valore è stato calcolato dall'anteprima, altrimenti vuoto. */
        final String info40;

        RigaCommissione(String tipo, String moneta, String quantita, String valore, String info40) {
            this.tipo = tipo;
            this.moneta = moneta;
            this.quantita = quantita;
            this.valore = valore;
            this.info40 = info40;
        }
    }

    private final transient Function<String, List<String>> elencoMonete;
    private final transient Supplier<String[]> predefinita;
    private final transient CalcolaPrezzo calcolaPrezzo;
    private final transient Runnable cambiato;
    private final JPanel righe = new JPanel();
    private final JLabel vuoto = new JLabel("<html>Nessuna commissione.<br>"
            + "Ogni commissione diventa un movimento separato, collegato a questo.<br>"
            + "Se il valore è vuoto lo calcola il programma al salvataggio.</html>");
    private final JButton aggiungi = new JButton("Aggiungi commissione");
    private final JButton calcolaTutte = new JButton("Calcola valori");
    private final List<Riga> elenco = new ArrayList<>();

    /**
     * @param elencoMonete dato un tipo ({@code Crypto} o {@code FIAT}) dà le monete che l'utente ha già nell'archivio
     * @param predefinita  tipo e moneta con cui nasce una riga nuova (di solito la moneta in uscita del movimento), può dare {@code null}
     * @param calcolaPrezzo trova il prezzo di una commissione per l'anteprima
     * @param cambiato     chiamato a ogni modifica, per rifare il riepilogo e adattare l'altezza della finestra
     */
    GUI_CommissioniManuali(Function<String, List<String>> elencoMonete, Supplier<String[]> predefinita, CalcolaPrezzo calcolaPrezzo,
            Runnable cambiato) {
        super(new BorderLayout());
        this.elencoMonete = elencoMonete;
        this.predefinita = predefinita;
        this.calcolaPrezzo = calcolaPrezzo;
        this.cambiato = cambiato;
        setOpaque(false);
        righe.setOpaque(false);
        righe.setLayout(new BoxLayout(righe, BoxLayout.Y_AXIS));
        vuoto.setForeground(MascheraUI.ColoreSecondario());
        add(righe, BorderLayout.CENTER);
        Icone.Imposta(aggiungi, "Nuovo");
        aggiungi.addActionListener(e -> {
            String[] p = this.predefinita == null ? null : this.predefinita.get();
            AggiungiRiga(p == null ? null : p[0], p == null ? null : p[1]);
        });
        Icone.Imposta(calcolaTutte, "Calcolatrice");
        calcolaTutte.setToolTipText("Calcola il valore in euro delle commissioni a cui non hai scritto un valore");
        calcolaTutte.addActionListener(e -> {
            for (Riga r : new ArrayList<>(elenco)) if (r.valore.getText().isBlank() || r.calcolato) r.Calcola(false);
        });
        Ricomponi();
    }

    /** Il pulsante che aggiunge una riga: lo mette la maschera nell'intestazione della scheda. */
    JButton BottoneAggiungi() {
        return aggiungi;
    }

    /** Il pulsante che calcola il valore di tutte le righe senza un valore scritto a mano: va accanto a quello che aggiunge. */
    JButton BottoneCalcola() {
        return calcolaTutte;
    }

    /** Il numero di righe presenti, anche incomplete. */
    int Numero() {
        return elenco.size();
    }

    /** Toglie tutte le righe. */
    void Svuota() {
        elenco.clear();
        Ricomponi();
        cambiato.run();
    }

    /**
     * Svuota i valori calcolati dall'anteprima, lasciando quelli scritti a mano. Va chiamato quando cambia ciò da cui il prezzo
     * dipende e che non sta nella riga: la data e l'ora del movimento.
     */
    void InvalidaCalcolati() {
        for (Riga r : elenco) r.Invalida();
    }

    /**
     * Aggiunge una riga.
     * @param tipo   {@code Crypto} o {@code FIAT}, qualunque altro valore (o {@code null}) vale Crypto
     * @param moneta la moneta da proporre, può essere {@code null}
     */
    void AggiungiRiga(String tipo, String moneta) {
        AggiungiRiga(tipo, moneta, "", "");
    }

    /** Come {@link #AggiungiRiga(String, String)}, con quantità e valore già scritti (il valore vuoto resta "automatico"). */
    void AggiungiRiga(String tipo, String moneta, String quantita, String valore) {
        Riga r = new Riga("FIAT".equalsIgnoreCase(tipo) ? "FIAT" : "Crypto", moneta == null ? "" : moneta);
        r.quantita.setText(quantita == null ? "" : quantita);
        r.ImpostaValore(valore == null ? "" : valore, false, null);
        elenco.add(r);
        Ricomponi();
        cambiato.run();
        r.moneta.requestFocusInWindow();
    }

    /** Chiede i valori in euro e le quantità in valuta che si possono leggere in due modi. @return {@code false} se l'utente rinuncia */
    boolean ChiarisciValori() {
        for (Riga r : elenco) {
            if (!"FIAT".equalsIgnoreCase(String.valueOf(r.tipo.getSelectedItem()))) continue;
            NumeroDubbio.Esito e = NumeroDubbio.Chiarisci(r.quantita, false, this);
            if (e == NumeroDubbio.Esito.ANNULLATO) return false;
            //il valore calcolato era della quantità di prima: tornando vuoto si ricalcola salvando
            if (e == NumeroDubbio.Esito.CAMBIATO) r.Invalida();
        }
        for (Riga r : elenco) if (!r.calcolato && NumeroDubbio.Chiarisci(r.valore, true, this) == NumeroDubbio.Esito.ANNULLATO) return false;
        return true;
    }

    /** Le righe compilate, ripulite: separatore decimale e spazi. Chi le usa deve prima chiamare {@link #Problema()}. */
    List<RigaCommissione> Righe() {
        List<RigaCommissione> ris = new ArrayList<>();
        for (Riga r : elenco) ris.add(r.Leggi());
        return ris;
    }

    /**
     * @return il testo del primo problema che impedirebbe di scrivere le commissioni, {@code null} se vanno bene (o non ce ne sono)
     */
    String Problema() {
        int n = 0;
        for (Riga r : elenco) {
            n++;
            RigaCommissione c = r.Leggi();
            String dove = elenco.size() == 1 ? "La commissione" : "La commissione " + n;
            if (c.moneta.isBlank()) return dove + " non ha la moneta";
            if (!Funzioni.isNumeric(c.quantita, false) || new BigDecimal(c.quantita).signum() <= 0)
                return dove + " deve avere una quantità maggiore di zero";
            if (!c.valore.isBlank() && (!Funzioni.isNumeric(c.valore, false) || new BigDecimal(c.valore).signum() < 0))
                return dove + " ha un valore in euro non valido";
        }
        return null;
    }

    private void Ricomponi() {
        righe.removeAll();
        if (elenco.isEmpty()) {
            righe.add(vuoto);
        } else {
            for (Riga r : elenco) {
                r.setAlignmentX(0f);
                righe.add(r);
                righe.add(javax.swing.Box.createVerticalStrut(6));
            }
        }
        calcolaTutte.setEnabled(!elenco.isEmpty());
        righe.revalidate();
        righe.repaint();
    }

    /** Una riga: tipo, moneta, quantità, valore con il suo Calcola, e il pulsante che la toglie. */
    private final class Riga extends JPanel {

        private static final long serialVersionUID = 1L;
        private final JComboBox<String> tipo = new JComboBox<>(TIPI);
        private final JComboBox<String> moneta = new JComboBox<>();
        private final JTextField quantita = new JTextField();
        private final JTextField valore = new JTextField();
        private final JButton calcola = new JButton();
        private final JButton rimuovi = new JButton();
        private final JLabel origine = new JLabel(" ");
        /** Il valore nel campo viene dall'anteprima e non da chi scrive. */
        private boolean calcolato = false;
        /** Il campo 40 del prezzo calcolato, vuoto se il valore non è stato calcolato. */
        private String info40 = "";
        /** Vero mentre è il programma a scrivere nel campo valore: quel testo non è una modifica dell'utente. */
        private boolean scrivendo = false;

        Riga(String tipoIniziale, String monetaIniziale) {
            super(new BorderLayout());
            setOpaque(false);
            tipo.setSelectedItem(tipoIniziale);
            moneta.setEditable(true);
            Filtra(monetaIniziale, false);
            moneta.getEditor().setItem(monetaIniziale);
            valore.putClientProperty(PLACEHOLDER, "Automatico");
            Icone.Imposta(rimuovi, "Cestino");
            rimuovi.setToolTipText("Rimuovi la commissione");
            Icone.Imposta(calcola, "Calcolatrice");
            calcola.setToolTipText("Calcola il valore in euro di questa commissione");
            calcola.addActionListener(e -> Calcola(true));
            rimuovi.addActionListener(e -> {
                elenco.remove(this);
                Ricomponi();
                cambiato.run();
            });
            tipo.addActionListener(e -> {
                Invalida();
                Filtra(Moneta(), false);
                cambiato.run();
            });
            moneta.getEditor().getEditorComponent().addKeyListener(new KeyAdapter() {
                @Override
                public void keyReleased(KeyEvent e) {
                    Invalida();
                    Filtra(Moneta(), true);
                    cambiato.run();
                }
            });
            moneta.addActionListener(e -> {
                Invalida();
                cambiato.run();
            });
            quantita.addKeyListener(new KeyAdapter() {
                @Override
                public void keyReleased(KeyEvent e) {
                    Invalida();
                    cambiato.run();
                }
            });
            valore.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { ModificatoDaChiScrive(); }
                @Override public void removeUpdate(DocumentEvent e) { ModificatoDaChiScrive(); }
                @Override public void changedUpdate(DocumentEvent e) { ModificatoDaChiScrive(); }
            });
            origine.setForeground(MascheraUI.ColoreSecondario());
            origine.setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 2, 0, 0));
            origine.setVisible(false);
            JPanel colonne = MascheraUI.Riga(8,
                    new javax.swing.JComponent[]{
                        MascheraUI.Larghezza(MascheraUI.Campo("Tipo", tipo), 90),
                        MascheraUI.CampoElenco("Moneta", moneta, 120, 240),
                        MascheraUI.Campo("Quantità", quantita),
                        MascheraUI.Larghezza(MascheraUI.Campo("Valore in euro", valore), 130),
                        calcola,
                        rimuovi},
                    new double[]{0, 1, 1, 0, 0, 0});
            add(colonne, BorderLayout.CENTER);
            add(origine, BorderLayout.SOUTH);
        }

        private String Moneta() {
            Object o = moneta.getEditor().getItem();
            return o == null ? "" : o.toString();
        }

        /** Rifà l'elenco a tendina secondo il tipo scelto e il testo digitato, come la maschera principale. */
        private void Filtra(String filtro, boolean apri) {
            List<String> tutte = elencoMonete.apply(tipo.getSelectedItem().toString());
            moneta.setPopupVisible(false);
            moneta.removeAllItems();
            moneta.addItem(filtro);
            if (tutte != null) {
                for (String m : tutte) {
                    if (m.toLowerCase().contains(filtro.toLowerCase()) && !m.equals(filtro)) moneta.addItem(m);
                }
            }
            moneta.getEditor().setItem(filtro);
            if (apri) moneta.setPopupVisible(true);
        }

        /**
         * Scrive il valore nel campo.
         * @param daAnteprima {@code true} se viene dal calcolo
         * @param info        il prezzo trovato (per il testo sotto la riga e il campo 40), {@code null} se il valore non viene da un calcolo
         */
        void ImpostaValore(String testo, boolean daAnteprima, Prezzi.InfoPrezzo info) {
            scrivendo = true;
            try {
                valore.setText(testo);
            } finally {
                scrivendo = false;
            }
            calcolato = daAnteprima;
            info40 = daAnteprima && info != null ? info.Ritorna40() : "";
            if (daAnteprima && info != null) {
                String pu = info.prezzoUnitario == null ? "" : info.prezzoUnitario.stripTrailingZeros().toPlainString();
                String istante = info.timestamp == 0 ? "" : FunzioniDate.DataItaliana(info.RitornaStringData());
                //Una moneta il cui valore è esatto (l'euro) non ha una fonte da citare
                boolean conFonte = info.Fonte != null && !info.Fonte.isBlank();
                origine.setText("<html>" + (pu.isEmpty() ? "" : Moneta().replace("<", "&lt;") + " a " + pu + " euro")
                        + (conFonte ? (pu.isEmpty() ? "" : ", ") + "fonte " + info.Fonte.replace("<", "&lt;")
                                + (istante.isEmpty() ? "" : ", " + istante) : "") + "</html>");
                origine.setVisible(true);
            } else {
                origine.setVisible(false);
            }
            revalidate();
        }

        /** Chi scrive a mano nel valore sostituisce il valore calcolato: perde le informazioni di prezzo. */
        private void ModificatoDaChiScrive() {
            if (scrivendo) return;
            calcolato = false;
            info40 = "";
            origine.setVisible(false);
            cambiato.run();
        }

        /** La riga è cambiata: un valore calcolato non vale più e torna vuoto. Un valore scritto a mano resta. */
        void Invalida() {
            if (calcolato) ImpostaValore("", false, null);
        }

        /**
         * Calcola il valore in euro con l'anteprima del prezzo.
         * @param mostraErrori se {@code false} (calcolo di tutte le righe) i problemi di una riga si saltano in silenzio: l'errore
         *                     si vede comunque nel riepilogo della maschera
         */
        void Calcola(boolean mostraErrori) {
            RigaCommissione c = Leggi();
            String problema = null;
            if (c.moneta.isBlank()) problema = "Scegli la moneta della commissione";
            else if (!Funzioni.isNumeric(c.quantita, false) || new BigDecimal(c.quantita).signum() <= 0)
                problema = "Scrivi la quantità della commissione";
            if (problema != null) {
                if (mostraErrori) Messaggi.WarningMessage("Commissione incompleta", problema, SwingUtilities.getWindowAncestor(this));
                return;
            }
            Prezzi.InfoPrezzo ip = calcolaPrezzo.calcola(c.tipo, c.moneta, c.quantita);
            if (ip == null || ip.prezzoQta == null) {
                if (mostraErrori) Messaggi.WarningMessage("Prezzo non trovato",
                        "Non è stato trovato nessun prezzo per questa commissione.<br>Puoi scrivere il valore a mano.",
                        SwingUtilities.getWindowAncestor(this));
                return;
            }
            ImpostaValore(ip.prezzoQta.abs().setScale(2, RoundingMode.HALF_UP).toPlainString(), true, ip);
            cambiato.run();
        }

        RigaCommissione Leggi() {
            //Il segno si toglie solo davanti: un "-" dentro l'esponente (1E-8) è parte del numero, non la direzione (bug M7)
            String q = quantita.getText().replace(",", ".").trim();
            if (q.startsWith("-")) q = q.substring(1).trim();
            return new RigaCommissione(tipo.getSelectedItem().toString(),
                    Moneta().replace(";", "").replace(",", "").trim(),
                    q,
                    valore.getText().replace(",", ".").trim(),
                    calcolato ? info40 : "");
        }
    }
}
