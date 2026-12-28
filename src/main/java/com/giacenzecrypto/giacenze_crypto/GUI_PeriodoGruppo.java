package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_GruppiWalletRW.*;

import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Gruppo;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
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
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Un periodo di un gruppo wallet, da scrivere o da cambiare: solo i campi che servono al suo tipo. Il progressivo lo tiene il programma, e i valori scritti a mano
 * nelle versioni vecchie restano dove sono. Un periodo proposto dal programma e non toccato resta del programma. Non scrive niente: dà i periodi del gruppo come
 * diventano.
 */
final class GUI_PeriodoGruppo extends JDialog {

    private static final long serialVersionUID = 1L;

    private transient List<String[]> risposta;

    /**
     * @param periodo una riga di {@link Gruppo#periodi()}, o una nuova ({@link Principale_GruppiVista#Nuovo})
     * @return i periodi del gruppo dopo la modifica, {@code null} se l'utente ha rinunciato o non ha cambiato niente
     */
    static List<String[]> Chiedi(Window owner, Gruppo g, String[] periodo, List<String> presentati) {
        GUI_PeriodoGruppo d = new GUI_PeriodoGruppo(owner, g, periodo, presentati);
        d.setVisible(true);
        return d.risposta;
    }

    private GUI_PeriodoGruppo(Window owner, Gruppo g, String[] periodo, List<String> presentati) {
        super(owner, "Periodo di " + g.nome(), ModalityType.APPLICATION_MODAL);
        Pannello p = new Pannello(g, periodo, presentati, LocalDate.now(), () -> ImportUI.Riadatta(this));
        JButton annulla = ImportUI.Pulsante("Annulla", "Annulla", false, 38, this::dispose), elimina = ImportUI.Pulsante("Elimina il periodo", "Cestino", false, 38, () -> {
            risposta = p.Senza();
            dispose();
        });
        elimina.setVisible(!p.nuovo);
        p.salva.addActionListener(e -> {
            if (!p.Cambiato()) dispose();
            else if ((risposta = p.Risposta()) != null) dispose();
        });
        p.add(ImportUI.Pronto(ImportUI.Piede(null, elimina, annulla, p.salva)), BorderLayout.SOUTH);
        getRootPane().setDefaultButton(p.salva);
        ImportUI.PreparaSuMisura(this, p, 720, owner);
    }

