package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.hud.ClickTracker;
import com.yinclient.module.hud.HudModule;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.render.RenderUtils;
import com.yinclient.ui.Motion;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;

/**
 * Mostra o movimento do mouse pelo giro da câmera, sem consumir a entrada do jogo:
 * o ponteiro se afasta do centro conforme a velocidade e a direção do movimento.
 */
public class MouseStrokes extends HudModule {

    private static final String MODERN = "Moderno";
    private static final String CLASSIC = "Clássico";
    private static final String LINES = "Retrô";
    private static final String ARROWS = "Setas";
    private static final String MINIMAL = "Minimalista";
    private static final int CLASSIC_TRAIL = 12;
    private static final String SQUARE = "Quadrado";
    private static final String CIRCLE = "Círculo";
    private static final String DOT = "Ponto";
    private static final String LINE = "Linha";
    private static final String BOTH = "Ponto e linha";

    /** Velocidade, em graus por segundo, que leva o ponteiro à borda com sensibilidade 1. */
    private static final float FULL_SPEED = 360.0F;
    private static final int MAX_TRAIL = 40;
    private static final int SMOOTHING = 4;
    private static final int INSET = 4;
    private static final long TRAIL_NANOS = 16000000L;
    private static final int GAP = 2;
    private static final int BUTTON = 13;
    private static final int BUTTON_WITH_CPS = 24;
    private static final int TEXT_LINE = 11;

    private final ModeSetting model = register(
            new ModeSetting("Modelo", MODERN, MODERN, CLASSIC, LINES, ARROWS, MINIMAL));
    private final ModeSetting shape = register(new ModeSetting("Formato da área", CIRCLE, CIRCLE, SQUARE));
    private final ModeSetting pointer = register(new ModeSetting("Estilo do ponteiro", DOT, DOT, BOTH, LINE));
    private final NumberSetting size = register(new NumberSetting("Altura da área", 56, 36, 100, 2));
    private final NumberSetting sensitivity = register(new NumberSetting("Sensibilidade", 1.0, 0.2, 3.0, 0.2));
    private final NumberSetting response = register(new NumberSetting("Resposta", 18, 6, 40, 2));
    private final NumberSetting dotSize = register(new NumberSetting("Tamanho do ponto", 5, 2, 10, 1));
    private final ColorSetting pointerColor = register(new ColorSetting("Cor do ponteiro", 0xFF8B9CFF));
    private final BooleanSetting halo = register(new BooleanSetting("Brilho no ponteiro", true));
    private final BooleanSetting trail = register(new BooleanSetting("Rastro", true));
    private final NumberSetting trailLength = register(
            new NumberSetting("Comprimento do rastro", 16, 4, MAX_TRAIL, 2));
    private final BooleanSetting guides = register(new BooleanSetting("Linhas guia", true));
    private final BooleanSetting buttons = register(new BooleanSetting("Botões do mouse", true));
    private final BooleanSetting showCps = register(new BooleanSetting("CPS nos botões", true));
    private final BooleanSetting speed = register(new BooleanSetting("Velocidade do giro", false));
    private final StringSetting textLeft = register(new StringSetting("Texto botão esquerdo", "LMB", 16));
    private final StringSetting textRight = register(new StringSetting("Texto botão direito", "RMB", 16));
    private final StringSetting textCps = register(new StringSetting("Texto do CPS", "CPS", 16));
    private final ColorSetting pressedColor = register(new ColorSetting("Cor ao pressionar", 0xB07C6CFF));

    private final ClickTracker left = new ClickTracker();
    private final ClickTracker right = new ClickTracker();
    private final StrokeTrail history = new StrokeTrail(MAX_TRAIL);
    private final float[] rawX = new float[MAX_TRAIL + 1];
    private final float[] rawY = new float[MAX_TRAIL + 1];
    private final float[] curveX = new float[MAX_TRAIL * SMOOTHING + 1];
    private final float[] curveY = new float[MAX_TRAIL * SMOOTHING + 1];
    /** Posição do ponteiro, de -1 a 1 em cada eixo. */
    private float pointX;
    private float pointY;
    private float degreesPerSecond;
    private float lastYaw;
    private float lastPitch;
    private long lastNanos;
    private long lastTrail;
    /** De 0 a 1: o botão acende na hora e apaga aos poucos. */
    private float leftGlow;
    private float rightGlow;

    public MouseStrokes() {
        super("Mouse Strokes", "Mostra o movimento e os botões do mouse.", Category.PVP, 1, 100);
    }

    @Override
    protected void onMouseClick(int button) {
        if (button == 0) {
            left.click();
        } else if (button == 1) {
            right.click();
        }
    }

