package com.giacenzecrypto.giacenze_crypto;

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
 * Scheda «Le mie dichiarazioni» di Dichiarazioni (21/12/2026), scritta a mano: un riquadro per ogni anno d'imposta con quello che manca,
 * quello che risulta e quello che resta da versare, per chi non conosce i righi. Le regole sono in {@link Principale_MieDichiarazioni}, le
 * domande si fanno con la stessa finestra dell'archiviazione ({@link GUI_RiportiGuida}). Scrive solo le risposte date, negli stessi posti
 * delle schede Riporti e Versamenti. Le sezioni e la rilettura sono di {@link PannelloASezioni}.
 */
public class GUI_MieDichiarazioni_Pannello extends PannelloASezioni {

    private static final long serialVersionUID = 1L;

    private final java.util.function.IntConsumer ApriVersamenti;
    private final java.util.function.IntConsumer ApriRiporti;
    private List<Principale_MieDichiarazioni.Riquadro> Ultimi = List.of();
    /** Gli anni cambiati dall'ultima risposta, con l'anno della risposta: lo dice il loro riquadro. */
    private final Map<Integer, Integer> CambiatiDa = new HashMap<>();

    /**
     * @param apriVersamenti porta alla scheda Versamenti sull'anno dato
     * @param apriRiporti    porta alla scheda Riporti sull'anno dato
     */
    public GUI_MieDichiarazioni_Pannello(java.util.function.IntConsumer apriVersamenti, java.util.function.IntConsumer apriRiporti) {
        super("Le mie dichiarazioni", DocumentiAiuto.MIE_DICHIARAZIONI, "Rilegge le dichiarazioni archiviate, le risposte e i versamenti");
        this.ApriVersamenti = apriVersamenti;
        this.ApriRiporti = apriRiporti;
    }

    @Override
    protected void PrimaDiAggiornare() {
        CambiatiDa.clear();
    }

    /** @return i riquadri dell'ultima lettura: serve ai test e alle prove */
    List<Principale_MieDichiarazioni.Riquadro> Riquadri() {
        return Ultimi;
    }

    @Override
    protected void Costruisci() {
        Principale_MieDichiarazioni.Dati d = Principale_MieDichiarazioni.Leggi(Oggi());
        Ultimi = Principale_MieDichiarazioni.Esamina(d);
        Aggiungi(Descrizione());
        Aggiungi(PrimaDiCominciare(d));
        if (Ultimi.isEmpty()) {
            JTextArea t = GUI_Dashboard.TestoACapo(
                    "Per ora non c'è nessuna dichiarazione archiviata fra il " + Principale_Versamenti.ANNO_MINIMO + " e il " + Principale_Versamenti.ANNO_MASSIMO + "."
                    + "\nUna dichiarazione si archivia con la stampa del quadro, dalla scheda RT & Analisi P&L per il T/RT e dalla scheda RW/W per il W/RW."
                    + "\nDopo, qui compare la sua sezione.");
            Aggiungi(new SezioneEspandibile(SezioniUI.Titolo("Nessuna dichiarazione archiviata", null), null, t, true, null));
        }
        //La sezione da completare per prima nasce aperta: è quella su cui c'è da fare qualcosa adesso
        Integer daAprire = null;
        for (Principale_MieDichiarazioni.Riquadro r : Ultimi) {
            if (r.DaFare() > 0 && r.attesa() == null) {
                daAprire = r.anno();
                break;
            }
        }
        //Dal più recente: con gli anni le sezioni chiuse restano una riga ciascuna, e la più recente è in cima
        for (int i = Ultimi.size() - 1; i >= 0; i--) {
            Principale_MieDichiarazioni.Riquadro r = Ultimi.get(i);
            Aggiungi(SezioneAnno(r, daAprire != null && daAprire == r.anno()));
        }
    }

