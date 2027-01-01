package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_SaldiNegativi.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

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
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La scheda <i>Verifica Saldi Negativi</i> di Analisi Crypto, scritta a mano (disposizione del 24/12/2026): a sinistra i token andati sotto zero e
 * sotto i movimenti di quello scelto, a destra quanto manca, che cosa è successo e con che cosa si comincia. Calcolo e testi sono in
 * {@link Principale_SaldiNegativi}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>L'elenco arriva già calcolato da {@code Principale} dopo ogni aggiornamento dei movimenti ({@link #Mostra}): qui non si ricalcola.</li>
 * <li>Arrotondamenti e token SCAM sono <b>nascosti, non tolti</b>: il loro numero sta sempre sul pulsante che li mostra, e il conteggio del
 * pulsante <i>Errori</i> non dipende da queste scelte.</li>
 * <li>Il token e il movimento scelti si ritrovano per chiave e per ID dopo ogni aggiornamento, mai per indice di riga.</li>
 * <li>Le prime tredici colonne della tabella dei movimenti le legge per posizione la rettifica di <i>Giacenze a data</i>.</li>
 * </ul>
 */
public class GUI_SaldiNegativi_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Quello che la scheda chiede alla finestra principale. */
    interface Azioni {
        void ModificaMovimento(String id, Component da);

        /** Dopo che gli scambi delle pool hanno scritto dei movimenti. */
        void MovimentiCambiati();

        /** @param colonnaID la colonna del modello con l'ID del movimento, {@code -1} se la tabella non ne ha */
        void Menu(JTable tabella, MouseEvent evento, int colonnaID);
    }

    private static final int TOKEN = 0, WALLET = 1, CONTO = 2, MINIMO = 3, VALORE = 4, DAL = 5, OGGI = 6, CHIAVE = 7;
    private static final int M_DATA = 0, M_TIPO = 4, M_QTA = 5, M_EURO = 6, M_SALDO = 7, M_ID = 8, M_WALLET = 10, M_GRUPPO = 11, M_TUTTO = 12, M_SEGNALA = 13;
    private static final int ALTEZZA_INTESTAZIONE = 30;
    /** I tre filtri dello stato. */
    static final int TUTTI = 0, ANCORA = 1, RIENTRATI = 2;
    private static final String VUOTO = "vuoto", DATI = "dati";

    private final Azioni azioni;

    private final JToggleButton[] stati = {new JToggleButton("Tutti", true), new JToggleButton("Ancora sotto zero"), new JToggleButton("Rientrati")};
    private final JToggleButton infinitesimi = new JToggleButton("Infinitesimi"), scam = new JToggleButton("SCAM"), soloSotto = new JToggleButton("Solo sotto zero");
    private final JPanel numeri = Bordo(0, 0);
    private JPanel barra;
    private final CardLayout carteCentro = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro);
    private final JLabel titoloVuoto = Grande(" ", 2f);
    private final JTextArea testoVuoto = GUI_Dashboard.TestoACapo("");

    private final DefaultTableModel modello = new DefaultTableModel(new String[] {"Token", "Wallet", "Conto", "Al minimo", "Circa", "Sotto zero dal", "Oggi", "Chiave"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int c) {
            return c == MINIMO || c == VALORE ? BigDecimal.class : Object.class;
        }
    };
    private final JTable elenco = new JTable(modello);
    //Un sorter solo per tutta la vita della tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello);
    private final JScrollPane scorriElenco = new JScrollPane(elenco);

    private final DefaultTableModel modelloMovimenti = new DefaultTableModel(new String[] {"Data", "Wallet", "Moneta", "Address Moneta", "Movimento", "Quantità", "Valore", "Saldo dopo", "ID",
        "Saldi negativi prima", "Rimanenze Wallet", "Rimanenze Gruppo", "Rimanenze Totali", "Segnalazione"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTable movimenti = new JTable(modelloMovimenti);
    private final TableRowSorter<DefaultTableModel> ordineMovimenti = new TableRowSorter<>(modelloMovimenti);
    private final JScrollPane scorriMovimenti = new JScrollPane(movimenti);
    private Tabelle_PopupSelezioneMultipla popup;
    private final JLabel titoloMovimenti = Testuale(Grande(" ", 1f)), notaMovimenti = Testuale(MascheraUI.EtichettaPiccola(" "));

    private final JPanel dentroScelto = Bordo(0, 0), dentroIndizi = Bordo(0, 0);
    private final JPanel schedaIndizi = MascheraUI.Scheda("Che cosa dicono i movimenti", dentroIndizi, null);
    private final JButton correggi = SezioniUI.Bottone("Correggi la giacenza", "Numeri", null), modifica = SezioniUI.Bottone("Modifica il movimento", "Modifica", null),
            pool = SezioniUI.Bottone("Scambi delle pool", "Cerca", null);
    private JScrollPane colonnaDestra;

    /** {@code null} finché i movimenti non sono stati letti la prima volta. */
    private List<Serie> tutte;
    /** Le righe del modello, nello stesso ordine. */
    private List<Serie> righe = List.of();
    private Principale_GiacenzeaData_Microsaldi.Soglie soglie;
    private int stato = TUTTI;
    private String scelto, movimento;
    private boolean riempimento;

    GUI_SaldiNegativi_Pannello(Azioni azioni) {
        this.azioni = azioni;
        PreparaTabelle();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = Bordo(0, 12);
        alto.add(Testata(), BorderLayout.NORTH);
        alto.add(Barra(), BorderLayout.CENTER);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                ColonneElenco();
                ColonneMovimenti();
                AltezzaElenco();
            }
        });
        correggi.addActionListener(e -> Principale_GiacenzeaData.GiacenzeaData_Funzione_SistemaQta(movimenti, null, Finestra()));
        modifica.addActionListener(e -> {
            if (movimento != null) azioni.ModificaMovimento(movimento, this);
        });
        pool.addActionListener(e -> {
            if (Scelta() != null && GUI_ScambiPool.ApriDallaScheda(Finestra(), Scelta().moneta)) azioni.MovimentiCambiati();
        });
        //Nasce dopo initComponents: le icone nere vanno adattate al tema qui
        Icone.AdattaIconeAlTema(this);
        Aggiorna();
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private JPanel Testata() {
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Verifica saldi negativi", 6f), BorderLayout.NORTH);
        titoli.add(MascheraUI.EtichettaPiccola("I token di cui un conto ha speso più di quanto aveva ricevuto. Prima quelli ancora sotto zero, dal valore più alto."), BorderLayout.CENTER);
        JButton guida = SezioniUI.Bottone("Guida", "Libro", null);
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.SALDI_NEGATIVI));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(6, Piatto(guida, "Guida", "Apre il manuale dei saldi negativi")), BorderLayout.EAST);
        return t;
    }

    private JPanel Barra() {
        String[] aiuti = {"Tutti i token andati sotto zero almeno una volta", "Quelli che lo sono anche dopo l'ultimo movimento", "Quelli tornati a zero o sopra"};
        for (int i = 0; i < stati.length; i++) stati[i].setToolTipText(aiuti[i]);
        infinitesimi.setToolTipText("Mostra anche gli arrotondamenti: quello che manca vale meno della soglia dei microsaldi di Giacenze a data");
        scam.setToolTipText("Mostra anche i token segnati SCAM");
        for (JToggleButton b : new JToggleButton[] {infinitesimi, scam, soloSotto}) Principale_GiacenzeaData_Maschera.StilePillola(b);
        infinitesimi.addActionListener(e -> Aggiorna());
        scam.addActionListener(e -> Aggiorna());
        JPanel sinistra = SezioniUI.Fila(FlowLayout.LEFT, 14, Selettore(stati, i -> {
            stato = i;
            Aggiorna();
        }), infinitesimi, scam);
        sinistra.setBorder(BorderFactory.createEmptyBorder(0, -14, 0, 0));
        barra = Riquadro(new DueEstremi(sinistra, numeri), 9);
        return barra;
    }

    private JPanel Centro() {
        JPanel vuoto = new JPanel(new GridBagLayout());
        vuoto.setOpaque(false);
        testoVuoto.setForeground(MascheraUI.ColoreSecondario());
        JPanel testi = MascheraUI.Colonna(6, titoloVuoto, testoVuoto);
        testi.setPreferredSize(new Dimension(520, 90));
        vuoto.add(testi);
        //un testo che va a capo, prima di avere una larghezza, chiede un'altezza enorme: senza questo la pagina scorrerebbe
        vuoto.setMinimumSize(new Dimension(200, 90));

        soloSotto.setPreferredSize(new Dimension(soloSotto.getPreferredSize().width, 30));
        soloSotto.setToolTipText("Mostra solo i movimenti che lasciano il saldo sotto zero");
        soloSotto.addActionListener(e -> FiltraMovimenti());
        JPanel titolo = SezioniUI.Fila(FlowLayout.LEFT, 8, titoloMovimenti, notaMovimenti);
        titolo.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        JPanel giu = Bordo(0, 6);
        giu.add(new DueEstremi(titolo, Fila(6, soloSotto)), BorderLayout.NORTH);
        giu.add(scorriMovimenti, BorderLayout.CENTER);
        giu.setMinimumSize(new Dimension(200, 110));

        JPanel sinistra = Bordo(0, 12);
        sinistra.add(scorriElenco, BorderLayout.NORTH);
        sinistra.add(giu, BorderLayout.CENTER);
        colonnaDestra = ColonnaDestra(this, Riquadro(dentroScelto, 12), schedaIndizi);
        JPanel pieno = Bordo(14, 0);
        pieno.add(sinistra, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        centro.setOpaque(false);
        centro.add(vuoto, VUOTO);
        centro.add(pieno, DATI);
        return centro;
    }

    private void PreparaTabelle() {
        elenco.setRowSorter(ordine);
        elenco.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        elenco.putClientProperty("ColonneSenzaSomma", Set.of(TOKEN, WALLET, CONTO, MINIMO, VALORE, DAL, OGGI, CHIAVE));
        Tabelle.Tabelle_InizializzaHeader(elenco);
        Tabelle.ColoraTabellaSemplice(elenco);
        PreparaElenco(elenco, ALTEZZA_INTESTAZIONE);
        for (int i : new int[] {TOKEN, DAL}) ColonnaDi(elenco, i).setCellRenderer(new Cella(Colonne.TESTO));
        for (int i : new int[] {WALLET, CONTO}) {
            ColonnaDi(elenco, i).setCellRenderer(new Cella(Colonne.TESTO) {
                @Override
                String Suggerimento(JTable t, Object valore, int r, String testo) {
                    return SchedaUI.Suggerimento(righe.get(r).exchange + ", " + righe.get(r).sotto);
                }
            });
        }
        ColonnaDi(elenco, MINIMO).setCellRenderer(new Cella(Colonne.QUANTITA));
        ColonnaDi(elenco, VALORE).setCellRenderer(new Cella(Colonne.EURO) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return Euro((BigDecimal) valore);
            }

            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                return valore == null ? "Il movimento che porta sotto zero non ha un valore" : "Al prezzo del movimento che porta sotto zero";
            }
        });
        ColonnaDi(elenco, OGGI).setCellRenderer(new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                return Principale_SaldiNegativi.Stato(righe.get(r));
            }

            @Override
            String Suggerimento(JTable t, int r) {
                return "Saldo dopo l'ultimo movimento: " + Quantita(righe.get(r).Oggi()) + " " + NomiNFT.InRiga(righe.get(r).moneta);
            }
        });
        Nascondi(elenco, CHIAVE);
        ColonneElenco();
        SegueLarghezza(elenco, scorriElenco, ALTEZZA_INTESTAZIONE);
        Tabelle.TooltipHeaderColonne(elenco, null, "L'exchange, o il gruppo wallet di un indirizzo", "Il sotto-wallet, o l'indirizzo accorciato", "Il saldo più basso toccato",
                "Quanto vale quello che manca, al prezzo del movimento che porta sotto zero", "Il primo movimento che porta sotto zero", "Se il saldo è ancora negativo", null);
        elenco.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            Serie s = Scelta();
            if (s == null || s.Chiave().equals(scelto)) return;
            scelto = s.Chiave();
            movimento = null;
            MostraScelta();
        });

        movimenti.setName("SaldiNegativi_Movimenti");
        movimenti.setRowSorter(ordineMovimenti);
        movimenti.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Set<Integer> tutteLeColonne = new java.util.HashSet<>();
        for (int i = 0; i <= M_SEGNALA; i++) tutteLeColonne.add(i);
        movimenti.putClientProperty("ColonneSenzaSomma", tutteLeColonne);
        Tabelle.Tabelle_InizializzaHeader(movimenti);
        Tabelle.ColoraTabellaSemplice(movimenti);
        PreparaElenco(movimenti, ALTEZZA_INTESTAZIONE);
        for (int i = 0; i <= M_SEGNALA; i++) if (i != M_DATA && i != M_TIPO && i != M_QTA && i != M_EURO && i != M_SALDO && i != M_SEGNALA) Nascondi(movimenti, i);
        ColonnaDi(movimenti, M_DATA).setCellRenderer(new Cella(Colonne.TESTO));
        ColonnaDi(movimenti, M_TIPO).setCellRenderer(new Cella(Colonne.TESTO) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return super.Testo(t, Tipo(String.valueOf(valore)), r);
            }
        });
        ColonnaDi(movimenti, M_QTA).setCellRenderer(new Cella(Colonne.QUANTITA));
        ColonnaDi(movimenti, M_SALDO).setCellRenderer(new Cella(Colonne.QUANTITA) {
            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                return "<html>Dopo questo movimento:<br>in tutto il wallet " + Rimanenza(r, M_WALLET) + "<br>nel gruppo wallet " + Rimanenza(r, M_GRUPPO) + "<br>in tutto l'archivio "
                        + Rimanenza(r, M_TUTTO) + "</html>";
            }
        });
        ColonnaDi(movimenti, M_EURO).setCellRenderer(new Cella(Colonne.EURO));
        ColonnaDi(movimenti, M_SEGNALA).setCellRenderer(new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                return new StatoAnno(String.valueOf(modelloMovimenti.getValueAt(r, M_SEGNALA)), SezioniUI.Colore.ROSSO, "");
            }
        });
        ColonneMovimenti();
        SegueLarghezza(movimenti, scorriMovimenti, ALTEZZA_INTESTAZIONE);
        movimenti.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            RicordaMovimento();
        });
        movimenti.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                azioni.Menu(movimenti, e, M_ID);
            }
        });
        elenco.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                azioni.Menu(elenco, e, -1);
            }
        });
    }

    private String Rimanenza(int riga, int colonna) {
        return Principale_RW_Vista.Quantita(modelloMovimenti.getValueAt(riga, colonna));
    }

    /** Su una finestra stretta spariscono prima le colonne che si leggono anche a destra. */
    private void ColonneElenco() {
        int w = getWidth();
        Colonna(elenco, TOKEN, "Token", 70, 110, null);
        Colonna(elenco, WALLET, "Wallet", 80, 130, null);
        Colonna(elenco, CONTO, "Conto", 90, 180, null);
        Colonna(elenco, MINIMO, "Al minimo", 84, 115, null);
        Colonna(elenco, VALORE, "Circa", 66, 90, null);
        Colonna(elenco, DAL, w > 0 && w < 1250 ? "Dal" : "Sotto zero dal", 82, 115, null);
        Colonna(elenco, OGGI, "Oggi", 136, 145, null);
        if (w > 0 && w < 1000) Nascondi(elenco, DAL);
        if (w > 0 && w < 860) Nascondi(elenco, CONTO, VALORE);
        AdattaScorrimento(elenco, scorriElenco, ALTEZZA_INTESTAZIONE);
    }

    /** Quantità e saldo restano sempre in vista: a finestra stretta lasciano il posto il valore e poi la segnalazione, che il segno del saldo dice già. */
    private void ColonneMovimenti() {
        int w = getWidth();
        Colonna(movimenti, M_DATA, "Data", 134, 140, null);
        Colonna(movimenti, M_TIPO, "Movimento", 80, 210, null);
        Colonna(movimenti, M_QTA, "Quantità", 80, 125, null);
        Colonna(movimenti, M_EURO, "Valore", 84, 110, null);
        Colonna(movimenti, M_SALDO, "Saldo dopo", 80, 125, null);
        Colonna(movimenti, M_SEGNALA, "Segnalazione", 112, 125, null);
        if (w > 0 && w < 1000) Nascondi(movimenti, M_EURO);
        if (w > 0 && w < 860) Nascondi(movimenti, M_SEGNALA);
        AdattaScorrimento(movimenti, scorriMovimenti, ALTEZZA_INTESTAZIONE);
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Mostra i saldi negativi appena calcolati, tenendo il token e il movimento scelti se ci sono ancora. */
    void Mostra(List<Serie> nuove) {
        tutte = nuove;
        Aggiorna();
    }

    private List<Serie> Di(boolean conStato) {
        if (tutte == null) return List.of();
        return tutte.stream().filter(s -> scam.isSelected() || !s.Scam()).filter(s -> infinitesimi.isSelected() || s.Scam() || !s.Infinitesimo(soglie))
                .filter(s -> !conStato || stato == TUTTI || (stato == ANCORA) == s.AncoraSotto()).toList();
    }

    private static void Numero(JToggleButton b, String testo, long n) {
        b.setText(testo + " (" + n + ")");
        b.setPreferredSize(null);
        b.setPreferredSize(new Dimension(b.getPreferredSize().width, 30));
    }

    private void Aggiorna() {
        soglie = Principale_GiacenzeaData_Microsaldi.Leggi();
        List<Serie> scelte = Di(false), ancora = scelte.stream().filter(Serie::AncoraSotto).toList();
        long nInf = tutte == null ? 0 : tutte.stream().filter(s -> !s.Scam() && s.Infinitesimo(soglie)).count(), nScam = tutte == null ? 0 : tutte.stream().filter(Serie::Scam).count();
        Numero(stati[TUTTI], "Tutti", scelte.size());
        Numero(stati[ANCORA], "Ancora sotto zero", ancora.size());
        Numero(stati[RIENTRATI], "Rientrati", scelte.size() - ancora.size());
        Numero(infinitesimi, "Infinitesimi", nInf);
        Numero(scam, "SCAM", nScam);
        infinitesimi.setVisible(nInf > 0);
        scam.setVisible(nScam > 0);
        barra.setVisible(tutte != null && !tutte.isEmpty());
        long senza = ancora.stream().filter(s -> s.Valore() == null).count();
        JPanel f = Fila(22, Valore("Ancora sotto zero", Quanti(ancora.size(), "token", "token"), null),
                Valore(senza == 0 ? "In tutto, circa" : "In tutto, circa (" + senza + " senza valore)", Euro(ancora.stream().map(Serie::Valore).filter(x -> x != null).reduce(BigDecimal.ZERO, BigDecimal::add)), null));
        numeri.removeAll();
        numeri.add(f, BorderLayout.CENTER);
        righe = Di(true);
        if (righe.isEmpty()) {
            Vuoto(scelte.isEmpty(), nInf, nScam);
            carteCentro.show(centro, VUOTO);
        } else {
            carteCentro.show(centro, DATI);
        }
        Riempi();
        revalidate();
        repaint();
    }

    private void Vuoto(boolean nessuno, long nInf, long nScam) {
        if (tutte == null) {
            titoloVuoto.setText("Lettura dei movimenti");
            testoVuoto.setText("I saldi si vedono appena il programma ha finito di leggere i movimenti.");
        } else if (tutte.isEmpty()) {
            titoloVuoto.setText("Nessun saldo negativo");
            testoVuoto.setText("In tutto lo storico nessun conto ha speso più di quanto aveva ricevuto.");
        } else if (nessuno) {
            titoloVuoto.setText("Niente da controllare");
            List<String> x = new ArrayList<>();
            if (nInf > 0) x.add(Quanti(nInf, "arrotondamento", "arrotondamenti"));
            if (nScam > 0) x.add(nScam + " token SCAM");
            testoVuoto.setText("Sotto zero ci sono solo " + String.join(" e ", x) + ".\nSi vedono con i pulsanti in alto.");
        } else {
            titoloVuoto.setText(stato == ANCORA ? "Nessun token è ancora sotto zero" : "Nessun token è rientrato");
            testoVuoto.setText("Con Tutti si vedono gli altri.");
        }
    }

    private void Riempi() {
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordine, modello, () -> {
                for (Serie s : righe) {
                    modello.addRow(new Object[] {s.moneta, Wallet(s, Calcoli_ISEE::aliasDi), Principale_SaldiNegativi.Conto(s), s.minimo, s.Valore(), s.Sotto().ora().substring(0, Math.min(10, s.Sotto().ora().length())),
                        Principale_SaldiNegativi.Stato(s).testo(), s.Chiave()});
                }
            });
            if (popup == null && Finestra() != null) popup = new Tabelle_PopupSelezioneMultipla(Finestra());
            GUI_CoperturaRapporti.Filtra(elenco, null, popup);
            elenco.clearSelection();
            for (int i = 0; i < elenco.getRowCount(); i++) {
                if (modello.getValueAt(elenco.convertRowIndexToModel(i), CHIAVE).equals(scelto)) elenco.setRowSelectionInterval(i, i);
            }
            if (elenco.getSelectedRow() < 0) {
                movimento = null;
                if (elenco.getRowCount() > 0) elenco.setRowSelectionInterval(0, 0);
            }
            if (elenco.getSelectedRow() >= 0) elenco.scrollRectToVisible(elenco.getCellRect(elenco.getSelectedRow(), 0, true));
        } finally {
            riempimento = false;
        }
        AltezzaElenco();
        AdattaScorrimento(elenco, scorriElenco, ALTEZZA_INTESTAZIONE);
        scelto = Scelta() == null ? null : Scelta().Chiave();
        MostraScelta();
    }

    /** L'elenco è alto quanto le sue righe, ma lascia sempre posto ai movimenti: oltre, scorre. */
    private void AltezzaElenco() {
        int alta = elenco.getRowHeight(), ciStanno = getHeight() <= 0 ? 6 : Math.max(4, Math.min(12, (getHeight() - 320) / (2 * alta)));
        int alte = ALTEZZA_INTESTAZIONE + Math.max(1, Math.min(ciStanno, modello.getRowCount())) * alta + 3;
        if (scorriElenco.isPreferredSizeSet() && scorriElenco.getPreferredSize().height == alte) return;
        scorriElenco.setPreferredSize(new Dimension(100, alte));
        scorriElenco.setMinimumSize(new Dimension(100, ALTEZZA_INTESTAZIONE + 2 * alta));
        SwingUtilities.invokeLater(this::revalidate);
    }

    private Serie Scelta() {
        int r = elenco.getSelectedRow();
        return r < 0 ? null : righe.get(elenco.convertRowIndexToModel(r));
    }

    // ------------------------------------------------------------------------------------------------ token scelto

    private void MostraScelta() {
        Serie s = Scelta();
        titoloMovimenti.setText(s == null ? " " : NomiNFT.InRiga(s.moneta) + " su " + Wallet(s, Calcoli_ISEE::aliasDi));
        notaMovimenti.setText(s == null ? "" : NotaMovimenti(s));
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordineMovimenti, modelloMovimenti, () -> {
                if (s != null) for (int i = 0; i < s.passi.size(); i++) modelloMovimenti.addRow(Riga(s, i));
            });
        } finally {
            riempimento = false;
        }
        //la prima volta si parte dal movimento che porta sotto zero
        if (s != null && (movimento == null || s.passi.stream().noneMatch(p -> p.id().equals(movimento)))) movimento = s.Sotto().id();
        FiltraMovimenti();
        Metti(dentroScelto, 8, s == null ? List.of(new JLabel("Con i filtri scelti non resta nessun token.")) : CheCosE(s));
        schedaIndizi.setVisible(s != null);
        if (s != null) {
            List<JComponent> l = new ArrayList<>();
            for (Indizio x : Indizi(s)) l.add(MascheraUI.Colonna(1, Grassetto(x.titolo()), GUI_Dashboard.TestoACapo(x.testo())));
            Metti(dentroIndizi, 9, l);
        }
        revalidate();
        repaint();
        if (colonnaDestra != null) SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    private static JLabel Grassetto(String testo) {
        JLabel l = Testuale(Grande(" ", 0f));
        l.setText(testo);
        return l;
    }

    /** Applica <i>Solo sotto zero</i> e i filtri per colonna, poi rimette il movimento scelto. */
    private void FiltraMovimenti() {
        riempimento = true;
        try {
            Map<Integer, javax.swing.RowFilter<DefaultTableModel, Integer>> filtri = Tabelle.tableFilters.computeIfAbsent(movimenti, k -> new HashMap<>());
            if (soloSotto.isSelected()) {
                filtri.put(-1, new javax.swing.RowFilter<>() {
                    @Override
                    public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> riga) {
                        return !riga.getStringValue(M_SEGNALA).isEmpty();
                    }
                });
            } else filtri.remove(-1);
            GUI_CoperturaRapporti.Filtra(movimenti, null, popup);
            ScegliMovimento(movimento);
        } finally {
            riempimento = false;
        }
        AdattaScorrimento(movimenti, scorriMovimenti, ALTEZZA_INTESTAZIONE);
        RicordaMovimento();
    }

    private void ScegliMovimento(String id) {
        movimenti.clearSelection();
        for (int i = 0; i < movimenti.getRowCount(); i++) {
            if (!modelloMovimenti.getValueAt(movimenti.convertRowIndexToModel(i), M_ID).equals(id)) continue;
            movimenti.setRowSelectionInterval(i, i);
            //qualche riga prima e dopo, così si vede da dove si arriva
            Rectangle r = movimenti.getCellRect(Math.max(0, i - 3), 0, true).union(movimenti.getCellRect(Math.min(movimenti.getRowCount() - 1, i + 2), 0, true));
            SwingUtilities.invokeLater(() -> movimenti.scrollRectToVisible(r));
            return;
        }
    }

    private void RicordaMovimento() {
        int r = movimenti.getSelectedRow();
        if (r >= 0) movimento = String.valueOf(modelloMovimenti.getValueAt(movimenti.convertRowIndexToModel(r), M_ID));
        correggi.setEnabled(r >= 0);
        modifica.setEnabled(r >= 0);
    }

    private List<JComponent> CheCosE(Serie s) {
        String manca = Quantita(s.Mancante()) + " " + NomiNFT.InRiga(s.moneta);
        JPanel stato = Pillola(Principale_SaldiNegativi.Stato(s));
        TestaMoneta testa = new TestaMoneta(stato, Titolo(s.moneta));
        NomiNFT.Nft nft = NomiNFT.Di(s.moneta);
        testa.Mostra("", nft, nft != null, null);
        List<JComponent> l = new ArrayList<>(List.of(stato, testa.pannello, GUI_Dashboard.TestoACapo(Wallet(s, Calcoli_ISEE::aliasDi) + ", " + Principale_SaldiNegativi.Conto(s)),
                Avviso(s.AncoraSotto() ? SezioniUI.Colore.ROSSO : SezioniUI.Colore.ARANCIO, (s.AncoraSotto() ? "Mancano " : "Mancavano ") + manca,
                        s.Valore() == null ? "Il movimento che porta sotto zero non ha un valore in euro." : "Circa " + Euro(s.Valore()) + " al prezzo di quel movimento.")));
        JPanel dati = new JPanel(new GridLayout(0, 2, 14, 6));
        dati.setOpaque(false);
        Dato(dati, "Va sotto zero il", Momento(s.Sotto().ora()));
        Dato(dati, "Con", Tipo(s.Sotto().tipo()));
        Dato(dati, "Ce n'erano", Quantita(s.Prima()) + " " + NomiNFT.Breve(s.moneta));
        Dato(dati, "Ne sono usciti", Quantita(s.Sotto().qta().abs()) + " " + NomiNFT.Breve(s.moneta));
        l.add(dati);
        //con uno o due movimenti il grafico non aggiunge niente alla tabella
        if (s.passi.size() > 2) l.add(MascheraUI.Colonna(4, MascheraUI.EtichettaPiccola("Saldo dopo ogni movimento"), new AndamentoSaldo(s, i -> {
            if (soloSotto.isSelected() && s.passi.get(i).saldo().signum() >= 0) soloSotto.doClick(0);
            ScegliMovimento(s.passi.get(i).id());
        })));
        Azione a = DaDoveCominciare(s);
        String aiutoCorreggi = "Crea il movimento che porta alla giacenza giusta dopo il movimento selezionato", aiutoModifica = "Apre il movimento selezionato, per esempio per cambiarne la data";
        if (a == Azione.POOL) {
            Primario(pool, "Scambi delle pool", "Cerca", "Mostra i ritiri senza scambio, propone quelli che si possono ricostruire e li registra solo dopo la conferma");
            l.add(pool);
        }
        if (a == Azione.MODIFICA) Primario(modifica, "Modifica il movimento", "Modifica", aiutoModifica);
        else Secondario(modifica, "Modifica il movimento", "Modifica", aiutoModifica);
        if (a == Azione.CORREGGI) Primario(correggi, "Correggi la giacenza", "Numeri", aiutoCorreggi);
        else Secondario(correggi, "Correggi la giacenza", "Numeri", aiutoCorreggi);
        l.add(a == Azione.MODIFICA ? modifica : correggi);
        l.add(a == Azione.MODIFICA ? correggi : modifica);
        return l;
    }

    private static void Dato(JPanel dove, String nome, String valore) {
        JLabel v = Testuale(new JLabel(" "));
        v.setText(valore);
        v.setToolTipText(SchedaUI.Suggerimento(valore));
        dove.add(MascheraUI.Campo(nome, v));
    }

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    // ------------------------------------------------------------------------------------------------ prova

    /** Per i test e le prove: la tabella dei token. */
    JTable Elenco() {
        return elenco;
    }

    /** Per i test e le prove: la tabella dei movimenti del token scelto. */
    JTable Movimenti() {
        return movimenti;
    }

    /** Per i test e le prove: preme un filtro dello stato. */
    void ScegliStato(int quale) {
        stati[quale].doClick(0);
    }

    /** Per i test e le prove: mostra o nasconde arrotondamenti e token SCAM. */
    void Nascosti(boolean arrotondamenti, boolean tokenScam) {
        if (infinitesimi.isSelected() != arrotondamenti) infinitesimi.doClick(0);
        if (scam.isSelected() != tokenScam) scam.doClick(0);
    }

    /** Per i test e le prove: accende o spegne <i>Solo sotto zero</i>. */
    void SoloSottoZero(boolean si) {
        if (soloSotto.isSelected() != si) soloSotto.doClick(0);
    }

    /** Per i test e le prove: seleziona un token dalla sua chiave. */
    void ScegliToken(String chiave) {
        for (int i = 0; i < elenco.getRowCount(); i++) {
            if (modello.getValueAt(elenco.convertRowIndexToModel(i), CHIAVE).equals(chiave)) elenco.setRowSelectionInterval(i, i);
        }
    }

    /** Per i test e le prove: i token andati sotto zero, compresi quelli nascosti. */
    List<Serie> Tutti() {
        return tutte;
    }
}
