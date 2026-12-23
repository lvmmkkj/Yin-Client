package com.yinclient.module.impl.visual.cosmetics;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/** Liga o desenho de {@link Art} ao OpenGL do 1.8.9. */
final class CosmeticRenderer implements Pen {

    private static final CosmeticRenderer PEN = new CosmeticRenderer();

    private CosmeticRenderer() {
    }

    static void draw(Loadout loadout, boolean sneaking, float swing, float headYaw, float headPitch, float age) {
        begin();
        try {
            Art.draw(PEN, loadout, sneaking, swing, headYaw, headPitch, age);
        } finally {
            end();
        }
    }

    /** Um único item sobre uma silhueta discreta, para o catálogo do menu. */
    static void showcase(Slot slot, Loadout loadout, float age) {
        begin();
        try {
            Art.showcase(PEN, slot, loadout, age);
        } finally {
            end();
        }
    }

    @Override
    public void push() {
        GlStateManager.pushMatrix();
    }

    @Override
    public void pop() {
        GlStateManager.popMatrix();
    }

    @Override
    public void translate(double x, double y, double z) {
        GlStateManager.translate(x, y, z);
    }

    @Override
    public void rotate(double degrees, double x, double y, double z) {
        GlStateManager.rotate((float) degrees, (float) x, (float) y, (float) z);
    }

    @Override
    public void scale(double x, double y, double z) {
        GlStateManager.scale(x, y, z);
    }

    @Override
    public void quad(int argb, double... p) {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < 12; i += 3) {
            buffer.pos(p[i], p[i + 1], p[i + 2])
                    .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex();
        }
        tessellator.draw();
    }

    /** A imagem do usuário no lugar dos desenhos, com o mesmo tamanho da capa. */
    @Override
    public boolean picture(int texture, float swing, float age, int flow) {
        GlStateManager.enableTexture2D();
        GlStateManager.bindTexture(texture);
        GlStateManager.color(1, 1, 1, 1);
        double half = 5 * 0.0625;
        double length = 16 * 0.0625;
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        // Visto das costas, o lado de x positivo fica à esquerda: ali começa a imagem.
        for (int row = 0; row < Pano.ROWS; row++) {
            double from = (double) row / Pano.ROWS;
            double to = (double) (row + 1) / Pano.ROWS;
            double top = Art.ripple(row, swing, age, flow) * 0.0625;
            double bottom = Art.ripple(row + 1, swing, age, flow) * 0.0625;
            buffer.pos(-half, length * from, top).tex(1, from).endVertex();
            buffer.pos(half, length * from, top).tex(0, from).endVertex();
            buffer.pos(half, length * to, bottom).tex(0, to).endVertex();
            buffer.pos(-half, length * to, bottom).tex(1, to).endVertex();
        }
        tessellator.draw();
        GlStateManager.disableTexture2D();
        return true;
    }

    private static void begin() {
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1, 1, 1, 1);
    }

    private static void end() {
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
    }
}
