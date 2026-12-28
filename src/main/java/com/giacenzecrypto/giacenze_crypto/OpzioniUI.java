package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Dichiarazione;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

/** I pezzi in comune fra le pagine di <i>Opzioni</i> che cambiano i calcoli ({@link GUI_Opzioni_Pannello}, {@link GUI_Emoney_Pannello}). */
final class OpzioniUI {

    private OpzioniUI() {
    }

    /** Un titolo in grassetto che va a capo se è lungo. */
    static JTextArea Titolone(String testo, float inPiu) {
        JTextArea t = GUI_Dashboard.TestoACapo(testo);
        t.setFont(Grande("", inPiu).getFont());
        return t;
    }

    static JButton Pulsante(String testo, String icona, boolean primario, Runnable azione) {
        JButton b = SezioniUI.Bottone(testo, icona, null);
        if (primario) Primario(b, testo, icona, null);
        else Secondario(b, testo, icona, null);
        b.addActionListener(e -> azione.run());
        return b;
    }

    /** Una tabellina senza bordi: la prima riga sono i titoli, la prima colonna va a sinistra e le altre a destra. */
    static JPanel Tabellina(List<String[]> righe, int grassetto) {
        JPanel g = new JPanel(new GridLayout(0, righe.get(0).length, 6, 5));
        g.setOpaque(false);
        for (int r = 0; r < righe.size(); r++) {
            for (int c = 0; c < righe.get(r).length; c++) {
                String t = righe.get(r)[c];
                JLabel l = r == 0 ? MascheraUI.EtichettaPiccola(t) : r == grassetto ? Grande(t, 0f) : new JLabel(t);
                if (c > 0) l.setHorizontalAlignment(SwingConstants.RIGHT);
                l.setToolTipText(t.isBlank() ? null : t);
                g.add(l);
            }
        }
        return g;
    }

    /**
     * La plusvalenza degli anni che cambiano.
     *
     * @param titoli    il nome di ogni risultato, nello stesso ordine
     * @param risultati per anno, il primo è quello da cui si parte
     */
    static List<JComponent> Confronto(List<String> titoli, List<TreeMap<String, BigDecimal>> risultati) {
        List<String> anni = Principale_OpzioniVista.AnniCambiati(risultati);
        String uguali = Principale_OpzioniVista.AnniUguali(risultati);
        if (anni.isEmpty()) return List.of(GUI_Dashboard.TestoACapo("Con i tuoi movimenti la plusvalenza non cambia in nessun anno."));
        boolean differenza = risultati.size() == 2;
        List<String[]> righe = new ArrayList<>();
        List<String> testa = new ArrayList<>(List.of("Anno"));
        testa.addAll(titoli);
        if (differenza) testa.add("Differenza");
        righe.add(testa.toArray(String[]::new));
        for (String a : anni) {
            List<String> r = new ArrayList<>(List.of(a));
            for (Map<String, BigDecimal> x : risultati) r.add(SezioniUI.ConSimbolo(x.getOrDefault(a, BigDecimal.ZERO)));
            if (differenza) {
                BigDecimal d = risultati.get(1).getOrDefault(a, BigDecimal.ZERO).subtract(risultati.get(0).getOrDefault(a, BigDecimal.ZERO));
                r.add((d.signum() > 0 ? "+" : "") + SezioniUI.ConSimbolo(d));
            }
            righe.add(r.toArray(String[]::new));
        }
        return List.of(Tabellina(righe, -1), SezioniUI.Nota("Plusvalenza cripto dell'anno." + (uguali.isEmpty() ? "" : "\n" + uguali)));
    }

    /** Le dichiarazioni presentate con la loro scelta, vuoto se non ce n'è nessuna che la riguarda. */
    static List<JComponent> Presentate(List<String> righe, Runnable apriArchivio) {
        if (righe.isEmpty()) return List.of();
        List<JComponent> l = new ArrayList<>();
        for (String r : righe.subList(0, Math.min(5, righe.size()))) {
            int due = r.indexOf(": ");
            JLabel anno = Testuale(Grande(r.substring(0, due), 0f));
            l.add(MascheraUI.Colonna(0, anno, GUI_Dashboard.TestoACapo(Maiuscola(r.substring(due + 2)) + (r.endsWith("*") ? "" : "."))));
        }
        if (righe.size() > 5) l.add(SezioniUI.Nota(righe.size() == 6 ? "E un altro anno." : "E altri " + (righe.size() - 5) + " anni."));
        if (righe.stream().anyMatch(r -> r.endsWith("*"))) l.add(SezioniUI.Nota(Principale_OpzioniVista.NOTA_DUBBIO));
        l.add(SezioniUI.Nota("I numeri in archivio non cambiano."));
        l.add(Pulsante("Apri l'archivio", "Documento", false, apriArchivio));
        return l;
    }

