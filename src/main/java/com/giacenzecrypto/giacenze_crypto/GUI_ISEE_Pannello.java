package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_ISEEVista.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Calcoli_ISEE.Rapporto;
import com.giacenzecrypto.giacenze_crypto.Calcoli_ISEE.Risultato;
import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Dichiarazione;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.Window;
import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La scheda <i>ISEE</i> di Dichiarazioni, scritta a mano (disposizione del 24/12/2026): in alto la DSU e i totali, a sinistra i rapporti del
 * Quadro FC2 e sotto le monete di quello scelto, a destra che cosa gli manca, i suoi dati e il prospetto. I testi e gli stati sono in
 * {@link Principale_ISEEVista}, le azioni in {@link Principale_ISEE}, {@link Principale_ISEE_Media} e {@link Principale_ISEE_Prospetto},
 * il calcolo in {@link Calcoli_ISEE}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>Il calcolo <b>non parte da solo</b>, né all'apertura né cambiando DSU: scarica prezzi. Ogni anno tiene il suo ultimo calcolo.</li>
 * <li>I dati scritti su un rapporto valgono per tutti gli anni: dopo una modifica i calcoli degli altri anni si scartano.</li>
 * <li>Il rapporto scelto si ritrova dalla chiave dopo ogni calcolo, mai per indice di riga.</li>
 * <li>Niente totale unico: un conto corrente ha saldo e giacenza media, sommarlo ai 99 darebbe un numero che nel modulo non c'è.</li>
 * </ul>
 */
