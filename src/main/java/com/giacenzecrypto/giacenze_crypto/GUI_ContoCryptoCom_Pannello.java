package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Gruppo;
import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Mese;
import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Quale;
import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Riga;
import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Tipo;
import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Voce;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * Le pagine <i>Carta Crypto.com</i> e <i>Fiat Wallet Crypto.com</i>, scritte a mano (26/12/2026): lo stesso pannello per i due conti. In alto il conto del
 * periodo come una somma, a sinistra i movimenti o i loro gruppi, a destra l'andamento con la giacenza media e quello che si è scelto. Numeri e regole sono in
 * {@link ContoCryptoCom}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>Il periodo è quello di {@code Principale}, in comune con l'altra pagina e con <i>Transazioni</i>: chi lo cambia passa da {@link Azioni#Periodo}.</li>
 * <li>Riquadri, viste e ricerca nascondono righe, <b>mai</b> cambiano saldi, giacenza media o rapporto PDF.</li>
 * <li>Movimento e gruppo scelti si ritrovano per chiave e per nome, mai per indice di riga.</li>
 * </ul>
 */
final class GUI_ContoCryptoCom_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Quello che la pagina chiede alla finestra principale. */
    interface Azioni {
        /** @return {@code null} finché il periodo non è stato letto */
        Principale_Periodo Periodo();

        void Periodo(Principale_Periodo p);

        /** Il comando del periodo per questa pagina. */
        JComponent ComandoPeriodo(Supplier<java.util.Collection<String>> date);

        /** Giacenza iniziale e modo della media vanno salvati, e i calcoli che li usano rifatti. */
        void ContoCambiato();

        /** L'utente ha detto se un tipo di movimento entra o esce. */
        void TipiCambiati();

        /** Apre l'altra pagina su una sua riga. */
        void Vedi(Quale quale, Riga riga);

        void Apri(Principale_Menu.Voce pagina);

        void Menu(JTable tabella, MouseEvent evento);
    }

    enum Vista {
        MOVIMENTI("Movimenti"), ESERCENTE("Per esercente"), CATEGORIA("Per categoria"), MESE("Per mese");

        final String nome;

        Vista(String nome) {
            this.nome = nome;
        }
    }

    private static final int DATA = 0, NOME = 1, CATEGORIA = 2, IMPORTO = 3, SALDO = 4, CHIAVE = 5;
    private static final int G_NOME = 0, G_CATEGORIA = 1, G_QUANTI = 2, G_TOTALE = 3, G_QUOTA = 4, G_MEDIA = 5, G_ULTIMA = 6;
    private static final int M_MESE = 0, M_QUANTI = 1, M_ENTRATE = 2, M_USCITE = 3, M_SALDO = 4;
    private static final int ALTEZZA_INTESTAZIONE = 30;
    private static final String VUOTO = "vuoto", DATI = "dati", INIZIO = "inizio";

    private final transient ContoCryptoCom conto, altro;
    private final transient Azioni azioni;
    private final boolean carta;

    private final JLabel sotto = MascheraUI.EtichettaPiccola(" ");
    private final transient Striscia negativo, sconosciuti, senzaEuro, azzerata;
    private final JButton vediMancante = SezioniUI.Bottone("Vedi la ricarica", "Catena", null), mostraSconosciuti = SezioniUI.Bottone("Mostrali", "Occhio", null),
            mostraSenzaEuro = SezioniUI.Bottone("Mostrali", "Occhio", null);
    private final JPanel posta = Bordo(0, 0);
    private final Vista[] viste;
    private final JToggleButton[] pulsantiViste;
    private final JLabel nota = Testuale(MascheraUI.EtichettaPiccola(" "));
    private final JTextField cerca = new JTextField(17);
    private JPanel barra;
    private final CardLayout carteCentro = new CardLayout(), carteSinistra = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro), aSinistra = new JPanel(carteSinistra), sinistra = Bordo(0, 12);
    private final JLabel titoloVuoto = Grande(" ", 2f);
    private final JTextArea testoVuoto = GUI_Dashboard.TestoACapo("");
    private final JButton tutti = SezioniUI.Bottone("Mostra tutti i movimenti", "Annulla", null);

    private final DefaultTableModel modello, modelloGruppi, modelloMesi;
    private final JTable movimenti, gruppi, mesi;
    //Un sorter solo per tutta la vita di ogni tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final transient TableRowSorter<DefaultTableModel> ordine, ordineGruppi, ordineMesi;
    private final JScrollPane scorriMovimenti, scorriGruppi, scorriMesi;
    private final JLabel titoloMovimenti = Testuale(Grande(" ", 1f)), notaMovimenti = MascheraUI.EtichettaPiccola(" ");
    private JPanel testaMovimenti;
    /** La tabella dei gruppi o dei mesi. Nella vista dei movimenti sparisce del tutto, o resterebbe il suo spazio. */
    private final JPanel sopra = new JPanel(new Pila(0));
    private Tabelle_PopupSelezioneMultipla popup;

    private final JPanel dentroConto = Bordo(0, 0), dentroScelto = Bordo(0, 0), dentroDove = Bordo(0, 0), dentroAnni = Bordo(0, 0);
    private final JPanel schedaAnni = MascheraUI.Scheda("Negli altri anni", dentroAnni, null);
    private final JLabel titoloConto = MascheraUI.EtichettaPiccola(" ");
    private JScrollPane colonnaDestra;

    private transient ContoCryptoCom.Periodo periodo;
    /** Le righe dei tre modelli, nello stesso ordine. */
    private transient List<Riga> righe = List.of();
    private transient List<Gruppo> righeGruppi = List.of();
    private transient List<Mese> righeMesi = List.of();
    private transient Riga mancante;
    private transient Map<String, String> scelteCategorie = Map.of();
    private transient Principale_CarteCategorie.Regole regole = Principale_CarteCategorie.Regole.VUOTE;
    private transient Voce voce;
    /** I movimenti di uno dei due tipi che non si possono contare, {@code null} per tutti. */
    private transient Tipo soloTipo;
    private Vista vista = Vista.MOVIMENTI;
    private String scelto, gruppoScelto;
    /** A destra c'è il gruppo e non un suo movimento. */
    private boolean mostraGruppo;
    private boolean riempimento;

    GUI_ContoCryptoCom_Pannello(ContoCryptoCom conto, ContoCryptoCom altro, Azioni azioni) {
        this.conto = conto;
        this.altro = altro;
        this.azioni = azioni;
        carta = conto.quale == Quale.CARTA;
        modello = Modello(Set.of(IMPORTO, SALDO), Set.of(), "Data", carta ? "Esercente o causale" : "Che cos'è", carta ? "Categoria" : "Come lo chiama Crypto.com", "Importo", "Saldo dopo", "Chiave");
        modelloGruppi = Modello(Set.of(G_TOTALE, G_MEDIA), Set.of(G_QUANTI, G_QUOTA), "Nome", "Categoria", "Movimenti", "Totale", "Sulle uscite", "In media", "L'ultimo il");
        modelloMesi = Modello(Set.of(M_ENTRATE, M_USCITE, M_SALDO), Set.of(M_QUANTI), "Mese", "Movimenti", "Entrate", "Uscite", "Saldo a fine mese");
        movimenti = new JTable(modello);
        gruppi = new JTable(modelloGruppi);
        mesi = new JTable(modelloMesi);
        ordine = new TableRowSorter<>(modello);
        ordineGruppi = new TableRowSorter<>(modelloGruppi);
        ordineMesi = new TableRowSorter<>(modelloMesi);
        scorriMovimenti = new JScrollPane(movimenti);
        scorriGruppi = new JScrollPane(gruppi);
        scorriMesi = new JScrollPane(mesi);
        viste = carta ? Vista.values() : new Vista[] {Vista.MOVIMENTI, Vista.MESE};
        pulsantiViste = java.util.Arrays.stream(viste).map(v -> new JToggleButton(v.nome, v == Vista.MOVIMENTI)).toArray(JToggleButton[]::new);

        negativo = new Striscia(Colore.ROSSO, vediMancante);
        Mostrali(mostraSconosciuti, Tipo.SCONOSCIUTO);
        Mostrali(mostraSenzaEuro, Tipo.SENZA_EURO);
        sconosciuti = new Striscia(Colore.ARANCIO, mostraSconosciuti);
        senzaEuro = new Striscia(Colore.ARANCIO, mostraSenzaEuro);
        JButton capito = SezioniUI.Bottone("Ho capito", "Conferma", "Toglie questo avviso");
        azzerata = new Striscia(Colore.BLU, capito);
        capito.addActionListener(e -> {
            conto.azzerata = null;
            Aggiorna();
        });
        vediMancante.addActionListener(e -> {
            if (mancante != null) azioni.Vedi(Quale.FIAT, mancante);
        });

        PreparaTabelle();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = new JPanel(new Pila(10)) {
            private static final long serialVersionUID = 1L;

            /** I testi che vanno a capo chiedono la larghezza che hanno: senza questo una finestra ristretta non stringerebbe la pagina. */
            @Override
            public Dimension getMinimumSize() {
                return new Dimension(300, getPreferredSize().height);
            }
        };
        alto.setOpaque(false);
        for (JComponent x : new JComponent[] {Testata(), negativo, sconosciuti, senzaEuro, azzerata, posta, Barra()}) alto.add(x);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        ComponentAdapter misure = new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                Larghezze();
                AltezzaElenco();
            }
        };
        addComponentListener(misure);
        sinistra.addComponentListener(misure);
        //mentre un'altra pagina è davanti non serve ricalcolare: lo si fa quando torna visibile
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) Ricarica();
        });
        //Il pannello nasce dopo initComponents: le icone nere vanno adattate al tema qui
        Icone.AdattaIconeAlTema(this);
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private static DefaultTableModel Modello(Set<Integer> importi, Set<Integer> interi, String... colonne) {
        return new DefaultTableModel(colonne, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return importi.contains(c) ? BigDecimal.class : interi.contains(c) ? Integer.class : Object.class;
            }
        };
    }

    /** Il pulsante di un avviso mostra solo quelle righe, e poi di nuovo tutte: non c'è un riquadro acceso che dica di questo filtro. */
    private void Mostrali(JButton b, Tipo tipo) {
        b.addActionListener(e -> {
            if (soloTipo == tipo) {
                soloTipo = null;
                Aggiorna();
                return;
            }
            Riga r = Ultima(x -> x.tipo() == tipo);
            if (r == null) return;
            soloTipo = tipo;
            voce = null;
            Mostra(r);
        });
    }

    private void TestoMostrali(JButton b, Tipo tipo) {
        b.setText(soloTipo == tipo ? "Mostra tutti" : "Mostrali");
        b.setToolTipText(soloTipo == tipo ? "Rimette tutti i movimenti del periodo" : null);
    }

    private JPanel Testata() {
        JPanel riga = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        riga.setOpaque(false);
        riga.add(Grande(conto.quale.nome, 6f));
        riga.add(javax.swing.Box.createHorizontalStrut(20));
        riga.add(azioni.ComandoPeriodo(() -> conto.righe.values().stream().map(x -> x.split(",", 2)[0]).toList()));
        JButton carica = SezioniUI.Bottone("Carica un CSV", "Upload", null), pdf = SezioniUI.Bottone("Rapporto PDF", "PDF", null), guida = SezioniUI.Bottone("Guida", "Libro", null);
        carica.addActionListener(e -> CaricaCsvCryptoCom.ScegliECarica(this, conto.quale));
        pdf.addActionListener(e -> Rapporto());
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.CARTA_FIAT_WALLET, carta ? "carta" : "fiat-wallet"));
        sotto.setMinimumSize(new Dimension(150, sotto.getPreferredSize().height));
        JPanel t = Bordo(12, 0), titoli = Bordo(0, 2);
        titoli.add(new DueEstremi(riga, Fila(6, Piatto(carica, "Carica un CSV", "Aggiunge le righe di uno o più file esportati dall'app. Quelle già presenti non si duplicano"),
                Piatto(pdf, "Rapporto PDF", "Il conto del periodo con tutti i suoi movimenti, qualunque filtro ci sia"), Piatto(guida, "Guida", "Apre il manuale di queste due pagine"))), BorderLayout.NORTH);
        titoli.add(sotto, BorderLayout.CENTER);
        t.add(titoli, BorderLayout.CENTER);
        return t;
    }

    private JPanel Barra() {
        cerca.putClientProperty("JTextField.placeholderText", carta ? "Cerca un esercente" : "Cerca un movimento");
        cerca.putClientProperty("JTextField.showClearButton", true);
        cerca.setPreferredSize(new Dimension(cerca.getPreferredSize().width + 20, 30));
        cerca.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                Cerca();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                Cerca();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                Cerca();
            }
        });
        JPanel s = SezioniUI.Fila(FlowLayout.LEFT, 0, Selettore(pulsantiViste, i -> {
            vista = viste[i];
            gruppoScelto = null;
            mostraGruppo = vista != Vista.MOVIMENTI;
            Aggiorna();
        }), javax.swing.Box.createHorizontalStrut(10), nota);
        barra = new DueEstremi(s, Fila(0, cerca));
        return barra;
    }

    private JPanel Centro() {
        JPanel vuoto = new JPanel(new GridBagLayout());
        vuoto.setOpaque(false);
        testoVuoto.setForeground(MascheraUI.ColoreSecondario());
        tutti.addActionListener(e -> {
            voce = null;
            vista = Vista.MOVIMENTI;
            pulsantiViste[0].setSelected(true);
            Aggiorna();
        });
        JPanel testi = MascheraUI.Colonna(8, titoloVuoto, testoVuoto, SezioniUI.Fila(FlowLayout.LEFT, 0, tutti));
        testi.setPreferredSize(new Dimension(520, 120));
        vuoto.add(testi);
        //un testo che va a capo, prima di avere una larghezza, chiede un'altezza enorme: senza questo la pagina scorrerebbe
        vuoto.setMinimumSize(new Dimension(200, 120));

        testaMovimenti = SezioniUI.Fila(FlowLayout.LEFT, 0, titoloMovimenti, javax.swing.Box.createHorizontalStrut(10), notaMovimenti);
        JPanel giu = Bordo(0, 6);
        giu.add(testaMovimenti, BorderLayout.NORTH);
        giu.add(scorriMovimenti, BorderLayout.CENTER);
        giu.setMinimumSize(new Dimension(200, 110));
        sopra.setOpaque(false);
        sopra.add(scorriGruppi);
        sopra.add(scorriMesi);
        sinistra.add(sopra, BorderLayout.NORTH);
        sinistra.add(giu, BorderLayout.CENTER);

        titoloConto.setFont(titoloConto.getFont().deriveFont(java.awt.Font.BOLD));
        JPanel uno = Bordo(0, 8);
        uno.add(titoloConto, BorderLayout.NORTH);
        uno.add(dentroConto, BorderLayout.CENTER);
        colonnaDestra = ColonnaDestra(this, Riquadro(uno, 10), Riquadro(dentroScelto, 12), schedaAnni, MascheraUI.Scheda("Dove va questo saldo", dentroDove, null));
        //senza movimenti da mostrare il conto a destra resta: saldi e giacenza media non dipendono dai filtri
        aSinistra.setOpaque(false);
        aSinistra.add(sinistra, DATI);
        aSinistra.add(vuoto, VUOTO);
        JPanel pieno = Bordo(14, 0);
        pieno.add(aSinistra, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        centro.setOpaque(false);
        centro.add(pieno, DATI);
        centro.add(SenzaRighe(), INIZIO);
        return centro;
    }

    private JPanel SenzaRighe() {
        JButton c = SezioniUI.Bottone("Carica un CSV", "Upload", null), come = SezioniUI.Bottone("Come si esporta il file", "Libro", "Apre il manuale con le schermate dell'app");
        Primario(c, "Carica un CSV", "Upload", null);
        c.setPreferredSize(Largo(c, 190, 38));
        c.addActionListener(e -> CaricaCsvCryptoCom.ScegliECarica(this, conto.quale));
        come.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.EXPORT_IMPORT_CSV, "cryptocom-app"));
        come.setPreferredSize(new Dimension(come.getPreferredSize().width, 38));
        JPanel p = Bordo(0, 0);
        p.add(Riquadro(MascheraUI.Colonna(10, Grande("Qui non c'è ancora nessuna riga", 3f), GUI_Dashboard.TestoACapo("Le righe arrivano dal file " + conto.quale.di + ", che si esporta dall'app Crypto.com."),
                GUI_Dashboard.TestoACapo("Puoi caricare più file insieme.\nLe righe che ci sono già non si duplicano, e se scegli per sbaglio il file delle cripto il programma lo dice."),
                SezioniUI.Fila(FlowLayout.LEFT, 0, c, javax.swing.Box.createHorizontalStrut(8), come)), 20), BorderLayout.NORTH);
        p.setMinimumSize(new Dimension(200, 110));
        return p;
    }

    // ------------------------------------------------------------------------------------------------ tabelle

    /** Un importo con il segno: le entrate in verde, le uscite nel colore del testo. Con duecento spese il rosso non direbbe niente. */
    private static class Importo extends Cella {
        private final boolean conPiu;

        Importo(boolean conPiu) {
            super(Colonne.EURO);
            this.conPiu = conPiu;
        }

        @Override
        String Testo(JTable t, Object valore, int r) {
            return !(valore instanceof BigDecimal b) ? "" : (conPiu && b.signum() > 0 ? "+" : "") + SezioniUI.ConSimbolo(b);
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
            Component c = super.getTableCellRendererComponent(t, valore, scelta, fuoco, riga, colonna);
            if (!scelta && valore instanceof BigDecimal b) {
                c.setForeground(conPiu && b.signum() > 0 ? Principale_GiacenzeaData_Maschera.Verde() : !conPiu && b.signum() < 0 ? Principale_GiacenzeaData_Maschera.Rosso() : UIManager.getColor("Label.foreground"));
            }
            return c;
        }
    }

    private static final class Numero extends Cella {
        private final String dopo;

        Numero(String dopo) {
            super(Colonne.QUANTITA);
            this.dopo = dopo;
        }

        @Override
        String Testo(JTable t, Object valore, int r) {
            return valore == null ? "" : FormatoNumeri.Formatta(valore.toString(), FormatoNumeri.Tipo.QUANTITA) + dopo;
        }
    }

    private void Prepara(JTable t, String nome, TableRowSorter<DefaultTableModel> sorter, JScrollPane scorri, String... aiuti) {
        t.setName(conto.quale + "_" + nome);
        t.setRowSorter(sorter);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Set<Integer> tutte = new LinkedHashSet<>();
        for (int i = 0; i < t.getModel().getColumnCount(); i++) tutte.add(i);
        //i totali stanno nei riquadri: la somma dei saldi non vuol dire niente
        t.putClientProperty("ColonneSenzaSomma", tutte);
        Tabelle.Tabelle_InizializzaHeader(t);
        Tabelle.ColoraTabellaSemplice(t);
        PreparaElenco(t, ALTEZZA_INTESTAZIONE);
        for (int i : tutte) ColonnaDi(t, i).setCellRenderer(new Cella(Colonne.TESTO));
        SegueLarghezza(t, scorri, ALTEZZA_INTESTAZIONE);
        Tabelle.TooltipHeaderColonne(t, aiuti);
        t.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                azioni.Menu(t, e);
            }
        });
    }

    private void PreparaTabelle() {
        Prepara(movimenti, "Movimenti", ordine, scorriMovimenti, "L'ora del file di Crypto.com, che è quella di Greenwich", carta ? "Dove hai speso, o che cosa è successo sulla carta" : "Il nome che gli dà il programma",
                carta ? "La stessa di Tutte le carte. Si cambia dalla scheda a destra" : "La descrizione del file", "Con il segno: le uscite sono negative", "Il saldo subito dopo questo movimento", null);
        ColonnaDi(movimenti, DATA).setCellRenderer(new Cella(Colonne.TESTO) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                String s = String.valueOf(valore);
                return FunzioniDate.DataItaliana(s.length() > 16 ? s.substring(0, 16) : s);
            }

            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                return FunzioniDate.DataItaliana(String.valueOf(valore));
            }
        });
        ColonnaDi(movimenti, IMPORTO).setCellRenderer(new Importo(true) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return valore == null ? righe.get(r).quanto() + " ?" : super.Testo(t, valore, r);
            }

            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                return valore == null ? "Non è contato nel saldo" : testo;
            }
        });
        ColonnaDi(movimenti, SALDO).setCellRenderer(new Importo(false));
        if (!carta) {
            ColonnaPastiglie pastiglia = new ColonnaPastiglie() {
                @Override
                StatoAnno Stato(JTable t, int r) {
                    return new StatoAnno(righe.get(r).Nome(), Colore.ARANCIO, "");
                }
            };
            Cella testo = new Cella(Colonne.TESTO);
            ColonnaDi(movimenti, NOME).setCellRenderer((t, v, s, f, r, c) -> (righe.get(t.convertRowIndexToModel(r)).tipo().Contato() ? testo : pastiglia).getTableCellRendererComponent(t, v, s, f, r, c));
        }
        Prepara(gruppi, "Gruppi", ordineGruppi, scorriGruppi, null, "La categoria dell'ultima spesa", "Quanti movimenti, rimborsi compresi", "Con il segno: un rimborso riduce la spesa del suo esercente", "La sua parte su tutte le uscite dell'elenco",
                "Il totale diviso per i movimenti", null);
        ColonnaDi(gruppi, G_QUANTI).setCellRenderer(new Numero(""));
        ColonnaDi(gruppi, G_QUOTA).setCellRenderer(new Numero("%"));
        ColonnaDi(gruppi, G_TOTALE).setCellRenderer(new Importo(true));
        ColonnaDi(gruppi, G_MEDIA).setCellRenderer(new Importo(true));
        Prepara(mesi, "Mesi", ordineMesi, scorriMesi, "Anche i mesi senza movimenti", null, null, null, "Il saldo dell'ultimo giorno, con tutti i movimenti");
        ColonnaDi(mesi, M_MESE).setCellRenderer(new Cella(Colonne.TESTO) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return NomeMese(righeMesi.get(r));
            }
        });
        ColonnaDi(mesi, M_QUANTI).setCellRenderer(new Numero(""));
        ColonnaDi(mesi, M_ENTRATE).setCellRenderer(new Importo(true));
        ColonnaDi(mesi, M_USCITE).setCellRenderer(new Importo(true));
        ColonnaDi(mesi, M_SALDO).setCellRenderer(new Importo(false));
        Nascondi(movimenti, CHIAVE);
        Larghezze();
        movimenti.getSelectionModel().addListSelectionListener(e -> {
            Riga r = Scelta();
            if (e.getValueIsAdjusting() || riempimento || r == null || r.chiave().equals(scelto) && !mostraGruppo) return;
            scelto = r.chiave();
            mostraGruppo = false;
            MostraScelto();
        });
        for (JTable t : new JTable[] {gruppi, mesi}) {
            t.getSelectionModel().addListSelectionListener(e -> {
                String g = GruppoInTabella();
                if (e.getValueIsAdjusting() || riempimento || g == null || g.equals(gruppoScelto)) return;
                gruppoScelto = g;
                mostraGruppo = true;
                scelto = null;
                RiempiMovimenti();
                MostraScelto();
            });
            //un clic sul gruppo già scelto torna da un suo movimento al gruppo
            t.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (mostraGruppo || t.rowAtPoint(e.getPoint()) < 0 || t.rowAtPoint(e.getPoint()) != t.getSelectedRow()) return;
                    mostraGruppo = true;
                    MostraScelto();
                }
            });
        }
        ordine.addRowSorterListener(e -> {
            if (!riempimento) Nota();
        });
    }

    private static String NomeMese(Mese m) {
        String n = Principale_Periodo.NomeMese(m.mese().getMonthValue());
        return n.substring(0, 1).toUpperCase() + n.substring(1) + " " + m.mese().getYear();
    }

    /** Su una finestra stretta spariscono prima le colonne che si leggono anche a destra. */
    private void Larghezze() {
        int w = getWidth();
        boolean stretta = w > 0 && w < 1000, minima = w > 0 && w < 860;
        Colonna(movimenti, DATA, "Data", 118, 130, null);
        Colonna(movimenti, NOME, carta ? "Esercente o causale" : "Che cos'è", 120, 240, null);
        Colonna(movimenti, CATEGORIA, carta ? "Categoria" : "Come lo chiama Crypto.com", 120, 210, null);
        Colonna(movimenti, IMPORTO, "Importo", 92, 110, null);
        Colonna(movimenti, SALDO, "Saldo dopo", 92, 110, null);
        if (stretta) Nascondi(movimenti, CATEGORIA);
        AdattaScorrimento(movimenti, scorriMovimenti, ALTEZZA_INTESTAZIONE);
        Colonna(gruppi, G_NOME, vista == Vista.CATEGORIA ? "Categoria" : "Esercente", 130, 220, null);
        Colonna(gruppi, G_CATEGORIA, "Categoria", 110, 200, null);
        Colonna(gruppi, G_QUANTI, "Movimenti", 78, 84, null);
        Colonna(gruppi, G_TOTALE, "Totale", 92, 105, null);
        Colonna(gruppi, G_QUOTA, "Sulle uscite", 84, 90, null);
        Colonna(gruppi, G_MEDIA, "In media", 84, 95, null);
        Colonna(gruppi, G_ULTIMA, "L'ultimo il", 86, 95, null);
        if (vista == Vista.CATEGORIA || stretta) Nascondi(gruppi, G_CATEGORIA);
        if (stretta) Nascondi(gruppi, G_MEDIA);
        if (minima) Nascondi(gruppi, G_QUOTA);
        AdattaScorrimento(gruppi, scorriGruppi, ALTEZZA_INTESTAZIONE);
        Colonna(mesi, M_MESE, "Mese", 120, 200, null);
        Colonna(mesi, M_QUANTI, "Movimenti", 78, 100, null);
        Colonna(mesi, M_ENTRATE, "Entrate", 92, 130, null);
        Colonna(mesi, M_USCITE, "Uscite", 92, 130, null);
        Colonna(mesi, M_SALDO, "Saldo a fine mese", 122, 140, null);
        if (minima) Nascondi(mesi, M_QUANTI);
        AdattaScorrimento(mesi, scorriMesi, ALTEZZA_INTESTAZIONE);
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Dopo che righe, periodo, giacenza iniziale o tipi sono cambiati. */
    void Ricarica() {
        if (isShowing()) Aggiorna();
    }

    /** Porta a vista una riga, cambiando periodo e filtri se la nasconderebbero. */
    void Mostra(Riga r) {
        if (voce != null && !voce.tipi.contains(r.tipo())) voce = null;
        if (soloTipo != null && soloTipo != r.tipo()) soloTipo = null;
        riempimento = true;
        try {
            cerca.setText("");
        } finally {
            riempimento = false;
        }
        vista = Vista.MOVIMENTI;
        pulsantiViste[0].setSelected(true);
        gruppoScelto = null;
        mostraGruppo = false;
        scelto = r.chiave();
        Principale_Periodo p = azioni.Periodo();
        if (p == null || r.Data().isBefore(p.dal()) || r.Data().isAfter(p.al())) azioni.Periodo(Principale_Periodo.Anno(r.Data().getYear()));
        Aggiorna();
    }

    private Riga Ultima(Predicate<Riga> quali) {
        Principale_Periodo p = azioni.Periodo();
        Riga dentro = null, fuori = null;
        for (Riga r : conto.Righe()) {
            if (!quali.test(r)) continue;
            fuori = r;
            if (p != null && !r.Data().isBefore(p.dal()) && !r.Data().isAfter(p.al())) dentro = r;
        }
        return dentro != null ? dentro : fuori;
    }

    private String Categoria(Riga r) {
        return !carta ? r.causale() : r.voce() == null ? r.tipo().nome : Principale_CarteCategorie.Categoria(r.voce(), scelteCategorie, regole);
    }

    private boolean Passa(Riga r) {
        if (soloTipo != null) return r.tipo() == soloTipo;
        if (voce != null) return voce.tipi.contains(r.tipo());
        //un esercente ce l'hanno solo spese e rimborsi
        return vista != Vista.ESERCENTE || r.tipo() == Tipo.SPESA || r.tipo() == Tipo.RIMBORSO;
    }

    private void Aggiorna() {
        Principale_Periodo p = azioni.Periodo();
        if (p == null) return;
        if (carta) {
            regole = Principale_CarteCategorie.Carica();
            scelteCategorie = Principale_CarteCategorie.LeggiScelte();
        }
        periodo = conto.Del(p.dal(), p.al());
        boolean pieno = !conto.Righe().isEmpty();
        List<Riga> tutte = conto.Righe();
        sotto.setText((carta ? "La prepagata in euro che ricarichi dal Fiat Wallet." : "Il conto in euro dell'app, quello con l'IBAN.")
                + (pieno ? " Righe dal " + Giorno(tutte.get(0).Giorno()) + " al " + Giorno(tutte.get(tutte.size() - 1).Giorno()) + "." : ""));
        sotto.setToolTipText(sotto.getText());
        posta.setVisible(pieno);
        barra.setVisible(pieno);
        //nessun riquadro acceso dice che c'è questo filtro: in un periodo dove non trova niente si toglie da solo
        if (soloTipo != null && periodo.righe().stream().noneMatch(this::Passa)) soloTipo = null;
        Avvisi();
        if (pieno) {
            Conto();
            List<Riga> scelte = periodo.righe().stream().filter(this::Passa).toList();
            righeGruppi = vista == Vista.ESERCENTE ? ContoCryptoCom.Gruppi(scelte, Riga::Esercente, this::Categoria) : vista == Vista.CATEGORIA ? ContoCryptoCom.Gruppi(scelte, this::Categoria, x -> "") : List.of();
            righeMesi = vista == Vista.MESE ? conto.Mesi(p.dal(), p.al(), this::Passa) : List.of();
            if (scelte.isEmpty() && righeMesi.isEmpty()) Vuoto();
            carteSinistra.show(aSinistra, scelte.isEmpty() && righeMesi.isEmpty() ? VUOTO : DATI);
            carteCentro.show(centro, DATI);
            SchedaConto();
            Dove();
            RiempiGruppi();
            RiempiMovimenti();
            MostraScelto();
        } else {
            carteCentro.show(centro, INIZIO);
        }
        Icone.AdattaIconeAlTema(this);
        revalidate();
        repaint();
    }

    private void Vuoto() {
        boolean filtro = voce != null || vista == Vista.ESERCENTE;
        titoloVuoto.setText(filtro && !periodo.righe().isEmpty() ? "Nessun movimento di questo tipo" : "Nessun movimento in questo periodo");
        testoVuoto.setText(filtro && !periodo.righe().isEmpty() ? "Nel periodo ce ne sono altri." : "Le righe caricate vanno dal " + Giorno(conto.Righe().get(0).Giorno()) + " al " + Giorno(conto.Righe().get(conto.Righe().size() - 1).Giorno()) + ".");
        tutti.setVisible(filtro && !periodo.righe().isEmpty());
    }

    private void Avvisi() {
        LocalDate sottoZero = conto.SottoZeroDal(periodo.dal(), periodo.al());
        mancante = !carta || sottoZero == null ? null : ContoCryptoCom.RicaricaMancante(conto, altro, sottoZero);
        negativo.Mostra(sottoZero == null ? "" : "Il saldo va sotto zero dal " + Giorno(sottoZero.toString()), mancante != null
                ? "Di solito mancano dei movimenti.\nNel Fiat Wallet c'è una ricarica di " + mancante.quanto() + " del " + Giorno(mancante.Giorno()) + " che qui non c'è."
                : "Di solito mancano dei movimenti, oppure c'era già qualcosa prima della prima riga.");
        vediMancante.setVisible(mancante != null);
        long n = conto.Righe().stream().filter(r -> r.tipo() == Tipo.SCONOSCIUTO).count(), e = conto.Righe().stream().filter(r -> r.tipo() == Tipo.SENZA_EURO).count();
        sconosciuti.Mostra(n == 0 ? "" : n == 1 ? "1 movimento che il programma non conosce" : n + " movimenti che il programma non conosce",
                n == 1 ? "Resta fuori dal saldo e dal W/RW finché non dici se è un'entrata o un'uscita." : "Restano fuori dal saldo e dal W/RW finché non dici se sono entrate o uscite.");
        senzaEuro.Mostra(e == 0 ? "" : e == 1 ? "1 riga senza un importo in euro" : e + " righe senza un importo in euro",
                (e == 1 ? "Non è contata" : "Non sono contate") + " nel saldo né nella giacenza media.");
        TestoMostrali(mostraSconosciuti, Tipo.SCONOSCIUTO);
        TestoMostrali(mostraSenzaEuro, Tipo.SENZA_EURO);
        azzerata.Mostra(conto.azzerata == null ? "" : "La giacenza iniziale è tornata a zero", conto.azzerata == null ? "" : conto.azzerata.Testo());
    }

    /** Il conto del periodo: saldo di partenza, entrate, uscite, saldo di arrivo. I riquadri in mezzo sono pulsanti, gli estremi no. */
    private void Conto() {
        List<JComponent> l = new ArrayList<>();
        l.add(Estremo("Al " + Giorno(periodo.dal().toString()), periodo.inizio(), "saldo di partenza"));
        for (Voce v : Voce.values()) {
            if (v.quale != conto.quale || periodo.Quante(v) == 0 && !v.Sempre()) continue;
            BigDecimal somma = periodo.Somma(v);
            long n = periodo.Quante(v), esercenti = v != Voce.SPESE ? 0 : periodo.righe().stream().filter(r -> r.tipo() == Tipo.SPESA).map(r -> r.Esercente().toLowerCase()).distinct().count();
            String piccolo = n == 0 ? "nessuno nel periodo" : v == Voce.SPESE ? n + " in " + (esercenti == 1 ? "1 esercente" : esercenti + " esercenti") : v == Voce.CONTANTI ? "prelievi e commissioni" : n == 1 ? "1 movimento" : n + " movimenti";
            CartaAnno c = new CartaAnno(v.nome, (somma.signum() > 0 ? "+" : "") + SezioniUI.ConSimbolo(somma), Stringibile(MascheraUI.EtichettaPiccola(piccolo)));
            c.setToolTipText(v == voce ? "Mostra di nuovo tutti i movimenti" : "Mostra solo questi");
            c.setSelected(v == voce);
            c.setName(v.name());
            c.addActionListener(e -> {
                voce = v == voce ? null : v;
                soloTipo = null;
                gruppoScelto = null;
                Aggiorna();
            });
            l.add(c);
        }
        l.add(Estremo("Al " + Giorno(periodo.al().toString()), periodo.fine(), "saldo di fine periodo"));
        posta.removeAll();
        posta.add(new Riquadri(l), BorderLayout.CENTER);
    }

    private static JLabel Stringibile(JLabel l) {
        l.setPreferredSize(new Dimension(Math.min(90, l.getPreferredSize().width), l.getPreferredSize().height));
        return l;
    }

    private static JPanel Estremo(String nome, BigDecimal euro, String piccolo) {
        JPanel p = Bordo(0, 3);
        p.setBorder(BorderFactory.createEmptyBorder(7, 8, 7, 8));
        p.add(Grande(nome, 1f), BorderLayout.NORTH);
        JLabel v = Grande(SezioniUI.ConSimbolo(euro), 4f);
        if (euro.signum() < 0) v.setForeground(Principale_GiacenzeaData_Maschera.Rosso());
        p.add(v, BorderLayout.CENTER);
        p.add(Stringibile(MascheraUI.EtichettaPiccola(piccolo)), BorderLayout.SOUTH);
        return p;
    }

    /** I riquadri larghi uguali, su una riga finché ci stanno e poi su due: il conto deve restare leggibile per intero, senza scorrere. */
    private static final class Riquadri extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int SPAZIO = 8;
        private final int minima;

        Riquadri(List<JComponent> l) {
            super(new GridLayout(1, 0, SPAZIO, SPAZIO));
            setOpaque(false);
            int m = 118;
            for (JComponent c : l) {
                //la CartaAnno ha una misura minima sua, pensata per gli anni: qui conta il suo contenuto
                m = Math.max(m, (c.getLayout() instanceof BorderLayout b ? b.preferredLayoutSize(c).width : c.getPreferredSize().width) + 4);
                add(c);
            }
            minima = m;
        }

        @Override
        public Dimension getPreferredSize() {
            int alta = 0;
            for (Component c : getComponents()) alta = Math.max(alta, c.getPreferredSize().height);
            int r = Righe(getWidth());
            return new Dimension(minima, alta * r + SPAZIO * (r - 1));
        }

        /** Una riga sola non è la larghezza minima: su una finestra stretta si va a capo. */
        @Override
        public Dimension getMinimumSize() {
            return new Dimension(minima, getPreferredSize().height);
        }

        private int Righe(int w) {
            int n = getComponentCount(), colonne = w <= 0 ? n : Math.max(1, Math.min(n, (w + SPAZIO) / (minima + SPAZIO)));
            return (n + colonne - 1) / colonne;
        }

        @Override
        public void setBounds(int x, int y, int w, int h) {
            boolean cambiata = w != getWidth();
            super.setBounds(x, y, w, h);
            GridLayout g = (GridLayout) getLayout();
            if (cambiata && (g.getRows() != Righe(w) || getPreferredSize().height != h)) {
                g.setRows(Righe(w));
                //l'altezza che serve si sa solo adesso, e durante la disposizione Swing non la guarderebbe
                SwingUtilities.invokeLater(this::revalidate);
            }
        }
    }

    private void RiempiGruppi() {
        scorriGruppi.setVisible(vista == Vista.ESERCENTE || vista == Vista.CATEGORIA);
        scorriMesi.setVisible(vista == Vista.MESE);
        testaMovimenti.setVisible(vista != Vista.MOVIMENTI);
        sopra.setVisible(vista != Vista.MOVIMENTI);
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordineGruppi, modelloGruppi, () -> {
                for (Gruppo g : righeGruppi) modelloGruppi.addRow(new Object[] {g.nome(), g.categoria(), g.righe().size(), g.totale(), g.quota(), g.Media(), g.Ultima().Giorno()});
            });
            GUI_CoperturaRapporti.Riempi(ordineMesi, modelloMesi, () -> {
                for (Mese m : righeMesi) modelloMesi.addRow(new Object[] {m.mese().toString(), m.righe().size(), m.entrate(), m.uscite(), m.saldo()});
            });
            Popup();
            GUI_CoperturaRapporti.Filtra(gruppi, vista == Vista.ESERCENTE || vista == Vista.CATEGORIA ? cerca : null, popup);
            GUI_CoperturaRapporti.Filtra(mesi, null, popup);
            JTable t = TabellaGruppi();
            if (t != null) {
                int riga = -1;
                for (int i = 0; i < t.getRowCount(); i++) if (t.getModel().getValueAt(t.convertRowIndexToModel(i), 0).equals(gruppoScelto)) riga = i;
                if (riga < 0 && t.getRowCount() > 0) {
                    riga = 0;
                    mostraGruppo = true;
                }
                if (riga >= 0) {
                    t.setRowSelectionInterval(riga, riga);
                    t.scrollRectToVisible(t.getCellRect(riga, 0, true));
                }
                gruppoScelto = GruppoInTabella();
            }
        } finally {
            riempimento = false;
        }
        Larghezze();
        AltezzaElenco();
    }

    private JTable TabellaGruppi() {
        return vista == Vista.MOVIMENTI ? null : vista == Vista.MESE ? mesi : gruppi;
    }

    private String GruppoInTabella() {
        JTable t = TabellaGruppi();
        return t == null || t.getSelectedRow() < 0 ? null : String.valueOf(t.getModel().getValueAt(t.convertRowIndexToModel(t.getSelectedRow()), 0));
    }

    private Gruppo GruppoScelto() {
        return righeGruppi.stream().filter(g -> g.nome().equals(gruppoScelto)).findFirst().orElse(null);
    }

    private Mese MeseScelto() {
        return righeMesi.stream().filter(m -> m.mese().toString().equals(gruppoScelto)).findFirst().orElse(null);
    }

    private void Popup() {
        //Il popup dei filtri vuole una finestra: si crea quando la pagina è già in una
        if (popup == null && Finestra() != null) popup = new Tabelle_PopupSelezioneMultipla(Finestra());
    }

    private void RiempiMovimenti() {
        Gruppo g = GruppoScelto();
        Mese m = MeseScelto();
        List<Riga> l = new ArrayList<>(vista == Vista.MOVIMENTI ? periodo.righe().stream().filter(this::Passa).toList() : g != null ? g.righe() : m != null ? m.righe() : List.of());
        java.util.Collections.reverse(l);
        righe = l;
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordine, modello, () -> {
                for (Riga r : righe) modello.addRow(new Object[] {r.istante(), r.Nome(), Categoria(r), r.importo(), r.saldo(), r.chiave()});
            });
            Popup();
            GUI_CoperturaRapporti.Filtra(movimenti, vista == Vista.MOVIMENTI || vista == Vista.MESE ? cerca : null, popup);
            Riseleziona();
        } finally {
            riempimento = false;
        }
        titoloMovimenti.setText(m != null ? NomeMese(m) : g != null ? g.nome() : " ");
        Nota();
        AdattaScorrimento(movimenti, scorriMovimenti, ALTEZZA_INTESTAZIONE);
    }

    /** La riga di prima se si vede ancora. Altrimenti la prima, tranne sotto un gruppo: lì a destra c'è il gruppo. */
    private void Riseleziona() {
        movimenti.clearSelection();
        int riga = -1;
        for (int i = 0; i < movimenti.getRowCount(); i++) if (modello.getValueAt(movimenti.convertRowIndexToModel(i), CHIAVE).equals(scelto)) riga = i;
        if (riga < 0 && vista == Vista.MOVIMENTI && movimenti.getRowCount() > 0) riga = 0;
        if (riga >= 0) {
            movimenti.setRowSelectionInterval(riga, riga);
            movimenti.scrollRectToVisible(movimenti.getCellRect(Math.min(movimenti.getRowCount() - 1, riga + 3), 0, true));
            movimenti.scrollRectToVisible(movimenti.getCellRect(riga, 0, true));
        } else if (movimenti.getRowCount() > 0) {
            movimenti.scrollRectToVisible(movimenti.getCellRect(0, 0, true));
        }
        scelto = Scelta() == null ? null : Scelta().chiave();
    }

    private void Cerca() {
        if (riempimento || periodo == null) return;
        if (vista == Vista.ESERCENTE || vista == Vista.CATEGORIA) {
            RiempiGruppi();
            RiempiMovimenti();
        } else {
            riempimento = true;
            try {
                GUI_CoperturaRapporti.Filtra(movimenti, cerca, popup);
                Riseleziona();
            } finally {
                riempimento = false;
            }
            Nota();
        }
        MostraScelto();
    }

    /** Quante righe si vedono e quanto fanno: con una ricerca dice quanto si è speso lì. */
    private void Nota() {
        BigDecimal somma = BigDecimal.ZERO;
        int n = movimenti.getRowCount(), contati = 0;
        for (int i = 0; i < n; i++) {
            if (!(modello.getValueAt(movimenti.convertRowIndexToModel(i), IMPORTO) instanceof BigDecimal b)) continue;
            somma = somma.add(b);
            contati++;
        }
        String quanti = n == 1 ? "1 movimento" : FormatoNumeri.Formatta("" + n, FormatoNumeri.Tipo.QUANTITA) + " movimenti", inTutto = contati == 0 ? "" : ", in tutto " + (somma.signum() > 0 ? "+" : "") + SezioniUI.ConSimbolo(somma);
        notaMovimenti.setText(quanti + inTutto);
        boolean filtrati = periodo != null && n < periodo.righe().size();
        nota.setText(switch (vista) {
            case MOVIMENTI -> filtrati ? quanti + inTutto : quanti + ", dal più recente";
            case ESERCENTE -> gruppi.getRowCount() == 1 ? "1 esercente" : gruppi.getRowCount() + " esercenti, dal più caro";
            case CATEGORIA -> gruppi.getRowCount() == 1 ? "1 categoria" : gruppi.getRowCount() + " categorie, dalla più cara";
            case MESE -> mesi.getRowCount() == 1 ? "1 mese" : mesi.getRowCount() + " mesi, dal più recente";
        });
    }

    /** I gruppi prendono fino a metà dello spazio: sotto devono restare i movimenti di quello scelto. */
    private void AltezzaElenco() {
        JTable t = TabellaGruppi();
        if (t == null) return;
        JScrollPane s = t == mesi ? scorriMesi : scorriGruppi;
        int alta = t.getRowHeight(), spazio = sinistra.getHeight() <= 0 ? 400 : sinistra.getHeight();
        int ciStanno = Math.max(3, (spazio * 55 / 100 - ALTEZZA_INTESTAZIONE) / alta);
        int alte = ALTEZZA_INTESTAZIONE + Math.max(1, Math.min(ciStanno, t.getModel().getRowCount())) * alta + 3;
        if (s.isPreferredSizeSet() && s.getPreferredSize().height == alte) return;
        s.setPreferredSize(new Dimension(100, alte));
        s.setMinimumSize(new Dimension(100, ALTEZZA_INTESTAZIONE + 2 * alta));
        SwingUtilities.invokeLater(this::revalidate);
    }

    private Riga Scelta() {
        int r = movimenti.getSelectedRow();
        return r < 0 || movimenti.convertRowIndexToModel(r) >= righe.size() ? null : righe.get(movimenti.convertRowIndexToModel(r));
    }

    // ------------------------------------------------------------------------------------------------ a destra

    private void MostraScelto() {
        schedaAnni.setVisible(false);
        Gruppo g = GruppoScelto();
        Mese m = MeseScelto();
        Riga r = Scelta();
        List<JComponent> l = mostraGruppo && g != null ? DelGruppo(g) : mostraGruppo && m != null ? DelMese(m) : r != null ? DellaRiga(r) : List.of(MascheraUI.EtichettaPiccola("Scegli un movimento."));
        Metti(dentroScelto, 8, l);
        colonnaDestra.revalidate();
        colonnaDestra.repaint();
    }

    private void SchedaConto() {
        Principale_Periodo p = azioni.Periodo();
        titoloConto.setText((p.AnniInteri() || p.MeseIntero() ? "Il conto, " + p.Nome() : "Il conto nel periodo").toUpperCase());
        JToggleButton sera = new JToggleButton("A fine giornata", !conto.massimoDelGiorno), massimo = new JToggleButton("Il più alto del giorno", conto.massimoDelGiorno);
        sera.setToolTipText("Come nel W/RW e nell'ISEE");
        massimo.setToolTipText("Cambia solo questa pagina e il suo rapporto PDF, non il W/RW né l'ISEE");
        JPanel giorni = Valore("Giorni contati", "" + periodo.giorni(), null);
        giorni.setToolTipText("Tutti quelli del periodo, anche se devono ancora venire");
        JButton modifica = SezioniUI.Leggero("Modifica", "Modifica", "Scrivi quanto c'era prima della prima riga caricata", this::GiacenzaIniziale);
        JPanel iniziale = Bordo(0, 1);
        iniziale.add(MascheraUI.EtichettaPiccola("Prima del " + Giorno(conto.Righe().get(0).Giorno()) + " c'erano"), BorderLayout.NORTH);
        iniziale.add(new JLabel(SezioniUI.ConSimbolo(conto.SaldoIniziale())), BorderLayout.CENTER);
        Metti(dentroConto, 10, List.of(new AndamentoConto(conto.SaldiDellaMedia(), conto.SaldoIniziale(), periodo.dal(), periodo.al(), LocalDate.now(), this::ScegliGiorno),
                new DueEstremi(Valore("Giacenza media", SezioniUI.ConSimbolo(periodo.media()), null), giorni),
                MascheraUI.Colonna(4, MascheraUI.EtichettaPiccola("Saldo di ogni giorno usato per la media"), Selettore(new JToggleButton[] {sera, massimo}, i -> {
                    if (conto.massimoDelGiorno == (i == 1)) return;
                    conto.massimoDelGiorno = i == 1;
                    azioni.ContoCambiato();
                })), new DueEstremi(iniziale, modifica)));
    }

    /** Un clic sull'andamento sceglie l'ultimo movimento fino a quel giorno. */
    private void ScegliGiorno(LocalDate g) {
        Riga r = null;
        for (Riga x : conto.Righe()) if (!x.Data().isAfter(g) && (voce == null && soloTipo == null || Passa(x))) r = x;
        if (r != null && !r.Data().isBefore(periodo.dal())) Mostra(r);
    }

    private static JComponent Dato(String nome, String valore) {
        JPanel x = Bordo(0, 1);
        x.add(MascheraUI.EtichettaPiccola(nome), BorderLayout.NORTH);
        JLabel v = Testuale(new JLabel(" "));
        v.setText(valore);
        v.setToolTipText(Suggerimento(valore));
        v.setMinimumSize(new Dimension(40, v.getPreferredSize().height));
        x.add(v, BorderLayout.CENTER);
        return x;
    }

    private static JPanel Griglia(JComponent... cc) {
        JPanel g = new JPanel(new GridLayout(0, 2, 14, 8));
        g.setOpaque(false);
        for (JComponent x : cc) g.add(x);
        return g;
    }

    private static JComponent Fatto(String titolo, String testo) {
        JTextArea t = GUI_Dashboard.TestoACapo(titolo);
        t.setFont(Grande("", 0f).getFont());
        return MascheraUI.Colonna(1, t, GUI_Dashboard.TestoACapo(testo));
    }

    private static JButton Sotto(String testo, String icona, String suggerimento, Runnable azione) {
        JButton b = SezioniUI.Bottone(testo, icona, suggerimento);
        Secondario(b, testo, icona, suggerimento);
        b.addActionListener(e -> azione.run());
        return b;
    }

    private static Colore ColoreDi(Riga r) {
        return !r.tipo().Contato() ? Colore.ARANCIO : r.importo().signum() > 0 ? Colore.VERDE : r.tipo() == Tipo.SPESA ? Colore.GRIGIO : Colore.BLU;
    }

    private static String ConSegno(BigDecimal b) {
        return (b.signum() > 0 ? "+" : "") + SezioniUI.ConSimbolo(b);
    }

    private static String Giorno(String iso) {
        return FunzioniDate.DataItaliana(iso.length() > 10 ? iso.substring(0, 10) : iso);
    }

    private List<JComponent> DellaRiga(Riga r) {
        List<JComponent> k = new ArrayList<>();
        k.add(Pillola(new StatoAnno(r.tipo().nome, ColoreDi(r), "")));
        k.add(Grande(r.importo() == null ? r.quanto() : ConSegno(r.importo()), 9f));
        k.add(GUI_Dashboard.TestoACapo(r.causale()));
        k.add(MascheraUI.EtichettaPiccola("Il " + Giorno(r.Giorno()) + " alle " + (r.istante().length() >= 16 ? r.istante().substring(11, 16) : "00:00") + (r.codice().isEmpty() ? "" : ", tipo " + r.codice())));
        if (r.tipo() == Tipo.SCONOSCIUTO) {
            long n = QuantiDelTipo(r.codice());
            k.add(Fatto("Entra nel conto o esce?", "Il programma non conosce questo tipo di movimento.\nFinché non lo dici resta fuori dal saldo e dal W/RW."));
            JButton e = SezioniUI.Bottone("Entra", "FrecciaGiu", null), u = SezioniUI.Bottone("Esce", "FrecciaSu", null);
            Primario(e, "Entra", "FrecciaGiu", "È un'entrata: aumenta il saldo");
            Primario(u, "Esce", "FrecciaSu", "È un'uscita: riduce il saldo");
            e.addActionListener(x -> Dici(r, true));
            u.addActionListener(x -> Dici(r, false));
            k.add(Griglia(e, u));
            k.add(GUI_Dashboard.TestoACapo((n == 1 ? "Vale anche per i movimenti di questo tipo che caricherai." : "Vale per i " + n + " movimenti di questo tipo e per quelli che caricherai.") + "\nPuoi cambiare idea quando vuoi."));
            return k;
        }
        if (r.tipo() == Tipo.SENZA_EURO) {
            k.add(Fatto("Non è contato", "Nel file questa riga non ha un importo in euro."));
            return k;
        }
        if (Principale_CarteCategorie.Categorizzabile(r.voce())) {
            List<Riga> qui = periodo.righe().stream().filter(x -> Principale_CarteCategorie.Categorizzabile(x.voce()) && x.Esercente().equalsIgnoreCase(r.Esercente())).toList();
            BigDecimal t = ContoCryptoCom.Somma(qui);
            k.add(Griglia(Dato("Categoria", Categoria(r)), Dato("Saldo dopo", SezioniUI.ConSimbolo(r.saldo())), Dato("Qui nel periodo", SezioniUI.ConSimbolo(t.negate())),
                    Dato("In media", SezioniUI.ConSimbolo(t.negate().divide(BigDecimal.valueOf(qui.size()), 2, java.math.RoundingMode.HALF_UP)))));
            JButton cambia = Sotto("Cambia categoria", "Modifica", "Vale per tutti i movimenti di questo esercente, anche in Tutte le carte", () -> { });
            cambia.addActionListener(e -> MenuCategoria(r, cambia));
            JPanel azioniQui = Bordo(10, 0);
            azioniQui.add(cambia, BorderLayout.CENTER);
            if (qui.size() > 1) {
                JButton quiTutti = Sotto("Tutti i " + qui.size(), "Occhio", "Apre la vista per esercente su questo", () -> VediEsercente(r));
                //il testo lungo è l'altro: questo prende solo quello che gli serve
                quiTutti.setPreferredSize(null);
                quiTutti.setPreferredSize(new Dimension(quiTutti.getPreferredSize().width, 34));
                azioniQui.add(quiTutti, BorderLayout.EAST);
            }
            k.add(azioniQui);
            return k;
        }
        k.add(Griglia(Dato("Saldo prima", SezioniUI.ConSimbolo(r.saldo().subtract(r.importo()))), Dato("Saldo dopo", SezioniUI.ConSimbolo(r.saldo()))));
        if (r.tipo() == Tipo.SCELTO && CDC_FiatECardWallet.TipoSceltoDallUtente(r.codice())) {
            boolean entra = r.importo().signum() >= 0;
            k.add(Fatto(entra ? "Hai detto che entra" : "Hai detto che esce", "Vale per tutti i movimenti di questo tipo, anche nel W/RW."));
            k.add(Griglia(Sotto(entra ? "Esce" : "Entra", entra ? "FrecciaSu" : "FrecciaGiu", "Cambia la scelta", () -> Dici(r, !entra)), Sotto("Togli la scelta", "Annulla", "I movimenti di questo tipo tornano fuori dal saldo", () -> Dici(r, null))));
        }
        if (r.tipo() == Tipo.RICARICA || r.tipo() == Tipo.RICARICA_CARTA) Ricarica(r, k);
        return k;
    }

    /** La stessa ricarica nell'altro conto. */
    private void Ricarica(Riga r, List<JComponent> k) {
        Map<String, String> m = carta ? ContoCryptoCom.Ricariche(conto, altro) : ContoCryptoCom.Ricariche(altro, conto);
        String chiave = carta ? m.get(r.chiave()) : m.entrySet().stream().filter(e -> e.getValue().equals(r.chiave())).map(Map.Entry::getKey).findFirst().orElse(null);
        Riga o = chiave == null ? null : altro.Righe().stream().filter(x -> x.chiave().equals(chiave)).findFirst().orElse(null);
        if (o == null) {
            k.add(Fatto(carta ? "Nel Fiat Wallet non c'è" : "Sulla carta non c'è", carta ? "Fra le righe caricate non c'è una ricarica dello stesso giorno e dello stesso importo." : "Fra le righe della carta caricate non c'è una ricarica dello stesso giorno e dello stesso importo."));
            return;
        }
        k.add(Fatto(carta ? "Arriva dal Fiat Wallet" : "È arrivata sulla carta", "Stesso giorno e stesso importo, alle " + o.istante().substring(11, 16) + ".\n" + (carta ? "Il Fiat Wallet scende a " : "La carta passa a ") + SezioniUI.ConSimbolo(o.saldo()) + "."));
        k.add(Sotto(carta ? "Vedi nel Fiat Wallet" : "Vedi nella carta", "Catena", "Apre l'altra pagina su questa ricarica", () -> azioni.Vedi(altro.quale, o)));
    }

    private List<JComponent> DelGruppo(Gruppo g) {
        boolean esercente = vista == Vista.ESERCENTE;
        Riga u = g.Ultima();
        int n = g.righe().size();
        List<JComponent> k = new ArrayList<>();
        k.add(Pillola(new StatoAnno(esercente ? "Esercente" : "Categoria", Colore.GRIGIO, "")));
        k.add(Grande(ConSegno(g.totale()), 9f));
        k.add(GUI_Dashboard.TestoACapo(g.nome()));
        k.add(MascheraUI.EtichettaPiccola((n == 1 ? "1 movimento" : n + " movimenti, in media " + SezioniUI.ConSimbolo(g.Media())) + (g.quota() == null ? "" : ", il " + g.quota() + "% delle uscite")));
        if (esercente && Principale_CarteCategorie.Categorizzabile(u.voce())) {
            k.add(Dato("Categoria", g.categoria()));
            JButton cambia = Sotto("Cambia categoria", "Modifica", "Vale per tutti i movimenti di questo esercente, anche in Tutte le carte", () -> { });
            cambia.addActionListener(e -> MenuCategoria(u, cambia));
            k.add(cambia);
        }
        java.util.TreeMap<Integer, BigDecimal> anni = new java.util.TreeMap<>(java.util.Comparator.reverseOrder());
        int uno = periodo.dal().getYear();
        for (Riga r : conto.Righe()) {
            if (r.importo() != null && Passa(r) && (r.Data().getYear() < uno || r.Data().getYear() > periodo.al().getYear()) && (esercente ? r.Esercente() : Categoria(r)).equalsIgnoreCase(g.nome())) {
                anni.merge(r.Data().getYear(), r.importo(), BigDecimal::add);
            }
        }
        dentroAnni.removeAll();
        dentroAnni.add(Griglia(anni.entrySet().stream().map(e -> Dato("" + e.getKey(), ConSegno(e.getValue()))).toArray(JComponent[]::new)), BorderLayout.CENTER);
        schedaAnni.setVisible(!anni.isEmpty());
        return k;
    }

    private List<JComponent> DelMese(Mese m) {
        List<JComponent> k = new ArrayList<>();
        k.add(Pillola(new StatoAnno("Mese", Colore.GRIGIO, "")));
        k.add(Grande(ConSegno(m.entrate().add(m.uscite())), 9f));
        k.add(new JLabel(NomeMese(m)));
        k.add(MascheraUI.EtichettaPiccola(m.righe().isEmpty() ? "nessun movimento" : m.righe().size() == 1 ? "1 movimento" : m.righe().size() + " movimenti"));
        k.add(Griglia(Dato("Entrate", ConSegno(m.entrate())), Dato("Uscite", ConSegno(m.uscite())), Dato("Saldo a fine mese", SezioniUI.ConSimbolo(m.saldo()))));
        return k;
    }

    private void Dove() {
        List<JComponent> k = new ArrayList<>();
        //il W/RW e l'ISEE guardano la fine di un anno
        boolean fineAnno = periodo.al().getDayOfYear() == periodo.al().lengthOfYear();
        if (carta) {
            k.add(Fatto(fineAnno ? "Nell'ISEE, al 31/12/" + periodo.al().getYear() : "Nell'ISEE, il saldo al 31/12", (!fineAnno ? "In un rapporto 99 a parte." : periodo.fine().signum() < 0 ? "In un rapporto 99 a parte, contato zero perché il saldo è negativo."
                    : SezioniUI.ConSimbolo(periodo.fine()) + ", in un rapporto 99 a parte.") + "\nLe spese non entrano nelle dichiarazioni."));
            k.add(Sotto("Apri ISEE", "Documento", null, () -> azioni.Apri(Principale_Menu.Voce.ISEE)));
        } else {
            k.add(Fatto("Nel W/RW e nell'ISEE", "Nella parte in euro del gruppo di Crypto.com.\nSi calcola da queste stesse righe, giacenza iniziale compresa."));
            k.add(Sotto("Apri Valori e bollo", "Documento", null, () -> azioni.Apri(Principale_Menu.Voce.VALORI_E_BOLLO)));
        }
        Metti(dentroDove, 8, k);
    }

    // ------------------------------------------------------------------------------------------------ azioni

    private long QuantiDelTipo(String codice) {
        return conto.Righe().stream().filter(r -> r.codice().equalsIgnoreCase(codice)).count();
    }

    private void Dici(Riga r, Boolean entra) {
        try {
            CDC_FiatECardWallet.SalvaTipoMovimento(r.codice(), entra);
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
            Messaggi.WarningMessage(conto.quale.nome, "La scelta non si è potuta salvare.", String.valueOf(ex.getMessage()), Finestra());
            return;
        }
        soloTipo = null;
        scelto = r.chiave();
        azioni.TipiCambiati();
    }

    private void VediEsercente(Riga r) {
        vista = Vista.ESERCENTE;
        for (int i = 0; i < viste.length; i++) if (viste[i] == vista) pulsantiViste[i].setSelected(true);
        voce = null;
        soloTipo = null;
        riempimento = true;
        try {
            cerca.setText("");
        } finally {
            riempimento = false;
        }
        gruppoScelto = periodo.righe().stream().filter(this::Passa).map(Riga::Esercente).filter(x -> x.equalsIgnoreCase(r.Esercente())).findFirst().orElse(null);
        mostraGruppo = true;
        scelto = null;
        Aggiorna();
    }

    private void MenuCategoria(Riga r, JComponent sotto) {
        GUI_Carte.MenuCategorie(r.voce(), scelteCategorie, regole, this, (chiave, nome) -> {
            Principale_CarteCategorie.SalvaScelta(chiave, Principale_CarteCategorie.DA_CLASSIFICARE.equalsIgnoreCase(nome == null ? "" : nome.trim()) ? null : nome);
            Aggiorna();
        }).show(sotto, 0, sotto.getHeight());
    }

    private void GiacenzaIniziale() {
        String prima = Giorno(conto.Righe().get(0).Giorno()), testo = FormatoNumeri.PerCampo(conto.SaldoIniziale());
        String errore = "";
        while (true) {
            testo = Dialoghi.showInputDialog(this, "<html>" + errore + "Quanti euro c'erano prima del " + prima + ", il giorno della prima riga?<br>Contano nei saldi di questa pagina" + (carta ? " e nell'ISEE." : ", nel W/RW e nell'ISEE.") + "<br>&nbsp;</html>",
                    "Giacenza iniziale " + conto.quale.di, JOptionPane.PLAIN_MESSAGE, testo);
            if (testo == null) return;
            String chiaro = NumeroDubbio.Chiarisci(testo, true, this);
            errore = "";
            if (chiaro == null) continue;
            testo = chiaro;
            BigDecimal euro = testo.isBlank() ? BigDecimal.ZERO : FormatoNumeri.Leggi(testo);
            if (euro != null) {
                conto.ScriviSaldoIniziale(euro);
                azioni.ContoCambiato();
                return;
            }
            errore = "<b>Non è un importo in euro</b>, per esempio 1234,56.<br><br>";
        }
    }

    private void Rapporto() {
        Principale_Periodo p = azioni.Periodo();
        if (p == null || conto.Righe().isEmpty()) {
            Messaggi.InfoMessage(conto.quale.nome, "Non ci sono righe da mettere nel rapporto.", Finestra());
            return;
        }
        File f = RapportoCryptoCom.File(conto.quale, p);
        f.getParentFile().mkdirs();
        try {
            RapportoCryptoCom.Scrivi(conto, p, this::Categoria, f);
        } catch (IOException | RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
            Messaggi.WarningMessage(conto.quale.nome, "Il rapporto non si è potuto scrivere.<br>Se è già aperto in un altro programma, chiudilo e riprova.", String.valueOf(ex.getMessage()), Finestra());
            return;
        }
        Principale_Dichiarazioni.ApriFile(f, Finestra());
    }

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    // ------------------------------------------------------------------------------------------------ per le prove

    JTable Movimenti() {
        return movimenti;
    }

    JTable Gruppi() {
        return TabellaGruppi();
    }

    String Avviso(Tipo tipo) {
        return tipo == null ? negativo.isVisible() ? negativo.Testo() : "" : (tipo == Tipo.SCONOSCIUTO ? sconosciuti : senzaEuro).isVisible() ? (tipo == Tipo.SCONOSCIUTO ? sconosciuti : senzaEuro).Testo() : "";
    }
}
