package com.giacenzecrypto.giacenze_crypto;

import com.formdev.flatlaf.ui.FlatTabbedPaneUI;
import java.awt.Graphics;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JTabbedPane;

/**
 * Un {@code JTabbedPane} senza le sue linguette: le pagine si scelgono dal menu laterale ({@link GUI_Menu}). Restano schede vere, così
 * {@link SchedeAdattabili}, gli ascoltatori delle schede e i {@code componentShown} delle pagine funzionano come prima.
 */
final class LinguetteNascoste extends FlatTabbedPaneUI {

    private LinguetteNascoste() {
    }

    /** Vale anche dopo un cambio di tema, che rimette a ogni componente l'aspetto predefinito. */
    static void Nascondi(JTabbedPane schede) {
        schede.setBorder(BorderFactory.createEmptyBorder());
        schede.setUI(new LinguetteNascoste());
        //con il fuoco qui le frecce cambierebbero pagina senza che si veda perché
        schede.setFocusable(false);
        schede.addPropertyChangeListener("UI", e -> {
            if (!(schede.getUI() instanceof LinguetteNascoste)) schede.setUI(new LinguetteNascoste());
        });
    }

    @Override
    protected int calculateTabAreaHeight(int posto, int file, int altezza) {
        return 0;
    }

    @Override
    protected int calculateTabAreaWidth(int posto, int colonne, int larghezza) {
        return 0;
    }

    @Override
    protected Insets getTabAreaInsets(int posto) {
        return new Insets(0, 0, 0, 0);
    }

    @Override
    protected Insets getContentBorderInsets(int posto) {
        return new Insets(0, 0, 0, 0);
    }

    @Override
    protected void paintContentBorder(Graphics g, int posto, int scelta) {
    }

    @Override
    protected void paintTabArea(Graphics g, int posto, int scelta) {
    }
}
