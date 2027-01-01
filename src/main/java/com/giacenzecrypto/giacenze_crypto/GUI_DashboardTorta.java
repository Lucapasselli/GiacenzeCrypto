package com.giacenzecrypto.giacenze_crypto;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Il grafico a torta dei possedimenti cripto a fine periodo, un riquadro della Dashboard ({@link Principale_DashboardLayout.Grafico#TORTA_POSSEDIMENTI}).
 * La stessa classe disegna anche la torta <b>per gruppo wallet</b> ({@link Principale_DashboardLayout.Grafico#TORTA_GRUPPI}): una fetta per
 * gruppo (con il suo alias), valutato con il totale delle sue monete, e un clic apre le monete di quel gruppo. Cambiano solo i testi, le
 * fette e il clic: il disegno, i colori e il comportamento del mouse sono gli stessi.
 *
 * <p>Non calcola niente: riceve la {@link Principale_Dashboard.Composizione} dell'anno già valutata (la stessa che somma al riquadro
 * <i>Valore a fine anno</i>) e la divide in fette con {@link Principale_Dashboard#Fette}. Con il mouse sopra una fetta (o la sua riga
 * nella legenda) la fetta si stacca e un suggerimento dice quantità, valore e quota. Un clic apre l'elenco completo
 * ({@link GUI_DashboardPossedimenti}), che è anche la vista a tabella del grafico.</p>
 *
 * <p>Dipinto a mano come gli altri grafici della Dashboard (nessuna libreria). Le tinte sono le otto della palette categoriale in ordine
 * fisso, una per fetta secondo la posizione, con la variante per il tema scuro scelta dal colore dello sfondo, mai dal nome del tema.
 * <i>Altri</i> è grigio, mai una tinta della palette.</p>
 */
final class GUI_DashboardTorta {

    private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color[] TINTE_CHIARO = {new Color(0x257de0), new Color(0xf47230), new Color(0x00b894), new Color(0xf2a600),
        new Color(0xee7fac), new Color(0x008a17), new Color(0x6a4ce2), new Color(0xec4647)};
    private static final Color[] TINTE_SCURO = {new Color(0x338ced), new Color(0xe76624), new Color(0x00a888), new Color(0xd28e05),
        new Color(0xe24d8b), new Color(0x0aac23), new Color(0x9887ef), new Color(0xeb6263)};
    private static final Color ALTRI_CHIARO = new Color(0xa6a6a6);
    private static final Color ALTRI_SCURO = new Color(0x707070);
    /** Quanto si stacca la fetta sotto il mouse, in pixel. */
    private static final int SCOSTAMENTO = 7;
    private static final int LEGENDA_MASSIMA = 360;
    /** Quante monete elenca il suggerimento di <i>Altri</i>. */
    private static final int MONETE_NEL_SUGGERIMENTO = 10;

    private final Torta torta = new Torta();
    private final boolean perGruppo;
    private final String titoloBase;
    private final JTextArea titolo;
    private final JTextArea nota = GUI_Dashboard.TestoACapo(" ");
    private final JPanel riquadro = new JPanel(new BorderLayout(0, 4));
    private Principale_Dashboard.Composizione composizione;
    /** Solo per gruppo: ciò che possiede ogni gruppo ({@code "Wallet 04"}) e come il gruppo è scritto nelle fette. */
    private Map<String, Principale_Dashboard.Composizione> composizioneGruppi = Map.of();
    private final Map<String, String> gruppoDaNome = new HashMap<>();
    private String data = "";

    GUI_DashboardTorta() {
        this(false);
    }

    /** @param perGruppo {@code true} per la torta divisa per gruppo wallet, {@code false} per quella delle monete */
    GUI_DashboardTorta(boolean perGruppo) {
        this.perGruppo = perGruppo;
        this.titoloBase = perGruppo ? "Possedimenti cripto per gruppo wallet" : "Possedimenti cripto a fine periodo";
        this.titolo = GUI_Dashboard.TestoACapo(titoloBase);
        riquadro.add(titolo, BorderLayout.NORTH);
        riquadro.add(torta, BorderLayout.CENTER);
        riquadro.add(nota, BorderLayout.SOUTH);
        riquadro.setPreferredSize(new Dimension(450, 300));
    }

    JPanel Riquadro() {
        return riquadro;
    }

    /** Al posto della torta c'è un messaggio: valore in calcolo, rimandato, anno appena iniziato. */
    void Messaggio(String testo) {
        composizione = null;
        composizioneGruppi = Map.of();
        titolo.setText(titoloBase);
        nota.setText(" ");
        torta.Imposta(List.of(), testo);
    }

    /**
     * Mostra la composizione.
     *
     * @param fineAl l'ultimo giorno compreso ({@code yyyy-MM-dd}): per l'anno in corso è oggi con i prezzi di adesso, ieri senza
     * @param prezziIstante quando sono stati scaricati i prezzi di adesso (millisecondi), zero se i prezzi sono quelli già nel programma
     * @param daCache le monete senza un prezzo di adesso, valutate con l'ultimo prezzo salvato
     */
    void Imposta(Principale_Dashboard.Composizione nuova, String fineAl, long prezziIstante, int daCache) {
        Imposta(nuova, Map.of(), fineAl, prezziIstante, daCache);
    }

    /**
     * Come {@link #Imposta(Principale_Dashboard.Composizione, String, long, int)}; la torta per gruppo divide {@code nuova} nei gruppi di
     * {@code gruppi} (gruppo, {@code "Wallet 04"} → ciò che possiede), la torta delle monete li ignora.
     */
    void Imposta(Principale_Dashboard.Composizione nuova, Map<String, Principale_Dashboard.Composizione> gruppi, String fineAl,
            long prezziIstante, int daCache) {
        composizione = nuova;
        composizioneGruppi = gruppi;
        List<Principale_Dashboard.Fetta> fette;
        int n;
        gruppoDaNome.clear();
        if (perGruppo) {
            Map<String, String[]> alias = DatabaseH2.Pers_GruppoAlias_LeggiTabella();
            for (String g : gruppi.keySet()) gruppoDaNome.put(Principale_Dashboard.NomeGruppo(g, alias), g);
            fette = Principale_Dashboard.FettePerGruppo(gruppi, g -> Principale_Dashboard.NomeGruppo(g, alias));
            n = Principale_Dashboard.PosizioniPerGruppo(gruppi, g -> g).size();
        } else {
            fette = Principale_Dashboard.Fette(nuova.posizioni());
            n = nuova.posizioni().size();
        }
        LocalDate giorno = LocalDate.parse(fineAl);
        data = giorno.format(FORMATO_DATA);
        boolean inCorso = !fineAl.endsWith("-12-31");
        boolean adesso = prezziIstante > 0;
        String quando = (perGruppo ? "Possedimenti cripto per gruppo wallet al " : "Possedimenti cripto al ") + data + (inCorso ? (adesso ? ", prezzi di adesso (" + PrezziIstantanei.OraDi(prezziIstante) + ")"
                : ", anno in corso") : "");
        boolean mancanoPrezzi = !nuova.senzaPrezzo().isEmpty();
        if (n == 0) {
            //Niente da disegnare. Con dei prezzi mancanti un totale di zero euro direbbe che non si possiede niente, e non e' vero
            titolo.setText(quando + (mancanoPrezzi ? ": nessuna moneta con un prezzo.\nSi usano i prezzi già nel programma, di mercato o personalizzati."
                    : ": nessun possedimento."));
        } else {
            String unita = perGruppo ? (n == 1 ? " gruppo" : " gruppi") : (n == 1 ? " moneta" : " monete");
            titolo.setText(quando + ": " + Principale_Dashboard.Euro(nuova.Totale()) + " in " + n + unita
                    + ".\n" + (adesso ? "A prezzi di adesso o personalizzati" : "A prezzi di mercato o personalizzati")
                    + (perGruppo ? ", un gruppo wallet per fetta." : ", con tutti i wallet insieme.")
                    + (perGruppo ? "\nUn clic su una fetta apre le monete del gruppo." : "\nUn clic su una fetta apre l'elenco completo."));
        }
        List<String> senza = nuova.senzaPrezzo();
        String notaSenza = senza.isEmpty() ? "" : "Prezzo non trovato per " + senza.size() + (senza.size() == 1 ? " moneta" : " monete")
                + ", il loro valore non è nella torta: " + Elenco(senza, 6) + ".";
        String notaCache = adesso && daCache > 0 ? daCache + (daCache == 1 ? " moneta non ha" : " monete non hanno")
                + " un prezzo di adesso e " + (daCache == 1 ? "è valutata" : "sono valutate") + " con l'ultimo prezzo salvato." : "";
        String notaTutta = (notaSenza + (notaSenza.isEmpty() || notaCache.isEmpty() ? "" : "\n") + notaCache).trim();
        nota.setText(notaTutta.isEmpty() ? " " : notaTutta);
        torta.Imposta(fette, n == 0 ? (mancanoPrezzi ? "Nessun prezzo per i possedimenti di questa data"
                : "Nessun possedimento a questa data") : null);
    }

    private static String Elenco(List<String> nomi, int massimo) {
        if (nomi.size() <= massimo) return String.join(", ", nomi);
        return String.join(", ", nomi.subList(0, massimo)) + " e altre " + (nomi.size() - massimo);
    }

    /** Il clic su una fetta: l'elenco delle monete (selezionata quella cliccata), per gruppo quello delle monete del gruppo o dei gruppi di <i>Altri</i>. */
    private void ApriElenco(Principale_Dashboard.Fetta fetta) {
        if (composizione == null) return;
        java.awt.Window finestra = SwingUtilities.getWindowAncestor(torta);
        if (!perGruppo) {
            GUI_DashboardPossedimenti.Mostra(finestra, data, composizione, fetta.contenute().get(0).moneta());
            return;
        }
        if (fetta.altri()) {
            //Altri: i gruppi che la compongono, uno per riga
            GUI_DashboardPossedimenti.MostraGruppo(finestra, data, null,
                    new Principale_Dashboard.Composizione(Principale_Dashboard.PosizioniPerGruppo(composizioneGruppi,
                            g -> NomeDelGruppo(g)), List.of()), null);
            return;
        }
        String nome = fetta.contenute().get(0).moneta();
        Principale_Dashboard.Composizione delGruppo = composizioneGruppi.get(gruppoDaNome.get(nome));
        if (delGruppo != null) GUI_DashboardPossedimenti.MostraGruppo(finestra, data, nome, delGruppo, null);
    }

    /** Il nome mostrato di un gruppo, quello delle fette. */
    private String NomeDelGruppo(String gruppo) {
        for (Map.Entry<String, String> e : gruppoDaNome.entrySet()) if (e.getValue().equals(gruppo)) return e.getKey();
        return gruppo;
    }

    /** Il testo di un suggerimento HTML non deve poter aprire un tag: un nome di token arriva da fuori. */
    private static String Pulito(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** I colori delle fette in ordine, secondo il tema (scuro riconosciuto dallo sfondo). */
    static Color Tinta(int posizione, boolean altri) {
        boolean scuro = GUI_DashboardAndamento.Scuro();
        if (altri) return scuro ? ALTRI_SCURO : ALTRI_CHIARO;
        Color[] tinte = scuro ? TINTE_SCURO : TINTE_CHIARO;
        return tinte[posizione % tinte.length];
    }

    /** Il disegno: la torta a sinistra, la legenda a destra, entrambe sensibili al mouse. */
    private final class Torta extends JPanel {
        private List<Principale_Dashboard.Fetta> fette = List.of();
        private String messaggio = "Calcolo in corso";
        private BigDecimal totale = BigDecimal.ZERO;
        private int sotto = -1;
        //Geometria dell'ultimo disegno, per capire su che cosa si trova il mouse
        private double cx;
        private double cy;
        private double raggio;
        private double[] inizioGradi = new double[0];
        private double[] ampiezzaGradi = new double[0];
        private final List<Rectangle> righeLegenda = new ArrayList<>();

        Torta() {
            setOpaque(true);
            setMinimumSize(new Dimension(260, 160));
            setToolTipText("");
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    Sposta(Indice(e.getX(), e.getY()));
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    Sposta(-1);
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    int i = Indice(e.getX(), e.getY());
                    if (i < 0 || i >= fette.size()) return;
                    ApriElenco(fette.get(i));
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        void Imposta(List<Principale_Dashboard.Fetta> nuove, String nuovoMessaggio) {
            fette = nuove;
            messaggio = nuovoMessaggio;
            totale = BigDecimal.ZERO;
            for (Principale_Dashboard.Fetta f : nuove) totale = totale.add(f.valore());
            sotto = -1;
            setCursor(Cursor.getDefaultCursor());
            repaint();
        }

        private void Sposta(int indice) {
            if (indice == sotto) return;
            sotto = indice;
            setCursor(indice >= 0 ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
            repaint();
        }

        /** La fetta sotto il punto, nella torta o nella legenda, {@code -1} se nessuna. */
        private int Indice(int x, int y) {
            if (fette.isEmpty() || inizioGradi.length != fette.size()) return -1;
            for (int i = 0; i < righeLegenda.size() && i < fette.size(); i++) {
                if (righeLegenda.get(i).contains(x, y)) return i;
            }
            double dx = x - cx;
            double dy = y - cy;
            if (Math.hypot(dx, dy) > raggio + SCOSTAMENTO) return -1;
            //Gradi in senso orario dalle 12, come sono disposte le fette
            double gradi = Math.toDegrees(Math.atan2(dx, -dy));
            if (gradi < 0) gradi += 360;
            for (int i = 0; i < fette.size(); i++) {
                if (gradi >= inizioGradi[i] && gradi < inizioGradi[i] + ampiezzaGradi[i]) return i;
            }
            return fette.size() - 1;
        }

        @Override
        public String getToolTipText(MouseEvent e) {
            int i = Indice(e.getX(), e.getY());
            if (i < 0 || i >= fette.size()) return null;
            Principale_Dashboard.Fetta f = fette.get(i);
            String quota = Percentuale(f.valore());
            if (f.altri()) {
                StringBuilder sb = new StringBuilder("<html><b>").append(Pulito(f.etichetta())).append("</b><br>Valore ")
                        .append(Principale_Dashboard.Euro(f.valore())).append("<br>Quota ").append(quota).append("<br>");
                List<Principale_Dashboard.Posizione> c = f.contenute();
                for (int k = 0; k < Math.min(c.size(), MONETE_NEL_SUGGERIMENTO); k++) {
                    sb.append("<br>").append(Pulito(NomiNFT.InRiga(c.get(k).moneta()))).append(" ").append(Principale_Dashboard.Euro(c.get(k).valore()));
                }
                if (c.size() > MONETE_NEL_SUGGERIMENTO) sb.append("<br>e altre ").append(c.size() - MONETE_NEL_SUGGERIMENTO);
                return sb.append("<br><br><i>Clic per l'elenco completo</i></html>").toString();
            }
            Principale_Dashboard.Posizione p = f.contenute().get(0);
            if (perGruppo) {
                Principale_Dashboard.Composizione c = composizioneGruppi.get(gruppoDaNome.get(p.moneta()));
                int monete = c == null ? 0 : c.posizioni().size();
                return "<html><b>" + Pulito(p.moneta()) + "</b><br>" + monete + (monete == 1 ? " moneta" : " monete")
                        + "<br>Valore " + Principale_Dashboard.Euro(p.valore()) + "<br>Quota " + quota
                        + "<br><i>Clic per le monete del gruppo</i></html>";
            }
            return "<html><b>" + Pulito(NomiNFT.InRiga(p.moneta())) + "</b><br>Quantità " + Principale_Dashboard.Quantita(p.quantita())
                    + "<br>Valore " + Principale_Dashboard.Euro(p.valore()) + "<br>Quota " + quota
                    + "<br><i>Clic per l'elenco completo</i></html>";
        }

        private String Percentuale(BigDecimal valore) {
            return Funzioni.formattaBigDecimal(Principale_Dashboard.Quota(valore, totale), true) + "%";
        }

        @Override
        protected void paintComponent(Graphics g) {
            Color fondo = UIManager.getColor("TextField.background");
            setBackground(fondo == null ? Color.WHITE : fondo);
            super.paintComponent(g);
            righeLegenda.clear();
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                Color testo = UIManager.getColor("Label.foreground");
                g2.setFont(UIManager.getFont("Label.font"));
                FontMetrics fm = g2.getFontMetrics();
                int w = getWidth();
                int h = getHeight();
                if (fette.isEmpty() || totale.signum() <= 0) {
                    inizioGradi = new double[0];
                    ampiezzaGradi = new double[0];
                    g2.setColor(testo);
                    String m = messaggio == null ? "Nessun possedimento" : messaggio;
                    g2.drawString(m, Math.max(4, (w - fm.stringWidth(m)) / 2), h / 2);
                    return;
                }
                final int margine = 12;
                boolean conLegenda = w >= 300;
                int lato = Math.min(h - 2 * margine, conLegenda ? (int) (w * 0.42) : w - 2 * margine);
                if (lato < 70) return;
                int larghezzaLegenda = conLegenda ? Math.min(LEGENDA_MASSIMA, w - lato - 3 * margine) : 0;
                //Torta e legenda sono un gruppo solo, al centro: su un monitor largo non restano ai due estremi
                int gruppo = lato + (conLegenda ? margine * 2 + larghezzaLegenda : 0);
                int sinistra = Math.max(margine, (w - gruppo) / 2);
                raggio = (lato - 2 * SCOSTAMENTO) / 2.0;
                cx = sinistra + lato / 2.0;
                cy = h / 2.0;

                inizioGradi = new double[fette.size()];
                ampiezzaGradi = new double[fette.size()];
                double accumulati = 0;
                for (int i = 0; i < fette.size(); i++) {
                    inizioGradi[i] = accumulati;
                    ampiezzaGradi[i] = 360.0 * fette.get(i).valore().doubleValue() / totale.doubleValue();
                    accumulati += ampiezzaGradi[i];
                }
                //La fetta sotto il mouse si disegna per ultima, così lo scostamento non finisce sotto le vicine
                for (int pass = 0; pass < 2; pass++) {
                    for (int i = 0; i < fette.size(); i++) {
                        if ((i == sotto) != (pass == 1)) continue;
                        double meta = Math.toRadians(inizioGradi[i] + ampiezzaGradi[i] / 2);
                        double dx = i == sotto ? SCOSTAMENTO * Math.sin(meta) : 0;
                        double dy = i == sotto ? -SCOSTAMENTO * Math.cos(meta) : 0;
                        Arc2D.Double fetta = new Arc2D.Double(cx - raggio + dx, cy - raggio + dy, 2 * raggio, 2 * raggio,
                                90 - inizioGradi[i], -ampiezzaGradi[i], Arc2D.PIE);
                        g2.setColor(Tinta(i, fette.get(i).altri()));
                        g2.fill(fetta);
                        //Tra una fetta e l'altra un filo del colore dello sfondo
                        g2.setColor(fondo == null ? Color.WHITE : fondo);
                        g2.setStroke(new BasicStroke(2f));
                        g2.draw(fetta);
                    }
                }

                if (conLegenda && larghezzaLegenda > 120) Legenda(g2, fm, testo, sinistra + lato + margine * 2, larghezzaLegenda, h, margine);
            } finally {
                g2.dispose();
            }
        }

        /** Una riga per fetta: tinta, nome, quota e, se c'è posto, valore. La riga sotto il mouse è in grassetto. */
        private void Legenda(Graphics2D g2, FontMetrics fm, Color testo, int x, int larghezza, int altezza, int margine) {
            int righe = fette.size();
            int passo = Math.max(fm.getHeight() + 1, Math.min(fm.getHeight() + 8, (altezza - 2 * margine) / righe));
            int y0 = Math.max(margine / 2, (altezza - righe * passo) / 2);
            Font normale = g2.getFont();
            Font grassetto = normale.deriveFont(Font.BOLD);
            //Le colonne si misurano sul testo (la riga sotto il mouse e' in grassetto, un po' piu' larga): il valore si vede solo se il
            //nome ha ancora un po' di posto
            FontMetrics fmGrassetto = g2.getFontMetrics(grassetto);
            int larghezzaValore = 0;
            for (Principale_Dashboard.Fetta f : fette) larghezzaValore = Math.max(larghezzaValore, fmGrassetto.stringWidth(Principale_Dashboard.Euro(f.valore())));
            int larghezzaQuota = fmGrassetto.stringWidth("100,00%");
            boolean conValore = larghezza >= 18 + 70 + larghezzaQuota + 12 + larghezzaValore;
            int colonnaValore = x + larghezza;
            int colonnaQuota = conValore ? colonnaValore - larghezzaValore - 12 : x + larghezza;
            Color evidenza = UIManager.getColor("Table.selectionBackground");
            for (int i = 0; i < righe; i++) {
                Principale_Dashboard.Fetta f = fette.get(i);
                Rectangle area = new Rectangle(x - 6, y0 + i * passo, larghezza + 12, passo);
                righeLegenda.add(area);
                if (i == sotto && evidenza != null) {
                    g2.setColor(new Color(evidenza.getRed(), evidenza.getGreen(), evidenza.getBlue(), 55));
                    g2.fillRoundRect(area.x, area.y, area.width, area.height, 6, 6);
                }
                int base = area.y + (passo + fm.getAscent() - fm.getDescent()) / 2;
                g2.setColor(Tinta(i, f.altri()));
                g2.fillRect(x, area.y + (passo - 10) / 2, 10, 10);
                g2.setColor(testo);
                g2.setFont(i == sotto ? grassetto : normale);
                FontMetrics fmRiga = g2.getFontMetrics();
                String quota = Percentuale(f.valore());
                int spazioNome = colonnaQuota - fmRiga.stringWidth(quota) - 12 - (x + 18);
                g2.drawString(Taglia(NomiNFT.InRiga(f.etichetta()), fmRiga, spazioNome), x + 18, base);
                g2.drawString(quota, colonnaQuota - fmRiga.stringWidth(quota), base);
                if (conValore) {
                    String valore = Principale_Dashboard.Euro(f.valore());
                    g2.drawString(valore, colonnaValore - fmRiga.stringWidth(valore), base);
                }
                g2.setFont(normale);
            }
        }

        private static String Taglia(String testo, FontMetrics fm, int massimo) {
            if (massimo <= 0) return "";
            if (fm.stringWidth(testo) <= massimo) return testo;
            String t = testo;
            while (t.length() > 1 && fm.stringWidth(t + "…") > massimo) t = t.substring(0, t.length() - 1);
            return t + "…";
        }
    }
}
