package com.yinclient.render;

/**
 * Cores ARGB e espaçamentos comuns às telas do client. As cores mudam conforme a
 * aparência escolhida; leia-as no momento de desenhar.
 */
public final class Theme {

    public static final String DARK = "Escuro";
    public static final String BLACK = "Preto";
    public static final String BLUE = "Azulado";
    public static final String GRAPHITE = "Grafite";
    public static final String PLUM = "Ameixa";

    public static int OVERLAY = 0x66000000;
    public static int PANEL = 0xF50F131C;
    public static int SIDEBAR = 0xFF0B0E15;
    public static int SURFACE = 0xFF151A25;
    public static int SURFACE_HOVER = 0xFF1B2130;
    public static int CONTROL = 0xFF1F2638;
    public static int CONTROL_HOVER = 0xFF2B3550;
    public static int BORDER = 0xFF252C3B;
    public static final int TEXT = 0xFFECEEF4;
    public static final int TEXT_MUTED = 0xFF8D94A8;
    /** Reservada a estados ativos, seleção e foco. */
    public static int ACCENT = 0xFF6C8CFF;
    /** Fundo discreto de um item ativo ou selecionado. */
    public static int ACCENT_SOFT = 0x336C8CFF;
    /** Texto sobre a cor de destaque. */
    public static int ON_ACCENT = 0xFF0B0E15;
    public static final int DANGER = 0xFFE5636B;

    public static final int PADDING = 7;
    public static final int GAP = 4;
    public static final int CONTROL_HEIGHT = 14;
    public static final int RADIUS = 4;
    public static int PANEL_RADIUS = 8;
    public static final int SWITCH_WIDTH = 22;

    /** A linha no alto de um botão, que dá o relevo. */
    public static final int SHINE = 0x22FFFFFF;

    private Theme() {
    }

    /** Verdadeiro nas cores de botão: ganham contorno escuro e relevo. */
    public static boolean raised(int fill) {
        return fill == CONTROL || fill == CONTROL_HOVER || fill == ACCENT;
    }

    /** O contorno de um retângulo com esta cor: cartões e botões; zero sem contorno. */
    public static int edge(int fill) {
        if (fill == SURFACE || fill == SURFACE_HOVER) {
            return BORDER;
        }
        return raised(fill) ? 0xFF090B11 : 0;
    }

    public static void apply(String palette, int accent, int opacityPercent, int overlayPercent, int radius) {
        int[] colors;
        if (BLACK.equals(palette)) {
            colors = new int[]{0x08080A, 0x0E0E11, 0x131317, 0x1C1C22, 0x24242B, 0x33333D, 0x222229};
        } else if (BLUE.equals(palette)) {
            colors = new int[]{0x0C1422, 0x111C2E, 0x152238, 0x1D2D49, 0x253859, 0x324A72, 0x253754};
        } else if (GRAPHITE.equals(palette)) {
            colors = new int[]{0x1A1B1E, 0x202226, 0x25272C, 0x2D3036, 0x363A42, 0x454A54, 0x363940};
        } else if (PLUM.equals(palette)) {
            colors = new int[]{0x15101A, 0x1B1522, 0x211A2A, 0x2B2236, 0x352A43, 0x453757, 0x352B42};
        } else {
            colors = new int[]{0x0F131C, 0x0B0E15, 0x151A25, 0x1B2130, 0x1F2638, 0x2B3550, 0x252C3B};
        }
        PANEL = alpha(colors[0], opacityPercent);
        SIDEBAR = 0xFF000000 | colors[1];
        SURFACE = 0xFF000000 | colors[2];
        SURFACE_HOVER = 0xFF000000 | colors[3];
        CONTROL = 0xFF000000 | colors[4];
        CONTROL_HOVER = 0xFF000000 | colors[5];
        BORDER = 0xFF000000 | colors[6];
        OVERLAY = alpha(0, overlayPercent);
        ACCENT = 0xFF000000 | accent;
        ACCENT_SOFT = 0x33000000 | accent & 0x00FFFFFF;
        ON_ACCENT = readableOn(accent);
        PANEL_RADIUS = radius;
    }

    private static int alpha(int rgb, int percent) {
        return Math.round(percent * 2.55F) << 24 | rgb & 0x00FFFFFF;
    }

    /** Texto escuro sobre destaques claros, para continuar legível. */
    static int readableOn(int rgb) {
        double light = 0.299 * (rgb >> 16 & 0xFF) + 0.587 * (rgb >> 8 & 0xFF) + 0.114 * (rgb & 0xFF);
        return light > 140 ? 0xFF0B0E15 : 0xFFFFFFFF;
    }
}