    /** I campi senza la finestra. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;

        private final transient Gruppo gruppo;
        private final String[] prima;
        private final transient List<String> presentati;
        private final transient LocalDate oggi;
        private final transient Runnable cambiato;
        private final int indice;
        private final boolean cripto;
        final boolean nuovo;
        final SelettoreData comincia = new SelettoreData(), finisce = new SelettoreData();
        final JComboBox<String> bollo = new JComboBox<>(new String[] {"Lo paghi tu", "È già pagato"}), stato, primoGiorno = new JComboBox<>(Etichette(MODALITA_INIZIALE)), ultimoGiorno = new JComboBox<>(Etichette(MODALITA_FINALE));
        final JTextField identificativo = new JTextField();
        final JTextArea nota = Area(), fonte = Area();
        final JCheckBox conto = new JCheckBox("È un vero conto corrente bancario");
        final JButton salva = ImportUI.Pulsante("Salva", "Salva", true, 38, () -> { }), rimetti = SezioniUI.Leggero("Rimetti quello del programma", "Ripristina", "Riporta i campi ai valori proposti dal programma", this::Rimetti);
        private final JPanel calcolo = new JPanel(new GridLayout(1, 2, 14, 0)), esito = SchedaUI.Bordo(0, 0);
        private boolean pronto, delProgramma;

        Pannello(Gruppo g, String[] periodo, List<String> presentati, LocalDate oggi, Runnable cambiato) {
            super(new BorderLayout(0, 14));
            gruppo = g;
            prima = periodo.clone();
            this.presentati = presentati;
            this.oggi = oggi;
            this.cambiato = cambiato;
            int i = -1;
            for (int k = 0; k < g.periodi().size(); k++) if (g.periodi().get(k)[COL_TIPO].equals(periodo[COL_TIPO]) && g.periodi().get(k)[COL_PROGRESSIVO].equals(periodo[COL_PROGRESSIVO])) i = k;
            indice = i;
            nuovo = i < 0;
            cripto = TIPO_CRYPTO.equals(periodo[COL_TIPO]);
            stato = new JComboBox<>(StatiEsteri.etichetteCombo(V(COL_STATO_ESTERO)));
            setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 20, 14, 20));

            JPanel date = Due(MascheraUI.Campo("Comincia il", comincia), MascheraUI.Campo("Finisce il", finisce)), societa = Due(MascheraUI.Campo("Stato estero", stato), MascheraUI.Campo("Identificativo fiscale", identificativo));
            conto.setOpaque(false);
            conto.setToolTipText(SchedaUI.Suggerimento("Solo per una banca: nel W/RW ha il codice 1 e l'IVAFE in misura fissa"));
            JButton apri = SezioniUI.Leggero("Come si calcola il valore nel primo e nell'ultimo giorno", "FrecciaGiu", null, () -> {
                calcolo.setVisible(!calcolo.isVisible());
                cambiato.run();
            });
            calcolo.setOpaque(false);
            calcolo.add(MascheraUI.Campo("Nel primo giorno", primoGiorno));
            calcolo.add(MascheraUI.Campo("Nell'ultimo giorno", ultimoGiorno));
            List<JComponent> l = new ArrayList<>(List.of(OpzioniUI.Titolone((cripto ? "Cripto di " : "Liquidità di ") + g.nome(), 5f), date, OpzioniUI.Spento("Senza una fine il periodo è ancora aperto.\nSenza un inizio comincia dopo quello prima, o dal primo movimento.")));
            if (cripto) l.add(MascheraUI.Campo("Il bollo", bollo));
            else l.addAll(List.of(societa, conto, MascheraUI.Campo("Nota", new JScrollPane(nota)), MascheraUI.Campo("Da dove viene il dato", new JScrollPane(fonte))));
            l.add(SezioniUI.Fila(FlowLayout.LEFT, 0, apri));
            l.add(calcolo);
            if (!V(COL_CHIAVE_DEFAULT).isEmpty()) {
                boolean suo = ORIGINE_SISTEMA.equals(prima[COL_ORIGINE]);
                l.add(SchedaUI.Riquadro(new SchedaUI.DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, new javax.swing.JLabel(suo ? "Lo propone il programma. Se lo cambi resta il tuo." : "Lo proponeva il programma, e l'hai cambiato tu.")), rimetti), 6));
                rimetti.setVisible(!suo);
            }
            JPanel sopra = ImportUI.InColonna(12, l.toArray(JComponent[]::new));
            ImportUI.Pronto(sopra);
            add(ImportUI.InColonna(12, sopra, esito), BorderLayout.CENTER);
            Leggi(prima);
            calcolo.setVisible(primoGiorno.getSelectedIndex() > 0 || ultimoGiorno.getSelectedIndex() > 0);
            for (SelettoreData s : List.of(comincia, finisce)) s.addPropertyChangeListener("date", e -> Controlla());
            for (JComboBox<?> c : List.of(bollo, stato, primoGiorno, ultimoGiorno)) c.addActionListener(e -> Controlla());
            ImportUI.AlCambiare(identificativo, this::Controlla);
            pronto = true;
            Controlla();
        }

        private static JTextArea Area() {
            JTextArea t = new JTextArea(2, 20);
            t.setLineWrap(true);
            t.setWrapStyleWord(true);
            //con Tab si passa al campo dopo, come dagli altri
            t.setFocusTraversalKeys(java.awt.KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
            t.setFocusTraversalKeys(java.awt.KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
            return t;
        }

        private static JPanel Due(JComponent a, JComponent b) {
            JPanel p = new JPanel(new GridLayout(1, 2, 14, 0));
            p.setOpaque(false);
            p.add(a);
            p.add(b);
            return p;
        }

        private static String[] Etichette(String[][] t) {
            return java.util.Arrays.stream(t).map(x -> x[1]).toArray(String[]::new);
        }

        private String V(int c) {
            return prima[c] == null ? "" : prima[c].trim();
        }

        private void Leggi(String[] r) {
            RwDialoghi.impostaData(comincia, r[COL_DATA_INIZIO]);
            RwDialoghi.impostaData(finisce, r[COL_DATA_FINE]);
            bollo.setSelectedIndex(BOLLO_SI.equals(r[COL_BOLLO]) ? 1 : 0);
            stato.setSelectedItem(StatiEsteri.etichetta(r[COL_STATO_ESTERO]));
            identificativo.setText(r[COL_IDENT_FISCALE]);
            nota.setText(r[COL_NOTE_FISCALI]);
            fonte.setText(r[COL_FONTE_FISCALE]);
            nota.setCaretPosition(0);
            fonte.setCaretPosition(0);
            conto.setSelected(CONTO_CORRENTE_SI.equals(r[COL_E_CONTO_CORRENTE]));
            primoGiorno.setSelectedItem(etichettaModalita(r[COL_MOD_INIZIALE], MODALITA_INIZIALE));
            ultimoGiorno.setSelectedItem(etichettaModalita(r[COL_MOD_FINALE], MODALITA_FINALE));
        }

        /** I campi tornano quelli del programma. Se si salva così, il periodo torna suo. */
        private void Rimetti() {
            List<String[]> l = new ArrayList<>(java.util.Collections.singletonList(prima.clone()));
            if (!ripristinaRigaAlDefault(gruppo.id(), l, 0)) return;
            pronto = false;
            Leggi(l.get(0));
            pronto = true;
            delProgramma = true;
            Controlla();
        }

