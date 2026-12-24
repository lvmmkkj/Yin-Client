package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.GameKey;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.StringSetting;

/** Teclas de movimento e botões do mouse, destacados enquanto pressionados. */
final class Keystrokes extends Hud {

    private static final int KEY = 20;
    private static final int GAP = 2;
    private static final int WIDTH = 3 * KEY + 2 * GAP;
    private static final int MOUSE_HEIGHT = 22;
    private static final int SPACE_HEIGHT = 10;

    private final BooleanSetting showMouse = register(new BooleanSetting("Mouse", true));
    private final BooleanSetting showCps = register(new BooleanSetting("CPS no mouse", true));
    private final BooleanSetting showSpace = register(new BooleanSetting("Espaço", true));
    private final ColorSetting pressed = register(new ColorSetting("Cor ao pressionar", 0xB07C6CFF));
    private final StringSetting textLeft = register(new StringSetting("Texto botão esquerdo", "LMB", 16));
    private final StringSetting textRight = register(new StringSetting("Texto botão direito", "RMB", 16));
    private final StringSetting textCps = register(new StringSetting("Texto do CPS", "CPS", 16));
    private final StringSetting textSpace = register(new StringSetting("Texto do espaço", "", 16));
    private final Platform platform;
    private final Cps left = new Cps();
    private final Cps right = new Cps();

    Keystrokes(Platform platform) {
        super("Keystrokes", Category.PVP, 1, 44);
        this.platform = platform;
    }

    @Override
    public void frame() {
        left.sample(platform, GameKey.ATTACK);
        right.sample(platform, GameKey.USE);
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        return WIDTH;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        int height = 2 * KEY + GAP;
        if (showMouse.get()) {
            height += GAP + MOUSE_HEIGHT;
        }
        if (showSpace.get()) {
            height += GAP + SPACE_HEIGHT;
        }
        return height;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        int step = KEY + GAP;
        key(canvas, GameKey.FORWARD, step, 0);
        key(canvas, GameKey.LEFT, 0, step);
        key(canvas, GameKey.BACK, step, step);
        key(canvas, GameKey.RIGHT, 2 * step, step);
        int y = 2 * step;
        if (showMouse.get()) {
            int half = (WIDTH - GAP) / 2;
            mouse(canvas, TextFormat.colorize(textLeft.get()), left, GameKey.ATTACK, 0, y, half);
            mouse(canvas, TextFormat.colorize(textRight.get()), right, GameKey.USE, half + GAP, y, half);
            y += MOUSE_HEIGHT + GAP;
        }
        if (showSpace.get()) {
            cell(canvas, 0, y, WIDTH, SPACE_HEIGHT, platform.keyDown(GameKey.JUMP));
            if (textSpace.get().isEmpty()) {
                fill(canvas, WIDTH / 4, y + SPACE_HEIGHT / 2, WIDTH / 2, 1, 0xFFFFFFFF);
            } else {
                centered(canvas, TextFormat.colorize(textSpace.get()), 0, y + 1, WIDTH);
            }
        }
    }

    private void key(Canvas canvas, GameKey key, int x, int y) {
        cell(canvas, x, y, KEY, KEY, platform.keyDown(key));
        centered(canvas, platform.keyName(key), x, y + 6, KEY);
    }

    private void mouse(Canvas canvas, String label, Cps clicks, GameKey key, int x, int y, int width) {
        cell(canvas, x, y, width, MOUSE_HEIGHT, platform.keyDown(key));
        if (showCps.get()) {
            centered(canvas, label, x, y + 3, width);
            centered(canvas, clicks.perSecond() + " " + TextFormat.colorize(textCps.get()), x, y + 12, width);
        } else {
            centered(canvas, label, x, y + 7, width);
        }
    }

    private void cell(Canvas canvas, int x, int y, int width, int height, boolean down) {
        if (down) {
            pressedBox(canvas, x, y, width, height, pressed.current());
        } else {
            box(canvas, x, y, width, height);
        }
    }
}
