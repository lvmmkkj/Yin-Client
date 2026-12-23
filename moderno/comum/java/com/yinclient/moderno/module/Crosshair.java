package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.GameKey;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;

/** Mira própria, com formato e cor, no lugar da mira do jogo. */
final class Crosshair extends YinModule {

    private static final String CROSS = "Cruz";
    private static final String CROSS_DOT = "Cruz com ponto";
    private static final String T_SHAPE = "Formato T";
    private static final String X_SHAPE = "Formato X";
    private static final String DOT = "Ponto";
    private static final String CIRCLE = "Círculo";
    private static final String CIRCLE_DOT = "Círculo com ponto";
    private static final String SQUARE = "Quadrado";

    private final ModeSetting shape = register(
            new ModeSetting("Formato", CROSS, CROSS, CROSS_DOT, T_SHAPE, X_SHAPE, DOT, CIRCLE, CIRCLE_DOT, SQUARE));
    private final NumberSetting size = register(new NumberSetting("Tamanho", 4, 1, 20, 1));
    private final NumberSetting thickness = register(new NumberSetting("Espessura", 1, 1, 5, 1));
    private final NumberSetting gap = register(new NumberSetting("Abertura", 2, 0, 12, 1));
    private final NumberSetting rotation = register(new NumberSetting("Rotação (graus)", 0, 0, 90, 5));
    private final NumberSetting dotSize = register(new NumberSetting("Tamanho do ponto", 2, 1, 8, 1));
    private final ColorSetting color = register(new ColorSetting("Cor", 0xFFFFFFFF));
    private final BooleanSetting outline = register(new BooleanSetting("Contorno", true));
    private final ColorSetting dotColor = register(new ColorSetting("Cor do ponto", 0xFFFFFFFF));
    private final NumberSetting outlineSize = register(new NumberSetting("Espessura do contorno", 1, 1, 3, 1));
    private final ColorSetting outlineColor = register(new ColorSetting("Cor do contorno", 0xC0000000));
    private final BooleanSetting dynamic = register(new BooleanSetting("Abrir ao andar e atacar", false));
    private final BooleanSetting highlight = register(new BooleanSetting("Mudar de cor no alvo", false));
    private final ColorSetting targetColor = register(new ColorSetting("Cor no alvo", 0xFFFF5555));
    private final BooleanSetting hideThirdPerson = register(new BooleanSetting("Ocultar em 3ª pessoa", false));

    private final Platform platform;
    private double lastX;
    private double lastZ;
    private int moving;

    Crosshair(Platform platform) {
        super("Crosshair", Category.PVP);
        this.platform = platform;
    }

    @Override
    public void tick() {
        if (!platform.inWorld()) {
            return;
        }
        double dx = platform.x() - lastX;
        double dz = platform.z() - lastZ;
        lastX = platform.x();
        lastZ = platform.z();
        moving = (int) Math.min(4, Math.round(Math.sqrt(dx * dx + dz * dz) * 12));
    }

    /** Abertura extra pelo movimento e pelo botão de ataque. */
    private int spread() {
        return dynamic.get() ? moving + (platform.keyDown(GameKey.ATTACK) ? 2 : 0) : 0;
    }

    @Override
    public boolean hidesCrosshair() {
        // No F3 e no modo espectador, o jogo decide o que mostrar.
        return platform.inWorld() && !platform.hudHidden() && !platform.spectator();
    }

