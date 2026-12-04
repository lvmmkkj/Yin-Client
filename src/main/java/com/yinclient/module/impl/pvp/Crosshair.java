package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.module.Previewable;
import com.yinclient.render.RenderUtils;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;

/** Mira própria no centro da tela, no lugar da original. */
public class Crosshair extends Module implements Previewable {

    private static final String CROSS = "Cruz";
    private static final String CROSS_DOT = "Cruz com ponto";
    private static final String T_SHAPE = "Formato T";
    private static final String X_SHAPE = "Formato X";
    private static final String DOT = "Ponto";
    private static final String CIRCLE = "Círculo";
    private static final String CIRCLE_DOT = "Círculo com ponto";
    private static final String SQUARE = "Quadrado";

    private final ModeSetting shape = register(new ModeSetting("Formato", CROSS,
            CROSS, CROSS_DOT, T_SHAPE, X_SHAPE, DOT, CIRCLE, CIRCLE_DOT, SQUARE));
    private final NumberSetting size = register(new NumberSetting("Tamanho", 4, 1, 20, 1));
    private final NumberSetting thickness = register(new NumberSetting("Espessura", 1, 1, 5, 1));
    private final NumberSetting gap = register(new NumberSetting("Abertura", 2, 0, 12, 1));
    private final NumberSetting rotation = register(new NumberSetting("Rotação (graus)", 0, 0, 90, 5));
    private final ColorSetting color = register(new ColorSetting("Cor", 0xFFFFFFFF));
    private final NumberSetting dotSize = register(new NumberSetting("Tamanho do ponto", 2, 1, 8, 1));
    private final ColorSetting dotColor = register(new ColorSetting("Cor do ponto", 0xFFFFFFFF));
    private final BooleanSetting outline = register(new BooleanSetting("Contorno", true));
    private final NumberSetting outlineSize = register(new NumberSetting("Espessura do contorno", 1, 1, 3, 1));
    private final ColorSetting outlineColor = register(new ColorSetting("Cor do contorno", 0xC0000000));
    private final BooleanSetting dynamic = register(new BooleanSetting("Abrir ao andar e atacar", false));
    private final BooleanSetting highlight = register(new BooleanSetting("Mudar de cor no alvo", false));
    private final ColorSetting targetColor = register(new ColorSetting("Cor no alvo", 0xFFFF5555));
    private final BooleanSetting hideThirdPerson = register(new BooleanSetting("Ocultar em 3ª pessoa", false));

    public Crosshair() {
        super("Crosshair", "Mira própria, com formato e cor.", Category.PVP);
    }

    @Override
    protected boolean onCrosshair(int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getMinecraft();
        // No F3 e no modo espectador, o jogo decide o que mostrar.
        if (mc.gameSettings.showDebugInfo || mc.thePlayer == null || mc.playerController == null
                || mc.playerController.isSpectator()) {
            return false;
        }
        if (!hideThirdPerson.get() || mc.gameSettings.thirdPersonView == 0) {
            boolean onTarget = highlight.get() && mc.pointedEntity instanceof EntityLivingBase;
            draw(screenWidth / 2, screenHeight / 2, spread(mc), onTarget ? targetColor.current() : color.current());
        }
        // Os elementos seguintes da HUD esperam a textura de ícones.
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(Gui.icons);
        return true;
    }

    /** Abertura extra pela velocidade e pelo golpe em andamento. */
    private int spread(Minecraft mc) {
        if (!dynamic.get()) {
            return 0;
        }
        double dx = mc.thePlayer.posX - mc.thePlayer.prevPosX;
        double dz = mc.thePlayer.posZ - mc.thePlayer.prevPosZ;
        int moving = (int) Math.min(4, Math.round(Math.sqrt(dx * dx + dz * dz) * 12));
        return moving + (mc.thePlayer.isSwingInProgress ? 2 : 0);
    }

    @Override
    public int previewRadius() {
        return size.get().intValue() + gap.get().intValue() + thickness.get().intValue()
                + outlineSize.get().intValue() + dotSize.get().intValue() / 2;
    }

    @Override
    public void drawPreview(int centerX, int centerY) {
        draw(centerX, centerY, 0, color.current());
    }

