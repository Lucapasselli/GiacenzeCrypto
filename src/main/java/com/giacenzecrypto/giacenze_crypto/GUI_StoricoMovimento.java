package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.OpzioniUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_PrezzoVista.Effetto;
import com.giacenzecrypto.giacenze_crypto.Principale_VersioniVista.Diverso;
import com.giacenzecrypto.giacenze_crypto.Principale_VersioniVista.Passaggio;
import com.giacenzecrypto.giacenze_crypto.Principale_VersioniVista.Ritorno;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;

/**
 * Le versioni precedenti di un movimento in ordine di tempo: a sinistra le modifiche, a destra che cosa è cambiato in quella scelta e come rimetterlo com'era. Le
 * regole sono in {@link Principale_VersioniVista}. Costruita a codice, senza {@code .form}.
 *
 * <p>Le righe di prima sono fotografie: i collegamenti che portano possono indicare movimenti che non ci sono più, quindi qui non si inseguono mai.
 */
public class GUI_StoricoMovimento extends JDialog {

    private static final long serialVersionUID = 1L;

    private boolean cambiato;

    /** Come {@link #Mostra(String, Window, boolean)}, con la possibilità di rimettere. */
    public static boolean Mostra(String ID, Window Proprietario) {
        return Mostra(ID, Proprietario, false);
    }

    /**
     * Apre le versioni precedenti di un movimento.
     *
     * <p>Si legge per lignaggio e non per ID: una versione salvata quando il movimento aveva un altro ID resterebbe fuori, e l'elenco sarebbe incompleto senza dirlo
     * ({@link MovimentiStorico#Versioni} unisce il database e quello che non è ancora salvato).
     *
     * @param solaLettura non si può rimettere niente
     * @return {@code true} se il movimento è cambiato
     */
    static boolean Mostra(String ID, Window Proprietario, boolean solaLettura) {
        if (ID == null || ID.isBlank()) return false;
        List<String[]> Versioni = MovimentiStorico.Versioni(MovimentiStorico.LignaggioDi(ID));
        if (Versioni.isEmpty()) {
            Messaggi.WarningMessage("Versioni precedenti", "Di questo movimento non è stata salvata nessuna versione precedente.", Proprietario);
            return false;
        }
        GUI_StoricoMovimento d = new GUI_StoricoMovimento(ID, Proprietario, solaLettura);
        d.setVisible(true);
        return d.cambiato;
    }

    private GUI_StoricoMovimento(String id, Window owner, boolean solaLettura) {
        super(owner, "Versioni precedenti", ModalityType.APPLICATION_MODAL);
        var archivio = Archivio();
        Pannello p = new Pannello(id, solaLettura, Principale_GruppiVista.Presentati(archivio, Dichiarazioni.Famiglia.RT), Principale_GruppiVista.Presentati(archivio, Dichiarazioni.Famiglia.RW),
                () -> cambiato = true, this::dispose);
        ImportUI.Prepara(this, p, 1120, 660, owner, this::dispose);
        SwingUtilities.invokeLater(p.elenco::requestFocusInWindow);
    }

    /** Il contenuto della finestra, senza la finestra: i test lo costruiscono senza schermo. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;

        /** Una riga dell'elenco: {@code passaggio} è {@code null} per il movimento di adesso e per quello dell'inizio. */
        record Voce(String titolo, String sotto, Passaggio passaggio, boolean adesso) {
        }

        private final String id;
        private final boolean solaLettura;
        private final transient List<String> presentatiRt, presentatiRw;
        private final transient Runnable cambiato;
        private transient List<Passaggio> passaggi = List.of();
        private final DefaultListModel<Voce> voci = new DefaultListModel<>();
        final JList<Voce> elenco = new JList<>(voci);
        final JToggleButton[] viste = {new JToggleButton("Che cosa è cambiato", true), new JToggleButton("Tutto il movimento")};
        private final JPanel selettore = Selettore(viste, i -> Mostra());
        private final JPanel titolo = Bordo(0, 0), centro = Bordo(0, 0), schedaTorna, torna = Bordo(0, 0);
        final JButton chiudi;
        JTable tabella;
        JButton rimetti;

