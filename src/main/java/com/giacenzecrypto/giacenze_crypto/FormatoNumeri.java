package com.giacenzecrypto.giacenze_crypto;

import java.awt.Component;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

/**
 * I numeri delle tabelle di <i>Giacenze a data</i> in formato italiano ({@code 8.159,53}, {@code 0,1099}): punto per le migliaia,
 * virgola per i decimali, allineati a destra.
 *
 * <p>È solo presentazione: il model resta com'è (numeri o stringhe con il punto decimale), quindi ordinamento, somme nelle
 * intestazioni, filtri, esportazioni e confronti non cambiano. {@link #Avvolgi} fa lavorare prima il renderer che c'è già (colori,
 * microsaldi, confronto con la blockchain) e poi riscrive il testo delle sole colonne numeriche: un testo che non è un numero
 * ({@code n.d.}, un avviso) resta com'è.</p>
 */
final class FormatoNumeri {

    /** Che cifre mostrare: le quantità come sono, gli importi con almeno due decimali (e al massimo otto, per i prezzi dei token piccoli). */
    enum Tipo {
        QUANTITA, EURO
    }

    /** Colonne di model della tabella dei token (vedi {@code Principale}: 4 Qta, 5 valore, 6 costo, 7 e 8 unitari, 9 plus/minus, 12 Qta blockchain). */
    static final Map<Integer, Tipo> TOKEN = Map.of(4, Tipo.QUANTITA, 5, Tipo.EURO, 6, Tipo.EURO, 7, Tipo.EURO, 8, Tipo.EURO,
            9, Tipo.EURO, 12, Tipo.QUANTITA);

    /** Colonne di model del dettaglio dei movimenti (5 Quantità, 6 valore, 7 Qta residua, 13-17 costi e prezzi, 18 Qta blockchain). */
    static final Map<Integer, Tipo> DETTAGLIO = Map.of(5, Tipo.QUANTITA, 6, Tipo.EURO, 7, Tipo.QUANTITA, 13, Tipo.EURO,
            14, Tipo.EURO, 15, Tipo.EURO, 16, Tipo.EURO, 17, Tipo.EURO, 18, Tipo.QUANTITA);

    private FormatoNumeri() {
    }

    /**
     * Il numero in formato italiano, oppure {@code null} se il testo non è un numero (vuoto compreso).
     *
     * @param testo il numero col punto decimale, anche in notazione scientifica ({@code 2.5E-9}) o col segno
     */
    static String Formatta(String testo, Tipo tipo) {
        if (testo == null || testo.isBlank()) {
            return null;
        }
        BigDecimal v;
        try {
            v = new BigDecimal(testo.trim());
        } catch (NumberFormatException e) {
            return null;
        }
        if (tipo == Tipo.EURO) {
            if (v.scale() > 8) {
                v = v.setScale(8, RoundingMode.HALF_UP);
            }
            v = v.stripTrailingZeros();
            if (v.scale() < 2) {
                v = v.setScale(2);
            }
        }
        String piano = v.toPlainString();
        boolean negativo = piano.startsWith("-");
        if (negativo) {
            piano = piano.substring(1);
        }
        int punto = piano.indexOf('.');
        String intero = punto < 0 ? piano : piano.substring(0, punto);
        String decimali = punto < 0 ? "" : piano.substring(punto + 1);
        StringBuilder gruppi = new StringBuilder();
        for (int i = 0; i < intero.length(); i++) {
            if (i > 0 && (intero.length() - i) % 3 == 0) {
                gruppi.append('.');
            }
            gruppi.append(intero.charAt(i));
        }
        return (negativo ? "-" : "") + gruppi + (decimali.isEmpty() ? "" : "," + decimali);
    }

    /**
     * Un renderer che fa lavorare {@code base} e poi mette in formato italiano il testo delle colonne numeriche, allineandole a destra.
     * Resta un {@link DefaultTableCellRenderer} per chi lo converte. Le colonne si dicono per indice di <b>model</b>: con le colonne
     * nascoste o riordinate dall'utente l'indice di vista non coincide.
     */
    static DefaultTableCellRenderer Avvolgi(TableCellRenderer base, Map<Integer, Tipo> colonne) {
        return new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable tabella, Object valore, boolean selezionata, boolean fuoco,
                    int riga, int colonnaVista) {
                Component c = base.getTableCellRendererComponent(tabella, valore, selezionata, fuoco, riga, colonnaVista);
                if (c instanceof JLabel l) {
                    Tipo tipo = colonne.get(tabella.convertColumnIndexToModel(colonnaVista));
                    if (tipo != null) {
                        String formattato = Formatta(l.getText(), tipo);
                        if (formattato != null) {
                            l.setText(formattato);
                        }
                        l.setHorizontalAlignment(SwingConstants.RIGHT);
                    } else if (l.getHorizontalAlignment() == SwingConstants.RIGHT) {
                        //il renderer di base è uno solo per tutte le colonne: l'allineamento a destra non deve passare alle altre
                        l.setHorizontalAlignment(SwingConstants.LEFT);
                    }
                }
                return c;
            }
        };
    }
}
