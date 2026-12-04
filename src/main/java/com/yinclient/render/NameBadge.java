package com.yinclient.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;

/** Um ícone encostado à esquerda do nome sobre a cabeça, dentro da mesma faixa escura. */
public final class NameBadge {

    private static final float WORLD_SCALE = 0.02666667F;
    private static final int GAP = 2;

    private NameBadge() {
    }

    /**
     * Chamado logo depois de o jogo desenhar o nome, com as mesmas posições.
     *
     * @param icon desenha 8x8 unidades a partir da posição dada
     */
    public static void draw(Entity entity, String name, double x, double y, double z, Icon icon) {
        Minecraft mc = Minecraft.getMinecraft();
        RenderManager manager = mc.getRenderManager();
        int half = mc.fontRendererObj.getStringWidth(name) / 2;
        int left = -half - 1 - RoleBadge.SIZE - GAP;
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x, (float) y + entity.height + 0.5F, (float) z);
        GlStateManager.rotate(-manager.playerViewY, 0, 1, 0);
        GlStateManager.rotate(manager.playerViewX, 1, 0, 0);
        GlStateManager.scale(-WORLD_SCALE, -WORLD_SCALE, WORLD_SCALE);
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        // Continua a faixa do nome, com a mesma transparência.
        Gui.drawRect(left - 1, -1, -half - 1, 8, 0x40000000);
        icon.draw(left, -1);
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.disableBlend();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    public interface Icon {
        void draw(int x, int y);
    }
}
