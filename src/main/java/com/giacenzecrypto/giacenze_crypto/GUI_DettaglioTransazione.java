package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.OpzioniUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_DettaglioVista.Elenco;
import com.giacenzecrypto.giacenze_crypto.Principale_DettaglioVista.Giacenza;
import com.giacenzecrypto.giacenze_crypto.Principale_DettaglioVista.Livello;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.Principale_TransazioniVista.Conto;
import com.giacenzecrypto.giacenze_crypto.Principale_TransazioniVista.Lotto;
import com.giacenzecrypto.giacenze_crypto.Principale_TransazioniVista.Riga;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

/**
 * Il dettaglio di un movimento: quanto esce, entra e vale, come nasce la plusvalenza, quanto ce n'era prima e dopo, da dove viene, e tutti i suoi dati. Con
 * <i>Precedente</i> e <i>Successivo</i> si scorre l'elenco da cui lo si è aperto. I testi sono in {@link Principale_TransazioniVista} e {@link Principale_DettaglioVista}.
 * Costruita a codice, senza {@code .form}.
 *
 * <p>Ogni finestra ha il <b>suo</b> movimento e il suo elenco: se ne possono aprire due insieme (dal LiFo si va al dettaglio di un lotto), e quando li condividevano
 * i pulsanti della prima lavoravano sul movimento della seconda (bug B41).
 */
public class GUI_DettaglioTransazione extends JDialog {

    private static final long serialVersionUID = 1L;

    private final transient Elenco elenco;
    private final boolean solaLettura;
    final Pannello pannello;

    /**
     * @param solaLettura il dettaglio è aperto da una finestra di sola consultazione, o sopra un dialogo modale: modificare da qui cambierebbe i movimenti che quella
     *        finestra sta usando, e lei resterebbe con i dati di prima
     */
    static void Apri(Elenco elenco, Component c, boolean solaLettura) {
        Window w = c instanceof Window f ? f : c == null ? null : SwingUtilities.getWindowAncestor(c);
        new GUI_DettaglioTransazione(w != null && w.isShowing() ? w : null, elenco, solaLettura, false, null).setVisible(true);
    }

    private GUI_DettaglioTransazione(Window owner, Elenco elenco, boolean solaLettura, boolean tuttiIDati, Rectangle posto) {
        super(owner, "Dettaglio del movimento", ModalityType.APPLICATION_MODAL);
        this.elenco = elenco;
        this.solaLettura = solaLettura;
        pannello = new Pannello(elenco, solaLettura, new Azioni() {
            @Override
            public void Modifica(String id) {
                ModificaMovimento(id);
            }

            @Override
            public void Prezzo(String id) {
                if (GUI_ModificaPrezzo.PerMovimento(id, GUI_DettaglioTransazione.this)) DopoUnaModifica();
            }

            @Override
            public void Versioni(String id) {
                if (GUI_StoricoMovimento.Mostra(id, GUI_DettaglioTransazione.this, solaLettura)) DopoUnaModifica();
            }

            @Override
            public void LiFo(String id) {
                //il ricalcolo per avere le pile intere su un archivio grande si fa attendere
                setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
                GUI_LiFoTransazione t = new GUI_LiFoTransazione(id);
                t.setLocationRelativeTo(GUI_DettaglioTransazione.this);
                setCursor(Cursor.getDefaultCursor());
                t.setVisible(true);
            }

            @Override
            public void Blockchain(String id) {
                if (!Funzioni_WalletDeFi.ApriExplorer(id)) Messaggi.WarningMessage("Blockchain", "Per questa transazione non c'è una pagina da aprire.", GUI_DettaglioTransazione.this);
            }

            @Override
            public void Menu(JTable t, MouseEvent evento, String id) {
                Principale.ApriMenuMovimenti(t, evento, id, solaLettura ? Funzioni.ProfiloMenuMovimenti.DETTAGLIO_SOLA_LETTURA : Funzioni.ProfiloMenuMovimenti.DETTAGLIO_MOVIMENTO,
                        GUI_DettaglioTransazione.this::Rileggi);
            }
        });
        if (tuttiIDati) pannello.viste[1].doClick(0);
        ImportUI.Prepara(this, pannello, 1320, 900, owner, this::dispose);
        if (posto != null) setBounds(posto);
        SwingUtilities.invokeLater(pannello.successivo::requestFocusInWindow);
    }

    @Override
    public void dispose() {
        pannello.Chiudi();
        super.dispose();
    }

    /** Dopo una voce del menu che ha cambiato i movimenti: rilegge quello mostrato, o chiude se non c'è più. */
    private void Rileggi() {
        if (Principale.MappaCryptoWallet.get(elenco.Adesso()) == null) dispose();
        else pannello.Mostra();
    }

