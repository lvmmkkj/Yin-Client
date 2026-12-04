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
        float angle = rotation.get().floatValue() + (X_SHAPE.equals(shape.get()) ? 45 : 0);
        if (angle != 0) {
            GlStateManager.rotate(angle, 0, 0, 1);
        }
        // Todos os contornos vêm antes, para um não cobrir o preenchimento do vizinho.
        if (outline.get()) {
            shapes(spread, outlineColor.current(), outlineColor.current(), outlineSize.get().intValue());
        }
        shapes(spread, tint, dotColor.current(), 0);
        GlStateManager.popMatrix();
    }

    private void shapes(int spread, int tint, int dotTint, int grow) {
        String mode = shape.get();
        int line = thickness.get().intValue();
        int start = -(line / 2);
        int length = size.get().intValue();
        int space = gap.get().intValue() + spread;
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
            RenderUtils.ring(0, 0, radius - grow, radius + line + grow, tint);
        }
        if (SQUARE.equals(mode)) {
            int side = 2 * radius;
            part(-radius, -radius, side, line, tint, grow);
            part(-radius, radius - line, side, line, tint, grow);
            part(-radius, -radius + line, line, side - 2 * line, tint, grow);
            part(radius - line, -radius + line, line, side - 2 * line, tint, grow);
        }
        if (DOT.equals(mode) || CROSS_DOT.equals(mode) || CIRCLE_DOT.equals(mode)) {
            int side = dotSize.get().intValue();
            part(-(side / 2), -(side / 2), side, side, dotTint, grow);
        }
    }

    private static void part(int x, int y, int width, int height, int argb, int grow) {
        RenderUtils.rect(x - grow, y - grow, width + 2 * grow, height + 2 * grow, argb);
    }
}
