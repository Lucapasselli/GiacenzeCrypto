package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

/**
 * Scheda «Le mie dichiarazioni» di Dichiarazioni (21/12/2026), scritta a mano: una sezione per ogni anno d'imposta, dove la dichiarazione si
 * prepara, si completa e si segna come presentata (dal 23/12/2026 i quadri nascono solo da qui). I passi e gli stati sono in
 * {@link Principale_DichiarazioneAnno}, i numeri e le domande in {@link Principale_MieDichiarazioni}. Il calcolo lo fa {@code Principale}
 * tramite {@link Calcolo}. Le sezioni e la rilettura sono di {@link PannelloASezioni}.
 */
public class GUI_MieDichiarazioni_Pannello extends PannelloASezioni {

    private static final long serialVersionUID = 1L;
    /** Le chiavi delle sezioni con gli anni di cui si preparano solo i quadri: quelli prima del 2023 e quelli dopo l'ultimo calcolato. */
    private static final String ANNI_VECCHI = "vecchi", ANNI_NUOVI = "nuovi";

    /** Quello che la scheda chiede alla finestra principale, che ha le tabelle e le opzioni dei due quadri. */
    interface Calcolo {

        /**
         * Calcola e archivia i quadri dell'anno.
         *
         * @param nuovaVersione anche quelli già segnati come presentati
         * @return {@code true} se è stato archiviato almeno un quadro
         */
        boolean Prepara(int anno, boolean nuovaVersione);

        /** @return l'impronta dei dati di adesso per il quadro dell'anno ({@link Principale_DichiarazioneAnno#ImprontaDati}) */
        String ImprontaDati(Dichiarazioni.Famiglia fam, String anno);

        /** Porta alla scheda del quadro (RT o RW), dove si guardano i numeri e si correggono gli errori. */
        void ApriCalcolo(Dichiarazioni.Famiglia fam, int anno);

        void ApriArchivio();
    }

    private final java.util.function.IntConsumer ApriVersamenti;
    private final java.util.function.IntConsumer ApriRiporti;
    private final Calcolo Calcolo;
    private List<Principale_MieDichiarazioni.Riquadro> Ultimi = List.of();
    /** Il percorso di ogni anno mostrato, dell'ultima lettura. */
    private final Map<Integer, Principale_DichiarazioneAnno.Percorso> Percorsi = new HashMap<>();
    private final Map<Integer, Principale_DichiarazioneAnno.Situazione> Situazioni = new HashMap<>();
    /** Gli anni cambiati dall'ultima risposta, con l'anno della risposta: lo dice il loro riquadro. */
    private final Map<Integer, Integer> CambiatiDa = new HashMap<>();

    /**
     * @param apriVersamenti porta alla scheda Versamenti sull'anno dato
     * @param apriRiporti    porta alla scheda Riporti sull'anno dato
     */
    GUI_MieDichiarazioni_Pannello(java.util.function.IntConsumer apriVersamenti, java.util.function.IntConsumer apriRiporti, Calcolo calcolo) {
        super("Le mie dichiarazioni", DocumentiAiuto.MIE_DICHIARAZIONI, "Rilegge le dichiarazioni, le risposte e i versamenti");
        this.ApriVersamenti = apriVersamenti;
        this.ApriRiporti = apriRiporti;
        this.Calcolo = calcolo;
    }

    @Override
    protected void PrimaDiAggiornare() {
        CambiatiDa.clear();
    }

    /** @return i riquadri dell'ultima lettura: serve ai test e alle prove */
    List<Principale_MieDichiarazioni.Riquadro> Riquadri() {
        return Ultimi;
    }

    /** @return il percorso dell'anno nell'ultima lettura, {@code null} se l'anno non c'è: serve ai test e alle prove */
    Principale_DichiarazioneAnno.Percorso Percorso(int anno) {
        return Percorsi.get(anno);
    }

    /** Apre la sezione dell'anno e la porta a vista. */
    void MostraAnno(int anno) {
        Mostra(Chiave(anno));
    }

    /** @return la sezione in cui sta l'anno */
    private static String Chiave(int anno) {
        return anno < Principale_Versamenti.ANNO_MINIMO ? ANNI_VECCHI : anno > Principale_Versamenti.ANNO_MASSIMO ? ANNI_NUOVI : String.valueOf(anno);
    }

    @Override
    protected void Costruisci() {
        Principale_MieDichiarazioni.Dati d = Principale_MieDichiarazioni.Leggi(Oggi());
        //Le risposte possono essere cambiate anche in Riporti e Versamenti: i PDF in preparazione si allineano prima di mostrare qualcosa
        Principale_DichiarazioneAnno.Aggiornamento pdf = Principale_DichiarazioneAnno.AggiornaPdf(d);
        List<Integer> anni = Principale_DichiarazioneAnno.Anni(Principale.MappaCryptoWallet.values(), d.elenco(), Oggi().getYear());
        Ultimi = Principale_MieDichiarazioni.ConAnniDaPreparare(d, anni);
        Percorsi.clear();
        Situazioni.clear();
        for (Principale_MieDichiarazioni.Riquadro r : Ultimi) {
            Principale_DichiarazioneAnno.Situazione s = Situa(r.anno(), d, pdf);
            Situazioni.put(r.anno(), s);
            Percorsi.put(r.anno(), Principale_DichiarazioneAnno.Calcola(r, s));
        }
        Aggiungi(Descrizione());
        Aggiungi(PrimaDiCominciare(d));
        if (Ultimi.isEmpty()) {
            JTextArea t = GUI_Dashboard.TestoACapo("Non ci sono movimenti di anni già chiusi, quindi non c'è ancora nessuna dichiarazione da preparare."
                    + "\nQuando ci sono, qui compare una sezione per ogni anno.");
            Aggiungi(new SezioneEspandibile(SezioniUI.Titolo("Nessuna dichiarazione da preparare", null), null, t, true, null));
        }
        List<Integer> nuovi = anni.stream().filter(a -> a > Principale_Versamenti.ANNO_MASSIMO).toList();
        if (!nuovi.isEmpty()) {
            Aggiungi(SoloQuadri(ANNI_NUOVI, nuovi, "Anni dopo il " + Principale_Versamenti.ANNO_MASSIMO,
                    "Dal " + (Principale_Versamenti.ANNO_MASSIMO + 1) + " le cripto-attività hanno due aliquote, e questa versione del programma non ha ancora i moduli nuovi."
                    + "\nPer questi anni prepara solo il W/RW, senza i righi del credito e i versamenti.", d, pdf));
        }
        Integer daAprire = DaAprire();
        //Dal più recente: con gli anni le sezioni chiuse restano una riga ciascuna, e la più recente è in cima
        for (int i = Ultimi.size() - 1; i >= 0; i--) {
            Principale_MieDichiarazioni.Riquadro r = Ultimi.get(i);
            Aggiungi(SezioneAnno(r, daAprire != null && daAprire == r.anno()));
        }
        List<Integer> vecchi = anni.stream().filter(a -> a < Principale_Versamenti.ANNO_MINIMO).toList();
        if (!vecchi.isEmpty()) {
            Aggiungi(SoloQuadri(ANNI_VECCHI, vecchi, "Anni prima del " + Principale_Versamenti.ANNO_MINIMO,
                    "Per questi anni il programma prepara i quadri, ma non calcola i righi dell'imposta e i versamenti: valevano regole diverse.", d, pdf));
        }
    }

    private Principale_DichiarazioneAnno.Situazione Situa(int anno, Principale_MieDichiarazioni.Dati d, Principale_DichiarazioneAnno.Aggiornamento pdf) {
        return Principale_DichiarazioneAnno.Situa(anno, d, pdf, f -> Calcolo.ImprontaDati(f, String.valueOf(anno)));
    }