    /** La descrizione della scheda, chiusa finché l'utente non la apre. */
    private SezioneEspandibile Descrizione() {
        SezioniUI.Corpo corpo = new SezioniUI.Corpo(1);
        corpo.Intera(GUI_Dashboard.TestoACapo("Questa scheda raccoglie, anno per anno, quello che serve per le dichiarazioni delle cripto-attività."
                + "\nPer ogni anno dice tre cose: che cosa manca, che cosa risulta con i dati di adesso e che cosa resta da versare."
                + "\nÈ pensata per chi non conosce i righi della dichiarazione: ogni numero ha un nome in parole semplici, il rigo del modulo accanto e l'icona Info che lo spiega."), 0, 0, 2);

        corpo.Intera(SezioniUI.Sottotitolo("Come si legge una sezione"), 12, 0, 2);
        corpo.Punto("•", "Chiusa, una sezione è una riga sola: l'anno, lo stato e i numeri principali, cioè l'imposta sulle plusvalenze o la perdita da riportare, il bollo e quanto resta da versare.");
        corpo.Punto("•", "Aperta, mostra che cosa manca, tutti i righi che risultano e i versamenti con il modello F24, con le scadenze.");
        corpo.Punto("•", "Si apre e si chiude con un clic sull'intestazione.\nApri tutto e Chiudi tutto, in alto, le aprono o le chiudono tutte insieme.");
        corpo.Punto("•", "Gli anni vanno dal più recente al più vecchio.\nAll'apertura della scheda è aperta solo la sezione su cui c'è da fare qualcosa adesso.");

        corpo.Intera(SezioniUI.Sottotitolo("Gli stati"), 12, 0, 2);
        corpo.Stato("Completa", SezioniUI.Colore.VERDE, "Non manca niente e non resta niente da versare.");
        corpo.Stato("Da versare", SezioniUI.Colore.ARANCIO, "Le risposte ci sono, resta da versare l'importo indicato.");
        corpo.Stato("Da completare", SezioniUI.Colore.BLU, "Mancano delle risposte, oppure manca una delle due dichiarazioni archiviate (T/RT o W/RW).");
        corpo.Stato("In attesa", SezioniUI.Colore.BLU, "Va prima completato un anno precedente, da cui questo dipende.\nI numeri possono ancora cambiare.");
        corpo.Stato("Manca la dichiarazione", SezioniUI.Colore.GRIGIO, "Per quell'anno non c'è né il T/RT né il W/RW archiviato.");

        corpo.Intera(SezioniUI.Sottotitolo("Come si completa una dichiarazione"), 12, 0, 2);
        corpo.Punto("1.", "Archivia il T/RT e il W/RW dell'anno con la stampa del quadro, dalle schede RT & Analisi P&L e RW/W.\nSenza, la sezione dell'anno non ha i numeri.");
        corpo.Punto("2.", "Se hai minusvalenze di anni che il programma non conosce, scrivile in Prima di cominciare.");
        corpo.Punto("3.", "Premi Rispondi nella sezione dell'anno più vecchio da completare.\nIl programma chiede solo i dati che non può sapere e che cambiano un numero: se una perdita è indicata nella dichiarazione, quanto credito hai chiesto a rimborso, la parte già usata con il modello F24.");
        corpo.Punto("4.", "Alla fine conferma l'imposta calcolata.\nSe nella dichiarazione presentata hai scritto un altro importo, correggilo lì: la scheda Versamenti parte da questo.");
        corpo.Punto("5.", "Scrivi i versamenti fatti nella scheda Versamenti, con Apri Versamenti.\nIl residuo e lo stato si aggiornano.");

        corpo.Intera(SezioniUI.Sottotitolo("Da sapere"), 12, 0, 2);
        corpo.Punto("•", "Ogni dichiarazione parte da quella prima: un credito avanzato, una perdita da riportare, gli acconti del bollo.\nPer questo gli anni si completano dal più vecchio, e una risposta può cambiare i numeri degli anni dopo, che lo dicono nell'intestazione.");
        corpo.Punto("•", "Una risposta data non si chiede più, zero compreso.\nUn campo vuoto o Lo decido dopo non scrive niente, e la domanda resta.");
        corpo.Punto("•", "Una risposta data si cambia con Modifica le risposte, nella sezione dell'anno.\nLe schede Riporti e Versamenti usano gli stessi dati, e una correzione fatta lì vale anche qui.");
        corpo.Punto("•", "Quello che resta da versare conta solo i versamenti scritti nella scheda Versamenti.");
        corpo.Punto("•", "La scheda copre gli anni dal " + Principale_Versamenti.ANNO_MINIMO + " al " + Principale_Versamenti.ANNO_MASSIMO + ".\nNon scrive nulla nelle dichiarazioni archiviate né nei movimenti.");
        corpo.Punto("•", "Il programma non dà consulenza fiscale.\nPrima di un versamento conviene riscontrare gli importi con un professionista.\nIl manuale completo si apre con Guida, in alto.");
        return Sezione("descrizione", SezioniUI.Titolo("Come funziona questa scheda", "Che cosa mostrano le sezioni, che cosa vogliono dire gli stati e come si completa una dichiarazione"), null, corpo, false);
    }