    /** Il prezzo o la quantità cambiati vanno nei costi e nelle plusvalenze prima di rileggere, altrimenti si vedrebbero quelli dell'ultimo ricalcolo. */
    private void DopoUnaModifica() {
        AggiornaTuttoSeModificato();
        Rileggi();
    }

    /**
     * Se un movimento è stato modificato ({@link Principale#TabellaCryptodaAggiornare}) esegue subito l'aggiornamento completo della finestra principale, lo stesso che
     * partirebbe al suo ritorno in primo piano, e abbassa il segnale così che quel ritorno non lo ripeta. Rispetta l'opzione del ricalcolo manuale delle plusvalenze,
     * perché passa da {@code Funzioni_AggiornaTutto()}.
     */
    private static void AggiornaTuttoSeModificato() {
        if (!Principale.TabellaCryptodaAggiornare) return;
        for (java.awt.Frame f : java.awt.Frame.getFrames()) {
            if (f instanceof Principale P && f.isDisplayable()) {
                Principale.TabellaCryptodaAggiornare = false;
                P.Funzioni_AggiornaTutto();
                return;
            }
        }
    }

    /**
     * Apre la maschera del movimento al posto del dettaglio, e poi lo riapre sul risultato, che può avere un ID nuovo. Se il movimento fa parte di un gruppo collegato e
     * non è lui stesso generato, prima chiede conferma e riporta il gruppo alla situazione iniziale ({@link GUI_ClassificazioneMovimento#RiportaTransazioniASituazioneIniziale}).
     */
    private void ModificaMovimento(String id) {
        String[] riga = Principale.MappaCryptoWallet.get(id);
        if (solaLettura || riga == null) return;
        String[] coinvolti = (riga[0] + "," + riga[20]).split(",");
        if (coinvolti.length > 1 && !riga[22].equalsIgnoreCase("AU")) {
            if (!Messaggi.Personalizzati_SINO_ModificaMovimento(this)) return;
            id = GUI_ClassificazioneMovimento.RiportaTransazioniASituazioneIniziale(coinvolti, id);
            //il ripristino ha già cambiato l'archivio (movimenti automatici tolti, ID ripristinati), anche se la modifica che segue venisse annullata
            Principale.TabellaCryptodaAggiornare = true;
            elenco.Cambia(id);
        }
        Rectangle posto = getBounds();
        boolean tutti = pannello.viste[1].isSelected();
        Window owner = getOwner();
        dispose();
        GUI_ModificaMovimento m = new GUI_ModificaMovimento();
        m.CompilaCampidaID(id);
        m.setLocation(posto.x, posto.y);
        m.setVisible(true);
        if (!m.IDNuovo.isEmpty()) elenco.Cambia(m.IDNuovo);
        AggiornaTuttoSeModificato();
        if (Principale.MappaCryptoWallet.get(elenco.Adesso()) != null) new GUI_DettaglioTransazione(owner, elenco, false, tutti, posto).setVisible(true);
    }

    /** Quello che la finestra sa fare e il suo contenuto no. */
    interface Azioni {
        void Modifica(String id);

        void Prezzo(String id);

        void Versioni(String id);

        void LiFo(String id);

        void Blockchain(String id);

        /** Il menu dei movimenti. {@code t} ha tutte le righe dello stesso movimento. */
        void Menu(JTable t, MouseEvent evento, String id);
    }

    /** Il contenuto della finestra, senza la finestra: i test lo costruiscono senza schermo. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int LOTTI = 3, OPERAZIONE = 6;

        private final transient Elenco elenco;
        private final transient Azioni azioni;
        private final boolean solaLettura;
        private final JLabel titolo = Testuale(Grande(" ", 6f)), sotto = Testuale(MascheraUI.EtichettaPiccola(" ")), posto = MascheraUI.EtichettaPiccola(" ");
        private final Pastiglia manca = new Pastiglia();
        final JButton precedente, successivo;
        final JButton modifica = SezioniUI.Bottone("Modifica", "Modifica", null), prezzo = SezioniUI.Bottone("Prezzo", "Prezzo", null), versioni = SezioniUI.Bottone("Versioni", "Libro", null),
                lifo = SezioniUI.Bottone("LiFo", "Stack", null), blockchain = SezioniUI.Bottone("Blockchain", "Catena", null), altre = SezioniUI.Bottone("Altre azioni", "FrecciaGiu", null);
        final JToggleButton[] viste = {new JToggleButton("In breve", true), new JToggleButton("Tutti i dati")};
        private final JPanel riquadri = new JPanel(new GridLayout(1, 0, 10, 0)), breve = new JPanel(new Pila(10)), lato = new JPanel(new Pila(10));
        private final JPanel conto = Bordo(0, 0), giacenze = Bordo(0, 0), azioniDi = Bordo(0, 0), operazione = Bordo(0, 0), provenienza = Bordo(0, 0);
        private final CardLayout pagine = new CardLayout();
        private final JPanel centro = new JPanel(pagine);
        private final DefaultTableModel modello = new DefaultTableModel(new String[] {"Campo", "Valore"}, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int riga, int colonna) {
                return false;
            }
        };
        final JTable tutti = TabellaCampi.Crea(modello, null);
        private final JScrollPane scorriBreve, scorriTutti = new JScrollPane(tutti);

        /** Cresce a ogni movimento mostrato: un calcolo arrivato dopo si scarta. */
        private int generazione;
        private transient List<Principale_GiacenzeaData.GiacenzeMoneta> monete;
        private transient GiacenzeBlockchain.SaldiMovimento saldi;
        private transient String[] informativi;
        /** Per i test: chi calcola le giacenze, di norma fuori dal thread della grafica. */
        transient Consumer<Runnable> sfondo;

