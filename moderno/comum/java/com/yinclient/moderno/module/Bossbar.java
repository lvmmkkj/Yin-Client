package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.core.Scene.Boss;
import com.yinclient.module.Category;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.StringSetting;

import java.util.List;

/** Substitui as barras de chefe por um elemento que pode ser movido, redimensionado ou ocultado. */
final class Bossbar extends Hud {

    private static final int BAR_WIDTH = 182;
    private static final int PADDING = 4;
    private static final int ROW = Canvas.FONT_HEIGHT + 8;
    /** Como o jogo, não toma a tela com uma pilha de barras. */
    private static final int MAX = 4;

    private final BooleanSetting hidden = register(new BooleanSetting("Ocultar", false));
    private final BooleanSetting bossColor = register(new BooleanSetting("Cor do chefe", true));
    private final StringSetting customName = register(new StringSetting("Nome (& = cor)", "", 64));
    private final ColorSetting barColor = register(new ColorSetting("Cor da barra", 0xFFB45CE0));

    private final Platform platform;

    Bossbar(Platform platform) {
        super("Bossbar", Category.PVP, 50, 30);
        this.platform = platform;
    }

    @Override
    public boolean hidesBossBar() {
        return true;
    }

    /** Barras a mostrar; zero esconde o elemento. */
    private int rows(List<Boss> bosses) {
        if (editing()) {
            return Math.max(1, Math.min(MAX, bosses.size()));
        }
        return hidden.get() ? 0 : Math.min(MAX, bosses.size());
    }

    private int measure(Canvas canvas, List<Boss> bosses) {
        int rows = rows(bosses);
        if (rows == 0) {
            return 0;
        }
        int widest = BAR_WIDTH;
        for (int i = 0; i < Math.min(rows, bosses.size()); i++) {
            widest = Math.max(widest, customName.get().isEmpty() ? canvas.richWidth(bosses.get(i).name)
                    : canvas.textWidth(TextFormat.colorize(customName.get())));
        }
        return widest + 2 * PADDING;
    }

    private int tall(List<Boss> bosses) {
        int rows = rows(bosses);
        return rows == 0 ? 0 : rows * ROW + 2 * PADDING - 3;
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        return measure(canvas, platform.bossBars());
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return tall(platform.bossBars());
    }

    @Override
    protected void drawContent(Canvas canvas) {
        List<Boss> bosses = platform.bossBars();
        int rows = rows(bosses);
        if (rows == 0) {
            return;
        }
        int width = measure(canvas, bosses);
        box(canvas, 0, 0, width, tall(bosses));
        int x = (width - BAR_WIDTH) / 2;
        for (int i = 0; i < rows; i++) {
            Boss boss = i < bosses.size() ? bosses.get(i) : null;
            int y = PADDING + i * ROW;
            if (!customName.get().isEmpty()) {
                centered(canvas, TextFormat.colorize(customName.get()), 0, y, width);
            } else if (boss == null) {
                centered(canvas, "Chefe de exemplo", 0, y, width);
            } else {
                rich(canvas, boss.name, (width - canvas.richWidth(boss.name)) / 2, y);
            }
            float health = boss == null ? 0.7F : Math.max(0, Math.min(1, boss.progress));
            int bar = y + Canvas.FONT_HEIGHT + 2;
            fill(canvas, x, bar, BAR_WIDTH, 3, 0x80000000);
            fill(canvas, x, bar, Math.round(BAR_WIDTH * health), 3,
                    boss != null && bossColor.get() ? boss.color : barColor.current());
        }
    }
}
