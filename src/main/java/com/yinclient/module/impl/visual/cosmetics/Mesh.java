package com.yinclient.module.impl.visual.cosmetics;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/** Triângulos e caixas coloridos, sem texturas. Coordenadas em pixels do modelo do jogador. */
final class Mesh {

    private static final double UNIT = 0.0625;

    private Mesh() {
    }

    static int shade(int argb, float factor) {
        int result = argb & 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            result |= Math.min(255, Math.round((argb >> shift & 0xFF) * factor)) << shift;
        }
        return result;
    }

    static int alpha(int argb, float factor) {
        return argb & 0x00FFFFFF | Math.min(255, Math.round((argb >>> 24) * factor)) << 24;
    }

    /** Cor entre duas, com {@code amount} de 0 a 1. */
    static int blend(int from, int to, float amount) {
        float t = Math.max(0, Math.min(1, amount));
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = from >>> shift & 0xFF;
            result |= Math.round(a + ((to >>> shift & 0xFF) - a) * t) << shift;
        }
        return result;
    }

    /** Cor viva no ponto dado do arco-íris, de 0 a 1. */
    static int hue(float at) {
        return 0xFF000000 | java.awt.Color.HSBtoRGB(at, 0.75F, 1.0F);
    }

    /** Quatro vértices {x, y, z} em ordem, de uma cor só. */
    static void quad(int argb, double... p) {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < 12; i += 3) {
            buffer.pos(p[i] * UNIT, p[i + 1] * UNIT, p[i + 2] * UNIT)
                    .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex();
        }
        tessellator.draw();
    }

    static void triangle(int argb, double ax, double ay, double az, double bx, double by, double bz, double cx,
                         double cy, double cz) {
        quad(argb, ax, ay, az, bx, by, bz, cx, cy, cz, cx, cy, cz);
    }

    /** Caixa com faces sombreadas, para o volume ser visível sem iluminação. */
    static void box(int argb, double x, double y, double z, double width, double height, double depth) {
        double x2 = x + width;
        double y2 = y + height;
        double z2 = z + depth;
        quad(argb, x, y, z, x2, y, z, x2, y, z2, x, y, z2);
        quad(shade(argb, 0.55F), x, y2, z, x2, y2, z, x2, y2, z2, x, y2, z2);
        quad(shade(argb, 0.85F), x, y, z, x2, y, z, x2, y2, z, x, y2, z);
        quad(shade(argb, 0.85F), x, y, z2, x2, y, z2, x2, y2, z2, x, y2, z2);
        quad(shade(argb, 0.7F), x, y, z, x, y, z2, x, y2, z2, x, y2, z);
        quad(shade(argb, 0.7F), x2, y, z, x2, y, z2, x2, y2, z2, x2, y2, z);
    }

    /** Anel horizontal formado por pequenas caixas. */
    static void ring(int argb, double y, double radius, double thickness, int pieces, double spin) {
        for (int i = 0; i < pieces; i++) {
            double angle = spin + 2 * Math.PI * i / pieces;
            box(argb, Math.cos(angle) * radius - thickness / 2, y, Math.sin(angle) * radius - thickness / 2,
                    thickness, thickness, thickness);
        }
    }
}
