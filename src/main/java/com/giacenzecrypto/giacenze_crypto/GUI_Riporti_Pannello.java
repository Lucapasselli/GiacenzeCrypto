package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JSeparator;

/**
 * Scheda «Riporti» di Dichiarazioni, scritta a mano: le minusvalenze che si riportano da un anno all'altro con quanto ne resta, e una sezione
 * per anno con il conto dell'imposta in colonna (a sezioni dal 22/12/2026). Le regole sono in {@link Principale_Riporti}, quello che si mostra
 * in {@link Principale_RiportiVista}, i dati scritti dall'utente in {@link RiportiFiscali}, le sezioni in {@link PannelloASezioni}. Non scrive
 * nulla nell'archivio delle dichiarazioni né nei movimenti e non cambia nessun valore dei quadri.
 */
public class GUI_Riporti_Pannello extends PannelloASezioni {

    private static final long serialVersionUID = 1L;
    private static final String MINUSVALENZE = "minusvalenze";
    private static final Principale_Riporti.Gruppo CRIPTO = Principale_Riporti.Gruppo.CRIPTO, FINANZIARIO = Principale_Riporti.Gruppo.FINANZIARIO;

    private final IntConsumer ApriVersamenti;
    /** Gli anni che l'utente o un'altra scheda ha chiesto di vedere, anche senza dati. */
    private final Set<Integer> Chiesti = new TreeSet<>();
    /** I risultati scritti a mano per provare: non si salvano, e si perdono con <i>Aggiorna</i> o cambiando scheda. */
    private final Map<Integer, Principale_RiportiVista.Prova> Prove = new HashMap<>();
    /** I dati e le sezioni dell'ultima lettura: sono quelli che i pulsanti usano. */
    private Principale_MieDichiarazioni.Dati Letti;
    private List<Principale_RiportiVista.Anno> Ultimi = List.of();
    private List<Principale_RiportiVista.RigaMinus> UltimeMinus = List.of();

    /**
     * @param apriVersamenti porta alla scheda Versamenti sull'anno dato
     */
    public GUI_Riporti_Pannello(IntConsumer apriVersamenti) {
        super("Riporti", DocumentiAiuto.RIPORTI, "Rilegge le dichiarazioni archiviate e le minusvalenze registrate, e toglie i risultati scritti per provare");
        this.ApriVersamenti = apriVersamenti;
    }

    /** Apre la sezione di un anno e la porta a vista, chiamata dalle altre schede. */
    void ImpostaAnno(int anno) {
        Chiesti.add(anno);
        Mostra(String.valueOf(anno));
    }

    /** Scrive i risultati di prova di un anno e rilegge: serve alle prove. */
    void ImpostaProva(int anno, BigDecimal cripto, BigDecimal derivati) {
        Prove.put(anno, new Principale_RiportiVista.Prova(cripto, derivati));
        Ricarica();
    }

    /** @return le sezioni degli anni dell'ultima lettura: serve alle prove */
    List<Principale_RiportiVista.Anno> Anni() {
        return Ultimi;
    }

    /** @return le righe delle minusvalenze dell'ultima lettura: serve alle prove */
    List<Principale_RiportiVista.RigaMinus> Minusvalenze() {
        return UltimeMinus;
    }

    @Override
    protected void PrimaDiAggiornare() {
        Prove.clear();
    }

    @Override
    protected void PrimaDiMostrare() {
        Prove.clear();
    }

    @Override
    protected void Costruisci() {
        Letti = Principale_MieDichiarazioni.Leggi(Oggi());
        Principale_DichiarazioneAnno.AggiornaPdf(Letti);
        Set<Integer> chiesti = new TreeSet<>(Chiesti);
        chiesti.addAll(Prove.keySet());
        Ultimi = Principale_RiportiVista.Leggi(Principale_RiportiVista.Anni(Letti, chiesti), Letti, Prove);
        UltimeMinus = Principale_RiportiVista.Minusvalenze(Letti, Ultimi);
        Aggiungi(Descrizione());
        Aggiungi(SezioneMinusvalenze());
        //Nasce aperto il primo anno in cui c'è qualcosa da fare: quelli dopo partono da lì
        Integer daAprire = null;
        for (Principale_RiportiVista.Anno a : Ultimi) {
            if (a.daRegistrare() || a.stato() == Principale_RiportiVista.Stato.PERDITA_DA_AGGIUNGERE) daAprire = a.anno();
        }
        for (Principale_RiportiVista.Anno a : Ultimi) Aggiungi(SezioneAnno(a, daAprire != null && daAprire == a.anno()));
        Aggiungi(AltroAnno());
    }

    /** La descrizione della scheda, chiusa finché l'utente non la apre. */
    private SezioneEspandibile Descrizione() {
        SezioniUI.Corpo c = new SezioniUI.Corpo(1);
        c.Intera(GUI_Dashboard.TestoACapo("Quando un anno chiude in perdita, quella perdita può abbassare l'imposta degli anni dopo."
                + "\nQuesta scheda tiene il conto delle perdite da riportare, propone quanto usarne ogni anno e calcola l'imposta che resta da versare."), 0, 0, 2);

        c.Intera(SezioniUI.Sottotitolo("Le regole dei riporti"), 12, 0, 2);
        c.Punto("•", "Una minusvalenza si usa nei quattro anni dopo quello in cui è realizzata.");
        c.Punto("•", "Si riporta solo se è indicata nella dichiarazione di quell'anno.\nLo scrivi tu, il programma non può saperlo.");
        c.Punto("•", "Per le cripto del 2023 e del 2024 si riporta solo la parte oltre i 2.000 euro, come nella Circolare 30/E, e anche le plusvalenze di quei due anni contano solo oltre i 2.000 euro.\nDal 2025 conta tutto.");
        c.Punto("•", "L'uso proposto parte dalla minusvalenza più vecchia, perché è la prima a scadere.\nLe fonti non dicono un ordine.");

        c.Intera(SezioniUI.Sottotitolo("I due gruppi, che non si compensano fra loro"), 12, 0, 2);
        c.Punto("•", "Le minusvalenze delle cripto dal 2023 si usano solo contro le plusvalenze delle cripto dal 2023 (rigo RT43).");
        c.Punto("•", "Le minusvalenze dei redditi finanziari, cioè i derivati e le cripto fino al 2022, si usano solo contro i redditi finanziari, come i derivati (rigo RT13).");

        c.Intera(SezioniUI.Sottotitolo("Come si usa"), 12, 0, 2);
        c.Punto("1.", "Leggi dalle dichiarazioni aggiunge le perdite degli anni che il programma conosce.\nAggiungi una minusvalenza serve per quelle di altri anni.");
        c.Punto("2.", "Controlla l'anno: il risultato viene dal T/RT archiviato, le minusvalenze da usare sono una proposta.");
        c.Punto("3.", "Scrivi il credito d'imposta che avanza dall'anno prima, se c'è.\nSi scrive per intero, e la scheda ne usa solo la parte che serve: il resto passa all'anno dopo.");
        c.Punto("4.", "Registra l'uso segna quelle minusvalenze come usate, e gli anni dopo partono da quello che resta.\nConviene cominciare dall'anno più vecchio.");
        c.Punto("5.", "Scrivi le imposte in Versamenti porta l'imposta calcolata nella scheda che prepara il modello F24.");

        c.Intera(SezioniUI.Sottotitolo("Gli stati di un anno"), 12, 0, 2);
        c.Stato("Uso da registrare", SezioniUI.Colore.BLU, "Ci sono minusvalenze da usare in quell'anno, e l'uso non è ancora registrato.");
        c.Stato("Uso da rivedere", SezioniUI.Colore.ARANCIO, "L'uso registrato è diverso da quello che la scheda propone con i dati di adesso.");
        c.Stato("Perdita da aggiungere", SezioniUI.Colore.BLU, "Il T/RT archiviato chiude in perdita, e la perdita non è ancora fra le minusvalenze.");
        c.Stato("In attesa", SezioniUI.Colore.GRIGIO, "La perdita di un anno prima, che quell'anno potrebbe usare, non è ancora fra le minusvalenze.");
        c.Stato("Prova", SezioniUI.Colore.ARANCIO, "Il risultato è scritto a mano per provare, e non si salva.");
        c.Stato("A posto", SezioniUI.Colore.VERDE, "Non c'è niente da registrare.");
        c.Stato("Manca la dichiarazione", SezioniUI.Colore.GRIGIO, "Non c'è un T/RT archiviato per quell'anno.\nIl risultato si può scrivere a mano.");

        c.Intera(SezioniUI.Sottotitolo("Da sapere"), 12, 0, 2);
        c.Punto("•", "L'icona Info accanto a ogni importo spiega il rigo del modulo.\nLa matita corregge i numeri che scrivi tu, quella accanto al risultato dell'anno serve solo per provare.");
        c.Punto("•", "L'imposta sulle cripto si calcola dal 2023 al 2025, con l'aliquota del 26%.\nDal 2026 le aliquote sono due e la scheda non la calcola.");
        c.Punto("•", "L'imposta sui redditi finanziari si calcola per il 2024 e il 2025.\nNon conta RT5, RT14 né la rideterminazione del valore.");
        c.Punto("•", "Le istruzioni 2026 del rigo RT13 parlano di una quota del 76,92 per cento per le minusvalenze di RT102, mentre quelle 2025 la riferiscono alle perdite del vecchio regime: la scheda usa le minusvalenze per intero.");
        c.Punto("•", "Non sono considerate le minusvalenze certificate dagli intermediari e gli altri redditi finanziari, che puoi scrivere a mano nel risultato del gruppo.");
        c.Punto("•", "La scheda non cambia i movimenti né le dichiarazioni già presentate. I PDF di quelle in preparazione seguono quello che scrivi qui.\nIl programma non dà consulenza fiscale, e il manuale completo si apre con Guida, in alto.");
        return Sezione("descrizione", SezioniUI.Titolo("Come funziona questa scheda", "Come si riporta una perdita, quali redditi si compensano fra loro e per quanti anni"), null, c, false);
    }

