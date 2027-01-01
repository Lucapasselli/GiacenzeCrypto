package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.OpzioniUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_PrezzoVista.Domanda;
import com.giacenzecrypto.giacenze_crypto.Principale_PrezzoVista.Effetto;
import com.giacenzecrypto.giacenze_crypto.Principale_PrezzoVista.Gamba;
import com.giacenzecrypto.giacenze_crypto.Principale_PrezzoVista.Prezzo;
import com.giacenzecrypto.giacenze_crypto.Principale_PrezzoVista.Scelta;
import com.giacenzecrypto.giacenze_crypto.Principale_PrezzoVista.Scritto;
import com.giacenzecrypto.giacenze_crypto.Principale_PrezzoVista.Uso;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;

/**
 * La finestra del prezzo: a sinistra i prezzi trovati attorno a quel momento e il campo per scriverne uno, a destra il prezzo scelto e che cosa cambia nelle
 * plusvalenze. Una sola per i tre modi di aprirla ({@link Uso}). Le regole sono in {@link Principale_PrezzoVista}. Costruita a codice, senza {@code .form}.
 *
 * <p>Non scrive niente finché non si preme <i>Usa questo prezzo</i>, e anche allora scrive solo {@link #PerMovimento}: negli altri casi la scelta torna a chi ha
 * aperto la finestra.
 */
public class GUI_ModificaPrezzo extends JDialog {

    private static final long serialVersionUID = 1L;

    private transient Scelta risposta;
    final Pannello pannello;

    GUI_ModificaPrezzo(Window owner, Domanda d) {
        super(owner, "Prezzo", ModalityType.APPLICATION_MODAL);
        var archivio = d.uso == Uso.MOVIMENTO ? Archivio() : List.<Dichiarazioni.Dichiarazione>of();
        pannello = new Pannello(d, Principale_GruppiVista.Presentati(archivio, Dichiarazioni.Famiglia.RT), Principale_GruppiVista.Presentati(archivio, Dichiarazioni.Famiglia.RW), new Azioni() {
            @Override
            public void CercaOvunque() {
                Cerca(d);
            }

            @Override
            public void Pool() {
                GUI_PoolDex.Mostra(GUI_ModificaPrezzo.this, d.ConIndirizzo(), d.istante);
            }

            @Override
            public void Usa(Scelta s) {
                risposta = s;
                dispose();
            }

            @Override
            public void Annulla() {
                dispose();
            }
        });
        getRootPane().setDefaultButton(pannello.usa);
        ImportUI.Prepara(this, pannello, 1200, 780, owner, this::dispose);
        SwingUtilities.invokeLater((d.prezzi.isEmpty() ? pannello.importo : pannello.tabella)::requestFocusInWindow);
    }

    private void Cerca(Domanda d) {
        Download attesa = new Download();
        attesa.NascondiInterrompi();
        attesa.MostraProgressAttesa("Prezzi", "Ricerca in tutte le fonti");
        attesa.SetLabel("Ricerca dei prezzi in corso...");
        attesa.setLocationRelativeTo(this);
        attesa.EseguiBloccante(() -> {
            d.CercaOvunque();
            d.Leggi();
        }, "la ricerca dei prezzi", this);
        pannello.Riempi();
    }

    /**
     * Legge i prezzi mentre è aperta la finestra di attesa, la chiude e poi chiede. Ritorna quando l'utente ha finito, quindi la scelta si legge subito.
     * <p>La finestra dei prezzi <b>non si apre dentro il lavoro</b> di {@link Download#EseguiBloccante}: l'attesa resterebbe aperta, e a volte davanti, finché non si
     * chiude anche quella dei prezzi.
     *
     * @param attesa la finestra di attesa, non ancora mostrata
     * @param leggi prepara la domanda e ne legge i prezzi, anche dalla rete: gira fuori dal thread della grafica
     * @param c componente a cui appartiene la finestra
     * @param descrizione che cosa si stava facendo, per il messaggio se la lettura non riesce
     * @return la scelta, {@code null} se l'utente ha rinunciato o ha chiuso l'attesa
     */
    static Scelta Chiedi(Download attesa, Supplier<Domanda> leggi, Component c, String descrizione) {
        Window owner = c instanceof Window w ? w : c == null ? null : SwingUtilities.getWindowAncestor(c);
        Domanda[] pronta = new Domanda[1];
        attesa.EseguiBloccante(() -> pronta[0] = leggi.get(), descrizione, owner);
        Domanda d = pronta[0];
        if (d == null) return null;
        GUI_ModificaPrezzo g = new GUI_ModificaPrezzo(owner, d);
        g.setVisible(true);
        return g.risposta;
    }

