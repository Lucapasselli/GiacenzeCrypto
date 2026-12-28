package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Point;
import java.time.LocalDate;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Il comando del periodo (25/12/2026): un pulsante con il nome del periodo, le frecce per quello vicino e un riquadro con anni, mesi e due date. Sta
 * nelle sole pagine che usano il periodo, <i>Transazioni</i> e le due di Crypto.com: tutte muovono <b>lo stesso</b> periodo, che vive in
 * {@code Principale} ({@code CDC_DataIniziale} e {@code CDC_DataFinale}). Le regole sono in {@link Principale_Periodo}.
 */
final class GUI_Periodo extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final int ANNI_PER_RIGA = 6;

    private final transient Supplier<Principale_Periodo> adesso;
    private final transient Supplier<Map<YearMonth, Integer>> righe;
    private final transient Consumer<Principale_Periodo> scegli;
    private final String nota;
    private final JButton prima = new JButton(), scelta = new JButton(), dopo = new JButton();

    /**
     * @param adesso il periodo scelto
     * @param righe quante righe ha ogni mese nella pagina in cui sta il comando
     * @param scegli applica un periodo nuovo
     * @param nota dove vale il periodo, una frase per riga
     */
    GUI_Periodo(Supplier<Principale_Periodo> adesso, Supplier<Map<YearMonth, Integer>> righe, Consumer<Principale_Periodo> scegli, String nota) {
        super(new FlowLayout(FlowLayout.LEFT, 0, 0));
        this.adesso = adesso;
        this.righe = righe;
        this.scegli = scegli;
        this.nota = nota;
        setOpaque(false);
        String[] posti = {"first", "middle", "last"};
        int i = 0;
        for (JButton b : List.of(prima, scelta, dopo)) {
            b.putClientProperty("JButton.buttonType", "square");
            b.putClientProperty("JButton.segmentPosition", posti[i++]);
            add(b);
        }
        scelta.setIconTextGap(8);
        prima.addActionListener(e -> Vai(false));
        dopo.addActionListener(e -> Vai(true));
        scelta.addActionListener(e -> ApriScelta());
        scelta.setToolTipText("Scegli un anno, un mese o due date");
        Icone();
        Aggiorna();
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (scelta != null) SwingUtilities.invokeLater(this::Icone);
    }

    /** Segue il nome del periodo: chi lo mette in una riga gli darebbe per sempre la misura del primo. */
    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    private void Icone() {
        java.awt.Color k = UIManager.getColor("Button.foreground");
        prima.setIcon(Icone.Svg("ChevronSinistra", 16, k));
        dopo.setIcon(Icone.Svg("ChevronDestra", 16, k));
        scelta.setIcon(Icone.Svg("Calendario", 18, k));
        scelta.setFont(UIManager.getFont("Button.font").deriveFont(java.awt.Font.BOLD));
    }

    private static int UltimoAnno(Map<YearMonth, Integer> mesi) {
        int u = Year.now().getValue();
        for (YearMonth m : mesi.keySet()) u = Math.max(u, m.getYear());
        return u;
    }

    /** Rilegge il periodo: va chiamato da chi lo cambia, qualunque sia la strada (frecce, filtri, Dashboard, errori). */
    void Aggiorna() {
        Principale_Periodo p = adesso.get();
        scelta.setText(p == null ? "Scegli il periodo" : p.Nome());
        int ultimo = UltimoAnno(righe.get());
        Freccia(prima, p == null ? null : p.Vicino(false, ultimo));
        Freccia(dopo, p == null ? null : p.Vicino(true, ultimo));
        scelta.setPreferredSize(null);
        scelta.setPreferredSize(new Dimension(scelta.getPreferredSize().width + 8, 30));
        prima.setPreferredSize(new Dimension(28, 30));
        dopo.setPreferredSize(new Dimension(28, 30));
        revalidate();
        repaint();
    }

    private static void Freccia(JButton b, Principale_Periodo dove) {
        b.setEnabled(dove != null);
        b.setToolTipText(dove == null ? null : "Vai a " + dove.Nome());
        b.getAccessibleContext().setAccessibleName(dove == null ? "Nessun altro periodo" : "Vai a " + dove.Nome());
    }

    private void Vai(boolean avanti) {
        Principale_Periodo p = adesso.get(), n = p == null ? null : p.Vicino(avanti, UltimoAnno(righe.get()));
        if (n != null) scegli.accept(n);
    }

    // ------------------------------------------------------------------------------------------------ riquadro

    private void ApriScelta() {
        if (FinestraLeggera.AppenaChiusa()) return;
        Point p = new Point(0, getHeight() + 4);
        SwingUtilities.convertPointToScreen(p, this);
        Riquadro r = new Riquadro();
        r.finestra = new FinestraLeggera(SwingUtilities.getWindowAncestor(this), "Periodo", r);
        r.finestra.Apri(p);
    }

    /** Il contenuto del riquadro. Un anno, un mese o <i>Tutto</i> si applicano con un clic, le due date con il loro pulsante. */
    private final class Riquadro extends JPanel {

        private static final long serialVersionUID = 1L;
        private transient FinestraLeggera finestra;
        private final Map<YearMonth, Integer> mesi = new TreeMap<>(righe.get());
        private final Principale_Periodo scelto = adesso.get();
        private int annoDeiMesi = scelto == null ? Year.now().getValue() : scelto.al().getYear();
        private final JPanel griglia = new JPanel(new GridLayout(2, 6, 6, 6));
        private final javax.swing.JLabel titoloMesi = MascheraUI.EtichettaPiccola(" ");
        private final JButton annoPrima = new JButton(), annoDopo = new JButton();
        private final SelettoreData dal = new SelettoreData(), al = new SelettoreData();
        /** La sua riga c'è sempre, anche vuota: allungare il riquadro aperto ne sbaglia la posizione con certi gestori di finestre (X11). */
        private final javax.swing.JLabel errore = new javax.swing.JLabel(" ");

        Riquadro() {
            super(new BorderLayout());
            setOpaque(false);
            griglia.setOpaque(false);
            JTextArea dove = GUI_Dashboard.TestoACapo(nota);
            dove.setForeground(MascheraUI.ColoreSecondario());
            errore.setForeground(SezioniUI.Colore.ROSSO.Da());
            JPanel tutto = MascheraUI.Colonna(9, SchedaUI.Grande("Quale periodo vuoi vedere", 2f), Anni(), TestaMesi(), griglia, MascheraUI.EtichettaPiccola("Oppure due date"), Date(), errore, dove);
            add(tutto, BorderLayout.CENTER);
            Mesi();
        }

        private void Applica(Principale_Periodo p) {
            finestra.dispose();
            scegli.accept(p);
        }

        private JComponent Anni() {
            Map<Integer, Integer> perAnno = Principale_Periodo.PerAnno(mesi);
            //anche l'anno in corso e quello scelto, che possono non avere righe
            perAnno.putIfAbsent(Year.now().getValue(), 0);
            if (scelto != null && scelto.AnniInteri() && scelto.dal().getYear() == scelto.al().getYear()) perAnno.putIfAbsent(scelto.al().getYear(), 0);
            JPanel g = new JPanel(new GridLayout(0, ANNI_PER_RIGA, 6, 6));
            g.setOpaque(false);
            ButtonGroup uno = new ButtonGroup();
            perAnno.forEach((a, n) -> {
                Principale_Periodo p = Principale_Periodo.Anno(a);
                JToggleButton b = Scheggia("" + a, n, p.equals(scelto));
                b.setName("periodo.anno." + a);
                b.addActionListener(e -> Applica(p));
                uno.add(b);
                g.add(b);
            });
            if (!mesi.isEmpty()) {
                List<YearMonth> l = new ArrayList<>(mesi.keySet());
                Principale_Periodo p = new Principale_Periodo(LocalDate.of(l.get(0).getYear(), 1, 1), LocalDate.of(l.get(l.size() - 1).getYear(), 12, 31));
                JToggleButton b = Scheggia("Tutto", mesi.values().stream().mapToInt(Integer::intValue).sum(), p.equals(scelto) && perAnno.size() > 1);
                b.setName("periodo.tutto");
                b.setToolTipText("Dal " + FunzioniDate.DataItaliana(p.dal().toString()) + " al " + FunzioniDate.DataItaliana(p.al().toString()));
                b.addActionListener(e -> Applica(p));
                uno.add(b);
                g.add(b);
            }
            return g;
        }

        private JComponent TestaMesi() {
            java.awt.Color k = MascheraUI.ColoreSecondario();
            annoPrima.setIcon(Icone.Svg("ChevronSinistra", 14, k));
            annoDopo.setIcon(Icone.Svg("ChevronDestra", 14, k));
            for (JButton b : List.of(annoPrima, annoDopo)) {
                b.putClientProperty("JButton.buttonType", "toolBarButton");
                b.setMargin(new java.awt.Insets(1, 2, 1, 2));
            }
            annoPrima.setToolTipText("I mesi dell'anno prima");
            annoDopo.setToolTipText("I mesi dell'anno dopo");
            annoPrima.addActionListener(e -> {
                annoDeiMesi--;
                Mesi();
            });
            annoDopo.addActionListener(e -> {
                annoDeiMesi++;
                Mesi();
            });
            JPanel f = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            f.setOpaque(false);
            f.add(titoloMesi);
            f.add(javax.swing.Box.createHorizontalStrut(6));
            f.add(annoPrima);
            f.add(annoDopo);
            return f;
        }

        private void Mesi() {
            titoloMesi.setText("Un mese solo del " + annoDeiMesi);
            annoPrima.setEnabled(mesi.keySet().stream().anyMatch(m -> m.getYear() < annoDeiMesi));
            annoDopo.setEnabled(annoDeiMesi < UltimoAnno(mesi));
            griglia.removeAll();
            for (int i = 1; i <= 12; i++) {
                YearMonth m = YearMonth.of(annoDeiMesi, i);
                Principale_Periodo p = Principale_Periodo.Mese(m);
                JToggleButton b = Scheggia(Principale_Periodo.NomeMese(i).substring(0, 3), -1, p.equals(scelto));
                b.setName("periodo.mese." + i);
                int n = mesi.getOrDefault(m, 0);
                b.setEnabled(n > 0 || p.equals(scelto));
                b.setToolTipText(n > 0 ? p.Nome() + ", " + Quante(n) : null);
                b.addActionListener(e -> Applica(p));
                griglia.add(b);
            }
            griglia.revalidate();
            griglia.repaint();
        }

        private static String Quante(int n) {
            return n == 1 ? "1 movimento" : Principale_SituazioneImport.Numero(n) + " movimenti";
        }

        private JToggleButton Scheggia(String testo, int quante, boolean si) {
            JToggleButton b = new JToggleButton(quante < 0 ? testo : "<html><center><b>" + testo + "</b><br><small>" + Principale_SituazioneImport.Numero(quante) + "</small></center></html>", si);
            b.putClientProperty("FlatLaf.style", "arc: 8; margin: 3,4,3,4; background: " + SchedaUI.Esa(MascheraUI.ColoreScheda()) + "; selectedBackground: "
                    + SchedaUI.Esa(SchedaUI.Misto(MascheraUI.ColoreScheda(), GUI_Menu.Blu(), com.formdev.flatlaf.FlatLaf.isLafDark() ? 0.68 : 0.86)));
            b.setPreferredSize(new Dimension(80, quante < 0 ? 30 : 46));
            if (quante >= 0) b.setToolTipText(Quante(quante));
            return b;
        }

        private JComponent Date() {
            for (SelettoreData s : List.of(dal, al)) {
                s.setPreferredSize(new Dimension(124, 32));
                ((javax.swing.JTextField) s.getDateEditor().getUiComponent()).setFont(UIManager.getFont("TextField.font"));
            }
            if (scelto != null) {
                dal.setDate(Data(scelto.dal()));
                al.setDate(Data(scelto.al()));
            }
            JButton ok = SezioniUI.Bottone("Applica le date", "Conferma", "Mostra i giorni fra le due date, comprese");
            SchedaUI.Primario(ok, "Applica le date", "Conferma", null);
            ok.setPreferredSize(SchedaUI.Largo(ok, 164, 32));
            ok.setName("periodo.applica");
            ok.addActionListener(e -> ApplicaDate());
            JPanel f = SchedaUI.Bordo(10, 0), campi = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)), destra = new JPanel(new BorderLayout());
            campi.setOpaque(false);
            campi.add(MascheraUI.Campo("Dal", dal));
            campi.add(javax.swing.Box.createHorizontalStrut(10));
            campi.add(MascheraUI.Campo("Al", al));
            destra.setOpaque(false);
            destra.add(ok, BorderLayout.SOUTH);
            f.add(campi, BorderLayout.WEST);
            f.add(destra, BorderLayout.EAST);
            return f;
        }

        private void ApplicaDate() {
            //il campo passa la data al selettore quando perde il fuoco, e il clic sul pulsante non sempre arriva dopo
            LocalDate a = Giorno(dal), b = Giorno(al);
            String x = a == null || b == null ? "Scrivi tutte e due le date, per esempio 01/03/2026." : b.isBefore(a) ? "La seconda data viene prima della prima." : "";
            if (x.isEmpty()) {
                Applica(new Principale_Periodo(a, b));
                return;
            }
            errore.setText(x);
        }

        private static LocalDate Giorno(SelettoreData s) {
            String iso = FunzioniDate.GiornoDigitato(((javax.swing.JTextField) s.getDateEditor().getUiComponent()).getText());
            return iso.isEmpty() ? null : LocalDate.parse(iso);
        }

        private static Date Data(LocalDate g) {
            return Date.from(g.atStartOfDay(ZoneId.systemDefault()).toInstant());
        }
    }
}
