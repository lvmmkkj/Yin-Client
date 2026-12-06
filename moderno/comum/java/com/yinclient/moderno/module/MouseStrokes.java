package com.yinclient.moderno.module;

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

    private static final String SQUARE = "Quadrado";
    private static final String CIRCLE = "Círculo";
    private static final float FULL_SPEED = 360.0F;
    private static final int TRAIL = 40;
    private static final int BUTTON = 13;
    private static final int GAP = 2;

    private final ModeSetting shape = register(new ModeSetting("Formato da área", CIRCLE, CIRCLE, SQUARE));
    private final NumberSetting size = register(new NumberSetting("Altura da área", 56, 36, 100, 2));
    private final NumberSetting sensitivity = register(new NumberSetting("Sensibilidade", 1.0, 0.2, 3.0, 0.2));
    private final NumberSetting response = register(new NumberSetting("Resposta", 18, 6, 40, 2));
    private final NumberSetting dotSize = register(new NumberSetting("Tamanho do ponto", 5, 2, 10, 1));
    private final ColorSetting pointerColor = register(new ColorSetting("Cor do ponteiro", 0xFF8B9CFF));
    private final BooleanSetting trail = register(new BooleanSetting("Rastro", true));
    private final NumberSetting trailLength = register(new NumberSetting("Comprimento do rastro", 16, 4, TRAIL, 2));
    private final BooleanSetting guides = register(new BooleanSetting("Linhas guia", true));
    private final BooleanSetting buttons = register(new BooleanSetting("Botões do mouse", true));
    private final BooleanSetting showCps = register(new BooleanSetting("CPS nos botões", true));
    private final StringSetting textLeft = register(new StringSetting("Texto botão esquerdo", "LMB", 16));
    private final StringSetting textRight = register(new StringSetting("Texto botão direito", "RMB", 16));
    private final StringSetting textCps = register(new StringSetting("Texto do CPS", "CPS", 16));
    private final ColorSetting pressedColor = register(new ColorSetting("Cor ao pressionar", 0xB07C6CFF));
    private final Platform platform;
    private final Cps leftClicks = new Cps();
    private final Cps rightClicks = new Cps();
    private final float[] historyX = new float[TRAIL];
    private final float[] historyY = new float[TRAIL];
    private int head;
    private float pointX;
    private float pointY;
    private float lastYaw;
    private float lastPitch;
    private boolean known;
    private long lastFrame;

    MouseStrokes(Platform platform) {
        super("Mouse Strokes", Category.PVP, 50, 60);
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
        return area() + (buttons.get() ? GAP + BUTTON * (showCps.get() ? 2 : 1) : 0);
    }

    @Override
    protected void drawContent(Canvas canvas) {
        int side = area();
        if (CIRCLE.equals(shape.get())) {
            float r = side / 2.0F;
            for (int y = 0; y < side; y++) {
                float dy = y + 0.5F - r;
                float half = (float) Math.sqrt(Math.max(0, r * r - dy * dy));
                fill(canvas, Math.round(r - half), y, Math.round(2 * half), 1, 0x90000000);
            }
        } else {
            box(canvas, 0, 0, side, side);
        }
        if (guides.get()) {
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
        fill(canvas, Math.round(cx + pointX * reach - dot / 2.0F), Math.round(cx + pointY * reach - dot / 2.0F),
                dot, dot, color);
        if (buttons.get()) {
            int half = (side - GAP) / 2;
            int y = side + GAP;
            drawButton(canvas, 0, y, half, textLeft.get(), leftClicks, platform.keyDown(GameKey.ATTACK));
            drawButton(canvas, half + GAP, y, side - half - GAP, textRight.get(), rightClicks,
                    platform.keyDown(GameKey.USE));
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