    /**
     * La sezione che nasce aperta, quella su cui c'è da fare qualcosa adesso: la più vecchia con delle risposte da dare, perché gli anni dopo
     * partono da lei, altrimenti la più recente ancora da preparare o da aggiornare.
     */
    private Integer DaAprire() {
        for (Principale_MieDichiarazioni.Riquadro r : Ultimi) if (r.DaFare() > 0 && r.attesa() == null) return r.anno();
        for (int i = Ultimi.size() - 1; i >= 0; i--) {
            Principale_DichiarazioneAnno.Azione a = Percorsi.get(Ultimi.get(i).anno()).azione();
            if (a == Principale_DichiarazioneAnno.Azione.PREPARA || a == Principale_DichiarazioneAnno.Azione.AGGIORNA) return Ultimi.get(i).anno();
        }
        return null;
    }

    /** La descrizione della scheda, chiusa finché l'utente non la apre. */
    private SezioneEspandibile Descrizione() {
        SezioniUI.Corpo corpo = new SezioniUI.Corpo(1);
        corpo.Intera(GUI_Dashboard.TestoACapo("Qui si prepara la dichiarazione delle cripto-attività, un anno per volta."
                + "\nOgni anno ha una sezione con cinque passi, e il pulsante a destra dell'intestazione fa sempre la prossima cosa da fare."
                + "\nNon serve conoscere i righi: ogni numero ha un nome in parole semplici, il rigo del modulo accanto e l'icona Info che lo spiega."), 0, 0, 2);

        corpo.Intera(SezioniUI.Sottotitolo("I cinque passi"), 12, 0, 2);
        corpo.Punto("1.", "Modello.\nDici se presenti il 730 o i Redditi Persone fisiche, così vedi solo i quadri che ti servono.");
        corpo.Punto("2.", "Movimenti e quadri.\nIl programma calcola insieme il T/RT e il W/RW.\nSe trova degli errori te li dice prima, e ti porta alla scheda dove si correggono.");
        corpo.Punto("3.", "Dati da completare.\nIl programma chiede solo quello che non può sapere e che cambia un numero: un credito avanzato, una perdita da riportare, gli acconti versati.\nAlla fine confermi l'imposta calcolata.");
        corpo.Punto("4.", "Documenti.\nI PDF dei quadri, gli Excel con i dettagli, i report e il riepilogo per la compilazione.");
        corpo.Punto("5.", "Presentazione.\nDopo averla inviata la segni come presentata, e da lì i suoi PDF non cambiano più.");

        corpo.Intera(SezioniUI.Sottotitolo("I PDF seguono le risposte"), 12, 0, 2);
        corpo.Punto("•", "Finché una dichiarazione è in preparazione ce n'è una sola per anno.\nSe cambi una risposta il programma riscrive i suoi PDF, e se la prepari di nuovo prende il posto di quella di prima.");
        corpo.Punto("•", "Se dopo il calcolo cambiano dei movimenti o delle opzioni, la sezione lo dice e il pulsante diventa Aggiorna la dichiarazione.");
        corpo.Punto("•", "Finché manca un dato i PDF hanno la scritta INCOMPLETA, con l'elenco di quello che manca.");
        corpo.Punto("•", "Una dichiarazione presentata si corregge con Prepara una nuova versione: quella inviata resta com'è.");

        corpo.Intera(SezioniUI.Sottotitolo("Gli stati di un anno"), 12, 0, 2);
        corpo.Stato("Da preparare", SezioniUI.Colore.GRIGIO, "Il T/RT e il W/RW dell'anno non sono ancora stati calcolati qui.");
        corpo.Stato("Da completare", SezioniUI.Colore.BLU, "Mancano delle risposte, oppure uno dei due quadri.");
        corpo.Stato("In attesa", SezioniUI.Colore.BLU, "Va prima completato un anno precedente, da cui questo dipende.\nI numeri possono ancora cambiare.");
        corpo.Stato("Da aggiornare", SezioniUI.Colore.ARANCIO, "Dopo il calcolo sono cambiati dei movimenti o delle opzioni.");
        corpo.Stato("Da versare", SezioniUI.Colore.ARANCIO, "Le risposte ci sono, resta da versare l'importo indicato.");
        corpo.Stato("Da presentare", SezioniUI.Colore.BLU, "Non manca niente, resta da inviarla e segnarla come presentata.");
        corpo.Stato("Presentata", SezioniUI.Colore.VERDE, "È segnata come presentata e non resta niente da versare.");

        corpo.Intera(SezioniUI.Sottotitolo("Da sapere"), 12, 0, 2);
        corpo.Punto("•", "Ogni dichiarazione parte da quella prima: un credito avanzato, una perdita da riportare, gli acconti del bollo.\nPer questo gli anni si completano dal più vecchio, e una risposta può cambiare i numeri degli anni dopo, che lo dicono nell'intestazione.");
        corpo.Punto("•", "Una risposta data non si chiede più, zero compreso.\nUn campo vuoto o Lo decido dopo non scrive niente, e la domanda resta.");
        corpo.Punto("•", "Una risposta data si cambia con Modifica le risposte.\nLe schede Riporti e Versamenti usano gli stessi dati, e una correzione fatta lì vale anche qui.");
        corpo.Punto("•", "Le schede Plusvalenze (T/RT) e Valori e bollo (W/RW) servono a guardare i numeri in dettaglio e a correggere gli errori.");
        corpo.Punto("•", "Quello che resta da versare conta solo i versamenti scritti nella scheda Versamenti.");
        corpo.Punto("•", "I numeri dei righi e i versamenti ci sono dal " + Principale_Versamenti.ANNO_MINIMO + " al " + Principale_Versamenti.ANNO_MASSIMO
                + ".\nPer gli altri anni si preparano solo i quadri.");
        corpo.Punto("•", "Il programma non dà consulenza fiscale.\nPrima di un versamento conviene riscontrare gli importi con un professionista.\nIl manuale completo si apre con Guida, in alto.");
        return Sezione("descrizione", SezioniUI.Titolo("Come funziona questa scheda", "I cinque passi di una dichiarazione, gli stati e quando i PDF si aggiornano"), null, corpo, false);
    }