        /** Quello che c'è scritto nei campi, con tutto il resto del periodo com'era. */
        private String[] Scritto() {
            String[] r = prima.clone();
            r[COL_DATA_INIZIO] = RwDialoghi.leggiData(comincia);
            r[COL_DATA_FINE] = RwDialoghi.leggiData(finisce);
            r[COL_MOD_INIZIALE] = codiceModalita(String.valueOf(primoGiorno.getSelectedItem()), MODALITA_INIZIALE);
            r[COL_MOD_FINALE] = codiceModalita(String.valueOf(ultimoGiorno.getSelectedItem()), MODALITA_FINALE);
            if (cripto) r[COL_BOLLO] = bollo.getSelectedIndex() == 1 ? BOLLO_SI : BOLLO_NO;
            else {
                r[COL_STATO_ESTERO] = StatiEsteri.codiceDaEtichetta(String.valueOf(stato.getSelectedItem()));
                r[COL_IDENT_FISCALE] = identificativo.getText().trim();
                r[COL_NOTE_FISCALI] = nota.getText().trim();
                r[COL_FONTE_FISCALE] = fonte.getText().trim();
                r[COL_E_CONTO_CORRENTE] = conto.isSelected() ? CONTO_CORRENTE_SI : "";
            }
            return r;
        }

        /** Un periodo aperto e richiuso resta com'era, anche nella sua origine. */
        boolean Cambiato() {
            if (nuovo) return true;
            String[] r = Scritto();
            for (int i = 0; i < r.length; i++) {
                String era = V(i), e = r[i] == null ? "" : r[i].trim();
                //vuoto e «solo residuo» sono la stessa scelta, come vuoto e NO
                if ((i == COL_MOD_INIZIALE || i == COL_MOD_FINALE) && soloResiduo(era) && soloResiduo(e)) continue;
                if ((i == COL_E_CONTO_CORRENTE || i == COL_BOLLO) && (era.isEmpty() || era.equals("NO")) && (e.isEmpty() || e.equals("NO"))) continue;
                if (!era.equals(e)) return true;
            }
            return false;
        }

        private List<String[]> Con(String[] riga) {
            return prospettivaConCandidato(gruppo.periodi(), indice, riga);
        }

        List<String[]> Senza() {
            List<String[]> l = new ArrayList<>(gruppo.periodi());
            l.remove(indice);
            return l;
        }

        private String NonVa() {
            if (!cripto && identificativo.getText().trim().length() > MAX_IDENT_ISEE) return "L'identificativo fiscale ha al massimo " + MAX_IDENT_ISEE + " caratteri.";
            return Principale_GruppiVista.NonSiPuo(Con(Scritto()));
        }

        private void Controlla() {
            if (!pronto) return;
            String no = NonVa();
            salva.setEnabled(no.isEmpty());
            List<JComponent> k = new ArrayList<>();
            if (!no.isEmpty()) {
                JTextArea t = GUI_Dashboard.TestoACapo(no);
                t.setForeground(Principale_GiacenzeaData_Maschera.Arancio());
                k.add(t);
            } else {
                List<String> righe = new ArrayList<>(Principale_GruppiVista.Avvisi(Con(Scritto())));
                if (Cambiato() && cripto) righe.add(GUI_DividiPeriodo.Anni(gruppo, gruppo.Con(Con(Scritto())), presentati, oggi));
                if (!righe.isEmpty()) k.add(OpzioniUI.Spento(String.join("\n", righe)));
            }
            esito.removeAll();
            if (!k.isEmpty()) {
                JPanel x = MascheraUI.Colonna(6, k.toArray(JComponent[]::new));
                ImportUI.Pronto(x);
                esito.add(x, BorderLayout.CENTER);
            }
            esito.setVisible(!k.isEmpty());
            esito.revalidate();
            cambiato.run();
        }

        /** @return {@code null} se così non si può salvare */
        List<String[]> Risposta() {
            if (!NonVa().isEmpty()) {
                Controlla();
                return null;
            }
            String[] r = Scritto();
            if (delProgramma) {
                List<String[]> l = new ArrayList<>(java.util.Collections.singletonList(prima.clone()));
                boolean uguale = ripristinaRigaAlDefault(gruppo.id(), l, 0);
                String[] d = uguale ? l.get(0) : null;
                for (int i = 0; uguale && i < r.length; i++) if (i != COL_ORIGINE && i != COL_PROGRESSIVO && i != COL_IDENT_ISEE) uguale = (d[i] == null ? "" : d[i].trim()).equals(r[i] == null ? "" : r[i].trim());
                if (uguale) return Con(d);
            }
            r[COL_ORIGINE] = ORIGINE_UTENTE;
            //la nota di un periodo del programma cambiata dall'utente: solo così il prospetto DSU stampa la sua
            if (!cripto && !V(COL_CHIAVE_DEFAULT).isEmpty() && !r[COL_NOTE_FISCALI].equals(V(COL_NOTE_FISCALI))) NotaPeriodoUtente.Segna(V(COL_CHIAVE_DEFAULT), r[COL_NOTE_FISCALI]);
            return Con(r);
        }
    }
}
