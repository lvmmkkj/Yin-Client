package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.NumberSetting;

/** Bússola horizontal centrada na direção do olhar. */
final class DirectionHud extends Hud {

    private static final String[] POINTS = {"N", "NE", "L", "SE", "S", "SO", "O", "NO"};
    private static final int PADDING = 3;
    private static final float HALF_ARC = 90;

    private final NumberSetting width = register(new NumberSetting("Largura", 130, 80, 240, 10));
    private final BooleanSetting degrees = register(new BooleanSetting("Graus", true));
    private final Platform platform;

    DirectionHud(Platform platform) {
        super("Direction HUD", Category.UTILITY, 50, 1);
        this.platform = platform;
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        return width.get().intValue();
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return degrees.get() ? 28 : 18;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        int total = contentWidth(canvas);
        float heading = Compass.heading(platform.inWorld() ? platform.yaw() : 0);
        box(canvas, 0, 0, total, contentHeight(canvas));
        float reach = total / 2.0F - PADDING;
        for (int angle = 0; angle < 360; angle += 15) {
            float delta = Compass.delta(angle, heading);
            if (Math.abs(delta) > HALF_ARC) {
                continue;
            }
            int x = Math.round(total / 2.0F + delta / HALF_ARC * reach);
            if (angle % 45 == 0) {
                String point = POINTS[angle / 45];
                int half = canvas.textWidth(point) / 2;
                // Rótulos que passariam da borda são omitidos, nunca cortados.
                if (x - half >= 1 && x + half <= total - 1) {
                    text(canvas, point, x - half, PADDING + 1);
                }
                fill(canvas, x, PADDING + 11, 1, 3, 0xFFFFFFFF);
            } else {
                fill(canvas, x, PADDING + 12, 1, 2, 0x80FFFFFF);
            }
        }
        fill(canvas, total / 2, 0, 1, PADDING, 0xFF7C6CFF);
        if (degrees.get()) {
            centered(canvas, Math.round(heading) % 360 + "°", 0, 18, total);
        }
    }
}
