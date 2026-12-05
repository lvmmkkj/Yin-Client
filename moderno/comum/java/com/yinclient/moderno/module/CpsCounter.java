package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.GameKey;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;

final class CpsCounter extends Hud {

    private static final int PADDING = 4;

    private final BooleanSetting right = register(new BooleanSetting("Botão direito", true));
    private final Platform platform;
    private final Cps leftClicks = new Cps();
    private final Cps rightClicks = new Cps();

    CpsCounter(Platform platform) {
        super("CPS Counter", Category.PVP, 1, 24);
        this.platform = platform;
    }

    @Override
    public void frame() {
        leftClicks.sample(platform, GameKey.ATTACK);
        rightClicks.sample(platform, GameKey.USE);
    }

    private String shown() {
        String clicks = Integer.toString(leftClicks.perSecond());
        return (right.get() ? clicks + " | " + rightClicks.perSecond() : clicks) + " CPS";
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        return Math.max(canvas.textWidth(right.get() ? "00 | 00 CPS" : "00 CPS"), canvas.textWidth(shown()))
                + 2 * PADDING;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return Canvas.FONT_HEIGHT + 2 * PADDING;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        box(canvas, 0, 0, contentWidth(canvas), contentHeight(canvas));
        centered(canvas, shown(), 0, PADDING + 1, contentWidth(canvas));
    }
}
