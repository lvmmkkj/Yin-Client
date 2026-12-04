package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.render.RenderUtils;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

/** Caixas de colisão das entidades visíveis. O teste de profundidade fica ligado: nada aparece através de paredes. */
public class Hitboxes extends Module {

    private static final double LOOK_LENGTH = 2.0;

    private final ColorSetting color = register(new ColorSetting("Cor", 0xFFFFFFFF));
    private final NumberSetting thickness = register(new NumberSetting("Espessura", 1.5, 1.0, 5.0, 0.5));
    private final BooleanSetting playersOnly = register(new BooleanSetting("Só jogadores", false));
    private final BooleanSetting otherEntities = register(new BooleanSetting("Itens e projéteis", false));
    private final BooleanSetting lookLine = register(new BooleanSetting("Linha de visão", false));

    public Hitboxes() {
        super("Hitboxes", "Desenha as caixas de colisão das entidades.", Category.PVP);
    }

    private boolean shows(Entity entity, Entity viewer) {
        Minecraft mc = Minecraft.getMinecraft();
        if (entity == viewer && mc.gameSettings.thirdPersonView == 0) {
            return false;
        }
        // Entidades invisíveis continuam escondidas.
        if (entity.isInvisible() || entity instanceof EntityArmorStand) {
            return false;
        }
        if (playersOnly.get()) {
            return entity instanceof EntityPlayer;
        }
        return entity instanceof EntityLivingBase || otherEntities.get();
    }

    @Override
    protected void onRender3D(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (mc.theWorld == null || viewer == null) {
            return;
        }
        double cameraX = interpolate(viewer.lastTickPosX, viewer.posX, partialTicks);
        double cameraY = interpolate(viewer.lastTickPosY, viewer.posY, partialTicks);
        double cameraZ = interpolate(viewer.lastTickPosZ, viewer.posZ, partialTicks);

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GL11.glLineWidth(thickness.getFloat());
        try {
            for (Entity entity : mc.theWorld.loadedEntityList) {
                if (!shows(entity, viewer)) {
                    continue;
                }
                double x = interpolate(entity.lastTickPosX, entity.posX, partialTicks);
                double y = interpolate(entity.lastTickPosY, entity.posY, partialTicks);
                double z = interpolate(entity.lastTickPosZ, entity.posZ, partialTicks);
                AxisAlignedBB box = entity.getEntityBoundingBox()
                        .offset(x - entity.posX - cameraX, y - entity.posY - cameraY, z - entity.posZ - cameraZ);
                RenderUtils.glColor(color.current());
                RenderGlobal.drawSelectionBoundingBox(box);
                if (lookLine.get() && entity instanceof EntityLivingBase) {
                    Vec3 look = entity.getLook(partialTicks);
                    line(x - cameraX, y - cameraY + entity.getEyeHeight(), z - cameraZ, look);
                }
            }
        } finally {
            GL11.glLineWidth(1.0F);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.depthMask(true);
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
        }
    }

    private static void line(double x, double y, double z, Vec3 look) {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION);
        buffer.pos(x, y, z).endVertex();
        buffer.pos(x + look.xCoord * LOOK_LENGTH, y + look.yCoord * LOOK_LENGTH, z + look.zCoord * LOOK_LENGTH)
                .endVertex();
        tessellator.draw();
    }

    private static double interpolate(double previous, double current, float partialTicks) {
        return previous + (current - previous) * partialTicks;
    }
}
