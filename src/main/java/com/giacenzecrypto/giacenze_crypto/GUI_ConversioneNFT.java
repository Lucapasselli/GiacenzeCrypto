package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableModel;

/**
 * Dialogo della conversione di un contratto NFT da per contratto a per id ({@link Principale_ConversioneNFT}). Costruito a codice,
 * senza {@code .form}. Mostra le righe del contratto con il numero del token di ciascuna e da dove viene, cerca sull'explorer i
 * numeri che mancano, lascia scrivere quelli delle righe scritte a mano, e divide solo quando ogni riga ce l'ha.
 */
final class GUI_ConversioneNFT extends JDialog {

    private static final int COL_NUMERO = 4;

    private final String rete;
    private final String address;
    private final List<Principale_ConversioneNFT.Gamba> gambe;
    private final DefaultTableModel modello;
    private final JButton explorer = new JButton("Cerca i numeri sull'explorer");
    private final JButton dividi = new JButton("Dividi");
    private boolean convertito;
    private boolean aggiornando;

    private GUI_ConversioneNFT(Window owner, String rete, String address) {
        super(owner, Principale_ConversioneNFT.VOCE_MENU, ModalityType.APPLICATION_MODAL);
        this.rete = rete;
        this.address = address;
        this.gambe = Principale_ConversioneNFT.Gambe(Principale.MappaCryptoWallet.values(), rete, address);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JTextArea testo = new JTextArea("Il contratto (" + rete + ":" + address + ") è una moneta sola: tutti i suoi token stanno nella "
                + "stessa giacenza e nella stessa pila del LIFO. Dividendolo, ogni token prende il suo nome, #numero (rete:indirizzo), e la "
                + "sua giacenza.\n\nIl numero di ogni movimento viene dal movimento stesso, dall'explorer (pulsante qui sotto, per i movimenti "
                + "importati) o lo scrivi nella colonna Numero del token (per i movimenti scritti a mano). Un movimento che conteneva più "
                + "token si divide in un movimento per token, con il valore in proporzione. Si divide solo quando ogni movimento ha il suo numero.");
        testo.setEditable(false);
        testo.setLineWrap(true);
        testo.setWrapStyleWord(true);
        testo.setOpaque(false);
        testo.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        modello = new DefaultTableModel(new Object[]{"Data", "Movimento", "Verso", "Quantità", "Numero del token", "Da dove", "Note"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return c == COL_NUMERO && !gambe.get(r).SiDivide();
            }
        };
        JTable tabella = new JTable(modello);
        Tabelle.PreparaDate(tabella);
        tabella.setAutoCreateRowSorter(false);
        tabella.getColumnModel().getColumn(0).setPreferredWidth(120);
        tabella.getColumnModel().getColumn(1).setPreferredWidth(140);
        tabella.getColumnModel().getColumn(2).setPreferredWidth(60);
        tabella.getColumnModel().getColumn(3).setPreferredWidth(70);
        tabella.getColumnModel().getColumn(COL_NUMERO).setPreferredWidth(140);
        tabella.getColumnModel().getColumn(5).setPreferredWidth(110);
        tabella.getColumnModel().getColumn(6).setPreferredWidth(320);
        modello.addTableModelListener(e -> {
            if (aggiornando || e.getColumn() != COL_NUMERO || e.getFirstRow() < 0) return;
            int r = e.getFirstRow();
            Object v = modello.getValueAt(r, COL_NUMERO);
            if (!Principale_ConversioneNFT.AssegnaAMano(gambe.get(r), v == null ? "" : v.toString())) {
                gambe.get(r).problema = "il numero del token è un numero intero";
            }
            Riempi();
        });

        Icone.Imposta(explorer, "ApriLink");
        explorer.addActionListener(e -> CercaSullExplorer());
        Icone.Imposta(dividi, "Separa");
        dividi.addActionListener(e -> Dividi());
        JButton annulla = new JButton("Annulla");
        Icone.Imposta(annulla, "Annulla");
        annulla.addActionListener(e -> dispose());
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(explorer);
        pulsanti.add(dividi);
        pulsanti.add(annulla);

        JPanel contenuto = new JPanel(new BorderLayout());
        contenuto.add(testo, BorderLayout.NORTH);
        contenuto.add(new JScrollPane(tabella), BorderLayout.CENTER);
        contenuto.add(pulsanti, BorderLayout.SOUTH);
        setContentPane(contenuto);
        setPreferredSize(new Dimension(1000, 560));
        Riempi();
        pack();
        setLocationRelativeTo(owner);
    }

    /**
     * Apre il dialogo sul contratto indicato.
     *
     * @return {@code true} se la conversione è stata fatta (il chiamante ricalcola e ricarica le tabelle)
     */
    static boolean Apri(Window owner, String rete, String address) {
        GUI_ConversioneNFT d = new GUI_ConversioneNFT(owner, rete, address);
        if (d.gambe.isEmpty()) {
            Messaggi.WarningMessage(Principale_ConversioneNFT.VOCE_MENU, "Non ci sono movimenti da dividere per questo contratto.", owner);
            return false;
        }
        Icone.AdattaIconeAlTema(d);
        d.setVisible(true);
        return d.convertito;
    }

