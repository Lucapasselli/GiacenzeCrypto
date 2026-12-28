package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_GruppiWalletRW.*;

import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Cambio;
import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Gruppo;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * «Da un certo giorno è cambiato qualcosa» della pagina <i>Gruppi wallet</i>: si dice che cosa e da quando, e i periodi si dividono da soli
 * ({@link Principale_GruppiVista#Dividi}). Mostra prima come diventano, e quali anni del W/RW cambiano. Non scrive niente.
 */
final class GUI_DividiPeriodo extends JDialog {

    private static final long serialVersionUID = 1L;

    private transient List<String[]> risposta;

    /** @return i periodi del gruppo dopo il cambiamento, {@code null} se l'utente ha rinunciato */
    static List<String[]> Chiedi(Window owner, Gruppo g, List<String> presentati) {
        GUI_DividiPeriodo d = new GUI_DividiPeriodo(owner, g, presentati);
        d.setVisible(true);
        return d.risposta;
    }

    private GUI_DividiPeriodo(Window owner, Gruppo g, List<String> presentati) {
        super(owner, "Dividi un periodo", ModalityType.APPLICATION_MODAL);
        Pannello p = new Pannello(g, presentati, LocalDate.now(), () -> ImportUI.Riadatta(this));
        JButton annulla = ImportUI.Pulsante("Annulla", "Annulla", false, 38, this::dispose);
        p.dividi.addActionListener(e -> {
            risposta = p.Risposta();
            if (risposta != null) dispose();
        });
        p.add(ImportUI.Pronto(ImportUI.Piede(null, annulla, p.dividi)), BorderLayout.SOUTH);
        getRootPane().setDefaultButton(p.dividi);
        ImportUI.PreparaSuMisura(this, p, 680, owner);
        SwingUtilities.invokeLater(p.scelta.Primo()::requestFocusInWindow);
    }

    /** La domanda senza la finestra. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;

        private final transient Gruppo gruppo;
        private final transient List<String> presentati;
        private final transient LocalDate oggi;
        private final transient Runnable cambiato;
        final SceltaARighe scelta;
        final SelettoreData dal = new SelettoreData(), riapre = new SelettoreData();
        final JComboBox<String> bollo, stato = new JComboBox<>(StatiEsteri.etichetteCombo(""));
        final JTextField identificativo = new JTextField();
        final JCheckBox conto = new JCheckBox("È un vero conto corrente bancario"), haRiaperto = new JCheckBox("Poi ha riaperto");
        final JButton dividi = ImportUI.Pulsante("Dividi il periodo", "Separa", true, 38, () -> { });
        private final JPanel campoDal = MascheraUI.Campo("Dal giorno", dal), campoBollo, campoStato = MascheraUI.Campo("Stato estero", stato), campoIdentificativo = MascheraUI.Campo("Identificativo fiscale", identificativo),
                campoRiapre = MascheraUI.Campo("Riaperto dal giorno", riapre), unaRiga = new JPanel(new GridLayout(0, 2, 14, 10)), dopo = SchedaUI.Bordo(0, 0);
        private boolean pronto;

        Pannello(Gruppo g, List<String> presentati, LocalDate oggi, Runnable cambiato) {
            super(new BorderLayout(0, 14));
            gruppo = g;
            this.presentati = presentati;
            this.oggi = oggi;
            this.cambiato = cambiato;
            setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 20, 14, 20));
            bollo = new JComboBox<>(new String[] {"Lo paghi tu", "È già pagato"});
            campoBollo = MascheraUI.Campo("Da quel giorno il bollo", bollo);
            scelta = new SceltaARighe(List.of(new String[] {"Chi paga il bollo", g.nome() + " ha cominciato a pagarlo, o ha smesso"}, new String[] {"La società o lo Stato", "Il conto è passato a un'altra società. Conta per la liquidità e per l'ISEE"},
                    new String[] {"Il conto è stato chiuso", "Per sempre, o per un po'"}), 0, i -> Mostra());
            unaRiga.setOpaque(false);
            conto.setOpaque(false);
            haRiaperto.setOpaque(false);
            JPanel sopra = ImportUI.InColonna(12, OpzioniUI.Titolone("Che cosa è cambiato in " + g.nome() + "?", 5f), scelta, unaRiga, conto, haRiaperto);
            for (JComponent c : new JComponent[] {campoDal, campoBollo, campoStato, campoIdentificativo, campoRiapre}) unaRiga.add(c);
            ImportUI.Pronto(sopra);
            add(ImportUI.InColonna(12, sopra, dopo), BorderLayout.CENTER);
            for (SelettoreData s : List.of(dal, riapre)) s.addPropertyChangeListener("date", e -> Mostra());
            //di solito si passa da uno all'altro
            bollo.setSelectedIndex(g.DiChiE(oggi.getYear()) == Principale_GruppiVista.Bollo.TUO ? 1 : 0);
            String[] p = g.Societa(oggi);
            if (p != null) conto.setSelected(CONTO_CORRENTE_SI.equals(p[COL_E_CONTO_CORRENTE]));
            bollo.addActionListener(e -> Mostra());
            stato.addActionListener(e -> Mostra());
            haRiaperto.addActionListener(e -> Mostra());
            ImportUI.AlCambiare(identificativo, this::Mostra);
            pronto = true;
            Mostra();
        }

        Cambio Quale() {
            return Cambio.values()[scelta.Scelta()];
        }

        private static LocalDate Data(SelettoreData s) {
            String d = RwDialoghi.leggiData(s);
            return d.isEmpty() ? null : LocalDate.parse(d);
        }

        private void Mostra() {
            if (!pronto) return;
            Cambio c = Quale();
            List<JPanel> campi = new ArrayList<>(List.of(campoDal));
            if (c == Cambio.BOLLO) campi.add(campoBollo);
            if (c == Cambio.SOCIETA) campi.addAll(List.of(campoStato, campoIdentificativo));
            if (c == Cambio.CHIUSO && haRiaperto.isSelected()) campi.add(campoRiapre);
            //la griglia tiene il posto anche di chi non si vede: ci stanno solo quelli che servono, e chi c'è già resta dov'è con il suo fuoco
            if (!List.of(unaRiga.getComponents()).equals(campi)) {
                for (java.awt.Component x : unaRiga.getComponents()) if (!campi.contains(x)) unaRiga.remove(x);
                for (JPanel x : campi) if (x.getParent() != unaRiga) unaRiga.add(x);
            }
            conto.setVisible(c == Cambio.SOCIETA);
            haRiaperto.setVisible(c == Cambio.CHIUSO);
            ((javax.swing.JLabel) campoDal.getComponent(0)).setText(c == Cambio.CHIUSO ? "Chiuso dal giorno" : "Dal giorno");
            Anteprima();
            cambiato.run();
        }

        /** I periodi come diventerebbero, {@code null} se manca una data. */
        private List<String[]> Nuovi() {
            LocalDate d = Data(dal), r = haRiaperto.isSelected() ? Data(riapre) : null;
            Cambio c = Quale();
            if (d == null || c == Cambio.CHIUSO && haRiaperto.isSelected() && r == null) return null;
            return Principale_GruppiVista.Dividi(gruppo, c, d, r, x -> {
                if (c == Cambio.BOLLO) x[COL_BOLLO] = bollo.getSelectedIndex() == 1 ? BOLLO_SI : BOLLO_NO;
                else {
                    x[COL_STATO_ESTERO] = StatiEsteri.codiceDaEtichetta(String.valueOf(stato.getSelectedItem()));
                    x[COL_IDENT_FISCALE] = identificativo.getText().trim();
                    x[COL_E_CONTO_CORRENTE] = conto.isSelected() ? CONTO_CORRENTE_SI : "";
                    //la nota e la fonte parlavano dell'altra società
                    x[COL_NOTE_FISCALI] = "";
                    x[COL_FONTE_FISCALE] = "";
                }
            });
        }

        private String NonVa(List<String[]> l) {
            LocalDate d = Data(dal), r = haRiaperto.isSelected() ? Data(riapre) : null;
            if (Quale() == Cambio.CHIUSO && r != null && !r.isAfter(d)) return "Il giorno in cui ha riaperto viene prima della chiusura.";
            if (Quale() == Cambio.SOCIETA && StatiEsteri.codiceDaEtichetta(String.valueOf(stato.getSelectedItem())).isEmpty()) return "Scegli lo Stato estero.";
            if (identificativo.getText().trim().length() > MAX_IDENT_ISEE && Quale() == Cambio.SOCIETA) return "L'identificativo fiscale ha al massimo " + MAX_IDENT_ISEE + " caratteri.";
            return Principale_GruppiVista.NonSiPuo(l);
        }

        private void Anteprima() {
            List<String[]> l = Nuovi();
            List<JComponent> k = new ArrayList<>();
            String no = l == null ? "" : NonVa(l);
            dividi.setEnabled(l != null && no.isEmpty());
            if (l == null) {
                k.add(OpzioniUI.Spento("Scegli il giorno, e qui vedi come diventano i periodi."));
            } else if (!no.isEmpty()) {
                javax.swing.JTextArea t = GUI_Dashboard.TestoACapo(no);
                t.setForeground(Principale_GiacenzeaData_Maschera.Arancio());
                k.add(t);
            } else {
                Gruppo nuovo = gruppo.Con(l);
                k.add(SchedaUI.Grande("Dopo", 0f));
                k.add(new StrisciaPeriodi(nuovo, Data(dal), oggi, null));
                k.add(GUI_Dashboard.TestoACapo(Racconta(nuovo)));
                k.add(OpzioniUI.Spento(Anni(gruppo, nuovo, presentati, oggi)));
            }
            JPanel x = MascheraUI.Colonna(8, k.toArray(JComponent[]::new));
            ImportUI.Pronto(x);
            dopo.removeAll();
            dopo.add(SchedaUI.Riquadro(x, 12), BorderLayout.CENTER);
            dopo.revalidate();
            dopo.repaint();
        }

        private String Racconta(Gruppo nuovo) {
            String giorno = Principale_GruppiVista.Giorno(Data(dal)), prima = Principale_GruppiVista.Giorno(Data(dal).minusDays(1));
            return switch (Quale()) {
                case BOLLO -> "Dal " + giorno + (bollo.getSelectedIndex() == 1 ? " il bollo è già pagato, e quel rigo ha imposta zero." : " il bollo lo paghi tu.");
                case SOCIETA -> "Dal " + giorno + " la liquidità è in " + Principale_GruppiVista.Paese(StatiEsteri.codiceDaEtichetta(String.valueOf(stato.getSelectedItem()))) + ".";
                case CHIUSO -> "Il conto finisce il " + prima + (haRiaperto.isSelected() ? " e ricomincia il " + Principale_GruppiVista.Giorno(Data(riapre)) : "") + ".";
            };
        }

        /** @return {@code null} se manca qualcosa */
        List<String[]> Risposta() {
            return dividi.isEnabled() ? Nuovi() : null;
        }
    }

    /** Che cosa succede ai righi cripto, e se tocca un anno già presentato. */
    static String Anni(Gruppo prima, Gruppo dopo, List<String> presentati, LocalDate oggi) {
        int da = prima.Nasce() == null ? oggi.getYear() : prima.Nasce().getYear();
        List<String> l = Principale_GruppiVista.CheCosaCambia(prima, dopo, da, oggi.getYear());
        if (l.isEmpty()) return "I righi cripto del W/RW non cambiano.";
        List<String> toccati = presentati.stream().filter(a -> l.stream().anyMatch(r -> r.startsWith(a))).toList();
        String testo = "Righi cripto del W/RW " + String.join("\n", l.size() > 4 ? l.subList(l.size() - 4, l.size()) : l);
        if (l.size() > 4) testo += "\nCambiano anche gli anni prima.";
        return testo + (toccati.isEmpty() ? "" : "\nHai già presentato " + Principale_GruppiVista.Elenco(toccati) + ".");
    }
}
