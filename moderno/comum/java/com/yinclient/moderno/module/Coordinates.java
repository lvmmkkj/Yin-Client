package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;

final class Coordinates extends Hud {

    private static final int PADDING = 4;
    private static final int LINE = 10;

    private final ModeSetting layout = register(new ModeSetting("Formato", "Vertical", "Vertical", "Horizontal"));
    private final BooleanSetting facing = register(new BooleanSetting("Direção", true));
    private final Platform platform;

    Coordinates(Platform platform) {
        super("Coordinates", Category.UTILITY, 1, 1);
        this.platform = platform;
    }

    private String[] lines() {
        boolean world = platform.inWorld();
        int x = world ? (int) Math.floor(platform.x()) : 0;
        int y = world ? (int) Math.floor(platform.y()) : 0;
        int z = world ? (int) Math.floor(platform.z()) : 0;
        String direction = Compass.name(world ? platform.yaw() : 0);
        if ("Horizontal".equals(layout.get())) {
            String line = "XYZ: " + x + " " + y + " " + z;
            return new String[]{facing.get() ? line + "  " + direction : line};
        }
        if (facing.get()) {
            return new String[]{"X: " + x, "Y: " + y, "Z: " + z, "Direção: " + direction};
        }
        return new String[]{"X: " + x, "Y: " + y, "Z: " + z};
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        int widest = 60;
        for (String line : lines()) {
            widest = Math.max(widest, canvas.textWidth(line));
        }
        return widest + 2 * PADDING;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return lines().length * LINE + 2 * PADDING - 1;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        box(canvas, 0, 0, contentWidth(canvas), contentHeight(canvas));
        String[] lines = lines();
        for (int i = 0; i < lines.length; i++) {
            text(canvas, lines[i], PADDING, PADDING + i * LINE);
        }
    }
}