    static String Maiuscola(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** Una scheda di destra che si vede solo se ha qualcosa dentro. */
    static final class Scheda {
        private final JPanel dentro = Bordo(0, 0);
        final JPanel scheda;

        Scheda(String titolo) {
            scheda = titolo == null ? Riquadro(dentro, 12) : MascheraUI.Scheda(titolo, dentro, null);
        }

        void Mostra(int distanza, List<? extends JComponent> che) {
            Metti(dentro, distanza, che);
            scheda.setVisible(!che.isEmpty());
        }
    }

    /** Un'area del colore del testo secondario, a tutta larghezza. */
    static JTextArea Spento(String testo) {
        JTextArea t = GUI_Dashboard.TestoACapo(testo);
        t.setForeground(MascheraUI.ColoreSecondario());
        return t;
    }

    /**
     * Le prove già fatte ({@link Calcoli_PlusvalenzeNew#Prova}), buone finché un ricalcolo non cambia i movimenti. Su un archivio grande una prova dura qualche
     * secondo e blocca la finestra, quindi parte solo a richiesta.
     */
    static final class Prove {
        /** Oltre questo tempo, in millisecondi, la prova non parte da sola. */
        static final long DA_SOLA = 450;

        private final Map<String, TreeMap<String, BigDecimal>> fatte = new HashMap<>();
        private long passata = -1;

        private void Controlla() {
            if (passata != Calcoli_PlusvalenzeNew.Passate()) fatte.clear();
            passata = Calcoli_PlusvalenzeNew.Passate();
        }

        /** I millisecondi che ci vogliono per {@code quante} prove, ognuna con il ricalcolo che rimette tutto com'era. */
        static long Durata(int quante) {
            return Calcoli_PlusvalenzeNew.DurataUltimaCompleta * 2 * quante;
        }

        /** @return {@code null} se le prove non sono ancora state fatte e ci vorrebbe troppo per farle senza chiedere */
        List<TreeMap<String, BigDecimal>> Fai(boolean richiesta, List<String> chiavi, List<Supplier<TreeMap<String, BigDecimal>>> prove) {
            Controlla();
            int mancano = (int) chiavi.stream().filter(k -> !fatte.containsKey(k)).count();
            if (!richiesta && mancano > 0 && Durata(mancano) > DA_SOLA) return null;
            List<TreeMap<String, BigDecimal>> l = new ArrayList<>();
            for (int i = 0; i < chiavi.size(); i++) {
                TreeMap<String, BigDecimal> r = fatte.get(chiavi.get(i));
                if (r == null) fatte.put(chiavi.get(i), r = prove.get(i).get());
                l.add(r);
            }
            //per ultimi i numeri di adesso: la prima prova rifà anche i calcoli rimasti indietro
            l.add(0, Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values()));
            return l;
        }

        /** Il pulsante al posto dei numeri, quando la prova non parte da sola. */
        static List<JComponent> Chiedi(int quante, Runnable calcola) {
            long s = Math.max(1, Math.round(Durata(quante) / 1000.0));
            return List.of(Spento("Il programma può rifare i calcoli con l'altra scelta e mostrarti come cambia la plusvalenza di ogni anno.\nCi vuole circa " + (s == 1 ? "un secondo" : s + " secondi") + ", la tua scelta resta com'è."),
                    Pulsante("Calcola la differenza", "Calcolatrice", false, calcola));
        }
    }

    /** Le dichiarazioni archiviate, vuoto se la cartella non si legge. */
    static Collection<Dichiarazione> Archivio() {
        try {
            return Dichiarazioni.Elenco();
        } catch (RuntimeException e) {
            LoggerGC.ScriviErrore(e);
            return List.of();
        }
    }

    /** La larghezza che serve a un gruppo di pulsanti perché le righe di un elenco li abbiano incolonnati. */
    static JPanel Incolonnato(JComponent c, int largo) {
        JPanel p = Bordo(0, 0);
        p.add(c, java.awt.BorderLayout.WEST);
        p.setPreferredSize(new Dimension(Math.max(largo, c.getPreferredSize().width), c.getPreferredSize().height));
        return p;
    }

    static java.awt.Color Testo() {
        return UIManager.getColor("Label.foreground");
    }
}