        Pannello(String id, boolean solaLettura, List<String> presentatiRt, List<String> presentatiRw, Runnable cambiato, Runnable chiudi) {
            super(new BorderLayout(0, 12));
            this.id = id;
            this.solaLettura = solaLettura;
            this.presentatiRt = presentatiRt;
            this.presentatiRw = presentatiRw;
            this.cambiato = cambiato;
            this.chiudi = ImportUI.Pulsante("Chiudi", "Annulla", false, 38, chiudi);
            setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));
            String[] v = Principale.MappaCryptoWallet.get(id);
            JLabel sotto = Testuale(MascheraUI.EtichettaPiccola(" "));
            String t = v == null ? id : Principale_TransazioniVista.Titolo(v) + ", " + Principale_DettaglioVista.NomeWallet(v[3]) + ", " + FunzioniDate.DataItaliana(FunzioniDate.DataOraAlSecondo(v));
            sotto.setText(t);
            sotto.setMinimumSize(new Dimension(20, sotto.getPreferredSize().height));
            add(ImportUI.Testata("Versioni precedenti", sotto, ImportUI.DiTestata("Guida", "Libro", "Apre il manuale", () -> DocumentiAiuto.Apri(DocumentiAiuto.DETTAGLIO_MOVIMENTO, "versioni-precedenti"))), BorderLayout.NORTH);

            elenco.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            elenco.setCellRenderer(new Tappa());
            elenco.setBackground(MascheraUI.ColoreScheda());
            JScrollPane a = new JScrollPane(elenco, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            a.setPreferredSize(new Dimension(290, 100));
            schedaTorna = MascheraUI.Scheda("Rimetti com'era prima", torna, null);
            JPanel destra = Bordo(0, 10), dentro = new JPanel(new Pila(10));
            dentro.setOpaque(false);
            dentro.add(centro);
            dentro.add(schedaTorna);
            JPanel scorre = new Colonna();
            scorre.add(dentro, BorderLayout.NORTH);
            JScrollPane b = new JScrollPane(scorre, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            b.setBorder(BorderFactory.createEmptyBorder());
            b.setOpaque(false);
            b.getViewport().setOpaque(false);
            b.getVerticalScrollBar().setUnitIncrement(24);
            destra.add(new DueEstremi(titolo, selettore), BorderLayout.NORTH);
            destra.add(b, BorderLayout.CENTER);
            JPanel mezzo = Bordo(16, 0);
            mezzo.add(a, BorderLayout.WEST);
            mezzo.add(destra, BorderLayout.CENTER);
            add(mezzo, BorderLayout.CENTER);
            add(ImportUI.Piede(null, this.chiudi), BorderLayout.SOUTH);
            ImportUI.Pronto(this);
            ImportUI.MisuraVoci(32, viste);
            elenco.addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting() && elenco.getSelectedIndex() >= 0) Mostra();
            });
            Rileggi();
        }

        private String[] Vivo() {
            return Principale.MappaCryptoWallet.get(id);
        }

        /** Rilegge le versioni e sceglie la modifica più recente. */
        void Rileggi() {
            passaggi = Principale_VersioniVista.Leggi(MovimentiStorico.Versioni(MovimentiStorico.LignaggioDi(id)), Vivo());
            voci.clear();
            voci.addElement(new Voce("Adesso", "Il movimento com'è ora", null, true));
            for (Passaggio p : passaggi) voci.addElement(new Voce(p.Titolo(), p.Quando().substring(0, 16), p, false));
            //con un'unione all'inizio ci sono più movimenti, e li mostra già lei
            if (!passaggi.isEmpty() && !passaggi.get(passaggi.size() - 1).Unione()) voci.addElement(new Voce("Com'era all'inizio", Principale_VersioniVista.Origine(Inizio()), null, false));
            elenco.setSelectedIndex(Math.min(1, voci.size() - 1));
        }

        private String[] Inizio() {
            return passaggi.get(passaggi.size() - 1).prima().get(0);
        }

        private void Mostra() {
            Voce v = elenco.getSelectedValue();
            if (v == null) return;
            Passaggio p = v.passaggio();
            boolean tutto = viste[1].isSelected();
            String frase, quando;
            List<JComponent> l = new ArrayList<>();
            if (p != null) {
                frase = p.Frase();
                quando = p.Quando();
                if (p.Unione()) l.addAll(Unione(p));
                else {
                    List<Diverso> d = tutto && p.dopo() != null ? Principale_VersioniVista.Confronta(p.prima().get(0), p.dopo(), true) : p.Cambiati();
                    if (d.isEmpty()) l.add(Spento(p.dopo() == null ? "Il movimento non c'è più, quindi non si sa che cosa è cambiato." : "In questo passaggio nessuno di questi dati è cambiato."));
                    else l.add(Tabella(List.of("Campo", "Prima", "Dopo"), d.stream().map(x -> new String[] {x.campo().nome, x.prima(), x.dopo()}).toList(), d));
                }
            } else if (v.adesso()) {
                boolean unione = !passaggi.isEmpty() && passaggi.get(passaggi.size() - 1).Unione();
                frase = "Com'è adesso";
                quando = unione ? "Il movimento nato dall'unione" : "Tutto quello che è cambiato dall'inizio";
                List<Diverso> d = Vivo() == null || passaggi.isEmpty() ? List.of() : Principale_VersioniVista.Confronta(unione ? Vivo() : Inizio(), Vivo(), tutto || unione);
                if (d.isEmpty()) l.add(Spento("Il movimento è com'era all'inizio."));
                else if (unione) l.add(Tabella(List.of("Campo", "Valore"), d.stream().map(x -> new String[] {x.campo().nome, x.dopo()}).toList(), d));
                else l.add(Tabella(List.of("Campo", "All'inizio", "Adesso"), d.stream().map(x -> new String[] {x.campo().nome, x.prima(), x.dopo()}).toList(), d));
            } else {
                frase = "Com'era all'inizio";
                quando = v.sotto();
                List<Diverso> d = Principale_VersioniVista.Confronta(Inizio(), Inizio(), true);
                l.add(Tabella(List.of("Campo", "Valore"), d.stream().map(x -> new String[] {x.campo().nome, x.prima()}).toList(), d));
            }
            selettore.setVisible(p != null ? !p.Unione() : v.adesso() && !passaggi.isEmpty() && !passaggi.get(passaggi.size() - 1).Unione());
            Metti(titolo, 1, Pronti(List.of(Testuale(Grande(frase, 3f)), Testuale(MascheraUI.EtichettaPiccola(quando)))));
            Metti(centro, 10, l);
            MostraTorna(p);
            revalidate();
            repaint();
        }

        private static List<JComponent> Pronti(List<JComponent> l) {
            for (JComponent c : l) ImportUI.Pronto(c);
            return l;
        }

        /** Le righe di partenza di un'unione, e quello che ne è nato. */
        private List<JComponent> Unione(Passaggio p) {
            List<String[]> r = new ArrayList<>();
            for (String[] v : p.prima()) r.add(Riga(v));
            JComponent dopo = p.dopo() == null ? null : Movimenti(List.<String[]>of(Riga(p.dopo())));
            JComponent prima = Movimenti(r);
            JComponent nota = ImportUI.Pronto(Spento("I movimenti di partenza non ci sono più nell'archivio, qui ne resta la copia."));
            return dopo == null ? List.of(prima, nota) : List.of(prima, ImportUI.Pronto(Grande("Dopo l'unione", 0f)), dopo, nota);
        }

        /** Qualche movimento in poche colonne. Quella di una moneta che non c'è mai non si mostra. */
        private JComponent Movimenti(List<String[]> righe) {
            List<String> titoli = List.of("Data e ora", "Operazione", "Esce", "Entra", "Valore");
            int[] larghe = {190, 170, 130, 130, 100};
            int[] colonne = java.util.stream.IntStream.range(0, 5).filter(c -> righe.stream().anyMatch(r -> !r[c].isBlank())).toArray();
            JComponent k = Tabella(java.util.Arrays.stream(colonne).mapToObj(titoli::get).toList(), righe.stream().map(r -> java.util.Arrays.stream(colonne).mapToObj(c -> r[c]).toArray(String[]::new)).toList(), null);
            for (int i = 0; i < colonne.length; i++) tabella.getColumnModel().getColumn(i).setPreferredWidth(larghe[colonne[i]]);
            return k;
        }

        private static String[] Riga(String[] v) {
            var valore = Principale_TransazioniVista.NumeroDi(v[15]);
            return new String[] {FunzioniDate.DataItaliana(FunzioniDate.DataOraAlSecondo(v)), Principale_TransazioniVista.Tipo(v[5]), Principale_TransazioniVista.Gamba(v, true, false), Principale_TransazioniVista.Gamba(v, false, false),
                valore == null ? "" : Principale_TransazioniVista.Euro(valore)};
        }

        /** Una tabella alta quanto le sue righe, che va a capo. {@code diversi} serve a mettere in grassetto i campi cambiati, {@code null} se non è un confronto. */
        private JComponent Tabella(List<String> titoli, List<String[]> righe, List<Diverso> diversi) {
            DefaultTableModel m = new DefaultTableModel(titoli.toArray(), 0) {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(int riga, int colonna) {
                    return false;
                }
            };
            for (String[] r : righe) m.addRow(r);
            boolean confronto = titoli.size() == 3;
            tabella = TabellaCampi.Crea(m, r -> confronto && diversi != null && !diversi.get(r).prima().equals(diversi.get(r).dopo()));
            if (diversi != null) {
                tabella.getColumnModel().getColumn(0).setPreferredWidth(190);
                tabella.getColumnModel().getColumn(0).setMaxWidth(240);
            }
            return TabellaCampi.InRiquadro(tabella);
        }

        private void MostraTorna(Passaggio p) {
            rimetti = null;
            if (p == null || solaLettura) {
                schedaTorna.setVisible(false);
                return;
            }
            Ritorno r = Principale_VersioniVista.Torna(p, Vivo());
            schedaTorna.setVisible(!p.Unione());
            if (!r.Possibile()) {
                Metti(torna, 10, Pronti(List.of(Spento(r.motivo()))));
                return;
            }
            rimetti = ImportUI.Pulsante(r.Pulsante(), "Ripristina", false, 36, () -> Rimetti(r));
            JPanel pulsante = Bordo(0, 0), effetto = Bordo(0, 0);
            pulsante.add(rimetti, BorderLayout.WEST);
            Metti(torna, 10, List.of(ImportUI.Pronto(GUI_Dashboard.TestoACapo(Spiega(r))), effetto, ImportUI.Pronto(pulsante)));
            boolean conta = r.campi().stream().anyMatch(c -> c != Principale_VersioniVista.Campo.NOTE && c != Principale_VersioniVista.Campo.FONTE);
            if (!conta) Metti(effetto, 6, Pronti(List.of(Spento("Le plusvalenze non cambiano."))));
            else if (Principale_PrezzoVista.DurataPrevista() <= Principale_PrezzoVista.DA_SOLA) Prova(effetto, r.valori());
            else Metti(effetto, 6, Pronti(List.of(Pulsante("Calcola che cosa cambia", "Calcolatrice", false, () -> Prova(effetto, r.valori())))));
        }

        private static String Spiega(Ritorno r) {
            List<String> n = r.campi().stream().map(c -> switch (c) {
                case ESCE -> "la quantità che esce";
                case ENTRA -> "la quantità che entra";
                case VALORE -> "il valore";
                case FONTE -> "la fonte del prezzo";
                default -> "le note";
            }).toList();
            boolean uno = n.size() == 1 && !n.get(0).equals("le note");
            String t = n.size() == 1 ? n.get(0) : String.join(", ", n.subList(0, n.size() - 1)) + " e " + n.get(n.size() - 1);
            return (uno ? "Torna " : "Tornano ") + t + " di prima.\nIl resto del movimento non si tocca, e questa modifica resta nell'elenco.";
        }

        private void Prova(JPanel dove, Map<Integer, String> valori) {
            Cursor prima = getCursor();
            setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            try {
                Effetto e = Principale_PrezzoVista.Prova(id, valori);
                Metti(dove, 8, Pronti(GUI_ModificaPrezzo.Numeri(id, e, presentatiRt, presentatiRw, "Rimettendolo com'era")));
            } finally {
                setCursor(prima);
            }
            revalidate();
            repaint();
        }

        private void Rimetti(Ritorno r) {
            String[] v = Vivo();
            if (v == null) return;
            Principale_VersioniVista.Rimetti(v, r);
            Principale.TabellaCryptodaAggiornare = true;
            cambiato.run();
            Rileggi();
        }
    }

    /** Una tappa della linea del tempo. */
    private static final class Tappa extends JPanel implements ListCellRenderer<Pannello.Voce> {
        private static final long serialVersionUID = 1L;
        private static final int X = 18;
        private final JLabel titolo = Testuale(Grande(" ", 0f)), sotto = Testuale(MascheraUI.EtichettaPiccola(" "));
        private boolean primo, ultimo, acceso;

        Tappa() {
            super(new BorderLayout(0, 1));
            setBorder(BorderFactory.createEmptyBorder(8, 36, 8, 8));
            add(titolo, BorderLayout.NORTH);
            add(sotto, BorderLayout.CENTER);
            ImportUI.Pronto(this);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Pannello.Voce> l, Pannello.Voce v, int i, boolean scelta, boolean fuoco) {
            titolo.setText(v.titolo());
            sotto.setText(v.sotto());
            primo = i == 0;
            ultimo = i == l.getModel().getSize() - 1;
            acceso = scelta || primo;
            setBackground(scelta ? Misto(MascheraUI.ColoreScheda(), Accento(), 0.82) : MascheraUI.ColoreScheda());
            titolo.setForeground(UIManager.getColor("Label.foreground"));
            return this;
        }

        /** Largo quanto l'elenco: un testo lungo si accorcia. */
        @Override
        public Dimension getPreferredSize() {
            return new Dimension(200, super.getPreferredSize().height);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int y = getHeight() / 2;
            g.setColor(MascheraUI.ColoreBordo());
            g.setStroke(new BasicStroke(2f));
            g.drawLine(X, primo ? y : 0, X, ultimo ? y : getHeight());
            Color c = acceso ? Accento() : MascheraUI.ColoreSecondario();
            g.setColor(c);
            g.fillOval(X - 5, y - 5, 11, 11);
            g.dispose();
        }
    }
}
