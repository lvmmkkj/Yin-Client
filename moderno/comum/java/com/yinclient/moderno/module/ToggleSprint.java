package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;

/** Mantém a tecla de correr pressionada enquanto o módulo está ligado. */
final class ToggleSprint extends Hud {

    private static final String LABEL = "Sprint ligado";
    private static final int PADDING = 4;

    private final Platform platform;

    ToggleSprint(Platform platform) {
        super("Toggle Sprint", Category.PVP, 1, 99);
        this.platform = platform;
    }

    @Override
    public void tick() {
        if (platform.inWorld() && !platform.screenOpen()) {
            platform.holdSprint(true);
        }
    }

    @Override
    protected void disable() {
        platform.holdSprint(false);
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        return canvas.textWidth(LABEL) + 2 * PADDING;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return Canvas.FONT_HEIGHT + 2 * PADDING;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        box(canvas, 0, 0, contentWidth(canvas), contentHeight(canvas));
        text(canvas, LABEL, PADDING, PADDING + 1);
    }
}
