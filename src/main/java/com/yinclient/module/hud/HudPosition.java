package com.yinclient.module.hud;

/**
 * A posição é um percentual do espaço livre (tela menos elemento): 0 encosta no início e
 * 100 no fim. Assim o elemento nunca sai da tela, em qualquer resolução ou guiScale.
 */
public final class HudPosition {

    private HudPosition() {
    }

    /**
     * A escala que dá um número inteiro de pixels da janela por pixel da interface; com fração,
     * a fonte do jogo sai serrilhada. {@code gui} é a escala da interface.
     */
    public static double crisp(double scale, double gui) {
        return gui <= 0 ? scale : Math.max(1, Math.round(gui * scale)) / gui;
    }

    public static int toPixels(double percent, int screen, int size) {
        return (int) Math.round(Math.max(0, screen - size) * percent / 100.0);
    }

    public static double toPercent(int pixels, int screen, int size) {
        int free = screen - size;
        return free <= 0 ? 0 : Math.max(0, Math.min(100, pixels * 100.0 / free));
    }
}
