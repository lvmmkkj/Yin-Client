package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.render.RenderUtils;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.NumberSetting;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.opengl.GL11;

/** Substitui o contorno do bloco mirado, com cor, espessura e preenchimento. */
public class BlockOverlay extends Module {

    /** Folga que evita a disputa de profundidade com as faces do bloco. */
    private static final double MARGIN = 0.002;

    private final ColorSetting outline = register(new ColorSetting("Cor do contorno", 0xFF7C6CFF));
    private final NumberSetting thickness = register(new NumberSetting("Espessura", 2.0, 1.0, 6.0, 0.5));
    private final BooleanSetting filled = register(new BooleanSetting("Preenchimento", false));
    private final ColorSetting fill = register(new ColorSetting("Cor do preenchimento", 0x337C6CFF));

    public BlockOverlay() {
        super("Block Overlay", "Personaliza o contorno do bloco mirado.", Category.PVP);
    }

    @Override
    protected boolean onBlockHighlight(MovingObjectPosition target, float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (mc.theWorld == null || viewer == null || target == null
                || target.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return false;
        }
        BlockPos position = target.getBlockPos();
        Block block = mc.theWorld.getBlockState(position).getBlock();
        if (block.getMaterial() == Material.air || !mc.theWorld.getWorldBorder().contains(position)) {
            return false;
        }
        block.setBlockBoundsBasedOnState(mc.theWorld, position);
        double x = viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * partialTicks;
        double y = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * partialTicks;
        double z = viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * partialTicks;
        AxisAlignedBB box = block.getSelectedBoundingBox(mc.theWorld, position)
                .expand(MARGIN, MARGIN, MARGIN)
                .offset(-x, -y, -z);

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.depthMask(false);
        try {
            if (filled.get()) {
                RenderUtils.glColor(fill.current());
                drawFaces(box);
            }
            RenderUtils.glColor(outline.current());
            GL11.glLineWidth(thickness.getFloat());
            RenderGlobal.drawSelectionBoundingBox(box);
        } finally {
            // Devolve o estado que o jogo espera depois do contorno original.
            GL11.glLineWidth(1.0F);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.depthMask(true);
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
        }
        return true;
    }

    private static void drawFaces(AxisAlignedBB b) {
        // Sem descarte de faces, a ordem dos vértices não importa.
        GlStateManager.disableCull();
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
        quad(buffer, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, b.minX, b.minY, b.maxZ);
        quad(buffer, b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ);
        quad(buffer, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, b.minX, b.maxY, b.minZ);
        quad(buffer, b.minX, b.minY, b.maxZ, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ);
        quad(buffer, b.minX, b.minY, b.minZ, b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, b.minX, b.maxY, b.minZ);
        quad(buffer, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.maxY, b.minZ);
        tessellator.draw();
        GlStateManager.enableCull();
    }

    private static void quad(WorldRenderer buffer, double... points) {
        for (int i = 0; i < points.length; i += 3) {
            buffer.pos(points[i], points[i + 1], points[i + 2]).endVertex();
        }
    }
}
