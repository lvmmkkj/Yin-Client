package com.yinclient.ui.menu;

/** Medidas da tela inicial, calculadas a partir do tamanho da janela. */
public final class MainMenuLayout {

    public static final int BUTTON_HEIGHT = 22;
    public static final int SPACING = 4;
    /** Marca, nome, cinco linhas de botões e os atalhos. */
    public static final int HEIGHT = 46 + 5 * (BUTTON_HEIGHT + SPACING) + 16;
    private static final int EMBLEM_SPACE = 130;

    public final int left;
    public final int width;
    public final int top;
    /** Raio da marca grande; 0 quando não há lugar para ela. */
    public final float emblem;
    public final float emblemX;
    public final float emblemY;

    public MainMenuLayout(int screenWidth, int screenHeight) {
        left = Math.max(12, Math.min(72, screenWidth * 9 / 100));
        width = Math.max(100, Math.min(180, screenWidth - 2 * left));
        top = Math.max(4, (screenHeight - HEIGHT) / 2);
        int free = screenWidth - left - width;
        float radius = Math.min(screenHeight * 0.20F, free * 0.23F);
        emblem = free >= EMBLEM_SPACE ? radius : 0;
        emblemX = left + width + free / 2.0F;
        emblemY = screenHeight / 2.0F;
    }
}
