package com.yinclient.render;

import net.minecraft.client.renderer.GlStateManager;

/** O símbolo do client, desenhado em meio pixel para continuar nítido no tamanho do texto. */
public final class YinMark {

    public static final int CELLS = 16;

    public static final int EMPTY = 0;
    public static final int LIGHT = 1;
    public static final int DARK = 2;

    private YinMark() {
    }

    /** A cor de uma célula do desenho 16x16. */
    public static int cell(int column, int row) {
        double x = (column + 0.5) / CELLS * 2 - 1;
        double y = (row + 0.5) / CELLS * 2 - 1;
        if (x * x + y * y > 1) {
            return EMPTY;
        }
        double top = x * x + (y + 0.5) * (y + 0.5);
        double bottom = x * x + (y - 0.5) * (y - 0.5);
        if (top < 0.03) {
            return DARK;
        }
        if (bottom < 0.03) {
            return LIGHT;
        }
        if (top <= 0.25) {
            return LIGHT;
        }
        if (bottom <= 0.25) {
            return DARK;
        }
        return x < 0 ? LIGHT : DARK;
    }

    /** Ocupa 8x8 unidades a partir de (x, y). */
    public static void draw(int x, int y, int light, int dark) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0);
        GlStateManager.scale(0.5F, 0.5F, 1);
        for (int row = 0; row < CELLS; row++) {
            int start = 0;
            for (int column = 1; column <= CELLS; column++) {
                // Células iguais seguidas viram um retângulo só.
                if (column == CELLS || cell(column, row) != cell(start, row)) {
                    int kind = cell(start, row);
                    if (kind != EMPTY) {
                        RenderUtils.rect(start, row, column - start, 1, kind == LIGHT ? light : dark);
                    }
                    start = column;
                }
            }
        }
        GlStateManager.popMatrix();
    }
}
