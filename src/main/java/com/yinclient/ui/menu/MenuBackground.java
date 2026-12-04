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

/** Fundo animado das telas do client fora de um mundo, e a marca. */
public final class MenuBackground {

    private static final float REACH = 52;
    private static final int NIGHT = 0xFF080A10;
    private static final int VIOLET = 0xFF9B6CFF;
    private static final ResourceLocation LOGO = new ResourceLocation("yinclient", "icons/logo.png");

    private MenuBackground() {
    }

    /** Sem cursor, para telas que cobrem o fundo com um painel. */
    public static void draw(int width, int height) {
        draw(width, height, -1000, -1000);
    }

    public static void draw(int width, int height, int mouseX, int mouseY) {
        long now = System.currentTimeMillis();
        gradient(0, 0, width, height, NIGHT, NIGHT, mix(NIGHT, Theme.ACCENT, 0.20F), mix(NIGHT, VIOLET, 0.12F));
        double time = now % 3600000L / 1000.0;
        float size = Math.max(width, height);
        aurora(width * (0.72F + 0.10F * (float) Math.sin(time * 0.11)),
                height * (0.28F + 0.12F * (float) Math.cos(time * 0.09)), size * 0.42F, Theme.ACCENT, 0x30);
        aurora(width * (0.22F + 0.12F * (float) Math.cos(time * 0.07)),
                height * (0.85F + 0.08F * (float) Math.sin(time * 0.13)), size * 0.38F, VIOLET, 0x28);
        aurora(width * (0.50F + 0.30F * (float) Math.sin(time * 0.05)), height * 1.05F, size * 0.30F,
                0xFF4CD3F0, 0x18);
        network(width, height, mouseX, mouseY, now);
        // Escurece a base, onde ficam os textos pequenos.
        gradient(0, height * 2 / 3, width, height - height * 2 / 3, 0, 0, 0x90000000, 0x90000000);
    }

    private static void aurora(float x, float y, float radius, int color, int alpha) {
        RenderUtils.glow(x, y, 0, radius, alpha << 24 | color & 0x00FFFFFF, color & 0x00FFFFFF);
    }

    /** Pontos à deriva, ligados quando próximos entre si ou do cursor. */
    private static void network(int width, int height, int mouseX, int mouseY, long now) {
        int count = ParticleField.count(width, height);
        float[][] points = new float[count][];
        for (int i = 0; i < count; i++) {
            points[i] = ParticleField.position(i, now, width, height);
        }
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GL11.glLineWidth(1);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < count; i++) {
            for (int j = i + 1; j < count; j++) {
                float near = ParticleField.link(points[i][0] - points[j][0], points[i][1] - points[j][1], REACH);
                if (near > 0) {
                    line(buffer, points[i], points[j][0], points[j][1], (int) (70 * near));
                }
            }
            float near = ParticleField.link(points[i][0] - mouseX, points[i][1] - mouseY, REACH * 1.6F);
            if (near > 0) {
                line(buffer, points[i], mouseX, mouseY, (int) (130 * near));
            }
        }
        tessellator.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
        for (int i = 0; i < count; i++) {
            int alpha = 60 + (int) (60 * (1 + Math.sin(now / 900.0 + i)) / 2);
            RenderUtils.circle(points[i][0], points[i][1], 0.6F + i % 3 * 0.35F, alpha << 24 | 0x00DCE2FF);
        }
    }

    private static void line(WorldRenderer buffer, float[] from, float toX, float toY, int alpha) {
        int red = Theme.ACCENT >> 16 & 0xFF;
        int green = Theme.ACCENT >> 8 & 0xFF;
        int blue = Theme.ACCENT & 0xFF;
        buffer.pos(from[0], from[1], 0).color(red, green, blue, alpha).endVertex();
        buffer.pos(toX, toY, 0).color(red, green, blue, alpha).endVertex();
    }

    /** A marca grande, girando devagar entre anéis, para o lado livre da tela inicial. */
    public static void emblem(float x, float y, float radius) {
        long now = System.currentTimeMillis();
        float breath = (float) (1 + Math.sin(now / 1600.0)) / 2;
        RenderUtils.glow(x, y, 0, radius * 2.1F, (int) (36 + 22 * breath) << 24 | Theme.ACCENT & 0x00FFFFFF,
                Theme.ACCENT & 0x00FFFFFF);
        RenderUtils.softRing(x, y, radius * 1.32F, 0.5F, 0x28FFFFFF);
        RenderUtils.softRing(x, y, radius * 1.62F, 0.4F, 0x14FFFFFF);
        float turn = now % 40000L / 40000.0F * 360;
        RenderUtils.arc(x, y, radius * 1.31F, radius * 1.34F, turn * 3, turn * 3 + 70, 0xB0000000 | Theme.ACCENT & 0x00FFFFFF);
        orbit(x, y, radius * 1.62F, -turn * 2, 2.2F);
        orbit(x, y, radius * 1.62F, -turn * 2 + 150, 1.4F);
        RenderUtils.circle(x, y, radius + 3, 0xB00B0E17);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0);
        GlStateManager.rotate(turn, 0, 0, 1);
        logo(0, 0, radius);
        GlStateManager.popMatrix();
    }

    private static void orbit(float x, float y, float radius, float degrees, float size) {
        double angle = Math.toRadians(degrees);
        RenderUtils.circle(x + (float) Math.cos(angle) * radius, y + (float) Math.sin(angle) * radius, size,
                0xC0DCE2FF);
    }

    /** Marca do client: a gota "yin" na cor de destaque, com a outra metade só em contorno. */
    public static void logo(float x, float y, float radius) {
        RenderUtils.arc(x, y, radius - Math.max(0.7F, radius * 0.022F), radius, 92, 268, 0x50FFFFFF);
        // logo.png tem a gota branca com raio 120 numa grade de 256
        float half = radius * 128 / 120;
        Minecraft.getMinecraft().getTextureManager().bindTexture(LOGO);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        RenderUtils.glColor(Theme.ACCENT);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(x - half, y + half, 0).tex(0, 1).endVertex();
        buffer.pos(x + half, y + half, 0).tex(1, 1).endVertex();
        buffer.pos(x + half, y - half, 0).tex(1, 0).endVertex();
        buffer.pos(x - half, y - half, 0).tex(0, 0).endVertex();
        tessellator.draw();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableBlend();
    }

    private static int mix(int from, int to, float amount) {
        int result = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = from >> shift & 0xFF;
            int b = to >> shift & 0xFF;
            result |= (int) (a + (b - a) * amount) << shift;
        }
        return result;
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
