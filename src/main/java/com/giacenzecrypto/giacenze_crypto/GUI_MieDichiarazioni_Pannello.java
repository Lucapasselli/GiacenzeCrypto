package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

/**
 * Scheda «Le mie dichiarazioni» di Dichiarazioni (21/12/2026), scritta a mano: un riquadro per ogni anno d'imposta con quello che manca,
 * quello che risulta e quello che resta da versare, per chi non conosce i righi. Le regole sono in {@link Principale_MieDichiarazioni}, le
 * domande si fanno con la stessa finestra dell'archiviazione ({@link GUI_RiportiGuida}). Scrive solo le risposte date, negli stessi posti
 * delle schede Riporti e Versamenti. Si rilegge ogni volta che diventa visibile.
 */
public class GUI_MieDichiarazioni_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    private final java.util.function.IntConsumer ApriVersamenti;
    private final java.util.function.IntConsumer ApriRiporti;
    private final JPanel Elenco = new JPanel();
    private List<Principale_MieDichiarazioni.Riquadro> Ultimi = List.of();
    /** Gli anni cambiati dall'ultima risposta, con l'anno della risposta: lo dice il loro riquadro. */
    private final Map<Integer, Integer> CambiatiDa = new HashMap<>();
    /**
     * Le sezioni aperte o chiuse dall'utente, per chiave ({@code descrizione}, {@code prima}, l'anno): restano come sono quando la scheda
     * si rilegge. Una sezione che l'utente non ha mai toccato prende il suo stato di partenza.
     */
    private final Map<String, Boolean> Aperte = new HashMap<>();
    /** La data della valutazione: oggi, salvo nelle prove. */
    private Supplier<LocalDate> Oggi = LocalDate::now;

    /**
     * @param apriVersamenti porta alla scheda Versamenti sull'anno dato
     * @param apriRiporti    porta alla scheda Riporti sull'anno dato
     */
    public GUI_MieDichiarazioni_Pannello(java.util.function.IntConsumer apriVersamenti, java.util.function.IntConsumer apriRiporti) {
        this.ApriVersamenti = apriVersamenti;
        this.ApriRiporti = apriRiporti;
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel Titolo = new JLabel("Le mie dichiarazioni");
        Titolo.setFont(Titolo.getFont().deriveFont(Font.BOLD, Titolo.getFont().getSize2D() + 4f));
        JPanel Comandi = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton Aggiorna = Bottone("Aggiorna", "Aggiorna", "Rilegge le dichiarazioni archiviate, le risposte e i versamenti");
        JButton ApriTutto = Bottone("Apri tutto", "FrecciaGiu", "Apre tutte le sezioni");
        JButton ChiudiTutto = Bottone("Chiudi tutto", "FrecciaSu", "Chiude tutte le sezioni, restano a vista solo i dati principali");
        JButton Guida = Bottone("Guida", "Libro", "Apre il manuale di questa scheda");
        for (JButton x : new JButton[]{Aggiorna, ApriTutto, ChiudiTutto, Guida}) Comandi.add(x);
        JPanel Nord = new JPanel(new BorderLayout(8, 0));
        Nord.add(Titolo, BorderLayout.WEST);
        Nord.add(Comandi, BorderLayout.EAST);
        add(Nord, BorderLayout.NORTH);

        Elenco.setLayout(new BoxLayout(Elenco, BoxLayout.Y_AXIS));
        JPanel Contenitore = new LargoComeLaFinestra();
        Contenitore.add(Elenco, BorderLayout.NORTH);
        JScrollPane Scorri = new JScrollPane(Contenitore);
        Scorri.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        Scorri.setBorder(null);
        Scorri.getVerticalScrollBar().setUnitIncrement(16);
        add(Scorri, BorderLayout.CENTER);

        Aggiorna.addActionListener(e -> {
            CambiatiDa.clear();
            Ricarica();
        });
        ApriTutto.addActionListener(e -> ApriOChiudiTutto(true));
        ChiudiTutto.addActionListener(e -> ApriOChiudiTutto(false));
        Guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.MIE_DICHIARAZIONI));
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) Ricarica();
        });
        Icone.AdattaIconeAlTema(this);
    }

    /**
     * Il contenitore dentro lo scorrimento: largo quanto la finestra, così i testi lunghi vanno a capo invece di allargare la pagina e
     * far comparire la barra orizzontale.
     */
    private static final class LargoComeLaFinestra extends JPanel implements javax.swing.Scrollable {

        private static final long serialVersionUID = 1L;

        LargoComeLaFinestra() {
            super(new BorderLayout());
        }

        @Override
        public java.awt.Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle r, int orientamento, int direzione) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle r, int orientamento, int direzione) {
            return Math.max(16, r.height - 32);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private void ApriOChiudiTutto(boolean aperte) {
        for (Component c : Elenco.getComponents()) {
            if (c instanceof SezioneEspandibile s) s.ImpostaAperta(aperte);
        }
    }

    /** @return le sezioni mostrate adesso, dall'alto: serve alle prove */
    List<SezioneEspandibile> Sezioni() {
        List<SezioneEspandibile> out = new ArrayList<>();
        for (Component c : Elenco.getComponents()) if (c instanceof SezioneEspandibile s) out.add(s);
        return out;
    }

    private static JButton Bottone(String Testo, String Icona, String Suggerimento) {
        JButton b = new JButton(Testo);
        Icone.Imposta(b, Icona);
        b.setToolTipText(Suggerimento);
        return b;
    }

    private Window Proprietario() {
        return SwingUtilities.getWindowAncestor(this);
    }

    /** Fissa la data della valutazione al posto di quella di oggi: serve ai test e alle prove. */
    void ImpostaOggi(LocalDate data) {
        Oggi = () -> data;
    }

    /** @return i riquadri dell'ultima lettura: serve ai test e alle prove */
    List<Principale_MieDichiarazioni.Riquadro> Riquadri() {
        return Ultimi;
    }

    /** Rilegge tutto e ricostruisce le sezioni. */
    public void Ricarica() {
        Principale_MieDichiarazioni.Dati d = Principale_MieDichiarazioni.Leggi(Oggi.get());
        Ultimi = Principale_MieDichiarazioni.Esamina(d);
        Elenco.removeAll();
        Elenco.add(Descrizione());
        Elenco.add(Box.createVerticalStrut(8));
        Elenco.add(PrimaDiCominciare(d));
        if (Ultimi.isEmpty()) {
            Elenco.add(Box.createVerticalStrut(8));
            JTextArea t = GUI_Dashboard.TestoACapo(
                    "Per ora non c'è nessuna dichiarazione archiviata fra il " + Principale_Versamenti.ANNO_MINIMO + " e il " + Principale_Versamenti.ANNO_MASSIMO + "."
                    + "\nUna dichiarazione si archivia con la stampa del quadro, dalla scheda RT & Analisi P&L per il T/RT e dalla scheda RW/W per il W/RW."
                    + "\nDopo, qui compare la sua sezione.");
            Elenco.add(new SezioneEspandibile(Titolo("Nessuna dichiarazione archiviata", null), null, t, true, null));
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
            Elenco.add(Box.createVerticalStrut(8));
            Elenco.add(SezioneAnno(r, daAprire != null && daAprire == r.anno()));
        }
        //le sezioni sono nuove a ogni lettura: le icone vanno adattate al tema ogni volta
        Icone.AdattaIconeAlTema(Elenco);
        Elenco.revalidate();
        Elenco.repaint();
    }

    /** Una sezione che ricorda se l'utente l'ha aperta o chiusa. */
    private SezioneEspandibile Sezione(String chiave, JComponent sinistra, JComponent destra, JComponent corpo, boolean apertaDiPartenza) {
        return new SezioneEspandibile(sinistra, destra, corpo, Aperte.getOrDefault(chiave, apertaDiPartenza), a -> Aperte.put(chiave, a));
    }

    /** Il titolo di una sezione, con una riga piccola sotto. */
    private static JPanel Titolo(String titolo, String sotto) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JLabel t = new JLabel(titolo);
        t.setFont(t.getFont().deriveFont(Font.BOLD, t.getFont().getSize2D() + 1f));
        p.add(t);
        if (sotto != null && !sotto.isBlank()) p.add(MascheraUI.EtichettaPiccola(sotto));
        return p;
    }

    /** La descrizione della scheda, chiusa finché l'utente non la apre. */
    private SezioneEspandibile Descrizione() {
        JPanel corpo = new JPanel(new GridBagLayout());
        corpo.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = -1;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;

        Blocco(corpo, g, 0, GUI_Dashboard.TestoACapo("Questa scheda raccoglie, anno per anno, quello che serve per le dichiarazioni delle cripto-attività."
                + "\nPer ogni anno dice tre cose: che cosa manca, che cosa risulta con i dati di adesso e che cosa resta da versare."
                + "\nÈ pensata per chi non conosce i righi della dichiarazione: ogni numero ha un nome in parole semplici, il rigo del modulo accanto e l'icona Info che lo spiega."));

        Blocco(corpo, g, 12, Sottotitolo("Come si legge una sezione"));
        Punto(corpo, g, "•", "Chiusa, una sezione è una riga sola: l'anno, lo stato e i numeri principali, cioè l'imposta sulle plusvalenze o la perdita da riportare, il bollo e quanto resta da versare.");
        Punto(corpo, g, "•", "Aperta, mostra che cosa manca, tutti i righi che risultano e i versamenti con il modello F24, con le scadenze.");
        Punto(corpo, g, "•", "Si apre e si chiude con un clic sull'intestazione.\nApri tutto e Chiudi tutto, in alto, le aprono o le chiudono tutte insieme.");
        Punto(corpo, g, "•", "Gli anni vanno dal più recente al più vecchio.\nAll'apertura della scheda è aperta solo la sezione su cui c'è da fare qualcosa adesso.");

        Blocco(corpo, g, 12, Sottotitolo("Gli stati"));
        Stato(corpo, g, "Completa", Principale_MieDichiarazioni.Stato.COMPLETA, "Non manca niente e non resta niente da versare.");
        Stato(corpo, g, "Da versare", Principale_MieDichiarazioni.Stato.DA_VERSARE, "Le risposte ci sono, resta da versare l'importo indicato.");
        Stato(corpo, g, "Da completare", Principale_MieDichiarazioni.Stato.DA_COMPLETARE, "Mancano delle risposte, oppure manca una delle due dichiarazioni archiviate (T/RT o W/RW).");
        Stato(corpo, g, "In attesa", Principale_MieDichiarazioni.Stato.DA_COMPLETARE, "Va prima completato un anno precedente, da cui questo dipende.\nI numeri possono ancora cambiare.");
        Stato(corpo, g, "Manca la dichiarazione", Principale_MieDichiarazioni.Stato.MANCA_DICHIARAZIONE, "Per quell'anno non c'è né il T/RT né il W/RW archiviato.");

        Blocco(corpo, g, 12, Sottotitolo("Come si completa una dichiarazione"));
        Punto(corpo, g, "1.", "Archivia il T/RT e il W/RW dell'anno con la stampa del quadro, dalle schede RT & Analisi P&L e RW/W.\nSenza, la sezione dell'anno non ha i numeri.");
        Punto(corpo, g, "2.", "Se hai minusvalenze di anni che il programma non conosce, scrivile in Prima di cominciare.");
        Punto(corpo, g, "3.", "Premi Rispondi nella sezione dell'anno più vecchio da completare.\nIl programma chiede solo i dati che non può sapere e che cambiano un numero: se una perdita è indicata nella dichiarazione, quanto credito hai chiesto a rimborso, la parte già usata con il modello F24.");
        Punto(corpo, g, "4.", "Alla fine conferma l'imposta calcolata.\nSe nella dichiarazione presentata hai scritto un altro importo, correggilo lì: la scheda Versamenti parte da questo.");
        Punto(corpo, g, "5.", "Scrivi i versamenti fatti nella scheda Versamenti, con Apri Versamenti.\nIl residuo e lo stato si aggiornano.");

        Blocco(corpo, g, 12, Sottotitolo("Da sapere"));
        Punto(corpo, g, "•", "Ogni dichiarazione parte da quella prima: un credito avanzato, una perdita da riportare, gli acconti del bollo.\nPer questo gli anni si completano dal più vecchio, e una risposta può cambiare i numeri degli anni dopo, che lo dicono nell'intestazione.");
        Punto(corpo, g, "•", "Una risposta data non si chiede più, zero compreso.\nUn campo vuoto o Lo decido dopo non scrive niente, e la domanda resta.");
        Punto(corpo, g, "•", "Le risposte si correggono nelle schede Riporti e Versamenti, che usano gli stessi dati.");
        Punto(corpo, g, "•", "Quello che resta da versare conta solo i versamenti scritti nella scheda Versamenti.");
        Punto(corpo, g, "•", "La scheda copre gli anni dal " + Principale_Versamenti.ANNO_MINIMO + " al " + Principale_Versamenti.ANNO_MASSIMO + ".\nNon scrive nulla nelle dichiarazioni archiviate né nei movimenti.");
        Punto(corpo, g, "•", "Il programma non dà consulenza fiscale.\nPrima di un versamento conviene riscontrare gli importi con un professionista.\nIl manuale completo si apre con Guida, in alto.");
        return Sezione("descrizione", Titolo("Come funziona questa scheda", "Che cosa mostrano le sezioni, che cosa vogliono dire gli stati e come si completa una dichiarazione"), null, corpo, false);
    }

    /** Un componente a tutta larghezza nella descrizione, con uno spazio sopra. */
    private static void Blocco(JPanel corpo, GridBagConstraints g, int spazioSopra, Component c) {
        g.gridy++;
        g.insets = new Insets(spazioSopra, 0, 2, 0);
        corpo.add(c, g);
    }

    /** Un punto dell'elenco: il segno (un pallino o il numero del passo) e il testo, che va a capo sotto il testo e non sotto il segno. */
    private static void Punto(JPanel corpo, GridBagConstraints g, String segno, String testo) {
        JPanel riga = new JPanel(new BorderLayout(8, 0));
        riga.setOpaque(false);
        JLabel s = new JLabel(segno);
        s.setVerticalAlignment(JLabel.TOP);
        s.setPreferredSize(new java.awt.Dimension(18, s.getPreferredSize().height));
        s.setHorizontalAlignment(JLabel.RIGHT);
        riga.add(s, BorderLayout.WEST);
        riga.add(GUI_Dashboard.TestoACapo(testo), BorderLayout.CENTER);
        g.gridy++;
        g.insets = new Insets(2, 6, 2, 0);
        corpo.add(riga, g);
    }

    /** Una riga dell'elenco degli stati: la pillola com'è nelle intestazioni e che cosa vuol dire. */
    private static void Stato(JPanel corpo, GridBagConstraints g, String nome, Principale_MieDichiarazioni.Stato stato, String testo) {
        JPanel riga = new JPanel(new BorderLayout(10, 0));
        riga.setOpaque(false);
        JPanel pillola = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        pillola.setOpaque(false);
        pillola.add(Pillola(nome, ColoreStato(stato)));
        pillola.setPreferredSize(new java.awt.Dimension(190, pillola.getPreferredSize().height));
        riga.add(pillola, BorderLayout.WEST);
        riga.add(GUI_Dashboard.TestoACapo(testo), BorderLayout.CENTER);
        g.gridy++;
        g.insets = new Insets(3, 6, 3, 0);
        corpo.add(riga, g);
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
            for (Principale_Riporti.Minusvalenza m : amano) {
                sb.append("\n- ").append(m.origine()).append(", ").append(m.gruppo().testo.toLowerCase()).append(": ")
                        .append(Euro(m.riportabile())).append(" euro da riportare").append(m.indicata() ? "." : ", non indicata in dichiarazione.");
            }
        }
        JTextArea t = GUI_Dashboard.TestoACapo(sb.toString());
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        corpo.add(t);
        JPanel azioni = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 6));
        azioni.setOpaque(false);
        azioni.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton Aggiungi = Bottone("Aggiungi una minusvalenza", "Nuovo", "Scrive la perdita di un anno che il programma non conosce");
        Aggiungi.addActionListener(e -> AggiungiMinusvalenza());
        azioni.add(Aggiungi);
        corpo.add(azioni);
        String sotto = amano.isEmpty() ? "Minusvalenze di anni che il programma non conosce: nessuna scritta a mano"
                : "Minusvalenze di anni che il programma non conosce: " + amano.size() + (amano.size() == 1 ? " scritta a mano" : " scritte a mano");
        return Sezione("prima", Titolo("Prima di cominciare", sotto), null, corpo, false);
    }

    /** Il colore dello stato, dal tema: più chiaro sui temi scuri, più scuro sui chiari. */
    private static Color ColoreStato(Principale_MieDichiarazioni.Riquadro r) {
        return ColoreStato(r.stato());
    }

    private static Color ColoreStato(Principale_MieDichiarazioni.Stato stato) {
        boolean scuro = com.formdev.flatlaf.FlatLaf.isLafDark();
        return switch (stato) {
            case COMPLETA -> scuro ? new Color(0x6F, 0xCF, 0x7F) : new Color(0x1E, 0x7B, 0x34);
            case DA_VERSARE -> scuro ? new Color(0xF2, 0xB3, 0x5B) : new Color(0xA0, 0x5A, 0x00);
            case DA_COMPLETARE -> scuro ? new Color(0x7F, 0xB0, 0xFF) : new Color(0x1F, 0x5F, 0xBF);
            case MANCA_DICHIARAZIONE -> MascheraUI.ColoreSecondario();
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

    /** Un'etichetta con il fondo arrotondato nel colore dello stato, appena accennato. */
    private static JLabel Pillola(String testo, Color colore) {
        JLabel l = new JLabel(testo) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(java.awt.Graphics g) {
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(colore.getRed(), colore.getGreen(), colore.getBlue(), 40));
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight());
                g2.setColor(new Color(colore.getRed(), colore.getGreen(), colore.getBlue(), 110));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        l.setForeground(colore);
        l.setFont(l.getFont().deriveFont(Font.BOLD, Math.max(10f, l.getFont().getSize2D() - 1f)));
        l.setBorder(BorderFactory.createEmptyBorder(2, 10, 2, 10));
        return l;
    }

    /** Un numero dell'intestazione: il nome piccolo sopra, l'importo sotto. */
    private static JPanel Numero(String nome, BigDecimal importo) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JLabel n = MascheraUI.EtichettaPiccola(nome);
        n.setAlignmentX(Component.RIGHT_ALIGNMENT);
        JLabel v = new JLabel(EuroItaliano(importo) + " €");
        v.setFont(v.getFont().deriveFont(Font.BOLD));
        v.setAlignmentX(Component.RIGHT_ALIGNMENT);
        p.add(n);
        p.add(v);
        return p;
    }

    /** I numeri principali di un anno, quelli che si vedono anche a sezione chiusa: al massimo tre. */
    private static List<JPanel> NumeriPrincipali(Principale_MieDichiarazioni.Riquadro r) {
        List<JPanel> out = new ArrayList<>();
        for (Principale_MieDichiarazioni.Riga x : r.risultato()) {
            if ("1715".equals(x.codice()) && x.importo() != null && x.importo().signum() > 0) out.add(Numero("Imposta sulle plusvalenze", x.importo()));
            if (x.nome().startsWith("Perdita da riportare") && x.importo() != null) out.add(Numero("Perdita da riportare", x.importo()));
        }
        for (Principale_MieDichiarazioni.Riga x : r.risultato()) {
            if (x.voce() == SpiegazioniRighi.Voce.RW8_COL1 && x.importo() != null) out.add(Numero("Bollo", x.importo()));
        }
        if (!r.versamenti().isEmpty()) out.add(Numero("Da versare", r.daVersare()));
        return out.size() > 3 ? out.subList(0, 3) : out;
    }

    private SezioneEspandibile SezioneAnno(Principale_MieDichiarazioni.Riquadro r, boolean apertaDiPartenza) {
        // --------------------------------------------------------- intestazione: anno, stato, una riga di riassunto
        JPanel sinistra = new JPanel(new BorderLayout(0, 2));
        JPanel riga1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        riga1.setOpaque(false);
        JLabel anno = new JLabel(String.valueOf(r.anno()));
        anno.setFont(anno.getFont().deriveFont(Font.BOLD, anno.getFont().getSize2D() + 3f));
        riga1.add(anno);
        riga1.add(Pillola(StatoBreve(r), ColoreStato(r)));
        JLabel presentata = MascheraUI.EtichettaPiccola("dichiarazione presentata nel " + (r.anno() + 1));
        riga1.add(presentata);
        sinistra.add(riga1, BorderLayout.NORTH);
        Integer da = CambiatiDa.get(r.anno());
        String riassunto = Principale_MieDichiarazioni.Riassunto(r) + (da == null ? "" : " Cambiata dopo le risposte del " + da + ".");
        JLabel sotto = MascheraUI.EtichettaPiccola(riassunto);
        sotto.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 0));
        sinistra.add(sotto, BorderLayout.CENTER);

        JPanel destra = new JPanel(new FlowLayout(FlowLayout.RIGHT, 18, 0));
        for (JPanel n : NumeriPrincipali(r)) destra.add(n);
        if (r.DaFare() > 0) {
            JButton Rispondi = Bottone("Rispondi", "Modifica", "Chiede i dati che mancano per questa dichiarazione");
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
                sb.append("\n- Registrare l'uso di ").append(EuroItaliano(Principale_RiportiGuida.Totale(r.usoProposto())))
                        .append(" euro di minusvalenze degli anni prima, così gli anni dopo sanno quanto ne resta.");
            }
            g.gridy++;
            corpo.add(GUI_Dashboard.TestoACapo(sb.toString()), g);
        }

        if (!r.risultato().isEmpty()) {
            g.gridy++;
            g.insets = new Insets(8, 0, 2, 0);
            corpo.add(Sottotitolo(r.DaFare() > 0 || r.attesa() != null ? "Con i dati di adesso risulta" : "Risulta"), g);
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
            corpo.add(Sottotitolo("Versamenti con il modello F24"), g);
            g.insets = new Insets(1, 0, 1, 0);
            for (Principale_Versamenti.Riga v : r.versamenti()) {
                g.gridy++;
                String rigo = "codice " + v.voce().codice + ", entro il " + v.scadenza().format(GUI_VersamentoF24.FORMATO_DATA);
                RigaRisultato(corpo, g, v.voce().nome + ": " + v.stato().testo.toLowerCase()
                        + (v.versato() != null && v.versato().signum() > 0 ? ", versati " + EuroItaliano(v.versato()) + " euro" : ""),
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

        JPanel azioni = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        azioni.setOpaque(false);
        if (r.stato() != Principale_MieDichiarazioni.Stato.MANCA_DICHIARAZIONE) {
            JButton RiepilogoPdf = Bottone("Riepilogo per la compilazione", "PDF",
                    "Prepara un PDF con i righi che il programma conosce per questa dichiarazione, per il modello Redditi PF o per il 730, e propone di allegarlo all'archivio");
            RiepilogoPdf.addActionListener(e -> Riepilogo(r.anno()));
            azioni.add(RiepilogoPdf);
            JButton Versamenti = Bottone("Apri Versamenti", "Invia", "Porta alla scheda Versamenti, per scrivere i versamenti fatti e preparare l'F24");
            Versamenti.addActionListener(e -> ApriVersamenti.accept(r.anno()));
            azioni.add(Versamenti);
            JButton Riporti = Bottone("Apri Riporti", "Documento", "Porta alla scheda Riporti, con tutti i righi e le minusvalenze");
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

    /** Il titolo di un gruppo di righe nel corpo di una sezione, in maiuscoletto come le schede della maschera dei movimenti. */
    private static JLabel Sottotitolo(String testo) {
        JLabel l = new JLabel(testo.toUpperCase());
        l.setFont(l.getFont().deriveFont(Font.BOLD, Math.max(10f, l.getFont().getSize2D() - 1.5f)));
        l.setForeground(MascheraUI.ColoreSecondario());
        return l;
    }

    /** Una riga del risultato: che cosa è, il rigo del modulo, l'importo e l'icona della spiegazione. */
    private static void RigaRisultato(JPanel corpo, GridBagConstraints g, String nome, String rigo, BigDecimal importo, String spiegazione) {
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
        corpo.add(new JLabel(importo == null ? "" : EuroItaliano(importo) + " €"), c);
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

    private static String Euro(BigDecimal b) {
        return b.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** L'importo in formato italiano, con il punto delle migliaia e due decimali. */
    static String EuroItaliano(BigDecimal b) {
        String t = FormatoNumeri.Formatta(b.setScale(2, RoundingMode.HALF_UP).toPlainString(), FormatoNumeri.Tipo.EURO);
        return t == null ? "" : t;
    }

    /**
     * Chiede le domande del riquadro con la finestra dell'archiviazione e scrive le risposte. Se le risposte fanno nascere le domande del
     * secondo tempo (l'imposta da confermare) le chiede subito, una volta sola, poi propone di registrare l'uso delle minusvalenze.
     */
    private void Rispondi(Principale_MieDichiarazioni.Riquadro r) {
        int anno = r.anno();
        List<Principale_MieDichiarazioni.Riquadro> prima = Ultimi;
        Set<Principale_RiportiGuida.Tipo> chiesti = new HashSet<>();
        List<Principale_RiportiGuida.Domanda> domande = r.domande();
        for (int giro = 0; giro < 2 && !domande.isEmpty(); giro++) {
            List<Principale_RiportiGuida.Risposta> risposte = GUI_RiportiGuida.Chiedi(Proprietario(), "Dichiarazione " + anno,
                    "I dati che mancano per la dichiarazione del " + anno + "."
                    + "\nUn campo vuoto o «Lo decido dopo» non scrive niente: la domanda resta nella sezione."
                    + "\nLe risposte si possono correggere nelle schede Riporti e Versamenti, e non cambiano le dichiarazioni archiviate.",
                    domande, "Salva le risposte");
            if (risposte == null) break;
            if (!Principale_RiportiGuida.Applica(risposte)) {
                Messaggi.WarningMessage("Le mie dichiarazioni", "Una risposta non si è potuta scrivere.",
                        "Il resto è stato scritto. Controlla l'importo oppure riprova dopo aver controllato che il database sia aperto.", Proprietario());
            }
            for (Principale_RiportiGuida.Domanda q : domande) chiesti.add(q.tipo());
            //le domande nate dalle risposte (l'imposta da confermare): quelle già viste e rimandate restano nel riquadro
            Principale_MieDichiarazioni.Riquadro dopo = Rileggi(anno);
            domande = dopo == null ? List.of() : dopo.domande().stream().filter(q -> !chiesti.contains(q.tipo())).toList();
        }
        Principale_MieDichiarazioni.Riquadro dopo = Rileggi(anno);
        if (dopo != null && !dopo.usoProposto().isEmpty()) RegistraUso(dopo);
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
        Principale_MieDichiarazioni.Dati d = Principale_MieDichiarazioni.Leggi(Oggi.get());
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
        for (Principale_MieDichiarazioni.Riquadro x : Principale_MieDichiarazioni.Esamina(Principale_MieDichiarazioni.Leggi(Oggi.get()))) {
            if (x.anno() == anno) return x;
        }
        return null;
    }

    private void RegistraUso(Principale_MieDichiarazioni.Riquadro r) {
        BigDecimal totale = Principale_RiportiGuida.Totale(r.usoProposto());
        AppDialog.DialogResult s = AppDialog.builder(Proprietario()).windowTitle("Uso delle minusvalenze").bodyTitle("Uso delle minusvalenze nel " + r.anno())
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("")
                .details("Nel " + r.anno() + " si usano " + Euro(totale) + " euro di minusvalenze di anni prima."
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

    /** Scrive la perdita di un anno che il programma non conosce, come «Aggiungi una minusvalenza» della scheda Riporti. */
    private void AggiungiMinusvalenza() {
        GUI_Riporto.Risultato r = new GUI_Riporto(Proprietario(), null).Mostra();
        if (r == null) return;
        if (RiportiFiscali.LeggiMinusvalenze().stream().anyMatch(m -> m.origine() == r.origine() && m.gruppo() == r.gruppo())) {
            AppDialog.DialogResult s = AppDialog.builder(Proprietario()).windowTitle("Anno già registrato").bodyTitle("Per questo anno c'è già una minusvalenza")
                    .showTitleInBody(true).theme().type(AppDialog.DialogType.WARNING).message("")
                    .details("Salvando, la minusvalenza del " + r.origine() + " di questo gruppo viene sostituita e il suo uso registrato resta.")
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("sostituisci", "Sostituisci").role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (s == null || !s.isAction("sostituisci")) return;
        }
        if (RiportiFiscali.ScriviMinusvalenza(new Principale_Riporti.Minusvalenza(0, r.gruppo(), r.origine(), r.realizzata(), r.riportabile(),
                r.indicata(), Principale_Riporti.PROVENIENZA_MANUALE, r.nota())) < 0) {
            Messaggi.WarningMessage("Le mie dichiarazioni", "La minusvalenza non si è potuta salvare.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
        }
        Ricarica();
    }
}