    /** Os modelos antigos e o de setas são quadrados; o minimalista é redondo. */
    private boolean round() {
        return MINIMAL.equals(model.get()) || MODERN.equals(model.get()) && CIRCLE.equals(shape.get());
    }

    private void update() {
        Minecraft mc = Minecraft.getMinecraft();
        long now = System.nanoTime();
        float elapsed = (now - lastNanos) / 1.0e9F;
        // O editor desenha mais de uma vez por quadro; intervalos mínimos distorcem a velocidade.
        if (elapsed < 0.001F) {
            return;
        }
        Entity viewer = mc.getRenderViewEntity();
        float targetX = 0;
        float targetY = 0;
        float turned = 0;
        if (isPreview()) {
            double angle = now / 4.0e8;
            targetX = (float) Math.cos(angle) * 0.7F;
            targetY = (float) Math.sin(angle * 2) * 0.5F;
            turned = 180;
        } else if (viewer != null && elapsed < 0.25F) {
            float yaw = MathHelper.wrapAngleTo180_float(viewer.rotationYaw - lastYaw);
            float pitch = viewer.rotationPitch - lastPitch;
            float gain = sensitivity.getFloat() / FULL_SPEED / elapsed;
            targetX = yaw * gain;
            targetY = pitch * gain;
            turned = (float) Math.sqrt(yaw * yaw + pitch * pitch) / elapsed;
        }
        if (viewer != null) {
            lastYaw = viewer.rotationYaw;
            lastPitch = viewer.rotationPitch;
        }
        lastNanos = now;

        float[] target = StrokeTrail.limit(targetX, targetY, round());
        // Suaviza o salto entre quadros, no mesmo ritmo em qualquer FPS.
        float blend = Math.min(1.0F, elapsed * response.getFloat());
        pointX += (target[0] - pointX) * blend;
        pointY += (target[1] - pointY) * blend;
        degreesPerSecond += (turned - degreesPerSecond) * Math.min(1.0F, elapsed * 6);
        float fade = Math.min(1.0F, elapsed * 7);
        leftGlow = mc.gameSettings.keyBindAttack.isKeyDown() ? 1 : leftGlow * (1 - fade);
        rightGlow = mc.gameSettings.keyBindUseItem.isKeyDown() ? 1 : rightGlow * (1 - fade);
        if (now - lastTrail > TRAIL_NANOS) {
            lastTrail = now;
            history.add(pointX, pointY);
        }
    }

    @Override
    protected boolean handlesWidth() {
        return true;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        return stretched(size.get().intValue() + 2 * INSET);
    }

    private int areaHeight() {
        return size.get().intValue() + 2 * INSET;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        int height = areaHeight();
        if (buttons.get()) {
            height += GAP + (showCps.get() ? BUTTON_WITH_CPS : BUTTON);
        }
        if (speed.get()) {
            height += GAP + TEXT_LINE;
        }
        return height;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        update();
        int width = contentWidth(font);
        int area = areaHeight();
        if (CLASSIC.equals(model.get())) {
            drawClassic(width, area);
        } else if (LINES.equals(model.get())) {
            drawRetro(width, area);
        } else if (ARROWS.equals(model.get())) {
            drawArrows(width, area);
        } else if (MINIMAL.equals(model.get())) {
            drawMinimal(width, area);
        } else {
            drawModern(width, area);
        }

        int below = area + GAP;
        if (buttons.get()) {
            int height = showCps.get() ? BUTTON_WITH_CPS : BUTTON;
            int half = (width - GAP) / 2;
            button(font, TextFormat.colorize(textLeft.get()), left, leftGlow, 0, below, half, height);
            button(font, TextFormat.colorize(textRight.get()), right, rightGlow, width - half, below, half, height);
            below += height + GAP;
        }
        if (speed.get()) {
            box(0, below, width, TEXT_LINE);
            String value = Math.round(degreesPerSecond) + "°/s";
            text(font, value, (width - font.getStringWidth(value)) / 2, below + 2);
        }
    }

