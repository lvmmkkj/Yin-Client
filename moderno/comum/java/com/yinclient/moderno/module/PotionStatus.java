package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;

import java.util.Arrays;
import java.util.List;

/** Mostra os efeitos de poção, com o ícone do jogo, e o tempo restante, como no 1.8.9. */
final class PotionStatus extends Hud {

    private static final int PADDING = 3;
    private static final int ICON = 18;
    private static final int ROW = 22;
    private static final List<String[]> SAMPLE = Arrays.asList(
            new String[]{"Velocidade II", "1:30", "effect.minecraft.speed"},
            new String[]{"Força", "0:30", "effect.minecraft.strength"});

    private final Platform platform;
    private final BooleanSetting showIcons = register(new BooleanSetting("Ícones", true));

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
        return textLeft() + widest + PADDING;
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
            String[] effect = effects.get(i);
            int y = PADDING + i * ROW;
            if (showIcons.get() && effect.length > 2) {
                canvas.effect(effect[2], PADDING, y + 1);
            }
            text(canvas, effect[0], textLeft(), y + 1);
            text(canvas, effect[1], textLeft(), y + 11);
        }
    }

    private int textLeft() {
        return showIcons.get() ? 2 * PADDING + ICON : PADDING + 1;
    }
}