    private void Riempi() {
        aggiornando = true;
        try {
            modello.setRowCount(0);
            for (Principale_ConversioneNFT.Gamba g : gambe) {
                String numero;
                if (g.SiDivide()) {
                    List<String> p = new ArrayList<>();
                    for (String[] parte : g.parti) p.add("#" + parte[0] + " x" + parte[1]);
                    numero = String.join(", ", p);
                } else {
                    numero = g.idToken == null ? "" : g.idToken;
                }
                String note = !g.problema.isEmpty() ? g.problema
                        : g.SiDivide() ? "si divide in " + g.parti.size() + " movimenti"
                        : g.idToken == null ? (g.hash.isEmpty() ? "scritto a mano: scrivi il numero" : "da cercare sull'explorer")
                        : Principale_ConversioneNFT.FONTE_SALVATO.equals(g.fonte) && !g.verificata && !g.hash.isEmpty()
                        ? "numero preso dal movimento, si può verificare con l'explorer" : "";
                modello.addRow(new Object[]{g.data, g.descrizione, g.campo == 8 ? "uscita" : "entrata",
                    g.qta.stripTrailingZeros().toPlainString(), numero, g.fonte, note});
            }
        } finally {
            aggiornando = false;
        }
        explorer.setEnabled(Principale_ConversioneNFT.ServeExplorer(gambe));
        dividi.setEnabled(Principale_ConversioneNFT.Pronta(gambe));
    }

    private void CercaSullExplorer() {
        Map<String, Long> wallet = Principale_ConversioneNFT.WalletDaRiscaricare(gambe);
        List<String> nonRiusciti = new ArrayList<>();
        Download progress = new Download();
        progress.MostraProgressAttesa("Ricerca dei numeri dei token", "Scaricamento dei trasferimenti NFT dall'explorer");
        progress.setLocationRelativeTo(this);
        //Fuori da un'importazione: le risposte dell'explorer non vanno in nessun documento di origine
        int sessione = Importazioni.DocumentoFonteCorrente;
        Importazioni.DocumentoFonteCorrente = 0;
        Throwable errore = progress.EseguiBloccante(() -> {
            for (Map.Entry<String, Long> w : wallet.entrySet()) {
                if (progress.FineThread()) return;
                List<String[]> trasferimenti = Importazioni.DeFi_TrasferimentiNFT(w.getKey(), rete, address, w.getValue(), this, progress);
                if (trasferimenti == null) {
                    nonRiusciti.add(w.getKey());
                    continue;
                }
                Principale_ConversioneNFT.AbbinaExplorer(gambe, w.getKey(), trasferimenti);
            }
        }, "la ricerca dei numeri dei token", this);
        Importazioni.DocumentoFonteCorrente = sessione;
        Riempi();
        if (errore != null) {
            LoggerGC.ScriviErrore(errore);
            Messaggi.WarningMessage("Ricerca dei numeri dei token", "La ricerca si è fermata per un errore: " + errore.getMessage()
                    + ". Le righe senza numero restano da completare.", this);
        }
        if (!nonRiusciti.isEmpty()) {
            Messaggi.WarningMessage("Ricerca dei numeri dei token", "Lo scaricamento dall'explorer non è riuscito per " + String.join(", ", nonRiusciti)
                    + ". Le righe di quel wallet restano senza numero e si possono scrivere a mano. Sulle reti lette dai nodi pubblici "
                    + "(Base, ed Ethereum senza chiave) i numeri si cercano solo con una ApiKey Etherscan o un'istanza Blockscout, "
                    + "da inserire nelle Opzioni.", this);
        }
    }

    private void Dividi() {
        Principale_ConversioneNFT.ControllaRighe(Principale.MappaCryptoWallet, gambe);
        if (!Principale_ConversioneNFT.Pronta(gambe)) {
            Riempi();
            return;
        }
        long righeDivise = gambe.stream().filter(Principale_ConversioneNFT.Gamba::SiDivide).count();
        Set<String> anni = Principale_ConversioneNFT.AnniDichiaratiToccati(gambe, Principale_Derivati.AnniConDefinitiva.get());
        StringBuilder dettagli = new StringBuilder();
        dettagli.append(gambe.size()).append(" movimenti prendono il nome con il numero del token");
        if (righeDivise > 0) dettagli.append(", ").append(righeDivise).append(" si dividono in un movimento per token");
        dettagli.append(". Ogni token ha la sua giacenza e la sua pila del LIFO, quindi i costi di carico e le plusvalenze di questo "
                + "contratto possono cambiare.");
        if (!anni.isEmpty()) {
            dettagli.append("\n\nI calcoli degli anni ").append(String.join(", ", anni))
                    .append(" cambiano rispetto alle dichiarazioni definitive archiviate di quegli anni.");
        }
        AppDialog.DialogResult r = AppDialog.builder(this)
                .windowTitle(Principale_ConversioneNFT.VOCE_MENU)
                .bodyTitle("Dividere il contratto per numero del token?")
                .showTitleInBody(true)
                .theme()
                .type(anni.isEmpty() ? AppDialog.DialogType.INFO : AppDialog.DialogType.WARNING)
                .message("Contratto " + rete + ":" + address)
                .details(dettagli.toString())
                .action(AppDialog.DialogAction.builder("cancel", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("split", "Dividi").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("split")) return;
        List<String> toccati = Principale_ConversioneNFT.Applica(Principale.MappaCryptoWallet, gambe, rete, address);
        if (toccati.isEmpty()) {
            Riempi();
            return;
        }
        LoggerGC.logInfo("Conversione NFT " + rete + ":" + address + ": " + toccati.size() + " movimenti modificati o creati");
        convertito = true;
        dispose();
    }
}