    /** La sezione delle minusvalenze di anni che il programma non conosce. */
    private SezioneEspandibile PrimaDiCominciare(Principale_MieDichiarazioni.Dati d) {
        JPanel corpo = new JPanel();
        corpo.setOpaque(false);
        corpo.setLayout(new BoxLayout(corpo, BoxLayout.Y_AXIS));
        List<Principale_Riporti.Minusvalenza> amano = Principale_MieDichiarazioni.ScritteAMano(d);
        StringBuilder sb = new StringBuilder("Il programma conosce solo le perdite delle dichiarazioni preparate qui."
                + "\nSe hai minusvalenze di anni prima, per esempio di quando non usavi ancora il programma, scrivile qui: senza, il programma non le usa."
                + "\nI crediti avanzati da una dichiarazione che il programma non ha si chiedono nella sezione del primo anno.");
        if (!amano.isEmpty()) {
            sb.append("\nQuelle scritte a mano:");
        }
        JTextArea t = GUI_Dashboard.TestoACapo(sb.toString());
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        corpo.add(t);
        for (Principale_Riporti.Minusvalenza m : amano) {
            JPanel riga = SezioniUI.Fila(FlowLayout.LEFT, 8, new JLabel(m.origine() + ", " + m.gruppo().testo.toLowerCase() + ": "
                    + SezioniUI.Euro(m.riportabile()) + " euro da riportare" + (m.indicata() ? "" : ", non indicata in dichiarazione")),
                    SezioniUI.Leggero("Modifica", "Modifica", "Corregge la minusvalenza del " + m.origine(), () -> ModificaMinusvalenza(m)));
            riga.setAlignmentX(Component.LEFT_ALIGNMENT);
            corpo.add(riga);
        }
        JPanel azioni = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 6));
        azioni.setOpaque(false);
        azioni.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton Aggiungi = SezioniUI.Bottone("Aggiungi una minusvalenza", "Nuovo", "Scrive la perdita di un anno che il programma non conosce");
        Aggiungi.addActionListener(e -> AggiungiMinusvalenza());
        azioni.add(Aggiungi);
        corpo.add(azioni);
        String sotto = amano.isEmpty() ? "Minusvalenze di anni che il programma non conosce: nessuna scritta a mano"
                : "Minusvalenze di anni che il programma non conosce: " + amano.size() + (amano.size() == 1 ? " scritta a mano" : " scritte a mano");
        return Sezione("prima", SezioniUI.Titolo("Prima di cominciare", sotto), null, corpo, false);
    }

    /** Lo stato dell'anno in due o tre parole, per la pillola dell'intestazione. */
    static String StatoBreve(Principale_MieDichiarazioni.Riquadro r, Principale_DichiarazioneAnno.Percorso p) {
        if (p.azione() == Principale_DichiarazioneAnno.Azione.AGGIORNA) return "Da aggiornare";
        return switch (r.stato()) {
            case COMPLETA -> p.presentata() ? "Presentata" : "Da presentare";
            case DA_VERSARE -> "Da versare";
            case MANCA_DICHIARAZIONE -> "Da preparare";
            case DA_COMPLETARE -> r.attesa() != null && r.DaFare() == 0 && r.mancanze().isEmpty() ? "In attesa del " + r.attesa() : "Da completare";
        };
    }

    private static SezioniUI.Colore ColoreStato(Principale_MieDichiarazioni.Riquadro r, Principale_DichiarazioneAnno.Percorso p) {
        if (p.azione() == Principale_DichiarazioneAnno.Azione.AGGIORNA) return SezioniUI.Colore.ARANCIO;
        return switch (r.stato()) {
            case COMPLETA -> p.presentata() ? SezioniUI.Colore.VERDE : SezioniUI.Colore.BLU;
            case DA_VERSARE -> SezioniUI.Colore.ARANCIO;
            case DA_COMPLETARE -> SezioniUI.Colore.BLU;
            case MANCA_DICHIARAZIONE -> SezioniUI.Colore.GRIGIO;
        };
    }

    private static SezioniUI.Colore Colore(Principale_DichiarazioneAnno.StatoPasso s) {
        return switch (s) {
            case FATTO -> SezioniUI.Colore.VERDE;
            case DA_FARE -> SezioniUI.Colore.BLU;
            case DA_RIFARE, DA_GUARDARE -> SezioniUI.Colore.ARANCIO;
            case ATTESA -> SezioniUI.Colore.GRIGIO;
        };
    }

    /** I numeri principali di un anno, quelli che si vedono anche a sezione chiusa: al massimo tre. */
    private static List<JPanel> NumeriPrincipali(Principale_MieDichiarazioni.Riquadro r) {
        List<JPanel> out = new ArrayList<>();
        for (Principale_MieDichiarazioni.Riga x : r.risultato()) {
            if ("1715".equals(x.codice()) && x.importo() != null && x.importo().signum() > 0) out.add(SezioniUI.Numero("Imposta sulle plusvalenze", x.importo(), null));
            if (x.nome().startsWith("Perdita da riportare") && x.importo() != null) out.add(SezioniUI.Numero("Perdita da riportare", x.importo(), null));
        }
        for (Principale_MieDichiarazioni.Riga x : r.risultato()) {
            if (x.voce() == SpiegazioniRighi.Voce.RW8_COL1 && x.importo() != null) out.add(SezioniUI.Numero("Bollo", x.importo(), null));
        }
        if (!r.versamenti().isEmpty()) out.add(SezioniUI.Numero("Da versare", r.daVersare(), null));
        return out.size() > 3 ? out.subList(0, 3) : out;
    }

    private SezioneEspandibile SezioneAnno(Principale_MieDichiarazioni.Riquadro r, boolean apertaDiPartenza) {
        Principale_DichiarazioneAnno.Percorso p = Percorsi.get(r.anno());
        // --------------------------------------------------------- intestazione: anno, stato, una riga di riassunto
        Integer da = CambiatiDa.get(r.anno());
        JPanel sinistra = SezioniUI.Testa(String.valueOf(r.anno()),
                Riassunto(r, p) + (da == null ? "" : " Cambiata dopo le risposte del " + da + "."),
                SezioniUI.Pillola(StatoBreve(r, p), ColoreStato(r, p)), MascheraUI.EtichettaPiccola("dichiarazione che si presenta nel " + (r.anno() + 1)));

        JPanel destra = new JPanel(new FlowLayout(FlowLayout.RIGHT, 18, 0));
        for (JPanel n : NumeriPrincipali(r)) destra.add(n);
        JButton prossima = Prossima(r, p);
        if (prossima != null) destra.add(prossima);

        // --------------------------------------------------------- corpo: i passi, poi i numeri
        JPanel corpo = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = -1;
        g.gridwidth = 4;
        g.weightx = 1;
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(2, 0, 2, 0);
        if (da != null) {
            g.gridy++;
            JLabel avviso = new JLabel("Cambiata dopo le risposte del " + da + ", perché questa dichiarazione parte da quella.");
            avviso.setFont(avviso.getFont().deriveFont(Font.ITALIC));
            corpo.add(avviso, g);
        }
        g.insets = new Insets(4, 0, 4, 0);
        for (Principale_DichiarazioneAnno.Voce v : p.voci()) {
            g.gridy++;
            corpo.add(Passo(v, Pulsanti(v.passo(), r, p)), g);
        }

        if (!r.risultato().isEmpty()) {
            g.gridy++;
            g.insets = new Insets(8, 0, 2, 0);
            corpo.add(SezioniUI.Sottotitolo(r.DaFare() > 0 || r.attesa() != null ? "Con i dati di adesso risulta" : "Risulta"), g);
            g.insets = new Insets(1, 0, 1, 0);
            for (Principale_MieDichiarazioni.Riga x : r.risultato()) {
                g.gridy++;
                RigaRisultato(corpo, g, x.nome(), x.rigo(), x.importo(), x.voce() == null ? null
                        : SpiegazioniRighi.Testo(x.voce(), r.anno()) + (x.codice() == null ? "" : "\n" + SpiegazioniRighi.Codice(x.codice())),
                        DelGuadagno(x) ? SezioniUI.Leggero("Da dove viene", "Occhio", "Racconta l'anno in parole semplici: da dove viene il risultato e quanto valevano le cripto",
                                () -> AnnoInBreve(r.anno())) : null);
            }
        }
        if (!r.versamenti().isEmpty()) {
            g.gridy++;
            g.gridx = 0;
            g.gridwidth = 4;
            g.insets = new Insets(10, 0, 2, 0);
            corpo.add(SezioniUI.Sottotitolo("Versamenti con il modello F24"), g);
            g.insets = new Insets(1, 0, 1, 0);
            for (Principale_Versamenti.Riga v : r.versamenti()) {
                g.gridy++;
                String rigo = "codice " + v.voce().codice + ", entro il " + v.scadenza().format(GUI_VersamentoF24.FORMATO_DATA);
                RigaRisultato(corpo, g, v.voce().nome + ": " + v.stato().testo.toLowerCase()
                        + (v.versato() != null && v.versato().signum() > 0 ? ", versati " + SezioniUI.Euro(v.versato()) + " euro" : ""),
                        rigo, v.residuo() == null ? v.dovuto() : v.residuo(), SpiegazioniRighi.Codice(v.voce().codice));
            }
            if (r.daVersare().signum() > 0) {
                g.gridy++;
                g.insets = new Insets(6, 0, 2, 0);
                JTextArea nota = GUI_Dashboard.TestoACapo("Quello che resta da versare conta solo i versamenti scritti nella scheda Versamenti."
                        + "\nUn versamento già fatto si scrive lì con Aggiungi un versamento, e il residuo si aggiorna.");
                nota.setForeground(MascheraUI.ColoreSecondario());
                corpo.add(nota, g);
            }
        }

        RisposteDate(corpo, g, r);

        if (r.stato() != Principale_MieDichiarazioni.Stato.MANCA_DICHIARAZIONE) {
            JPanel azioni = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
            azioni.setOpaque(false);
            JButton Versamenti = SezioniUI.Bottone("Apri Versamenti", "Invia", "Porta alla scheda Versamenti, per scrivere i versamenti fatti e preparare l'F24");
            Versamenti.addActionListener(e -> ApriVersamenti.accept(r.anno()));
            azioni.add(Versamenti);
            JButton Riporti = SezioniUI.Bottone("Apri Riporti", "Documento", "Porta alla scheda Riporti, con tutti i righi e le minusvalenze");
            Riporti.addActionListener(e -> ApriRiporti.accept(r.anno()));
            azioni.add(Riporti);
            g.gridy++;
            g.gridx = 0;
            g.gridwidth = 4;
            g.insets = new Insets(8, 0, 0, 0);
            corpo.add(azioni, g);
        }
        return Sezione(String.valueOf(r.anno()), sinistra, destra, corpo, apertaDiPartenza);
    }

    /** La riga sotto l'anno: una cosa sola, la più importante. */
    static String Riassunto(Principale_MieDichiarazioni.Riquadro r, Principale_DichiarazioneAnno.Percorso p) {
        if (p.azione() == Principale_DichiarazioneAnno.Azione.AGGIORNA) return "Dopo il calcolo sono cambiati dei movimenti o delle opzioni.";
        if (r.stato() == Principale_MieDichiarazioni.Stato.COMPLETA && !p.presentata()) return "Non manca niente e non resta niente da versare. Resta da presentarla.";
        return Principale_MieDichiarazioni.Riassunto(r) + (r.stato() == Principale_MieDichiarazioni.Stato.DA_VERSARE && p.presentata() ? " È già segnata come presentata." : "");
    }

    /** Il pulsante dell'intestazione: la prossima cosa da fare, {@code null} se non c'è niente. */
    private JButton Prossima(Principale_MieDichiarazioni.Riquadro r, Principale_DichiarazioneAnno.Percorso p) {
        int anno = r.anno();
        return switch (p.azione()) {
            case PREPARA -> Pulsante(p.azione().testo, "Calcolatrice", "Calcola il T/RT e il W/RW del " + anno + " e prepara i PDF", () -> Prepara(anno, false));
            case AGGIORNA -> Pulsante(p.azione().testo, "Aggiorna", "Ricalcola i quadri del " + anno + " con i movimenti di adesso e riscrive i PDF", () -> Prepara(anno, false));
            case RISPONDI -> Pulsante(p.azione().testo, "Modifica", "Chiede i dati che mancano per questa dichiarazione", () -> Rispondi(r));
            case APRI -> Pulsante(p.azione().testo, "PDF", "Apre i quadri del " + anno + " per il modello scelto", () -> ApriPdf(DellAnno(anno), Principale_DichiarazioneAnno.Modello(anno)));
            case NESSUNA -> null;
        };
    }

    private static JButton Pulsante(String testo, String icona, String suggerimento, Runnable azione) {
        JButton b = SezioniUI.Bottone(testo, icona, suggerimento);
        b.addActionListener(e -> azione.run());
        return b;
    }

    /** Un passo: il nome, lo stato e a destra il testo con i suoi pulsanti sotto. */
    private static JPanel Passo(Principale_DichiarazioneAnno.Voce v, List<JPanel> pulsanti) {
        JPanel riga = new JPanel(new BorderLayout(10, 0));
        riga.setOpaque(false);
        JLabel nome = SezioniUI.Grassetto((v.passo().ordinal() + 1) + ". " + v.passo().testo, 0);
        nome.setPreferredSize(new java.awt.Dimension(LARGHEZZA_NOME, nome.getPreferredSize().height));
        JPanel stato = SezioniUI.Fila(FlowLayout.LEFT, 0, nome, SezioniUI.Pillola(v.stato().testo, Colore(v.stato())));
        stato.setPreferredSize(new java.awt.Dimension(LARGHEZZA_NOME + 115, stato.getPreferredSize().height));
        riga.add(stato, BorderLayout.WEST);
        JPanel destra = new JPanel(new BorderLayout(0, 2));
        destra.setOpaque(false);
        destra.add(GUI_Dashboard.TestoACapo(v.testo()), BorderLayout.CENTER);
        if (!pulsanti.isEmpty()) {
            JPanel sotto = new JPanel();
            sotto.setOpaque(false);
            sotto.setLayout(new BoxLayout(sotto, BoxLayout.Y_AXIS));
            for (JPanel fila : pulsanti) sotto.add(fila);
            destra.add(sotto, BorderLayout.SOUTH);
        }
        riga.add(destra, BorderLayout.CENTER);
        return riga;
    }

    private static final int LARGHEZZA_NOME = 175;

    /** I pulsanti di un passo, una fila per riga (che su una finestra stretta va a capo). */
    private List<JPanel> Pulsanti(Principale_DichiarazioneAnno.Passo passo, Principale_MieDichiarazioni.Riquadro r, Principale_DichiarazioneAnno.Percorso p) {
        int anno = r.anno();
        List<Dichiarazioni.Dichiarazione> ci = DellAnno(anno);
        List<Component> prima = new ArrayList<>(), seconda = new ArrayList<>();
        switch (passo) {
            case MODELLO -> prima.add(SezioniUI.Leggero(Principale_DichiarazioneAnno.Modello(anno) == null ? "Scegli il modello" : "Cambia", "Modifica",
                    "Dice quale modello presenti per il " + anno, () -> {
                        Principale_DichiarazioneAnno.ChiediModello(anno, Proprietario());
                        RicaricaSezione(anno);
                    }));
            case QUADRI -> {
                if (ci.isEmpty()) break;
                if (!p.presentata()) prima.add(SezioniUI.Leggero("Ricalcola", "Avvia", "Calcola di nuovo i quadri del " + anno + " e riscrive PDF, Excel e report", () -> Prepara(anno, false)));
                prima.add(SezioniUI.Leggero("Guarda il T/RT", "Occhio", "Porta alla scheda Plusvalenze (T/RT), dove si guardano i dettagli e si correggono gli errori",
                        () -> Calcolo.ApriCalcolo(Dichiarazioni.Famiglia.RT, anno)));
                prima.add(SezioniUI.Leggero("Guarda il W/RW", "Occhio", "Porta alla scheda Valori e bollo (W/RW), dove si guardano i dettagli e si correggono gli errori",
                        () -> Calcolo.ApriCalcolo(Dichiarazioni.Famiglia.RW, anno)));
            }
            case DATI -> {
                if (r.DaFare() > 0) prima.add(SezioniUI.Leggero("Rispondi", "Modifica", "Chiede i dati che mancano per questa dichiarazione", () -> Rispondi(r)));
                if (r.date().Correggibili()) {
                    prima.add(SezioniUI.Leggero("Modifica le risposte", "Modifica", "Riapre le risposte già date per questa dichiarazione, con i valori di adesso", () -> ModificaRisposte(r)));
                }
            }
            case DOCUMENTI -> {
                if (ci.isEmpty()) break;
                Principale_RiepilogoCompilazione.Modello m = Principale_DichiarazioneAnno.Modello(anno);
                for (Dichiarazioni.Dichiarazione d : ci) for (String nome : Pdf(d, m)) prima.add(File(d, nome, "Quadro " + nome.split("_")[1]));
                prima.add(SezioniUI.Leggero("Riepilogo per la compilazione", "Documento",
                        "Prepara un PDF con i righi da scrivere nel modello, con i dati di adesso", () -> Riepilogo(anno)));
                for (Dichiarazioni.Dichiarazione d : ci) {
                    seconda.add(File(d, Principale_DichiarazioneAnno.NomeExcel(d.Fam, d.Anno), "Excel " + d.Fam.Etichetta));
                    String report = Principale_ReportHtml_Dati.NomeFile(d);
                    if (d.File.containsKey(report)) seconda.add(File(d, report, "Report " + d.Fam.Etichetta));
                }
                seconda.add(SezioniUI.Leggero("Archivio", "Carica", "Porta alla scheda Archivio dichiarazioni, con tutti i file, le note e gli allegati", Calcolo::ApriArchivio));
            }
            case PRESENTATA -> {
                if (ci.isEmpty()) break;
                List<Dichiarazioni.Dichiarazione> nuove = Situazioni.get(anno).nuove();
                if (ci.stream().anyMatch(d -> !d.Definitiva)) {
                    prima.add(SezioniUI.Leggero("Segna come presentata", "Conferma", "Da premere dopo averla inviata: i suoi PDF non cambiano più", () -> SegnaPresentata(anno, ci)));
                } else if (nuove.isEmpty()) {
                    prima.add(SezioniUI.Leggero("Prepara una nuova versione", "Avvia",
                            "Ricalcola i quadri per correggere la dichiarazione: quella presentata resta com'è", () -> Prepara(anno, true)));
                }
                if (!nuove.isEmpty()) {
                    prima.add(SezioniUI.Leggero("Apri i PDF della nuova versione", "Documento", "Apre i quadri della versione in preparazione",
                            () -> ApriPdf(nuove, Principale_DichiarazioneAnno.Modello(anno))));
                    prima.add(SezioniUI.Leggero("Ricalcola la nuova versione", "Avvia", "Calcola di nuovo la versione in preparazione", () -> Prepara(anno, true)));
                    prima.add(SezioniUI.Leggero("Segna come presentata la nuova versione", "Conferma",
                            "Da premere dopo averla inviata: prende il posto di quella presentata prima", () -> SegnaPresentata(anno, nuove)));
                }
                if (ci.stream().anyMatch(d -> d.Definitiva)) {
                    seconda.add(SezioniUI.Leggero("Togli il segno di presentata", "Annulla", "Serve se l'hai segnata per errore", () -> {
                        if (Principale_DichiarazioneAnno.TogliPresentata(anno, ci, Proprietario())) RicaricaSezione(anno);
                    }));
                }
            }
        }
        List<JPanel> out = new ArrayList<>();
        for (List<Component> fila : List.of(prima, seconda)) if (!fila.isEmpty()) out.add(SezioniUI.FilaACapo(4, fila.toArray(Component[]::new)));
        return out;
    }

    /** Il pulsante che apre un file della dichiarazione; spento se il file non c'è più. */
    private JButton File(Dichiarazioni.Dichiarazione d, String nome, String testo) {
        java.io.File f = new java.io.File(d.Cartella, nome);
        JButton b = SezioniUI.Leggero(testo, "ApriLink", "Apre " + nome, () -> Principale_Dichiarazioni.ApriFile(f, Proprietario()));
        b.setEnabled(f.isFile());
        return b;
    }

    /** @return i PDF della dichiarazione per il modello scelto, tutti e due se non si sa quale */
    private static List<String> Pdf(Dichiarazioni.Dichiarazione d, Principale_RiepilogoCompilazione.Modello m) {
        List<String> nomi = Principale_DichiarazioneAnno.NomiPdf(d.Fam, d.Anno);
        return m == null ? nomi : List.of(nomi.get(m == Principale_RiepilogoCompilazione.Modello.M730 ? 0 : 1));
    }

    /** @return le dichiarazioni dell'anno che la scheda usa, prima il T/RT */
    private List<Dichiarazioni.Dichiarazione> DellAnno(int anno) {
        Principale_DichiarazioneAnno.Situazione s = Situazioni.get(anno);
        List<Dichiarazioni.Dichiarazione> out = new ArrayList<>();
        if (s != null && s.rt() != null) out.add(s.rt());
        if (s != null && s.rw() != null) out.add(s.rw());
        return out;
    }

    private void ApriPdf(List<Dichiarazioni.Dichiarazione> quali, Principale_RiepilogoCompilazione.Modello m) {
        for (Dichiarazioni.Dichiarazione d : quali) {
            for (String nome : Pdf(d, m)) Principale_Dichiarazioni.ApriFile(new java.io.File(d.Cartella, nome), Proprietario());
        }
    }

    /** Prepara la dichiarazione dell'anno, poi chiede subito i dati che mancano: i PDF si riscrivono con le risposte. */
    private void Prepara(int anno, boolean nuovaVersione) {
        List<Principale_MieDichiarazioni.Riquadro> prima = Ultimi;
        if (!Calcolo.Prepara(anno, nuovaVersione)) {
            //il modello può essere stato scelto anche se poi l'utente ha annullato, oppure siamo già in un'altra scheda
            if (isShowing()) RicaricaSezione(anno);
            return;
        }
        MostraAnno(anno);
        if (!Principale_Versamenti.AnnoSupportato(anno)) {
            RispondiAnnoVecchio(anno);
            return;
        }
        Principale_MieDichiarazioni.Riquadro r = nuovaVersione ? null : Rileggi(anno);
        if (r != null && r.DaFare() > 0) Rispondi(r, prima);
        else RicaricaDopo(anno, prima);
        //le domande hanno ridisegnato la scheda: si torna all'inizio della sezione, dove si vede com'è finita
        MostraAnno(anno);
    }

    private void SegnaPresentata(int anno, List<Dichiarazioni.Dichiarazione> quali) {
        //Si rilegge adesso e si riprova a riscrivere i PDF: dopo il segno non cambiano più, e chi li teneva aperti può averli chiusi
        Principale_MieDichiarazioni.Dati d = Principale_MieDichiarazioni.Leggi(Oggi());
        Principale_DichiarazioneAnno.Aggiornamento pdf = Principale_DichiarazioneAnno.AggiornaPdf(d);
        Set<String> id = quali.stream().map(Dichiarazioni.Dichiarazione::Id).collect(java.util.stream.Collectors.toSet());
        List<Dichiarazioni.Dichiarazione> adesso = d.elenco().stream().filter(x -> id.contains(x.Id())).toList();
        Principale_DichiarazioneAnno.SegnaPresentata(anno, adesso, Principale_DichiarazioneAnno.AvvisiPresentata(Situa(anno, d, pdf), adesso), Proprietario());
        RicaricaSezione(anno);
    }

    /** Ridisegna lasciando la sezione dell'anno com'è. */
    private void RicaricaSezione(int anno) {
        TieniComE(Chiave(anno));
        Ricarica();
    }

    // ------------------------------------------------------------------------------------------------ anni di cui si preparano solo i quadri
    /**
     * Gli anni per cui il programma prepara i quadri ma non conosce i righi dell'imposta e i versamenti: una riga ciascuno.
     *
     * @param perche perché per quegli anni è così, una frase per riga
     */
    private SezioneEspandibile SoloQuadri(String chiave, List<Integer> anni, String titolo, String perche, Principale_MieDichiarazioni.Dati d,
            Principale_DichiarazioneAnno.Aggiornamento pdf) {
        SezioniUI.Corpo corpo = new SezioniUI.Corpo(3);
        corpo.Intera(GUI_Dashboard.TestoACapo(perche), 0, 0, 6);
        for (int i = anni.size() - 1; i >= 0; i--) {
            int anno = anni.get(i);
            Principale_DichiarazioneAnno.Situazione s = Situa(anno, d, pdf);
            Situazioni.put(anno, s);
            List<Dichiarazioni.Dichiarazione> ci = DellAnno(anno);
            boolean presentata = !ci.isEmpty() && ci.stream().allMatch(x -> x.Definitiva);
            List<Component> pulsanti = new ArrayList<>();
            if (!presentata) {
                pulsanti.add(SezioniUI.Leggero(ci.isEmpty() ? "Prepara" : "Ricalcola", "Avvia", "Calcola i quadri del " + anno + " e prepara i PDF", () -> Prepara(anno, false)));
            }
            if (!ci.isEmpty()) {
                pulsanti.add(SezioniUI.Leggero("Apri i PDF", "ApriLink", "Apre i quadri del " + anno,
                        () -> ApriPdf(DellAnno(anno), anno < Principale_Versamenti.ANNO_MINIMO ? Principale_RiepilogoCompilazione.Modello.REDDITI_PF : Principale_DichiarazioneAnno.Modello(anno))));
                if (s.rt() != null && !Principale_RiportiGuida.DomandeAnnoVecchio(d, s.rt()).isEmpty()) {
                    pulsanti.add(SezioniUI.Leggero("Rispondi", "Modifica", "Chiede se le perdite dell'anno sono indicate nella dichiarazione", () -> {
                        RispondiAnnoVecchio(anno);
                    }));
                }
                if (presentata) {
                    pulsanti.add(SezioniUI.Leggero("Togli il segno di presentata", "Annulla", "Serve se l'hai segnata per errore", () -> {
                        if (Principale_DichiarazioneAnno.TogliPresentata(anno, ci, Proprietario())) RicaricaSezione(anno);
                    }));
                } else {
                    pulsanti.add(SezioniUI.Leggero("Segna come presentata", "Conferma", "Da premere se l'hai già inviata: i suoi PDF non cambiano più", () -> SegnaPresentata(anno, ci)));
                }
            }
            //Un PDF che non si è potuto riscrivere: il perché lo dice il dialogo di Segna come presentata, e Aggiorna in alto riprova
            boolean pdfVecchi = ci.stream().anyMatch(x -> pdf.nonRiuscite().containsKey(x.Id()));
            String stato = ci.isEmpty() ? "Da preparare" : presentata ? "Presentata" : !s.cambiati().isEmpty() ? "Da aggiornare" : pdfVecchi ? "PDF da riscrivere" : "In preparazione";
            SezioniUI.Colore colore = ci.isEmpty() ? SezioniUI.Colore.GRIGIO : presentata ? SezioniUI.Colore.VERDE
                    : !s.cambiati().isEmpty() || pdfVecchi ? SezioniUI.Colore.ARANCIO : SezioniUI.Colore.BLU;
            corpo.Riga(2, Set.of(), SezioniUI.Grassetto(String.valueOf(anno), 0), SezioniUI.Pillola(stato, colore), SezioniUI.Fila(FlowLayout.LEFT, 4, pulsanti.toArray(Component[]::new)));
        }
        String quali = anni.size() == 1 ? String.valueOf(anni.get(0)) : "Dal " + anni.get(0) + " al " + anni.get(anni.size() - 1);
        return Sezione(chiave, SezioniUI.Titolo(titolo, quali + ", solo i quadri"), null, corpo, false);
    }

    /** Le domande sulle perdite di un anno prima del 2023: servono agli anni dopo, che possono usarle. */
    private void RispondiAnnoVecchio(int anno) {
        Principale_MieDichiarazioni.Dati d = Principale_MieDichiarazioni.Leggi(Oggi());
        Dichiarazioni.Dichiarazione rt = Principale_Versamenti.Scegli(d.elenco(), Dichiarazioni.Famiglia.RT, anno);
        List<Principale_RiportiGuida.Domanda> domande = rt == null ? List.of() : Principale_RiportiGuida.DomandeAnnoVecchio(d, rt);
        if (!domande.isEmpty()) {
            List<Principale_RiportiGuida.Risposta> risposte = GUI_RiportiGuida.Chiedi(Proprietario(), "Dichiarazione " + anno,
                    "I dati che servono agli anni dopo.\n«Lo decido dopo» non scrive niente: la domanda resta nella riga dell'anno.", domande, "Salva le risposte");
            if (risposte != null && !Principale_RiportiGuida.Applica(risposte)) RispostaNonScritta();
        }
        if (rt != null) {
            List<Principale_Riporti.Utilizzo> uso = Principale_RiportiGuida.UsoProposto(anno, rt, d.elenco(), RiportiFiscali.LeggiMinusvalenze(), RiportiFiscali.LeggiUtilizzi());
            if (Principale_RiportiGuida.Totale(uso).signum() > 0) RegistraUso(anno, uso);
        }
        RicaricaSezione(anno);
    }

    /** Le risposte già date per l'anno, con il valore di adesso, e quelle che non coincidono più con i dati. */
    private static void RisposteDate(JPanel corpo, GridBagConstraints g, Principale_MieDichiarazioni.Riquadro r) {
        Principale_MieDichiarazioni.RisposteDate date = r.date();
        if (date.domande().isEmpty() && date.usoRegistrato().signum() == 0) return;
        g.gridy++;
        g.gridx = 0;
        g.gridwidth = 4;
        g.insets = new Insets(10, 0, 2, 0);
        corpo.add(SezioniUI.Sottotitolo("Le risposte che hai dato"), g);
        g.insets = new Insets(1, 0, 1, 0);
        for (Principale_RiportiGuida.Domanda q : date.domande()) {
            g.gridy++;
            Principale_RiportiGuida.Tipo t = q.tipo();
            if (q.minus() != null) {
                RigaRisultato(corpo, g, q.titolo(), "", q.minus().indicata() ? "indicata" : "non indicata", null);
            } else if (t == Principale_RiportiGuida.Tipo.ACCONTI_BOLLO) {
                RigaRisultato(corpo, g, q.titolo(), "RW8 colonna 4", q.credito().signum() > 0 ? "nessun altro" : "non versati", null);
            } else if (t.Rimborso()) {
                RigaRisultato(corpo, g, q.titolo() + ", chiesto a rimborso", t.rigoRimborso + " colonna 4", SezioniUI.Euro(q.rimborsoNoto()) + " €",
                        SpiegazioniRighi.Testo(t == Principale_RiportiGuida.Tipo.RIMBORSO_BOLLO ? SpiegazioniRighi.Voce.RX27_COL4 : SpiegazioniRighi.Voce.RX21_COL4, r.anno() - 1));
            } else {
                RigaRisultato(corpo, g, q.titolo(), SpiegazioniRighi.Nome(t.rigo, r.anno()), SezioniUI.Euro(q.rimborsoNoto()) + " €", SpiegazioniRighi.Testo(t.rigo, r.anno()));
            }
        }
        if (date.usoRegistrato().signum() > 0) {
            g.gridy++;
            RigaRisultato(corpo, g, "Minusvalenze degli anni prima, uso registrato", "", SezioniUI.Euro(date.usoRegistrato()) + " €", null);
        }
        if (!date.diverse().isEmpty()) {
            g.gridy++;
            g.insets = new Insets(6, 0, 2, 0);
            corpo.add(GUI_Dashboard.TestoACapo("Queste non coincidono con quello che risulta con i dati di adesso:\n- " + String.join("\n- ", date.diverse())
                    + "\nSi possono aggiornare con Modifica le risposte, oppure lasciare così se nella dichiarazione presentata c'è scritto quello."), g);
        }
    }

    private static void RigaRisultato(JPanel corpo, GridBagConstraints g, String nome, String rigo, BigDecimal importo, String spiegazione) {
        RigaRisultato(corpo, g, nome, rigo, importo, spiegazione, null);
    }

    private static void RigaRisultato(JPanel corpo, GridBagConstraints g, String nome, String rigo, BigDecimal importo, String spiegazione, JButton accanto) {
        RigaRisultato(corpo, g, nome, rigo, importo == null ? "" : SezioniUI.Euro(importo) + " €", spiegazione, accanto);
    }

    private static void RigaRisultato(JPanel corpo, GridBagConstraints g, String nome, String rigo, String valore, String spiegazione) {
        RigaRisultato(corpo, g, nome, rigo, valore, spiegazione, null);
    }

    /** @return {@code true} per la riga con il guadagno o la perdita dell'anno sulle cripto */
    private static boolean DelGuadagno(Principale_MieDichiarazioni.Riga x) {
        return x.voce() == SpiegazioniRighi.Voce.RT57 && !x.nome().startsWith("Perdita da riportare") || x.nome().startsWith("Perdita delle cripto");
    }

    /** Una riga del risultato: che cosa è, il rigo del modulo, il valore, l'icona della spiegazione e un pulsante facoltativo ({@code accanto}). */
    private static void RigaRisultato(JPanel corpo, GridBagConstraints g, String nome, String rigo, String valore, String spiegazione, JButton accanto) {
        GridBagConstraints c = (GridBagConstraints) g.clone();
        c.gridwidth = 1;
        c.gridx = 0;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        c.insets = new Insets(1, 12, 1, 12);
        corpo.add(new JLabel(nome), c);
        c.gridx = 1;
        JLabel r = new JLabel(rigo);
        r.setFont(r.getFont().deriveFont(r.getFont().getSize2D() * 0.9f));
        corpo.add(r, c);
        c.gridx = 2;
        c.anchor = GridBagConstraints.EAST;
        corpo.add(new JLabel(valore), c);
        c.gridx = 3;
        c.anchor = GridBagConstraints.WEST;
        c.weightx = 1;
        JLabel info = spiegazione == null ? null : InfoRigo.Icona(nome, spiegazione);
        if (accanto != null) {
            //l'icona resta in colonna con quelle delle altre righe
            JPanel due = SchedaUI.Bordo(6, 0);
            if (info != null) due.add(info, BorderLayout.WEST);
            due.add(accanto, BorderLayout.CENTER);
            corpo.add(due, c);
        } else if (info != null) {
            corpo.add(info, c);
        } else {
            corpo.add(new JLabel(" "), c);
        }
    }

    /**
     * Chiede le domande del riquadro con la finestra dell'archiviazione e scrive le risposte. Se le risposte fanno nascere le domande del
     * secondo tempo (l'imposta da confermare) le chiede subito, una volta sola, poi propone di registrare l'uso delle minusvalenze.
     */
    private void Rispondi(Principale_MieDichiarazioni.Riquadro r) {
        Rispondi(r, Ultimi);
    }

    /** @param prima i riquadri com'erano prima di cominciare: dicono quali anni dopo sono cambiati */
    private void Rispondi(Principale_MieDichiarazioni.Riquadro r, List<Principale_MieDichiarazioni.Riquadro> prima) {
        int anno = r.anno();
        ChiediInDueGiri(anno, r.domande());
        Principale_MieDichiarazioni.Riquadro dopo = Rileggi(anno);
        if (dopo != null && !dopo.usoProposto().isEmpty()) {
            RegistraUso(anno, dopo.usoProposto());
            //un uso tornato da registrare dopo una correzione: l'imposta scritta prima può non essere più quella che risulta
            dopo = Rileggi(anno);
            if (dopo != null) ChiediInDueGiri(anno, Principale_MieDichiarazioni.ImposteDaAggiornare(dopo));
        }
        RicaricaDopo(anno, prima);
    }

    /**
     * Riapre le risposte già date con i loro valori e scrive quelle corrette. Dopo chiede quello che la correzione ha cambiato: l'uso delle
     * minusvalenze, se quello registrato non vale più, le domande nate adesso e l'imposta, se quella calcolata è diversa da quella scritta.
     */
    private void ModificaRisposte(Principale_MieDichiarazioni.Riquadro r) {
        int anno = r.anno();
        List<Principale_MieDichiarazioni.Riquadro> prima = Ultimi;
        List<Principale_RiportiGuida.Risposta> risposte = List.of();
        if (!r.date().domande().isEmpty()) {
            risposte = GUI_RiportiGuida.Modifica(Proprietario(), "Dichiarazione " + anno,
                    "Le risposte date per la dichiarazione del " + anno + ", con i valori di adesso."
                    + "\nUn campo vuoto toglie la risposta, e la domanda torna nella sezione."
                    + "\nSe la dichiarazione è in preparazione i suoi PDF si riscrivono, se è già presentata restano com'erano.",
                    r.date().domande(), "Salva le risposte");
            if (risposte == null) return;
            if (!Principale_RiportiGuida.Correggi(risposte)) RispostaNonScritta();
        }
        Principale_MieDichiarazioni.Riquadro dopo = Rileggi(anno);
        //prima l'uso: l'imposta che si chiede dopo dipende da quante minusvalenze sono usate
        if (dopo != null && dopo.date().usoNuovo() != null) {
            AggiornaUso(dopo);
            dopo = Rileggi(anno);
        }
        if (dopo != null) ChiediInDueGiri(anno, Principale_MieDichiarazioni.DaChiedereDopo(r, dopo, risposte));
        dopo = Rileggi(anno);
        if (dopo != null && !dopo.usoProposto().isEmpty() && r.usoProposto().isEmpty()) RegistraUso(anno, dopo.usoProposto());
        RicaricaDopo(anno, prima);
    }

    /** Chiede le domande e scrive le risposte, poi una volta sola quelle che ne sono nate. */
    private void ChiediInDueGiri(int anno, List<Principale_RiportiGuida.Domanda> domande) {
        Set<Principale_RiportiGuida.Tipo> chiesti = new HashSet<>();
        //quelle rimaste senza risposta prima di cominciare non sono nate dalle risposte
        Principale_MieDichiarazioni.Riquadro prima = Rileggi(anno);
        if (prima != null) for (Principale_RiportiGuida.Domanda q : prima.domande()) chiesti.add(q.tipo());
        for (int giro = 0; giro < 2 && !domande.isEmpty(); giro++) {
            List<Principale_RiportiGuida.Risposta> risposte = GUI_RiportiGuida.Chiedi(Proprietario(), "Dichiarazione " + anno,
                    "I dati che mancano per la dichiarazione del " + anno + "."
                    + "\nUn campo vuoto o «Lo decido dopo» non scrive niente: la domanda resta nella sezione."
                    + "\nLe risposte si possono cambiare dopo con Modifica le risposte, e i PDF in preparazione le seguono.",
                    domande, "Salva le risposte");
            if (risposte == null) break;
            if (!Principale_RiportiGuida.Applica(risposte)) RispostaNonScritta();
            for (Principale_RiportiGuida.Domanda q : domande) chiesti.add(q.tipo());
            //le domande nate dalle risposte (l'imposta da confermare): quelle già viste e rimandate restano nel riquadro
            Principale_MieDichiarazioni.Riquadro dopo = Rileggi(anno);
            domande = dopo == null ? List.of() : dopo.domande().stream().filter(q -> !chiesti.contains(q.tipo())).toList();
        }
    }

    private void RispostaNonScritta() {
        Messaggi.WarningMessage("Le mie dichiarazioni", "Una risposta non si è potuta scrivere.",
                "Il resto è stato scritto. Controlla l'importo oppure riprova dopo aver controllato che il database sia aperto.", Proprietario());
    }

    /** Ridisegna lasciando la sezione com'è e segna gli anni dopo che le risposte hanno cambiato. */
    private void RicaricaDopo(int anno, List<Principale_MieDichiarazioni.Riquadro> prima) {
        TieniComE(String.valueOf(anno));
        //l'avviso vale per l'ultima risposta: quello di una risposta di prima si toglie prima di ridisegnare
        CambiatiDa.clear();
        Ricarica();
        for (int a : Principale_MieDichiarazioni.Cambiati(prima, Ultimi, anno)) CambiatiDa.put(a, anno);
        if (!CambiatiDa.isEmpty()) Ricarica();
    }

    /** L'anno in parole semplici. Il valore delle cripto si calcola su tutto il registro, quindi fuori dall'EDT. */
    private Principale_AnnoInBreve.Pagina PreparaAnnoInBreve(int anno, Principale_MieDichiarazioni.Dati d, Principale_RiepilogoCompilazione.Modello modello) {
        Download attesa = new Download();
        attesa.setLocationRelativeTo(Proprietario());
        attesa.Titolo("L'anno in breve");
        attesa.SetLabel("Lettura dei movimenti del " + anno);
        attesa.NascondiBarra();
        attesa.NascondiInterrompi();
        Principale_AnnoInBreve.Pagina[] p = new Principale_AnnoInBreve.Pagina[1];
        Throwable errore = attesa.EseguiBloccante(() -> p[0] = Principale_AnnoInBreve.Prepara(anno, d, modello));
        if (errore != null) LoggerGC.ScriviErrore(errore);
        return p[0];
    }

    /** Apre la finestra che racconta l'anno, da dove viene il guadagno. */
    private void AnnoInBreve(int anno) {
        Principale_AnnoInBreve.Pagina p = PreparaAnnoInBreve(anno, Principale_MieDichiarazioni.Leggi(Oggi()), Principale_DichiarazioneAnno.Modello(anno));
        if (p == null) {
            Messaggi.WarningMessage("Le mie dichiarazioni", "Il racconto dell'anno non si è potuto preparare.", "Il dettaglio è nel file di log.", Proprietario());
            return;
        }
        GUI_AnnoInBreve.Apri(p, () -> Riepilogo(anno), Proprietario());
    }

    /**
     * Prepara il riepilogo per la compilazione dell'anno e lo apre. Propone di allegarlo solo alle dichiarazioni che non cambiano più: in una in
     * preparazione resterebbe vecchio alla prima risposta diversa.
     */
    private void Riepilogo(int anno) {
        //i righi hanno nomi diversi nei due modelli: il 730 ha i quadri T e W e non ha il quadro RX
        Principale_RiepilogoCompilazione.Modello modello = Principale_DichiarazioneAnno.Modello(anno);
        if (modello == null) modello = Principale_DichiarazioneAnno.ChiediModello(anno, Proprietario());
        if (modello == null) return;
        Principale_MieDichiarazioni.Dati d = Principale_MieDichiarazioni.Leggi(Oggi());
        java.io.File cartella = new java.io.File(VarStatiche.getCartella_Temporanei());
        cartella.mkdirs();
        String nome = "Riepilogo_compilazione_" + anno + "_" + modello.file + "_" + LocalDate.now() + ".pdf";
        java.io.File f = new java.io.File(cartella, nome);
        Principale_AnnoInBreve.Pagina breve = PreparaAnnoInBreve(anno, d, modello);
        try {
            Principale_RiepilogoCompilazione.ScriviPdf(anno, d, f, modello, breve);
        } catch (java.io.IOException | RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
            Messaggi.WarningMessage("Le mie dichiarazioni", "Il riepilogo non si è potuto preparare.", String.valueOf(ex.getMessage()), Proprietario());
            return;
        }
        Principale_Dichiarazioni.ApriFile(f, Proprietario());
        List<Dichiarazioni.Dichiarazione> archiviate = new ArrayList<>();
        for (Dichiarazioni.Famiglia fam : new Dichiarazioni.Famiglia[]{Dichiarazioni.Famiglia.RT, Dichiarazioni.Famiglia.RW}) {
            Dichiarazioni.Dichiarazione x = Principale_Versamenti.Scegli(d.elenco(), fam, anno);
            if (x != null && x.Cartella != null && !Principale_DichiarazioneAnno.InPreparazione(x)) archiviate.add(x);
        }
        if (archiviate.isEmpty()) return;
        StringBuilder quali = new StringBuilder();
        for (Dichiarazioni.Dichiarazione x : archiviate) {
            quali.append("<br>").append(x.Fam == Dichiarazioni.Famiglia.RT ? "T/RT" : "W/RW").append(" ").append(anno)
                    .append(x.Definitiva ? ", presentata" : ", bozza").append(" del ").append(x.Creata.length() >= 10 ? x.Creata.substring(0, 10) : x.Creata);
        }
        AppDialog.DialogResult s = AppDialog.builder(Proprietario()).windowTitle("Riepilogo per la compilazione").bodyTitle("Allegare il riepilogo all'archivio?")
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("")
                .details("Il riepilogo si può allegare alle dichiarazioni archiviate del " + anno + ":" + quali
                        + "<br><br>Le dichiarazioni restano come sono: il riepilogo si aggiunge come allegato, con la data di oggi nel nome."
                        + "<br>Si vede e si apre dall'Archivio dichiarazioni.")
                .action(AppDialog.DialogAction.builder("no", "Non allegare").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("si", "Allega").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (s == null || !s.isAction("si")) return;
        for (Dichiarazioni.Dichiarazione x : archiviate) {
            try {
                Dichiarazioni.AggiungiAllegato(x, f);
            } catch (java.io.IOException | RuntimeException ex) {
                LoggerGC.ScriviErrore(ex);
                Messaggi.WarningMessage("Le mie dichiarazioni", "Il riepilogo non si è potuto allegare a una dichiarazione.", String.valueOf(ex.getMessage()), Proprietario());
            }
        }
    }

    private Principale_MieDichiarazioni.Riquadro Rileggi(int anno) {
        for (Principale_MieDichiarazioni.Riquadro x : Principale_MieDichiarazioni.Esamina(Principale_MieDichiarazioni.Leggi(Oggi()))) {
            if (x.anno() == anno) return x;
        }
        return null;
    }

    private void RegistraUso(int anno, List<Principale_Riporti.Utilizzo> uso) {
        BigDecimal totale = Principale_RiportiGuida.Totale(uso);
        AppDialog.DialogResult s = AppDialog.builder(Proprietario()).windowTitle("Uso delle minusvalenze").bodyTitle("Uso delle minusvalenze nel " + anno)
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("")
                .details("Nel " + anno + " si usano " + SezioniUI.Euro(totale) + " euro di minusvalenze di anni prima."
                        + "<br>Registrandolo, quella parte si toglie da quello che resta da usare negli anni dopo."
                        + "<br>Non registrandolo, la sezione lo chiede di nuovo.")
                .action(AppDialog.DialogAction.builder("no", "Non adesso").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("si", "Registra l'uso").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (s == null || !s.isAction("si")) return;
        if (!RiportiFiscali.SostituisciUtilizzi(anno, uso)) {
            Messaggi.WarningMessage("Le mie dichiarazioni", "L'uso non si è potuto registrare.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
        }
    }

    /** L'uso registrato delle minusvalenze non è più quello che risulta: propone di sostituirlo. */
    private void AggiornaUso(Principale_MieDichiarazioni.Riquadro r) {
        BigDecimal adesso = Principale_RiportiGuida.Totale(r.date().usoNuovo());
        AppDialog.DialogResult s = AppDialog.builder(Proprietario()).windowTitle("Uso delle minusvalenze").bodyTitle("Uso delle minusvalenze nel " + r.anno())
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("")
                .details("Nel " + r.anno() + " sono registrati " + SezioniUI.Euro(r.date().usoRegistrato()) + " euro di minusvalenze di anni prima."
                        + "<br>Con i dati di adesso " + (adesso.signum() == 0 ? "non se ne usa nessuna." : "se ne usano " + SezioniUI.Euro(adesso) + " euro.")
                        + "<br>Aggiornandolo, il nuovo uso sostituisce quello registrato, e cambia quello che resta negli anni dopo."
                        + "<br>Lasciandolo, i conti dell'anno continuano a partire da quello registrato.")
                .action(AppDialog.DialogAction.builder("no", "Lascia quello registrato").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("si", "Aggiorna l'uso").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (s == null || !s.isAction("si")) return;
        if (!RiportiFiscali.SostituisciUtilizzi(r.anno(), r.date().usoNuovo())) {
            Messaggi.WarningMessage("Le mie dichiarazioni", "L'uso non si è potuto aggiornare.", "Quello di prima è rimasto. Riprova dopo aver controllato che il database sia aperto.", Proprietario());
        }
    }

    /** Corregge una minusvalenza scritta a mano, come «Modifica» della scheda Riporti. */
    private void ModificaMinusvalenza(Principale_Riporti.Minusvalenza m) {
        GUI_Riporto.ChiediEScrivi(Proprietario(), "Le mie dichiarazioni", m);
        TieniComE("prima");
        Ricarica();
    }

    /** Scrive la perdita di un anno che il programma non conosce, come «Aggiungi una minusvalenza» della scheda Riporti. */
    private void AggiungiMinusvalenza() {
        GUI_Riporto.ChiediEScrivi(Proprietario(), "Le mie dichiarazioni", null);
        Ricarica();
    }
}
