package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Il ripiego guidato delle pool interne ({@link PoolInterne#CalcolaRipiego}): gli scambi delle pool che mancano (lasciati con
 * <i>Lasciali così</i>, rimandati, cancellati) da scegliere e confermare, e i ritiri che il programma non ricostruisce, da
 * sistemare a mano. Niente si scrive senza la conferma dell'utente. Costruita a codice, senza {@code .form}.
 */
public class GUI_RipiegoPool extends JDialog {

    private final PoolInterne.Ripiego ripiego;
    private final DefaultTableModel modelloProposte;
    private boolean scritto = false;

    /**
     * Mostra la finestra (modale).
     *
     * @return {@code true} se ha scritto degli scambi: chi chiama fa ricalcolare
     */
    public static boolean Apri(Window owner) {
        PoolInterne.Ripiego r = PoolInterne.CalcolaRipiego();
        LoggerGC.logInfo("[PoolInterne] ripiego guidato aperto: " + r.proposte.size() + " scambi proponibili, "
                + r.daSistemare.size() + " ritiri da sistemare a mano");
        if (r.proposte.isEmpty() && r.daSistemare.isEmpty()) {
            Messaggi.InfoMessage("Scambi delle pool interne",
                    "Nessun ritiro dalle pool interne è senza scambio.\nNon c'è niente da registrare.", owner);
            return false;
        }
        GUI_RipiegoPool g = new GUI_RipiegoPool(owner, r);
        g.setVisible(true);
        return g.scritto;
    }

    private GUI_RipiegoPool(Window owner, PoolInterne.Ripiego r) {
        super(owner, "Scambi delle pool interne", ModalityType.APPLICATION_MODAL);
        this.ripiego = r;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        Set<String> dichiarati = PoolInterne.AnniConDefinitiva.get();

        JPanel testa = new JPanel(new BorderLayout());
        testa.setBorder(BorderFactory.createEmptyBorder(10, 10, 6, 10));
        testa.add(GUI_Dashboard.TestoACapo("Una pool interna dell'exchange (come il Liquid Swap di Binance) restituisce le due monete in "
                + "proporzioni diverse da quelle versate, perché nel frattempo ne scambia una parte.\n"
                + "Senza lo scambio la differenza resta sul sotto-wallet della pool e una moneta risulta negativa.\n"
                + "Nella prima tabella ci sono gli scambi che il programma ricava dalle quantità versate e ritirate e che non sono "
                + "registrati: spunta quelli da registrare.\n"
                + "Nella seconda ci sono i ritiri che il programma non sa ricostruire: vanno sistemati a mano, per esempio con un "
                + "movimento di scambio sul sotto-wallet della pool."), BorderLayout.CENTER);

        modelloProposte = new DefaultTableModel(new Object[]{"Registra", "Data del ritiro", "Exchange", "Sotto-wallet", "Pool",
            "Dà", "Riceve", "Anno dichiarato"}, 0) {
            @Override
            public Class<?> getColumnClass(int c) {
                return c == 0 ? Boolean.class : String.class;
            }

            @Override
            public boolean isCellEditable(int riga, int colonna) {
                return colonna == 0;
            }
        };
        for (PoolInterne.Scambio s : r.proposte) {
            String[] v = s.riga;
            String anno = v[1].substring(0, 4);
            modelloProposte.addRow(new Object[]{Boolean.FALSE, PoolInterne.Data(s), v[3], v[4], PoolInterne.Pool(s),
                PoolInterne.Da(s), PoolInterne.Riceve(s), dichiarati.contains(anno) ? "Sì, " + anno : ""});
        }
        JTable proposte = new JTable(modelloProposte);
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(proposte);
        proposte.getColumnModel().getColumn(0).setMaxWidth(80);

        DefaultTableModel modelloManuali = new DefaultTableModel(new Object[]{"Data del ritiro", "Exchange", "Sotto-wallet",
            "Monete del ritiro", "Perché non si ricostruisce", "ID di una gamba"}, 0) {
            @Override
            public boolean isCellEditable(int riga, int colonna) {
                return false;
            }
        };
        for (PoolInterne.DaSistemare d : r.daSistemare) {
            modelloManuali.addRow(new Object[]{Data(d.istanteID), d.exchange, d.sottoWallet, d.monete, d.motivo, d.idGamba});
        }
        JTable manuali = new JTable(modelloManuali) {
            @Override
            public String getToolTipText(java.awt.event.MouseEvent e) {
                int r = rowAtPoint(e.getPoint()), c = columnAtPoint(e.getPoint());
                return r < 0 || c < 0 ? null : FunzioniDate.DataItaliana(String.valueOf(getValueAt(r, c)));
            }
        };
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(manuali);
        manuali.getColumnModel().getColumn(4).setPreferredWidth(460);
        manuali.getColumnModel().getColumn(5).setPreferredWidth(160);

        JPanel centro = new JPanel(new GridLayout(2, 1, 0, 8));
        centro.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        centro.add(Riquadro("Scambi che si possono registrare : " + r.proposte.size(), proposte));
        centro.add(Riquadro("Ritiri da sistemare a mano : " + r.daSistemare.size(), manuali));

        JButton tutti = new JButton("Spunta tutti");
        Icone.Imposta(tutti, "Conferma");
        tutti.setEnabled(!r.proposte.isEmpty());
        tutti.addActionListener(e -> {
            for (int i = 0; i < modelloProposte.getRowCount(); i++) modelloProposte.setValueAt(Boolean.TRUE, i, 0);
        });
        JButton registra = new JButton("Registra gli scambi spuntati");
        Icone.Imposta(registra, "Salva");
        registra.setEnabled(!r.proposte.isEmpty());
        registra.addActionListener(e -> Registra());
        JButton chiudi = new JButton("Chiudi");
        Icone.Imposta(chiudi, "Annulla");
        chiudi.addActionListener(e -> dispose());
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(tutti);
        pulsanti.add(registra);
        pulsanti.add(chiudi);

        setLayout(new BorderLayout());
        add(testa, BorderLayout.NORTH);
        add(centro, BorderLayout.CENTER);
        add(pulsanti, BorderLayout.SOUTH);
        setPreferredSize(new Dimension(1100, 640));
        pack();
        setLocationRelativeTo(owner);
    }

    private static JPanel Riquadro(String titolo, JTable tabella) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        JLabel t = new JLabel(titolo);
        t.setFont(t.getFont().deriveFont(java.awt.Font.BOLD));
        p.add(t, BorderLayout.NORTH);
        p.add(new JScrollPane(tabella), BorderLayout.CENTER);
        return p;
    }

    private static String Data(String istanteID) {
        try {
            return FunzioniDate.ConvertiDatadaLongAlSecondo(FunzioniDate.ConvertiDataIDinLong(istanteID));
        } catch (RuntimeException ex) {
            return istanteID;
        }
    }

    /** Chiede la conferma con l'elenco degli scambi spuntati e li scrive. */
    private void Registra() {
        List<PoolInterne.Scambio> scelti = new ArrayList<>();
        for (int i = 0; i < modelloProposte.getRowCount(); i++) {
            if (Boolean.TRUE.equals(modelloProposte.getValueAt(i, 0))) scelti.add(ripiego.proposte.get(i));
        }
        if (scelti.isEmpty()) {
            Messaggi.InfoMessage("Scambi delle pool interne", "Nessuno scambio spuntato.\nSpunta gli scambi da registrare nella colonna Registra.", this);
            return;
        }
        Set<String> dichiarati = PoolInterne.AnniConDefinitiva.get();
        Set<String> anni = new java.util.TreeSet<>();
        StringBuilder elenco = new StringBuilder();
        for (PoolInterne.Scambio s : scelti) {
            elenco.append(PoolInterne.Descrizione(s)).append("\n");
            String anno = s.riga[1].substring(0, 4);
            if (dichiarati.contains(anno)) anni.add(anno);
        }
        int n = scelti.size();
        AppDialog.DialogResult esito = AppDialog.builder(this)
                .windowTitle("Scambi delle pool interne")
                .bodyTitle(n == 1 ? "Registrare uno scambio?" : "Registrare " + n + " scambi?")
                .showTitleInBody(true)
                .theme()
                .type(anni.isEmpty() ? AppDialog.DialogType.INFO : AppDialog.DialogType.WARNING)
                .message("Ogni scambio va sul sotto-wallet della pool, nello stesso secondo del ritiro e prima di lui.\n"
                        + "Il costo di carico passa dalla moneta data a quella ricevuta."
                        + (anni.isEmpty() ? "" : "\nAlcuni scambi hanno la data in anni con una dichiarazione definitiva archiviata ("
                        + String.join(", ", anni) + ").\nCambiano le plusvalenze e le giacenze di quegli anni e il confronto con la "
                        + "definitiva segnalerà la differenza."))
                .detailsScrollable()
                .details(elenco.toString())
                .action(AppDialog.DialogAction.builder("registra", n == 1 ? "Registralo" : "Registrali")
                        .role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (esito == null || !esito.isAction("registra")) return;
        PoolInterne.ScriviRipiego(scelti);
        //Anche con zero righe nuove (già in archivio) le gambe dei ritiri sono state marcate: si ricalcola lo stesso
        scritto = true;
        dispose();
    }
}