    @Override
    public void overlay(Canvas canvas, int width, int height) {
        if (!hidesCrosshair() || hideThirdPerson.get() && !platform.firstPerson()) {
            return;
        }
        float pixels = platform.guiScale();
        int tint = highlight.get() && platform.aimingAtLiving() ? targetColor.current() : color.current();
        // Medidas em pixels da tela, para a mira ficar nítida em qualquer escala da interface.
        canvas.push(width / 2.0F, height / 2.0F, 1 / pixels);
        float angle = rotation.get().floatValue() + (X_SHAPE.equals(shape.get()) ? 45 : 0);
        if (angle != 0) {
            canvas.turn(angle);
        }
        // Todos os contornos vêm antes, para um não cobrir o preenchimento do vizinho.
        if (outline.get()) {
            int edge = outlineColor.current();
            shapes(canvas, pixels, edge, edge, scaled(outlineSize, pixels));
        }
        shapes(canvas, pixels, tint, dotColor.current(), 0);
        if (angle != 0) {
            canvas.pop();
        }
        canvas.pop();
    }

    private void shapes(Canvas canvas, float pixels, int tint, int dotTint, int grow) {
        String mode = shape.get();
        int dot = scaled(dotSize, pixels);
        // Sozinho, o ponto define o próprio centro; junto de outra forma, acompanha a espessura dela.
        int line = DOT.equals(mode) ? dot : scaled(thickness, pixels);
        if (((dot - line) & 1) != 0) {
            dot++;
        }
        int length = Math.round(size.get().floatValue() * pixels);
        int space = Math.round((gap.get().intValue() + spread()) * pixels);
        int start = -(line / 2);
        if (CROSS.equals(mode) || CROSS_DOT.equals(mode) || T_SHAPE.equals(mode) || X_SHAPE.equals(mode)) {
            if (!T_SHAPE.equals(mode)) {
                part(canvas, start, start - space - length, line, length, tint, grow);
            }
            part(canvas, start, start + line + space, line, length, tint, grow);
            part(canvas, start - space - length, start, length, line, tint, grow);
            part(canvas, start + line + space, start, length, line, tint, grow);
        }
        if (SQUARE.equals(mode)) {
            int from = -(length + space);
            int side = 2 * (length + space) + (line & 1);
            part(canvas, from, from, side, line, tint, grow);
            part(canvas, from, from + side - line, side, line, tint, grow);
            part(canvas, from, from + line, line, side - 2 * line, tint, grow);
            part(canvas, from + side - line, from + line, line, side - 2 * line, tint, grow);
        }
        if (CIRCLE.equals(mode) || CIRCLE_DOT.equals(mode)) {
            float inner = length + space + (line & 1) / 2.0F;
            ring(canvas, start + line / 2.0F, inner - grow, inner + line + grow, tint);
        }
        if (DOT.equals(mode) || CROSS_DOT.equals(mode) || CIRCLE_DOT.equals(mode)) {
            int corner = start - (dot - line) / 2;
            part(canvas, corner, corner, dot, dot, dotTint, grow);
        }
    }

    /** Anel por linhas de um pixel; o centro é o mesmo em x e em y. */
    private static void ring(Canvas canvas, float center, float inner, float outer, int argb) {
        for (int y = (int) Math.floor(center - outer); y < Math.ceil(center + outer); y++) {
            float dy = y + 0.5F - center;
            if (Math.abs(dy) >= outer) {
                continue;
            }
            float wide = (float) Math.sqrt(outer * outer - dy * dy);
            float hole = Math.abs(dy) < inner ? (float) Math.sqrt(inner * inner - dy * dy) : 0;
            int left = Math.round(center - wide);
            int right = Math.round(center + wide);
            if (hole == 0) {
                canvas.fill(left, y, right - left, 1, argb);
            } else {
                canvas.fill(left, y, Math.round(center - hole) - left, 1, argb);
                canvas.fill(Math.round(center + hole), y, right - Math.round(center + hole), 1, argb);
            }
        }
    }

    private static int scaled(NumberSetting setting, float pixels) {
        return Math.max(1, Math.round(setting.get().floatValue() * pixels));
    }

    private static void part(Canvas canvas, int x, int y, int width, int height, int argb, int grow) {
        canvas.fill(x - grow, y - grow, width + 2 * grow, height + 2 * grow, argb);
    }
}