    /** La sezione delle minusvalenze di anni che il programma non conosce. */
    private SezioneEspandibile PrimaDiCominciare(Principale_MieDichiarazioni.Dati d) {
        JPanel corpo = new JPanel();
        corpo.setOpaque(false);
        corpo.setLayout(new BoxLayout(corpo, BoxLayout.Y_AXIS));
        List<Principale_Riporti.Minusvalenza> amano = Principale_MieDichiarazioni.ScritteAMano(d);
        StringBuilder sb = new StringBuilder("Il programma conosce solo le perdite delle dichiarazioni che hai archiviato qui."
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

    private static SezioniUI.Colore ColoreStato(Principale_MieDichiarazioni.Riquadro r) {
        return switch (r.stato()) {
            case COMPLETA -> SezioniUI.Colore.VERDE;
            case DA_VERSARE -> SezioniUI.Colore.ARANCIO;
            case DA_COMPLETARE -> SezioniUI.Colore.BLU;
            case MANCA_DICHIARAZIONE -> SezioniUI.Colore.GRIGIO;
        };
    }

    /** Lo stato in due o tre parole, per la pillola dell'intestazione. */
    static String StatoBreve(Principale_MieDichiarazioni.Riquadro r) {
        return switch (r.stato()) {
            case COMPLETA -> "Completa";
            case DA_VERSARE -> "Da versare";
            case MANCA_DICHIARAZIONE -> "Manca la dichiarazione";
            case DA_COMPLETARE -> r.attesa() != null && r.DaFare() == 0 && r.mancanze().isEmpty() ? "In attesa del " + r.attesa() : "Da completare";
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
        // --------------------------------------------------------- intestazione: anno, stato, una riga di riassunto
        Integer da = CambiatiDa.get(r.anno());
        JPanel sinistra = SezioniUI.Testa(String.valueOf(r.anno()),
                Principale_MieDichiarazioni.Riassunto(r) + (da == null ? "" : " Cambiata dopo le risposte del " + da + "."),
                SezioniUI.Pillola(StatoBreve(r), ColoreStato(r)), MascheraUI.EtichettaPiccola("dichiarazione presentata nel " + (r.anno() + 1)));

        JPanel destra = new JPanel(new FlowLayout(FlowLayout.RIGHT, 18, 0));
        for (JPanel n : NumeriPrincipali(r)) destra.add(n);
        if (r.DaFare() > 0) {
            JButton Rispondi = SezioniUI.Bottone("Rispondi", "Modifica", "Chiede i dati che mancano per questa dichiarazione");
            Rispondi.addActionListener(e -> Rispondi(r));
            destra.add(Rispondi);
        }

        // --------------------------------------------------------- corpo: tutto il resto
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
        if (r.attesa() != null) {
            g.gridy++;
            corpo.add(GUI_Dashboard.TestoACapo("Questa dichiarazione parte da quella del " + r.attesa() + ", che ha ancora delle risposte da dare."
                    + "\nFinché non le dai, i numeri qui sotto possono cambiare, e l'imposta da confermare si chiede dopo."), g);
        }
        for (String m : r.mancanze()) {
            g.gridy++;
            corpo.add(GUI_Dashboard.TestoACapo(m), g);
        }
        if (r.DaFare() > 0) {
            StringBuilder sb = new StringBuilder("Che cosa manca:");
            for (Principale_RiportiGuida.Domanda q : r.domande()) sb.append("\n- ").append(q.titolo()).append('.');
            if (!r.usoProposto().isEmpty()) {
                sb.append("\n- Registrare l'uso di ").append(SezioniUI.Euro(Principale_RiportiGuida.Totale(r.usoProposto())))
                        .append(" euro di minusvalenze degli anni prima, così gli anni dopo sanno quanto ne resta.");
            }
            g.gridy++;
            corpo.add(GUI_Dashboard.TestoACapo(sb.toString()), g);
        }

        if (!r.risultato().isEmpty()) {
            g.gridy++;
            g.insets = new Insets(8, 0, 2, 0);
            corpo.add(SezioniUI.Sottotitolo(r.DaFare() > 0 || r.attesa() != null ? "Con i dati di adesso risulta" : "Risulta"), g);
            g.insets = new Insets(1, 0, 1, 0);
            for (Principale_MieDichiarazioni.Riga x : r.risultato()) {
                g.gridy++;
                RigaRisultato(corpo, g, x.nome(), x.rigo(), x.importo(), x.voce() == null ? null
                        : SpiegazioniRighi.Testo(x.voce(), r.anno()) + (x.codice() == null ? "" : "\n" + SpiegazioniRighi.Codice(x.codice())));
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

        JPanel azioni = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        azioni.setOpaque(false);
        if (r.date().Correggibili()) {
            JButton Modifica = SezioniUI.Bottone("Modifica le risposte", "Modifica", "Riapre le risposte già date per questa dichiarazione, con i valori di adesso");
            Modifica.addActionListener(e -> ModificaRisposte(r));
            azioni.add(Modifica);
        }
        if (r.stato() != Principale_MieDichiarazioni.Stato.MANCA_DICHIARAZIONE) {
            JButton RiepilogoPdf = SezioniUI.Bottone("Riepilogo per la compilazione", "PDF",
                    "Prepara un PDF con i righi che il programma conosce per questa dichiarazione, per il modello Redditi PF o per il 730, e propone di allegarlo all'archivio");
            RiepilogoPdf.addActionListener(e -> Riepilogo(r.anno()));
            azioni.add(RiepilogoPdf);
            JButton Versamenti = SezioniUI.Bottone("Apri Versamenti", "Invia", "Porta alla scheda Versamenti, per scrivere i versamenti fatti e preparare l'F24");
            Versamenti.addActionListener(e -> ApriVersamenti.accept(r.anno()));
            azioni.add(Versamenti);
            JButton Riporti = SezioniUI.Bottone("Apri Riporti", "Documento", "Porta alla scheda Riporti, con tutti i righi e le minusvalenze");
            Riporti.addActionListener(e -> ApriRiporti.accept(r.anno()));
            azioni.add(Riporti);
        }
        g.gridy++;
        g.gridx = 0;
        g.gridwidth = 4;
        g.insets = new Insets(8, 0, 0, 0);
        corpo.add(azioni, g);
        return Sezione(String.valueOf(r.anno()), sinistra, destra, corpo, apertaDiPartenza);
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
        RigaRisultato(corpo, g, nome, rigo, importo == null ? "" : SezioniUI.Euro(importo) + " €", spiegazione);
    }

    /** Una riga del risultato: che cosa è, il rigo del modulo, il valore e l'icona della spiegazione. */
    private static void RigaRisultato(JPanel corpo, GridBagConstraints g, String nome, String rigo, String valore, String spiegazione) {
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
        if (spiegazione != null) {
            JLabel info = InfoRigo.Icona(nome, spiegazione);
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
        int anno = r.anno();
        List<Principale_MieDichiarazioni.Riquadro> prima = Ultimi;
        ChiediInDueGiri(anno, r.domande());
        Principale_MieDichiarazioni.Riquadro dopo = Rileggi(anno);
        if (dopo != null && !dopo.usoProposto().isEmpty()) {
            RegistraUso(dopo);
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
                    + "\nLe dichiarazioni archiviate non cambiano.",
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
        if (dopo != null && !dopo.usoProposto().isEmpty() && r.usoProposto().isEmpty()) RegistraUso(dopo);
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
                    + "\nLe risposte si possono cambiare dopo con Modifica le risposte, e non cambiano le dichiarazioni archiviate.",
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

    /**
     * Prepara il riepilogo per la compilazione dell'anno, lo apre e propone di allegarlo alle dichiarazioni archiviate dello stesso anno
     * (T/RT e W/RW): l'allegato si aggiunge senza cambiare i file né i valori archiviati.
     */
    private void Riepilogo(int anno) {
        //i righi hanno nomi diversi nei due modelli: il 730 ha i quadri T e W e non ha il quadro RX
        AppDialog.DialogResult m = AppDialog.builder(Proprietario()).windowTitle("Riepilogo per la compilazione").bodyTitle("Per quale modello?")
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("")
                .details("Il riepilogo usa i righi del modello che presenti."
                        + "<br>Redditi Persone fisiche: quadri RT, RW e RX."
                        + "<br>730: quadri T e W, e quello che il prospetto 730-3 dovrebbe mostrare, senza il quadro RX.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("730", "Modello 730").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("pf", "Redditi Persone fisiche").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (m == null || m.isAction("annulla")) return;
        Principale_RiepilogoCompilazione.Modello modello = m.isAction("730") ? Principale_RiepilogoCompilazione.Modello.M730
                : Principale_RiepilogoCompilazione.Modello.REDDITI_PF;
        Principale_MieDichiarazioni.Dati d = Principale_MieDichiarazioni.Leggi(Oggi());
        java.io.File cartella = new java.io.File(VarStatiche.getCartella_Temporanei());
        cartella.mkdirs();
        String nome = "Riepilogo_compilazione_" + anno + "_" + modello.file + "_" + LocalDate.now() + ".pdf";
        java.io.File f = new java.io.File(cartella, nome);
        try {
            Principale_RiepilogoCompilazione.ScriviPdf(anno, d, f, modello);
        } catch (java.io.IOException | RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
            Messaggi.WarningMessage("Le mie dichiarazioni", "Il riepilogo non si è potuto preparare.", String.valueOf(ex.getMessage()), Proprietario());
            return;
        }
        Principale_Dichiarazioni.ApriFile(f, Proprietario());
        List<Dichiarazioni.Dichiarazione> archiviate = new ArrayList<>();
        for (Dichiarazioni.Famiglia fam : new Dichiarazioni.Famiglia[]{Dichiarazioni.Famiglia.RT, Dichiarazioni.Famiglia.RW}) {
            Dichiarazioni.Dichiarazione x = Principale_Versamenti.Scegli(d.elenco(), fam, anno);
            if (x != null && x.Cartella != null) archiviate.add(x);
        }
        if (archiviate.isEmpty()) return;
        StringBuilder quali = new StringBuilder();
        for (Dichiarazioni.Dichiarazione x : archiviate) {
            quali.append("<br>").append(x.Fam == Dichiarazioni.Famiglia.RT ? "T/RT" : "W/RW").append(" ").append(anno)
                    .append(x.Definitiva ? ", definitiva" : ", bozza").append(" del ").append(x.Creata.length() >= 10 ? x.Creata.substring(0, 10) : x.Creata);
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

    private void RegistraUso(Principale_MieDichiarazioni.Riquadro r) {
        BigDecimal totale = Principale_RiportiGuida.Totale(r.usoProposto());
        AppDialog.DialogResult s = AppDialog.builder(Proprietario()).windowTitle("Uso delle minusvalenze").bodyTitle("Uso delle minusvalenze nel " + r.anno())
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("")
                .details("Nel " + r.anno() + " si usano " + SezioniUI.Euro(totale) + " euro di minusvalenze di anni prima."
                        + "<br>Registrandolo, quella parte si toglie da quello che resta da usare negli anni dopo."
                        + "<br>Non registrandolo, la sezione lo chiede di nuovo.")
                .action(AppDialog.DialogAction.builder("no", "Non adesso").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("si", "Registra l'uso").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (s == null || !s.isAction("si")) return;
        if (!RiportiFiscali.SostituisciUtilizzi(r.anno(), r.usoProposto())) {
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
