package com.yinclient.ui.menu;

import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Fundo das telas do client fora de um mundo (a paisagem do protótipo) e a marca. */
public final class MenuBackground {

    private static final ResourceLocation PICTURE = new ResourceLocation("yinclient", "textures/menu.jpg");
    /** Proporção da imagem, para cobrir a janela sem esticar. */
    private static final float RATIO = 16.0F / 9.0F;
    private static final int DARK = 0xFF0B0D14;

    private MenuBackground() {
    }

    public static void draw(int width, int height) {
        float ratio = width / (float) Math.max(1, height);
        // Recorta o excesso dos lados ou de cima e de baixo, mantendo o centro.
        float cutX = ratio < RATIO ? (1 - ratio / RATIO) / 2 : 0;
        float cutY = ratio > RATIO ? (1 - RATIO / ratio) / 2 : 0;
        Minecraft.getMinecraft().getTextureManager().bindTexture(PICTURE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.color(1, 1, 1, 1);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(0, height, 0).tex(cutX, 1 - cutY).endVertex();
        buffer.pos(width, height, 0).tex(1 - cutX, 1 - cutY).endVertex();
        buffer.pos(width, 0, 0).tex(1 - cutX, cutY).endVertex();
        buffer.pos(0, 0, 0).tex(cutX, cutY).endVertex();
        tessellator.draw();
        // Vinheta: clara no meio e escura nas bordas, para o texto aparecer.
        int middle = height * 2 / 5;
        gradient(0, 0, width, middle, 0x99050609, 0x99050609, 0x2E07080E, 0x2E07080E);
        gradient(0, middle, width, height - middle, 0x2E07080E, 0x2E07080E, 0xE0040508, 0xE0040508);
    }

    /** O símbolo yin-yang dos protótipos, na cor de destaque. */
    public static void logo(float x, float y, float radius) {
        RenderUtils.circle(x, y, radius, Theme.ACCENT);
        RenderUtils.circle(x, y, radius * 0.93F, DARK);
        float disc = radius * 0.93F;
        RenderUtils.arc(x, y, 0, disc, -90, 90, Theme.ACCENT);
        RenderUtils.circle(x, y + disc / 2, disc / 2, Theme.ACCENT);
        RenderUtils.circle(x, y - disc / 2, disc / 2, DARK);
        RenderUtils.circle(x, y - disc / 2, radius * 0.15F, Theme.ACCENT);
        RenderUtils.circle(x, y + disc / 2, radius * 0.15F, DARK);
        GlStateManager.color(1, 1, 1, 1);
    }

    /** Retângulo com uma cor ARGB em cada canto. */
    static void gradient(int x, int y, int width, int height, int topLeft, int topRight, int bottomLeft,
                         int bottomRight) {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        vertex(buffer, x + width, y, topRight);
        vertex(buffer, x, y, topLeft);
        vertex(buffer, x, y + height, bottomLeft);
        vertex(buffer, x + width, y + height, bottomRight);
        tessellator.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
    }

    private static void vertex(WorldRenderer buffer, int x, int y, int argb) {
        buffer.pos(x, y, 0).color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex();
    }
}