public class GUI_ISEE_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final int NOME = 0, TIPO = 1, IDENTIFICATIVO = 2, OPERATORE = 3, INIZIO = 4, FINE = 5, VALORE = 6, MEDIA = 7, STATO = 8, CHIAVE = 9;
    private static final int ALTEZZA_INTESTAZIONE = 30;
    private static final String VUOTO = "vuoto", DATI = "dati";

    private final Consumer<String> apriArchivio;

    /** Dal più vecchio. */
    private final List<Integer> anni;
    private final JToggleButton[] scelteAnno;
    private int anno;
    /** L'ultimo calcolo di ogni anno, e quando è stato fatto. */
    private final Map<Integer, Risultato> calcoli = new HashMap<>();
    private final Map<Integer, LocalDateTime> quando = new HashMap<>();
    private Predicate<String> conExchange = g -> false;

    private final JLabel sottotitolo = MascheraUI.EtichettaPiccola(" ");
    private final JPanel patrimonio = Bordo(0, 0), totali = Bordo(0, 0);
    private final JButton prepara = SezioniUI.Bottone("Prepara il prospetto", "PDF", "Ricalcola la DSU scelta e archivia insieme il PDF con le tabelle del Quadro FC2 e l'Excel con i dettagli");
    private final CardLayout carteCentro = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro);
    private final JLabel titoloVuoto = Grande(" ", 2f);
    private final JTextArea testoVuoto = GUI_Dashboard.TestoACapo("");

    private final JLabel aPosto = Grande(" ", 0f), resto = new JLabel(" ");
    private final JProgressBar barra = new JProgressBar();
    private final JButton scollegati = SezioniUI.Bottone("Dati senza rapporto", "Cestino", null), prezziMancanti = SezioniUI.Bottone("Prezzi mancanti", "Prezzo", null),
            media = SezioniUI.Bottone("Calcola la giacenza media", "Numeri", null);
    private final JToggleButton soloDaCompletare = new JToggleButton("Solo da completare");

    private final DefaultTableModel modello = new DefaultTableModel(new String[] {"Rapporto", "Tipo", "Identificativo", "Operatore", "Inizio", "Fine", "Valore 31/12", "Giacenza media", "Stato", "Chiave"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int c) {
            return c == VALORE || c == MEDIA ? BigDecimal.class : Object.class;
        }
    };
    private final JTable elenco = new JTable(modello);
    //Un sorter solo per tutta la vita della tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello);
    private final JScrollPane scorriElenco = new JScrollPane(elenco);
    private Tabelle_PopupSelezioneMultipla popup;
    private final DefaultTableModel modelloMonete = new DefaultTableModel(new String[] {"Moneta", "Quantità al 31/12", "Valore al 31/12", "Da sistemare"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTable monete = new JTable(modelloMonete);
    private final JLabel titoloMonete = Testuale(Grande(" ", 1f)), notaMonete = Testuale(MascheraUI.EtichettaPiccola(" "));

    private final JPanel dentroScelto = Bordo(0, 0), dentroSapere = Bordo(0, 0), dentroProspetto = Bordo(0, 0);
    private final JPanel schedaSapere = MascheraUI.Scheda("Da sapere", dentroSapere, null), schedaProspetto = MascheraUI.Scheda("Prospetto DSU", dentroProspetto, null);
    private JScrollPane colonnaDestra;

    private String scelto;
    private boolean riempimento;

    /** @param apriArchivio porta ad <i>Archivio dichiarazioni</i>, sull'anno del patrimonio dato */
    public GUI_ISEE_Pannello(Consumer<String> apriArchivio) {
        this.apriArchivio = apriArchivio;
        int corrente = LocalDate.now().getYear();
        anni = Principale_ISEE.Anni(corrente).reversed();
        anno = anni.contains(Principale_ISEE.AnnoProposto(corrente)) ? Principale_ISEE.AnnoProposto(corrente) : anni.get(anni.size() - 1);
        scelteAnno = new JToggleButton[anni.size()];
        //con molti anni i pulsanti hanno solo il numero, o non starebbero sulla riga
        for (int i = 0; i < scelteAnno.length; i++) {
            scelteAnno[i] = new JToggleButton((anni.size() > 6 ? "" : "DSU ") + (anni.get(i) + 2), anni.get(i) == anno);
            scelteAnno[i].setToolTipText("La DSU " + (anni.get(i) + 2) + " usa il patrimonio al 31/12/" + anni.get(i));
        }
        PreparaTabelle();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = Bordo(0, 12);
        alto.add(Testata(), BorderLayout.NORTH);
        alto.add(Barra(), BorderLayout.CENTER);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                ColonneElenco();
                AltezzaElenco();
            }
        });
        //Nasce al primo componentShown della scheda, dopo la visita alle icone
        Icone.AdattaIconeAlTema(this);
        Aggiorna();
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private JPanel Testata() {
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("ISEE, il patrimonio per la DSU", 6f), BorderLayout.NORTH);
        titoli.add(sottotitolo, BorderLayout.CENTER);
        JButton guida = SezioniUI.Bottone("Guida", "Libro", null), calcola = SezioniUI.Bottone("Calcola", "Calcolatrice", null);
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.ISEE));
        Primario(calcola, "Calcola", "Calcolatrice", "Scarica i prezzi di fine anno che mancano e calcola i rapporti della DSU scelta");
        calcola.setPreferredSize(Largo(calcola, 118, 34));
        //la giacenza media si rifà se c'era: chi ricalcola vuole gli stessi numeri con i dati di adesso
        calcola.addActionListener(e -> Ricalcola(ConMedia()));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(8, Piatto(guida, "Guida", "Apre il manuale della scheda ISEE"), calcola), BorderLayout.EAST);
        return t;
    }

    private JPanel Barra() {
        prepara.setPreferredSize(new Dimension(prepara.getPreferredSize().width, 34));
        prepara.addActionListener(e -> PreparaProspetto());
        JPanel sinistra = SezioniUI.Fila(FlowLayout.LEFT, 14, Selettore(scelteAnno, i -> ScegliAnno(anni.get(i))), patrimonio);
        sinistra.setBorder(BorderFactory.createEmptyBorder(0, -14, 0, 0));
        return Riquadro(new DueEstremi(sinistra, totali), 9);
    }

    private JPanel Centro() {
        JPanel vuoto = new JPanel(new GridBagLayout());
        vuoto.setOpaque(false);
        testoVuoto.setForeground(MascheraUI.ColoreSecondario());
        JPanel testi = MascheraUI.Colonna(6, titoloVuoto, testoVuoto);
        testi.setPreferredSize(new Dimension(560, 130));
        vuoto.add(testi);
        //un testo che va a capo, prima di avere una larghezza, chiede un'altezza enorme: senza questo la pagina scorrerebbe
        vuoto.setMinimumSize(new Dimension(200, 130));

        barra.setPreferredSize(new Dimension(180, 8));
        JPanel avanzamento = SezioniUI.Fila(FlowLayout.LEFT, 12, aPosto, barra, resto);
        avanzamento.setBorder(BorderFactory.createEmptyBorder(0, -12, 0, 0));
        Principale_GiacenzeaData_Maschera.StilePillola(soloDaCompletare);
        soloDaCompletare.setPreferredSize(new Dimension(soloDaCompletare.getPreferredSize().width, 30));
        soloDaCompletare.setToolTipText("Nasconde i rapporti a posto");
        soloDaCompletare.addActionListener(e -> ApplicaFiltri());
        scollegati.addActionListener(e -> MostraScollegati());
        prezziMancanti.addActionListener(e -> PrezziDellaMedia());
        media.addActionListener(e -> {
            Media(calcoli.get(anno));
            Aggiorna();
        });
        JPanel su = Bordo(0, 6);
        su.add(new DueEstremi(avanzamento, Fila(6, Piatto(scollegati, "Dati senza rapporto", "Dati scritti per un periodo FIAT che non esiste più: il calcolo non li usa"),
                Piatto(prezziMancanti, "Prezzi mancanti", "I giorni senza prezzo lasciati fuori dalla giacenza media, con i prezzi da scrivere"),
                Piatto(media, "Calcola la giacenza media", "La giacenza media giornaliera dei rapporti 99, informativa: la prima volta può scaricare molti prezzi"), soloDaCompletare)), BorderLayout.NORTH);
        su.add(scorriElenco, BorderLayout.CENTER);

        JPanel titolo = SezioniUI.Fila(FlowLayout.LEFT, 8, titoloMonete, notaMonete);
        titolo.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        JPanel giu = Bordo(0, 6);
        giu.add(titolo, BorderLayout.NORTH);
        giu.add(new JScrollPane(monete), BorderLayout.CENTER);
        giu.setMinimumSize(new Dimension(200, 110));

        JPanel sinistra = Bordo(0, 12);
        sinistra.add(su, BorderLayout.NORTH);
        sinistra.add(giu, BorderLayout.CENTER);
        colonnaDestra = ColonnaDestra(this, Riquadro(dentroScelto, 12), schedaSapere, schedaProspetto);
        JPanel pieno = Bordo(14, 0);
        pieno.add(sinistra, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        centro.setOpaque(false);
        centro.add(vuoto, VUOTO);
        centro.add(pieno, DATI);
        return centro;
    }

    /** Un importo già arrotondato all'euro, come nel modulo. */
    private static class EuroInteri extends Cella {
        EuroInteri() {
            super(Colonne.EURO);
        }

        @Override
        String Testo(JTable t, Object valore, int rigaModello) {
            return valore instanceof BigDecimal b ? Principale_ISEE.euro(b) + " €" : "";
        }
    }

    private void PreparaTabelle() {
        elenco.setRowSorter(ordine);
        elenco.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        elenco.putClientProperty("ColonneSenzaSomma", Set.of(NOME, TIPO, IDENTIFICATIVO, OPERATORE, INIZIO, FINE, VALORE, MEDIA, STATO, CHIAVE));
        Tabelle.Tabelle_InizializzaHeader(elenco);
        Tabelle.ColoraTabellaSemplice(elenco);
        PreparaElenco(elenco, ALTEZZA_INTESTAZIONE);
        for (int i = NOME; i <= FINE; i++) ColonnaDi(elenco, i).setCellRenderer(new Cella(Colonne.TESTO));
        ColonnaDi(elenco, VALORE).setCellRenderer(new EuroInteri());
        ColonnaDi(elenco, MEDIA).setCellRenderer(new EuroInteri() {
            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                Rapporto x = DiRiga(r);
                return x != null && x.mediaIncompleta ? testo + ", incompleta: " + x.giorniSenzaPrezzo + " giorni senza prezzo" : testo.isEmpty() ? "Non calcolata" : testo;
            }
        });
        Colonna(elenco, STATO, "Stato", 114, 125, new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                Rapporto x = DiRiga(r);
                return x == null ? null : Principale_ISEEVista.Stato(x, conExchange);
            }

            @Override
            String Suggerimento(JTable t, int r) {
                Rapporto x = DiRiga(r);
                return x == null ? null : Principale_ISEEVista.Stato(x, conExchange).inPiu();
            }
        });
        Nascondi(elenco, CHIAVE);
        SegueLarghezza(elenco, scorriElenco, ALTEZZA_INTESTAZIONE);
        Tabelle.TooltipHeaderColonne(elenco, "Il gruppo wallet, o la carta", "01 per un conto corrente, 99 per il resto", "L'IBAN, il numero di conto o l'ID utente che hai scritto",
                "Il codice dell'intermediario, END se non è disponibile", "Solo se il rapporto è cominciato nell'anno", "Solo se il rapporto è finito nell'anno",
                "Il valore al 31/12, arrotondato all'euro come nel modulo", "Obbligatoria per un conto corrente, informativa per un 99", "Che cosa manca al rapporto", null);
        elenco.setToolTipText("Doppio clic per modificare i dati del rapporto");
        elenco.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            RicordaScelto();
            MostraScelto();
        });
        elenco.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && elenco.rowAtPoint(e.getPoint()) >= 0) ModificaDati();
            }
        });

        monete.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(monete);
        Tabelle.ColoraTabellaSemplice(monete);
        PreparaElenco(monete, ALTEZZA_INTESTAZIONE);
        Colonna(monete, 0, "Moneta", 90, 260, new Cella(Colonne.TESTO));
        Colonna(monete, 1, "Quantità al 31/12", 110, 180, new Cella(Colonne.QUANTITA));
        Colonna(monete, 2, "Valore al 31/12", 100, 180, new Cella(Colonne.EURO) {
            @Override
            String Testo(JTable t, Object valore, int rigaModello) {
                return valore == null ? "n.d." : super.Testo(t, ((BigDecimal) valore).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(), rigaModello);
            }
        });
        Colonna(monete, 3, "Da sistemare", 128, 160, new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                return new StatoAnno(String.valueOf(t.getModel().getValueAt(r, 3)), SezioniUI.Colore.ARANCIO, "");
            }
        });
    }

    /**
     * Le larghezze dell'elenco. Su una finestra stretta i due importi hanno il titolo corto, quello intero andrebbe a capo. Le date sono quasi
     * sempre vuote: si vedono solo se un rapporto le ha. Più stretta ancora, lasciano il posto allo stato i dati che si leggono a destra.
     */
    private void ColonneElenco() {
        boolean stretta = getWidth() > 0 && getWidth() < 1250;
        Colonna(elenco, NOME, "Rapporto", 76, 130, null);
        Colonna(elenco, TIPO, "Tipo", 110, 135, null);
        Colonna(elenco, IDENTIFICATIVO, "Identificativo", 74, 200, null);
        Colonna(elenco, OPERATORE, "Operatore", 92, 104, null);
        SoloSePiena(elenco, INIZIO, "Inizio", 78, 90);
        SoloSePiena(elenco, FINE, "Fine", 78, 90);
        Colonna(elenco, VALORE, stretta ? "Valore" : "Valore 31/12", stretta ? 70 : 96, 100, null);
        Colonna(elenco, MEDIA, stretta ? "Media" : "Giacenza media", stretta ? 64 : 108, 112, null);
        if (getWidth() > 0 && getWidth() < 1100) Nascondi(elenco, OPERATORE, INIZIO, FINE);
        if (getWidth() > 0 && getWidth() < 900) Nascondi(elenco, IDENTIFICATIVO);
        AdattaScorrimento(elenco, scorriElenco, ALTEZZA_INTESTAZIONE);
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    private Risultato Calcolo() {
        return calcoli.get(anno);
    }

    private boolean ConMedia() {
        return Calcolo() != null && Calcolo().mediaCalcolata;
    }

    private Rapporto DiRiga(int rigaModello) {
        Risultato r = Calcolo();
        return r == null || rigaModello < 0 || rigaModello >= modello.getRowCount() ? null : DiChiave(String.valueOf(modello.getValueAt(rigaModello, CHIAVE)));
    }

    private Rapporto DiChiave(String chiave) {
        return Calcolo() == null || chiave == null ? null : Calcolo().rapporti.stream().filter(x -> x.chiave.equals(chiave)).findFirst().orElse(null);
    }

    private Rapporto Scelto() {
        return elenco.getSelectedRow() < 0 ? null : DiRiga(elenco.convertRowIndexToModel(elenco.getSelectedRow()));
    }

    /** @param nuovo l'anno del patrimonio, due prima della DSU */
    void ScegliAnno(int nuovo) {
        anno = nuovo;
        scelteAnno[anni.indexOf(nuovo)].setSelected(true);
        Aggiorna();
    }

    /** Mostra un calcolo appena fatto dell'anno scelto. */
    void Mostra(Risultato r, LocalDateTime fatto) {
        calcoli.put(r.anno, r);
        quando.put(r.anno, fatto);
        conExchange = GruppiConExchange(Principale.MappaCryptoWallet.values());
        if (r.anno == anno) Aggiorna();
    }

    private void Aggiorna() {
        Risultato r = Calcolo();
        boolean dati = r != null && !r.rapporti.isEmpty();
        sottotitolo.setText("I rapporti del Quadro FC2, con gli importi arrotondati all'euro." + (r == null ? "" : " " + Calcolato(quando.get(anno), LocalDate.now())));
        Cambia(patrimonio, Valore("Patrimonio al", "31/12/" + anno, null));
        MostraTotali(dati ? Totali(r, conExchange) : null);
        if (!dati) {
            titoloVuoto.setText(r == null ? "La DSU " + (anno + 2) + " non è ancora calcolata" : "Nessun rapporto per la DSU " + (anno + 2));
            Dichiarazione ultimo = Prospetti(Dichiarazioni.Elenco(), anno).ultimo();
            testoVuoto.setText(r != null ? "Nel " + anno + " non risultano wallet con movimenti o con un saldo."
                    : "Usa il patrimonio al 31/12/" + anno + ".\nPremi Calcola per vedere i rapporti da riportare e che cosa manca.\nLa prima volta scarica i prezzi di fine anno, e può volerci qualche minuto."
                    + (ultimo == null ? "" : "\nIl prospetto preparato il " + Principale_ArchivioVista.Istante(ultimo.Creata) + " è in Archivio dichiarazioni."));
        }
        carteCentro.show(centro, dati ? DATI : VUOTO);
        if (dati) Riempi(r);
        revalidate();
        repaint();
    }

    private static void Cambia(JPanel dove, JComponent che) {
        dove.removeAll();
        dove.add(che, BorderLayout.CENTER);
        dove.revalidate();
    }

    /** @param t {@code null} se non c'è niente da mostrare */
    private void MostraTotali(Totali t) {
        totali.setVisible(t != null);
        if (t == null) return;
        List<JComponent> l = new ArrayList<>();
        if (t.conti()) {
            l.add(Valore("Conti correnti (01), saldo", Principale_ISEE.euro(t.saldi()) + " €", null));
            l.add(Valore("Giacenza media", Principale_ISEE.euro(t.medie()) + " €", null));
        }
        l.add(Valore(t.incompleto() ? "Altri strumenti (99), incompleto" : "Altri strumenti (99)", Principale_ISEE.euro(t.altri()) + " €", t.incompleto() ? SezioniUI.Colore.ARANCIO.Da() : null));
        l.add(prepara);
        JPanel f = Fila(22, l.toArray(JComponent[]::new));
        f.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, -22));
        Cambia(totali, f);
        barra.setMaximum(t.rapporti());
        barra.setValue(t.aPosto());
        aPosto.setText("Rapporti a posto " + t.aPosto() + " di " + t.rapporti());
        int mancano = t.rapporti() - t.aPosto();
        resto.setText(mancano == 0 ? "Non manca niente" : mancano + " da completare");
        resto.setForeground((mancano == 0 ? SezioniUI.Colore.VERDE : SezioniUI.Colore.ARANCIO).Da());
    }

    private void Riempi(Risultato r) {
        AggiornaScollegati();
        int senza = r.mediaCalcolata ? r.prezziMancanti.size() : 0;
        prezziMancanti.setVisible(senza > 0);
        prezziMancanti.setText("Prezzi mancanti (" + senza + ")");
        media.setVisible(!r.mediaCalcolata && r.rapporti.stream().anyMatch(x -> !x.contoCorrente()));
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordine, modello, () -> {
                for (Rapporto x : r.rapporti) modello.addRow(Riga(x, conExchange));
            });
        } finally {
            riempimento = false;
        }
        //la prima volta si parte da un rapporto a cui manca qualcosa
        if (DiChiave(scelto) == null) {
            scelto = r.rapporti.stream().filter(x -> !DaFare(x, conExchange).isEmpty()).findFirst().orElse(r.rapporti.get(0)).chiave;
        }
        ColonneElenco();
        AltezzaElenco();
        ApplicaFiltri();
    }

    private void AggiornaScollegati() {
        int n = Principale_ISEE.DatiScollegati().size();
        scollegati.setVisible(n > 0);
        scollegati.setText("Dati senza rapporto (" + n + ")");
    }

    /** L'elenco è alto quanto le sue righe, ma lascia sempre posto alle monete: oltre, scorre. */
    private void AltezzaElenco() {
        int alta = elenco.getRowHeight(), ciStanno = getHeight() <= 0 ? 6 : Math.max(4, Math.min(12, (getHeight() - 330) / (alta * 3 / 2)));
        int alte = ALTEZZA_INTESTAZIONE + Math.max(1, Math.min(ciStanno, modello.getRowCount())) * alta + 3;
        if (scorriElenco.isPreferredSizeSet() && scorriElenco.getPreferredSize().height == alte) return;
        scorriElenco.setPreferredSize(new Dimension(100, alte));
        scorriElenco.setMinimumSize(new Dimension(100, ALTEZZA_INTESTAZIONE + 2 * alta));
        SwingUtilities.invokeLater(this::revalidate);
    }

    /** Applica i filtri per colonna e <i>Solo da completare</i>, poi rimette il rapporto scelto, o il primo. */
    private void ApplicaFiltri() {
        riempimento = true;
        try {
            Map<Integer, javax.swing.RowFilter<DefaultTableModel, Integer>> filtri = Tabelle.tableFilters.computeIfAbsent(elenco, k -> new HashMap<>());
            if (soloDaCompletare.isSelected()) {
                filtri.put(-1, new javax.swing.RowFilter<>() {
                    @Override
                    public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> riga) {
                        Rapporto x = DiRiga(riga.getIdentifier());
                        return x != null && !DaFare(x, conExchange).isEmpty();
                    }
                });
            } else filtri.remove(-1);
            if (popup == null && Finestra() != null) popup = new Tabelle_PopupSelezioneMultipla(Finestra());
            GUI_CoperturaRapporti.Filtra(elenco, null, popup);
            elenco.clearSelection();
            for (int i = 0; i < elenco.getRowCount(); i++) {
                if (modello.getValueAt(elenco.convertRowIndexToModel(i), CHIAVE).equals(scelto)) elenco.setRowSelectionInterval(i, i);
            }
            if (elenco.getSelectedRow() < 0 && elenco.getRowCount() > 0) elenco.setRowSelectionInterval(0, 0);
            if (elenco.getSelectedRow() >= 0) elenco.scrollRectToVisible(elenco.getCellRect(elenco.getSelectedRow(), 0, true));
        } finally {
            riempimento = false;
        }
        AdattaScorrimento(elenco, scorriElenco, ALTEZZA_INTESTAZIONE);
        RicordaScelto();
        MostraScelto();
    }

    private void RicordaScelto() {
        Rapporto r = Scelto();
        if (r != null) scelto = r.chiave;
    }

    // ------------------------------------------------------------------------------------------------ rapporto scelto

    private void MostraScelto() {
        Rapporto r = Scelto();
        titoloMonete.setText(r == null ? " " : Calcoli_ISEE.nome(r));
        notaMonete.setText(r == null ? "" : NotaMonete(r));
        Metti(monete, r == null ? List.of() : Monete(r));
        Metti(dentroScelto, 8, r == null ? NessunoScelto() : CheCosE(r));
        schedaSapere.setVisible(r != null);
        if (r != null) Metti(dentroSapere, 8, List.of(GUI_Dashboard.TestoACapo(DaSapere(r, conExchange, RapportiISEE.Leggi().get(r.chiave)))));
        Metti(dentroProspetto, 8, CheProspetto());
        revalidate();
        repaint();
        //di un rapporto si guarda per primo che cosa gli manca
        if (colonnaDestra != null) SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    private List<JComponent> NessunoScelto() {
        JTextArea aiuto = GUI_Dashboard.TestoACapo(elenco.getRowCount() == 0 ? "Con i filtri scelti non resta nessun rapporto." : "Seleziona un rapporto per vedere che cosa gli manca.");
        aiuto.setForeground(MascheraUI.ColoreSecondario());
        return List.of(Titolo("Nessun rapporto selezionato"), aiuto);
    }

    private List<JComponent> CheCosE(Rapporto r) {
        List<Manca> da = DaFare(r, conExchange);
        List<JComponent> l = new ArrayList<>(List.of(Pillola(Principale_ISEEVista.Stato(r, conExchange)), Titolo(Calcoli_ISEE.nome(r)),
                GUI_Dashboard.TestoACapo(Tipo(r) + ", " + Principale_ISEE.euro(r.valore) + " € al 31/12/" + anno)));
        for (Manca m : da) l.add(Avviso(SezioniUI.Colore.ARANCIO, m.titolo(), m.testo()));
        JPanel numeri = new JPanel(new GridLayout(0, 2, 14, 6));
        numeri.setOpaque(false);
        String identificativo = Identificativo(r, conExchange);
        Dato(numeri, "Identificativo", identificativo.isEmpty() ? "da scrivere" : identificativo);
        Dato(numeri, "Codice operatore", r.operatore);
        Dato(numeri, "Inizio nell'anno", r.dataInizio == null ? "già aperto" : Principale_ISEE.data(r.dataInizio));
        Dato(numeri, "Fine nell'anno", r.dataFine == null ? "ancora aperto" : Principale_ISEE.data(r.dataFine));
        Dato(numeri, "Giacenza media", r.giacenzaMedia == null ? "non calcolata" : Principale_ISEE.euro(r.giacenzaMedia) + " €" + (r.mediaIncompleta ? ", incompleta" : ""));
        if (r.contoCorrente() || r.diCarta()) Dato(numeri, "Saldo al 31/12", Principale_ISEE.euro2(r.valore) + " €");
        else Dato(numeri, "Monete al 31/12", String.valueOf(r.posizioni.size()));
        l.add(numeri);

        Azione prima = da.stream().map(Manca::azione).filter(a -> a != Azione.NESSUNA).findFirst().orElse(null);
        if (prima == Azione.PREZZO || prima == Azione.PREZZI_MEDIA) {
            boolean uno = prima == Azione.PREZZO;
            JButton prezzo = SezioniUI.Bottone(uno ? "Scrivi il prezzo al 31/12" : "Scrivi i prezzi che mancano", "Prezzo", null);
            Primario(prezzo, prezzo.getText(), "Prezzo", uno ? "Scrive un prezzo personalizzato, che vale anche per il quadro W/RW e Giacenze a data" : "Apre l'elenco dei giorni senza prezzo della giacenza media");
            prezzo.addActionListener(e -> {
                if (uno) PrezzoFineAnno();
                else PrezziDellaMedia();
            });
            l.add(prezzo);
        }
        String aiuto = "Identificativo, codice operatore, data di apertura e di chiusura" + (r.diCarta() ? ", saldo al 31/12" : "");
        JButton modifica = SezioniUI.Bottone("Modifica i dati del rapporto", "Modifica", null);
        if (prima == Azione.DATI) Primario(modifica, "Completa i dati del rapporto", "Modifica", aiuto);
        else Secondario(modifica, "Modifica i dati del rapporto", "Modifica", aiuto);
        modifica.addActionListener(e -> ModificaDati());
        l.add(modifica);
        return l;
    }

    private static void Dato(JPanel dove, String nome, String valore) {
        JLabel v = Testuale(new JLabel(" "));
        v.setText(valore);
        v.setToolTipText(Suggerimento(valore));
        dove.add(MascheraUI.Campo(nome, v));
    }

    private List<JComponent> CheProspetto() {
        List<JComponent> l = new ArrayList<>();
        Prospetti p = Prospetti(Dichiarazioni.Elenco(), anno);
        List<String[]> diverse = Principale_ISEE_Prospetto.DifferenzeDallaDefinitiva(Calcolo(), p.presentato());
        if (!diverse.isEmpty()) {
            Striscia s = Avviso(SezioniUI.Colore.ROSSO, "Valori diversi da quelli presentati", diverse.size() == 1 ? "Cambia una voce." : "Cambiano " + diverse.size() + " voci.");
            s.setToolTipText("<html>" + Principale_Dichiarazioni.TestoDifferenze(p.presentato().Descrizione(), p.presentato(), diverse) + "</html>");
            l.add(s);
        }
        l.add(GUI_Dashboard.TestoACapo(TestoProspetto(p, anno)));
        if (p.ultimo() == null) return l;
        Map<String, Dichiarazioni.StatoFile> stato = Dichiarazioni.VerificaIntegrita(p.ultimo());
        for (String f : p.ultimo().File.keySet()) {
            l.add(RigaFile(Principale_ArchivioVista.NomeFile(f), Principale_ArchivioVista.TipoFile(f), stato.get(f),
                    SezioniUI.Leggero("Apri", "Documento", "Apre " + f, () -> Principale_Dichiarazioni.ApriFile(new File(p.ultimo().Cartella, f), Finestra()))));
        }
        JPanel piede = SezioniUI.FilaACapo(2, SezioniUI.Leggero("Vai all'archivio", "ApriLink", "Apre Archivio dichiarazioni, dove si segna il prospetto presentato", () -> apriArchivio.accept(String.valueOf(anno))));
        piede.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        l.add(piede);
        return l;
    }

    // ------------------------------------------------------------------------------------------------ azioni

    /** La finestra dei dialoghi, risolta a ogni chiamata: montata in una scheda, all'inizio non c'è. */
    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    private Download Attesa(String titolo, boolean conBarra) {
        Download d = new Download();
        d.setLocationRelativeTo(Finestra());
        d.Titolo(titolo);
        if (!conBarra) d.NascondiBarra();
        return d;
    }

    /**
     * Calcola i rapporti dell'anno scelto, con la finestra di avanzamento (i prezzi di fine anno che mancano si scaricano). Interrotto, resta
     * quello di prima: un risultato a metà prezzi sembrerebbe solo incompleto.
     *
     * @param conMedia {@code true} per rifare anche la giacenza media giornaliera
     * @return {@code true} se il calcolo (e la media, se chiesta) è arrivato in fondo
     */
    private boolean Ricalcola(boolean conMedia) {
        int quale = anno;
        Download attesa = Attesa("ISEE: calcolo dei rapporti del " + quale, false);
        Risultato[] esito = new Risultato[1];
        attesa.EseguiBloccante(() -> esito[0] = Principale_ISEE.Calcola(quale, attesa));
        Risultato r = esito[0];
        if (r == null) {
            Messaggi.WarningMessage("Calcolo non completato", "Il calcolo è stato interrotto o non è riuscito: "
                    + "la scheda mostra ancora il risultato precedente.", Finestra());
            return false;
        }
        boolean fatto = !conMedia || Media(r);
        Mostra(r, LocalDateTime.now());
        return fatto;
    }

    /**
     * La giacenza media giornaliera dei rapporti 99, in due passi: prima conta (senza rete) le quotazioni che mancano e, se ci vuole più di un
     * minuto, chiede conferma con la stima. Poi le scarica (interrompibile: quello che è arrivato resta in cache) e calcola. Interrotta, il
     * calcolo resta senza media.
     *
     * @return {@code true} se la media è stata calcolata
     */
    private boolean Media(Risultato r) {
        Download preparazione = Attesa("ISEE: media giornaliera del " + r.anno, false);
        Principale_ISEE_Media.Piano[] piano = new Principale_ISEE_Media.Piano[1];
        preparazione.EseguiBloccante(() -> piano[0] = Principale_ISEE_Media.Prepara(r, preparazione));
        if (piano[0] == null || preparazione.FineThread()) return false;
        if (piano[0].secondiStimati() >= 60 && !ConfermaScaricamento(piano[0])) return false;
        Download attesa = Attesa("ISEE: media giornaliera del " + r.anno, true);
        boolean[] fatto = new boolean[1];
        attesa.EseguiBloccante(() -> {
            if (Principale_ISEE_Media.Scarica(piano[0], attesa)) {
                Principale_ISEE_Media.CalcolaMedia(r, attesa);
                fatto[0] = true;
            }
        });
        if (!fatto[0]) {
            Messaggi.WarningMessage("Media non calcolata", "Lo scaricamento dei prezzi è stato interrotto o non è riuscito. "
                    + "I prezzi già arrivati restano: ripetendo il calcolo si riparte da lì.", Finestra());
        }
        return fatto[0];
    }

    private boolean ConfermaScaricamento(Principale_ISEE_Media.Piano piano) {
        AppDialog.DialogResult res = AppDialog.builder(Finestra())
                .windowTitle("Media giornaliera")
                .bodyTitle("Scaricare i prezzi giornalieri?")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message(Principale_ISEE_Media.DescriviPiano(piano))
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("scarica", "Scarica e calcola").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        return res != null && res.isAction("scarica");
    }

    /**
     * Prepara e archivia il prospetto. Prima ricalcola, con la giacenza media se c'era: la scheda non sa se movimenti, prezzi o dati dei
     * rapporti sono cambiati dopo, e i file archiviati devono nascere dai dati di adesso. Interrotto il calcolo, non archivia.
     */
    private void PreparaProspetto() {
        if (!Ricalcola(ConMedia())) return;
        if (Principale_ISEE_Prospetto.Genera(Calcolo(), Finestra()) == null) return;
        MostraScelto();
        //su una finestra bassa il riquadro del prospetto sta sotto il bordo: è lì che si vede il risultato
        SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> schedaProspetto.scrollRectToVisible(new Rectangle(0, 0, 10, schedaProspetto.getHeight()))));
    }

    /** Un prezzo del 31/12 cambia il valore di fine anno: si rifà il calcolo, dalla cache. */
    private void PrezzoFineAnno() {
        Rapporto r = Scelto();
        if (r != null && Principale_ISEE.ScriviPrezzoFineAnno(Calcolo(), r, Finestra())) Ricalcola(ConMedia());
    }

    private void PrezziDellaMedia() {
        GUI_PrezziMancantiISEE d = new GUI_PrezziMancantiISEE(Finestra(), Calcolo());
        d.setVisible(true);
        if (d.modificato) Ricalcola(true);
    }

    /** Modifica i dati del rapporto scelto e ricalcola: una chiusura cambia giorni, media, valore e avvisi. */
    private void ModificaDati() {
        Rapporto r = Scelto();
        if (r == null || !Principale_ISEE.ModificaDati(r, anno, Finestra())) return;
        calcoli.keySet().retainAll(Set.of(anno));
        Ricalcola(ConMedia());
    }

    private void MostraScollegati() {
        JPopupMenu menu = new JPopupMenu();
        for (Map.Entry<String, Calcoli_ISEE.DatiUtente> e : Principale_ISEE.DatiScollegati().entrySet()) {
            JMenuItem voce = new JMenuItem("Elimina: " + Principale_ISEE.DescriviChiave(e.getKey()) + " (" + Principale_ISEE.DescriviDati(e.getValue()) + ")");
            voce.addActionListener(a -> {
                if (Principale_ISEE.EliminaDatiScollegati(e.getKey(), e.getValue(), Finestra())) AggiornaScollegati();
            });
            menu.add(voce);
        }
        if (menu.getComponentCount() > 0) menu.show(scollegati, 0, scollegati.getHeight());
    }

    // ------------------------------------------------------------------------------------------------ prova

    /** Per i test e le prove: la tabella dei rapporti. */
    JTable Elenco() {
        return elenco;
    }

    /** Per i test e le prove: la tabella delle monete del rapporto scelto. */
    JTable TabellaMonete() {
        return monete;
    }

    /** Per i test e le prove: i pulsanti delle DSU, dalla più vecchia. */
    List<JToggleButton> PulsantiDegliAnni() {
        return List.of(scelteAnno);
    }

    /** Per i test e le prove: accende o spegne <i>Solo da completare</i>. */
    void SoloDaCompletare(boolean si) {
        if (soloDaCompletare.isSelected() != si) soloDaCompletare.doClick(0);
    }

    /** Per i test e le prove: seleziona un rapporto dalla sua chiave. */
    void ScegliRapporto(String chiave) {
        for (int i = 0; i < elenco.getRowCount(); i++) {
            if (modello.getValueAt(elenco.convertRowIndexToModel(i), CHIAVE).equals(chiave)) elenco.setRowSelectionInterval(i, i);
        }
    }

    /** Per i test e le prove: l'ultimo calcolo dell'anno scelto, {@code null} se non c'è. */
    Risultato UltimoCalcolo() {
        return Calcolo();
    }
}