    static Download Attesa(Component c) {
        Download d = new Download();
        d.MostraProgressAttesa("Prezzi", "Attendi, sto cercando i prezzi");
        d.setLocationRelativeTo(c);
        return d;
    }

    /** Chiede il prezzo di un movimento e lo scrive. @return {@code true} se il movimento è cambiato: le tabelle si rileggono quando la finestra principale lo vede */
    static boolean PerMovimento(String id, Component c) {
        if (id == null || Principale.MappaCryptoWallet.get(id) == null) return false;
        Scelta s = Chiedi(Attesa(c), () -> {
            Domanda d = Principale_PrezzoVista.DiMovimento(id);
            return d == null ? null : d.Leggi();
        }, c, "la ricerca dei prezzi");
        String[] v = Principale.MappaCryptoWallet.get(id);
        if (s == null || v == null) return false;
        ApplicaPrezzoScelto(v, s.valore(), s.riferimento());
        Principale.TabellaCryptodaAggiornare = true;
        return true;
    }

    /**
     * Scrive su un movimento il prezzo scelto. Oltre a {@code [15]} e {@code [40]} marca {@code [32]="SI"}: l'utente ha confermato il valore, quindi anche uno zero è un
     * prezzo dichiarato e non un prezzo mancante. Senza, un movimento con {@code [32]="NO"} resterebbe fra gli errori «senza prezzo» (con un valore diverso da zero lo
     * ripara {@code Prezzi.isMovimentoPrezzato}, con {@code 0.00} no).
     */
    static void ApplicaPrezzoScelto(String[] Movimento, String Prezzo, String Riferimento) {
        //Una modifica a mano va nello storico (prima di scrivere, che la versione salvata sia quella di prima): è ciò che
        //permette di riapplicarla dopo una reimportazione. Scegliere lo stesso prezzo che c'è già non è una modifica
        if (!java.util.Objects.equals(Movimento[15], Prezzo) || !"SI".equals(Movimento[32])
                || !java.util.Objects.equals(Movimento[40], Riferimento)) {
            MovimentiStorico.AccodaPrimaDiModificare(Movimento, MovimentiStorico.OP_PREZZO);
        }
        Movimento[15] = Prezzo;
        Movimento[32] = "SI";
        Movimento[40] = Riferimento;
    }

    /** Quello che la finestra sa fare e il suo contenuto no. */
    interface Azioni {
        /** Cerca in tutte le fonti e poi chiama {@link Pannello#Riempi}. */
        void CercaOvunque();

        void Pool();

        void Usa(Scelta s);

        void Annulla();
    }

    /** Il contenuto della finestra, senza la finestra: i test lo costruiscono senza schermo. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int FONTE = 0, MONETA = 1, QUANDO = 2, UNA = 3, VALORE = 4, DIFFERENZA = 5, STATO = 6;

        private final transient Domanda d;
        private final transient Azioni azioni;
        private final transient List<String> presentatiRt, presentatiRw;
        private final transient List<Gamba> una;
        private transient List<Prezzo> righe = List.of();
        private final DefaultTableModel modello = new DefaultTableModel(new String[] {"Fonte", "Moneta", "Quando", "Per una", "Valore", "Differenza", " "}, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int riga, int colonna) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int colonna) {
                return colonna == QUANDO ? Quando.class : colonna >= UNA && colonna <= DIFFERENZA ? BigDecimal.class : String.class;
            }
        };
        final JTable tabella = new JTable(modello);
        private final TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello);
        /** Tutti, poi una moneta per volta. {@code null} con una moneta sola. */
        final JToggleButton[] monete;
        /** Tutto il movimento, poi il prezzo di una moneta. */
        final JToggleButton[] modi;
        final JTextField importo = new JTextField();
        final JComboBox<String> valuta = new JComboBox<>(new String[] {"euro", "dollari"});
        final JTextArea letto = Spento("");
        final JButton usa = ImportUI.Pulsante("Usa questo prezzo", "Conferma", true, 38, this::Usa), annulla, cerca, cercaVuota, zero;
        private final CardLayout pagine = new CardLayout();
        private final JPanel centro = new JPanel(pagine), scelto = Bordo(0, 0), effetto = Bordo(0, 0);
        private final JPanel schedaEffetto;
        private final JTextArea vuotaTitolo = Titolone("Nessun prezzo trovato", 2f), vuotaTesto = Spento("");
        private final transient Timer attesa = new Timer(180, e -> MostraEffetto(false));
        private boolean riempimento;
        private transient Scelta scelta;
        private transient BigDecimal valoreScelto;

