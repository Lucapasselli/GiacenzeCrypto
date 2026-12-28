package com.giacenzecrypto.giacenze_crypto;

import com.toedter.calendar.JDateChooser;
import com.toedter.calendar.JTextFieldDateEditor;
import java.awt.Color;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.Date;
import javax.swing.UIManager;

/**
 * Il selettore di data del programma: mostra {@code gg/mm/aaaa} e, scrivendo a mano, legge tutte le forme di
 * {@link FunzioniDate#GiornoDigitato(String)}.
 *
 * <p>Il campo di {@link JDateChooser} legge con un {@link SimpleDateFormat} e sbaglia in due modi: {@code 01/02/25} diventa l'anno
 * 25 dopo Cristo, senza avvisi, e una data incollata nella forma {@code 2025-02-01} non viene letta. Qui cambia solo la lettura
 * del testo, e il nero della data su un fondo scuro: calendario, eventi e {@code getDate()} restano quelli della libreria, quindi chi lo usa continua a leggere un
 * {@link Date} e a convertirlo da sé in ISO per i dati.</p>
 *
 * <p>Un selettore nuovo si crea con questa classe, nel {@code .form} con {@code JavaCodeGenerator_CreateCodeCustom}, mai con
 * {@code new JDateChooser()} (lo controlla {@code SelettoreDataTest}).</p>
 */
public class SelettoreData extends JDateChooser {

    private static final long serialVersionUID = 1L;

    /** Come si vedono le date nei selettori. */
    static final String FORMATO = "dd/MM/yyyy";

    /** Un selettore senza data. */
    public SelettoreData() {
        super(null, FORMATO, new Campo());
        //l'icona a colori della libreria non segue il tema
        setIcon(new com.formdev.flatlaf.extras.FlatSVGIcon("Images/Calendario.svg", 16, 16));
        getCalendarButton().setToolTipText("Scegli dal calendario");
    }

    /** Il campo di testo: resta un {@link JTextFieldDateEditor}, perché i colori del tema si impostano su quel tipo. */
    private static final class Campo extends JTextFieldDateEditor {

        private static final long serialVersionUID = 1L;

        /** Il colore messo al posto del nero, {@code null} se il testo è nero o di un altro colore. */
        private Color alPostoDelNero;

        /**
         * La libreria scrive in nero fisso ogni data valida, a ogni {@code setDate}: su un fondo scuro (tema Scuro) non si leggerebbe, quindi lì il
         * nero diventa il colore del testo del tema. Sui fondi chiari resta nero, e il rosso e il verde di chi sta scrivendo non si toccano.
         */
        @Override
        public void setForeground(Color colore) {
            Color tema = UIManager.getColor("TextField.foreground");
            alPostoDelNero = Color.BLACK.equals(colore) && tema != null && Scuro(getBackground()) ? new Color(tema.getRGB()) : null;
            super.setForeground(alPostoDelNero != null ? alPostoDelNero : colore);
        }

        /** Chi cambia il fondo dopo aver messo la data ritrova un testo leggibile. */
        @Override
        public void setBackground(Color colore) {
            super.setBackground(colore);
            if (Color.BLACK.equals(getForeground()) || (alPostoDelNero != null && alPostoDelNero.equals(getForeground()))) setForeground(Color.BLACK);
        }

        /** La libreria misura il campo con il carattere normale: uno più grande, come nelle finestre di dialogo, si vedrebbe tagliato. */
        @Override
        public java.awt.Dimension getPreferredSize() {
            java.awt.Dimension d = super.getPreferredSize();
            if (getFont() == null) return d;
            java.awt.Insets bordo = getInsets();
            return new java.awt.Dimension(d.width, Math.max(d.height, getFontMetrics(getFont()).getHeight() + bordo.top + bordo.bottom));
        }

        private static boolean Scuro(Color c) {
            return c != null && c.getRed() * 299 + c.getGreen() * 587 + c.getBlue() * 114 < 128_000;
        }

        /**
         * Con un formato nullo o non valido la libreria sostituisce il proprio lettore, quindi qui si rimette ogni volta il nostro.
         * Il suggerimento del campo dice come si scrive la data con le lettere italiane.
         */
        @Override
        public void setDateFormatString(String formato) {
            if (!(dateFormatter instanceof Lettore)) dateFormatter = new Lettore();
            super.setDateFormatString(formato == null ? FORMATO : formato);
            if (FORMATO.equals(getDateFormatString())) setToolTipText("gg/mm/aaaa");
        }
    }

    /** Scrive come {@link SimpleDateFormat}, legge con {@link FunzioniDate#GiornoDigitato(String)}. */
    private static final class Lettore extends SimpleDateFormat {

        private static final long serialVersionUID = 1L;

        Lettore() {
            super(FORMATO);
            setLenient(false);
        }

        @Override
        public Date parse(String testo, ParsePosition posizione) {
            String giorno = testo == null ? "" : FunzioniDate.GiornoDigitato(testo.substring(posizione.getIndex()));
            if (giorno.isEmpty()) {
                posizione.setErrorIndex(posizione.getIndex());
                return null;
            }
            posizione.setIndex(testo.length());
            return Date.from(LocalDate.parse(giorno).atStartOfDay(getTimeZone().toZoneId()).toInstant());
        }
    }
}