    private void drawModern(int width, int area) {
        float radius = dotSize.get().intValue() / 2.0F;
        float centerX = width / 2.0F;
        float centerY = area / 2.0F;
        float pad = size.get().intValue() / 2.0F;
        box(0, 0, width, area);
        float reachY = pad - radius;
        float reachX = round() ? reachY : centerX - INSET - radius;
        if (round()) {
            disc(centerX, centerY, pad);
            if (guides.get()) {
                RenderUtils.softRing(centerX, centerY, pad - 0.5F, 0.5F, faded(0x40FFFFFF));
                RenderUtils.softRing(centerX, centerY, pad / 2, 0.4F, faded(0x1CFFFFFF));
            }
        } else if (guides.get()) {
            fill(Math.round(centerX), INSET + 2, 1, area - 2 * INSET - 4, 0x20FFFFFF);
            fill(INSET + 2, Math.round(centerY), width - 2 * INSET - 4, 1, 0x20FFFFFF);
        }
        if (guides.get()) {
            RenderUtils.circle(centerX, centerY, 1.0F, faded(0x70FFFFFF));
        }

        int color = pointerColor.current();
        int rgb = color & 0x00FFFFFF;
        float x = centerX + pointX * reachX;
        float y = centerY + pointY * reachY;
        if (trail.get()) {
            drawTrail(centerX, centerY, reachX, reachY, radius, color);
        }
        if (!DOT.equals(pointer.get())) {
            rawX[0] = x;
            rawY[0] = y;
            rawX[1] = centerX;
            rawY[1] = centerY;
            RenderUtils.ribbon(rawX, rawY, 2, 1.4F, faded(rgb | 0xB0000000));
        }
        if (!LINE.equals(pointer.get())) {
            if (halo.get()) {
                RenderUtils.glow(x, y, 0, radius * 2.6F, faded(rgb | 0x80000000), rgb);
            }
            RenderUtils.circle(x, y, radius, faded(color));
            RenderUtils.circle(x, y, radius * 0.4F, faded(0xE0FFFFFF));
        }
    }

    /** O primeiro desenho do client: um ponto quadrado deixando um rastro de blocos. */
    private void drawClassic(int width, int area) {
        int dot = dotSize.get().intValue();
        int centerX = width / 2;
        int centerY = area / 2;
        int reachX = centerX - dot;
        int reachY = centerY - dot;
        box(0, 0, width, area);
        if (guides.get()) {
            fill(centerX, dot, 1, area - 2 * dot, 0x30FFFFFF);
            fill(dot, centerY, width - 2 * dot, 1, 0x30FFFFFF);
        }
        int rgb = pointerColor.current() & 0x00FFFFFF;
        if (trail.get()) {
            int length = Math.min(CLASSIC_TRAIL, history.size());
            for (int i = length - 1; i > 0; i--) {
                int alpha = 0x90 * (CLASSIC_TRAIL - i) / CLASSIC_TRAIL;
                fill(centerX + Math.round(history.x(i) * reachX) - 1,
                        centerY + Math.round(history.y(i) * reachY) - 1, 2, 2, rgb | alpha << 24);
            }
        }
        fill(centerX + Math.round(pointX * reachX) - dot / 2, centerY + Math.round(pointY * reachY) - dot / 2,
                dot, dot, rgb | 0xFF000000);
    }

    /** O segundo desenho: traço de um pixel ligando o centro a um ponto em anel. */
    private void drawRetro(int width, int area) {
        int dot = dotSize.get().intValue();
        float centerX = width / 2.0F;
        float centerY = area / 2.0F;
        float reachX = centerX - dot;
        float reachY = centerY - dot;
        box(0, 0, width, area);
        if (guides.get()) {
            fill(Math.round(centerX), dot, 1, area - 2 * dot, 0x30FFFFFF);
            fill(dot, Math.round(centerY), width - 2 * dot, 1, 0x30FFFFFF);
        }
        int rgb = pointerColor.current() & 0x00FFFFFF;
        float x = centerX + pointX * reachX;
        float y = centerY + pointY * reachY;
        if (trail.get()) {
            int length = Math.min(trailLength.get().intValue(), history.size());
            for (int i = 1; i < length; i++) {
                int alpha = 0xC0 * (length - i) / length;
                line(centerX + history.x(i - 1) * reachX, centerY + history.y(i - 1) * reachY,
                        centerX + history.x(i) * reachX, centerY + history.y(i) * reachY, rgb | alpha << 24);
            }
        }
        line(centerX, centerY, x, y, rgb | 0xFF000000);
        RenderUtils.ring(x, y, 0, dot / 2.0F + 0.5F, faded(rgb | 0xFF000000));
    }

    /** Segmento de 1px formado por pontos, sem alterar o estado das linhas do OpenGL. */
    private void line(float fromX, float fromY, float toX, float toY, int argb) {
        int steps = (int) Math.ceil(Math.max(Math.abs(toX - fromX), Math.abs(toY - fromY)));
        for (int i = 0; i <= steps; i++) {
            float at = steps == 0 ? 0 : i / (float) steps;
            fill(Math.round(fromX + (toX - fromX) * at - 0.5F), Math.round(fromY + (toY - fromY) * at - 0.5F),
                    1, 1, argb);
        }
    }

