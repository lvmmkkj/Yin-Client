package com.yinclient.moderno.module;

import com.yinclient.moderno.ui.Shapes;
import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.GameKey;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.StringSetting;

/** Mostra o movimento do mouse pelo giro da câmera: o ponteiro se afasta do centro com a velocidade do giro. */
final class MouseStrokes extends Hud {

    private static final String MODERN = "Moderno";
    private static final String CLASSIC = "Clássico";
    private static final String LINES = "Retrô";
    private static final String ARROWS = "Setas";
    private static final String MINIMAL = "Minimalista";
    private static final String SQUARE = "Quadrado";
    private static final String CIRCLE = "Círculo";
    private static final String DOT = "Ponto";
    private static final String LINE = "Linha";
    private static final String BOTH = "Ponto e linha";
    private static final float FULL_SPEED = 360.0F;
    private static final int TRAIL = 40;
    private static final int BUTTON = 13;
    private static final int GAP = 2;

    private final ModeSetting model = register(
            new ModeSetting("Modelo", MODERN, MODERN, CLASSIC, LINES, ARROWS, MINIMAL));
    private final ModeSetting shape = register(new ModeSetting("Formato da área", CIRCLE, CIRCLE, SQUARE));
    private final ModeSetting pointer = register(new ModeSetting("Estilo do ponteiro", DOT, DOT, BOTH, LINE));
    private final NumberSetting size = register(new NumberSetting("Altura da área", 56, 36, 100, 2));
    private final NumberSetting sensitivity = register(new NumberSetting("Sensibilidade", 1.0, 0.2, 3.0, 0.2));
    private final NumberSetting response = register(new NumberSetting("Resposta", 18, 6, 40, 2));
    private final NumberSetting dotSize = register(new NumberSetting("Tamanho do ponto", 5, 2, 10, 1));
    private final ColorSetting pointerColor = register(new ColorSetting("Cor do ponteiro", 0xFF8EA6FF));
    private final BooleanSetting halo = register(new BooleanSetting("Brilho no ponteiro", true));
    private final BooleanSetting trail = register(new BooleanSetting("Rastro", true));
    private final NumberSetting trailLength = register(new NumberSetting("Comprimento do rastro", 16, 4, TRAIL, 2));
    private final BooleanSetting guides = register(new BooleanSetting("Linhas guia", true));
    private final BooleanSetting speed = register(new BooleanSetting("Velocidade do giro", false));
    private final BooleanSetting buttons = register(new BooleanSetting("Botões do mouse", true));
    private final BooleanSetting showCps = register(new BooleanSetting("CPS nos botões", true));
    private final StringSetting textLeft = register(new StringSetting("Texto botão esquerdo", "LMB", 16));
    private final StringSetting textRight = register(new StringSetting("Texto botão direito", "RMB", 16));
    private final StringSetting textCps = register(new StringSetting("Texto do CPS", "CPS", 16));
    private final ColorSetting pressedColor = register(new ColorSetting("Cor ao pressionar", 0xB06C8CFF));
    private final Platform platform;
    private final Cps leftClicks = new Cps();
    private final Cps rightClicks = new Cps();
    private final float[] historyX = new float[TRAIL];
    private final float[] historyY = new float[TRAIL];
    private int head;
    private float pointX;
    private float pointY;
    private float degrees;
    private float lastYaw;
    private float lastPitch;
    private boolean known;
    private long lastFrame;

    MouseStrokes(Platform platform) {
        super("Mouse Strokes", Category.PVP, 1, 100);
        this.platform = platform;
    }

    @Override
    public void frame() {
        leftClicks.sample(platform, GameKey.ATTACK);
        rightClicks.sample(platform, GameKey.USE);
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0.016F : Math.min(0.1F, (now - lastFrame) / 1.0E9F);
        lastFrame = now;
        if (!platform.inWorld()) {
            known = false;
            return;
        }
        float yaw = platform.yaw();
        float pitch = platform.pitch();
        if (known && dt > 0) {
            float dYaw = ((yaw - lastYaw + 540) % 360) - 180;
            float dPitch = pitch - lastPitch;
            float targetX = clamp(dYaw / dt / (FULL_SPEED / sensitivity.getFloat()));
            float targetY = clamp(dPitch / dt / (FULL_SPEED / sensitivity.getFloat()));
            float follow = Math.min(1, dt * response.getFloat());
            degrees += (Math.min(9999, (float) Math.hypot(dYaw, dPitch) / dt) - degrees) * Math.min(1, dt * 6);
            pointX += (targetX - pointX) * follow;
            pointY += (targetY - pointY) * follow;
        }
        known = true;
        lastYaw = yaw;
        lastPitch = pitch;
        head = (head + 1) % TRAIL;
        historyX[head] = pointX;
        historyY[head] = pointY;
    }