        Pannello(Elenco elenco, boolean solaLettura, Azioni azioni) {
            super(new BorderLayout(0, 12));
            this.elenco = elenco;
            this.azioni = azioni;
            this.solaLettura = solaLettura;
            setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));
            precedente = ImportUI.Pulsante("Precedente", "FrecciaSu", false, 34, () -> Vai(-1));
            successivo = ImportUI.Pulsante("Successivo", "FrecciaGiu", false, 34, () -> Vai(1));

            JPanel testata = Bordo(12, 0), nome = Bordo(0, 2), sopra = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            sopra.setOpaque(false);
            sopra.add(titolo);
            sopra.add(javax.swing.Box.createHorizontalStrut(12));
            sopra.add(manca);
            nome.add(sopra, BorderLayout.NORTH);
            nome.add(sotto, BorderLayout.CENTER);
            testata.add(nome, BorderLayout.CENTER);
            testata.add(Fila(8, posto, precedente, successivo, ImportUI.DiTestata("Guida", "Libro", "Apre il manuale", () -> DocumentiAiuto.Apri(DocumentiAiuto.DETTAGLIO_MOVIMENTO))), BorderLayout.EAST);
            riquadri.setOpaque(false);
            JPanel selettore = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            selettore.setOpaque(false);
            selettore.add(Selettore(viste, i -> Vista()));
            add(MascheraUI.Colonna(12, testata, riquadri, selettore), BorderLayout.NORTH);

            breve.setOpaque(false);
            breve.add(conto);
            breve.add(giacenze);
            Colonna c = new Colonna();
            c.add(breve, BorderLayout.NORTH);
            scorriBreve = new JScrollPane(c, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            scorriBreve.setBorder(BorderFactory.createEmptyBorder());
            scorriBreve.setOpaque(false);
            scorriBreve.getViewport().setOpaque(false);
            scorriBreve.getVerticalScrollBar().setUnitIncrement(24);
            tutti.getColumnModel().getColumn(0).setPreferredWidth(300);
            tutti.getColumnModel().getColumn(0).setMaxWidth(360);
            tutti.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseReleased(MouseEvent e) {
                    azioni.Menu(tutti, e, elenco.Adesso());
                }
            });
            scorriTutti.setColumnHeaderView(tutti.getTableHeader());
            scorriTutti.getViewport().setBackground(MascheraUI.ColoreScheda());
            scorriTutti.getVerticalScrollBar().setUnitIncrement(24);
            centro.setOpaque(false);
            centro.add(scorriBreve, "breve");
            centro.add(scorriTutti, "tutti");
            JScrollPane destra = ColonnaDestra(lato, Riquadro(azioniDi, 12), operazione, provenienza);
            destra.setPreferredSize(new Dimension(360, 100));
            JPanel mezzo = Bordo(14, 0);
            mezzo.add(centro, BorderLayout.CENTER);
            mezzo.add(destra, BorderLayout.EAST);
            add(mezzo, BorderLayout.CENTER);

            modifica.addActionListener(e -> azioni.Modifica(elenco.Adesso()));
            prezzo.addActionListener(e -> azioni.Prezzo(elenco.Adesso()));
            versioni.addActionListener(e -> azioni.Versioni(elenco.Adesso()));
            lifo.addActionListener(e -> azioni.LiFo(elenco.Adesso()));
            blockchain.addActionListener(e -> azioni.Blockchain(elenco.Adesso()));
            //lo stesso evento del tasto destro su una riga dei dati: il menu si apre dove sta il puntatore, cioè sul pulsante
            altre.addActionListener(e -> azioni.Menu(tutti, new MouseEvent(tutti, MouseEvent.MOUSE_RELEASED, System.currentTimeMillis(), 0, 4, 4, 1, true, MouseEvent.BUTTON3), elenco.Adesso()));
            ImportUI.Pronto(this);
            ImportUI.MisuraVoci(32, viste);
            Mostra();
        }

        private void Vai(int passo) {
            if (elenco.Vai(passo) != null) Mostra();
        }

        /** Un calcolo che arriva dopo la chiusura non trova più nessuno. */
        void Chiudi() {
            generazione++;
        }

        private void Vista() {
            boolean dati = viste[1].isSelected();
            if (dati) RiempiDati();
            pagine.show(centro, dati ? "tutti" : "breve");
        }

        private void RiempiDati() {
            String[] v = Principale.MappaCryptoWallet.get(elenco.Adesso());
            modello.setRowCount(0);
            if (v != null) for (String[] r : Principale_DettaglioVista.TuttiIDati(v, informativi)) modello.addRow(r);
            TabellaCampi.Altezze(tutti);
        }

        /** Rilegge il movimento: anche dopo una modifica. */
        void Mostra() {
            String id = elenco.Adesso();
            String[] v = Principale.MappaCryptoWallet.get(id);
            if (v == null) return;
            int giro = ++generazione;
            monete = null;
            informativi = null;
            String daSistemare = Principale_TransazioniVista.DaSistemare(v);
            titolo.setText(Principale_TransazioniVista.Tipo(v[5]));
            sotto.setText(Principale_DettaglioVista.NomeWallet(v[3]) + ", " + FunzioniDate.DataItaliana(FunzioniDate.DataOraAlSecondo(v)));
            sotto.setToolTipText(Suggerimento(v[3] + (v[4].isBlank() ? "" : ", " + v[4])));
            manca.Di(daSistemare, SezioniUI.Colore.ARANCIO.Da());
            manca.setVisible(!daSistemare.isEmpty());
            posto.setText(elenco.Posto());
            precedente.setEnabled(elenco.Ce(-1));
            successivo.setEnabled(elenco.Ce(1));
            Riquadri(v, daSistemare);
            MostraConto(v);
            MostraAzioni(v, daSistemare);
            MostraOperazione(v);
            MostraProvenienza(v);
            //nella tabella c'è sempre almeno una riga: il menu dei movimenti si apre da lì
            RiempiDati();
            Metti(giacenze, 0, Pronti(List.of(MascheraUI.Scheda("Quanto ne avevi, prima e dopo", Spento("Calcolo in corso."), null))));
            revalidate();
            repaint();
            SwingUtilities.invokeLater(() -> {
                scorriBreve.getViewport().setViewPosition(new Point());
                scorriTutti.getViewport().setViewPosition(new Point());
            });
            Giacenze(id, giro);
        }

        private static List<JComponent> Pronti(List<JComponent> l) {
            for (JComponent c : l) ImportUI.Pronto(c);
            return l;
        }

        // -------------------------------------------------------------------------------------------- in alto

        /** Il tipo della moneta dopo il lato: {@code Entra, NFT}, {@code Esce, cripto}. */
        private static String ConVirgola(String tipo) {
            return tipo.isEmpty() ? "" : ", " + (tipo.equals("Cripto") || tipo.equals("Valuta") || tipo.equals("Derivato") ? tipo.toLowerCase() : tipo);
        }

        private void Riquadri(String[] v, String daSistemare) {
            List<JComponent> l = new ArrayList<>();
            BigDecimal valore = Principale_TransazioniVista.NumeroDi(v[15]), plus = Principale_TransazioniVista.NumeroDi(v[19]), derivati = Derivati.Risultato(v);
            boolean senza = daSistemare.equals(Principale_TransazioniVista.SENZA_PREZZO);
            for (boolean esce : new boolean[] {true, false}) {
                int m = esce ? 8 : 11;
                if (v[m].isBlank()) continue;
                String una = senza ? "Senza prezzo" : "FIAT".equalsIgnoreCase(v[m + 1]) ? " " : "1 " + Principale_TransazioniVista.Moneta(v[m]) + " = " + Principale_TransazioniVista.Unitario(valore, Principale_TransazioniVista.NumeroDi(v[m + 2]));
                NomiNFT.Nft nft = NomiNFT.Di(v[m]);
                if (nft != null) {
                    l.add(GUI_ModificaPrezzo.Pannello.RiquadroNft((esce ? "Esce" : "Entra") + ConVirgola(Principale_TransazioniVista.TipoMoneta(v, esce)), v, esce, nft,
                            senza ? una : "Prezzo di 1: " + Principale_TransazioniVista.Unitario(valore, Principale_TransazioniVista.NumeroDi(v[m + 2])), esce ? Principale_GiacenzeaData_Maschera.Rosso() : Principale_GiacenzeaData_Maschera.Verde()));
                    continue;
                }
                l.add(GUI_ModificaPrezzo.Pannello.Riquadro3((esce ? "Esce" : "Entra") + ConVirgola(Principale_TransazioniVista.TipoMoneta(v, esce)), Principale_TransazioniVista.Gamba(v, esce, false), una, esce ? Principale_GiacenzeaData_Maschera.Rosso() : Principale_GiacenzeaData_Maschera.Verde()));
            }
            String fonte = Principale_PrezzoVista.NomeFonte(new Prezzi.InfoPrezzo(v[40]).Fonte);
            l.add(GUI_ModificaPrezzo.Pannello.Riquadro3("Valore", senza ? "Manca" : Principale_TransazioniVista.Euro(valore), senza ? "Nessuna fonte lo conosce" : fonte.isEmpty() ? " " : fonte.equals("Scritto a mano") ? fonte : "Prezzo da " + fonte, null));
            BigDecimal r = derivati != null ? derivati : plus;
            int segno = r == null ? 0 : r.signum();
            Conto k = Principale_TransazioniVista.Conto(v);
            l.add(GUI_ModificaPrezzo.Pannello.Riquadro3(derivati != null ? "Reddito da derivati" : segno < 0 ? "Minusvalenza" : "Plusvalenza", segno == 0 ? "Nessuna" : Principale_TransazioniVista.Euro(r),
                    k.fatti().isEmpty() ? " " : k.fatti().get(0).titolo(), segno == 0 ? null : segno < 0 ? Principale_GiacenzeaData_Maschera.Rosso() : Principale_GiacenzeaData_Maschera.Verde()));
            riquadri.removeAll();
            for (JComponent c : Pronti(l)) riquadri.add(c);
        }

        // -------------------------------------------------------------------------------------------- il conto

        private static JComponent Voce(String nome, String valore, int segno, boolean totale) {
            JPanel x = Bordo(8, 0);
            JLabel q = totale ? Grande(valore, 1f) : new JLabel(valore);
            if (segno != 0) q.setForeground(segno < 0 ? Principale_GiacenzeaData_Maschera.Rosso() : Principale_GiacenzeaData_Maschera.Verde());
            x.add(totale ? Grande(nome, 0f) : new JLabel(nome), BorderLayout.CENTER);
            x.add(q, BorderLayout.EAST);
            return x;
        }

        private void MostraConto(String[] v) {
            Conto k = Principale_TransazioniVista.Conto(v);
            List<JComponent> l = new ArrayList<>();
            for (Riga r : k.righe()) l.add(Voce(r.nome(), r.valore(), r.segno(), r.totale()));
            for (Fatto f : k.fatti()) l.add(Principale_Transazioni_Maschera.FattoDi(f));
            if (informativi != null) for (int i = 0; i < 2; i++) {
                BigDecimal c = Principale_TransazioniVista.NumeroDi(informativi[i]);
                if (c != null) l.add(Voce("Costo di carico che " + (i == 0 ? "esce" : "entra") + ", solo informativo", Principale_TransazioniVista.Euro(c), 0, false));
            }
            Principale_ScambiMultipliVista.Costo costo = Principale_ScambiMultipliVista.Costo(v, LOTTI);
            List<Lotto> lotti = k.lotti() && costo == null ? Principale_TransazioniVista.Lotti(v) : List.of();
            if (costo != null) {
                l.addAll(Principale_Transazioni_Maschera.CostoDi(costo, false));
                JPanel sotto = Bordo(8, 0);
                sotto.add(BottoneLiFo(), BorderLayout.EAST);
                l.add(sotto);
            }
            if (!lotti.isEmpty()) {
                List<String[]> righe = new ArrayList<>();
                for (Lotto x : lotti.subList(0, Math.min(LOTTI, lotti.size()))) righe.add(new String[] {x.data().isEmpty() ? "non trovato" : Principale_PrestitiVista.Giorno(x.data()), x.quantita(), x.costo()});
                righe.add(0, new String[] {lotti.size() == 1 ? "Il lotto usato" : "I lotti usati, dal più recente", "Quantità", "Costo"});
                l.add(Tabellina(righe, -1));
                int altri = lotti.size() - righe.size() + 1;
                JPanel sotto = Bordo(8, 0);
                sotto.add(MascheraUI.EtichettaPiccola(altri > 0 ? "e altri " + Principale_TransazioniVista.Numero(altri) : " "), BorderLayout.CENTER);
                sotto.add(BottoneLiFo(), BorderLayout.EAST);
                l.add(sotto);
            }
            Metti(conto, 0, Pronti(List.of(MascheraUI.Scheda(k.titolo(), MascheraUI.Colonna(8, l.toArray(JComponent[]::new)), null))));
        }

        private JButton BottoneLiFo() {
            return SezioniUI.Leggero("Dettaglio LiFo", "Stack", "Apre la finestra con tutti i lotti, quelli usati e quelli rimasti", () -> azioni.LiFo(elenco.Adesso()));
        }

        // -------------------------------------------------------------------------------------------- a destra

        private static JPanel InDue(JComponent a, JComponent b) {
            JPanel g = new JPanel(new GridLayout(1, 2, 8, 0));
            g.setOpaque(false);
            g.add(a);
            g.add(b);
            return g;
        }

        private void MostraAzioni(String[] v, String daSistemare) {
            boolean catena = v[24] != null && !v[24].isBlank() && Funzioni.TrovaReteDaIMovimento(v) != null, senza = daSistemare.equals(Principale_TransazioniVista.SENZA_PREZZO);
            boolean storico = MovimentiStorico.EsisteStorico(MovimentiStorico.LignaggioDi(v[0]));
            Secondario(versioni, "Versioni", "Libro", storico ? "Com'era prima di ogni modifica fatta a mano" : "Non ha mai avuto modifiche a mano");
            versioni.setEnabled(storico);
            Secondario(lifo, "LiFo", "Stack", "I lotti usati e quelli rimasti");
            Secondario(blockchain, "Blockchain", "Catena", "Apre la transazione nel sito che mostra la blockchain");
            Secondario(altre, "Altre azioni", "FrecciaGiu", "Le voci del menu dei movimenti");
            List<JComponent> l = new ArrayList<>();
            if (!solaLettura) {
                //prima quello che serve a questo movimento
                Primario(senza ? prezzo : modifica, senza ? "Scrivi il prezzo" : "Modifica il movimento", senza ? "Prezzo" : "Modifica", senza ? "Cerca il prezzo o ne scrive uno a mano" : "Apre la maschera del movimento");
                Secondario(senza ? modifica : prezzo, senza ? "Modifica" : "Prezzo", senza ? "Modifica" : "Prezzo", senza ? "Apre la maschera del movimento" : "Cerca il prezzo o ne scrive uno a mano");
                l.add(senza ? prezzo : modifica);
                l.add(InDue(senza ? modifica : prezzo, versioni));
                l.add(InDue(catena ? blockchain : lifo, altre));
            } else {
                l.add(Spento("Da qui il movimento si può solo guardare."));
                l.add(InDue(versioni, catena ? blockchain : lifo));
                l.add(altre);
            }
            for (JButton b : new JButton[] {modifica, prezzo, versioni, lifo, blockchain, altre}) {
                b.setFont(javax.swing.UIManager.getFont("Button.font").deriveFont(java.awt.Font.BOLD, 13f));
                b.setPreferredSize(new Dimension(10, 36));
                b.setMinimumSize(new Dimension(10, 36));
            }
            for (JComponent c : l) if (c instanceof javax.swing.JTextArea) ImportUI.Pronto(c);
            Metti(azioniDi, 8, l);
        }

        private JComponent Dove(String[] v) {
            JLabel l = Testuale(MascheraUI.EtichettaPiccola(" "));
            l.setText(Principale_DettaglioVista.NomeWallet(v[3]) + ", " + FunzioniDate.DataItaliana(FunzioniDate.DataOraAlSecondo(v)));
            l.setMinimumSize(new Dimension(20, l.getPreferredSize().height));
            return l;
        }

        private void MostraOperazione(String[] v) {
            List<String[]> altri = Principale_TransazioniVista.StessaOperazione(v, OperazioniCalcolate.Calcola(Principale.MappaCryptoWallet));
            operazione.setVisible(!altri.isEmpty());
            if (altri.isEmpty()) return;
            List<JComponent> l = new ArrayList<>();
            for (String[] x : altri.subList(0, Math.min(OPERAZIONE, altri.size()))) {
                JButton b = SezioniUI.Bottone("", "FrecceContrapposte", null);
                b.putClientProperty("html.disable", Boolean.TRUE);
                b.setText(Principale_TransazioniVista.Titolo(x));
                b.setToolTipText(Suggerimento("Va a questo movimento: " + b.getText()));
                b.setHorizontalAlignment(SwingConstants.LEFT);
                b.setPreferredSize(new Dimension(10, 34));
                b.setMinimumSize(new Dimension(10, 34));
                String id = x[0];
                b.addActionListener(e -> SwingUtilities.invokeLater(() -> {
                    elenco.VaiA(id);
                    Mostra();
                }));
                l.add(ImportUI.InColonna(2, b, Dove(x)));
            }
            int resto = altri.size() - l.size();
            if (resto > 0) l.add(MascheraUI.EtichettaPiccola("e altri " + Principale_TransazioniVista.Numero(resto) + " movimenti"));
            Metti(operazione, 0, Pronti(List.of(MascheraUI.Scheda("Stessa operazione", ImportUI.InColonna(8, l.toArray(JComponent[]::new)), null))));
        }

        private void MostraProvenienza(String[] v) {
            List<JComponent> l = new ArrayList<>();
            for (Fatto f : Principale_TransazioniVista.Provenienza(v, id -> DatabaseH2.connectionPersonale == null ? null : DocumentiFonte.Leggi(id))) l.add(Principale_Transazioni_Maschera.FattoDi(f));
            Metti(provenienza, 0, Pronti(List.of(MascheraUI.Scheda("Da dove viene", MascheraUI.Colonna(9, l.toArray(JComponent[]::new)), null))));
        }

        // -------------------------------------------------------------------------------------------- prima e dopo

        /**
         * Le giacenze si calcolano in sottofondo, così le frecce restano immediate, e i saldi della blockchain si leggono a parte: la rete può metterci qualche secondo.
         * Se nel frattempo si è passati a un altro movimento il risultato si scarta.
         */
        private void Giacenze(String id, int giro) {
            saldi = GiacenzeBlockchain.InLettura(id);
            Consumer<Runnable> prova = sfondo;
            if (prova != null) {
                Principale_GiacenzeaData.DettaglioGiacenze d = Principale_GiacenzeaData.CalcolaDettaglio(id);
                prova.accept(() -> Arrivate(d, giro));
                return;
            }
            if (saldi != null) new SwingWorker<GiacenzeBlockchain.SaldiMovimento, Void>() {
                @Override
                protected GiacenzeBlockchain.SaldiMovimento doInBackground() {
                    return GiacenzeBlockchain.LeggiAttornoAlMovimento(id, null);
                }

                @Override
                protected void done() {
                    if (giro != generazione) return;
                    try {
                        saldi = get();
                        for (String a : saldi == null ? List.<String>of() : saldi.avvisi()) LoggerGC.logInfo("Dettaglio movimento, blockchain: " + a);
                    } catch (Exception ex) {
                        LoggerGC.ScriviErrore(ex);
                        saldi = saldi == null ? null : saldi.NonLetti();
                    }
                    if (monete != null) MostraGiacenze();
                }
            }.execute();
            new SwingWorker<Principale_GiacenzeaData.DettaglioGiacenze, Void>() {
                @Override
                protected Principale_GiacenzeaData.DettaglioGiacenze doInBackground() {
                    return Principale_GiacenzeaData.CalcolaDettaglio(id);
                }

                @Override
                protected void done() {
                    if (giro != generazione) return;
                    try {
                        Arrivate(get(), giro);
                    } catch (Exception ex) {
                        LoggerGC.ScriviErrore(ex);
                        Metti(giacenze, 0, Pronti(List.of(MascheraUI.Scheda("Quanto ne avevi, prima e dopo", Spento("Il calcolo non è riuscito. Il motivo è nel file di log."), null))));
                    }
                }
            }.execute();
        }

        private void Arrivate(Principale_GiacenzeaData.DettaglioGiacenze d, int giro) {
            String[] v = Principale.MappaCryptoWallet.get(elenco.Adesso());
            if (giro != generazione || v == null) return;
            monete = d.Monete;
            if (d.CostoInformativo[0] != null || d.CostoInformativo[1] != null) {
                informativi = d.CostoInformativo;
                MostraConto(v);
                RiempiDati();
            }
            MostraGiacenze();
        }

        private void MostraGiacenze() {
            String[] v = Principale.MappaCryptoWallet.get(elenco.Adesso());
            if (v == null) return;
            List<JComponent> l = new ArrayList<>();
            for (Giacenza g : Principale_DettaglioVista.PrimaEDopo(v, monete, saldi)) l.add(Scheda(g));
            Metti(giacenze, 10, Pronti(l));
            giacenze.revalidate();
            giacenze.repaint();
        }

        /** Su una blockchain le quantità hanno fino a diciotto decimali: in tabella bastano quelli che ci stanno. */
        private static String Breve(String quantita) {
            if (quantita.length() <= 10 || !quantita.contains(",")) return quantita;
            BigDecimal b = new BigDecimal(quantita.replace(".", "").replace(',', '.'));
            int interi = quantita.indexOf(','), decimali = Math.max(2, 9 - interi);
            return b.abs().compareTo(BigDecimal.ONE) < 0 ? Principale_PrestitiVista.QtaBreve(b, "") : Principale_RW_Vista.Quantita(b.setScale(decimali, RoundingMode.DOWN));
        }

        private static JComponent Scheda(Giacenza g) {
            JPanel t = new JPanel(new GridBagLayout());
            t.setOpaque(false);
            List<String[]> righe = new ArrayList<>();
            righe.add(g.fiat() ? new String[] {"", "Prima", "Dopo", "Valore dopo"} : new String[] {"", "Prima", "Dopo", "Valore dopo", "Costo prima", "Costo dopo", "Costo di 1"});
            for (Livello x : g.righe()) righe.add(new String[] {x.nome(), Breve(x.prima()), Breve(x.dopo()), x.valore(), x.costoPrima(), x.costoDopo(), x.una()});
            GridBagConstraints b = new GridBagConstraints();
            b.fill = GridBagConstraints.HORIZONTAL;
            int colonne = righe.get(0).length;
            for (int r = 0; r < righe.size(); r++) for (int c = 0; c < colonne; c++) {
                String s = righe.get(r)[c];
                JLabel k = Testuale(r == 0 ? MascheraUI.EtichettaPiccola(" ") : c == 2 ? Grande(" ", 0f) : new JLabel(" "));
                k.setText(s);
                Livello x = r == 0 ? null : g.righe().get(r - 1);
                //il numero intero, se in tabella è accorciato
                k.setToolTipText(Suggerimento(x != null && c == 1 ? x.prima() : x != null && c == 2 ? x.dopo() : s));
                if (x != null && x.catena() && c > 0) {
                    Color colore = x.uguale() == null ? MascheraUI.ColoreSecondario() : x.uguale() ? Principale_GiacenzeaData_Maschera.Verde() : Principale_GiacenzeaData_Maschera.Rosso();
                    k.setForeground(colore);
                }
                k.setHorizontalAlignment(c == 0 ? SwingConstants.LEFT : SwingConstants.RIGHT);
                k.setPreferredSize(new Dimension(c == 0 ? 170 : 80, k.getPreferredSize().height + 5));
                k.setMinimumSize(new Dimension(40, k.getPreferredSize().height));
                b.gridx = c;
                b.gridy = r;
                b.weightx = c == 0 ? 1.7 : 1;
                b.insets = new Insets(0, c == 0 ? 0 : 6, 0, 0);
                t.add(k, b);
            }
            JComponent dentro = g.nota().isEmpty() ? t : MascheraUI.Colonna(6, t, Spento(g.nota()));
            return MascheraUI.Scheda("Quanto " + g.moneta() + " avevi, prima e dopo", dentro, null);
        }

        // -------------------------------------------------------------------------------------------- per i test e le prove

        JPanel Breve() {
            return breve;
        }

        JPanel Lato() {
            return lato;
        }

        JPanel Riquadri() {
            return riquadri;
        }

        String Titolo() {
            return titolo.getText();
        }

        String Posto() {
            return posto.getText();
        }
    }

    /**
     * Costo di carico per unità della quantità mossa: il costo scritto dal motore delle plusvalenze
     * ({@code v[16]} per l'uscita, {@code v[17]} per l'entrata) diviso la quantità della stessa gamba.
     * @return il costo unitario senza zeri finali, {@code null} se costo o quantità non sono numeri o la quantità è zero
     */
    static String CostoUnitario(String Costo, String Qta) {
        try {
            BigDecimal Q = new BigDecimal(Qta.trim()).abs();
            if (Q.signum() == 0) {
                return null;
            }
            return new BigDecimal(Costo.trim()).abs().divide(Q, 10, RoundingMode.HALF_UP)
                    .stripTrailingZeros().toPlainString();
        } catch (NumberFormatException | NullPointerException ex) {
            return null;
        }
    }

    /**
     * I due estremi di un trasferimento PTW/DTW, per la riga "Trasferimento da ... a ..." dei dettagli.
     * <p>La controparte si cerca fra gli ID di {@code v[20]} con il marcatore opposto e la stessa moneta
     * (uscente del PTW = entrante del DTW). Non basta prendere "l'unico altro ID": {@code v[20]} elenca anche la
     * commissione di trasferimento creata dalla classificazione ({@code CM}), il reward di un rientro da Vault e,
     * in uno scambio differito, le altre tre gambe con altri PTW/DTW. Fino al 2026-10-04 con più di un ID la riga
     * restava "da  a " vuota, cioè su ogni trasferimento che aveva generato una commissione.
     * @return {@code {walletPrelievo, walletDeposito}}, stringhe vuote se non determinabili
     */
    public static String[] WalletDelTrasferimento(String[] v) {
        String WalletPrelievo = "";
        String WalletDeposito = "";
        boolean prelievo = v[18].contains("PTW");
        if (prelievo) WalletPrelievo = v[3];
        else if (v[18].contains("DTW")) WalletDeposito = v[3];
        else return new String[]{WalletPrelievo, WalletDeposito};
        for (String IdM : v[20].split(",")) {
            String Mov[] = Principale.MappaCryptoWallet.get(IdM.trim());
            if (Mov == null) continue;
            if (prelievo && Mov[18].contains("DTW") && Mov[11].equals(v[8])) {
                WalletDeposito = Mov[3];
                break;
            }
            if (!prelievo && Mov[18].contains("PTW") && Mov[8].equals(v[11])) {
                WalletPrelievo = Mov[3];
                break;
            }
        }
        return new String[]{WalletPrelievo, WalletDeposito};
    }

}
