package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;

import java.util.Arrays;
import java.util.List;

/** Mostra os efeitos de poção e o tempo restante. */
final class PotionStatus extends Hud {

    private static final int PADDING = 3;
    private static final int ROW = 21;
    private static final List<String[]> SAMPLE = Arrays.asList(
            new String[]{"Velocidade II", "1:30"}, new String[]{"Força", "0:30"});

    private final Platform platform;

    PotionStatus(Platform platform) {
        super("PotionStatus", Category.PVP, 99, 30);
        this.platform = platform;
    }

    @Override
    public boolean hidesEffects() {
        return true;
    }

    private List<String[]> effects() {
        List<String[]> active = platform.effects();
        return active.isEmpty() && editing() ? SAMPLE : active;
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        int widest = 50;
        for (String[] effect : effects()) {
            widest = Math.max(widest, Math.max(canvas.textWidth(effect[0]), canvas.textWidth(effect[1])));
        }
        return widest + 2 * PADDING + 2;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return 2 * PADDING + Math.max(1, effects().size()) * ROW - 1;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        List<String[]> effects = effects();
        if (effects.isEmpty()) {
            return;
        }
        box(canvas, 0, 0, contentWidth(canvas), contentHeight(canvas));
        for (int i = 0; i < effects.size(); i++) {
            int y = PADDING + i * ROW;
            text(canvas, effects.get(i)[0], PADDING + 1, y + 1);
            text(canvas, effects.get(i)[1], PADDING + 1, y + 11);
        }
    }
}