    /** Quatro teclas em cruz, que acendem conforme a direção do movimento. */
    private void drawArrows(int width, int area) {
        int cell = (area - 2 * GAP) / 3;
        int left = (width - 3 * cell - 2 * GAP) / 2;
        int top = (area - 3 * cell - 2 * GAP) / 2;
        int step = cell + GAP;
        arrow(left + step, top, cell, 0, -1, -pointY);
        arrow(left, top + step, cell, -1, 0, -pointX);
        arrow(left + 2 * step, top + step, cell, 1, 0, pointX);
        arrow(left + step, top + 2 * step, cell, 0, 1, pointY);
        box(left + step, top + step, cell, cell);
        RenderUtils.circle(left + step + cell / 2.0F + pointX * cell * 0.3F,
                top + step + cell / 2.0F + pointY * cell * 0.3F, Math.max(1.5F, cell / 9.0F),
                faded(pointerColor.current()));
    }

    private void arrow(int x, int y, int cell, int toX, int toY, float push) {
        box(x, y, cell, cell);
        float strength = Math.max(0, Math.min(1, (push - 0.04F) * 3));
        if (strength > 0.02F) {
            RenderUtils.roundedRect(x, y, cell, cell, 3, faded(Motion.fade(pressedColor.current(), strength)));
        }
        int size = Math.max(2, cell / 5);
        int centerX = x + cell / 2;
        int centerY = y + cell / 2;
        // Triângulo em degraus apontando para a direção da tecla.
        for (int row = 0; row < size; row++) {
            int along = row - size / 2;
            int half = row;
            if (toY != 0) {
                fill(centerX - half, centerY - along * toY, 2 * half + 1, 1, 0xFFECEEF4);
            } else {
                fill(centerX - along * toX, centerY - half, 1, 2 * half + 1, 0xFFECEEF4);
            }
        }
    }

    /** Sem fundo: só um aro fino, o rastro e o ponto. */
    private void drawMinimal(int width, int area) {
        float radius = dotSize.get().intValue() / 2.0F;
        float centerX = width / 2.0F;
        float centerY = area / 2.0F;
        float pad = size.get().intValue() / 2.0F;
        float reach = pad - radius;
        int color = pointerColor.current();
        if (guides.get()) {
            RenderUtils.softRing(centerX, centerY, pad - 0.5F, 0.7F, faded(0x80FFFFFF));
        }
        if (trail.get()) {
            drawTrail(centerX, centerY, reach, reach, radius, color);
        }
        RenderUtils.circle(centerX + pointX * reach, centerY + pointY * reach, radius, faded(color));
    }

    private void drawTrail(float centerX, float centerY, float reachX, float reachY, float radius, int color) {
        int length = Math.min(trailLength.get().intValue(), history.size());
        // O primeiro ponto é a posição atual, para o rastro nunca se soltar do ponteiro.
        rawX[0] = centerX + pointX * reachX;
        rawY[0] = centerY + pointY * reachY;
        for (int i = 0; i < length; i++) {
            rawX[i + 1] = centerX + history.x(i) * reachX;
            rawY[i + 1] = centerY + history.y(i) * reachY;
        }
        int points = StrokeTrail.smooth(rawX, rawY, length + 1, SMOOTHING, curveX, curveY);
        RenderUtils.ribbon(curveX, curveY, points, radius * 1.5F, faded(color & 0x00FFFFFF | 0xC0000000));
    }

    private void button(FontRenderer font, String label, ClickTracker clicks, float lit, int x, int y,
                        int width, int height) {
        box(x, y, width, height);
        if (lit > 0.02F) {
            RenderUtils.roundedRect(x, y, width, height, 3, faded(Motion.fade(pressedColor.current(), lit)));
        }
        text(font, label, x + (width - font.getStringWidth(label)) / 2, y + 3);
        if (showCps.get()) {
            int rate = clicks.perSecond();
            String unit = TextFormat.colorize(textCps.get());
            String count = unit.contains(TextFormat.PLACEHOLDER)
                    ? unit.replace(TextFormat.PLACEHOLDER, Integer.toString(rate))
                    : unit.isEmpty() ? Integer.toString(rate) : rate + " " + unit;
            if (font.getStringWidth(count) > width - 2) {
                count = Integer.toString(rate);
            }
            text(font, count, x + (width - font.getStringWidth(count)) / 2, y + 12);
            // Barra que cresce com o ritmo dos cliques.
            int bar = Math.round((width - 8) * Math.min(1.0F, rate / 20.0F));
            if (bar > 0) {
                fill(x + (width - bar) / 2, y + height - 2, bar, 1, pointerColor.current());
            }
        }
    }
}
