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

    /** Colonne di model dei lotti nel dettaglio LiFo (5 quantità, 6 costo di carico, 8 costo unitario). */
    static final Map<Integer, Tipo> LOTTI = Map.of(5, Tipo.QUANTITA, 6, Tipo.EURO, 8, Tipo.EURO);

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

    /** Un punto solo con tre cifre dopo, e davanti da una a tre cifre che non cominciano per zero: è l'unico testo che si può leggere in due modi. */
    private static final String DUBBIO = "-?[1-9]\\d{0,2}\\.\\d{3}";

    private static String Pulito(String testo) {
        return testo == null ? "" : testo.replace("€", "").replace("$", "").replaceAll("[\\s\\u00A0]", "");
    }

    /**
     * @return {@code true} se il testo si può leggere in due modi, come {@code 1.234}: chi scrive a mano intende uno virgola duecentotrentaquattro, chi ricopia un numero
     *         mostrato dal programma milleduecentotrentaquattro. Prima di usarlo lo si chiede, con {@link NumeroDubbio}. {@code 0.500} e {@code 1234.567} non sono
     *         dubbi, perché il punto lì non può separare le migliaia
     */
    static boolean Dubbio(String testo) {
        return Pulito(testo).matches(DUBBIO);
    }

    /** Un testo {@link #Dubbio} riscritto con la virgola dei decimali, ai centesimi se è un importo. */
    static String ConDecimali(String testo, boolean centesimi) {
        return centesimi ? PerCampo(Leggi(testo)) : Pulito(testo).replace('.', ',');
    }

    /** Un testo {@link #Dubbio} riscritto come numero intero. */
    static String SenzaPunto(String testo) {
        return Pulito(testo).replace(".", "");
    }

    /**
     * Il numero scritto a mano, senza segno e senza spazi. Il punto e la virgola separano tutti e due i decimali. Il punto separa le migliaia solo dove non può fare altro,
     * cioè se ce n'è più di uno o se dopo c'è la virgola ({@code 1.234.567}, {@code 1.234,56}), e lo stesso vale per la virgola prima di un punto ({@code 1,234.56}).
     */
    private static BigDecimal Numero(String t) {
        if (t.matches("\\d+([.,]\\d*)?|[.,]\\d+")) return new BigDecimal(t.replace(',', '.'));
        if (t.matches("[1-9]\\d{0,2}((\\.\\d{3})+,\\d*|(\\.\\d{3}){2,})")) return new BigDecimal(t.replace(".", "").replace(',', '.'));
        return t.matches("[1-9]\\d{0,2}(,\\d{3})+\\.\\d*") ? new BigDecimal(t.replace(",", "")) : null;
    }

    /**
     * Legge un importo in euro scritto in un campo, ai centesimi. È l'unico lettore degli importi delle finestre di Dichiarazioni, e chi riempie quei campi usa
     * {@link #PerCampo}, che questo metodo rilegge identico. Un testo {@link #Dubbio} si legge con i decimali, ma prima di usarlo va chiesto con {@link NumeroDubbio}.
     *
     * @return l'importo con due decimali, anche negativo, {@code null} se il testo è vuoto o non è un numero
     */
    static BigDecimal Leggi(String testo) {
        String t = Pulito(testo);
        boolean negativo = t.startsWith("-");
        BigDecimal v = Numero(negativo ? t.substring(1) : t);
        if (v == null) return null;
        v = v.setScale(2, RoundingMode.HALF_UP);
        return negativo ? v.negate() : v;
    }

    /**
     * Legge il prezzo di una moneta sola, che può avere quanti decimali servono ({@code 0,00001234}). Come per {@link #Leggi}, un testo {@link #Dubbio} si legge con i
     * decimali e prima di usarlo va chiesto.
     *
     * @return il prezzo, {@code null} se il testo è vuoto, negativo o non è un numero
     */
    static BigDecimal LeggiPrezzo(String testo) {
        return Numero(Pulito(testo));
    }

    /** @return l'importo come {@link #Leggi}, {@code null} anche se è negativo */
    static BigDecimal LeggiNonNegativo(String testo) {
        BigDecimal v = Leggi(testo);
        return v == null || v.signum() < 0 ? null : v;
    }

    /**
     * @return l'importo da mettere in un campo che si rilegge con {@link #Leggi}: ai centesimi, con la virgola e senza il punto delle
     *         migliaia, senza decimali se è intero, vuoto per {@code null}
     */
    static String PerCampo(BigDecimal importo) {
        if (importo == null) return "";
        BigDecimal v = importo.setScale(2, RoundingMode.HALF_UP);
        return (v.stripTrailingZeros().scale() <= 0 ? v.setScale(0) : v).toPlainString().replace('.', ',');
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
