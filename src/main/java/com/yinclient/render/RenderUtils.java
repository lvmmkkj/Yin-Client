package com.yinclient.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

public final class RenderUtils {

    /** Segmentos de cada canto arredondado. */
    private static final int CORNER_STEPS = 8;

    /** Direções dos cantos, calculadas uma vez: os retângulos são desenhados o tempo todo. */
    private static final double[] CORNER_X = new double[4 * (CORNER_STEPS + 1)];
    private static final double[] CORNER_Y = new double[4 * (CORNER_STEPS + 1)];

    static {
        for (int quarter = 0; quarter < 4; quarter++) {
            for (int i = 0; i <= CORNER_STEPS; i++) {
                double angle = Math.toRadians(quarter * 90 + i * 90.0 / CORNER_STEPS);
                CORNER_X[quarter * (CORNER_STEPS + 1) + i] = Math.cos(angle);
                CORNER_Y[quarter * (CORNER_STEPS + 1) + i] = Math.sin(angle);
            }
        }
    }

    private RenderUtils() {
    }

    private static final FloatBuffer MODELVIEW = BufferUtils.createFloatBuffer(16);

    /** Quantos pixels da tela vale hoje uma unidade de desenho, contando as escalas aplicadas. */
    public static float pixelsPerUnit() {
        MODELVIEW.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODELVIEW);
        double zoom = Math.sqrt(MODELVIEW.get(0) * MODELVIEW.get(0) + MODELVIEW.get(1) * MODELVIEW.get(1)
                + MODELVIEW.get(2) * MODELVIEW.get(2));
        return (float) zoom * Screen.of(Minecraft.getMinecraft()).getScaleFactor();
    }

    public static void rect(int x, int y, int width, int height, int color) {
        if (width > 0 && height > 0) {
            Gui.drawRect(x, y, x + width, y + height, color);
        }
    }

    /** Retângulo preenchido com cantos arredondados. */
    public static void roundedRect(int x, int y, int width, int height, int radius, int color) {
        if (width <= 0 || height <= 0) {
            return;
        }
        beginShape(color);
        drawOutline(GL11.GL_POLYGON, x, y, width, height, radius);
        // Em cores opacas, uma linha suavizada sobre a borda esconde o serrilhado.
        if (color >>> 24 == 0xFF) {
            smoothLine(x, y, width, height, radius);
        }
        endShape();
        // Só em caixas: barras finas e chaves redondas ficam como são.
        int edge = width >= 10 && height >= 10 && radius * 2 < height ? Theme.edge(color) : 0;
        if (edge != 0) {
            roundedBorder(x, y, width, height, radius, edge);
            if (Theme.raised(color)) {
                roundedRect(x + radius, y + 1, width - 2 * radius, 1, 0, Theme.SHINE);
            }
        }
    }

    /** Contorno fino de um retângulo arredondado. */
    public static void roundedBorder(int x, int y, int width, int height, int radius, int color) {
        if (width <= 1 || height <= 1) {
            return;
        }
        beginShape(color);
        smoothLine(x, y, width, height, radius);
        endShape();
    }

    private static void smoothLine(int x, int y, int width, int height, int radius) {
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(1.0F);
        drawOutline(GL11.GL_LINE_LOOP, x, y, width, height, radius);
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
    }

    private static void beginShape(int color) {
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableCull();
        glColor(color);
    }

    private static void endShape() {
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }

    private static void drawOutline(int mode, int x, int y, int width, int height, int radius) {
        double r = Math.max(0, Math.min(radius, Math.min(width, height) / 2.0));
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(mode, DefaultVertexFormats.POSITION);
        corner(buffer, x + width - r, y + height - r, r, 0);
        corner(buffer, x + r, y + height - r, r, 1);
        corner(buffer, x + r, y + r, r, 2);
        corner(buffer, x + width - r, y + r, r, 3);
        tessellator.draw();
    }

    private static void corner(WorldRenderer buffer, double centerX, double centerY, double radius, int quarter) {
        int first = quarter * (CORNER_STEPS + 1);
        for (int i = first; i <= first + CORNER_STEPS; i++) {
            buffer.pos(centerX + CORNER_X[i] * radius, centerY + CORNER_Y[i] * radius, 0).endVertex();
        }
    }

    /** Círculo cheio com a borda suavizada por uma faixa que esmaece. */
    public static void circle(float centerX, float centerY, float radius, int color) {
        if (radius <= 0) {
            return;
        }
        float core = Math.max(0, radius - 0.4F);
        glow(centerX, centerY, 0, core, color, color);
        glow(centerX, centerY, core, radius + 0.4F, color, color & 0x00FFFFFF);
    }

    /** Anel fino e suave, centrado no raio. */
    public static void softRing(float centerX, float centerY, float radius, float thickness, int color) {
        float half = thickness / 2;
        glow(centerX, centerY, radius - half - 0.5F, radius - half, color & 0x00FFFFFF, color);
        glow(centerX, centerY, radius - half, radius + half, color, color);
        glow(centerX, centerY, radius + half, radius + half + 0.5F, color, color & 0x00FFFFFF);
    }

    /** Coroa circular com gradiente do raio interno para o externo. */
    public static void glow(float centerX, float centerY, float inner, float outer, int innerColor,
                            int outerColor) {
        float hole = Math.max(0, inner);
        if (outer <= hole) {
            return;
        }
        beginGradient();
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= 48; i++) {
            double angle = Math.PI * 2 * i / 48;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            vertex(buffer, centerX + cos * outer, centerY + sin * outer, outerColor);
            vertex(buffer, centerX + cos * hole, centerY + sin * hole, innerColor);
        }
        tessellator.draw();
        endGradient();
    }

    /**
     * Linha contínua que afina e esmaece do primeiro ponto ao último, com as bordas
     * suavizadas.
     */
    public static void ribbon(float[] xs, float[] ys, int count, float width, int color) {
        if (count < 2) {
            return;
        }
        float[] normalX = new float[count];
        float[] normalY = new float[count];
        for (int i = 0; i < count; i++) {
            float dx = xs[Math.min(count - 1, i + 1)] - xs[Math.max(0, i - 1)];
            float dy = ys[Math.min(count - 1, i + 1)] - ys[Math.max(0, i - 1)];
            float length = (float) Math.sqrt(dx * dx + dy * dy);
            if (length > 0.001F) {
                normalX[i] = -dy / length;
                normalY[i] = dx / length;
            } else if (i > 0) {
                normalX[i] = normalX[i - 1];
                normalY[i] = normalY[i - 1];
            }
        }
        beginGradient();
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        // Três faixas: borda, miolo e borda.
        for (int band = 0; band < 3; band++) {
            buffer.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i < count; i++) {
                float rest = 1 - i / (float) (count - 1);
                float half = width / 2 * (0.3F + 0.7F * rest);
                int solid = color & 0x00FFFFFF | Math.round((color >>> 24) * rest) << 24;
                int clear = color & 0x00FFFFFF;
                float from = band == 0 ? -half - 0.6F : band == 1 ? -half : half;
                float to = band == 0 ? -half : band == 1 ? half : half + 0.6F;
                vertex(buffer, xs[i] + normalX[i] * from, ys[i] + normalY[i] * from, band == 0 ? clear : solid);
                vertex(buffer, xs[i] + normalX[i] * to, ys[i] + normalY[i] * to, band == 2 ? clear : solid);
            }
            tessellator.draw();
        }
        endGradient();
    }

    private static void beginGradient() {
        beginShape(0xFFFFFFFF);
        GlStateManager.disableAlpha();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
    }

    private static void endGradient() {
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableAlpha();
        endShape();
    }

    private static void vertex(WorldRenderer buffer, double x, double y, int argb) {
        buffer.pos(x, y, 0).color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex();
    }

    /** Anel preenchido entre dois raios. */
    public static void ring(float centerX, float centerY, float inner, float outer, int color) {
        arc(centerX, centerY, inner, outer, 0, 360, color);
    }

    /** Trecho de um anel, em graus, com 0 à direita e sentido horário. */
    public static void arc(float centerX, float centerY, float inner, float outer, float from, float to,
                           int color) {
        if (outer <= 0) {
            return;
        }
        float hole = Math.max(0, inner);
        int steps = 48;
        beginShape(color);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION);
        for (int i = 0; i <= steps; i++) {
            double angle = Math.toRadians(from + (to - from) * i / steps);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            buffer.pos(centerX + cos * outer, centerY + sin * outer, 0).endVertex();
            buffer.pos(centerX + cos * hole, centerY + sin * hole, 0).endVertex();
        }
        tessellator.draw();
        endShape();
    }

    /** Define a cor atual do OpenGL a partir de um ARGB. */
    public static void glColor(int argb) {
        GlStateManager.color((argb >> 16 & 0xFF) / 255.0F, (argb >> 8 & 0xFF) / 255.0F,
                (argb & 0xFF) / 255.0F, (argb >>> 24) / 255.0F);
    }

    /** Borda de 1px desenhada por dentro do retângulo. */
    public static void border(int x, int y, int width, int height, int color) {
        rect(x, y, width, 1, color);
        rect(x, y + height - 1, width, 1, color);
        rect(x, y + 1, 1, height - 2, color);
        rect(x + width - 1, y + 1, 1, height - 2, color);
    }
}
