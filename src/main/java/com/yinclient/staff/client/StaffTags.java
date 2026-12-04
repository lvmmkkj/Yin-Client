package com.yinclient.staff.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Texto personalizado da equipe acima do nome. O cargo em si é o ícone ao lado do nome;
 * nada disso é um módulo que se desliga.
 */
public final class StaffTags {

    private static final float WORLD_SCALE = 0.02666667F;
    private static final double RANGE = 48;

    private StaffTags() {
    }

    /** @param lift altura acima do topo do jogador, para não cobrir o nome nem os corações. */
    public static void render(StaffService staff, TeamList team, float partialTicks, double lift) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (mc.theWorld == null || !(viewer instanceof EntityLivingBase) || !Minecraft.isGuiEnabled()) {
            return;
        }
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            boolean own = player == mc.thePlayer;
            StaffService.Member member = own ? staff.getSelf() : staff.find(player.getName());
            if (member == null) {
                member = team.find(player.getUniqueID());
            }
            if (member == null || own && mc.gameSettings.thirdPersonView == 0 || player.isInvisible()
                    || player.isSneaking() || player.getDistanceToEntity(viewer) > RANGE
                    || !own && !((EntityLivingBase) viewer).canEntityBeSeen(player)) {
                continue;
            }
            double x = at(player.lastTickPosX, player.posX, partialTicks)
                    - at(viewer.lastTickPosX, viewer.posX, partialTicks);
            double y = at(player.lastTickPosY, player.posY, partialTicks)
                    - at(viewer.lastTickPosY, viewer.posY, partialTicks) + player.height + lift;
            double z = at(player.lastTickPosZ, player.posZ, partialTicks)
                    - at(viewer.lastTickPosZ, viewer.posZ, partialTicks);
            String text = member.role.custom(member.tag);
            if (!text.isEmpty()) {
                draw(text, x, y, z);
            }
        }
    }

    private static void draw(String text, double x, double y, double z) {
        Minecraft mc = Minecraft.getMinecraft();
        RenderManager manager = mc.getRenderManager();
        FontRenderer font = mc.fontRendererObj;
        int half = font.getStringWidth(text) / 2;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(-manager.playerViewY, 0, 1, 0);
        GlStateManager.rotate(manager.playerViewX, 1, 0, 0);
        GlStateManager.scale(-WORLD_SCALE, -WORLD_SCALE, WORLD_SCALE);
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        Gui.drawRect(-half - 2, -2, half + 2, 9, 0x50000000);
        GlStateManager.enableBlend();
        GlStateManager.color(1, 1, 1, 1);
        font.drawString(text, -half, 0, 0xFFFFFFFF);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    private static double at(double previous, double current, float partialTicks) {
        return previous + (current - previous) * partialTicks;
    }
}
