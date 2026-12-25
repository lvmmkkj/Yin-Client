package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.module.impl.utility.WaypointList;

/** Mapa do que já está carregado em volta, visto de cima, com o norte para cima. */
final class Minimap extends Hud {

    private static final int CELLS = 64;
    private static final int PIXEL = 1;

    private final Platform platform;
    private final int[] colors = new int[CELLS * CELLS];
    private long drawnAt;

    private final Waypoints waypoints;

    Minimap(Platform platform, Waypoints waypoints) {
        super("Minimap", Category.UTILITY, 89, 100);
        this.waypoints = waypoints;
        this.platform = platform;
    }

    @Override
    public void tick() {
        // O lugar da 0.25.0 ficava em cima do placar.
        leave(99, 55);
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
        return CELLS * PIXEL + 2;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return CELLS * PIXEL + 2 + Canvas.FONT_HEIGHT + 2;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        sample();
        // Só um fio em volta do mapa, sem caixa.
        fill(canvas, 0, 0, CELLS * PIXEL + 2, CELLS * PIXEL + 2, 0x60000000);
        for (int row = 0; row < CELLS; row++) {
            int start = 0;
            for (int column = 1; column <= CELLS; column++) {
                int color = colors[row * CELLS + start];
                if (column < CELLS && colors[row * CELLS + column] == color) {
                    continue;
                }
                if (color != 0) {
                    fill(canvas, 1 + start * PIXEL, 1 + row * PIXEL, (column - start) * PIXEL, PIXEL, color);
                }
                start = column;
            }
        }
        if (!platform.inWorld()) {
            return;
        }
        for (WaypointList.Point p : waypoints.shown()) {
            int x = 1 + WaypointList.cell(p.x, platform.x(), CELLS) * PIXEL;
            int y = 1 + WaypointList.cell(p.z, platform.z(), CELLS) * PIXEL;
            fill(canvas, x - 2, y - 2, 4, 4, 0xFF000000);
            fill(canvas, x - 1, y - 1, 2, 2, waypoints.color());
        }
        int center = 1 + CELLS * PIXEL / 2;
        // Contorno primeiro, depois a seta branca por cima.
        for (int pass = 0; pass < 2; pass++) {
            for (int dy = -5; dy <= 5; dy++) {
                for (int dx = -5; dx <= 5; dx++) {
                    if (WaypointList.inArrow(dx * 3 / 2, dy * 3 / 2, platform.yaw(), pass == 0 ? 1.5 : 0)) {
                        fill(canvas, center + dx, center + dy, 1, 1, pass == 0 ? 0xFF000000 : 0xFFFFFFFF);
                    }
                }
            }
        }
        String coords = (int) Math.floor(platform.x()) + ", " + (int) Math.floor(platform.z());
        text(canvas, "N", center - canvas.textWidth("N") / 2, 3);
        text(canvas, coords, center - canvas.textWidth(coords) / 2, CELLS * PIXEL + 4);
    }
}