    private void draw(int x, int y, int spread, int tint) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0);
        // Tudo é medido em pixels da tela: meia unidade do jogo já desalinharia o ponto.
        float pixels = RenderUtils.pixelsPerUnit();
        GlStateManager.scale(1 / pixels, 1 / pixels, 1);
        Geometry geometry = geometry(pixels, spread);
        float angle = rotation.get().floatValue() + (X_SHAPE.equals(shape.get()) ? 45 : 0);
        if (angle != 0) {
            // O giro é em torno do centro dos braços, que com espessura ímpar fica no meio de um pixel.
            GlStateManager.translate(geometry.center(), geometry.center(), 0);
            GlStateManager.rotate(angle, 0, 0, 1);
            GlStateManager.translate(-geometry.center(), -geometry.center(), 0);
        }
        // Todos os contornos vêm antes, para um não cobrir o preenchimento do vizinho.
        if (outline.get()) {
            int grow = scaled(outlineSize.get().intValue(), pixels);
            shapes(geometry, outlineColor.current(), outlineColor.current(), grow);
        }
        shapes(geometry, tint, dotColor.current(), 0);
        GlStateManager.popMatrix();
    }

    private Geometry geometry(float pixels, int spread) {
        String mode = shape.get();
        int line = scaled(thickness.get().intValue(), pixels);
        int dot = scaled(dotSize.get().intValue(), pixels);
        // Sozinho, o ponto define o próprio centro; junto de outra forma, acompanha a espessura dela.
        if (DOT.equals(mode)) {
            line = dot;
        } else {
            dot = centeredDot(dot, line);
        }
        return new Geometry(line, dot, Math.round(size.get().intValue() * pixels),
                Math.round((gap.get().intValue() + spread) * pixels));
    }

    private static int scaled(int units, float pixels) {
        return Math.max(1, Math.round(units * pixels));
    }

    /** Lado do ponto com a mesma paridade da linha: só assim sobra o mesmo tanto dos dois lados. */
    static int centeredDot(int dot, int line) {
        return ((dot - line) & 1) == 0 ? dot : dot + 1;
    }

    private void shapes(Geometry geometry, int tint, int dotTint, int grow) {
        String mode = shape.get();
        int line = geometry.line;
        int start = geometry.start();
        int length = geometry.length;
        int space = geometry.space;
        boolean arms = CROSS.equals(mode) || CROSS_DOT.equals(mode) || T_SHAPE.equals(mode) || X_SHAPE.equals(mode);
        if (arms) {
            if (!T_SHAPE.equals(mode)) {
                part(start, start - space - length, line, length, tint, grow);
            }
            part(start, start + line + space, line, length, tint, grow);
            part(start - space - length, start, length, line, tint, grow);
            part(start + line + space, start, length, line, tint, grow);
        }
        int radius = length + space;
        if (CIRCLE.equals(mode) || CIRCLE_DOT.equals(mode)) {
            float center = geometry.center();
            // Com espessura ímpar, as bordas caem entre pixels: em cima deles, um lado sairia mais fino.
            float inner = radius + (line & 1) / 2.0F;
            RenderUtils.ring(center, center, inner - grow, inner + line + grow, tint);
        }
        if (SQUARE.equals(mode)) {
            int from = -radius;
            int side = 2 * radius + (line & 1);
            part(from, from, side, line, tint, grow);
            part(from, from + side - line, side, line, tint, grow);
            part(from, from + line, line, side - 2 * line, tint, grow);
            part(from + side - line, from + line, line, side - 2 * line, tint, grow);
        }
        if (DOT.equals(mode) || CROSS_DOT.equals(mode) || CIRCLE_DOT.equals(mode)) {
            int corner = geometry.start() - (geometry.dot - line) / 2;
            part(corner, corner, geometry.dot, geometry.dot, dotTint, grow);
        }
    }

    private static void part(int x, int y, int width, int height, int argb, int grow) {
        RenderUtils.rect(x - grow, y - grow, width + 2 * grow, height + 2 * grow, argb);
    }

    /** As medidas da mira em pixels da tela. */
    private static final class Geometry {
        final int line;
        final int dot;
        final int length;
        final int space;

        Geometry(int line, int dot, int length, int space) {
            this.line = line;
            this.dot = dot;
            this.length = length;
            this.space = space;
        }

        /** Primeira coluna (e linha) ocupada pelos braços. */
        int start() {
            return -(line / 2);
        }

        float center() {
            return start() + line / 2.0F;
        }
    }
}