    private static float clamp(float value) {
        return Math.max(-1, Math.min(1, value));
    }

    private int area() {
        return size.get().intValue();
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        return area();
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return area() + (buttons.get() ? GAP + BUTTON * (showCps.get() ? 2 : 1) : 0) + (speed.get() ? GAP + 11 : 0);
    }

    private boolean round() {
        return MINIMAL.equals(model.get()) || MODERN.equals(model.get()) && CIRCLE.equals(shape.get());
    }

    private int at(int back) {
        return (head - back + TRAIL * 2) % TRAIL;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        int side = area();
        if (CLASSIC.equals(model.get())) {
            classic(canvas, side);
        } else if (LINES.equals(model.get())) {
            retro(canvas, side);
        } else if (ARROWS.equals(model.get())) {
            arrows(canvas, side);
        } else {
            modern(canvas, side);
        }
        int below = side;
        if (buttons.get()) {
            int half = (side - GAP) / 2;
            int y = side + GAP;
            drawButton(canvas, 0, y, half, textLeft.get(), leftClicks, platform.keyDown(GameKey.ATTACK));
            drawButton(canvas, half + GAP, y, side - half - GAP, textRight.get(), rightClicks,
                    platform.keyDown(GameKey.USE));
            below = y + BUTTON * (showCps.get() ? 2 : 1) - 1;
        }
        if (speed.get()) {
            box(canvas, 0, below + GAP, side, 11);
            centered(canvas, Math.round(degrees) + "°/s", 0, below + GAP + 2, side);
        }
    }

    private void modern(Canvas canvas, int side) {
        box(canvas, 0, 0, side, side);
        float middle = side / 2.0F;
        if (round()) {
            Shapes.circle(canvas, middle, middle, middle - 2, faded(0x66000000));
            if (guides.get()) {
                Shapes.ring(canvas, middle, middle, middle - 2.5F, 1, faded(0x40FFFFFF));
                Shapes.ring(canvas, middle, middle, middle / 2, 1, faded(0x1CFFFFFF));
                Shapes.circle(canvas, middle, middle, 1, faded(0x70FFFFFF));
            }
        } else if (guides.get()) {
            fill(canvas, side / 2, 2, 1, side - 4, 0x30FFFFFF);
            fill(canvas, 2, side / 2, side - 4, 1, 0x30FFFFFF);
        }
        int dot = dotSize.get().intValue();
        float reach = side / 2.0F - dot / 2.0F - 3;
        float cx = side / 2.0F;
        int color = pointerColor.current();
        if (trail.get()) {
            int length = trailLength.get().intValue();
            for (int i = length; i >= 1; i--) {
                int index = (head - i + TRAIL * 2) % TRAIL;
                float fade = 1 - i / (float) (length + 1);
                int alpha = Math.round(((color >>> 24) & 255) * fade * 0.6F);
                fill(canvas, Math.round(cx + historyX[index] * reach - dot / 2.0F),
                        Math.round(cx + historyY[index] * reach - dot / 2.0F), dot, dot,
                        alpha << 24 | color & 0xFFFFFF);
            }
        }
        float x = cx + pointX * reach;
        float y = cx + pointY * reach;
        if (!DOT.equals(pointer.get())) {
            line(canvas, cx, cx, x, y, color);
        }
        if (!LINE.equals(pointer.get())) {
            if (halo.get()) {
                Shapes.glow(canvas, x, y, dot * 1.3F, faded(0x80000000 | color & 0xFFFFFF));
            }
            Shapes.circle(canvas, x, y, dot / 2.0F, faded(color));
            Shapes.circle(canvas, x, y, dot / 5.0F, faded(0xE0FFFFFF));
        }
    }

    private void classic(Canvas canvas, int side) {
        int dot = dotSize.get().intValue();
        int c = side / 2;
        int reach = c - dot;
        box(canvas, 0, 0, side, side);
        if (guides.get()) {
            fill(canvas, c, dot, 1, side - 2 * dot, 0x30FFFFFF);
            fill(canvas, dot, c, side - 2 * dot, 1, 0x30FFFFFF);
        }
        int rgb = pointerColor.current() & 0xFFFFFF;
        if (trail.get()) {
            for (int i = 11; i > 0; i--) {
                int index = at(i);
                fill(canvas, c + Math.round(historyX[index] * reach) - 1, c + Math.round(historyY[index] * reach) - 1,
                        2, 2, rgb | (0x90 * (12 - i) / 12) << 24);
            }
        }
        fill(canvas, c + Math.round(pointX * reach) - dot / 2, c + Math.round(pointY * reach) - dot / 2,
                dot, dot, rgb | 0xFF000000);
    }