    // ------------------------------------------------------------------------------------------------ minusvalenze
    private SezioneEspandibile SezioneMinusvalenze() {
        JPanel sinistra = new JPanel(new BorderLayout(0, 2));
        sinistra.setOpaque(false);
        sinistra.add(SezioniUI.Grassetto("Minusvalenze da riportare", 2f), BorderLayout.NORTH);
        sinistra.add(MascheraUI.EtichettaPiccola(Principale_RiportiVista.Riassunto(UltimeMinus)), BorderLayout.CENTER);
        JPanel destra = new JPanel(new FlowLayout(FlowLayout.RIGHT, 18, 0));
        if (!UltimeMinus.isEmpty()) {
            destra.add(SezioniUI.Numero("Resta per le cripto", Principale_RiportiVista.Resta(UltimeMinus, CRIPTO), null));
            destra.add(SezioniUI.Numero("Resta per i redditi finanziari", Principale_RiportiVista.Resta(UltimeMinus, FINANZIARIO), null));
        }
        SezioniUI.Corpo c = new SezioniUI.Corpo(1);
        if (UltimeMinus.isEmpty()) {
            c.Intera(SezioniUI.Nota("Qui stanno le perdite che si possono usare negli anni dopo."
                    + "\nLeggi dalle dichiarazioni le ricava dai T/RT archiviati, Aggiungi una minusvalenza serve per gli anni che il programma non ha."), 0, 0, 4);
        } else {
            Integer annoUso = UltimeMinus.stream().filter(r -> r.proposto().signum() > 0).map(Principale_RiportiVista.RigaMinus::annoUso).findFirst().orElse(null);
            JPanel legenda = SezioniUI.Fila(FlowLayout.LEFT, 14, Pallino("già usata", SezioniUI.Colore.GRIGIO));
            if (annoUso != null) legenda.add(Pallino("si usa nel " + annoUso, SezioniUI.Colore.BLU));
            legenda.add(Pallino("resta per gli anni dopo", SezioniUI.Colore.VERDE));
            c.Intera(legenda, 0, 0, 4);
            c.Intera(TabellaMinus(), 0, 0, 0);
        }
        JButton Nuova = SezioniUI.Bottone("Aggiungi una minusvalenza", "Nuovo", "Scrive la perdita di un anno da riportare");
        Nuova.addActionListener(e -> {
            if (GUI_Riporto.ChiediEScrivi(Proprietario(), "Riporti", null)) Rileggi(MINUSVALENZE);
        });
        JButton Leggi = SezioniUI.Bottone("Leggi dalle dichiarazioni", "Documento", "Aggiunge le perdite degli anni in cui il T/RT archiviato chiude in perdita");
        Leggi.addActionListener(e -> LeggiDalleDichiarazioni());
        c.Intera(SezioniUI.Fila(FlowLayout.LEFT, 8, Nuova, Leggi), 10, 4, 0);
        return Sezione(MINUSVALENZE, sinistra, destra, c, true);
    }

    private JPanel TabellaMinus() {
        Set<Integer> destra = Set.of(3, 4);
        SezioniUI.Corpo t = new SezioniUI.Corpo(8);
        List<JLabel> titoli = new ArrayList<>();
        for (String x : new String[]{"Anno", "Si usa contro", "Uso", "Riportabile", "Resta", "Fino al"}) titoli.add(MascheraUI.EtichettaPiccola(x));
        titoli.get(0).setToolTipText("Anno d'imposta in cui la perdita è stata realizzata");
        titoli.get(1).setToolTipText("Le minusvalenze di un gruppo si usano solo contro i redditi dello stesso gruppo");
        titoli.get(3).setToolTipText("Quello che si porta in avanti, dopo la soglia dei 2.000 euro per il 2023 e il 2024");
        titoli.get(4).setToolTipText("Riportabile meno l'uso registrato e quello proposto");
        titoli.get(5).setToolTipText("Ultimo anno in cui si può usare, cioè l'anno di origine più quattro");
        titoli.add(new JLabel(" "));
        titoli.add(new JLabel(" "));
        t.Riga(2, destra, titoli.toArray(Component[]::new));
        t.Filo();
        for (Principale_RiportiVista.RigaMinus r : UltimeMinus) {
            Principale_Riporti.Minusvalenza m = r.minus();
            boolean cripto = m.gruppo() == CRIPTO;
            t.Riga(4, destra, SezioniUI.Grassetto(String.valueOf(m.origine()), 0),
                    SezioniUI.Fila(FlowLayout.LEFT, 4, new JLabel(cripto ? "plusvalenze cripto" : "redditi finanziari"),
                            InfoRigo.Icona("Minusvalenza del " + m.origine(), SpiegazioneMinus(r))),
                    new Barra(r), new JLabel(SezioniUI.ConSimbolo(m.riportabile())), SezioniUI.Grassetto(SezioniUI.ConSimbolo(r.resta()), 0),
                    new JLabel(String.valueOf(Principale_Riporti.UltimoAnno(m.origine()))), SezioniUI.Pillola(r.testo(), ColoreMinus(r.stato())),
                    SezioniUI.Fila(FlowLayout.LEFT, 2, SezioniUI.Leggero("Modifica", "Modifica", "Corregge questa minusvalenza", () -> {
                        if (GUI_Riporto.ChiediEScrivi(Proprietario(), "Riporti", m)) Rileggi(MINUSVALENZE);
                    }), SezioniUI.Leggero("Elimina", "Cestino", "Toglie questa minusvalenza e il suo uso", () -> Elimina(m))));
            if (r.stato() == Principale_RiportiVista.StatoMinus.NON_INDICATA) {
                t.Intera(SezioniUI.Nota("Non si usa finché non segni con Modifica che è indicata nella dichiarazione del " + m.origine() + "."), 0, 24, 3);
            }
            if (m.nota() != null && !m.nota().isBlank()) t.Intera(SezioniUI.Nota(m.nota()), 0, 24, 3);
        }
        return t;
    }

