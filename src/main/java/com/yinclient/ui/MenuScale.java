package com.yinclient.ui;

/**
 * Escala própria dos menus, limitada pela altura da janela, para continuarem compactos
 * mesmo com o "Tamanho da interface" no automático. Nunca passa da escala do jogo.
 */
public final class MenuScale {

    private MenuScale() {
    }

    /** @return pixels reais por unidade do menu. */
    public static int of(int gameScale, int displayHeight) {
        int wanted = displayHeight >= 1300 ? 3 : displayHeight >= 650 ? 2 : 1;
        return Math.max(1, Math.min(gameScale, wanted));
    }
}