    private void retro(Canvas canvas, int side) {
        int dot = dotSize.get().intValue();
        float c = side / 2.0F;
        float reach = c - dot;
        box(canvas, 0, 0, side, side);
        if (guides.get()) {
            fill(canvas, side / 2, dot, 1, side - 2 * dot, 0x30FFFFFF);
            fill(canvas, dot, side / 2, side - 2 * dot, 1, 0x30FFFFFF);
        }
        int rgb = pointerColor.current() & 0xFFFFFF;
        float x = c + pointX * reach;
        float y = c + pointY * reach;
        if (trail.get()) {
            int length = trailLength.get().intValue();
            for (int i = 1; i < length; i++) {
                line(canvas, c + historyX[at(i - 1)] * reach, c + historyY[at(i - 1)] * reach,
                        c + historyX[at(i)] * reach, c + historyY[at(i)] * reach,
                        rgb | (0xC0 * (length - i) / length) << 24);
            }
        }
        line(canvas, c, c, x, y, rgb | 0xFF000000);
        int r = dot / 2 + 1;
        int ring = rgb | 0xFF000000;
        fill(canvas, Math.round(x) - r, Math.round(y) - r, 2 * r, 1, ring);
        fill(canvas, Math.round(x) - r, Math.round(y) + r - 1, 2 * r, 1, ring);
        fill(canvas, Math.round(x) - r, Math.round(y) - r, 1, 2 * r, ring);
        fill(canvas, Math.round(x) + r - 1, Math.round(y) - r, 1, 2 * r, ring);
    }

    private void line(Canvas canvas, float fromX, float fromY, float toX, float toY, int argb) {
        int steps = (int) Math.ceil(Math.max(Math.abs(toX - fromX), Math.abs(toY - fromY)));
        for (int i = 0; i <= steps; i++) {
            float t = steps == 0 ? 0 : i / (float) steps;
            fill(canvas, Math.round(fromX + (toX - fromX) * t - 0.5F), Math.round(fromY + (toY - fromY) * t - 0.5F),
                    1, 1, argb);
        }
    }

    private void arrows(Canvas canvas, int side) {
        int cell = (side - 2 * GAP) / 3;
        int left = (side - 3 * cell - 2 * GAP) / 2;
        int step = cell + GAP;
        arrow(canvas, left + step, left, cell, 0, -1, -pointY);
        arrow(canvas, left, left + step, cell, -1, 0, -pointX);
        arrow(canvas, left + 2 * step, left + step, cell, 1, 0, pointX);
        arrow(canvas, left + step, left + 2 * step, cell, 0, 1, pointY);
        box(canvas, left + step, left + step, cell, cell);
        int d = Math.max(2, cell / 6);
        fill(canvas, Math.round(left + step + cell / 2.0F + pointX * cell * 0.3F) - d / 2,
                Math.round(left + step + cell / 2.0F + pointY * cell * 0.3F) - d / 2, d, d, pointerColor.current());
    }

    private void arrow(Canvas canvas, int x, int y, int cell, int toX, int toY, float push) {
        box(canvas, x, y, cell, cell);
        float strength = Math.max(0, Math.min(1, (push - 0.04F) * 3));
        if (strength > 0.02F) {
            int color = pressedColor.current();
            int alpha = Math.round(((color >>> 24) & 255) * strength);
            fill(canvas, x, y, cell, cell, alpha << 24 | color & 0xFFFFFF);
        }
        int size = Math.max(2, cell / 5);
        int cx = x + cell / 2;
        int cy = y + cell / 2;
        for (int row = 0; row < size; row++) {
            int along = row - size / 2;
            if (toY != 0) {
                fill(canvas, cx - row, cy - along * toY, 2 * row + 1, 1, 0xFFECEEF4);
            } else {
                fill(canvas, cx - along * toX, cy - row, 1, 2 * row + 1, 0xFFECEEF4);
            }
        }
    }

    private void drawButton(Canvas canvas, int x, int y, int width, String label, Cps clicks, boolean pressed) {
        int height = BUTTON * (showCps.get() ? 2 : 1) - 1;
        box(canvas, x, y, width, height);
        if (pressed) {
            fill(canvas, x, y, width, height, pressedColor.current());
        }
        centered(canvas, label, x, y + 3, width);
        if (showCps.get()) {
            centered(canvas, clicks.perSecond() + " " + textCps.get(), x, y + 3 + BUTTON, width);
        }
    }
}