    private static SezioniUI.Colore ColoreMinus(Principale_RiportiVista.StatoMinus s) {
        return switch (s) {
            case SI_USA -> SezioniUI.Colore.BLU;
            case ULTIMO_ANNO -> SezioniUI.Colore.ARANCIO;
            case DISPONIBILE -> SezioniUI.Colore.VERDE;
            case NON_INDICATA, NIENTE, SCADUTA, USATA -> SezioniUI.Colore.GRIGIO;
        };
    }

    /** Tutto quello che si sa di una minusvalenza: contro che cosa si usa, da dove viene e quanto se n'è usato in ogni anno. */
    private String SpiegazioneMinus(Principale_RiportiVista.RigaMinus r) {
        Principale_Riporti.Minusvalenza m = r.minus();
        boolean cripto = m.gruppo() == CRIPTO;
        StringBuilder sb = new StringBuilder(cripto
                ? "Si usa solo contro le plusvalenze delle cripto-attività dal 2023, nel rigo RT43."
                : "Si usa solo contro i redditi finanziari, per esempio i derivati, nel rigo RT13.");
        sb.append("\nLa perdita del ").append(m.origine()).append(" è di ").append(SezioniUI.ConSimbolo(m.realizzata())).append(", se ne riportano ")
                .append(SezioniUI.ConSimbolo(m.riportabile()));
        sb.append(cripto && Principale_Riporti.AnnoConSoglia(m.origine()) ? ", cioè la parte oltre i 2.000 euro." : ".");
        sb.append(m.indicata() ? "\nÈ segnata come indicata nella dichiarazione di quell'anno." : "\nNon è segnata come indicata nella dichiarazione di quell'anno, quindi non si usa.");
        sb.append("\nSi può usare fino al ").append(Principale_Riporti.UltimoAnno(m.origine())).append('.');
        Letti.utilizzi().stream().filter(u -> u.minusId() == m.id()).sorted(java.util.Comparator.comparingInt(Principale_Riporti.Utilizzo::anno))
                .forEach(u -> sb.append("\nUsati nel ").append(u.anno()).append(": ").append(SezioniUI.ConSimbolo(u.importo())).append('.'));
        if (r.proposto().signum() > 0) sb.append("\nDa usare nel ").append(r.annoUso()).append(", non ancora registrati: ").append(SezioniUI.ConSimbolo(r.proposto())).append('.');
        sb.append("\nProvenienza: ").append(m.provenienza()).append('.');
        return sb.toString();
    }

    /** La barra di una minusvalenza: quanto è stato usato, quanto si propone di usare e quanto resta. */
    private static final class Barra extends JComponent {

        private static final long serialVersionUID = 1L;
        private final double usato, proposto;
        private final boolean siUsa;

        Barra(Principale_RiportiVista.RigaMinus r) {
            BigDecimal tutto = r.minus().riportabile();
            usato = Quota(r.usato(), tutto);
            proposto = Quota(r.proposto(), tutto);
            siUsa = r.Utilizzabile();
            setPreferredSize(new Dimension(230, 10));
            setMinimumSize(new Dimension(80, 10));
            setToolTipText("Già usati " + SezioniUI.ConSimbolo(r.usato()) + (r.proposto().signum() > 0 ? ", da usare nel " + r.annoUso() + " " + SezioniUI.ConSimbolo(r.proposto()) : "")
                    + ", restano " + SezioniUI.ConSimbolo(r.resta()));
        }

        private static double Quota(BigDecimal parte, BigDecimal tutto) {
            return tutto.signum() <= 0 ? 0 : Math.min(1, Math.max(0, parte.doubleValue() / tutto.doubleValue()));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g2.setClip(new java.awt.geom.RoundRectangle2D.Double(0, 0, w, h, h, h));
            //quello che non si può più usare resta vuoto, non verde
            Color grigio = SezioniUI.Colore.GRIGIO.Da();
            g2.setColor(siUsa ? SezioniUI.Colore.VERDE.Da() : new Color(grigio.getRed(), grigio.getGreen(), grigio.getBlue(), 60));
            g2.fillRect(0, 0, w, h);
            g2.setColor(SezioniUI.Colore.BLU.Da());
            g2.fillRect(0, 0, (int) Math.round(w * Math.min(1, usato + proposto)), h);
            g2.setColor(grigio);
            g2.fillRect(0, 0, (int) Math.round(w * usato), h);
            g2.dispose();
        }
    }