        /** La distanza dal movimento, che si ordina per quanto è lontana. */
        private record Quando(Prezzo p) implements Comparable<Quando> {
            @Override
            public int compareTo(Quando o) {
                return java.util.Comparator.comparing((Quando q) -> q.p.grana()).thenComparingLong(q -> Math.abs(q.p.distanza())).compare(this, o);
            }

            @Override
            public String toString() {
                return p.Quando();
            }
        }

        /** @param presentatiRt gli anni il cui T/RT è già stato presentato, {@code presentatiRw} quelli del W/RW */
        Pannello(Domanda d, List<String> presentatiRt, List<String> presentatiRw, Azioni azioni) {
            super(new BorderLayout(0, 12));
            this.d = d;
            this.azioni = azioni;
            this.presentatiRt = presentatiRt;
            this.presentatiRw = presentatiRw;
            una = d.DaPrezzare();
            attesa.setRepeats(false);
            setBorder(javax.swing.BorderFactory.createEmptyBorder(14, 20, 14, 20));
            annulla = ImportUI.Pulsante("Annulla", "Annulla", false, 38, azioni::Annulla);
            cerca = SezioniUI.Leggero("Cerca ancora", "RicalcolaPrezzi", "Scarica i prezzi da tutte le fonti", azioni::CercaOvunque);
            cercaVuota = ImportUI.Pulsante("Cerca in tutte le fonti", "Cerca", false, 36, azioni::CercaOvunque);
            zero = ImportUI.Pulsante("Non vale niente", "PrezzoZero", false, 36, this::Zero);
            zero.setVisible(d.uso == Uso.MOVIMENTO && !una.isEmpty());

            //testata
            JPanel riquadri = new JPanel(new GridLayout(1, 0, 10, 0));
            riquadri.setOpaque(false);
            for (Gamba g : d.gambe) riquadri.add(RiquadroGamba(g));
            riquadri.add(Riquadro3("Vale adesso", d.Manca() ? "Manca" : Principale_TransazioniVista.Euro(d.adesso), FonteDiAdesso(), null));
            JButton guida = ImportUI.DiTestata("Guida", "Libro", "Apre il manuale", () -> DocumentiAiuto.Apri(DocumentiAiuto.DETTAGLIO_MOVIMENTO, "prezzo"));
            add(MascheraUI.Colonna(12, ImportUI.Testata(d.uso == Uso.MONETA && !d.gambe.isEmpty() ? "Prezzo di " + NomiNFT.Breve(d.gambe.get(0).simbolo()) : "Prezzo del movimento", Testuale(MascheraUI.EtichettaPiccola(Sotto())), guida), riquadri),
                    BorderLayout.NORTH);

            //prezzi trovati
            JPanel sinistra = Bordo(0, 10);
            JPanel titolo = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
            titolo.setOpaque(false);
            titolo.add(Grande("Prezzi trovati", 1f));
            if (d.gambe.size() > 1) {
                monete = new JToggleButton[d.gambe.size() + 1];
                monete[0] = new JToggleButton("Tutti", true);
                for (int i = 0; i < d.gambe.size(); i++) monete[i + 1] = Voce(NomiNFT.Breve(d.gambe.get(i).simbolo()), "", false);
                titolo.add(javax.swing.Box.createHorizontalStrut(12));
                titolo.add(Selettore(monete, this::Filtra));
            } else monete = null;
            JPanel destra = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 6, 0));
            destra.setOpaque(false);
            destra.add(cerca);
            if (!d.ConIndirizzo().isEmpty()) destra.add(SezioniUI.Leggero("Pool e liquidità", "Catena", "Le pool dei DEX del token, con prezzo e liquidità in quel momento", azioni::Pool));
            sinistra.add(new DueEstremi(titolo, destra), BorderLayout.NORTH);
            PreparaTabella();
            JScrollPane scorri = new JScrollPane(tabella);
            scorri.setColumnHeaderView(tabella.getTableHeader());
            scorri.getViewport().setBackground(MascheraUI.ColoreScheda());
            JPanel vuota = Bordo(0, 0), pulsanti = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
            pulsanti.setOpaque(false);
            pulsanti.add(cercaVuota);
            pulsanti.add(javax.swing.Box.createHorizontalStrut(8));
            pulsanti.add(zero);
            vuota.add(ImportUI.InColonna(10, vuotaTitolo, vuotaTesto, pulsanti), BorderLayout.NORTH);
            centro.setOpaque(false);
            centro.add(scorri, "prezzi");
            centro.add(Riquadro(vuota, 14), "vuota");
            sinistra.add(centro, BorderLayout.CENTER);

            //scritto a mano
            modi = new JToggleButton[una.size() + 1];
            //di una moneta a una data di solito si conosce il prezzo di una
            boolean subitoUna = d.uso == Uso.MONETA && !una.isEmpty();
            modi[0] = new JToggleButton(d.uso == Uso.MONETA ? "Tutta la quantità" : "Tutto il movimento", !subitoUna);
            for (int i = 0; i < una.size(); i++) modi[i + 1] = Voce(una.stream().filter(Gamba::Nft).count() == 1 ? NomiNFT.Uno(una.get(i).simbolo()) : NomiNFT.Breve(una.get(i).simbolo()), "1 ", subitoUna && i == 0);
            importo.setColumns(11);
            importo.putClientProperty("JTextField.placeholderText", "Importo");
            importo.getAccessibleContext().setAccessibleName("Importo");
            valuta.getAccessibleContext().setAccessibleName("Euro o dollari");
            //in una finestra stretta la valuta va a capo, invece di sparire
            JPanel riga = SezioniUI.FilaACapo(8, Selettore(modi, i -> Letto()), importo, valuta);
            riga.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, -8, 0, 0));
            sinistra.add(MascheraUI.Scheda("Oppure scrivilo tu", MascheraUI.Colonna(8, riga, letto), null), BorderLayout.SOUTH);
            ImportUI.AlCambiare(importo, this::Letto);
            valuta.addActionListener(e -> Letto());

            //a destra
            schedaEffetto = MascheraUI.Scheda(switch (d.uso) {
                case MOVIMENTO -> "Che cosa cambia nelle plusvalenze";
                case MASCHERA -> "Dove va";
                case MONETA -> "Dove vale";
            }, effetto, null);
            JPanel colonna = new JPanel(new Pila(10));
            JScrollPane lato = ColonnaDestra(colonna, Riquadro(scelto, 14), schedaEffetto);
            lato.setPreferredSize(new Dimension(362, 100));
            JPanel mezzo = Bordo(14, 0);
            mezzo.add(sinistra, BorderLayout.CENTER);
            mezzo.add(lato, BorderLayout.EAST);
            add(mezzo, BorderLayout.CENTER);
            add(ImportUI.Piede(null, annulla, usa), BorderLayout.SOUTH);

            ImportUI.Pronto(this);
            tabella.setRowHeight(AltezzaRiga(tabella));
            ImportUI.MisuraVoci(32, modi);
            if (monete != null) ImportUI.MisuraVoci(32, monete);
            importo.setPreferredSize(new Dimension(importo.getPreferredSize().width, 32));
            valuta.setPreferredSize(new Dimension(valuta.getPreferredSize().width, 32));
            Riempi();
        }

        // -------------------------------------------------------------------------------------------- pezzi

        private String Sotto() {
            String quando = FunzioniDate.DataItaliana(FunzioniDate.ConvertiDatadaLongAlSecondo(d.istante));
            String[] v = d.id == null ? null : Principale.MappaCryptoWallet.get(d.id);
            return v == null ? quando : Principale_TransazioniVista.Tipo(v[5]) + ", " + Principale_DettaglioVista.NomeWallet(v[3]) + ", " + quando;
        }

        private String FonteDiAdesso() {
            if (d.Manca()) return "Nessuna fonte lo conosce";
            String f = Principale_PrezzoVista.NomeFonte(d.inUso.Fonte);
            return f.isEmpty() ? "Fonte non indicata" : f;
        }

        private JComponent RiquadroGamba(Gamba g) {
            BigDecimal q = g.qta().abs();
            String quanto = g.simbolo().equalsIgnoreCase("EUR") ? Principale_TransazioniVista.Euro(q) : Principale_RW_Vista.Quantita(q) + " " + g.Nome();
            String prezzo = g.Fiat() ? "Valuta" : d.Manca() ? "Senza prezzo" : "1 " + g.Nome() + " = " + Principale_TransazioniVista.Unitario(d.adesso, g.qta());
            boolean moneta = d.uso == Uso.MONETA;
            NomiNFT.Nft nft = NomiNFT.Di(g.simbolo());
            if (nft != null) return Riquadro3((moneta ? "Quantità" : g.esce() ? "Esce" : "Entra") + ", NFT", Principale_RW_Vista.Quantita(q) + " " + nft.Sopra(), nft.Sotto(), d.Manca() ? prezzo : "Prezzo di 1: "
                    + Principale_TransazioniVista.Unitario(d.adesso, g.qta()), moneta ? null : g.esce() ? Principale_GiacenzeaData_Maschera.Rosso() : Principale_GiacenzeaData_Maschera.Verde(), Principale_RW_Vista.Quantita(q) + " " + nft.Intero());
            return Riquadro3(moneta ? "Quantità" : g.esce() ? "Esce" : "Entra", quanto, prezzo, moneta ? null : g.esce() ? Principale_GiacenzeaData_Maschera.Rosso() : Principale_GiacenzeaData_Maschera.Verde());
        }

        /** Un riquadro in alto: che cosa è, quanto, e una nota. */
        static JComponent Riquadro3(String nome, String valore, String nota, Color colore) {
            return Riquadro3(nome, valore, null, nota, colore, valore);
        }

        /** La gamba di un NFT: il nome accanto alla quantità, sotto il numero con il contratto, e poi il prezzo. */
        static JComponent RiquadroNft(String nome, String[] v, boolean esce, NomiNFT.Nft nft, String prezzo, Color colore) {
            return Riquadro3(nome, Principale_TransazioniVista.Gamba(v, esce, false, nft.Sopra()), nft.Sotto(), prezzo, colore, Principale_TransazioniVista.Gamba(v, esce, false, nft.Intero()));
        }

        /** @param sotto una riga fra il valore e la nota, {@code null} se non serve */
        private static JComponent Riquadro3(String nome, String valore, String sotto, String nota, Color colore, String suggerimento) {
            JLabel q = Testuale(Grande(" ", valore.length() > 26 ? 1f : 5f)), n = Testuale(MascheraUI.EtichettaPiccola(" "));
            q.setText(valore);
            q.setFont(FontApplicazione.PerTesto(q.getFont(), valore));
            q.setToolTipText(Suggerimento(suggerimento));
            if (colore != null) q.setForeground(colore);
            n.setText(nota);
            n.setToolTipText(Suggerimento(nota));
            for (JLabel l : new JLabel[] {q, n}) l.setMinimumSize(new Dimension(20, l.getPreferredSize().height));
            JPanel p = Bordo(0, 1);
            p.add(MascheraUI.EtichettaPiccola(nome), BorderLayout.NORTH);
            p.add(q, BorderLayout.CENTER);
            if (sotto == null) p.add(n, BorderLayout.SOUTH);
            else {
                JLabel k = Testuale(MascheraUI.EtichettaPiccola(" "));
                k.setText(sotto);
                k.setToolTipText(q.getToolTipText());
                k.setMinimumSize(new Dimension(20, k.getPreferredSize().height));
                JPanel due = Bordo(0, 1);
                due.add(k, BorderLayout.NORTH);
                due.add(n, BorderLayout.SOUTH);
                p.add(due, BorderLayout.SOUTH);
            }
            return Riquadro(p, 11);
        }

        private void PreparaTabella() {
            tabella.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            tabella.setRowSorter(ordine);
            tabella.getTableHeader().setReorderingAllowed(false);
            PreparaElenco(tabella, 34);
            //Invio usa il prezzo scelto, invece di scendere di una riga
            tabella.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "niente");
            Cella testo = new Cella(Colonne.TESTO), euro = new Cella(Colonne.EURO), unitario = new Cella(Colonne.EURO) {
                @Override
                String Testo(JTable t, Object valore, int riga) {
                    return Principale_PrezzoVista.Euro((BigDecimal) valore);
                }
            }, diverso = new Cella(Colonne.EURO) {
                @Override
                String Testo(JTable t, Object valore, int riga) {
                    return (((BigDecimal) valore).signum() > 0 ? "+" : "") + super.Testo(t, valore, riga);
                }
            };
            ColonnaPastiglie lontano = new ColonnaPastiglie() {
                @Override
                Principale_RT_Vista.StatoAnno Stato(JTable t, int riga) {
                    return new Principale_RT_Vista.StatoAnno(righe.get(riga).Quando(), SezioniUI.Colore.ARANCIO, "");
                }
            }, inUso = new ColonnaPastiglie() {
                @Override
                Principale_RT_Vista.StatoAnno Stato(JTable t, int riga) {
                    return d.InUso(righe.get(riga)) ? new Principale_RT_Vista.StatoAnno("In uso", SezioniUI.Colore.BLU, "") : null;
                }
            };
            TableCellRenderer quando = (t, v, s, f, r, c) -> (((Quando) v).p.Lontano() ? StessoFondo(lontano) : testo).getTableCellRendererComponent(t, v.toString(), s, f, r, c);
            Colonna(tabella, FONTE, "Fonte", 90, 142, testo);
            Colonna(tabella, MONETA, "Moneta", 62, 96, testo);
            Colonna(tabella, QUANDO, "Quando", 128, 152, quando);
            Colonna(tabella, UNA, "Per una", 92, 108, unitario);
            Colonna(tabella, VALORE, "Valore", 92, 106, euro);
            Colonna(tabella, DIFFERENZA, "Differenza", 102, 104, diverso);
            Colonna(tabella, STATO, " ", 72, 74, StessoFondo(inUso));
            tabella.getTableHeader().setDefaultRenderer(new Intestazione(tabella.getTableHeader().getDefaultRenderer()));
            tabella.getSelectionModel().addListSelectionListener(e -> {
                if (e.getValueIsAdjusting() || riempimento || tabella.getSelectedRow() < 0) return;
                riempimento = true;
                importo.setText("");
                letto.setText(Aiuto());
                riempimento = false;
                Mostra();
            });
        }

        /** Le pastiglie hanno il fondo della riga scelta delle altre tabelle, qui serve quello di questa. */
        private static TableCellRenderer StessoFondo(TableCellRenderer base) {
            return (t, v, s, f, r, c) -> {
                Component x = base.getTableCellRendererComponent(t, v, s, f, r, c);
                if (s) x.setBackground(t.getSelectionBackground());
                return x;
            };
        }

        /** I titoli delle colonne con i numeri stanno a destra come i numeri. */
        private record Intestazione(TableCellRenderer base) implements TableCellRenderer {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
                Component c = base.getTableCellRendererComponent(t, valore, scelta, fuoco, riga, colonna);
                int m = t.convertColumnIndexToModel(colonna);
                if (c instanceof JLabel l) {
                    l.setHorizontalAlignment(m >= UNA && m <= DIFFERENZA ? JLabel.RIGHT : JLabel.LEFT);
                    l.setBorder(javax.swing.BorderFactory.createCompoundBorder(l.getBorder(), javax.swing.BorderFactory.createEmptyBorder(0, 5, 0, 5)));
                }
                return c;
            }
        }

        /** Il nome di un token può essere lungo quanto vuole chi l'ha creato: sul pulsante si accorcia. */
        private static JToggleButton Voce(String moneta, String prima, boolean accesa) {
            JToggleButton b = new JToggleButton("", accesa);
            b.putClientProperty("html.disable", Boolean.TRUE);
            b.setText(prima + (moneta.length() > 16 ? moneta.substring(0, 15) + "…" : moneta));
            if (moneta.length() > 16) b.setToolTipText(Suggerimento(moneta));
            return b;
        }

        private String Aiuto() {
            return (d.uso == Uso.MONETA ? "Tutta la quantità" : "Tutto il movimento") + " o una sola moneta" + (d.dollaro == null ? ", in euro." : ", in euro o in dollari.");
        }

        // -------------------------------------------------------------------------------------------- riempimento

        /** Rimette i prezzi della domanda, anche dopo averne cercati altri. La riga scelta resta scelta se c'è ancora. */
        void Riempi() {
            Prezzo era = PrezzoScelto();
            riempimento = true;
            righe = d.prezzi;
            modello.setRowCount(0);
            for (Prezzo p : righe)
                modello.addRow(new Object[] {Principale_PrezzoVista.NomeFonte(p.fonte()).isEmpty() ? "Il movimento" : Principale_PrezzoVista.NomeFonte(p.fonte()), p.riferimento().equalsIgnoreCase(p.gamba().quotato()) ? p.gamba().Nome() : Principale_TransazioniVista.Moneta(p.riferimento()),
                    new Quando(p), p.unitario(), p.valore(), p.valore().subtract(d.adesso), ""});
            pagine.show(centro, righe.isEmpty() ? "vuota" : "prezzi");
            List<String> nomi = d.gambe.stream().filter(g -> !g.Fiat()).map(Gamba::Nome).toList();
            vuotaTesto.setText(nomi.isEmpty() ? "Il programma ha solo il cambio del dollaro.\nPer un'altra valuta scrivi tu il valore in euro."
                    : "Nessuna fonte ha un prezzo di " + String.join(" o di ", nomi) + " in quel momento." + (d.uso == Uso.MOVIMENTO && d.Manca() ? "\nFinché resta così il movimento vale zero euro ed è fra gli errori da correggere." : ""));
            cercaVuota.setVisible(!nomi.isEmpty());
            cerca.setVisible(!righe.isEmpty() && !nomi.isEmpty());
            valuta.setVisible(d.dollaro != null);
            int i = era == null ? -1 : righe.indexOf(era);
            if (i >= 0) {
                int r = tabella.convertRowIndexToView(i);
                if (r >= 0) tabella.setRowSelectionInterval(r, r);
            }
            if (letto.getText().isEmpty()) letto.setText(Aiuto());
            riempimento = false;
            Mostra();
        }

        private void Filtra(int quale) {
            ordine.setRowFilter(quale == 0 ? null : new RowFilter<DefaultTableModel, Integer>() {
                @Override
                public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> r) {
                    return righe.get(r.getIdentifier()).gamba() == d.gambe.get(quale - 1);
                }
            });
            Mostra();
        }

        Prezzo PrezzoScelto() {
            int r = tabella.getSelectedRow();
            return r < 0 ? null : righe.get(tabella.convertRowIndexToModel(r));
        }

        private Scritto ScrittoAdesso() {
            int m = 0;
            for (int i = 0; i < modi.length; i++) if (modi[i].isSelected()) m = i;
            return d.Leggi(importo.getText(), m == 0 ? null : una.get(m - 1), d.dollaro != null && valuta.getSelectedIndex() == 1);
        }

        /** Vale zero, e va confermato come ogni altro prezzo. */
        private void Zero() {
            modi[0].setSelected(true);
            importo.setText("0");
        }

        /** Un importo scritto prende il posto della riga scelta. */
        private void Letto() {
            if (riempimento) return;
            Scritto s = ScrittoAdesso();
            if (s != null && tabella.getSelectedRow() >= 0) {
                riempimento = true;
                tabella.clearSelection();
                riempimento = false;
            }
            letto.setText(s == null ? Aiuto() : d.Racconta(s) + (s.Buono() && FormatoNumeri.Dubbio(importo.getText()) ? "\nSe intendevi " + FormatoNumeri.SenzaPunto(importo.getText()) + ", scrivilo senza punto." : ""));
            letto.setForeground(s != null && !s.Buono() ? Principale_GiacenzeaData_Maschera.Arancio() : MascheraUI.ColoreSecondario());
            Mostra();
        }

        /** La scelta a destra: la riga, l'importo scritto o niente. */
        private void Mostra() {
            Prezzo p = PrezzoScelto();
            Scritto s = p != null ? null : ScrittoAdesso();
            scelta = p != null ? p.Scegli() : s != null && s.Buono() ? d.Scegli(s) : null;
            valoreScelto = p != null ? p.valore() : scelta != null ? s.valore() : null;
            boolean gia = p != null && d.InUso(p);
            usa.setEnabled(scelta != null && !gia);
            String sopra = scelta == null ? "Il prezzo di adesso" : p != null ? gia ? "Il prezzo già in uso" : "Il prezzo che hai scelto" : "Il prezzo che hai scritto";
            String quanto = scelta != null ? Principale_TransazioniVista.Euro(valoreScelto) : d.Manca() ? "Manca" : Principale_TransazioniVista.Euro(d.adesso);
            String sotto = p != null ? p.Racconto() + "." : scelta != null ? d.Manca() ? "Scritto a mano, prima mancava." : "Scritto a mano, al posto di " + Principale_TransazioniVista.Euro(d.adesso) + "."
                    : "Scegli una riga, o scrivi tu l'importo.";
            JLabel g = Grande(quanto, 9f);
            Metti(scelto, 3, Pronti(List.of(MascheraUI.EtichettaPiccola(sopra), g, Spento(sotto))));
            scelto.revalidate();
            scelto.repaint();
            attesa.restart();
        }

        private static List<JComponent> Pronti(List<JComponent> l) {
            for (JComponent c : l) ImportUI.Pronto(c);
            return l;
        }

        private void MettiEffetto(List<JComponent> l) {
            schedaEffetto.setVisible(!l.isEmpty());
            Metti(effetto, 9, Pronti(l));
            effetto.revalidate();
            effetto.repaint();
        }

        /** I numeri li calcola il motore: con un archivio grande su un computer lento partono da un pulsante. */
        void MostraEffetto(boolean richiesto) {
            attesa.stop();
            if (d.uso == Uso.MASCHERA) {
                MettiEffetto(List.of(Spento("Il prezzo va nella maschera del movimento.\nResta scritto quando la salvi.")));
                return;
            }
            if (d.uso == Uso.MONETA) {
                MettiEffetto(List.of(Spento(d.dove)));
                return;
            }
            if (scelta == null || Principale.MappaCryptoWallet.get(d.id) == null) {
                MettiEffetto(List.of());
                return;
            }
            if (valoreScelto.compareTo(d.adesso) == 0 && !d.Manca()) {
                MettiEffetto(List.of(Spento("Il valore è lo stesso di adesso, quindi non cambia niente.")));
                return;
            }
            if (!richiesto && Principale_PrezzoVista.DurataPrevista() > Principale_PrezzoVista.DA_SOLA) {
                long s = Math.max(1, Math.round(Principale_PrezzoVista.DurataPrevista() / 1000.0));
                MettiEffetto(List.of(Spento("Ci vuole circa " + (s == 1 ? "un secondo" : s + " secondi") + ", e intanto la finestra resta ferma."),
                        Pulsante("Calcola che cosa cambia", "Calcolatrice", false, () -> MostraEffetto(true))));
                return;
            }
            Cursor prima = getCursor();
            setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            try {
                MettiEffetto(Numeri(d.id, Principale_PrezzoVista.Prova(d.id, Principale_PrezzoVista.Campi(scelta)), presentatiRt, presentatiRw, "Con questo prezzo"));
            } finally {
                setCursor(prima);
            }
        }

        private void Usa() {
            if (scelta == null || !usa.isEnabled()) return;
            //se il numero non è quello letto fino a qui, prima si rivede che cosa cambia
            if (PrezzoScelto() == null && NumeroDubbio.Chiarisci(importo, modi[0].isSelected(), this) != NumeroDubbio.Esito.COME_LETTO) return;
            //riscrivere il campo fa ripartire la prova, che a finestra chiusa non serve
            attesa.stop();
            azioni.Usa(scelta);
        }

        /** Il testo del prezzo scelto e del suo effetto, per i test. */
        JPanel Scelto() {
            return scelto;
        }

        JPanel Effetto() {
            return effetto;
        }
    }

    /**
     * Che cosa cambia nelle plusvalenze, in una tabellina e in frasi.
     *
     * @param con come comincia la frase sugli anni già presentati, per esempio {@code Con questo prezzo}
     */
    static List<JComponent> Numeri(String id, Effetto e, List<String> presentatiRt, List<String> presentatiRw, String con) {
        List<JComponent> l = new ArrayList<>();
        String anno = Principale.MappaCryptoWallet.get(id)[1].substring(0, 4);
        List<String> anni = e.Anni();
        if (e.Niente()) l.add(Spento("Le plusvalenze non cambiano."));
        else {
            List<String[]> r = new ArrayList<>();
            r.add(new String[] {"", "Adesso", "Dopo"});
            if (e.prima().compareTo(e.dopo()) != 0) r.add(new String[] {"Movimento", Principale_TransazioniVista.Euro(e.prima()), Principale_TransazioniVista.Euro(e.dopo())});
            for (String a : anni) {
                Anno(r, "Anno " + a, a, e.plus());
                Anno(r, "Derivati " + a, a, e.derivati());
            }
            if (r.size() > 1) l.add(Tabellina(r, -1));
            if (!e.altri().isEmpty()) {
                Principale_PrezzoVista.Altro x = e.altri().get(0);
                String[] v = Principale.MappaCryptoWallet.get(x.id());
                l.add(EffettoSpostamento.Fatto(e.altri().size() == 1 ? "Cambia anche un altro movimento" : "Cambiano anche altri " + Principale_TransazioniVista.Numero(e.altri().size()) + " movimenti",
                        (e.altri().size() == 1 ? "" : "Il primo: ") + Principale_TransazioniVista.Titolo(v) + ", " + Principale_PrestitiVista.Giorno(v[1]) + ", da " + Principale_TransazioniVista.Euro(x.prima()) + " a "
                                + Principale_TransazioniVista.Euro(x.dopo()) + "."));
            }
            if (anni.isEmpty()) l.add(Spento("Il totale di ogni anno resta com'è."));
        }
        List<String> rt = presentatiRt.stream().filter(anni::contains).toList();
        if (!rt.isEmpty()) l.add(Avviso("Hai già presentato " + Principale_GruppiVista.Elenco(rt), con + " la plusvalenza " + (rt.size() == 1 ? "di quell'anno" : "di quegli anni") + " non è più quella."));
        else if (presentatiRw.contains(anno)) l.add(Avviso("Hai già presentato il W/RW del " + anno, con + " i suoi valori possono cambiare."));
        return l;
    }

    private static void Anno(List<String[]> righe, String nome, String anno, List<java.util.TreeMap<String, BigDecimal>> l) {
        BigDecimal a = l.get(0).getOrDefault(anno, BigDecimal.ZERO), b = l.get(1).getOrDefault(anno, BigDecimal.ZERO);
        if (a.compareTo(b) != 0) righe.add(new String[] {nome, Principale_TransazioniVista.Euro(a), Principale_TransazioniVista.Euro(b)});
    }

    private static JComponent Avviso(String titolo, String testo) {
        JPanel p = Bordo(0, 1);
        JTextArea t = Titolone(titolo, 0f);
        t.setForeground(Principale_GiacenzeaData_Maschera.Arancio());
        p.add(t, BorderLayout.NORTH);
        p.add(GUI_Dashboard.TestoACapo(testo), BorderLayout.CENTER);
        p.setBorder(javax.swing.BorderFactory.createCompoundBorder(javax.swing.BorderFactory.createMatteBorder(0, 3, 0, 0, Principale_GiacenzeaData_Maschera.Arancio()), javax.swing.BorderFactory.createEmptyBorder(1, 9, 1, 0)));
        return p;
    }
}
