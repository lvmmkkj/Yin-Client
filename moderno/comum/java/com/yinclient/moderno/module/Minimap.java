package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;

/** Mapa do que já está carregado em volta, visto de cima, com o norte para cima. */
final class Minimap extends Hud {

    private static final int CELLS = 48;
    private static final int PIXEL = 2;

    private final Platform platform;
    private final int[] colors = new int[CELLS * CELLS];
    private long drawnAt;

    Minimap(Platform platform) {
        super("Minimap", Category.UTILITY, 99, 55);
        this.platform = platform;
    }

    private void sample() {
        if (!platform.inWorld() || System.currentTimeMillis() - drawnAt < 500) {
            return;
        }
        drawnAt = System.currentTimeMillis();
        platform.mapColors((int) Math.floor(platform.x()) - CELLS / 2, (int) Math.floor(platform.z()) - CELLS / 2,
                CELLS, colors);
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        return CELLS * PIXEL + 4;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return CELLS * PIXEL + 4;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        sample();
        box(canvas, 0, 0, contentWidth(canvas), contentHeight(canvas));
        for (int row = 0; row < CELLS; row++) {
            int start = 0;
            for (int column = 1; column <= CELLS; column++) {
                int color = colors[row * CELLS + start];
                if (column < CELLS && colors[row * CELLS + column] == color) {
                    continue;
                }
                if (color != 0) {
                    fill(canvas, 2 + start * PIXEL, 2 + row * PIXEL, (column - start) * PIXEL, PIXEL, color);
                }
                start = column;
            }
        }
        if (!platform.inWorld()) {
            return;
        }
        int center = 2 + CELLS * PIXEL / 2;
        double yaw = Math.toRadians(platform.yaw());
        for (int step = 1; step <= 4; step++) {
            fill(canvas, center + (int) Math.round(-Math.sin(yaw) * step * 2) - 1,
                    center + (int) Math.round(Math.cos(yaw) * step * 2) - 1, 2, 2, 0xFFFF5555);
        }
        fill(canvas, center - 2, center - 2, 4, 4, 0xFFFFFFFF);
    }
}