    private static JPanel Pallino(String testo, SezioniUI.Colore colore) {
        JComponent q = new JComponent() {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(colore.Da());
                g2.fillOval(0, 1, 9, 9);
                g2.dispose();
            }
        };
        q.setPreferredSize(new Dimension(11, 11));
        return SezioniUI.Fila(FlowLayout.LEFT, 5, q, MascheraUI.EtichettaPiccola(testo));
    }

    // ------------------------------------------------------------------------------------------------ anno
    private static SezioniUI.Colore ColoreAnno(Principale_RiportiVista.Stato s) {
        return switch (s) {
            case USO_DA_REGISTRARE, PERDITA_DA_AGGIUNGERE -> SezioniUI.Colore.BLU;
            case USO_DA_RIVEDERE -> SezioniUI.Colore.ARANCIO;
            case A_POSTO -> SezioniUI.Colore.VERDE;
            case MANCA_DICHIARAZIONE -> SezioniUI.Colore.GRIGIO;
        };
    }

    private SezioneEspandibile SezioneAnno(Principale_RiportiVista.Anno a, boolean apertaDiPartenza) {
        List<Component> accanto = new ArrayList<>();
        accanto.add(SezioniUI.Pillola(a.TestoStato(), a.AspettaPerdita() ? SezioniUI.Colore.GRIGIO : ColoreAnno(a.stato())));
        if (a.prova()) accanto.add(SezioniUI.Pillola("Prova", SezioniUI.Colore.ARANCIO));
        accanto.add(MascheraUI.EtichettaPiccola("dichiarazione presentata nel " + (a.anno() + 1)));
        JPanel sinistra = SezioniUI.Testa(String.valueOf(a.anno()), Principale_RiportiVista.Riassunto(a, Letti.minus()), accanto.toArray(Component[]::new));

        JPanel destra = new JPanel(new FlowLayout(FlowLayout.RIGHT, 18, 0));
        BigDecimal uso = Principale_RiportiVista.Totale(a.Uso(CRIPTO, Letti.minus())).add(Principale_RiportiVista.Totale(a.Uso(FINANZIARIO, Letti.minus())));
        BigDecimal imposta = a.Imposta();
        if (uso.signum() > 0 || (imposta != null && imposta.signum() > 0)) {
            if (uso.signum() > 0) destra.add(SezioniUI.Numero(a.registrati().isEmpty() ? "Minusvalenze da usare" : "Minusvalenze usate", uso, null));
            if (imposta != null) destra.add(SezioniUI.Numero("Imposta da versare", imposta, null));
        } else {
            //i due gruppi non si compensano: i risultati stanno uno accanto all'altro e non si sommano
            if (a.netto() != null) destra.add(SezioniUI.Numero(a.nettoFin() == null ? "Risultato" : "Risultato cripto", a.netto(), null));
            if (a.nettoFin() != null) destra.add(SezioniUI.Numero(a.netto() == null ? "Risultato" : "Risultato redditi finanziari", a.nettoFin(), null));
        }
        if (a.stato() == Principale_RiportiVista.Stato.PERDITA_DA_AGGIUNGERE) {
            JButton Aggiungi = SezioniUI.Bottone("Aggiungi la perdita", "Nuovo", "Porta la perdita del T/RT archiviato fra le minusvalenze da riportare");
            Aggiungi.addActionListener(e -> LeggiDalleDichiarazioni());
            destra.add(Aggiungi);
        }
        if (a.daRegistrare() && !a.Proposti().isEmpty()) {
            JButton Registra = SezioniUI.Bottone("Registra l'uso", "Conferma", "Segna come usate in questo anno le minusvalenze proposte");
            Registra.addActionListener(e -> Registra(a));
            destra.add(Registra);
        }

        SezioniUI.Corpo c = new SezioniUI.Corpo(1);
        if (a.stato() == Principale_RiportiVista.Stato.USO_DA_RIVEDERE) {
            BigDecimal proposto = Principale_RiportiVista.Totale(a.Proposti());
            c.Intera(SezioniUI.Nota("I conti qui sotto partono dall'uso registrato, " + SezioniUI.ConSimbolo(Principale_RiportiVista.Totale(a.registrati())) + "."
                    + (proposto.signum() > 0 ? "\nCon i dati di adesso la proposta è " + SezioniUI.ConSimbolo(proposto) + ", e Registra l'uso la scrive al suo posto."
                            : "\nCon i dati di adesso non c'è niente da usare, e Togli l'uso dell'anno lo cancella.")), 0, 4, 6);
        }
        List<JComponent> conti = new ArrayList<>();
        if (a.anno() >= Principale_Riporti.PRIMO_ANNO_CRIPTO) conti.add(ContoCripto(a));
        conti.add(ContoFinanziario(a));
        c.Intera(SezioniUI.Affiancati(2, 10, conti.toArray(JComponent[]::new)), 0, 0, 0);

        JPanel azioni = SezioniUI.Fila(FlowLayout.LEFT, 8);
        List<Imposta> imposte = Imposte(a);
        if (!imposte.isEmpty()) {
            if (imposte.stream().allMatch(Imposta::GiaScritta)) {
                azioni.add(MascheraUI.EtichettaPiccola(imposte.size() == 1 ? "L'imposta è già scritta in Versamenti" : "Le imposte sono già scritte in Versamenti"));
            } else {
                JButton Scrivi = SezioniUI.Bottone("Scrivi le imposte in Versamenti", "Salva", "Porta l'imposta calcolata qui nella scheda Versamenti, dove la puoi correggere");
                Scrivi.addActionListener(e -> ScriviImposte(a, imposte));
                azioni.add(Scrivi);
            }
        }
        if (a.anno() >= Principale_Versamenti.ANNO_MINIMO && a.anno() <= Principale_Versamenti.ANNO_MASSIMO) {
            JButton Versamenti = SezioniUI.Bottone("Apri Versamenti", "Invia", "Porta alla scheda Versamenti, con le scadenze e il modello F24 dell'anno");
            Versamenti.addActionListener(e -> ApriVersamenti.accept(a.anno()));
            azioni.add(Versamenti);
        }
        if (!a.registrati().isEmpty()) {
            JButton Togli = SezioniUI.Bottone("Togli l'uso dell'anno", "Annulla", "Cancella l'uso registrato per questo anno, le minusvalenze tornano disponibili");
            Togli.addActionListener(e -> TogliUso(a));
            azioni.add(Togli);
        }
        if (a.prova()) {
            JButton Torna = SezioniUI.Bottone("Togli la prova", "Annulla", "Torna al risultato della dichiarazione archiviata");
            Torna.addActionListener(e -> {
                Prove.remove(a.anno());
                Rileggi(String.valueOf(a.anno()));
            });
            azioni.add(Torna);
        }
        if (azioni.getComponentCount() > 0) c.Intera(azioni, 10, 0, 0);
        return Sezione(String.valueOf(a.anno()), sinistra, destra, c, apertaDiPartenza);
    }

    /** Il pulsante in fondo, per un anno senza dati: per esempio per provare con un risultato scritto a mano. */
    private JPanel AltroAnno() {
        JButton b = SezioniUI.Bottone("Mostra un altro anno", "Occhio", "Aggiunge la sezione di un anno senza dichiarazione archiviata");
        b.addActionListener(e -> {
            JPopupMenu menu = new JPopupMenu();
            for (int x = Principale_RiportiVista.UltimoAnnoPossibile(Letti); x >= Principale_RiportiVista.PrimoAnno(); x--) {
                int anno = x;
                if (Ultimi.stream().anyMatch(a -> a.anno() == anno)) continue;
                JMenuItem voce = new JMenuItem(String.valueOf(anno));
                voce.addActionListener(ev -> ImpostaAnno(anno));
                menu.add(voce);
            }
            menu.show(b, 0, b.getHeight());
        });
        JPanel p = SezioniUI.Fila(FlowLayout.LEFT, 0, b);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height));
        return p;
    }

    // ------------------------------------------------------------------------------------------------ conto dell'anno
    /** Un conto in colonna: nome, rigo del modulo, importo, spiegazione e, dove si può, la matita. */
    private static final class Conto extends JPanel {

        private static final long serialVersionUID = 1L;
        private final JPanel righe = new JPanel(new GridBagLayout());
        private final GridBagConstraints g = new GridBagConstraints();

        Conto(String titolo) {
            super(new BorderLayout(0, 6));
            setOpaque(false);
            setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(MascheraUI.ColoreBordo()), BorderFactory.createEmptyBorder(8, 10, 8, 10)));
            add(SezioniUI.Sottotitolo(titolo), BorderLayout.NORTH);
            righe.setOpaque(false);
            //le righe restano in alto anche quando il conto accanto è più lungo
            JPanel sopra = new JPanel(new BorderLayout());
            sopra.setOpaque(false);
            sopra.add(righe, BorderLayout.NORTH);
            add(sopra, BorderLayout.CENTER);
            g.gridy = -1;
        }

        private void Cella(int colonna, int ancora, double peso, Insets margini, Component c) {
            g.gridx = colonna;
            g.gridwidth = 1;
            g.fill = GridBagConstraints.NONE;
            g.anchor = ancora;
            g.weightx = peso;
            g.insets = margini;
            righe.add(c, g);
        }

        private void Intera(Component c, Insets margini) {
            g.gridy++;
            g.gridx = 0;
            g.gridwidth = 5;
            g.weightx = 1;
            g.fill = GridBagConstraints.HORIZONTAL;
            g.anchor = GridBagConstraints.WEST;
            g.insets = margini;
            righe.add(c, g);
        }

        private void Riga(JLabel nome, String rigo, JLabel importo, String spiegazione, JButton matita) {
            g.gridy++;
            Cella(0, GridBagConstraints.WEST, 1, new Insets(3, 4, 3, 8), nome);
            Cella(1, GridBagConstraints.WEST, 0, new Insets(3, 4, 3, 8), MascheraUI.EtichettaPiccola(rigo));
            Cella(2, GridBagConstraints.EAST, 0, new Insets(3, 4, 3, 8), importo);
            Cella(3, GridBagConstraints.WEST, 0, new Insets(3, 0, 3, 4), InfoRigo.Icona(nome.getText() + (rigo.isEmpty() ? "" : ", " + rigo), spiegazione));
            Cella(4, GridBagConstraints.WEST, 0, new Insets(0, 0, 0, 0), matita == null ? new JLabel(" ") : matita);
        }

        void Riga(String nome, String rigo, BigDecimal importo, String spiegazione, JButton matita) {
            Riga(new JLabel(nome), rigo, importo == null ? MascheraUI.EtichettaPiccola("non scritto") : new JLabel(SezioniUI.ConSimbolo(importo)), spiegazione, matita);
        }

        /** Una riga che si toglie dal conto, con il segno meno davanti. */
        void Meno(String nome, String rigo, BigDecimal importo, String spiegazione, JButton matita) {
            Riga(new JLabel(nome), rigo, new JLabel((importo.signum() > 0 ? "- " : "") + SezioniUI.ConSimbolo(importo)), spiegazione, matita);
        }

        void Totale(String nome, String rigo, BigDecimal importo, String spiegazione) {
            Intera(new JSeparator(), new Insets(3, 0, 3, 0));
            Riga(SezioniUI.Grassetto(nome, 0), rigo, SezioniUI.Grassetto(SezioniUI.ConSimbolo(importo), 0), spiegazione, null);
        }

        /** Una riga piccola, che spiega da che cosa è fatta quella sopra. */
        void Dettaglio(String nome, BigDecimal importo) {
            g.gridy++;
            Cella(0, GridBagConstraints.WEST, 1, new Insets(2, 22, 2, 8), MascheraUI.EtichettaPiccola(nome));
            Cella(2, GridBagConstraints.EAST, 0, new Insets(2, 4, 2, 8), MascheraUI.EtichettaPiccola(SezioniUI.ConSimbolo(importo)));
        }

        void Azione(JButton b) {
            Intera(SezioniUI.Fila(FlowLayout.LEFT, 0, b), new Insets(0, 14, 2, 0));
        }

        void Nota(String testo) {
            Intera(SezioniUI.Nota(testo), new Insets(4, 4, 2, 4));
        }
    }

    private static String Spiega(SpiegazioniRighi.Voce v, int anno) {
        return SpiegazioniRighi.Testo(v, anno);
    }

    private JButton Matita(String suggerimento, Runnable azione) {
        return SezioniUI.Leggero("", "Modifica", suggerimento, azione);
    }

    /** Le minusvalenze degli anni prima usate nel conto, con l'anno da cui vengono. */
    private void RigheUso(Conto c, Principale_RiportiVista.Anno a, Principale_Riporti.Gruppo gruppo, BigDecimal totale) {
        List<Principale_Riporti.Utilizzo> usi = a.Uso(gruppo, Letti.minus());
        c.Meno("Minusvalenze degli anni prima", gruppo.rigo(a.anno()), totale == null ? Principale_RiportiVista.Totale(usi) : totale,
                Spiega(gruppo == CRIPTO ? SpiegazioniRighi.Voce.GRUPPO_CRIPTO : SpiegazioniRighi.Voce.GRUPPO_FINANZIARIO, a.anno())
                + (usi.isEmpty() ? "" : a.registrati().isEmpty() ? "\nÈ l'uso proposto, che parte dalla minusvalenza più vecchia." : "\nÈ l'uso registrato per questo anno."), null);
        for (Principale_Riporti.Utilizzo u : usi) c.Dettaglio("dal " + Principale_RiportiVista.Di(u, Letti.minus()).origine(), u.importo());
    }

    private static String SpiegaPerdita(Principale_Riporti.Gruppo gruppo, int anno) {
        return "È la parte della perdita del " + anno + " che si può usare negli anni dopo, fino al " + Principale_Riporti.UltimoAnno(anno) + "."
                + (gruppo == CRIPTO && Principale_Riporti.AnnoConSoglia(anno) ? "\nPer il 2023 e il 2024 è solo quella oltre i 2.000 euro." : "")
                + "\nSi usa solo se è indicata nella dichiarazione del " + anno + ", e si segna nella sezione Minusvalenze da riportare.";
    }

    private Conto ContoCripto(Principale_RiportiVista.Anno a) {
        int anno = a.anno();
        Conto c = new Conto("Plusvalenze cripto");
        Principale_Riporti.NomiRighi n = Principale_Riporti.Nomi(anno);
        Principale_Riporti.Righi r = a.righi();
        JButton matita = Matita("Cambia il risultato per provare, senza salvarlo", () -> Prova(a, true, anno < Principale_Riporti.PRIMO_ANNO_CRIPTO));
        boolean soglia = Principale_Riporti.AnnoConSoglia(anno), perdita = a.netto() != null && a.netto().signum() < 0;
        c.Riga("Risultato dell'anno", soglia || perdita || r.rt57() == null ? "" : n.rt57(), a.netto(), Spiega(SpiegazioniRighi.Voce.RISULTATO_CRIPTO, anno)
                + (soglia || perdita || r.rt57() == null ? "" : "\nNel modulo va in euro interi, nel rigo " + n.rt57() + "."), matita);
        if (perdita) {
            c.Riga("Perdita che si riporta", anno <= Principale_Riporti.PRIMO_ANNO_CRIPTO ? "RT94 col. 5" : "RT105 col. 5", Principale_Riporti.Riportabile(CRIPTO, anno, a.netto()),
                    SpiegaPerdita(CRIPTO, anno), null);
        } else if (a.netto() != null) {
            if (soglia) c.Riga("Oltre la soglia dei 2.000 €", n.rt57(), r.rt57(), Spiega(SpiegazioniRighi.Voce.RT57, anno), null);
            RigheUso(c, a, CRIPTO, r.rt43());
            if (r.rt88() != null) {
                c.Riga("Su cui si paga l'imposta", n.rt88(), r.rt88(), Spiega(SpiegazioniRighi.Voce.RT88, anno), null);
                c.Riga("Imposta del 26%", n.rt89(), r.rt89(), Spiega(SpiegazioniRighi.Voce.RT89, anno), null);
            }
        }
        if (anno > Principale_Riporti.ULTIMO_ANNO_ALIQUOTA_UNICA) {
            c.Nota(r.nota());
            return c;
        }
        RigaCredito(c, a, n);
        if (r.rt90() != null) {
            if (r.creditoRt112().signum() > 0) c.Riga("Credito che resta per l'anno dopo", n.credito(), r.creditoRt112(), Spiega(SpiegazioniRighi.Voce.RT112, anno), null);
            c.Totale("Imposta da versare", n.rt90(), r.rt90(), Spiega(SpiegazioniRighi.Voce.RT90, anno));
        }
        return c;
    }

    /** Il credito d'imposta sulle plusvalenze dell'anno prima: quello scritto, con la proposta che viene dal T/RT dell'anno prima. */
    private void RigaCredito(Conto c, Principale_RiportiVista.Anno a, Principale_Riporti.NomiRighi n) {
        int anno = a.anno();
        BigDecimal scritto = Letti.Valore(VersamentiF24.CHIAVE_RT45, anno);
        Principale_Riporti.PropostaRt45 p = PropostaRt45(anno, Letti.Valore(VersamentiF24.CHIAVE_RX21_COL4, anno - 1));
        String testo = Spiega(SpiegazioniRighi.Voce.RT45, anno)
                + (scritto == null ? "\nQui non è scritto, e il conto lo considera zero." : "\nIl credito scritto è di " + SezioniUI.ConSimbolo(scritto) + ".")
                + "\n" + p.nota().replace(". ", ".\n");
        JButton matita = Matita("Scrive il credito d'imposta che avanza dalla dichiarazione dell'anno prima", () -> ScriviCredito(anno));
        if (scritto == null) c.Riga("Credito dell'anno prima", n.rt45(), null, testo, matita);
        else c.Meno("Credito dell'anno prima", n.rt45(), a.righi().rt45() == null ? scritto : a.righi().rt45(), testo, matita);
        BigDecimal usato = Principale_Riporti.HaRt112Colonna2(anno) ? Letti.Valore(VersamentiF24.CHIAVE_RT112_COL2, anno) : null;
        if (usato != null && usato.signum() > 0) c.Dettaglio("già usato con il modello F24 (RT112 col. 2)", usato);
        Principale_Riporti.PropostaRt45 intera = PropostaRt45(anno, null);
        if (intera.importo() != null && intera.importo().signum() > 0) {
            //già scritta: resta la strada per cambiare la parte chiesta a rimborso
            boolean giaUsata = Uguali(scritto, p.importo());
            c.Azione(giaUsata ? SezioniUI.Leggero("Cambia il rimborso", "Modifica", "Il credito scritto è quello proposto: qui si cambia la parte chiesta a rimborso in RX21 colonna 4", () -> UsaProposta(anno))
                    : SezioniUI.Leggero("Usa la proposta: " + SezioniUI.ConSimbolo(p.importo()), "Conferma",
                            "Scrive il credito non usato nel T/RT dell'anno prima, meno la parte chiesta a rimborso", () -> UsaProposta(anno)));
        }
    }

    private Principale_Riporti.PropostaRt45 PropostaRt45(int anno, BigDecimal rimborso) {
        return Principale_Riporti.ProponiRt45(anno, Letti.elenco(), Letti.minus(), Letti.utilizzi(), Letti.EccedenzaRt45(anno - 1), rimborso);
    }

    private Conto ContoFinanziario(Principale_RiportiVista.Anno a) {
        int anno = a.anno();
        Conto c = new Conto(anno < Principale_Riporti.PRIMO_ANNO_CRIPTO ? "Redditi finanziari (cripto e derivati)" : "Redditi finanziari (derivati)");
        Principale_RedditiFinanziari.Catena k = a.catena();
        boolean conCripto = anno < Principale_Riporti.PRIMO_ANNO_CRIPTO;
        JButton matita = Matita("Cambia il risultato per provare, senza salvarlo", () -> Prova(a, conCripto, true));
        boolean perdita = a.nettoFin() != null && a.nettoFin().signum() < 0;
        String spiega = Spiega(SpiegazioniRighi.Voce.RISULTATO_FINANZIARIO, anno);
        if (a.nettoFin() == null) {
            c.Riga(new JLabel("Risultato dell'anno"), "", MascheraUI.EtichettaPiccola("nessuno"), spiega, matita);
        } else {
            c.Riga("Risultato dell'anno", k.Calcolata() && !perdita ? "RT52" : "", a.nettoFin(), spiega
                    + (k.Calcolata() && !perdita ? "\nNel modulo va in euro interi, nel rigo RT52." : ""), matita);
            if (conCripto && a.cripto() != null && a.derivati() != null) {
                c.Dettaglio("cripto-attività", a.cripto());
                c.Dettaglio("derivati", a.derivati());
            }
            if (perdita) c.Riga("Perdita che si riporta", "", Principale_Riporti.Riportabile(FINANZIARIO, anno, a.nettoFin()), SpiegaPerdita(FINANZIARIO, anno), null);
            else RigheUso(c, a, FINANZIARIO, k.rt71());
        }
        if (!Principale_RedditiFinanziari.AnnoCalcolabile(anno)) {
            if (a.nettoFin() != null) {
                c.Nota("L'imposta sui redditi finanziari si calcola per il " + Principale_RedditiFinanziari.PRIMO_ANNO + " e il " + Principale_RedditiFinanziari.ULTIMO_ANNO
                        + ".\nPer gli altri anni la numerazione dei righi e le regole sono diverse.");
            }
            return c;
        }
        if (k.Calcolata() && !perdita) {
            c.Riga("Su cui si paga l'imposta", "RT72", k.rt72(), Spiega(SpiegazioniRighi.Voce.RT72, anno), null);
            c.Riga("Imposta del 26%", "RT73", k.rt73(), Spiega(SpiegazioniRighi.Voce.RT73, anno), null);
        }
        BigDecimal c1 = Letti.Valore(VersamentiF24.CHIAVE_RT111_COL1, anno), c2 = Letti.Valore(VersamentiF24.CHIAVE_RT111_COL2, anno);
        if (k.Calcolata() || c1 != null || c2 != null) {
            String testo = Spiega(SpiegazioniRighi.Voce.RT15, anno) + "\n" + Spiega(SpiegazioniRighi.Voce.RT111_COL1, anno)
                    + (c1 == null ? "\nQui non è scritto, e il conto lo considera zero." : "\nIl credito scritto è di " + SezioniUI.ConSimbolo(c1) + ".");
            JButton scrivi = Matita("Scrive il credito sui redditi finanziari che avanza dalla dichiarazione dell'anno prima", () -> ScriviRt111(anno));
            if (c1 == null) c.Riga("Credito dell'anno prima", "RT15", null, testo, scrivi);
            else c.Meno("Credito dell'anno prima", "RT15", k.Calcolata() ? k.rt15() : c1, testo, scrivi);
            if (c2 != null && c2.signum() > 0) c.Dettaglio("già usato con il modello F24 (RT111 col. 2)", c2);
        }
        if (k.Calcolata()) {
            if (k.creditoRt111().signum() > 0) {
                c.Riga("Credito che resta per l'anno dopo", "RT111 col. 3", k.creditoRt111(), "RT111 colonna 3 è il credito sui redditi finanziari che resta dopo RT15.", null);
            }
            c.Totale("Imposta da versare", "RT74", k.rt74(), Spiega(SpiegazioniRighi.Voce.RT74, anno) + "\nNon conta RT5, RT14 e la rideterminazione del valore.");
        }
        return c;
    }

    // ------------------------------------------------------------------------------------------------ azioni
    private void ErroreDatabase(String cosa) {
        Messaggi.WarningMessage("Riporti", cosa, "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
    }

    /** Rilegge lasciando la sezione com'è: senza, si chiuderebbe da sola appena la cosa da fare è fatta. */
    private void Rileggi(String chiave) {
        TieniComE(chiave);
        Ricarica();
    }

    /** Chiede i risultati dell'anno per una prova, che non si salva. */
    private void Prova(Principale_RiportiVista.Anno a, boolean cripto, boolean derivati) {
        int anno = a.anno();
        List<GUI_ImportiRigo.Campo> campi = new ArrayList<>();
        if (cripto) {
            campi.add(new GUI_ImportiRigo.Campo("Risultato delle cripto-attività", "", "Le plusvalenze meno le minusvalenze delle cripto-attività dell'anno, prima dei riporti."
                    + "\nNegativo se l'anno chiude in perdita.", a.cripto(), true));
        }
        if (derivati) {
            campi.add(new GUI_ImportiRigo.Campo("Risultato degli altri redditi finanziari", "", "Il risultato dei derivati e degli altri redditi diversi di natura finanziaria dell'anno."
                    + "\nNegativo se l'anno chiude in perdita.", a.derivati(), true));
        }
        BigDecimal[] v = GUI_ImportiRigo.Chiedi(Proprietario(), "Prova con un altro risultato, " + anno,
                "Il risultato scritto qui serve solo per vedere come cambia il conto del " + anno + "."
                + "\nNon si salva, e si perde con Aggiorna o cambiando scheda."
                + "\nVuoto vuol dire nessun risultato.", campi, "Prova", null);
        if (v == null) return;
        BigDecimal c = cripto ? v[0] : a.cripto(), d = derivati ? v[v.length - 1] : a.derivati();
        if (Uguali(c, a.criptoArchiviato()) && Uguali(d, a.derivatiArchiviati())) Prove.remove(anno);
        else Prove.put(anno, new Principale_RiportiVista.Prova(c, d));
        Rileggi(String.valueOf(anno));
    }

    private static boolean Uguali(BigDecimal a, BigDecimal b) {
        return a == null || b == null ? a == b : a.compareTo(b) == 0;
    }

    private void ScriviCredito(int anno) {
        List<GUI_ImportiRigo.Campo> campi = new ArrayList<>();
        campi.add(new GUI_ImportiRigo.Campo("Credito dell'anno prima, per intero", anno > Principale_Riporti.PRIMO_ANNO_CRIPTO ? "RT112 colonna 1" : SpiegazioniRighi.Nome(SpiegazioniRighi.Voce.RT45, anno),
                Spiega(SpiegazioniRighi.Voce.RT45, anno), Letti.Valore(VersamentiF24.CHIAVE_RT45, anno), false));
        boolean conColonna2 = Principale_Riporti.HaRt112Colonna2(anno);
        if (conColonna2) {
            campi.add(new GUI_ImportiRigo.Campo("Parte già usata con il modello F24", "RT112 colonna 2", Spiega(SpiegazioniRighi.Voce.RT112_COL2, anno),
                    Letti.Valore(VersamentiF24.CHIAVE_RT112_COL2, anno), false));
        }
        BigDecimal[] v = GUI_ImportiRigo.Chiedi(Proprietario(), "Credito sulle plusvalenze, " + anno,
                "Il credito d'imposta che la dichiarazione del " + (anno - 1) + " ha lasciato da usare nel " + anno + ", in euro.\nZero se non c'era, vuoto cancella quello scritto.",
                campi, "Salva", x -> x.length > 1 && x[1] != null && x[1].compareTo(x[0] == null ? BigDecimal.ZERO : x[0]) > 0
                        ? "La parte già usata con il modello F24 non può superare il credito dell'anno prima." : null);
        if (v == null) return;
        if (!VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT45, anno, v[0])
                || (conColonna2 && !VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT112_COL2, anno, v[1]))) {
            ErroreDatabase("L'importo non si è potuto salvare.");
        }
        Rileggi(String.valueOf(anno));
    }

    private void ScriviRt111(int anno) {
        BigDecimal[] v = GUI_ImportiRigo.Chiedi(Proprietario(), "Credito sui redditi finanziari, " + anno,
                "Il credito d'imposta sui redditi finanziari che la dichiarazione del " + (anno - 1) + " ha lasciato da usare nel " + anno + ", in euro.\nZero se non c'era, vuoto cancella quello scritto.",
                List.of(new GUI_ImportiRigo.Campo("Credito dell'anno prima", "RT111 colonna 1", Spiega(SpiegazioniRighi.Voce.RT111_COL1, anno), Letti.Valore(VersamentiF24.CHIAVE_RT111_COL1, anno), false),
                        new GUI_ImportiRigo.Campo("Parte già usata con il modello F24", "RT111 colonna 2", Spiega(SpiegazioniRighi.Voce.RT111_COL2, anno), Letti.Valore(VersamentiF24.CHIAVE_RT111_COL2, anno), false)),
                "Salva", null);
        if (v == null) return;
        if (!VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT111_COL1, anno, v[0]) || !VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT111_COL2, anno, v[1])) {
            ErroreDatabase("Gli importi non si sono potuti salvare.");
        }
        Rileggi(String.valueOf(anno));
    }

    /**
     * Scrive come credito l'eccedenza non usata nel T/RT dell'anno prima, dopo aver chiesto la parte chiesta a rimborso nel rigo RX21
     * colonna 4.
     */
    private void UsaProposta(int anno) {
        BigDecimal rimborso = Letti.Valore(VersamentiF24.CHIAVE_RX21_COL4, anno - 1), attuale = Letti.Valore(VersamentiF24.CHIAVE_RT45, anno);
        //La domanda si fa anche se l'RT45 c'è già (rt45 null): qui si corregge una risposta, non si aspetta quella dell'archiviazione. Senza una
        //risposta data si parte da zero rimborsato, e il campo lo mostra
        Principale_RiportiGuida.Domanda domanda = Principale_RiportiGuida.DomandaRimborso(anno, Letti.elenco(), Letti.minus(), Letti.utilizzi(), null,
                Letti.EccedenzaRt45(anno - 1), rimborso == null ? BigDecimal.ZERO : rimborso);
        if (domanda == null) return;
        List<Principale_RiportiGuida.Risposta> risposte = GUI_RiportiGuida.Chiedi(Proprietario(), "Proposta per " + Principale_Riporti.Nomi(anno).rt45(),
                PropostaRt45(anno, rimborso).nota() + (attuale == null ? "" : " Quello scritto adesso è " + SezioniUI.Euro(attuale) + " euro e viene sostituito."),
                List.of(domanda), "Scrivi il credito");
        if (risposte == null) return;
        if (!Principale_RiportiGuida.Applica(risposte)) ErroreDatabase("L'importo non si è potuto salvare.");
        Rileggi(String.valueOf(anno));
    }

    private void Elimina(Principale_Riporti.Minusvalenza m) {
        AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle("Elimina la minusvalenza").bodyTitle("Toglie la minusvalenza dal registro")
                .showTitleInBody(true).theme().type(AppDialog.DialogType.WARNING).message("")
                .details("La minusvalenza del " + m.origine() + " di " + SezioniUI.Euro(m.riportabile())
                        + " euro riportabili esce dal registro, insieme all'uso che ne è stato registrato negli anni.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("elimina", "Elimina").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("elimina")) return;
        if (!RiportiFiscali.EliminaMinusvalenza(m.id())) ErroreDatabase("La minusvalenza non si è potuta eliminare.");
        Rileggi(MINUSVALENZE);
    }

    private void LeggiDalleDichiarazioni() {
        List<Principale_Riporti.Minusvalenza> nuove = Principale_Riporti.DaDichiarazioni(Dichiarazioni.Elenco(), RiportiFiscali.LeggiMinusvalenze());
        if (nuove.isEmpty()) {
            Messaggi.InfoMessage("Riporti", "Nessuna perdita da aggiungere.", Proprietario());
            return;
        }
        StringBuilder sb = new StringBuilder(nuove.size() == 1 ? "Viene aggiunta una minusvalenza:<br>" : "Vengono aggiunte " + nuove.size() + " minusvalenze:<br>");
        for (Principale_Riporti.Minusvalenza m : nuove) {
            sb.append(m.origine()).append(": perdita ").append(SezioniUI.Euro(m.realizzata())).append(" euro, riportabili ")
                    .append(SezioniUI.Euro(m.riportabile())).append(" euro, ")
                    .append(m.indicata() ? "indicata (dichiarazione definitiva)" : "da confermare (dichiarazione non definitiva)").append("<br>");
        }
        sb.append("<br>Quelle da confermare non si usano finché non segni che sono indicate nella dichiarazione.");
        AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle("Leggi dalle dichiarazioni").bodyTitle("Aggiunge le perdite degli anni archiviati")
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("").details(sb.toString())
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("aggiungi", "Aggiungi").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("aggiungi")) return;
        List<String> fallite = new ArrayList<>();
        for (Principale_Riporti.Minusvalenza m : nuove) {
            if (RiportiFiscali.ScriviMinusvalenza(m) < 0) fallite.add(String.valueOf(m.origine()));
        }
        if (!fallite.isEmpty()) ErroreDatabase("Non si è potuto salvare: " + String.join(", ", fallite) + ".");
        Rileggi(MINUSVALENZE);
    }

    private void Registra(Principale_RiportiVista.Anno a) {
        int anno = a.anno();
        List<Principale_Riporti.Utilizzo> nuovi = a.Proposti();
        StringBuilder sb = new StringBuilder("Risultano usati " + SezioniUI.Euro(Principale_RiportiVista.Totale(nuovi)) + " euro di minusvalenze nel " + anno + ":");
        for (Principale_Riporti.Utilizzo u : nuovi) {
            Principale_Riporti.Minusvalenza m = Principale_RiportiVista.Di(u, Letti.minus());
            sb.append("<br>").append(SezioniUI.Euro(u.importo())).append(" euro dal ").append(m.origine()).append(m.gruppo() == CRIPTO ? ", contro le plusvalenze cripto" : ", contro i redditi finanziari");
        }
        if (!a.registrati().isEmpty()) sb.append("<br><br>Quello che era già registrato per quell'anno viene sostituito.");
        if (a.prova()) sb.append("<br><br>La proposta parte da un risultato scritto a mano, non da quello archiviato.");
        if (a.attesa() != null) sb.append("<br><br>L'uso del ").append(a.attesa()).append(" non è ancora registrato: dopo averlo registrato la proposta del ").append(anno).append(" può cambiare.");
        AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle("Registra l'uso").bodyTitle("Scrive l'uso proposto per il " + anno)
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("").details(sb.toString())
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("registra", "Registra").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("registra")) return;
        if (!RiportiFiscali.SostituisciUtilizzi(anno, nuovi)) {
            Messaggi.WarningMessage("Riporti", "L'uso non si è potuto registrare.", "Quello di prima è rimasto. Riprova dopo aver controllato che il database sia aperto.", Proprietario());
        }
        Rileggi(String.valueOf(anno));
    }

    private void TogliUso(Principale_RiportiVista.Anno a) {
        AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle("Togli l'uso").bodyTitle("Cancella l'uso registrato per il " + a.anno())
                .showTitleInBody(true).theme().type(AppDialog.DialogType.WARNING).message("")
                .details("I " + SezioniUI.Euro(Principale_RiportiVista.Totale(a.registrati())) + " euro di minusvalenze registrati per il " + a.anno() + " tornano disponibili."
                        + "<br>L'imposta già scritta in Versamenti non cambia.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("togli", "Togli l'uso").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("togli")) return;
        if (!RiportiFiscali.SostituisciUtilizzi(a.anno(), List.of())) ErroreDatabase("L'uso non si è potuto togliere.");
        Rileggi(String.valueOf(a.anno()));
    }

    /** Un'imposta calcolata qui da portare in Versamenti. */
    private record Imposta(String chiave, String nome, String rigo, String codice, BigDecimal importo, BigDecimal attuale) {

        boolean GiaScritta() {
            return attuale != null && attuale.compareTo(importo) == 0;
        }
    }

    private List<Imposta> Imposte(Principale_RiportiVista.Anno a) {
        List<Imposta> out = new ArrayList<>();
        if (a.righi().rt90() != null) {
            out.add(new Imposta(VersamentiF24.CHIAVE_RT90, "Imposta sulle plusvalenze cripto", Principale_Riporti.Nomi(a.anno()).rt90(), "1715", a.righi().rt90(),
                    Letti.Valore(VersamentiF24.CHIAVE_RT90, a.anno())));
        }
        if (a.catena().Calcolata()) {
            out.add(new Imposta(VersamentiF24.CHIAVE_RT74, "Imposta sui redditi finanziari", "RT74", "1100", a.catena().rt74(), Letti.Valore(VersamentiF24.CHIAVE_RT74, a.anno())));
        }
        return out;
    }

    private void ScriviImposte(Principale_RiportiVista.Anno a, List<Imposta> imposte) {
        StringBuilder sb = new StringBuilder();
        for (Imposta i : imposte) {
            if (sb.length() > 0) sb.append("<br>");
            sb.append(i.nome()).append(" (").append(i.rigo()).append(", codice tributo ").append(i.codice()).append("): ").append(SezioniUI.Euro(i.importo())).append(" euro.");
            if (i.GiaScritta()) sb.append("<br>È già scritta con questo importo.");
            else if (i.attuale() != null) sb.append("<br>Sostituisce quella scritta adesso, ").append(SezioniUI.Euro(i.attuale())).append(" euro.");
        }
        if (a.prova()) sb.append("<br><br>Il conto parte da un risultato scritto a mano, non da quello archiviato.");
        if (a.daRegistrare()) sb.append("<br><br>L'uso delle minusvalenze di questo anno non è ancora registrato.");
        sb.append("<br><br>Nella scheda Versamenti si possono correggere.");
        AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle("Imposte in Versamenti").bodyTitle("Scrive in Versamenti le imposte del " + a.anno())
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("").details(sb.toString())
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("scrivi", "Scrivi").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("scrivi")) return;
        List<String> fallite = new ArrayList<>();
        for (Imposta i : imposte) {
            if (!i.GiaScritta() && !VersamentiF24.ScriviDichiarato(i.chiave(), a.anno(), i.importo())) fallite.add(i.rigo());
        }
        if (!fallite.isEmpty()) ErroreDatabase("Non si è potuto scrivere: " + String.join(", ", fallite) + ".");
        Rileggi(String.valueOf(a.anno()));
    }
}
