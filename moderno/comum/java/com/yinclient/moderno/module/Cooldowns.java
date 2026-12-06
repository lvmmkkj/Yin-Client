package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.GameKey;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.module.impl.pvp.CooldownTracker;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.StringSetting;

/** Contagem depois de lançar uma pérola do Ender; o tempo é a regra de cada servidor. */
final class Cooldowns extends Hud {

    private static final int PADDING = 4;
    private static final int ICON = 16;
    private static final int WIDTH = 74;

    private final NumberSetting duration = register(new NumberSetting("Recarga da pérola (s)", 15, 1, 60, 1));
    private final BooleanSetting bar = register(new BooleanSetting("Barra de progresso", true));
    private final ColorSetting barColor = register(new ColorSetting("Cor da barra", 0xFF5CE0C0));
    private final StringSetting text = register(new StringSetting("Texto do tempo", "{valor} s", 32));
    private final CooldownTracker tracker = new CooldownTracker();
    private final Platform platform;
    private Object player;

    Cooldowns(Platform platform) {
        super("Cooldowns", Category.PVP, 50, 82);
        this.platform = platform;
    }

    @Override
    public void tick() {
        if (!platform.inWorld()) {
            tracker.reset();
            player = null;
            return;
        }
        if (player != platform.player()) {
            player = platform.player();
            tracker.reset();
        }
        if (platform.keyDown(GameKey.USE) && platform.holdingPearl()) {
            tracker.arm();
        }
        tracker.tick(platform.pearls(), (int) (duration.get() * 20));
    }

    @Override
    protected void disable() {
        tracker.reset();
        player = null;
    }

    private boolean visible() {
        return editing() || tracker.getRemaining() > 0;
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        return visible() ? Math.max(WIDTH, 3 * PADDING + ICON + canvas.textWidth(TextFormat.line(text.get(), "60"))) : 0;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return visible() ? ICON + 2 * PADDING + (bar.get() ? 4 : 0) : 0;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        if (!visible()) {
            return;
        }
        int total = (int) (duration.get() * 20);
        int left = editing() ? total * 2 / 3 : tracker.getRemaining();
        int full = contentWidth(canvas);
        box(canvas, 0, 0, full, contentHeight(canvas));
        canvas.item(platform.pearlStack(), PADDING, PADDING);
        text(canvas, TextFormat.line(text.get(), Integer.toString((left + 19) / 20)), 2 * PADDING + ICON, PADDING + 4);
        if (bar.get()) {
            int width = full - 2 * PADDING;
            int y = PADDING + ICON + 2;
            fill(canvas, PADDING, y, width, 2, 0x80000000);
            fill(canvas, PADDING, y, Math.round(width * Math.min(1.0F, left / (float) Math.max(1, total))), 2,
                    barColor.current());
        }
    }
}
